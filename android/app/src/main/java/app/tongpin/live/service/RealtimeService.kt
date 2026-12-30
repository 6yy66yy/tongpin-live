package app.tongpin.live.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.tongpin.live.R
import app.tongpin.live.data.Prefs
import app.tongpin.live.network.ApiClient
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

class RealtimeService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val connecting = AtomicBoolean(false)
    private val queueLock = Any()
    private val pendingMessages = mutableListOf<JSONObject>()
    private val inflight = mutableSetOf<String>()
    private var socket: WebSocket? = null
    private var connected = false
    private var reconnectDelay = 2_000L
    private var stopped = false
    private var sensorManager: SensorManager? = null

    // Hardware step counter: cumulative since boot. Today's steps are the
    // delta from a midnight baseline kept in Prefs; a reboot resets the
    // counter, handled by re-baselining against the cached today value.
    private val stepCounterListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            val counter = event?.values?.firstOrNull() ?: return
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            when {
                Prefs.stepBaselineDate != today -> {
                    Prefs.stepBaseline = counter
                    Prefs.stepBaselineDate = today
                    Prefs.stepsTodayCached = 0
                }
                counter < Prefs.stepBaseline -> {
                    // Counter reset (reboot): keep today's accumulated steps.
                    Prefs.stepBaseline = counter - Prefs.stepsTodayCached.coerceAtLeast(0)
                }
            }
            Prefs.stepsTodayCached = (counter - Prefs.stepBaseline).toInt().coerceAtLeast(0)
        }
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private fun setupStepCounter() {
        val granted = ContextCompat.checkSelfPermission(
            this, android.Manifest.permission.ACTIVITY_RECOGNITION
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return
        sensorManager = getSystemService(SensorManager::class.java)
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return
        runCatching {
            sensorManager?.registerListener(stepCounterListener, sensor, SensorManager.SENSOR_DELAY_NORMAL, 60_000_000)
        }
    }

    private val presenceRunnable = object : Runnable {
        override fun run() {
            if (!stopped && Prefs.sharingEnabled) {
                queuePresence()
                handler.postDelayed(this, PRESENCE_INTERVAL_MS)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        synchronized(queueLock) {
            val saved = runCatching { JSONArray(Prefs.pendingMessagesJson) }.getOrDefault(JSONArray())
            for (index in 0 until saved.length()) saved.optJSONObject(index)?.let(pendingMessages::add)
        }
        if (partnerFeedSnapshot == null) partnerFeedSnapshot = Prefs.lastPartnerFeedJson
        if (partnerLocationSnapshot == null) partnerLocationSnapshot = Prefs.lastPartnerLocationJson
        setupStepCounter()
        createNotificationChannel()
        setConnectionState("connecting")
        startForeground(NOTIFICATION_ID, serviceNotification("实时共享已开启"))
        handler.post(presenceRunnable)
        connect()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        intent?.getStringExtra(EXTRA_STATUS_JSON)?.let { enqueuePayload("status", "status", it) }
        intent?.getStringExtra(EXTRA_LOCATION_JSON)?.let { enqueuePayload("location", "location", it) }
        if (intent?.action == ACTION_REQUEST_PARTNER_LOCATION) enqueueRequestLocation()
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun connect() {
        if (stopped || !Prefs.hasCredentials() || !Prefs.sharingEnabled || !connecting.compareAndSet(false, true)) return
        connected = false
        socket?.cancel()
        socket = ApiClient.connectRealtime(object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (socket !== webSocket || stopped) return
                connecting.set(false)
                connected = true
                reconnectDelay = 2_000L
                synchronized(queueLock) { inflight.clear() }
                setConnectionState("connected")
                queuePresence()
                sendPending()
            }

            override fun onMessage(webSocket: WebSocket, text: String) = handleMessage(text)

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(code, reason)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (socket !== webSocket) return
                connectionLost()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (socket !== webSocket) return
                connectionLost()
            }
        })
        if (socket == null) connectionLost()
    }

    private fun connectionLost() {
        connected = false
        connecting.set(false)
        synchronized(queueLock) { inflight.clear() }
        setConnectionState("disconnected")
        scheduleReconnect()
    }

    private fun scheduleReconnect() {
        if (stopped || !Prefs.hasCredentials() || !Prefs.sharingEnabled) return
        handler.removeCallbacksAndMessages(RECONNECT_TOKEN)
        handler.postAtTime({ connect() }, RECONNECT_TOKEN, SystemClock.uptimeMillis() + reconnectDelay)
        reconnectDelay = (reconnectDelay * 2).coerceAtMost(60_000L)
    }

    private fun enqueuePayload(type: String, field: String, payloadJson: String) {
        val payload = runCatching { JSONObject(payloadJson) }.getOrNull() ?: return
        val message = JSONObject()
            .put("type", type)
            .put("messageId", UUID.randomUUID().toString())
            .put(field, payload)
        enqueue(message)
    }

    private fun enqueueRequestLocation() {
        enqueue(JSONObject().put("type", "request_location").put("messageId", UUID.randomUUID().toString()))
    }

    private fun queuePresence() {
        val battery = readBatterySnapshot()
        val percent = battery.percent ?: return
        val message = JSONObject()
            .put("type", "presence")
            .put("messageId", UUID.randomUUID().toString())
            .put(
                "presence",
                JSONObject().put("batteryPercent", percent).put("isCharging", battery.charging).apply {
                    if (Prefs.stepsTodayCached >= 0) put("stepsToday", Prefs.stepsTodayCached)
                }
            )
        enqueue(message)
    }

    private fun enqueue(message: JSONObject) {
        synchronized(queueLock) {
            val type = message.optString("type")
            if (type == "presence" || type == "request_location") {
                pendingMessages.removeAll { it.optString("type") == type }
            }
            pendingMessages += message
            trimTypeLocked("status", 50)
            trimTypeLocked("location", 100)
            persistQueueLocked()
        }
        sendPending()
    }

    private fun trimTypeLocked(type: String, limit: Int) {
        while (pendingMessages.count { it.optString("type") == type } > limit) {
            val index = pendingMessages.indexOfFirst { it.optString("type") == type }
            if (index < 0) return
            inflight.remove(pendingMessages[index].optString("messageId"))
            pendingMessages.removeAt(index)
        }
    }

    private fun persistQueueLocked() {
        Prefs.pendingMessagesJson = JSONArray().apply { pendingMessages.forEach(::put) }.toString()
    }

    private fun sendPending() {
        val webSocket = socket ?: return
        if (!connected) return
        synchronized(queueLock) {
            pendingMessages.forEach { message ->
                val id = message.optString("messageId")
                if (id.isBlank() || id in inflight) return@forEach
                if (webSocket.send(message.toString())) inflight += id
            }
        }
    }

    private fun acknowledge(message: JSONObject) {
        val id = message.optString("messageId")
        if (id.isBlank()) return
        synchronized(queueLock) {
            inflight.remove(id)
            if (pendingMessages.removeAll { it.optString("messageId") == id }) persistQueueLocked()
        }
        sendPending()
    }

    private fun partnerNotificationText(status: JSONObject?): String {
        if (status == null) return "等待对方状态"
        val appName = status.optString("appName").takeIf { it.isNotBlank() && it != "null" }
        return when (status.optString("kind")) {
            "screen_locked" -> "对方手机已锁屏"
            "screen_on" -> "对方手机刚刚亮屏"
            "sharing_paused" -> "对方暂时暂停共享"
            "private_app" -> "对方打开了私密 App"
            "foreground_app" -> if (appName != null) "对方打开了 $appName" else "对方打开了一个应用"
            else -> if (appName != null) "对方打开了 $appName" else "对方状态已更新"
        }
    }

    private fun handleMessage(text: String) {
        val message = runCatching { JSONObject(text) }.getOrNull() ?: return
        when (message.optString("type")) {
            "status_ack", "location_ack", "presence_ack", "request_location_ack" -> acknowledge(message)
            "feed_snapshot" -> {
                storeFeed(message)
                broadcastUpdate(UPDATE_FEED)
                updateNotification(partnerNotificationText(message.optJSONObject("status")))
            }
            "location_snapshot" -> {
                storeLocation(message)
                broadcastUpdate(UPDATE_LOCATION)
            }
            "partner_status" -> {
                val previous = currentFeedJson()
                val status = message.optJSONObject("status") ?: JSONObject()
                previous.put("status", status)
                appendEvent(previous, status)
                message.optJSONObject("device")?.let { upsertDevice(previous, it) }
                storeFeed(previous)
                broadcastUpdate(UPDATE_FEED)
                updateNotification(partnerNotificationText(status))
            }
            "partner_location" -> {
                val previous = currentLocationJson()
                val location = message.optJSONObject("location") ?: JSONObject()
                previous.put("current", location)
                val points = previous.optJSONArray("points") ?: JSONArray()
                val eventId = location.optString("eventId")
                val deviceId = location.optString("deviceId")
                var known = false
                for (index in 0 until points.length()) {
                    val point = points.optJSONObject(index)
                    if (point?.optString("eventId") == eventId && point.optString("deviceId") == deviceId) known = true
                }
                if (!known) points.put(location)
                while (points.length() > 200) points.remove(0)
                previous.put("points", points)
                storeLocation(previous)
                message.optJSONObject("device")?.let { device ->
                    val feed = currentFeedJson()
                    upsertDevice(feed, device)
                    storeFeed(feed)
                }
                broadcastUpdate(UPDATE_LOCATION)
            }
            "partner_presence" -> {
                val device = message.optJSONObject("device") ?: return
                val feed = currentFeedJson()
                upsertDevice(feed, device)
                storeFeed(feed)
                broadcastUpdate(UPDATE_FEED)
            }
            "device_renamed" -> {
                val device = message.optJSONObject("device") ?: return
                val deviceId = device.optString("id")
                val name = device.optString("name")
                if (deviceId.isBlank() || name.isBlank()) return
                val feed = currentFeedJson()
                upsertDevice(feed, device)
                if (feed.optJSONObject("partner")?.optString("id") == deviceId) {
                    feed.put("partner", device)
                }
                feed.optJSONObject("status")?.let { status ->
                    if (status.optString("deviceId") == deviceId) status.put("deviceName", name)
                }
                feed.optJSONArray("events")?.let { events ->
                    for (index in 0 until events.length()) {
                        events.optJSONObject(index)?.let { event ->
                            if (event.optString("deviceId") == deviceId) event.put("deviceName", name)
                        }
                    }
                }
                storeFeed(feed)
                val location = currentLocationJson()
                location.optJSONObject("current")?.let { point ->
                    if (point.optString("deviceId") == deviceId) point.put("deviceName", name)
                }
                location.optJSONArray("points")?.let { points ->
                    for (index in 0 until points.length()) {
                        points.optJSONObject(index)?.let { point ->
                            if (point.optString("deviceId") == deviceId) point.put("deviceName", name)
                        }
                    }
                }
                storeLocation(location)
                broadcastUpdate(UPDATE_FEED)
                broadcastUpdate(UPDATE_LOCATION)
            }
            "location_requested" -> LocationSharingService.requestImmediate(this)
            "pair_request", "paired", "pair_rejected", "pair_cancelled", "unpaired" -> {
                if (message.optString("type") == "unpaired") {
                    Prefs.locationSharingEnabled = false
                    partnerFeedSnapshot = null
                    partnerLocationSnapshot = null
                    LocationSharingService.stop(this)
                    Prefs.connectionState = "disabled"
                    stopSelf()
                }
                broadcastUpdate(UPDATE_PAIRING)
                updateNotification("配对状态已更新")
            }
        }
    }

    private fun currentFeedJson(): JSONObject = runCatching {
        JSONObject(partnerFeedSnapshot ?: Prefs.lastPartnerFeedJson ?: "{}")
    }.getOrDefault(JSONObject())

    private fun currentLocationJson(): JSONObject = runCatching {
        JSONObject(partnerLocationSnapshot ?: Prefs.lastPartnerLocationJson ?: "{}")
    }.getOrDefault(JSONObject())

    private fun storeFeed(json: JSONObject) {
        partnerFeedSnapshot = json.toString()
        scheduleSnapshotPersist()
    }

    private fun storeLocation(json: JSONObject) {
        partnerLocationSnapshot = json.toString()
        scheduleSnapshotPersist()
    }

    private fun scheduleSnapshotPersist() {
        handler.removeCallbacksAndMessages(SNAPSHOT_TOKEN)
        handler.postAtTime({ persistSnapshots() }, SNAPSHOT_TOKEN, SystemClock.uptimeMillis() + 1_000L)
    }

    private fun persistSnapshots() {
        partnerFeedSnapshot?.let { Prefs.lastPartnerFeedJson = it }
        partnerLocationSnapshot?.let { Prefs.lastPartnerLocationJson = it }
    }

    private fun broadcastUpdate(type: String) {
        sendBroadcast(Intent(ACTION_PARTNER_UPDATE).setPackage(packageName).putExtra(EXTRA_UPDATE_TYPE, type))
    }

    private fun setConnectionState(value: String) {
        if (Prefs.connectionState == value) return
        Prefs.connectionState = value
        broadcastUpdate(UPDATE_CONNECTION)
    }

    private fun appendEvent(feed: JSONObject, status: JSONObject) {
        val eventId = status.optString("eventId")
        if (eventId.isBlank()) return
        val events = feed.optJSONArray("events") ?: JSONArray()
        for (index in 0 until events.length()) {
            val event = events.optJSONObject(index)
            if (event?.optString("eventId") == eventId && event.optString("deviceId") == status.optString("deviceId")) return
        }
        val next = JSONArray().put(status)
        for (index in 0 until minOf(events.length(), 99)) next.put(events.optJSONObject(index))
        feed.put("events", next)
    }

    private fun upsertDevice(feed: JSONObject, device: JSONObject) {
        val id = device.optString("id")
        if (id.isBlank()) return
        val devices = feed.optJSONArray("devices") ?: JSONArray()
        for (index in 0 until devices.length()) {
            if (devices.optJSONObject(index)?.optString("id") == id) {
                devices.put(index, device)
                feed.put("devices", devices)
                return
            }
        }
        devices.put(device)
        feed.put("devices", devices)
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(CHANNEL_ID, "同频实时连接", NotificationManager.IMPORTANCE_LOW).apply {
            description = "显示同频后台实时连接状态"
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun serviceNotification(content: String): Notification = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_tongpin)
        .setContentTitle("同频")
        .setContentText(content)
        .setOngoing(true)
        .setContentIntent(
            android.app.PendingIntent.getActivity(
                this, 2,
                android.content.Intent(this, app.tongpin.live.MainActivity::class.java).apply {
                    flags = android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(app.tongpin.live.MainActivity.EXTRA_OPEN_TAB, "home")
                },
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
            )
        )
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .build()

    private fun updateNotification(content: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, serviceNotification(content))
    }

    override fun onDestroy() {
        stopped = true
        runCatching { sensorManager?.unregisterListener(stepCounterListener) }
        handler.removeCallbacksAndMessages(null)
        persistSnapshots()
        connected = false
        socket?.close(1000, "service stopped")
        socket = null
        if (Prefs.connectionState != "disabled") {
            setConnectionState(if (Prefs.sharingEnabled) "disconnected" else "disabled")
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP = "app.tongpin.live.STOP_REALTIME"
        const val ACTION_REQUEST_PARTNER_LOCATION = "app.tongpin.live.REQUEST_PARTNER_LOCATION"
        const val ACTION_PARTNER_UPDATE = "app.tongpin.live.PARTNER_UPDATE"
        const val EXTRA_STATUS_JSON = "status_json"
        const val EXTRA_LOCATION_JSON = "location_json"
        const val EXTRA_UPDATE_TYPE = "update_type"
        const val UPDATE_FEED = "feed"
        const val UPDATE_LOCATION = "location"
        const val UPDATE_CONNECTION = "connection"
        const val UPDATE_PAIRING = "pairing"
        private const val CHANNEL_ID = "tongpin_realtime"
        private const val NOTIFICATION_ID = 2201
        private const val PRESENCE_INTERVAL_MS = 60_000L
        private val RECONNECT_TOKEN = Any()
        private val SNAPSHOT_TOKEN = Any()

        @Volatile private var partnerFeedSnapshot: String? = null
        @Volatile private var partnerLocationSnapshot: String? = null

        fun partnerFeedJson(): String? = partnerFeedSnapshot ?: Prefs.lastPartnerFeedJson
        fun partnerLocationJson(): String? = partnerLocationSnapshot ?: Prefs.lastPartnerLocationJson

        fun start(context: Context, statusJson: String? = null, locationJson: String? = null) {
            val intent = Intent(context, RealtimeService::class.java).apply {
                statusJson?.let { putExtra(EXTRA_STATUS_JSON, it) }
                locationJson?.let { putExtra(EXTRA_LOCATION_JSON, it) }
            }
            startServiceCompat(context, intent)
        }

        fun requestPartnerLocation(context: Context) {
            startServiceCompat(context, Intent(context, RealtimeService::class.java).setAction(ACTION_REQUEST_PARTNER_LOCATION))
        }

        private fun startServiceCompat(context: Context, intent: Intent) {
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, RealtimeService::class.java))
        }
    }
}
