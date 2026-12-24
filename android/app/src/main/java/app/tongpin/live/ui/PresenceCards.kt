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
internal fun HomeTopBar(
    partner: app.tongpin.live.data.DeviceSummary?,
    connectionState: String,
    isRefreshing: Boolean,
    onRefresh: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(15.dp)).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
            Text("同", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
        }
        Column(Modifier.weight(1f).padding(start = 11.dp)) {
            Text("同频", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
            Text(
                if (partner == null) "等待对象加入陪伴" else "和 ${partner.name} 保持实时同步",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        StatusPill(connectionLabel(connectionState), connectionState == "connected")
        Spacer(Modifier.width(7.dp))
        IconButton(onClick = onRefresh, enabled = !isRefreshing, modifier = Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface)) {
            if (isRefreshing) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            } else {
                Icon(Icons.Outlined.Refresh, contentDescription = "刷新同步", tint = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
internal fun PresencePager(
    partner: app.tongpin.live.data.DeviceSummary?,
    status: StatusEvent?,
    label: String,
    devices: List<PartnerDeviceStatus>,
    connectionState: String,
    ownEvents: List<StatusEvent>,
    ownDeviceName: String,
    partnerMovement: String?,
    ownMovement: String?
) {
    // Swipe right to see your own presence card: what the partner sees of you.
    val pagerState = rememberPagerState(pageCount = { 2 })
    Column {
        HorizontalPager(state = pagerState) { page ->
            if (page == 0) {
                PresenceHero(partner, status, label, devices, connectionState, partnerMovement)
            } else {
                SelfPresenceHero(ownEvents, ownDeviceName, connectionState, ownMovement)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(2) { index ->
                val selected = pagerState.currentPage == index
                Box(
                    Modifier.padding(horizontal = 3.dp)
                        .size(width = if (selected) 16.dp else 6.dp, height = 6.dp)
                        .clip(CircleShape)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                        )
                )
            }
        }
    }
}

@Composable
internal fun SelfPresenceHero(
    ownEvents: List<StatusEvent>,
    ownDeviceName: String,
    connectionState: String,
    movement: String?
) {
    val hero = Color(0xFF17302A)
    val accent = Color(0xFF83D6C4)
    val mint = Color(0xFF83D6C4)
    val status = ownEvents.firstOrNull { !SystemApps.isIgnoredSystemApp(it.packageName) }
    val sharing = Prefs.sharingEnabled
    var statusClock by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(status?.eventId, status?.startedAt) {
        while (status != null) {
            statusClock = System.currentTimeMillis()
            delay(30_000L)
        }
    }
    Card(colors = CardDefaults.cardColors(containerColor = hero), shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(18.dp)).background(accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                    Text(ownDeviceName.take(1).ifBlank { "我" }, color = accent, fontWeight = FontWeight.ExtraBold, fontSize = 23.sp)
                }
                Column(Modifier.weight(1f).padding(start = 13.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("我的此刻 · 对方看到的我", color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        if (movement != null) {
                            Text(
                                movement,
                                color = Color(0xFF17302A),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(start = 8.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(accent)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(ownDeviceName, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Box(Modifier.size(9.dp).clip(CircleShape).background(if (connectionState == "connected") mint else Color(0xFFFFC16E)))
                    Text(connectionLabel(connectionState), color = Color.White.copy(alpha = 0.66f), fontSize = 10.sp, modifier = Modifier.padding(top = 5.dp))
                }
            }
            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = 0.08f)).padding(15.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(54.dp).clip(RoundedCornerShape(17.dp)).background(accent.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                        Icon(if (status?.kind == "screen_locked") Icons.Outlined.Lock else Icons.Outlined.AccessTime, null, tint = accent, modifier = Modifier.size(25.dp))
                    }
                    Column(Modifier.weight(1f).padding(start = 13.dp)) {
                        Text(
                            when {
                                !sharing -> "共享已暂停"
                                status == null -> "等待状态上报"
                                status.appName != null -> "当前正在使用"
                                else -> "当前状态"
                            },
                            color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp
                        )
                        Text(
                            when {
                                !sharing -> "对方看不到你的状态"
                                status == null -> "开启共享后即可看到"
                                else -> status.appName ?: friendlyStatusText(status)
                            },
                            color = Color.White.copy(alpha = if (sharing) 1f else 0.55f),
                            fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp)
                        )
                        Text(
                            if (status == null) "暂无本机动态"
                            else "更新于 ${formatRelativeTime(status.receivedAt)} · ${statusDuration(status, statusClock)}",
                            color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                HeroMetric(
                    status?.batteryPercent?.let { if (status.isCharging == true) "$it% 充电中" else "$it%" } ?: "--",
                    "本机电量"
                )
                HeroMetricDivider()
                HeroMetric(if (sharing) "已开启" else "已暂停", "实时共享")
                HeroMetricDivider()
                HeroMetric(if (Prefs.locationSharingEnabled) "已开启" else "未开启", "位置共享")
            }
        }
    }
}

@Composable
internal fun PresenceHero(
    partner: app.tongpin.live.data.DeviceSummary?,
    status: StatusEvent?,
    label: String,
    devices: List<PartnerDeviceStatus>,
    connectionState: String,
    movement: String?
) {
    val hero = Color(0xFF172C36)
    val accent = Color(0xFFFF9A86)
    val mint = Color(0xFF83D6C4)
    val appName = status?.appName
    var statusClock by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(status?.eventId, status?.startedAt) {
        while (status != null) {
            statusClock = System.currentTimeMillis()
            delay(30_000L)
        }
    }
    val partnerOnline = devices.any { isRecentlyOnline(it.lastSeenAt) }
    val locationSource = devices.firstOrNull { it.isLocationSource }?.name ?: "未开启"
    val batteries = devices.mapNotNull { it.batteryPercent }
    val batterySummary = if (batteries.isEmpty()) "--" else "${batteries.sum() / batteries.size}%" +
        if (devices.any { it.isCharging == true }) " 充电中" else ""
    Card(colors = CardDefaults.cardColors(containerColor = hero), shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(18.dp)).background(accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                    Text((partner?.name ?: "对方").take(1), color = accent, fontWeight = FontWeight.ExtraBold, fontSize = 23.sp)
                }
                Column(Modifier.weight(1f).padding(start = 13.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("TA 的此刻", color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        if (movement != null && partnerOnline) {
                            Text(
                                movement,
                                color = Color(0xFF172C36),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(start = 8.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(accent)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(partner?.name ?: "等待对象上线", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Box(Modifier.size(9.dp).clip(CircleShape).background(if (connectionState == "connected") mint else Color(0xFFFFC16E)))
                    Text(connectionLabel(connectionState), color = Color.White.copy(alpha = 0.66f), fontSize = 10.sp, modifier = Modifier.padding(top = 5.dp))
                }
            }
            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = 0.08f)).padding(15.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(54.dp).clip(RoundedCornerShape(17.dp)).background(accent.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                        Icon(if (status?.kind == "screen_locked") Icons.Outlined.Lock else Icons.Outlined.AccessTime, null, tint = accent, modifier = Modifier.size(25.dp))
                    }
                    Column(Modifier.weight(1f).padding(start = 13.dp)) {
                        Text(
                            when {
                                status == null -> "等待实时状态"
                                !partnerOnline -> "最后状态 · 对方已离线"
                                appName != null -> "当前正在使用"
                                else -> "当前状态"
                            },
                            color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp
                        )
                        Text(if (status == null) "打开共享后即可看到" else appName ?: friendlyStatusText(status), color = Color.White.copy(alpha = if (partnerOnline) 1f else 0.55f), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
                        Text(
                            when {
                                status == null -> "等待对方设备上线"
                                partnerOnline -> "更新于 ${formatRelativeTime(status.receivedAt)} · ${statusDuration(status, statusClock)}"
                                else -> "更新于 ${formatRelativeTime(status.receivedAt)} · 离线前的最后状态"
                            },
                            color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                HeroMetric("${devices.size}", "台设备")
                HeroMetricDivider()
                HeroMetric(batterySummary, "平均电量")
                HeroMetricDivider()
                HeroMetric(locationSource, "定位来源")
            }
        }
    }
}

@Composable
internal fun RowScope.HeroMetric(value: String, label: String) {
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, color = Color.White.copy(alpha = 0.58f), fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
internal fun HeroMetricDivider() {
    Box(Modifier.size(width = 1.dp, height = 28.dp).background(Color.White.copy(alpha = 0.16f)))
}

@Composable
internal fun DeviceStatusPanel(devices: List<PartnerDeviceStatus>) {
    Column(Modifier.padding(horizontal = 18.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("TA 的设备", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Text("手机、平板和定位来源", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
            }
            StatusPill(if (devices.isEmpty()) "等待设备" else "${devices.count { isRecentlyOnline(it.lastSeenAt) }}/${devices.size} 在线", devices.any { isRecentlyOnline(it.lastSeenAt) })
        }
        Spacer(Modifier.height(12.dp))
        if (devices.isEmpty()) {
            EmptyState("还没有收到对方的设备状态")
        } else {
            devices.forEachIndexed { index, device ->
                DeviceStatusCard(device)
                if (index < devices.lastIndex) Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
internal fun DeviceStatusCard(device: PartnerDeviceStatus) {
    val online = isRecentlyOnline(device.lastSeenAt)
    val appName = device.currentAppName ?: when (device.currentStatusKind) {
        "screen_locked" -> "手机已锁屏"
        "screen_on" -> "手机刚刚亮屏"
        "sharing_paused" -> "暂时暂停共享"
        "private_app" -> "私密 App"
        else -> "当前什么也没做"
    }
    val battery = device.batteryPercent
    val batteryProgress = (battery ?: 0).coerceIn(0, 100) / 100f
    val batteryColor = when {
        battery == null -> MaterialTheme.colorScheme.outline
        battery <= 20 -> Color(0xFFE56B5D)
        device.isCharging == true -> Color(0xFF2E8B72)
        else -> Color(0xFF4976B8)
    }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(22.dp), elevation = CardDefaults.cardElevation(defaultElevation = 0.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(if (deviceIcon(device.name) == Icons.Outlined.TabletAndroid) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                    Icon(deviceIcon(device.name), null, tint = if (deviceIcon(device.name) == Icons.Outlined.TabletAndroid) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(device.name, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (online) "在线 · ${formatRelativeTime(device.lastSeenAt)}" else "最后在线 ${formatRelativeTime(device.lastSeenAt)}", color = if (online) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
                }
                StatusPill(if (online) "实时" else "离线", online)
            }
            Row(Modifier.fillMaxWidth().padding(top = 15.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1.18f).clip(RoundedCornerShape(17.dp)).background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.58f)).padding(horizontal = 12.dp, vertical = 12.dp)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.AccessTime, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                            Text("正在使用", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.padding(start = 6.dp))
                        }
                        Text(appName, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 7.dp))
                        Text(formatRelativeTime(device.statusReceivedAt), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, modifier = Modifier.padding(top = 3.dp))
                    }
                }
                Box(Modifier.weight(0.82f).clip(RoundedCornerShape(17.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 12.dp, vertical = 12.dp)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (device.isCharging == true) Icons.Outlined.BatteryChargingFull else Icons.Outlined.BatteryFull, null, tint = batteryColor, modifier = Modifier.size(17.dp))
                            Text("电量", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.padding(start = 6.dp))
                        }
                        Text(if (battery == null) "--" else "$battery%", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, modifier = Modifier.padding(top = 5.dp))
                        Text(if (device.isCharging == true) "充电中" else "更新 ${formatRelativeTime(device.batteryUpdatedAt)}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
            LinearProgressIndicator(progress = { batteryProgress }, color = batteryColor, trackColor = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth().padding(top = 11.dp).height(6.dp).clip(RoundedCornerShape(50)))
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Wifi, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Text(if (online) "连接稳定" else "等待设备上线", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.padding(start = 5.dp))
                if (device.stepsToday != null) {
                    Icon(Icons.Outlined.DirectionsWalk, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp).padding(start = 10.dp))
                    Text("今日 ${device.stepsToday} 步", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.padding(start = 5.dp))
                }
                Spacer(Modifier.weight(1f))
                if (device.isLocationSource) {
                    Icon(Icons.Outlined.LocationOn, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(15.dp))
                    Text("当前定位来源", color = MaterialTheme.colorScheme.secondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp))
                } else {
                    Text("未提供定位", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
internal fun StatusPill(text: String, active: Boolean) {
    Row(
        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (active) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(if (active) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline))
        Text(text, color = if (active) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.padding(start = 5.dp))
    }
}

internal fun deviceIcon(name: String): androidx.compose.ui.graphics.vector.ImageVector = if (
    name.contains("平板") || name.contains("Pad", ignoreCase = true) || name.contains("tablet", ignoreCase = true)
) Icons.Outlined.TabletAndroid else Icons.Outlined.PhoneAndroid

@Composable
internal fun LocationSummaryCard(
    location: LocationFeed,
    isRefreshing: Boolean,
    onRefreshLocation: () -> Unit,
    onOpenMap: () -> Unit
) {
    val current = location.current
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1C3440)), shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(defaultElevation = 5.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(18.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(9.dp).clip(CircleShape).background(if (current == null) Color(0xFFFFC16E) else Color(0xFF83D6C4)))
                        Text("位置共享", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 8.dp))
                    }
                    Text(if (current == null) "对方尚未开启位置共享" else "${current.deviceName ?: location.partner?.name ?: "对方设备"} · ${formatRelativeTime(current.receivedAt)}", color = Color.White.copy(alpha = 0.64f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                }
                IconButton(onClick = onRefreshLocation, enabled = !isRefreshing, modifier = Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(Color.White.copy(alpha = 0.1f))) {
                    if (isRefreshing) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp) else Icon(Icons.Outlined.Refresh, contentDescription = "刷新定位", tint = Color.White, modifier = Modifier.size(19.dp))
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LocationFact("坐标", current?.let { "${formatCoordinate(it.latitude)}\n${formatCoordinate(it.longitude)}" } ?: "等待同步")
                LocationFact("精度", current?.let { "约 ${it.accuracy.toInt()} 米" } ?: "--")
                LocationFact("记录", if (location.points.isEmpty()) "暂无" else "${location.points.size} 个点")
            }
            Button(onClick = onOpenMap, modifier = Modifier.fillMaxWidth().padding(top = 16.dp).height(48.dp), shape = RoundedCornerShape(14.dp), colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)) {
                Icon(Icons.Outlined.Map, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("打开地图", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun RowScope.LocationFact(title: String, value: String) {
    Column(Modifier.weight(1f).clip(RoundedCornerShape(15.dp)).background(Color.White.copy(alpha = 0.08f)).padding(horizontal = 10.dp, vertical = 10.dp)) {
        Text(title, color = Color.White.copy(alpha = 0.55f), fontSize = 10.sp)
        Text(value, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.dp))
    }
}

@Composable
internal fun StatusSummaryCard(status: StatusEvent?, label: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(if (status?.kind == "screen_locked") Icons.Outlined.Lock else Icons.Outlined.AccessTime, null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(label, fontWeight = FontWeight.Bold)
                Text(statusDuration(status), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("最近同步", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                Text(formatTime(status?.receivedAt ?: 0L), fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

/**
 * AMap tiles have no dark style, so dark mode recolors them:
 * invert + 180-degree hue rotation keeps roads/water hues plausible
 * on a dark background (the standard dark-map filter trick).
 */
