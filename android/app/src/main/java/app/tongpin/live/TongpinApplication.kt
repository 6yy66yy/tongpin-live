package app.tongpin.live

import android.app.Application
import app.tongpin.live.data.AppLog
import app.tongpin.live.data.Prefs
import app.tongpin.live.network.ApiClient

class TongpinApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        AppLog.init(this)
        AppLog.log("app", "start v${BuildConfig.VERSION_NAME}")
        if (Prefs.serverBaseUrl == null) {
            // 首次从内置地址升级：旧设备凭据绑定在原服务端，需要重新配对
            if (Prefs.hasCredentials()) Prefs.clearCredentials()
            Prefs.serverBaseUrl = BuildConfig.SERVER_BASE_URL
        }
        ApiClient.init(this)
        if (Prefs.locationSharingEnabled) {
            app.tongpin.live.service.LocationWatchdogReceiver.schedule(this)
        }
    }
}
