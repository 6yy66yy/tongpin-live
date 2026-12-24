package app.tongpin.live

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import app.tongpin.live.service.LocationSharingService
import app.tongpin.live.service.RealtimeService
import app.tongpin.live.ui.TongpinRoot
import app.tongpin.live.ui.TongpinTheme
import app.tongpin.live.ui.TongpinViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: TongpinViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TongpinTheme {
                val context = LocalContext.current
                DisposableEffect(Unit) {
                    val receiver = object : BroadcastReceiver() {
                        override fun onReceive(context: Context, intent: Intent) {
                            viewModel.onRealtimeUpdate(intent.getStringExtra(RealtimeService.EXTRA_UPDATE_TYPE))
                        }
                    }
                    val filter = IntentFilter(RealtimeService.ACTION_PARTNER_UPDATE)
                    ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
                    onDispose { runCatching { context.unregisterReceiver(receiver) } }
                }
                val state by viewModel.state.collectAsState()
                TongpinRoot(state, viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
        LocationSharingService.requestImmediateIfStale(this)
    }
}
