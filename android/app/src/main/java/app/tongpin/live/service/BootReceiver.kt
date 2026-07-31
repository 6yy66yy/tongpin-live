package app.tongpin.live.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.tongpin.live.data.Prefs

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        // BootReceiver can be invoked before the first Activity, so initialize
        // encrypted preferences before checking whether realtime sharing is on.
        Prefs.init(context)
        if (Prefs.hasCredentials() && Prefs.sharingEnabled) {
            RealtimeService.start(context)
            if (Prefs.locationSharingEnabled) LocationSharingService.start(context)
        }
    }
}
