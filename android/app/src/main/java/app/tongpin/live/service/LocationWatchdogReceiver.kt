package app.tongpin.live.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import app.tongpin.live.data.Prefs

/**
 * Periodic wake-up that survives the location service being killed.
 * Every 30 minutes it checks the last publish time; if stale, it restarts
 * the location service with an immediate fix request. This is what makes
 * "at least one point every 30 minutes" hold even after an OEM kill.
 */
class LocationWatchdogReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        Prefs.init(context)
        if (!Prefs.locationSharingEnabled || !Prefs.hasCredentials()) return
        val staleMs = System.currentTimeMillis() - Prefs.lastLocationPublishedAt
        if (staleMs > STALE_MS) {
            LocationSharingService.requestImmediate(context)
        }
        schedule(context)
    }

    companion object {
        private const val INTERVAL_MS = 30 * 60_000L
        private const val STALE_MS = 25 * 60_000L

        fun schedule(context: Context) {
            val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                2203,
                Intent(context, LocationWatchdogReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            runCatching {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    SystemClock.elapsedRealtime() + INTERVAL_MS,
                    pendingIntent
                )
            }
        }
    }
}
