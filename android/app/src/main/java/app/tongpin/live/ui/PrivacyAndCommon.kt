@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package app.tongpin.live.ui

import android.Manifest
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.util.LruCache
import androidx.compose.foundation.background
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.material3.Checkbox
import kotlinx.coroutines.Job
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryFull
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.TabletAndroid
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.tongpin.live.data.FeedState
import app.tongpin.live.data.LocationFeed
import app.tongpin.live.data.LocationPoint
import app.tongpin.live.data.PairingState
import app.tongpin.live.data.PartnerDeviceStatus
import app.tongpin.live.data.Prefs
import app.tongpin.live.data.SystemApps
import app.tongpin.live.data.StatusEvent
import app.tongpin.live.network.ApiClient
import app.tongpin.live.util.AppCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import app.tongpin.live.BuildConfig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PrivacyAppsScreen(state: TongpinUiState, viewModel: TongpinViewModel, modifier: Modifier = Modifier) {
    LazyColumn(modifier.fillMaxSize().padding(horizontal = 18.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 10.dp, bottom = 24.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { viewModel.chooseTab(AppTab.SETTINGS) }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回") }
                Column(Modifier.weight(1f)) {
                    Text("敏感 App", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("隐藏后只播报“打开了私密 App”", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
                Text("${state.hiddenPackages.size} 个已隐藏", color = MaterialTheme.colorScheme.secondary, fontSize = 12.sp)
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 12.dp)
            ) {
                Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.PrivacyTip, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(23.dp))
                    Text("开启后，对方不会看到具体 App 名称，只会看到私密状态。", color = MaterialTheme.colorScheme.onPrimaryContainer, fontSize = 12.sp, modifier = Modifier.padding(start = 10.dp))
                }
            }
        }
        if (state.installedApps.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Outlined.Apps, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                        Text("正在读取已安装 App", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 9.dp))
                        Text("请稍候，列表会自动出现", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        } else {
            items(state.installedApps, key = { it.packageName }) { app ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surface).padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                        Text(app.label.take(1), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(app.label, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(app.packageName, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                    }
                    Switch(app.packageName in state.hiddenPackages, { viewModel.toggleHidden(app.packageName, it) })
                }
            }
        }
    }
}

@Composable
internal fun EventRow(event: StatusEvent, modifier: Modifier = Modifier, detailed: Boolean = false) {
    val source = when {
        detailed && !event.deviceName.isNullOrBlank() && !event.packageName.isNullOrBlank() -> "${event.deviceName} · ${event.packageName}"
        !event.deviceName.isNullOrBlank() -> event.deviceName
        detailed -> event.packageName.orEmpty()
        else -> ""
    }
    val eventColor = if (event.kind == "foreground_app") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
    Row(modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(28.dp)) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(eventColor))
            Box(Modifier.width(2.dp).height(42.dp).background(eventColor.copy(alpha = 0.18f)))
        }
        Row(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surface).padding(horizontal = 13.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(35.dp).clip(RoundedCornerShape(12.dp)).background(eventColor.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                Icon(if (event.kind == "screen_locked") Icons.Outlined.Lock else Icons.Outlined.AccessTime, null, tint = eventColor, modifier = Modifier.size(18.dp))
            }
            Column(Modifier.weight(1f).padding(start = 11.dp)) {
                Text(statusLabel(event), fontWeight = FontWeight.SemiBold)
                if (source.isNotBlank()) Text(source, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
            }
            Text(formatRelativeTime(event.receivedAt), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
        }
    }
}

@Composable
internal fun ServerUrlEditor(
    state: TongpinUiState,
    viewModel: TongpinViewModel,
    onSaved: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var draft by remember(state.serverBaseUrl) { mutableStateOf(state.serverBaseUrl) }
    var testMessage by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }
    val normalized = viewModel.normalizeServerUrl(draft)
    val changed = normalized != null && normalized != state.serverBaseUrl

    Text("服务端地址", fontWeight = FontWeight.Bold)
    Text("可输入域名或完整 HTTPS 地址，默认 ${BuildConfig.SERVER_BASE_URL}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
    OutlinedTextField(
        value = draft,
        onValueChange = { draft = it; testMessage = null },
        singleLine = true,
        label = { Text("例如 tongpin.example.com") },
        leadingIcon = { Icon(Icons.Outlined.Language, null) },
        modifier = Modifier.fillMaxWidth().padding(top = 11.dp)
    )
    if (normalized != null && normalized != draft.trim()) {
        Text("将保存为：$normalized", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
    }
    if (normalized == null && draft.isNotBlank()) {
        Text("仅支持 HTTPS 地址，请输入有效域名或 URL", color = MaterialTheme.colorScheme.error, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
    }
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { viewModel.saveServerBaseUrl(draft); testMessage = null; onSaved() },
            enabled = changed && !state.isBusy,
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Outlined.Check, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            Text("保存地址")
        }
        OutlinedButton(
            onClick = { draft = BuildConfig.SERVER_BASE_URL; testMessage = null },
            enabled = draft != BuildConfig.SERVER_BASE_URL,
            modifier = Modifier.weight(1f)
        ) { Text("恢复默认") }
    }
    OutlinedButton(
        onClick = {
            testing = true
            testMessage = null
            scope.launch {
                runCatching { viewModel.testServerBaseUrl(draft) }
                    .onSuccess { testMessage = "测试成功：$it" }
                    .onFailure { testMessage = "连接失败：${it.message ?: "请检查地址或网络"}" }
                testing = false
            }
        },
        enabled = normalized != null && !testing,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
    ) {
        if (testing) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            Spacer(Modifier.size(8.dp))
        } else {
            Icon(Icons.Outlined.Wifi, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
        }
        Text("测试连接")
    }
    testMessage?.let {
        Text(
            it,
            color = if (it.startsWith("测试成功")) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
    Text("切换地址会清除本机配对信息，双方需重新配对。", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
}

@Composable
internal fun SettingCard(content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(22.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 16.dp)) { content() }
    }
}

@Composable
internal fun SettingRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, action: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
        }
        action()
    }
}

@Composable
internal fun ModeButton(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    if (selected) Button(onClick, modifier = modifier) { Text(text) }
    else OutlinedButton(onClick, modifier = modifier) { Text(text) }
}

@Composable
internal fun StatusMark(color: Color = MaterialTheme.colorScheme.primary) {
    Box(Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(color.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
        Text("同", color = color, fontSize = 28.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun LiveDot(light: Boolean = false, label: String = "实时") {
    val dotColor = if (!light) MaterialTheme.colorScheme.secondary else when (label) {
        "已离线" -> Color(0xFFFFA28F)
        "重连中" -> Color(0xFFFFD28A)
        else -> Color(0xFF8BE1C4)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(dotColor))
        Text(" $label", color = dotColor, fontSize = 12.sp)
    }
}

@Composable
internal fun EmptyState(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.AccessTime, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
        }
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(start = 10.dp))
    }
}

@Composable
internal fun ErrorText(error: String?) {
    if (!error.isNullOrBlank()) Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 14.dp))
}

/**
 * Playful movement label inferred from the two most recent location points.
 * Only shown while actually moving and the fix is fresh, so a stale point
 * never claims someone is driving.
 */
/** Route shows today only (device local date), never yesterday's tail. */
internal fun todayPoints(points: List<LocationPoint>): List<LocationPoint> {
    val cal = java.util.Calendar.getInstance()
    cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
    cal.set(java.util.Calendar.MINUTE, 0)
    cal.set(java.util.Calendar.SECOND, 0)
    cal.set(java.util.Calendar.MILLISECOND, 0)
    val startOfToday = cal.timeInMillis
    return points.filter { it.recordedAt >= startOfToday }
}

internal fun movementLabel(points: List<LocationPoint>): String? {
    val sorted = points.sortedByDescending { it.recordedAt }
    val latest = sorted.firstOrNull() ?: return null
    val now = System.currentTimeMillis()
    if (now - latest.receivedAt > 10 * 60_000L) return null
    // Compare against the oldest point within 15 min that is far enough away,
    // so a fresh foreground point close to the previous one does not hide movement.
    val window = sorted.filter { latest.recordedAt - it.recordedAt in 20_000L..15 * 60_000L }
    val previous = window.lastOrNull { haversineMeters(it, latest) >= 80 } ?: return null
    val dtSeconds = (latest.recordedAt - previous.recordedAt) / 1000.0
    val distance = haversineMeters(previous, latest)
    val speed = distance / dtSeconds
    return when {
        speed >= 8.0 -> "🚗 快速移动中"
        speed >= 3.0 -> "🚲 可能在骑行"
        speed >= 0.7 -> "🚶 正在走动"
        else -> null
    }
}

internal fun haversineMeters(a: LocationPoint, b: LocationPoint): Double {
    val earthRadius = 6_378_137.0
    val dLat = Math.toRadians(b.latitude - a.latitude)
    val dLng = Math.toRadians(b.longitude - a.longitude)
    val lat1 = Math.toRadians(a.latitude)
    val lat2 = Math.toRadians(b.latitude)
    val h = kotlin.math.sin(dLat / 2) * kotlin.math.sin(dLat / 2) +
        kotlin.math.cos(lat1) * kotlin.math.cos(lat2) *
        kotlin.math.sin(dLng / 2) * kotlin.math.sin(dLng / 2)
    return 2 * earthRadius * kotlin.math.asin(kotlin.math.sqrt(h))
}

/** Friendly text when there is no app name to show. */
internal fun friendlyStatusText(event: StatusEvent?): String = when (event?.kind) {
    "screen_locked" -> "手机已锁屏"
    "screen_on" -> "手机刚刚亮屏"
    "sharing_paused" -> "暂时暂停共享"
    "private_app" -> "私密 App"
    "foreground_app" -> "一个应用"
    else -> "当前什么也没做"
}

internal fun statusLabel(event: StatusEvent?): String = when (event?.kind) {
    "foreground_app" -> "打开了 ${event.appName ?: "某个 App"}"
    "private_app" -> "打开了 ${event.appName ?: "私密 App"}"
    "screen_locked" -> "手机已锁屏"
    "screen_on" -> "手机刚刚亮屏"
    "sharing_paused" -> "暂时暂停共享"
    else -> "等待实时状态"
}

internal fun statusDuration(event: StatusEvent?, now: Long = System.currentTimeMillis()): String {
    if (event == null || event.startedAt <= 0) return "等待同步"
    val minutes = ((now - event.startedAt) / 60_000L).coerceAtLeast(0)
    return if (minutes < 1) "刚刚开始" else "已持续 ${minutes} 分钟"
}

internal fun formatTime(timestamp: Long): String {
    if (timestamp <= 0) return "--"
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
}

internal fun formatRelativeTime(timestamp: Long): String {
    if (timestamp <= 0) return "暂无记录"
    val seconds = ((System.currentTimeMillis() - timestamp) / 1_000L).coerceAtLeast(0L)
    return when {
        seconds < 10 -> "刚刚"
        seconds < 60 -> "${seconds}秒前"
        seconds < 3_600 -> "${seconds / 60}分钟前"
        seconds < 86_400 -> "${seconds / 3_600}小时前"
        else -> "${seconds / 86_400}天前"
    }
}

internal fun isRecentlyOnline(timestamp: Long): Boolean = timestamp > 0L && System.currentTimeMillis() - timestamp <= 150_000L

internal fun connectionLabel(state: String): String = when (state) {
    "connected" -> "实时"
    "connecting" -> "重连中"
    "disconnected" -> "已离线"
    "disabled" -> "已暂停"
    else -> "连接中"
}

internal fun formatCoordinate(value: Double): String = String.format(Locale.getDefault(), "%.5f", value)

internal fun isBatteryOptimizationIgnored(context: Context): Boolean {
    val manager = context.getSystemService(PowerManager::class.java)
    return manager.isIgnoringBatteryOptimizations(context.packageName)
}

@SuppressLint("BatteryLife")
internal fun openBatterySettings(context: Context) {
    val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
        data = Uri.parse("package:${context.packageName}")
    }
    runCatching { context.startActivity(direct) }.onFailure {
        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }
}
