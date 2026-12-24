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
internal fun HomeScreen(
    feed: FeedState,
    ownEvents: List<StatusEvent>,
    ownDeviceName: String,
    location: LocationFeed,
    ownLocation: LocationFeed,
    connectionState: String,
    modifier: Modifier = Modifier,
    isRefreshing: Boolean,
    onRefreshData: () -> Unit,
    isLocationRefreshing: Boolean,
    onRefreshLocation: () -> Unit,
    onOpenMap: () -> Unit
) {
    val partner = feed.partner
    val status = feed.status
    val label = statusLabel(status)
    val devices = feed.devices.ifEmpty {
        partner?.let {
            listOf(
                PartnerDeviceStatus(
                    id = it.id,
                    name = it.name,
                    lastSeenAt = it.lastSeenAt,
                    batteryPercent = status?.batteryPercent,
                    isCharging = status?.isCharging,
                    currentAppName = status?.appName,
                    currentStatusKind = status?.kind,
                    screenState = status?.screenState ?: "unknown",
                    statusReceivedAt = status?.receivedAt ?: 0L,
                    isLocationSource = location.current != null
                )
            )
        }.orEmpty()
    }
    val onlineCount = devices.count { isRecentlyOnline(it.lastSeenAt) }
    val visibleEvents = feed.events.filterNot { SystemApps.isIgnoredSystemApp(it.packageName) }
    LazyColumn(modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 32.dp)) {
        item {
            HomeTopBar(partner, connectionState, isRefreshing, onRefreshData)
        }
        item {
            PresencePager(
                partner, status, label, devices, connectionState, ownEvents, ownDeviceName,
                movementLabel(location.points), movementLabel(ownLocation.points)
            )
        }
        item {
            Spacer(Modifier.height(14.dp))
            QuickStatsRow(devices, location, onlineCount)
        }
        item {
            Spacer(Modifier.height(24.dp))
            DeviceStatusPanel(devices)
        }
        item {
            Spacer(Modifier.height(24.dp))
            LocationSummaryCard(location, isLocationRefreshing, onRefreshLocation, onOpenMap)
        }
        item {
            Spacer(Modifier.height(26.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text("最近动态", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    Text("只保留最近 24 小时的实时变化", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
                }
                Text("${visibleEvents.size} 条", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
        }
        if (visibleEvents.isEmpty()) {
            item { EmptyState("对方的实时动态会出现在这里", Modifier.padding(horizontal = 18.dp)) }
        } else {
            items(visibleEvents.take(20), key = { it.eventId ?: "${it.receivedAt}-${it.kind}" }) { event ->
                EventRow(event, modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp))
            }
        }
    }
}

@Composable
internal fun QuickStatsRow(devices: List<PartnerDeviceStatus>, location: LocationFeed, onlineCount: Int) {
    val battery = devices.mapNotNull { it.batteryPercent }.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        QuickStatCard("在线设备", "$onlineCount/${devices.size.coerceAtLeast(1)}", Icons.Outlined.Wifi, MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
        QuickStatCard("平均电量", battery?.let { "$it%" } ?: "--", Icons.Outlined.BatteryFull, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
        QuickStatCard("定位状态", if (location.current == null) "未同步" else "已同步", Icons.Outlined.LocationOn, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
    }
}

@Composable
internal fun QuickStatCard(title: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, modifier: Modifier = Modifier) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(defaultElevation = 0.dp), modifier = modifier) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 13.dp)) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp))
            Text(value, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 9.dp))
            Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

internal data class MapDevice(
    val id: String,
    val name: String,
    val isSelf: Boolean,
    val current: LocationPoint?,
    val points: List<LocationPoint>,
    val batteryPercent: Int?,
    val isCharging: Boolean?,
    val online: Boolean
) {
    val color: Color get() = if (isSelf) Color(0xFF2E8B72) else Color(0xFFD95B53)
}

@Composable
internal fun MapModuleScreen(
    state: TongpinUiState,
    onRefreshLocation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val location = state.location
    val ownLocation = state.ownLocation
    val partnerDevices = state.feed.devices.ifEmpty {
        location.partner?.let {
            listOf(PartnerDeviceStatus(id = it.id, name = it.name, lastSeenAt = it.lastSeenAt))
        }.orEmpty()
    }
    val devices = buildList {
        partnerDevices.forEach { device ->
            val points = location.points.filter { it.deviceId == device.id }
            add(
                MapDevice(
                    id = device.id,
                    name = device.name,
                    isSelf = false,
                    current = points.maxByOrNull { it.recordedAt }
                        ?: location.current?.takeIf { it.deviceId == device.id },
                    points = points,
                    batteryPercent = device.batteryPercent,
                    isCharging = device.isCharging,
                    online = isRecentlyOnline(device.lastSeenAt)
                )
            )
        }
        if (isEmpty() && location.current != null) {
            add(
                MapDevice(
                    id = location.current.deviceId ?: "partner",
                    name = location.current.deviceName ?: location.partner?.name ?: "对方设备",
                    isSelf = false,
                    current = location.current,
                    points = location.points,
                    batteryPercent = null,
                    isCharging = null,
                    online = false
                )
            )
        }
        val ownStatus = state.ownEvents.firstOrNull()
        add(
            MapDevice(
                id = Prefs.deviceId ?: "self",
                name = state.deviceName,
                isSelf = true,
                current = ownLocation.current ?: ownLocation.points.maxByOrNull { it.recordedAt },
                points = ownLocation.points,
                batteryPercent = ownStatus?.batteryPercent,
                isCharging = ownStatus?.isCharging,
                online = state.connectionState == "connected"
            )
        )
    }
    val locatedDevices = devices.filter { it.current != null }
    // Selection state machine: null = both people framed; a device id =
    // single-person focus. Following is separate from selection so manually
    // panning the map does not lose the selection (or the route toggle).
    var selectedId by remember { mutableStateOf<String?>(null) }
    var following by remember { mutableStateOf(true) }
    var routeByDevice by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var notice by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(locatedDevices.map { it.id }) {
        if (selectedId != null && locatedDevices.none { it.id == selectedId }) {
            selectedId = null
            following = true
        }
    }
    val selected = devices.firstOrNull { it.id == selectedId }
    fun onDeviceTap(device: MapDevice) {
        if (device.current == null) {
            notice = "${device.name} 未共享位置"
            return
        }
        notice = null
        when {
            selectedId == device.id && following -> {
                // Tap again while following: deselect, back to both.
                selectedId = null
                following = true
            }
            selectedId == device.id -> following = true // recenter
            else -> {
                selectedId = device.id
                following = true
            }
        }
    }
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Map, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(23.dp))
            }
            Column(Modifier.weight(1f).padding(start = 13.dp)) {
                Text("位置地图", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                Text(
                    when {
                        locatedDevices.isEmpty() -> "等待位置共享"
                        selected != null -> "${selected.name} · 更新于 ${formatRelativeTime(selected.current?.receivedAt ?: 0L)}" +
                            (selected.current?.let { " · 精度 ${it.accuracy.toInt()} 米" } ?: "")
                        else -> "双人位置 · 点头像聚焦单人"
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 3.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onRefreshLocation,
                enabled = !state.isLocationRefreshing,
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(MaterialTheme.colorScheme.surface)
            ) {
                if (state.isLocationRefreshing) {
                    CircularProgressIndicator(modifier = Modifier.size(19.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Outlined.Refresh, contentDescription = "刷新定位")
                }
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            PartnerMap(
                devices = devices,
                selectedId = selectedId,
                following = following,
                showRoute = selectedId?.let { routeByDevice[it] == true } == true,
                onDeviceTap = ::onDeviceTap,
                onUserPan = { if (selectedId != null) following = false },
                modifier = Modifier.fillMaxSize()
            )
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                if (selected != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Row(
                            Modifier.clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.95f))
                                .clickable {
                                    routeByDevice = routeByDevice + (selected.id to !(routeByDevice[selected.id] == true))
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = routeByDevice[selected.id] == true,
                                onCheckedChange = { checked ->
                                    routeByDevice = routeByDevice + (selected.id to checked)
                                },
                                modifier = Modifier.size(22.dp)
                            )
                            Text("显示轨迹", color = Color(0xFF243B3B), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                if (notice != null) {
                    Text(
                        notice!!,
                        color = Color.White,
                        fontSize = 12.sp,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF172B2B).copy(alpha = 0.88f))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                        .background(Color.White.copy(alpha = 0.95f))
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MapDeviceListItem(
                        label = "双人",
                        initial = "双",
                        batteryPercent = null,
                        isCharging = null,
                        online = locatedDevices.isNotEmpty(),
                        selected = selectedId == null,
                        enabled = locatedDevices.isNotEmpty(),
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    ) {
                        selectedId = null
                        following = true
                        notice = null
                    }
                    devices.forEach { device ->
                        MapDeviceListItem(
                            label = if (device.isSelf) "我" else device.name,
                            initial = device.name.take(1).ifBlank { if (device.isSelf) "我" else "TA" },
                            batteryPercent = device.batteryPercent,
                            isCharging = device.isCharging,
                            online = device.online,
                            selected = selectedId == device.id,
                            enabled = device.current != null,
                            accent = device.color,
                            modifier = Modifier.weight(1f)
                        ) { onDeviceTap(device) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MapDeviceListItem(
    label: String,
    initial: String,
    batteryPercent: Int?,
    isCharging: Boolean?,
    online: Boolean,
    selected: Boolean,
    enabled: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp))
            .background(if (selected) accent.copy(alpha = 0.12f) else Color.Transparent)
            .clickable { onClick() }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.Center) {
            BatteryRingAvatar(
                initial = initial,
                batteryPercent = batteryPercent,
                accent = accent,
                enabled = enabled
            )
            if (isCharging == true) {
                Box(
                    Modifier.align(Alignment.BottomEnd).size(16.dp).clip(CircleShape)
                        .background(Color(0xFF2E8B72)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Bolt, null, tint = Color.White, modifier = Modifier.size(11.dp))
                }
            }
            Box(
                Modifier.align(Alignment.TopEnd).size(9.dp).clip(CircleShape)
                    .background(if (online) Color(0xFF2E8B72) else Color(0xFFB9C4C2))
            )
        }
        Text(
            label,
            color = if (enabled) Color(0xFF243B3B) else Color(0xFF9AA8A6),
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

/** Avatar with a battery progress ring: green above 30%, yellow 10-30%, red below 10%. */
@Composable
internal fun BatteryRingAvatar(
    initial: String,
    batteryPercent: Int?,
    accent: Color,
    enabled: Boolean
) {
    val ringColor = when {
        batteryPercent == null -> Color(0xFFD5DEDC)
        batteryPercent < 10 -> Color(0xFFE56B5D)
        batteryPercent <= 30 -> Color(0xFFE8A13A)
        else -> Color(0xFF2E8B72)
    }
    Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 4.dp.toPx()
            val inset = stroke / 2f
            drawArc(
                color = Color(0xFFE4ECEA),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke)
            )
            if (batteryPercent != null) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * batteryPercent.coerceIn(0, 100) / 100f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
                    style = Stroke(width = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                )
            }
        }
        Box(
            Modifier.size(40.dp).clip(CircleShape)
                .background(if (enabled) accent else Color(0xFFB9C4C2)),
            contentAlignment = Alignment.Center
        ) {
            Text(initial, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        }
    }
}

