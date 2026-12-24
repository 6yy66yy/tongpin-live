package app.tongpin.live.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

object Prefs {
    private lateinit var preferences: SharedPreferences

    fun init(context: Context) {
        if (::preferences.isInitialized) return
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        preferences = EncryptedSharedPreferences.create(
            context,
            "tongpin_secure",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    var serverBaseUrl: String?
        get() = preferences.getString("server_base_url", null)
        set(value) = preferences.edit().putString("server_base_url", value).apply()

    var deviceId: String?
        get() = preferences.getString("device_id", null)
        set(value) = preferences.edit().putString("device_id", value).apply()

    var deviceToken: String?
        get() = preferences.getString("device_token", null)
        set(value) = preferences.edit().putString("device_token", value).apply()

    var deviceName: String
        get() = preferences.getString("device_name", "我的手机") ?: "我的手机"
        set(value) = preferences.edit().putString("device_name", value).apply()

    var sharingEnabled: Boolean
        get() = preferences.getBoolean("sharing_enabled", true)
        set(value) = preferences.edit().putBoolean("sharing_enabled", value).apply()

    var connectionState: String
        get() = preferences.getString("connection_state", "unknown") ?: "unknown"
        set(value) = preferences.edit().putString("connection_state", value).apply()

    var locationSharingEnabled: Boolean
        get() = preferences.getBoolean("location_sharing_enabled", false)
        set(value) = preferences.edit().putBoolean("location_sharing_enabled", value).apply()

    var hiddenPackages: Set<String>
        get() = preferences.getStringSet("hidden_packages", emptySet())?.toSet() ?: emptySet()
        set(value) = preferences.edit().putStringSet("hidden_packages", value.toSet()).apply()

    var lastPartnerFeedJson: String?
        get() = preferences.getString("partner_feed", null)
        set(value) = preferences.edit().putString("partner_feed", value).apply()

    var lastPartnerLocationJson: String?
        get() = preferences.getString("partner_location", null)
        set(value) = preferences.edit().putString("partner_location", value).apply()

    var pendingMessagesJson: String
        get() = preferences.getString("pending_messages", "[]") ?: "[]"
        set(value) {
            persistPendingMessages(value)
        }

    @SuppressLint("ApplySharedPref")
    private fun persistPendingMessages(value: String) {
        preferences.edit().putString("pending_messages", value).commit()
    }

    var invitationCode: String?
        get() = preferences.getString("invitation_code", null)
        set(value) = preferences.edit().putString("invitation_code", value).apply()

    var invitationExpiresAt: Long
        get() = preferences.getLong("invitation_expires_at", 0L)
        set(value) = preferences.edit().putLong("invitation_expires_at", value).apply()

    var invitationKind: String?
        get() = preferences.getString("invitation_kind", null)
        set(value) = preferences.edit().putString("invitation_kind", value).apply()

    var stepBaseline: Float
        get() = preferences.getFloat("step_baseline", -1f)
        set(value) = preferences.edit().putFloat("step_baseline", value).apply()

    var stepBaselineDate: String?
        get() = preferences.getString("step_baseline_date", null)
        set(value) = preferences.edit().putString("step_baseline_date", value).apply()

    var stepsTodayCached: Int
        get() = preferences.getInt("steps_today_cached", -1)
        set(value) = preferences.edit().putInt("steps_today_cached", value).apply()

    var logEnabled: Boolean
        get() = preferences.getBoolean("log_enabled", true)
        set(value) = preferences.edit().putBoolean("log_enabled", value).apply()
    var healthDialogNeverShow: Boolean
        get() = preferences.getBoolean("health_dialog_never_show", false)
        set(value) = preferences.edit().putBoolean("health_dialog_never_show", value).apply()

    var healthDialogSnoozedUntil: Long
        get() = preferences.getLong("health_dialog_snoozed_until", 0L)
        set(value) = preferences.edit().putLong("health_dialog_snoozed_until", value).apply()

    var lastLocationPublishedAt: Long
        get() = preferences.getLong("last_location_published_at", 0L)
        set(value) = preferences.edit().putLong("last_location_published_at", value).apply()

    var lastFixAt: Long
        get() = preferences.getLong("last_fix_at", 0L)
        set(value) = preferences.edit().putLong("last_fix_at", value).apply()

    var lastFixProvider: String?
        get() = preferences.getString("last_fix_provider", null)
        set(value) = preferences.edit().putString("last_fix_provider", value).apply()

    var lastFixAccuracy: Float
        get() = preferences.getFloat("last_fix_accuracy", -1f)
        set(value) = preferences.edit().putFloat("last_fix_accuracy", value).apply()

    var trackingModeName: String?
        get() = preferences.getString("tracking_mode", null)
        set(value) = preferences.edit().putString("tracking_mode", value).apply()

    var anchorLatitude: Double
        get() = java.lang.Double.longBitsToDouble(preferences.getLong("anchor_lat", 0L))
        set(value) = preferences.edit().putLong("anchor_lat", java.lang.Double.doubleToRawLongBits(value)).apply()

    var anchorLongitude: Double
        get() = java.lang.Double.longBitsToDouble(preferences.getLong("anchor_lng", 0L))
        set(value) = preferences.edit().putLong("anchor_lng", java.lang.Double.doubleToRawLongBits(value)).apply()

    var anchorSetAt: Long
        get() = preferences.getLong("anchor_set_at", 0L)
        set(value) = preferences.edit().putLong("anchor_set_at", value).apply()

    var lastUpdateCheckAt: Long
        get() = preferences.getLong("last_update_check_at", 0L)
        set(value) = preferences.edit().putLong("last_update_check_at", value).apply()

    var availableUpdateVersion: String?
        get() = preferences.getString("available_update_version", null)
        set(value) = preferences.edit().putString("available_update_version", value).apply()

    var availableUpdateUrl: String?
        get() = preferences.getString("available_update_url", null)
        set(value) = preferences.edit().putString("available_update_url", value).apply()

    fun hasCredentials(): Boolean = !deviceId.isNullOrBlank() && !deviceToken.isNullOrBlank()

    fun clearCredentials() {
        preferences.edit()
            .remove("device_id")
            .remove("device_token")
            .remove("connection_state")
            .remove("partner_feed")
            .remove("partner_location")
            .remove("pending_messages")
            .remove("location_sharing_enabled")
            .remove("invitation_code")
            .remove("invitation_expires_at")
            .remove("invitation_kind")
            .apply()
    }
}
