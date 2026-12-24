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
fun TongpinRoot(state: TongpinUiState, viewModel: TongpinViewModel) {
    val pairing = state.pairing
    val hasCredentials = Prefs.hasCredentials()
    if (state.inviteExpired && pairing.state != "paired") {
        InviteScreen(state, viewModel)
    } else if (!hasCredentials || pairing.state == "unpaired") {
        SetupScreen(state, viewModel)
    } else if (pairing.state == "waiting" || (pairing.state == "pending" && pairing.role == "owner")) {
        InviteScreen(state, viewModel)
    } else if (pairing.state == "pending") {
        PendingScreen(state, viewModel)
    } else {
        MainScaffold(state, viewModel)
    }
}

@Composable
internal fun SetupScreen(state: TongpinUiState, viewModel: TongpinViewModel) {
    var createMode by remember { mutableStateOf(true) }
    var code by remember { mutableStateOf("") }
    var showServerSettings by remember { mutableStateOf(false) }
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 22.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Top
        ) {
            Spacer(Modifier.height(28.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusMark()
                Column(Modifier.padding(start = 14.dp)) {
                    Text("同频", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                    Text("只和一个人分享此刻", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(20.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text("两个人的实时状态面板", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text("正在使用的 App、双设备电量和位置，只对你们两个人可见。", color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f), fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(18.dp)) {
                    Text("连接你的设备", fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = state.deviceName,
                        onValueChange = viewModel::setDeviceName,
                        label = { Text("这台设备的名称") },
                        leadingIcon = { Icon(Icons.Outlined.Devices, null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                    )
                    Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModeButton("创建配对码", createMode, Modifier.weight(1f)) { createMode = true }
                        ModeButton("输入配对码", !createMode, Modifier.weight(1f)) { createMode = false }
                    }
                    Spacer(Modifier.height(14.dp))
                    if (createMode) {
                        Button(
                            onClick = viewModel::createInvitation,
                            enabled = !state.isBusy && !state.isCreatingInvitation,
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) {
                            if (state.isCreatingInvitation) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.size(8.dp))
                                Text("正在生成…")
                            } else {
                                Icon(Icons.Outlined.Key, null)
                                Spacer(Modifier.size(8.dp))
                                Text("生成一次性配对码")
                            }
                        }
                        Text("配对码 10 分钟内有效，输入后还需你确认。", modifier = Modifier.padding(top = 10.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    } else {
                        OutlinedTextField(
                            value = code,
                            onValueChange = { code = it.filter { c -> c.isLetterOrDigit() || c == '-' }.take(24) },
                            label = { Text("8 位配对码 / 恢复码") },
                            leadingIcon = { Icon(Icons.Outlined.Key, null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { viewModel.joinInvitation(code) },
                            enabled = !state.isBusy && !state.isJoiningInvitation &&
                                (code.filter(Char::isDigit).length == 8 || code.filter(Char::isLetterOrDigit).length == 20),
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) {
                            if (state.isJoiningInvitation) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.size(8.dp))
                                Text("正在提交…")
                            } else {
                                Icon(Icons.Outlined.Check, null)
                                Spacer(Modifier.size(8.dp))
                                Text("提交配对 / 恢复请求")
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(18.dp)) {
                    Row(
                        Modifier.fillMaxWidth().clickable { showServerSettings = !showServerSettings },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Language, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
                        Column(Modifier.weight(1f).padding(start = 10.dp)) {
                            Text("服务端地址", fontWeight = FontWeight.Bold)
                            Text(state.serverBaseUrl, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                        }
                        Text(if (showServerSettings) "收起" else "修改", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                    if (showServerSettings) {
                        HorizontalDivider(Modifier.padding(vertical = 12.dp))
                        ServerUrlEditor(state, viewModel) { showServerSettings = false }
                    }
                }
            }
            ErrorText(state.error)
            if (state.isBusy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 16.dp))
            Text("版本 ${BuildConfig.VERSION_NAME} · 端到端仅限配对双方", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.padding(top = 12.dp))
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
internal fun InviteScreen(state: TongpinUiState, viewModel: TongpinViewModel) {
    val clipboard = LocalClipboardManager.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.inviteExpiresAt) {
        while (state.inviteExpiresAt > System.currentTimeMillis()) {
            now = System.currentTimeMillis()
            delay(1_000L)
        }
        now = System.currentTimeMillis()
    }
    val expiresIn = ((state.inviteExpiresAt - now) / 60_000L).coerceAtLeast(0L)
    // Expired either because the server already told us so (inviteExpired) or because
    // the local countdown reached zero while the final poll is still in flight.
    val isExpired = state.inviteExpired || (state.inviteExpiresAt in 1..now)
    val actionBusy = state.isCreatingInvitation || state.isCancellingInvitation
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isExpired) "配对码已失效" else "等待对方加入") },
                navigationIcon = {
                    IconButton(onClick = viewModel::cancelInvitation, enabled = !actionBusy) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回")
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 24.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Top
        ) {
            Spacer(Modifier.height(24.dp))
            Text(
                if (isExpired) "这组配对码已经不能用了" else "把这组数字告诉对方",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(vertical = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("一次性配对码", color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f), fontSize = 12.sp)
                    Text(
                        state.inviteCode ?: "--------",
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = if (isExpired) 0.38f else 1f),
                        fontSize = 38.sp,
                        letterSpacing = 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(top = 7.dp)
                    )
                    Text(
                        if (isExpired) "已过期，请重新生成" else "约剩 $expiresIn 分钟",
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            if (isExpired) {
                Button(
                    onClick = viewModel::createInvitation,
                    enabled = !actionBusy,
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    if (state.isCreatingInvitation) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.size(8.dp))
                        Text("正在生成…")
                    } else {
                        Icon(Icons.Outlined.Refresh, null)
                        Spacer(Modifier.size(8.dp))
                        Text("重新生成配对码")
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = viewModel::cancelInvitation, enabled = !actionBusy, modifier = Modifier.fillMaxWidth()) {
                    Text("返回")
                }
            } else {
                OutlinedButton(onClick = { state.inviteCode?.let { clipboard.setText(AnnotatedString(it)) } }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.ContentCopy, null)
                    Spacer(Modifier.size(8.dp))
                    Text("复制配对码")
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = viewModel::cancelInvitation, enabled = !actionBusy, modifier = Modifier.fillMaxWidth()) {
                    if (state.isCancellingInvitation) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.size(8.dp))
                        Text("正在取消…")
                    } else {
                        Text("取消配对")
                    }
                }
            }
            val request = state.pairing.joiningDevice
            if (!isExpired && state.pairing.state == "pending" && request != null) {
                Spacer(Modifier.height(28.dp))
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp)) {
                        Text("收到配对请求", fontWeight = FontWeight.SemiBold)
                        Text(request.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 4.dp))
                        Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = { viewModel.approveInvitation(state.pairing.invitationId ?: "", false) }, enabled = !state.isBusy, modifier = Modifier.weight(1f)) { Text("拒绝") }
                            Button(onClick = { viewModel.approveInvitation(state.pairing.invitationId ?: "", true) }, enabled = !state.isBusy, modifier = Modifier.weight(1f)) { Text("确认配对") }
                        }
                    }
                }
            } else if (!isExpired) {
                Spacer(Modifier.height(18.dp))
                Text("对方输入后，你会在这里看到设备名称。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ErrorText(state.error)
            Text(
                "版本 ${BuildConfig.VERSION_NAME} · 地图坐标 GCJ-02",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 10.dp, bottom = 8.dp)
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
internal fun PendingScreen(state: TongpinUiState, viewModel: TongpinViewModel) {
    val ownerName = state.pairing.ownerDevice?.name ?: "对方"
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("等待确认") },
                navigationIcon = {
                    IconButton(onClick = viewModel::cancelInvitation, enabled = !state.isCancellingInvitation) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回")
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            StatusMark(color = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.height(24.dp))
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("已向 $ownerName 发出请求", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Text("对方确认后，实时播报会自动开始。", color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.72f), fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp), textAlign = TextAlign.Center)
                }
            }
            Spacer(Modifier.height(24.dp))
            OutlinedButton(onClick = viewModel::refresh) {
                Icon(Icons.Outlined.Refresh, null)
                Spacer(Modifier.size(8.dp))
                Text("刷新状态")
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = viewModel::cancelInvitation, enabled = !state.isCancellingInvitation) {
                if (state.isCancellingInvitation) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.size(8.dp))
                    Text("正在取消…")
                } else {
                    Text("取消请求")
                }
            }
            ErrorText(state.error)
        }
    }
}

internal data class HealthIssue(
    val key: String,
    val title: String,
    val description: String,
    val actionLabel: String
)

/**
 * On-open health check: permissions, battery optimization and whether the
 * background connection died. Shows a dialog with per-issue fix actions,
 * snooze for a day, or never show again.
 */
@Composable
internal fun HealthCheckDialog(state: TongpinUiState) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var issues by remember { mutableStateOf<List<HealthIssue>>(emptyList()) }
    var dismissedThisSession by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { /* re-checked on resume */ }

    fun computeIssues(): List<HealthIssue> {
        if (Prefs.healthDialogNeverShow) return emptyList()
        if (System.currentTimeMillis() < Prefs.healthDialogSnoozedUntil) return emptyList()
        val list = mutableListOf<HealthIssue>()
        if (!AppCatalog.isAccessibilityEnabled(context)) {
            list += HealthIssue(
                "accessibility", "前台 App 读取未开启",
                "对方看不到你正在使用的 App", "去开启"
            )
        }
        if (!isBatteryOptimizationIgnored(context)) {
            list += HealthIssue(
                "battery", "后台运行受电池优化限制",
                "系统可能杀掉后台，导致状态和位置中断", "去允许"
            )
        }
        val locationGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (state.locationSharingEnabled && !locationGranted) {
            list += HealthIssue(
                "location", "位置权限已被收回",
                "位置共享已开启但没有定位权限", "去授权"
            )
        }
        val backgroundLocationGranted = Build.VERSION.SDK_INT < 29 || ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_BACKGROUND_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (state.locationSharingEnabled && locationGranted && !backgroundLocationGranted) {
            list += HealthIssue(
                "background_location", "后台定位未开启",
                "划掉后台后位置会中断，请在设置里选「始终允许」", "去设置"
            )
        }
        val activityGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACTIVITY_RECOGNITION
        ) == PackageManager.PERMISSION_GRANTED
        if (!activityGranted) {
            list += HealthIssue(
                "activity", "身体活动权限未开启",
                "开启后可共享今日步数，并优化定位耗电", "去授权"
            )
        }
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            list += HealthIssue(
                "notification", "通知权限未开启",
                "后台服务通知无法显示，可能被系统限制", "去授权"
            )
        }
        if (Prefs.sharingEnabled && state.connectionState == "disconnected") {
            list += HealthIssue(
                "connection", "后台连接已断开",
                "可能刚被系统杀掉，点恢复可重新连接", "恢复连接"
            )
        }
        return list
    }

    LaunchedEffect(Unit) {
        delay(800)
        issues = computeIssues()
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && !dismissedThisSession) {
                issues = computeIssues()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (issues.isEmpty() || dismissedThisSession) return

    fun fix(issue: HealthIssue) {
        when (issue.key) {
            "accessibility" -> runCatching {
                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            "battery" -> openBatterySettings(context)
            "location" -> permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACTIVITY_RECOGNITION
                )
            )
            "background_location" -> if (Build.VERSION.SDK_INT >= 29) {
                permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION))
            }
            "activity" -> permissionLauncher.launch(arrayOf(Manifest.permission.ACTIVITY_RECOGNITION))
            "notification" -> if (Build.VERSION.SDK_INT >= 33) {
                permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
            }
            "connection" -> {
                app.tongpin.live.service.RealtimeService.start(context)
                if (Prefs.locationSharingEnabled) {
                    app.tongpin.live.service.LocationSharingService.start(context)
                }
                issues = issues.filter { it.key != "connection" }
            }
        }
    }

    androidx.compose.ui.window.Dialog(onDismissRequest = { dismissedThisSession = true }) {
        Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "共享健康检查",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { dismissedThisSession = true }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Outlined.Close, contentDescription = "关闭")
                    }
                }
                Text(
                    "有 ${issues.size} 项可能影响共享，处理后对方看到的状态更及时。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Spacer(Modifier.height(12.dp))
                issues.forEach { issue ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(issue.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(
                                issue.description,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                        TextButton(onClick = { fix(issue) }) { Text(issue.actionLabel) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = {
                        Prefs.healthDialogSnoozedUntil = System.currentTimeMillis() + 24 * 60 * 60_000L
                        dismissedThisSession = true
                    }) { Text("暂时不用") }
                    TextButton(onClick = {
                        Prefs.healthDialogNeverShow = true
                        dismissedThisSession = true
                    }) { Text("以后都不展示") }
                }
            }
        }
    }
}

@Composable
internal fun MainScaffold(state: TongpinUiState, viewModel: TongpinViewModel) {
    HealthCheckDialog(state)
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.error) {
        state.error?.takeIf { it.isNotBlank() }?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                shadowElevation = 10.dp,
                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BottomNavItem(AppTab.HOME, "此刻", Icons.Outlined.Home, state.selectedTab, viewModel::chooseTab)
                    BottomNavItem(AppTab.MAP, "地图", Icons.Outlined.Map, state.selectedTab, viewModel::chooseTab)
                    BottomNavItem(AppTab.HISTORY, "记录", Icons.Outlined.History, state.selectedTab, viewModel::chooseTab)
                    BottomNavItem(AppTab.SETTINGS, "设置", Icons.Outlined.Settings, state.selectedTab, viewModel::chooseTab)
                }
            }
        }
    ) { padding ->
        when (state.selectedTab) {
            AppTab.HOME -> HomeScreen(
                state.feed,
                state.ownEvents,
                state.deviceName,
                state.location,
                state.ownLocation,
                state.connectionState,
                Modifier.padding(padding),
                state.isBusy,
                viewModel::refresh,
                state.isLocationRefreshing,
                viewModel::requestPartnerLocation
            ) { viewModel.chooseTab(AppTab.MAP) }
            AppTab.MAP -> MapModuleScreen(state, viewModel::requestPartnerLocation, Modifier.padding(padding))
            AppTab.HISTORY -> HistoryScreen(state, viewModel, Modifier.padding(padding))
            AppTab.SETTINGS -> SettingsScreen(state, viewModel, Modifier.padding(padding))
            AppTab.PRIVACY -> PrivacyAppsScreen(state, viewModel, Modifier.padding(padding))
        }
    }
}

@Composable
internal fun RowScope.BottomNavItem(
    tab: AppTab,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selectedTab: AppTab,
    onSelect: (AppTab) -> Unit
) {
    val selected = tab == selectedTab
    val accent = MaterialTheme.colorScheme.primary
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .clickable { onSelect(tab) }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(21.dp))
        Text(label, color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.padding(top = 3.dp))
    }
}

