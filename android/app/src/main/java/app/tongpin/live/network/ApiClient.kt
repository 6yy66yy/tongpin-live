package app.tongpin.live.network

import android.content.Context
import app.tongpin.live.BuildConfig
import app.tongpin.live.data.DeviceCredentials
import app.tongpin.live.data.DeviceSummary
import app.tongpin.live.data.DeviceRequest
import app.tongpin.live.data.FeedState
import app.tongpin.live.data.LocationFeed
import app.tongpin.live.data.LocationPoint
import app.tongpin.live.data.PairingState
import app.tongpin.live.data.PartnerDeviceStatus
import app.tongpin.live.data.Prefs
import app.tongpin.live.data.StatusEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class ApiException(val code: String, override val message: String, val statusCode: Int) : Exception(message)

object ApiClient {
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private fun clientBuilder() = OkHttpClient.Builder()
        // Default per-host limit is 5, which serializes map tile batches.
        .dispatcher(okhttp3.Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 16
        })
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        // Map tiles change rarely; AMap only allows 1h of HTTP caching, which made
        // revisiting the map re-download everything. Keep tiles for a week locally.
        .addNetworkInterceptor { chain ->
            val response = chain.proceed(chain.request())
            val url = chain.request().url
            if (url.host.endsWith(".is.autonavi.com") || url.encodedPath.contains("/map/tiles/")) {
                response.newBuilder()
                    .header("Cache-Control", "public, max-age=604800")
                    .removeHeader("Pragma")
                    .build()
            } else {
                response
            }
        }

    @Volatile private var client = clientBuilder().build()

    fun init(context: Context) {
        client = clientBuilder()
            .cache(Cache(context.cacheDir.resolve("http-cache"), 64L * 1024L * 1024L))
            .build()
    }

    fun baseUrl(): String = (Prefs.serverBaseUrl?.takeIf { it.isNotBlank() } ?: BuildConfig.SERVER_BASE_URL).trimEnd('/')

    /** Accepts a bare domain, a full HTTPS URL, or a custom base path; returns a normalized base URL or null. */
    fun normalizeServerUrl(raw: String): String? {
        var value = raw.trim().trimEnd('/')
        if (value.isEmpty()) return null
        if (!value.contains("://")) value = "https://$value"
        val uri = runCatching { java.net.URI(value) }.getOrNull() ?: return null
        if (uri.scheme?.lowercase() != "https" || uri.host.isNullOrBlank()) return null
        if (uri.userInfo != null || !uri.query.isNullOrBlank() || !uri.fragment.isNullOrBlank()) return null
        if (uri.rawPath.isNullOrBlank() || uri.rawPath == "/") value = "$value/tongpin"
        return runCatching { java.net.URI(value).host }.getOrNull()?.let { value }
    }

    suspend fun testConnection(url: String): String = withContext(Dispatchers.IO) {
        val normalized = normalizeServerUrl(url) ?: throw ApiException("INVALID_URL", "请输入有效的 HTTPS 服务端地址", 0)
        val request = Request.Builder()
            .url("$normalized/health")
            .header("Accept", "application/json")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            val json = runCatching { JSONObject(text) }.getOrNull()
            if (!response.isSuccessful || json?.optBoolean("ok") != true) {
                throw ApiException("SERVER_UNREACHABLE", "服务端响应异常（HTTP ${response.code}）", response.code)
            }
            "连接成功"
        }
    }

    private fun credentialsHeader(): String? {
        val id = Prefs.deviceId ?: return null
        val token = Prefs.deviceToken ?: return null
        return "Bearer $id.$token"
    }

    private suspend fun call(path: String, method: String, body: JSONObject? = null): JSONObject = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url("${baseUrl()}$path")
            .header("Accept", "application/json")
        credentialsHeader()?.let { builder.header("Authorization", it) }
        if (body != null) {
            builder.header("Content-Type", "application/json")
            builder.method(method, body.toString().toRequestBody(jsonType))
        } else {
            builder.method(method, null)
        }
        client.newCall(builder.build()).execute().use { response ->
            parseResponse(response)
        }
    }

    private fun parseResponse(response: Response): JSONObject {
        val text = response.body?.string().orEmpty()
        val json = try {
            if (text.isBlank()) JSONObject() else JSONObject(text)
        } catch (_: Exception) {
            JSONObject()
        }
        if (!response.isSuccessful) {
            val error = json.optJSONObject("error")
            throw ApiException(
                error?.optString("code", "HTTP_${response.code}") ?: "HTTP_${response.code}",
                error?.optString("message", "网络请求失败") ?: "网络请求失败",
                response.code
            )
        }
        return json
    }

    suspend fun registerDevice(name: String): DeviceCredentials {
        val result = call("/api/v1/devices", "POST", JSONObject().put("name", name))
        return DeviceCredentials(
            result.getString("deviceId"),
            result.getString("deviceToken"),
            result.getString("name")
        )
    }

    suspend fun updateDeviceName(name: String): String {
        val result = call("/api/v1/me", "PATCH", JSONObject().put("name", name))
        return result.optJSONObject("device")?.optString("name", name) ?: name
    }

    suspend fun createInvitation(kind: String = "couple"): JSONObject = call(
        "/api/v1/pairing/invitations",
        "POST",
        JSONObject().put("kind", kind)
    )

    suspend fun joinInvitation(code: String): JSONObject = call(
        "/api/v1/pairing/join",
        "POST",
        JSONObject().put("code", code)
    )

    suspend fun respondInvitation(invitationId: String, approved: Boolean): JSONObject = call(
        "/api/v1/pairing/respond",
        "POST",
        JSONObject().put("invitationId", invitationId).put("approved", approved)
    )

    /** Cancels the caller's own waiting/pending invitation (as owner or joiner). Idempotent on the server. */
    suspend fun cancelInvitation(): JSONObject = call("/api/v1/pairing/cancel", "POST", JSONObject())

    suspend fun createRecoveryCode(): String =
        call("/api/v1/recovery/code", "POST", JSONObject()).getString("code")

    suspend fun claimRecoveryCode(code: String): JSONObject = call(
        "/api/v1/recovery/claim",
        "POST",
        JSONObject().put("code", code)
    )

    suspend fun getPairing(): PairingState = parsePairing(call("/api/v1/pairing", "GET"))

    suspend fun getFeed(): FeedState = parseFeed(call("/api/v1/feed?limit=100", "GET"))

    suspend fun getOwnEvents(): List<StatusEvent> = parseFeed(call("/api/v1/feed?scope=self&limit=100", "GET")).events

    suspend fun getLocation(): LocationFeed = parseLocationFeed(call("/api/v1/location?limit=200", "GET"))

    suspend fun getOwnLocation(): LocationFeed = parseLocationFeed(call("/api/v1/location?scope=self&limit=200", "GET"))

    /**
     * Fetches a map tile directly from AMap's tile hosts (rotated for parallelism),
     * falling back to the self-hosted server proxy only if the direct request fails.
     * Direct fetching is much faster than relaying every tile through the server.
     */
    suspend fun fetchMapTile(zoom: Int, x: Int, y: Int): ByteArray? = withContext(Dispatchers.IO) {
        val host = "wprd0${(x + y) % 4 + 1}.is.autonavi.com"
        fetchTileBytes("https://$host/appmaptile?style=7&x=$x&y=$y&z=$zoom&ltype=11")
            ?: fetchTileBytes("${baseUrl()}/map/tiles/$zoom/$x/$y.png")
    }

    private fun fetchTileBytes(url: String): ByteArray? {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "image/png")
            .header("User-Agent", "TongpinLive/${BuildConfig.VERSION_NAME} map tile")
            .build()
        return runCatching {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) response.body?.bytes() else null
            }
        }.getOrNull()
    }

    suspend fun unpair(): JSONObject = call("/api/v1/unpair", "POST", JSONObject())

    fun connectRealtime(listener: WebSocketListener): WebSocket? {
        val auth = credentialsHeader() ?: return null
        val request = Request.Builder()
            .url("${baseUrl()}/ws")
            .header("Authorization", auth)
            .build()
        return client.newWebSocket(request, listener)
    }

    fun parsePairing(json: JSONObject): PairingState {
        val partner = json.optJSONObject("partner")?.let(::parseDevice)
        val joining = json.optJSONObject("joiningDevice")?.let(::parseDevice)
        val owner = json.optJSONObject("ownerDevice")?.let(::parseDevice)
        val pendingDeviceRequest = json.optJSONObject("pendingDeviceRequest")?.let { request ->
            val device = request.optJSONObject("device")?.let(::parseDevice) ?: return@let null
            DeviceRequest(request.optString("invitationId"), device, request.optStringOrNull("kind"))
        }
        return PairingState(
            state = json.optString("state", "unpaired"),
            role = json.optStringOrNull("role"),
            invitationKind = json.optStringOrNull("invitationKind"),
            invitationId = json.optStringOrNull("invitationId"),
            expiresAt = if (json.has("expiresAt")) json.optLong("expiresAt") else null,
            joiningDevice = joining,
            ownerDevice = owner,
            partner = partner,
            memberDeviceCount = json.optInt("memberDeviceCount", 1),
            canAddDevice = json.optBoolean("canAddDevice", false),
            pendingDeviceRequest = pendingDeviceRequest
        )
    }

    fun parseFeed(json: JSONObject): FeedState {
        val events = mutableListOf<StatusEvent>()
        val array = json.optJSONArray("events") ?: JSONArray()
        for (index in 0 until array.length()) {
            array.optJSONObject(index)?.let { events += parseStatus(it) }
        }
        val devices = mutableListOf<PartnerDeviceStatus>()
        val deviceArray = json.optJSONArray("devices") ?: JSONArray()
        for (index in 0 until deviceArray.length()) {
            deviceArray.optJSONObject(index)?.let { devices += parsePartnerDeviceStatus(it) }
        }
        return FeedState(
            partner = json.optJSONObject("partner")?.let(::parseDevice),
            status = json.optJSONObject("status")?.let(::parseStatus),
            events = events,
            devices = devices
        )
    }

    fun parseLocationFeed(json: JSONObject): LocationFeed {
        val points = mutableListOf<LocationPoint>()
        val array = json.optJSONArray("points") ?: JSONArray()
        for (index in 0 until array.length()) {
            array.optJSONObject(index)?.let { points += parseLocation(it) }
        }
        return LocationFeed(
            partner = json.optJSONObject("partner")?.let(::parseDevice),
            current = json.optJSONObject("current")?.let(::parseLocation),
            points = points
        )
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        optString(key).takeIf { it.isNotBlank() && it != "null" }

    fun parseLocation(json: JSONObject): LocationPoint = LocationPoint(
        eventId = json.optStringOrNull("eventId"),
        deviceId = json.optStringOrNull("deviceId"),
        deviceName = json.optStringOrNull("deviceName"),
        latitude = json.optDouble("latitude"),
        longitude = json.optDouble("longitude"),
        accuracy = json.optDouble("accuracy"),
        recordedAt = json.optLong("recordedAt"),
        receivedAt = json.optLong("receivedAt")
    )

    fun parseStatus(json: JSONObject): StatusEvent = StatusEvent(
        eventId = json.optStringOrNull("eventId"),
        deviceId = json.optStringOrNull("deviceId"),
        deviceName = json.optStringOrNull("deviceName"),
        kind = json.optString("kind", "screen_on"),
        packageName = json.optStringOrNull("packageName"),
        appName = json.optStringOrNull("appName"),
        startedAt = json.optLong("startedAt"),
        receivedAt = json.optLong("receivedAt"),
        screenState = json.optString("screenState", "unknown"),
        batteryPercent = if (json.has("batteryPercent") && !json.isNull("batteryPercent")) json.optInt("batteryPercent") else null,
        isCharging = if (json.has("isCharging") && !json.isNull("isCharging")) json.optBoolean("isCharging") else null
    )

    fun parsePartnerDeviceStatus(json: JSONObject): PartnerDeviceStatus = PartnerDeviceStatus(
        id = json.optString("id"),
        name = json.optString("name", "对方设备"),
        lastSeenAt = json.optLong("lastSeenAt"),
        batteryPercent = if (json.has("batteryPercent") && !json.isNull("batteryPercent")) json.optInt("batteryPercent") else null,
        isCharging = if (json.has("isCharging") && !json.isNull("isCharging")) json.optBoolean("isCharging") else null,
        currentAppName = json.optStringOrNull("currentAppName"),
        currentStatusKind = json.optStringOrNull("currentStatusKind"),
        screenState = json.optString("screenState", "unknown"),
        statusReceivedAt = json.optLong("statusReceivedAt"),
        batteryUpdatedAt = json.optLong("batteryUpdatedAt"),
        locationUpdatedAt = json.optLong("locationUpdatedAt"),
        isLocationSource = json.optBoolean("isLocationSource", false),
        stepsToday = if (json.has("stepsToday") && !json.isNull("stepsToday")) json.optInt("stepsToday") else null
    )

    fun parseDevice(json: JSONObject): DeviceSummary = DeviceSummary(
        id = json.optString("id"),
        name = json.optString("name", "对方设备"),
        lastSeenAt = json.optLong("lastSeenAt")
    )
}
