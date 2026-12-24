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
internal fun HistoryScreen(state: TongpinUiState, viewModel: TongpinViewModel, modifier: Modifier = Modifier) {
    val isSelf = state.historyScope == HistoryScope.SELF
    val events = (if (isSelf) state.ownEvents else state.feed.events)
        .filterNot { SystemApps.isIgnoredSystemApp(it.packageName) }
    LazyColumn(modifier.fillMaxSize().padding(horizontal = 18.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 20.dp, bottom = 28.dp)) {
        item {
            Column(Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(46.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.History, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(24.dp))
                    }
                    Column(Modifier.weight(1f).padding(start = 13.dp)) {
                        Text("动态记录", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                        Text("最近 24 小时的状态变化", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
                    }
                    IconButton(onClick = viewModel::refresh, enabled = !state.isBusy) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "刷新动态", tint = MaterialTheme.colorScheme.secondary)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModeButton("对方动态", !isSelf, Modifier.weight(1f)) { viewModel.chooseHistoryScope(HistoryScope.PARTNER) }
                    ModeButton("本机动态", isSelf, Modifier.weight(1f)) { viewModel.chooseHistoryScope(HistoryScope.SELF) }
                }
                Text("${events.size} 条", color = MaterialTheme.colorScheme.secondary, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
            }
        }
        if (events.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Outlined.History, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                        Text(if (isSelf) "还没有本机动态" else "还没有可回看的动态", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
                        Text(
                            if (isSelf) "开启实时共享后，当前设备的 App 使用与状态变化会显示在这里"
                            else "配对并开启共享后，最近 24 小时的状态会显示在这里",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 5.dp)
                        )
                    }
                }
            }
        }
        else items(events, key = { it.eventId ?: "${it.receivedAt}-${it.kind}-${it.deviceId.orEmpty()}" }) { event -> EventRow(event, detailed = true, modifier = Modifier.padding(vertical = 4.dp)) }
    }
}

@Composable
internal fun SettingsScreen(state: TongpinUiState, viewModel: TongpinViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showUnpair by remember { mutableStateOf(false) }
    var editedDeviceName by remember(state.deviceName) { mutableStateOf(state.deviceName) }
    val accessibilityEnabled = remember { mutableStateOf(AppCatalog.isAccessibilityEnabled(context)) }
    val batteryIgnored = remember { mutableStateOf(isBatteryOptimizationIgnored(context)) }
    val notificationEnabled = remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.inviteExpiresAt) {
        while (state.inviteExpiresAt > System.currentTimeMillis()) {
            now = System.currentTimeMillis()
            delay(1_000L)
        }
        now = System.currentTimeMillis()
    }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true || grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.toggleLocationSharing(true, granted)
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> notificationEnabled.value = granted }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessibilityEnabled.value = AppCatalog.isAccessibilityEnabled(context)
                batteryIgnored.value = isBatteryOptimizationIgnored(context)
                notificationEnabled.value = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LazyColumn(modifier.fillMaxSize().padding(horizontal = 18.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 20.dp, bottom = 28.dp)) {
        item {
            Column(Modifier.fillMaxWidth().padding(bottom = 18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Settings, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(25.dp))
                    }
                    Column(Modifier.weight(1f).padding(start = 13.dp)) {
                        Text("设置", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                        Text("${state.deviceName} · 已与 ${state.pairing.partner?.name ?: "对方"} 配对", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Shield, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Column(Modifier.padding(start = 10.dp)) {
                            Text("只和一个人共享", color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("数据通过已配对设备同步", color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f), fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                }
            }
            SettingCard {
                Column(Modifier.padding(vertical = 16.dp)) {
                    Text("设备名称", fontWeight = FontWeight.Bold)
                    Text("对象会在双设备和位置卡片里看到这个名称", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
                    OutlinedTextField(
                        value = editedDeviceName,
                        onValueChange = { editedDeviceName = it.take(24) },
                        singleLine = true,
                        label = { Text("例如：我的手机") },
                        leadingIcon = { Icon(Icons.Outlined.Devices, null) },
                        modifier = Modifier.fillMaxWidth().padding(top = 11.dp)
                    )
                    Button(
                        onClick = { viewModel.saveDeviceName(editedDeviceName) },
                        enabled = !state.isBusy && editedDeviceName.trim().isNotEmpty() && editedDeviceName.trim() != state.deviceName,
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                    ) {
                        Icon(Icons.Outlined.Check, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(7.dp))
                        Text("保存设备名称")
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            SettingCard {
                Column(Modifier.padding(vertical = 16.dp)) {
                    ServerUrlEditor(state, viewModel)
                }
            }
            Spacer(Modifier.height(14.dp))
            SettingCard {
                SettingRow(Icons.Outlined.Wifi, "实时共享", if (!Prefs.sharingEnabled) "已暂停" else connectionLabel(state.connectionState)) {
                    Switch(checked = Prefs.sharingEnabled, onCheckedChange = viewModel::toggleSharing)
                }
                HorizontalDivider()
                SettingRow(Icons.Outlined.Notifications, "通知提醒", if (notificationEnabled.value) "已允许实时提醒" else "建议开启，避免错过状态变化") {
                    TextButton(onClick = {
                        if (Build.VERSION.SDK_INT >= 33) notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }, enabled = Build.VERSION.SDK_INT >= 33) { Text(if (notificationEnabled.value) "管理" else "开启") }
                }
                HorizontalDivider()
                SettingRow(Icons.Outlined.Shield, "前台 App 读取", if (accessibilityEnabled.value) "已开启" else "需要开启") {
                    TextButton(onClick = {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }) { Text(if (accessibilityEnabled.value) "管理" else "开启") }
                }
                HorizontalDivider()
                SettingRow(Icons.Outlined.BatteryChargingFull, "后台运行", if (batteryIgnored.value) "不受电池优化影响" else "建议允许") {
                    TextButton(onClick = {
                        openBatterySettings(context)
                        batteryIgnored.value = isBatteryOptimizationIgnored(context)
                    }) { Text("管理") }
                }
                HorizontalDivider()
                SettingRow(
                    Icons.Outlined.LocationOn,
                    "位置共享",
                    when {
                        state.locationSharingEnabled && Prefs.stepsTodayCached >= 0 -> "正在记录最近位置 · 今日 ${Prefs.stepsTodayCached} 步"
                        state.locationSharingEnabled -> "正在记录最近位置"
                        else -> "默认关闭，需单独授权"
                    }
                ) {
                    if (state.locationSharingEnabled) {
                        Switch(checked = true, onCheckedChange = { viewModel.toggleLocationSharing(false, true) })
                    } else {
                        TextButton(onClick = {
                            locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACTIVITY_RECOGNITION))
                        }) { Text("开启") }
                    }
                }
                if (state.locationSharingEnabled) {
                    HorizontalDivider()
                    SettingRow(
                        Icons.Outlined.LocationOn,
                        "定位诊断",
                        buildString {
                            append(
                                when (Prefs.trackingModeName) {
                                    "IDLE" -> "静止省电"
                                    "FAST" -> "快速移动"
                                    "MOVING" -> "移动中"
                                    else -> "状态未知"
                                }
                            )
                            if (Prefs.lastFixAt > 0L) {
                                append(" · 定位 ${formatRelativeTime(Prefs.lastFixAt)}")
                                Prefs.lastFixProvider?.let { append(" ($it") }
                                if (Prefs.lastFixAccuracy >= 0f) append(" ±${Prefs.lastFixAccuracy.toInt()}m")
                                if (Prefs.lastFixProvider != null) append(")")
                            }
                            if (Prefs.lastLocationPublishedAt > 0L) {
                                append(" · 发布 ${formatRelativeTime(Prefs.lastLocationPublishedAt)}")
                            }
                        }
                    ) {}
                }
            }
            Spacer(Modifier.height(14.dp))
            SettingCard {
                Column(Modifier.padding(vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Devices, null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text("添加我的第二台设备", fontWeight = FontWeight.Medium)
                            Text("${state.pairing.memberDeviceCount}/2 台设备共享给同一个对象", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
                        }
                    }
                    if (state.pairing.canAddDevice) {
                        Spacer(Modifier.height(10.dp))
                        val deviceInviteExpired = state.inviteKind == "device" &&
                            !state.inviteCode.isNullOrBlank() &&
                            state.inviteExpiresAt in 1..now
                        if (state.inviteKind == "device" && !state.inviteCode.isNullOrBlank() && !deviceInviteExpired) {
                            Text("第二台设备输入这组配对码", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            Text(state.inviteCode.orEmpty(), fontSize = 28.sp, letterSpacing = 5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp).clickable {
                                val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("tongpin-code", state.inviteCode.orEmpty()))
                                android.widget.Toast.makeText(context, "已复制", android.widget.Toast.LENGTH_SHORT).show()
                            })
                            Text("点击码可复制 · 约剩 ${((state.inviteExpiresAt - now) / 60_000L).coerceAtLeast(0L)} 分钟", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            OutlinedButton(
                                onClick = viewModel::cancelInvitation,
                                enabled = !state.isCancellingInvitation && !state.isCreatingInvitation,
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                            ) {
                                Text(if (state.isCancellingInvitation) "正在取消…" else "取消设备码")
                            }
                        } else {
                            if (deviceInviteExpired) {
                                Text("设备码已过期，请重新生成", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                            }
                            if (state.inviteKind == "recovery" && !state.inviteCode.isNullOrBlank()) {
                                Text("已有恢复码在生效，设备码与恢复码同时只能存在一个；先取消恢复码再生成设备码", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                            }
                            OutlinedButton(
                                onClick = viewModel::createDeviceInvitation,
                                enabled = !state.isBusy && !state.isCreatingInvitation && !state.isCancellingInvitation && !(state.inviteKind == "recovery" && !state.inviteCode.isNullOrBlank()),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (state.creatingInviteKind == "device") {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.size(8.dp))
                                    Text("正在生成…")
                                } else {
                                    Icon(Icons.Outlined.Key, null)
                                    Spacer(Modifier.size(8.dp))
                                    Text(if (deviceInviteExpired) "重新生成设备码" else "生成设备码（给我的第二台设备）")
                                }
                            }
                        }
                    }
                    val request = state.pairing.pendingDeviceRequest
                    if (request != null) {
                        Spacer(Modifier.height(12.dp))
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp)) {
                                Text(if (request.kind == "recovery") "收到恢复配对请求（确认后旧设备将被撤销）" else "收到第二台设备请求", fontWeight = FontWeight.Medium)
                                Text(request.device.name, modifier = Modifier.padding(top = 3.dp))
                                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { viewModel.approveInvitation(request.invitationId, false) }, modifier = Modifier.weight(1f)) { Text("拒绝") }
                                    Button(onClick = { viewModel.approveInvitation(request.invitationId, true) }, modifier = Modifier.weight(1f)) { Text("确认") }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            SettingCard {
                Column(Modifier.padding(vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Key, null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text("配对恢复", fontWeight = FontWeight.Medium)
                            Text("对方卸载重装后，用恢复码找回之前的配对", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    val recoveryInviteExpired = state.inviteKind == "recovery" &&
                        !state.inviteCode.isNullOrBlank() && state.inviteExpiresAt in 1..now
                    if (state.inviteKind == "recovery" && !state.inviteCode.isNullOrBlank() && !recoveryInviteExpired) {
                        Text("让对方在新装的 App 里输入这组恢复码", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        Text(state.inviteCode.orEmpty(), fontSize = 28.sp, letterSpacing = 5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp).clickable {
                            val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("tongpin-code", state.inviteCode.orEmpty()))
                            android.widget.Toast.makeText(context, "已复制", android.widget.Toast.LENGTH_SHORT).show()
                        })
                        Text("点击码可复制 · 约剩 ${((state.inviteExpiresAt - now) / 60_000L).coerceAtLeast(0L)} 分钟，输入后还需你确认", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        OutlinedButton(
                            onClick = viewModel::cancelInvitation,
                            enabled = !state.isCancellingInvitation && !state.isCreatingInvitation,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        ) { Text(if (state.isCancellingInvitation) "正在取消…" else "取消恢复码") }
                    } else {
                        if (state.inviteKind == "device" && !state.inviteCode.isNullOrBlank()) {
                            Text("已有设备码在生效，恢复码与设备码同时只能存在一个；先取消设备码再生成恢复码", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                        }
                        OutlinedButton(
                            onClick = viewModel::createRecoveryInvitation,
                            enabled = !state.isBusy && !state.isCreatingInvitation && !state.isCancellingInvitation && !(state.inviteKind == "device" && !state.inviteCode.isNullOrBlank()),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (state.creatingInviteKind == "recovery") {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.size(8.dp))
                                Text("正在生成…")
                            } else {
                                Text("帮对方恢复配对（生成恢复码）")
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (!state.recoveryCode.isNullOrBlank()) {
                        Text("我的恢复码（只显示这一次，请保存好；重新生成会使旧码失效）", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        Text(state.recoveryCode.orEmpty(), fontSize = 20.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp).clickable {
                            val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("tongpin-recovery-code", state.recoveryCode.orEmpty()))
                            android.widget.Toast.makeText(context, "已复制", android.widget.Toast.LENGTH_SHORT).show()
                        })
                        Text("点击码可复制", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = viewModel::createRecoveryCode,
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    ) { Text(if (state.recoveryCode.isNullOrBlank()) "生成我的恢复码" else "重新生成我的恢复码") }
                    Text("两边都卸载时，各自输入自己的恢复码即可找回配对；恢复码用一次即失效。", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                }
            }
            Spacer(Modifier.height(14.dp))
            SettingCard {
                SettingRow(Icons.Outlined.PrivacyTip, "敏感 App", "对方只会看到“打开了私密 App”") {
                    TextButton(onClick = { viewModel.chooseTab(AppTab.PRIVACY) }) { Text("设置") }
                }
            }
            Spacer(Modifier.height(14.dp))
            SettingCard {
                SettingRow(
                    Icons.Outlined.Key,
                    "检查更新",
                    when {
                        state.isCheckingUpdate -> "正在检查…"
                        !state.updateVersion.isNullOrBlank() -> "有新版 ${state.updateVersion}（当前 ${BuildConfig.VERSION_NAME}）"
                        state.updateChecked -> "已是最新版 ${BuildConfig.VERSION_NAME}"
                        else -> "当前版本 ${BuildConfig.VERSION_NAME}"
                    }
                ) {
                    if (!state.updateVersion.isNullOrBlank() && !state.updateUrl.isNullOrBlank()) {
                        TextButton(onClick = {
                            runCatching {
                                context.startActivity(
                                    android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse(state.updateUrl)
                                    )
                                )
                            }
                        }) { Text("下载") }
                    } else {
                        TextButton(
                            onClick = { viewModel.checkUpdate(manual = true) },
                            enabled = !state.isCheckingUpdate
                        ) { Text("检查") }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            SettingCard {
                SettingRow(Icons.Outlined.Person, "重新配对", "解除后双方需要重新确认") {
                    TextButton(onClick = { showUnpair = true }) { Text("解除") }
                }
            }
            Spacer(Modifier.height(14.dp))
            var logExpanded by remember { mutableStateOf(false) }
            var logEnabled by remember { mutableStateOf(Prefs.logEnabled) }
            var logSize by remember { mutableStateOf(app.tongpin.live.data.AppLog.sizeBytes()) }
            SettingCard {
                Column(Modifier.padding(vertical = 6.dp)) {
                    Row(
                        Modifier.fillMaxWidth().clickable { logExpanded = !logExpanded },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Key, null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text("诊断日志", fontWeight = FontWeight.Medium)
                            Text("排查定位等问题时导出", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
                        }
                        Text(if (logExpanded) "收起" else "展开", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                    }
                    if (logExpanded) {
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("记录日志", Modifier.weight(1f))
                            Switch(checked = logEnabled, onCheckedChange = {
                                logEnabled = it
                                Prefs.logEnabled = it
                            })
                        }
                        Text("日志大小约 ${logSize / 1024} KB", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val file = app.tongpin.live.data.AppLog.file()
                                        if (file != null && file.exists()) {
                                            val uri = androidx.core.content.FileProvider.getUriForFile(
                                                context, "app.tongpin.live.fileprovider", file
                                            )
                                            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(android.content.Intent.createChooser(intent, "导出诊断日志"))
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("导出日志") }
                            OutlinedButton(
                                onClick = {
                                    app.tongpin.live.data.AppLog.clear()
                                    logSize = app.tongpin.live.data.AppLog.sizeBytes()
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("清理日志") }
                        }
                    }
                }
            }
            ErrorText(state.error)
        }
    }
    if (showUnpair) {
        AlertDialog(
            onDismissRequest = { showUnpair = false },
            title = { Text("解除配对？") },
            text = { Text("双方会停止实时播报，历史记录也会从服务器中断开。") },
            confirmButton = { TextButton(onClick = { showUnpair = false; viewModel.unpair() }) { Text("解除") } },
            dismissButton = { TextButton(onClick = { showUnpair = false }) { Text("取消") } }
        )
    }
}

