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
private fun SetupScreen(state: TongpinUiState, viewModel: TongpinViewModel) {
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
private fun InviteScreen(state: TongpinUiState, viewModel: TongpinViewModel) {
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
private fun PendingScreen(state: TongpinUiState, viewModel: TongpinViewModel) {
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

private data class HealthIssue(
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
private fun HealthCheckDialog(state: TongpinUiState) {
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
private fun MainScaffold(state: TongpinUiState, viewModel: TongpinViewModel) {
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
private fun RowScope.BottomNavItem(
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

@Composable
private fun HomeScreen(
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
private fun QuickStatsRow(devices: List<PartnerDeviceStatus>, location: LocationFeed, onlineCount: Int) {
    val battery = devices.mapNotNull { it.batteryPercent }.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        QuickStatCard("在线设备", "$onlineCount/${devices.size.coerceAtLeast(1)}", Icons.Outlined.Wifi, MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
        QuickStatCard("平均电量", battery?.let { "$it%" } ?: "--", Icons.Outlined.BatteryFull, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
        QuickStatCard("定位状态", if (location.current == null) "未同步" else "已同步", Icons.Outlined.LocationOn, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
    }
}

@Composable
private fun QuickStatCard(title: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, modifier: Modifier = Modifier) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(defaultElevation = 0.dp), modifier = modifier) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 13.dp)) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp))
            Text(value, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 9.dp))
            Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

private data class MapDevice(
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
private fun MapModuleScreen(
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
private fun MapDeviceListItem(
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
private fun BatteryRingAvatar(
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

@Composable
private fun HomeTopBar(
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
private fun PresencePager(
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
private fun SelfPresenceHero(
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
private fun PresenceHero(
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
private fun RowScope.HeroMetric(value: String, label: String) {
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, color = Color.White.copy(alpha = 0.58f), fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
private fun HeroMetricDivider() {
    Box(Modifier.size(width = 1.dp, height = 28.dp).background(Color.White.copy(alpha = 0.16f)))
}

@Composable
private fun DeviceStatusPanel(devices: List<PartnerDeviceStatus>) {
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
private fun DeviceStatusCard(device: PartnerDeviceStatus) {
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
private fun StatusPill(text: String, active: Boolean) {
    Row(
        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (active) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(if (active) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline))
        Text(text, color = if (active) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.padding(start = 5.dp))
    }
}

private fun deviceIcon(name: String): androidx.compose.ui.graphics.vector.ImageVector = if (
    name.contains("平板") || name.contains("Pad", ignoreCase = true) || name.contains("tablet", ignoreCase = true)
) Icons.Outlined.TabletAndroid else Icons.Outlined.PhoneAndroid

@Composable
private fun LocationSummaryCard(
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
private fun RowScope.LocationFact(title: String, value: String) {
    Column(Modifier.weight(1f).clip(RoundedCornerShape(15.dp)).background(Color.White.copy(alpha = 0.08f)).padding(horizontal = 10.dp, vertical = 10.dp)) {
        Text(title, color = Color.White.copy(alpha = 0.55f), fontSize = 10.sp)
        Text(value, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.dp))
    }
}

@Composable
private fun StatusSummaryCard(status: StatusEvent?, label: String) {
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
private fun darkTileColorFilter(): ColorFilter {
    val matrix = android.graphics.ColorMatrix(
        floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f
        )
    )
    // hue-rotate(180deg), applied after the invert
    matrix.postConcat(
        android.graphics.ColorMatrix(
            floatArrayOf(
                -0.574f, 1.430f, 0.144f, 0f, 0f,
                0.426f, 0.430f, 0.144f, 0f, 0f,
                0.426f, 1.430f, -0.856f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
    // slightly dim so labels do not glare
    matrix.postConcat(
        android.graphics.ColorMatrix(
            floatArrayOf(
                0.92f, 0f, 0f, 0f, 8f,
                0f, 0.92f, 0f, 0f, 8f,
                0f, 0f, 0.92f, 0f, 8f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
    return ColorFilter.colorMatrix(ColorMatrix(matrix.array))
}

@Composable
private fun PartnerMap(
    devices: List<MapDevice>,
    selectedId: String?,
    following: Boolean,
    showRoute: Boolean,
    onDeviceTap: (MapDevice) -> Unit,
    onUserPan: () -> Unit,
    modifier: Modifier = Modifier
) {
    var mapData by remember { mutableStateOf<NativeMapData?>(null) }
    var mapZoom by remember { mutableFloatStateOf(15f) }
    var centerX by remember { mutableStateOf<Double?>(null) }
    var centerY by remember { mutableStateOf<Double?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var cameraJob by remember { mutableStateOf<Job?>(null) }
    val located = devices.filter { it.current != null }
    val selected = devices.firstOrNull { it.id == selectedId && it.current != null }

    fun normalizedOf(device: MapDevice): Pair<Double, Double> =
        normalizedMapPoint(device.current!!.latitude, device.current.longitude)

    // Camera target for the current selection state. Both mode frames every
    // located device; single mode centers the selected device.
    fun cameraTarget(viewportWidth: Int, viewportHeight: Int): Triple<Double, Double, Float>? {
        if (located.isEmpty()) return null
        if (selected != null && following) {
            val point = normalizedOf(selected)
            return Triple(point.first, point.second, maxOf(mapZoom, 16f).coerceAtMost(MAX_MAP_ZOOM.toFloat()))
        }
        if (selected != null) return null // free camera, do not move
        if (located.size == 1) {
            val point = normalizedOf(located.first())
            return Triple(point.first, point.second, 15f)
        }
        val points = located.map { normalizedOf(it) }
        val minX = points.minOf { it.first }
        val maxX = points.maxOf { it.first }
        val minY = points.minOf { it.second }
        val maxY = points.maxOf { it.second }
        val dx = maxOf(maxX - minX, 0.00001)
        val dy = maxOf(maxY - minY, 0.00001)
        val zoomX = kotlin.math.log2(viewportWidth * 0.62 / (TILE_SIZE * dx))
        val zoomY = kotlin.math.log2(viewportHeight * 0.55 / (TILE_SIZE * dy))
        val zoom = minOf(zoomX, zoomY).toFloat().coerceIn(MIN_MAP_ZOOM.toFloat(), 16f)
        return Triple((minX + maxX) / 2, (minY + maxY) / 2, zoom)
    }

    fun animateCamera(target: Triple<Double, Double, Float>, durationMs: Int = 650) {
        val startX = centerX ?: target.first
        val startY = centerY ?: target.second
        val startZoom = mapZoom
        // Shortest wrap-around path for longitude.
        var deltaX = target.first - startX
        if (deltaX > 0.5) deltaX -= 1.0
        if (deltaX < -0.5) deltaX += 1.0
        cameraJob?.cancel()
        cameraJob = scope.launch {
            animate(0f, 1f, animationSpec = tween(durationMs, easing = FastOutSlowInEasing)) { fraction, _ ->
                centerX = wrapNormalized(startX + deltaX * fraction)
                centerY = (startY + (target.second - startY) * fraction).coerceIn(0.0, 1.0)
                mapZoom = startZoom + (target.third - startZoom) * fraction
            }
        }
    }

    val fallbackNormalized = located.firstOrNull()?.let { normalizedOf(it) }
        ?: normalizedMapPoint(31.2304, 121.4737)
    val activeCenterX = centerX ?: fallbackNormalized.first
    val activeCenterY = centerY ?: fallbackNormalized.second
    val tileZoom = mapZoom.roundToInt().coerceIn(MIN_MAP_ZOOM, MAX_MAP_ZOOM)
    val tileWorldSize = TILE_SIZE.toDouble() * 2.0.pow(tileZoom.toDouble())
    val centerTileX = floor(activeCenterX * tileWorldSize / TILE_SIZE).toInt()
    val centerTileY = floor(activeCenterY * tileWorldSize / TILE_SIZE).toInt()

    BoxWithConstraints(
        // Tiles are loaded one ring beyond the viewport and drawn at offsets
        // outside this box; without clipping they paint over the header.
        modifier.clipToBounds().pointerInput(Unit) {
            detectTransformGestures { centroid, gesturePan, gestureZoom, _ ->
                cameraJob?.cancel()
                onUserPan()
                val oldZoom = mapZoom
                val nextZoom = (oldZoom + (kotlin.math.ln(gestureZoom.toDouble()) / kotlin.math.ln(2.0)).toFloat())
                    .coerceIn(MIN_MAP_ZOOM.toFloat(), MAX_MAP_ZOOM.toFloat())
                val oldWorld = TILE_SIZE.toDouble() * 2.0.pow(oldZoom.toDouble())
                val nextWorld = TILE_SIZE.toDouble() * 2.0.pow(nextZoom.toDouble())
                val currentX = centerX ?: fallbackNormalized.first
                val currentY = centerY ?: fallbackNormalized.second
                val screenCenterX = size.width / 2.0
                val screenCenterY = size.height / 2.0
                val focalX = currentX + (centroid.x - screenCenterX) / oldWorld
                val focalY = currentY + (centroid.y - screenCenterY) / oldWorld
                centerX = wrapNormalized(focalX - (centroid.x + gesturePan.x - screenCenterX) / nextWorld)
                centerY = (focalY - (centroid.y + gesturePan.y - screenCenterY) / nextWorld).coerceIn(0.0, 1.0)
                mapZoom = nextZoom
            }
        }
    ) {
        val viewportWidth = constraints.maxWidth
        val viewportHeight = constraints.maxHeight
        // React to selection/follow changes and to position updates while
        // following or framing both people.
        val locatedKey = located.joinToString("|") { "${it.id}:${it.current?.eventId}:${it.current?.receivedAt}" }
        LaunchedEffect(selectedId, following, locatedKey, viewportWidth, viewportHeight) {
            val target = cameraTarget(viewportWidth, viewportHeight) ?: return@LaunchedEffect
            if (centerX == null || centerY == null) {
                centerX = target.first
                centerY = target.second
                mapZoom = target.third
            } else {
                animateCamera(target, durationMs = if (selected != null && following) 550 else 650)
            }
        }
        val tileDisplayScale = 2.0.pow((mapZoom - tileZoom).toDouble())
        val radiusX = (kotlin.math.ceil(viewportWidth / 2.0 / (TILE_SIZE * tileDisplayScale)).toInt() + 1).coerceIn(2, 6)
        val radiusY = (kotlin.math.ceil(viewportHeight / 2.0 / (TILE_SIZE * tileDisplayScale)).toInt() + 1).coerceIn(2, 8)
        LaunchedEffect(tileZoom, centerTileX, centerTileY, radiusX, radiusY) {
            isLoading = true
            loadNativeMapData(tileZoom, centerTileX, centerTileY, radiusX, radiusY) { partial ->
                val previous = mapData
                mapData = if (previous != null && previous.zoom == partial.zoom) {
                    val kept = previous.tiles.filterKeys { (x, y) ->
                        kotlin.math.abs(x - centerTileX) <= radiusX + 2 &&
                            kotlin.math.abs(y - centerTileY) <= radiusY + 2
                    }
                    NativeMapData(partial.zoom, kept + partial.tiles)
                } else {
                    partial
                }
            }
            isLoading = false
        }
        val darkTiles = isSystemInDarkTheme()
        val tileFilter = remember(darkTiles) { if (darkTiles) darkTileColorFilter() else null }
        Canvas(Modifier.fillMaxSize().background(if (darkTiles) Color(0xFF10181D) else Color(0xFFE4ECEA))) {
            val data = mapData ?: return@Canvas
            val center = Offset(size.width / 2f, size.height / 2f)
            val dataWorldSize = TILE_SIZE.toDouble() * 2.0.pow(data.zoom.toDouble())
            val currentWorldX = activeCenterX * dataWorldSize
            val currentWorldY = activeCenterY * dataWorldSize
            val displayScale = 2.0.pow((mapZoom - data.zoom).toDouble()).toFloat()
            data.tiles.forEach { (key, image) ->
                val topLeft = Offset(
                    center.x + ((key.first * TILE_SIZE - currentWorldX) * displayScale).toFloat(),
                    center.y + ((key.second * TILE_SIZE - currentWorldY) * displayScale).toFloat()
                )
                val renderedTileSize = kotlin.math.ceil(TILE_SIZE * displayScale + 0.5f).toInt()
                drawImage(
                    image,
                    dstOffset = IntOffset(floor(topLeft.x).toInt(), floor(topLeft.y).toInt()),
                    dstSize = IntSize(renderedTileSize, renderedTileSize),
                    colorFilter = tileFilter
                )
            }
            fun screenPoint(point: Pair<Double, Double>): Offset = Offset(
                center.x + ((point.first - currentWorldX) * displayScale).toFloat(),
                center.y + ((point.second - currentWorldY) * displayScale).toFloat()
            )
            val routePoints = if (selected != null && showRoute) todayPoints(selected.points) else emptyList()
            if (selected != null && showRoute && routePoints.size > 1) {
                val routeWorld = routePoints.sortedBy { it.recordedAt }.takeLast(200).map {
                    mapWorldPoint(it.latitude, it.longitude, data.zoom)
                }
                val route = Path()
                routeWorld.forEachIndexed { index, point ->
                    val offset = screenPoint(point)
                    if (index == 0) route.moveTo(offset.x, offset.y) else route.lineTo(offset.x, offset.y)
                }
                drawPath(route, Color.White.copy(alpha = 0.94f), style = Stroke(width = 9f))
                drawPath(route, selected.color, style = Stroke(width = 5f))
            }
            // Accuracy circle only for the selected device to avoid overlap.
            selected?.current?.let { current ->
                val marker = screenPoint(mapWorldPoint(current.latitude, current.longitude, data.zoom))
                val metersPerPixel = kotlin.math.cos(current.latitude * PI / 180.0) * 2.0 * PI * 6_378_137.0 /
                    (TILE_SIZE * 2.0.pow(mapZoom.toDouble()))
                val accuracyRadius = (current.accuracy / metersPerPixel).toFloat().coerceIn(18f, 110f)
                drawCircle(selected.color.copy(alpha = 0.14f), radius = accuracyRadius, center = marker)
            }
        }
        // Device markers as tappable avatar pins.
        val density = androidx.compose.ui.platform.LocalDensity.current
        located.forEach { device ->
            val point = normalizedOf(device)
            val worldSize = TILE_SIZE.toDouble() * 2.0.pow(mapZoom.toDouble())
            var deltaX = point.first - activeCenterX
            if (deltaX > 0.5) deltaX -= 1.0
            if (deltaX < -0.5) deltaX += 1.0
            val offsetX = viewportWidth / 2.0 + deltaX * worldSize
            val offsetY = viewportHeight / 2.0 + (point.second - activeCenterY) * worldSize
            // Small color dot marker; a larger invisible hit area keeps it tappable.
            val hitSize = 40.dp
            val hitPx = with(density) { hitSize.toPx() }
            if (offsetX in -hitPx..(viewportWidth + hitPx) && offsetY in -hitPx..(viewportHeight + hitPx)) {
                Box(
                    Modifier
                        .offset {
                            IntOffset(
                                (offsetX - hitPx / 2).toInt(),
                                (offsetY - hitPx / 2).toInt()
                            )
                        }
                        .size(hitSize)
                        .clickable { onDeviceTap(device) },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier.size(if (selectedId == device.id) 18.dp else 14.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            Modifier.size(if (selectedId == device.id) 13.dp else 10.dp)
                                .clip(CircleShape)
                                .background(device.color)
                        )
                    }
                }
            }
        }
        Column(
            Modifier.align(Alignment.TopEnd).padding(12.dp).clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.94f))
        ) {
            IconButton(onClick = {
                cameraJob?.cancel()
                mapZoom = (mapZoom + 1f).coerceAtMost(MAX_MAP_ZOOM.toFloat())
            }, enabled = mapZoom < MAX_MAP_ZOOM) {
                Icon(Icons.Outlined.Add, contentDescription = "放大地图", tint = Color(0xFF243B3B))
            }
            HorizontalDivider(modifier = Modifier.width(48.dp), color = Color(0xFFE0E7E6))
            IconButton(onClick = {
                cameraJob?.cancel()
                mapZoom = (mapZoom - 1f).coerceAtLeast(MIN_MAP_ZOOM.toFloat())
            }, enabled = mapZoom > MIN_MAP_ZOOM) {
                Icon(Icons.Outlined.Remove, contentDescription = "缩小地图", tint = Color(0xFF243B3B))
            }
            if (selected != null && !following) {
                HorizontalDivider(modifier = Modifier.width(48.dp), color = Color(0xFFE0E7E6))
                IconButton(onClick = { onDeviceTap(selected) }) {
                    Icon(Icons.Outlined.MyLocation, contentDescription = "回到定位中心", tint = Color(0xFF2E8B72))
                }
            }
        }
        Text(
            "${mapZoom.roundToInt()} 级",
            color = Color(0xFF243B3B),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 118.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.92f)).padding(horizontal = 9.dp, vertical = 6.dp)
        )
        if (mapData == null && isLoading) {
            Text("正在加载地图…", color = Color(0xFF4D6062), fontSize = 13.sp, modifier = Modifier.align(Alignment.Center).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.92f)).padding(horizontal = 13.dp, vertical = 9.dp))
        } else if (located.isEmpty()) {
            Text("等待位置共享", color = Color(0xFF4D6062), fontSize = 13.sp, modifier = Modifier.align(Alignment.Center).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.92f)).padding(horizontal = 13.dp, vertical = 9.dp))
        }
        if (selected != null && showRoute && todayPoints(selected.points).size > 1) {
            Row(
                Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = 118.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF172B2B).copy(alpha = 0.88f)).padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFFF9B8D)))
                Text("今日路线 · ${todayPoints(selected.points).size} 个点", color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(start = 6.dp))
            }
        }
    }
}

private data class NativeMapData(
    val zoom: Int,
    val tiles: Map<Pair<Int, Int>, androidx.compose.ui.graphics.ImageBitmap>
)

private const val MIN_MAP_ZOOM = 13
// AMap's road layer returns blank placeholder tiles for rural locations at z18.
// Keep the highest zoom at the last level with verified coverage so the map never
// turns blank when the user zooms in around Supu and similar areas.
private const val MAX_MAP_ZOOM = 17
private const val TILE_SIZE = 256f

private object MapTileBitmapCache {
    private const val MAX_BYTES = 24 * 1024 * 1024
    private val cache = object : LruCache<String, Bitmap>(MAX_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    fun get(zoom: Int, x: Int, y: Int): Bitmap? = cache.get(key(zoom, x, y))

    fun put(zoom: Int, x: Int, y: Int, bitmap: Bitmap) {
        cache.put(key(zoom, x, y), bitmap)
    }

    private fun key(zoom: Int, x: Int, y: Int): String = "$zoom/$x/$y"
}

private const val GCJ_A = 6378245.0
private const val GCJ_EE = 0.00669342162296594323

private fun isOutsideChina(latitude: Double, longitude: Double): Boolean =
    longitude < 72.004 || longitude > 137.8347 || latitude < 0.8293 || latitude > 55.8271

private fun transformLatitude(x: Double, y: Double): Double {
    var result = -100.0 + 2.0 * x + 3.0 * y + 0.2 * y * y +
        0.1 * x * y + 0.2 * sqrt(abs(x))
    result += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
    result += (20.0 * sin(y * PI) + 40.0 * sin(y / 3.0 * PI)) * 2.0 / 3.0
    result += (160.0 * sin(y / 12.0 * PI) + 320.0 * sin(y * PI / 30.0)) * 2.0 / 3.0
    return result
}

private fun transformLongitude(x: Double, y: Double): Double {
    var result = 300.0 + x + 2.0 * y + 0.1 * x * x +
        0.1 * x * y + 0.1 * sqrt(abs(x))
    result += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
    result += (20.0 * sin(x * PI) + 40.0 * sin(x / 3.0 * PI)) * 2.0 / 3.0
    result += (150.0 * sin(x / 12.0 * PI) + 300.0 * sin(x / 30.0 * PI)) * 2.0 / 3.0
    return result
}

/** Converts device GPS (WGS84) to the GCJ-02 coordinate system used by mainland map tiles. */
private fun wgs84ToGcj02(latitude: Double, longitude: Double): Pair<Double, Double> {
    if (isOutsideChina(latitude, longitude)) return latitude to longitude
    val deltaLat = transformLatitude(longitude - 105.0, latitude - 35.0)
    val deltaLon = transformLongitude(longitude - 105.0, latitude - 35.0)
    val radLat = latitude / 180.0 * PI
    val magic = 1.0 - GCJ_EE * sin(radLat) * sin(radLat)
    val sqrtMagic = sqrt(magic)
    val adjustedLat = latitude + (deltaLat * 180.0) / ((GCJ_A * (1.0 - GCJ_EE)) / (magic * sqrtMagic) * PI)
    val adjustedLon = longitude + (deltaLon * 180.0) / (GCJ_A / sqrtMagic * cos(radLat) * PI)
    return adjustedLat to adjustedLon
}

private fun normalizedMapPoint(latitude: Double, longitude: Double): Pair<Double, Double> {
    val mapCoordinate = wgs84ToGcj02(latitude, longitude)
    val radians = (mapCoordinate.first * PI / 180.0).coerceIn(-1.4844, 1.4844)
    // Web Mercator uses ln((1 + sin(latitude)) / (1 - sin(latitude))).
    // Using tan(latitude) here shifts AMap tiles by about 200 rows around Guizhou.
    val sinLatitude = sin(radians).coerceIn(-0.9999, 0.9999)
    return wrapNormalized((mapCoordinate.second + 180.0) / 360.0) to
        (0.5 - ln((1.0 + sinLatitude) / (1.0 - sinLatitude)) / (4.0 * PI)).coerceIn(0.0, 1.0)
}

private fun wrapNormalized(value: Double): Double = ((value % 1.0) + 1.0) % 1.0

private fun mapWorldPoint(latitude: Double, longitude: Double, zoom: Int): Pair<Double, Double> {
    val normalized = normalizedMapPoint(latitude, longitude)
    val world = TILE_SIZE.toDouble() * 2.0.pow(zoom.toDouble())
    return normalized.first * world to normalized.second * world
}

private suspend fun loadNativeMapData(
    zoom: Int,
    centerTileX: Int,
    centerTileY: Int,
    radiusX: Int,
    radiusY: Int,
    onPartial: (NativeMapData) -> Unit
) {
    val requested = loadNativeMapDataAtZoom(zoom, centerTileX, centerTileY, radiusX, radiusY, onPartial)
    val hasCenterTile = requested.tiles.keys.any { (x, y) -> x == centerTileX && y == centerTileY }
    if ((requested.tiles.isNotEmpty() && hasCenterTile) || zoom <= MIN_MAP_ZOOM) return

    // Some rural AMap tiles are transparent placeholders. Use the lower zoom
    // source and let the renderer scale it so the location remains visible.
    loadNativeMapDataAtZoom(
        zoom - 1,
        centerTileX / 2,
        centerTileY / 2,
        radiusX / 2 + 1,
        radiusY / 2 + 1,
        onPartial
    )
}

private suspend fun loadNativeMapDataAtZoom(
    zoom: Int,
    centerTileX: Int,
    centerTileY: Int,
    radiusX: Int,
    radiusY: Int,
    onPartial: (NativeMapData) -> Unit
): NativeMapData = coroutineScope {
    val maxTile = (1 shl zoom) - 1
    // Center-out order so the most important tiles are requested first.
    val coordinates = (-radiusY..radiusY).flatMap { dy ->
        (-radiusX..radiusX).map { dx -> dx to dy }
    }.sortedBy { (dx, dy) -> dx * dx + dy * dy }
        .map { (dx, dy) -> (centerTileX + dx) to (centerTileY + dy).coerceIn(0, maxTile) }
        .distinct()
    val loaded = java.util.concurrent.ConcurrentHashMap<Pair<Int, Int>, androidx.compose.ui.graphics.ImageBitmap>()
    coordinates.map { (displayX, y) ->
        async(Dispatchers.IO) {
            val requestX = ((displayX % (maxTile + 1)) + (maxTile + 1)) % (maxTile + 1)
            loadMapTileImage(zoom, requestX, y)?.let { image ->
                loaded[displayX to y] = image
                // Show tiles as they arrive instead of waiting for the slowest one.
                onPartial(NativeMapData(zoom = zoom, tiles = HashMap(loaded)))
            }
        }
    }.awaitAll()
    NativeMapData(zoom = zoom, tiles = HashMap(loaded))
}

private suspend fun loadMapTileImage(zoom: Int, x: Int, y: Int): androidx.compose.ui.graphics.ImageBitmap? {
    MapTileBitmapCache.get(zoom, x, y)?.let { return it.asImageBitmap() }
    val bytes = ApiClient.fetchMapTile(zoom, x, y) ?: return null
    // The upstream rural placeholder is a 103-byte transparent PNG.
    if (bytes.size <= 128) return null
    val options = BitmapFactory.Options().apply { inScaled = false }
    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null
    MapTileBitmapCache.put(zoom, x, y, bitmap)
    return bitmap.asImageBitmap()
}

@Composable
private fun HistoryScreen(state: TongpinUiState, viewModel: TongpinViewModel, modifier: Modifier = Modifier) {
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
private fun SettingsScreen(state: TongpinUiState, viewModel: TongpinViewModel, modifier: Modifier = Modifier) {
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
                            Text("我的设备", fontWeight = FontWeight.Medium)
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
                            Text(state.inviteCode.orEmpty(), fontSize = 28.sp, letterSpacing = 5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                            Text("约剩 ${((state.inviteExpiresAt - now) / 60_000L).coerceAtLeast(0L)} 分钟", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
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
                            OutlinedButton(
                                onClick = viewModel::createDeviceInvitation,
                                enabled = !state.isBusy && !state.isCreatingInvitation && !state.isCancellingInvitation,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (state.isCreatingInvitation) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.size(8.dp))
                                    Text("正在生成…")
                                } else {
                                    Icon(Icons.Outlined.Key, null)
                                    Spacer(Modifier.size(8.dp))
                                    Text(if (deviceInviteExpired) "重新生成设备码" else "生成我的设备码")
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
                        Text(state.inviteCode.orEmpty(), fontSize = 28.sp, letterSpacing = 5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                        Text("约剩 ${((state.inviteExpiresAt - now) / 60_000L).coerceAtLeast(0L)} 分钟，输入后还需你确认", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        OutlinedButton(
                            onClick = viewModel::cancelInvitation,
                            enabled = !state.isCancellingInvitation && !state.isCreatingInvitation,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        ) { Text(if (state.isCancellingInvitation) "正在取消…" else "取消恢复码") }
                    } else {
                        OutlinedButton(
                            onClick = viewModel::createRecoveryInvitation,
                            enabled = !state.isBusy && !state.isCreatingInvitation && !state.isCancellingInvitation,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("帮对方恢复（生成恢复码）") }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (!state.recoveryCode.isNullOrBlank()) {
                        Text("我的恢复码（只显示这一次，请保存好；重新生成会使旧码失效）", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        Text(state.recoveryCode.orEmpty(), fontSize = 20.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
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

@Composable
private fun PrivacyAppsScreen(state: TongpinUiState, viewModel: TongpinViewModel, modifier: Modifier = Modifier) {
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
private fun EventRow(event: StatusEvent, modifier: Modifier = Modifier, detailed: Boolean = false) {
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
private fun ServerUrlEditor(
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
private fun SettingCard(content: @Composable () -> Unit) {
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
private fun SettingRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, action: @Composable () -> Unit) {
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
private fun ModeButton(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    if (selected) Button(onClick, modifier = modifier) { Text(text) }
    else OutlinedButton(onClick, modifier = modifier) { Text(text) }
}

@Composable
private fun StatusMark(color: Color = MaterialTheme.colorScheme.primary) {
    Box(Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(color.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
        Text("同", color = color, fontSize = 28.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun LiveDot(light: Boolean = false, label: String = "实时") {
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
private fun EmptyState(text: String, modifier: Modifier = Modifier) {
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
private fun ErrorText(error: String?) {
    if (!error.isNullOrBlank()) Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 14.dp))
}

/**
 * Playful movement label inferred from the two most recent location points.
 * Only shown while actually moving and the fix is fresh, so a stale point
 * never claims someone is driving.
 */
/** Route shows today only (device local date), never yesterday's tail. */
private fun todayPoints(points: List<LocationPoint>): List<LocationPoint> {
    val cal = java.util.Calendar.getInstance()
    cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
    cal.set(java.util.Calendar.MINUTE, 0)
    cal.set(java.util.Calendar.SECOND, 0)
    cal.set(java.util.Calendar.MILLISECOND, 0)
    val startOfToday = cal.timeInMillis
    return points.filter { it.recordedAt >= startOfToday }
}

private fun movementLabel(points: List<LocationPoint>): String? {
    val sorted = points.sortedByDescending { it.recordedAt }
    val latest = sorted.firstOrNull() ?: return null
    val previous = sorted.getOrNull(1) ?: return null
    val now = System.currentTimeMillis()
    if (now - latest.receivedAt > 5 * 60_000L) return null
    val dtSeconds = (latest.recordedAt - previous.recordedAt) / 1000.0
    if (dtSeconds < 20 || dtSeconds > 10 * 60) return null
    val distance = haversineMeters(previous, latest)
    if (distance < 100) return null
    val speed = distance / dtSeconds
    return when {
        speed >= 8.0 -> "🚗 快速移动中"
        speed >= 3.0 -> "🚲 可能在骑行"
        speed >= 0.7 -> "🚶 正在走动"
        else -> null
    }
}

private fun haversineMeters(a: LocationPoint, b: LocationPoint): Double {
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
private fun friendlyStatusText(event: StatusEvent?): String = when (event?.kind) {
    "screen_locked" -> "手机已锁屏"
    "screen_on" -> "手机刚刚亮屏"
    "sharing_paused" -> "暂时暂停共享"
    "private_app" -> "私密 App"
    "foreground_app" -> "一个应用"
    else -> "当前什么也没做"
}

private fun statusLabel(event: StatusEvent?): String = when (event?.kind) {
    "foreground_app" -> "打开了 ${event.appName ?: "某个 App"}"
    "private_app" -> "打开了 ${event.appName ?: "私密 App"}"
    "screen_locked" -> "手机已锁屏"
    "screen_on" -> "手机刚刚亮屏"
    "sharing_paused" -> "暂时暂停共享"
    else -> "等待实时状态"
}

private fun statusDuration(event: StatusEvent?, now: Long = System.currentTimeMillis()): String {
    if (event == null || event.startedAt <= 0) return "等待同步"
    val minutes = ((now - event.startedAt) / 60_000L).coerceAtLeast(0)
    return if (minutes < 1) "刚刚开始" else "已持续 ${minutes} 分钟"
}

private fun formatTime(timestamp: Long): String {
    if (timestamp <= 0) return "--"
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
}

private fun formatRelativeTime(timestamp: Long): String {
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

private fun isRecentlyOnline(timestamp: Long): Boolean = timestamp > 0L && System.currentTimeMillis() - timestamp <= 150_000L

private fun connectionLabel(state: String): String = when (state) {
    "connected" -> "实时"
    "connecting" -> "重连中"
    "disconnected" -> "已离线"
    "disabled" -> "已暂停"
    else -> "连接中"
}

private fun formatCoordinate(value: Double): String = String.format(Locale.getDefault(), "%.5f", value)

private fun isBatteryOptimizationIgnored(context: Context): Boolean {
    val manager = context.getSystemService(PowerManager::class.java)
    return manager.isIgnoringBatteryOptimizations(context.packageName)
}

@SuppressLint("BatteryLife")
private fun openBatterySettings(context: Context) {
    val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
        data = Uri.parse("package:${context.packageName}")
    }
    runCatching { context.startActivity(direct) }.onFailure {
        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }
}
