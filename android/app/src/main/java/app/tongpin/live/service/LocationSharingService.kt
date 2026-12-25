package app.tongpin.live.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.TriggerEvent
import android.hardware.TriggerEventListener
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.tongpin.live.R
import app.tongpin.live.data.AppLog
import app.tongpin.live.data.Prefs
import org.json.JSONObject
import java.util.UUID

class LocationSharingService : Service() {
    private lateinit var locationManager: LocationManager
    private var lastPublishedLocation: Location? = null
    private var lastPublishedAt: Long
        get() = Prefs.lastLocationPublishedAt
        set(value) { Prefs.lastLocationPublishedAt = value }
    private var lastMotionLocation: Location? = null
    private var lastMovementAt = System.currentTimeMillis()
    private var updatesRegistered = false
    private var trackingMode = TrackingMode.MOVING
    private var sensorManager: SensorManager? = null
    private var significantMotionSensor: Sensor? = null
    private var significantMotionArmed = false
    private var lastStepAt = 0L
    private val watchdogHandler = Handler(Looper.getMainLooper())
    private val watchdogRunnable = object : Runnable {
        override fun run() {
            // If no point has been published well past the heartbeat, the
            // providers have gone silent (filtered, killed, or no fix):
            // actively request a current location instead of waiting.
            if (trackingMode != TrackingMode.IDLE &&
                System.currentTimeMillis() - lastMovementAt >= IDLE_AFTER_MS
            ) {
                AppLog.log("mode", "$trackingMode -> IDLE (timer)")
                trackingMode = TrackingMode.IDLE
                lastPublishedLocation?.let {
                    Prefs.anchorLatitude = it.latitude
                    Prefs.anchorLongitude = it.longitude
                    Prefs.anchorSetAt = System.currentTimeMillis()
                }
                configureUpdates(force = true)
                updateNotification("位置稳定，已进入省电定位")
            }
            val heartbeat = heartbeatMs()
            val staleMs = System.currentTimeMillis() - lastPublishedAt
            if (Prefs.locationSharingEnabled && staleMs > heartbeat + WATCHDOG_GRACE_MS) {
                AppLog.log("watchdog", "stale ${staleMs / 60000}min mode=$trackingMode, requesting fix")
                requestCurrentLocation()
                // Guarantee at least one point every 30 minutes even when no
                // fresh fix is available (indoors, GPS silent): republish the
                // last known position as a heartbeat point.
                if (staleMs > heartbeat + 5 * 60_000L) {
                    lastPublishedLocation?.let { last ->
                        val heartbeatPoint = Location(last).apply { time = System.currentTimeMillis() }
                        publishBestLocation(heartbeatPoint, force = true)
                    }
                }
            }
            watchdogHandler.postDelayed(this, WATCHDOG_INTERVAL_MS)
        }
    }

    // Hardware significant-motion sensor: near-zero power while still, fires
    // when the phone starts moving. Lets idle mode drop GPS entirely and
    // still notice departure within seconds. One-shot, re-armed on idle.
    private val significantMotionListener = object : TriggerEventListener() {
        override fun onTrigger(event: TriggerEvent?) {
            significantMotionArmed = false
            if (trackingMode == TrackingMode.IDLE) {
                lastMovementAt = System.currentTimeMillis()
                trackingMode = TrackingMode.MOVING
                configureUpdates(force = true)
                updateNotification("移动中，保持位置共享")
                requestCurrentLocation()
            }
        }
    }

    // Hardware step detector (needs ACTIVITY_RECOGNITION): walking keeps the
    // service in moving mode even when GPS displacement is discounted as
    // drift; no steps plus changing position means a vehicle.
    private val stepListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            val now = System.currentTimeMillis()
            if (now - lastStepAt > STEP_THROTTLE_MS) {
                lastStepAt = now
                lastMovementAt = now
                // Steps (or cycling vibration counted as steps) also wake the
                // service from idle; significant-motion alone can miss smooth
                // cycling, leaving location asleep while clearly moving.
                if (trackingMode == TrackingMode.IDLE) {
                    AppLog.log("sensor", "step wake from idle")
                    trackingMode = TrackingMode.MOVING
                    configureUpdates(force = true)
                    updateNotification("移动中，保持位置共享")
                    requestCurrentLocation()
                }
            }
        }
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            AppLog.log("loc", "fix ${location.provider} acc=${location.accuracy.toInt()}m speed=${"%.1f".format(location.speed)} mode=$trackingMode")
            observeMovement(location)
            publishBestLocation(location)
        }
    }

    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        AppLog.init(this)
        AppLog.log("svc", "location service created")
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, notification("位置共享已开启"))
        locationManager = getSystemService(LocationManager::class.java)
        setupMotionSensors()
        configureUpdates()
        watchdogHandler.postDelayed(watchdogRunnable, WATCHDOG_INTERVAL_MS)
        LocationWatchdogReceiver.schedule(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP || !Prefs.locationSharingEnabled) {
            stopSelf()
            return START_NOT_STICKY
        }
        configureUpdates()
        if (intent?.action == ACTION_IMMEDIATE) requestCurrentLocation()
        return START_STICKY
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private fun configureUpdates(force: Boolean = false) {
        Prefs.trackingModeName = trackingMode.name
        if (!Prefs.locationSharingEnabled || !Prefs.hasCredentials()) return
        if (!hasLocationPermission()) {
            stopSelf()
            return
        }
        if (updatesRegistered && !force) return
        if (updatesRegistered) runCatching { locationManager.removeUpdates(listener) }
        updatesRegistered = false
        // Sampling is what costs battery, so intervals are deliberately long:
        // this is a "which place did they go to" granularity, not a track log.
        val charging = isCharging()
        val gpsInterval = when (trackingMode) {
            TrackingMode.MOVING, TrackingMode.FAST -> if (charging) MOVING_INTERVAL_MS / 2 else MOVING_INTERVAL_MS
            TrackingMode.IDLE -> IDLE_GPS_INTERVAL_MS
        }
        // While idle, network location stays on a shorter leash as a cheap
        // sentinel so leaving a place is noticed within a couple of minutes
        // instead of waiting for the next GPS fix.
        val networkInterval = if (trackingMode == TrackingMode.IDLE) IDLE_NETWORK_INTERVAL_MS else MOVING_INTERVAL_MS
        val distance = when (trackingMode) {
            TrackingMode.MOVING -> MOVING_DISTANCE_METERS
            TrackingMode.FAST -> FAST_DISTANCE_METERS
            TrackingMode.IDLE -> IDLE_DISTANCE_METERS
        }
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        // Prefer the system fused provider (API 31+): the OS fuses GPS,
        // Wi-Fi and cell signals and batches delivery, which is cheaper
        // than running GPS and network channels side by side.
        val fusedAvailable = Build.VERSION.SDK_INT >= 31 &&
            runCatching { locationManager.allProviders.contains(LocationManager.FUSED_PROVIDER) }.getOrDefault(false)
        if (fusedAvailable && trackingMode != TrackingMode.IDLE) {
            val fusedInterval = if (trackingMode == TrackingMode.IDLE) IDLE_GPS_INTERVAL_MS else gpsInterval
            val fusedDistance = if (trackingMode == TrackingMode.IDLE) 0f else distance
            runCatching {
                locationManager.requestLocationUpdates(LocationManager.FUSED_PROVIDER, fusedInterval, fusedDistance, listener, Looper.getMainLooper())
                updatesRegistered = true
                AppLog.log("svc", "registered fused interval=${fusedInterval / 1000}s dist=${fusedDistance.toInt()}m mode=$trackingMode")
            }.onFailure { AppLog.log("svc", "register fused failed: ${it.message}") }
        }
        // Provider selection by mode (plan B): idle keeps only the network
        // sentinel, moving uses fused+network, GPS joins only in fast mode.
        // Fused alone can stay silent without GMS, so network always pairs.
        run {
            val gpsNeeded = trackingMode == TrackingMode.FAST ||
                (trackingMode == TrackingMode.IDLE && significantMotionSensor == null)
            if (fine && gpsNeeded) {
                runCatching {
                    locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, gpsInterval, distance, listener, Looper.getMainLooper())
                    updatesRegistered = true
                    AppLog.log("svc", "registered gps interval=${gpsInterval / 1000}s dist=${distance.toInt()}m mode=$trackingMode")
                }.onFailure { AppLog.log("svc", "register gps failed: ${it.message}") }
            }
            runCatching {
                // Idle sentinel: no distance filter. A stationary phone would
                // otherwise never receive callbacks, and the heartbeat publish
                // (evaluated only on callbacks) would never fire. The publish
                // gate still limits actual uploads to 100 m / heartbeat.
                val networkDistance = if (trackingMode == TrackingMode.IDLE) 0f else distance
                locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, networkInterval, networkDistance, listener, Looper.getMainLooper())
                updatesRegistered = true
                AppLog.log("svc", "registered network interval=${networkInterval / 1000}s dist=${networkDistance.toInt()}m mode=$trackingMode")
            }.onFailure { AppLog.log("svc", "register network failed: ${it.message}") }
        }
        if (trackingMode == TrackingMode.IDLE) armSignificantMotion()
        publishRecentCachedLocation()
    }

    private fun setupMotionSensors() {
        sensorManager = getSystemService(SensorManager::class.java)
        significantMotionSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_SIGNIFICANT_MOTION)
        val stepSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
        val activityGranted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACTIVITY_RECOGNITION
        ) == PackageManager.PERMISSION_GRANTED
        if (stepSensor != null && activityGranted) {
            runCatching {
                sensorManager?.registerListener(stepListener, stepSensor, SensorManager.SENSOR_DELAY_NORMAL, 60_000_000)
            }
        }
    }

    private fun armSignificantMotion() {
        val sensor = significantMotionSensor ?: return
        if (significantMotionArmed) return
        significantMotionArmed = runCatching {
            sensorManager?.requestTriggerSensor(significantMotionListener, sensor) == true
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    private fun publishRecentCachedLocation() {
        if (!hasLocationPermission()) return
        val cached = sequenceOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .mapNotNull { provider -> runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull() }
            .filter { it.time > 0L && System.currentTimeMillis() - it.time in 0..10 * 60 * 1000L }
            .minByOrNull { cachedQuality(it) }
        cached?.let(::publishBestLocation)
    }

    private fun cachedQuality(location: Location): Float {
        val ageMinutes = ((System.currentTimeMillis() - location.time).coerceAtLeast(0L) / 60_000L).toFloat()
        return location.accuracy.coerceAtLeast(1f) + ageMinutes * 20f
    }

    private fun observeMovement(location: Location) {
        val now = System.currentTimeMillis()
        Prefs.lastFixAt = now
        Prefs.lastFixProvider = location.provider
        Prefs.lastFixAccuracy = location.accuracy
        // Leaving the idle anchor counts as movement even if individual
        // fixes are coarse, as long as the exit is beyond the anchor radius.
        if (trackingMode == TrackingMode.IDLE && Prefs.anchorSetAt > 0L && location.accuracy <= 100f) {
            val anchor = Location("anchor").apply {
                latitude = Prefs.anchorLatitude
                longitude = Prefs.anchorLongitude
            }
            if (anchor.distanceTo(location) > ANCHOR_RADIUS_METERS) {
                lastMovementAt = now
            }
        }
        val previous = lastMotionLocation
        // Indoor GPS drift easily exceeds 100 m. Discount the fix accuracy so
        // drift alone neither counts as movement nor keeps the service in the
        // high-frequency mode; very coarse fixes do not judge movement at all.
        val accuracy = location.accuracy.coerceAtLeast(1f)
        val displacement = previous?.distanceTo(location) ?: 0f
        val effectiveThreshold = maxOf(MOVEMENT_THRESHOLD_METERS, accuracy * 1.5f)
        val speed = if (location.hasSpeed()) location.speed else 0f
        val moved = previous == null ||
            (accuracy <= MAX_MOVEMENT_ACCURACY_METERS && displacement >= effectiveThreshold) ||
            speed >= MOVEMENT_SPEED_METERS_PER_SECOND
        if (moved) lastMovementAt = now
        lastMotionLocation = Location(location)
        val nextMode = when {
            now - lastMovementAt >= IDLE_AFTER_MS -> TrackingMode.IDLE
            speed >= FAST_SPEED_METERS_PER_SECOND -> TrackingMode.FAST
            trackingMode == TrackingMode.FAST && speed >= FAST_EXIT_SPEED_METERS_PER_SECOND -> TrackingMode.FAST
            else -> TrackingMode.MOVING
        }
        if (nextMode != trackingMode) {
            val wasIdle = trackingMode == TrackingMode.IDLE
            AppLog.log("mode", "$trackingMode -> $nextMode")
            trackingMode = nextMode
            Prefs.trackingModeName = trackingMode.name
            if (trackingMode == TrackingMode.IDLE) {
                Prefs.anchorLatitude = location.latitude
                Prefs.anchorLongitude = location.longitude
                Prefs.anchorSetAt = now
            }
            configureUpdates(force = true)
            updateNotification(
                when (trackingMode) {
                    TrackingMode.IDLE -> "位置稳定，已进入省电定位"
                    TrackingMode.FAST -> "快速移动中，定位已降频"
                    TrackingMode.MOVING -> "移动中，保持位置共享"
                }
            )
            when {
                // Departure: publish right away instead of waiting for the
                // next scheduled fix.
                wasIdle -> publishBestLocation(location, force = true)
                // Arrival: publish a final point so the last location is the
                // place itself, not somewhere up to 100 m short of it.
                nextMode == TrackingMode.IDLE -> publishBestLocation(location, force = true)
            }
        }
    }

    private fun requestCurrentLocation() {
        if (!Prefs.locationSharingEnabled || !Prefs.hasCredentials() || !hasLocationPermission()) {
            AppLog.log("loc", "active request skipped: sharing=${Prefs.locationSharingEnabled} cred=${Prefs.hasCredentials()} perm=${hasLocationPermission()}")
            return
        }
        AppLog.log("loc", "active request started mode=$trackingMode")
        // GPS is the expensive channel: try fused/network first and only
        // fall back to GPS when both come back empty.
        val providers = buildList {
            add(LocationManager.NETWORK_PROVIDER)
            if (Build.VERSION.SDK_INT >= 31) add(LocationManager.FUSED_PROVIDER)
        }
        var pending = providers.distinct().size
        var gotFix = false
        providers.distinct().forEach { provider ->
            if (Build.VERSION.SDK_INT >= 30) {
                runCatching {
                    locationManager.getCurrentLocation(provider, null, mainExecutor) { location ->
                        AppLog.log("loc", "active $provider -> ${if (location == null) "null (no fix)" else "fix acc=${location.accuracy.toInt()}m age=${(System.currentTimeMillis() - location.time) / 1000}s"}")
                        if (location != null) gotFix = true
                        if (--pending == 0 && !gotFix &&
                            ContextCompat.checkSelfPermission(this@LocationSharingService, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        ) {
                            AppLog.log("loc", "active gps fallback")
                            runCatching {
                                locationManager.getCurrentLocation(LocationManager.GPS_PROVIDER, null, mainExecutor) { gps ->
                                    AppLog.log("loc", "active gps -> ${if (gps == null) "null (no fix)" else "fix acc=${gps.accuracy.toInt()}m"}")
                                    gps?.let {
                                        observeMovement(it)
                                        publishBestLocation(it, force = true)
                                    }
                                }
                            }
                        }
                        location?.let {
                            observeMovement(it)
                            // GPS and network callbacks can arrive in either order. Let the
                            // normal quality gate reject a late, stale network result instead
                            // of allowing it to overwrite a more accurate GPS fix.
                            publishBestLocation(it, force = true)
                        }
                    }
                }.onFailure { AppLog.log("loc", "active $provider failed: ${it.message}") }
            } else {
                @Suppress("DEPRECATION")
                runCatching {
                    locationManager.requestSingleUpdate(provider, object : LocationListener {
                        override fun onLocationChanged(location: Location) {
                            observeMovement(location)
                            publishBestLocation(location, force = true)
                        }
                    }, Looper.getMainLooper())
                }
            }
        }
    }

    private fun publishBestLocation(location: Location, force: Boolean = false) {
        if (!Prefs.locationSharingEnabled || !Prefs.hasCredentials()) return
        val now = System.currentTimeMillis()
        val recordedAt = location.time.takeIf { it > 0L } ?: now
        // Normally reject stale cached fixes, but if nothing has been
        // published for 20 minutes an old fix beats no point at all.
        val maxAge = if (now - lastPublishedAt > 10 * 60_000L) 2 * 60 * 60_000L else 10 * 60_000L
        if (recordedAt < now - maxAge || recordedAt > now + 60 * 1000L) return

        val previous = lastPublishedLocation
        if (force && previous != null &&
            now - lastPublishedAt < 60_000L && previous.distanceTo(location) < PUBLISH_DISTANCE_METERS
        ) return
        if (!force && previous != null) {
            // Publish gate: a new point must be at least 100 m from the last
            // published one, unless the heartbeat is due. This keeps dual
            // GPS/network callbacks from publishing more often than intended.
            val elapsed = now - lastPublishedAt
            val heartbeat = heartbeatMs()
            if (elapsed < MIN_PUBLISH_INTERVAL_MS) return
            if (elapsed < heartbeat && previous.distanceTo(location) < PUBLISH_DISTANCE_METERS) return
        }
        val recent = now - lastPublishedAt < 2 * 60 * 1000L
        if (!force && previous != null && recent) {
            val coarseReplacingGps = location.provider == LocationManager.NETWORK_PROVIDER &&
                previous.provider == LocationManager.GPS_PROVIDER && location.accuracy >= previous.accuracy
            if (coarseReplacingGps || location.accuracy > previous.accuracy + 80f) return
        }

        lastPublishedLocation = Location(location)
        lastPublishedAt = now
        AppLog.log("loc", "publish ${location.provider} acc=${location.accuracy.toInt()}m force=$force mode=$trackingMode")
        val payload = JSONObject()
            .put("eventId", UUID.randomUUID().toString())
            .put("latitude", location.latitude)
            .put("longitude", location.longitude)
            .put("accuracy", location.accuracy.toDouble())
            .put("recordedAt", recordedAt)
        RealtimeService.start(this, locationJson = payload.toString())
    }

    private fun isCharging(): Boolean {
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return false
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        return status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    }

    private fun batteryPercent(): Int {
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return -1
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        return if (level >= 0 && scale > 0) level * 100 / scale else -1
    }

    /** Charging: fresher points are free. Low battery: stretch the idle heartbeat. */
    private fun heartbeatMs(): Long {
        if (trackingMode != TrackingMode.IDLE) return MOVING_HEARTBEAT_MS
        // Progressive idle backoff: the longer still, the rarer the
        // heartbeat (10 -> 20 -> 30 min cap). Step/significant-motion
        // wake resets immediately, so departure is not delayed.
        val idleForMs = if (Prefs.anchorSetAt > 0L) System.currentTimeMillis() - Prefs.anchorSetAt else 0L
        val base = when {
            idleForMs >= 60 * 60_000L -> 30 * 60_000L
            idleForMs >= 30 * 60_000L -> 20 * 60_000L
            else -> IDLE_HEARTBEAT_MS
        }
        return when {
            isCharging() -> base / 2
            batteryPercent() in 0..20 -> minOf(base * 2, 30 * 60_000L)
            else -> base
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(CHANNEL_ID, "同频位置共享", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun notification(content: String): Notification = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_tongpin)
        .setContentTitle("同频")
        .setContentText(content)
        .setOngoing(true)
        .setContentIntent(
            android.app.PendingIntent.getActivity(
                this, 1,
                android.content.Intent(this, app.tongpin.live.MainActivity::class.java).apply {
                    flags = android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(app.tongpin.live.MainActivity.EXTRA_OPEN_TAB, "map")
                },
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
            )
        )
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .build()

    private fun updateNotification(content: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(content))
    }

    override fun onDestroy() {
        AppLog.log("svc", "location service destroyed")
        watchdogHandler.removeCallbacks(watchdogRunnable)
        if (::locationManager.isInitialized) runCatching { locationManager.removeUpdates(listener) }
        updatesRegistered = false
        significantMotionSensor?.let { sensor ->
            runCatching { sensorManager?.cancelTriggerSensor(significantMotionListener, sensor) }
        }
        runCatching { sensorManager?.unregisterListener(stepListener) }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private enum class TrackingMode { MOVING, FAST, IDLE }

    companion object {
        const val ACTION_STOP = "app.tongpin.live.STOP_LOCATION"
        const val ACTION_IMMEDIATE = "app.tongpin.live.IMMEDIATE_LOCATION"
        private const val CHANNEL_ID = "tongpin_location"
        private const val NOTIFICATION_ID = 2202
        // Place-level granularity: roughly one point per 100 m while moving
        // (about every 70 s walking), a 10-minute heartbeat while idle.
        private const val MOVING_INTERVAL_MS = 60_000L
        private const val MOVING_DISTANCE_METERS = 100f
        private const val FAST_DISTANCE_METERS = 300f
        private const val IDLE_GPS_INTERVAL_MS = 600_000L
        private const val IDLE_NETWORK_INTERVAL_MS = 120_000L
        private const val IDLE_DISTANCE_METERS = 100f
        private const val IDLE_AFTER_MS = 5 * 60_000L
        private const val MOVEMENT_THRESHOLD_METERS = 100f
        private const val MAX_MOVEMENT_ACCURACY_METERS = 100f
        private const val MOVEMENT_SPEED_METERS_PER_SECOND = 0.7f
        private const val FAST_SPEED_METERS_PER_SECOND = 8f
        private const val FAST_EXIT_SPEED_METERS_PER_SECOND = 5f
        private const val PUBLISH_DISTANCE_METERS = 100f
        private const val MIN_PUBLISH_INTERVAL_MS = 20_000L
        private const val MOVING_HEARTBEAT_MS = 5 * 60_000L
        private const val IDLE_HEARTBEAT_MS = 10 * 60_000L
        private const val STEP_THROTTLE_MS = 30_000L
        private const val WATCHDOG_INTERVAL_MS = 5 * 60_000L
        private const val WATCHDOG_GRACE_MS = 0L
        private const val MAX_STALE_MS = 15 * 60_000L
        private const val ANCHOR_RADIUS_METERS = 150f

        fun start(context: Context) = startService(context, Intent(context, LocationSharingService::class.java))

        /** Called when the app comes to the foreground. */
        fun requestImmediateIfStale(context: Context) {
            if (!Prefs.locationSharingEnabled) return
            if (System.currentTimeMillis() - Prefs.lastLocationPublishedAt > 15 * 60_000L) {
                requestImmediate(context)
            }
        }

        fun requestImmediate(context: Context) {
            if (!Prefs.locationSharingEnabled) return
            startService(context, Intent(context, LocationSharingService::class.java).setAction(ACTION_IMMEDIATE))
        }

        private fun startService(context: Context, intent: Intent) {
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, LocationSharingService::class.java).setAction(ACTION_STOP))
        }
    }
}
