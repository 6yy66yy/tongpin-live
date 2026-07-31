package app.tongpin.live.service

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager

data class BatterySnapshot(
    val percent: Int?,
    val charging: Boolean
)

fun Context.readBatterySnapshot(): BatterySnapshot {
    val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    val broadcastPercent = if (level >= 0 && scale > 0) {
        ((level * 100f) / scale).toInt().coerceIn(0, 100)
    } else {
        null
    }
    // A few vendor ROMs return an incomplete BATTERY_CHANGED intent while the
    // app is running in the background. BatteryManager is a reliable fallback.
    val propertyPercent = runCatching {
        val manager = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            .takeIf { it in 0..100 }
    }.getOrNull()
    val percent = broadcastPercent ?: propertyPercent
    val chargeState = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
    val charging = chargeState == BatteryManager.BATTERY_STATUS_CHARGING ||
        chargeState == BatteryManager.BATTERY_STATUS_FULL ||
        plugged != 0
    return BatterySnapshot(percent, charging)
}
