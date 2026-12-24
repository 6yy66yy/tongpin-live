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
internal fun darkTileColorFilter(): ColorFilter {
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
internal fun PartnerMap(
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

internal data class NativeMapData(
    val zoom: Int,
    val tiles: Map<Pair<Int, Int>, androidx.compose.ui.graphics.ImageBitmap>
)

internal const val MIN_MAP_ZOOM = 13
// AMap's road layer returns blank placeholder tiles for rural locations at z18.
// Keep the highest zoom at the last level with verified coverage so the map never
// turns blank when the user zooms in around Supu and similar areas.
internal const val MAX_MAP_ZOOM = 17
internal const val TILE_SIZE = 256f

private object MapTileBitmapCache {
    internal const val MAX_BYTES = 24 * 1024 * 1024
    internal val cache = object : LruCache<String, Bitmap>(MAX_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    fun get(zoom: Int, x: Int, y: Int): Bitmap? = cache.get(key(zoom, x, y))

    fun put(zoom: Int, x: Int, y: Int, bitmap: Bitmap) {
        cache.put(key(zoom, x, y), bitmap)
    }

    internal fun key(zoom: Int, x: Int, y: Int): String = "$zoom/$x/$y"
}

internal const val GCJ_A = 6378245.0
internal const val GCJ_EE = 0.00669342162296594323

internal fun isOutsideChina(latitude: Double, longitude: Double): Boolean =
    longitude < 72.004 || longitude > 137.8347 || latitude < 0.8293 || latitude > 55.8271

internal fun transformLatitude(x: Double, y: Double): Double {
    var result = -100.0 + 2.0 * x + 3.0 * y + 0.2 * y * y +
        0.1 * x * y + 0.2 * sqrt(abs(x))
    result += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
    result += (20.0 * sin(y * PI) + 40.0 * sin(y / 3.0 * PI)) * 2.0 / 3.0
    result += (160.0 * sin(y / 12.0 * PI) + 320.0 * sin(y * PI / 30.0)) * 2.0 / 3.0
    return result
}

internal fun transformLongitude(x: Double, y: Double): Double {
    var result = 300.0 + x + 2.0 * y + 0.1 * x * x +
        0.1 * x * y + 0.1 * sqrt(abs(x))
    result += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
    result += (20.0 * sin(x * PI) + 40.0 * sin(x / 3.0 * PI)) * 2.0 / 3.0
    result += (150.0 * sin(x / 12.0 * PI) + 300.0 * sin(x / 30.0 * PI)) * 2.0 / 3.0
    return result
}

/** Converts device GPS (WGS84) to the GCJ-02 coordinate system used by mainland map tiles. */
internal fun wgs84ToGcj02(latitude: Double, longitude: Double): Pair<Double, Double> {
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

internal fun normalizedMapPoint(latitude: Double, longitude: Double): Pair<Double, Double> {
    val mapCoordinate = wgs84ToGcj02(latitude, longitude)
    val radians = (mapCoordinate.first * PI / 180.0).coerceIn(-1.4844, 1.4844)
    // Web Mercator uses ln((1 + sin(latitude)) / (1 - sin(latitude))).
    // Using tan(latitude) here shifts AMap tiles by about 200 rows around Guizhou.
    val sinLatitude = sin(radians).coerceIn(-0.9999, 0.9999)
    return wrapNormalized((mapCoordinate.second + 180.0) / 360.0) to
        (0.5 - ln((1.0 + sinLatitude) / (1.0 - sinLatitude)) / (4.0 * PI)).coerceIn(0.0, 1.0)
}

internal fun wrapNormalized(value: Double): Double = ((value % 1.0) + 1.0) % 1.0

internal fun mapWorldPoint(latitude: Double, longitude: Double, zoom: Int): Pair<Double, Double> {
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

