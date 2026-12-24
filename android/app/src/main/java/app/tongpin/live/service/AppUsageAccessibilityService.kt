package app.tongpin.live.service

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import app.tongpin.live.data.Prefs
import app.tongpin.live.data.SystemApps
import org.json.JSONObject
import java.util.UUID

class AppUsageAccessibilityService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var pendingPackage: String? = null
    private var lastPackage: String? = null
    private var screenReceiver: BroadcastReceiver? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        screenReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (intent.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        handler.removeCallbacksAndMessages(APP_SWITCH_TOKEN)
                        pendingPackage = null
                        lastPackage = null
                        sendSimpleStatus("screen_locked", "locked")
                    }
                    Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> sendSimpleStatus("screen_on", "unlocked")
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") registerReceiver(screenReceiver, filter)
        if (Prefs.hasCredentials() && Prefs.sharingEnabled) {
            RealtimeService.start(this)
            sendSimpleStatus("screen_on", "unlocked")
        }
    }

    private var lastLocationCheckAt = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // The accessibility service is rarely killed by OEMs; use it as a
        // watchdog to revive location sharing if it went stale.
        val nowMs = System.currentTimeMillis()
        if (nowMs - lastLocationCheckAt > 5 * 60_000L) {
            lastLocationCheckAt = nowMs
            if (Prefs.locationSharingEnabled && Prefs.hasCredentials() &&
                nowMs - Prefs.lastLocationPublishedAt > 25 * 60_000L
            ) {
                runCatching { LocationSharingService.requestImmediate(this) }
            }
        }
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val packageName = event.packageName?.toString() ?: return
        if (shouldIgnore(packageName)) return
        val power = getSystemService(PowerManager::class.java)
        if (!power.isInteractive) return
        if (packageName == lastPackage || packageName == pendingPackage) return
        pendingPackage = packageName
        handler.removeCallbacksAndMessages(APP_SWITCH_TOKEN)
        handler.postAtTime({
            if (pendingPackage == packageName && packageName != lastPackage) {
                lastPackage = packageName
                sendAppStatus(packageName)
            }
        }, APP_SWITCH_TOKEN, SystemClock.uptimeMillis() + 800L)
    }

    private fun shouldIgnore(packageName: String): Boolean {
        if (packageName == applicationContext.packageName) return true
        val ownIme = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ?.substringBefore('/')
        if (packageName == ownIme) return true
        return SystemApps.isIgnoredSystemApp(packageName)
    }

    private fun sendAppStatus(packageName: String) {
        if (!Prefs.hasCredentials() || !Prefs.sharingEnabled) return
        val label = runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
        }.getOrDefault(packageName)
        val hidden = packageName in Prefs.hiddenPackages
        val status = JSONObject()
            .put("eventId", UUID.randomUUID().toString())
            .put("kind", if (hidden) "private_app" else "foreground_app")
            .put("packageName", if (hidden) JSONObject.NULL else packageName)
            .put("appName", if (hidden) "私密 App" else label)
            .put("startedAt", System.currentTimeMillis())
            .put("screenState", "unlocked")
        appendBattery(status)
        RealtimeService.start(this, status.toString())
    }

    private fun sendSimpleStatus(kind: String, screenState: String) {
        if (!Prefs.hasCredentials() || !Prefs.sharingEnabled) return
        val status = JSONObject()
            .put("eventId", UUID.randomUUID().toString())
            .put("kind", kind)
            .put("startedAt", System.currentTimeMillis())
            .put("screenState", screenState)
        appendBattery(status)
        RealtimeService.start(this, status.toString())
    }

    private fun appendBattery(status: JSONObject) {
        val battery = readBatterySnapshot()
        battery.percent?.let { status.put("batteryPercent", it) }
        status.put("isCharging", battery.charging)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        screenReceiver?.let { runCatching { unregisterReceiver(it) } }
        screenReceiver = null
        super.onDestroy()
    }

    companion object {
        private val APP_SWITCH_TOKEN = Any()
    }
}
