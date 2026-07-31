package app.tongpin.live

import android.app.Application
import app.tongpin.live.data.Prefs
import app.tongpin.live.network.ApiClient

class TongpinApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        ApiClient.init(this)
    }
}
