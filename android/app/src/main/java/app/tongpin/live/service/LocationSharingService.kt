package app.tongpin.live.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.tongpin.live.R
import app.tongpin.live.data.Prefs
import org.json.JSONObject
import java.util.UUID

class LocationSharingService : Service() {
    private lateinit var locationManager: LocationManager
    private var lastPublishedLocation: Location? = null
    private var lastPublishedAt = 0L
    private var lastMotionLocation: Location? = null
    private var lastMovementAt = System.currentTimeMillis()
    private var updatesRegistered = false
    private var trackingMode = TrackingMode.MOVING

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            observeMovement(location)
            publishBestLocation(location)
        }
    }

    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, notification("位置共享已开启"))
        locationManager = getSystemService(LocationManager::class.java)
        configureUpdates()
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
        if (!Prefs.locationSharingEnabled || !Prefs.hasCredentials()) return
        if (!hasLocationPermission()) {
            stopSelf()
            return
        }
        if (updatesRegistered && !force) return
        if (updatesRegistered) runCatching { locationManager.removeUpdates(listener) }
        updatesRegistered = false
        val interval = if (trackingMode == TrackingMode.MOVING) MOVING_INTERVAL_MS else IDLE_INTERVAL_MS
        val distance = if (trackingMode == TrackingMode.MOVING) MOVING_DISTANCE_METERS else IDLE_DISTANCE_METERS
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fine) {
            runCatching {
                locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, interval, distance, listener, Looper.getMainLooper())
                updatesRegistered = true
            }
        }
        runCatching {
            locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, interval, distance, listener, Looper.getMainLooper())
            updatesRegistered = true
        }
        publishRecentCachedLocation()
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
        val previous = lastMotionLocation
        val moved = previous == null || previous.distanceTo(location) >= MOVEMENT_THRESHOLD_METERS ||
            (location.hasSpeed() && location.speed >= MOVEMENT_SPEED_METERS_PER_SECOND)
        if (moved) lastMovementAt = now
        lastMotionLocation = Location(location)
        val nextMode = if (now - lastMovementAt >= IDLE_AFTER_MS) TrackingMode.IDLE else TrackingMode.MOVING
        if (nextMode != trackingMode) {
            trackingMode = nextMode
            configureUpdates(force = true)
            updateNotification(if (trackingMode == TrackingMode.MOVING) "移动中，保持实时定位" else "位置稳定，已进入省电定位")
        }
    }

    private fun requestCurrentLocation() {
        if (!Prefs.locationSharingEnabled || !Prefs.hasCredentials() || !hasLocationPermission()) return
        val providers = buildList {
            if (ContextCompat.checkSelfPermission(this@LocationSharingService, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                add(LocationManager.GPS_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
        }
        providers.distinct().forEach { provider ->
            if (Build.VERSION.SDK_INT >= 30) {
                runCatching {
                    locationManager.getCurrentLocation(provider, null, mainExecutor) { location ->
                        location?.let {
                            observeMovement(it)
                            // GPS and network callbacks can arrive in either order. Let the
                            // normal quality gate reject a late, stale network result instead
                            // of allowing it to overwrite a more accurate GPS fix.
                            publishBestLocation(it)
                        }
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                runCatching {
                    locationManager.requestSingleUpdate(provider, object : LocationListener {
                        override fun onLocationChanged(location: Location) {
                            observeMovement(location)
                            publishBestLocation(location)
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
        if (recordedAt < now - 10 * 60 * 1000L || recordedAt > now + 60 * 1000L) return

        val previous = lastPublishedLocation
        val recent = now - lastPublishedAt < 2 * 60 * 1000L
        if (!force && previous != null && recent) {
            val coarseReplacingGps = location.provider == LocationManager.NETWORK_PROVIDER &&
                previous.provider == LocationManager.GPS_PROVIDER && location.accuracy >= previous.accuracy
            if (coarseReplacingGps || location.accuracy > previous.accuracy + 80f) return
        }

        lastPublishedLocation = Location(location)
        lastPublishedAt = now
        val payload = JSONObject()
            .put("eventId", UUID.randomUUID().toString())
            .put("latitude", location.latitude)
            .put("longitude", location.longitude)
            .put("accuracy", location.accuracy.toDouble())
            .put("recordedAt", recordedAt)
        RealtimeService.start(this, locationJson = payload.toString())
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
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .build()

    private fun updateNotification(content: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(content))
    }

    override fun onDestroy() {
        if (::locationManager.isInitialized) runCatching { locationManager.removeUpdates(listener) }
        updatesRegistered = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private enum class TrackingMode { MOVING, IDLE }

    companion object {
        const val ACTION_STOP = "app.tongpin.live.STOP_LOCATION"
        const val ACTION_IMMEDIATE = "app.tongpin.live.IMMEDIATE_LOCATION"
        private const val CHANNEL_ID = "tongpin_location"
        private const val NOTIFICATION_ID = 2202
        private const val MOVING_INTERVAL_MS = 30_000L
        private const val MOVING_DISTANCE_METERS = 20f
        private const val IDLE_INTERVAL_MS = 180_000L
        private const val IDLE_DISTANCE_METERS = 100f
        private const val IDLE_AFTER_MS = 5 * 60_000L
        private const val MOVEMENT_THRESHOLD_METERS = 30f
        private const val MOVEMENT_SPEED_METERS_PER_SECOND = 0.7f

        fun start(context: Context) = startService(context, Intent(context, LocationSharingService::class.java))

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
