package app.tongpin.live.ui

import android.app.Application
import android.content.Intent
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.tongpin.live.BuildConfig
import app.tongpin.live.data.DeviceCredentials
import app.tongpin.live.data.FeedState
import app.tongpin.live.data.PairingState
import app.tongpin.live.data.Prefs
import app.tongpin.live.data.StatusEvent
import app.tongpin.live.data.LocationFeed
import app.tongpin.live.network.ApiClient
import app.tongpin.live.network.ApiException
import app.tongpin.live.service.RealtimeService
import app.tongpin.live.service.LocationSharingService
import app.tongpin.live.util.AppCatalog
import app.tongpin.live.util.InstalledApp
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

enum class AppTab { HOME, MAP, HISTORY, SETTINGS, PRIVACY }

private const val MIN_REFRESH_INTERVAL_MS = 800L

data class TongpinUiState(
    val pairing: PairingState = PairingState(),
    val feed: FeedState = FeedState(),
    val location: LocationFeed = LocationFeed(),
    val inviteCode: String? = null,
    val inviteExpiresAt: Long = 0L,
    val inviteKind: String? = null,
    val deviceName: String = "我的手机",
    val serverBaseUrl: String = BuildConfig.SERVER_BASE_URL,
    val locationSharingEnabled: Boolean = false,
    val connectionState: String = "unknown",
    val selectedTab: AppTab = AppTab.HOME,
    val installedApps: List<InstalledApp> = emptyList(),
    val isBusy: Boolean = false,
    val isLocationRefreshing: Boolean = false,
    val error: String? = null
)

class TongpinViewModel(application: Application) : AndroidViewModel(application) {
    private val _state = MutableStateFlow(TongpinUiState())
    val state: StateFlow<TongpinUiState> = _state.asStateFlow()
    private var pollingJob: Job? = null
    private var refreshJob: Job? = null
    private var locationRefreshJob: Job? = null
    private val refreshMutex = Mutex()
    private var lastRefreshAt = 0L

    init {
        Prefs.init(application)
        update {
            it.copy(
                inviteCode = Prefs.invitationCode,
                inviteExpiresAt = Prefs.invitationExpiresAt,
                inviteKind = Prefs.invitationKind,
                deviceName = Prefs.deviceName,
                serverBaseUrl = ApiClient.baseUrl(),
                locationSharingEnabled = Prefs.locationSharingEnabled,
                connectionState = Prefs.connectionState
            )
        }
        applyRealtimeSnapshot(includeFeed = true, includeLocation = true)
        refresh()
    }

    fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            update { it.copy(isBusy = true) }
            try {
                refreshNow()
            } finally {
                refreshJob = null
                update { it.copy(isBusy = false) }
            }
        }
    }

    fun onRealtimeUpdate(type: String?) {
        when (type) {
            RealtimeService.UPDATE_FEED -> applyRealtimeSnapshot(includeFeed = true, includeLocation = false)
            RealtimeService.UPDATE_LOCATION -> {
                locationRefreshJob?.cancel()
                locationRefreshJob = null
                applyRealtimeSnapshot(includeFeed = true, includeLocation = true)
                update { it.copy(isLocationRefreshing = false) }
            }
            RealtimeService.UPDATE_CONNECTION -> update { it.copy(connectionState = Prefs.connectionState) }
            RealtimeService.UPDATE_PAIRING -> refresh()
            else -> applyRealtimeSnapshot(includeFeed = true, includeLocation = true)
        }
    }

    private fun applyRealtimeSnapshot(includeFeed: Boolean, includeLocation: Boolean) {
        val feed = if (includeFeed) {
            RealtimeService.partnerFeedJson()?.let { json -> runCatching { ApiClient.parseFeed(JSONObject(json)) }.getOrNull() }
        } else null
        val location = if (includeLocation) {
            RealtimeService.partnerLocationJson()?.let { json -> runCatching { ApiClient.parseLocationFeed(JSONObject(json)) }.getOrNull() }
        } else null
        update {
            it.copy(
                feed = feed ?: it.feed,
                location = location ?: it.location,
                connectionState = Prefs.connectionState
            )
        }
    }

    fun requestPartnerLocation() {
        if (_state.value.pairing.state != "paired") return
        locationRefreshJob?.cancel()
        update { it.copy(isLocationRefreshing = true, error = null) }
        RealtimeService.requestPartnerLocation(getApplication())
        locationRefreshJob = viewModelScope.launch {
            delay(15_000L)
            update { it.copy(isLocationRefreshing = false) }
            locationRefreshJob = null
        }
    }

    private suspend fun refreshNow() = refreshMutex.withLock {
        if (!Prefs.hasCredentials()) {
            update { it.copy(pairing = PairingState(), feed = FeedState(), location = LocationFeed(), isBusy = false) }
            return@withLock
        }
        val now = SystemClock.elapsedRealtime()
        if (now - lastRefreshAt < MIN_REFRESH_INTERVAL_MS) return@withLock
        lastRefreshAt = now
        runCatching {
            val pairing = ApiClient.getPairing()
            val (feed, location) = if (pairing.state == "paired") {
                coroutineScope {
                    val feedDeferred = async { ApiClient.getFeed() }
                    val locationDeferred = async { ApiClient.getLocation() }
                    feedDeferred.await() to locationDeferred.await()
                }
            } else {
                _state.value.feed to _state.value.location
            }
            val keepDeviceInvite = Prefs.invitationKind == "device"
            update {
                it.copy(
                    pairing = pairing,
                    feed = feed,
                    location = location,
                    connectionState = Prefs.connectionState,
                    inviteCode = if (pairing.state == "paired" && !keepDeviceInvite) null else Prefs.invitationCode,
                    inviteExpiresAt = Prefs.invitationExpiresAt,
                    inviteKind = if (pairing.state == "paired" && !keepDeviceInvite) null else Prefs.invitationKind,
                    isBusy = false,
                    error = null
                )
            }
            if (pairing.state == "paired") {
                if (!keepDeviceInvite) {
                    Prefs.invitationCode = null
                    Prefs.invitationKind = null
                }
                RealtimeService.start(getApplication())
                stopPolling()
            }
        }.onFailure { error ->
            update { it.copy(isBusy = false, error = friendlyError(error)) }
        }
    }

    fun chooseTab(tab: AppTab) {
        update { it.copy(selectedTab = tab) }
        if (tab == AppTab.PRIVACY && _state.value.installedApps.isEmpty()) {
            viewModelScope.launch {
                val apps = AppCatalog.load(getApplication())
                update { it.copy(installedApps = apps) }
            }
        }
    }

    fun setDeviceName(name: String) {
        update { it.copy(deviceName = name) }
    }

    fun saveDeviceName(rawName: String) {
        val name = rawName.trim()
        if (name.isEmpty() || name.length > 24) {
            update { it.copy(error = "设备名称需要 1 到 24 个字符") }
            return
        }
        if (!Prefs.hasCredentials()) {
            Prefs.deviceName = name
            update { it.copy(deviceName = name) }
            return
        }
        viewModelScope.launch {
            update { it.copy(isBusy = true, error = null) }
            runCatching {
                val savedName = ApiClient.updateDeviceName(name)
                Prefs.deviceName = savedName
                update { it.copy(deviceName = savedName) }
                refreshNow()
            }.onFailure { error ->
                update { it.copy(isBusy = false, error = friendlyError(error)) }
            }
            update { it.copy(isBusy = false) }
        }
    }

    fun normalizeServerUrl(raw: String): String? = ApiClient.normalizeServerUrl(raw)

    fun saveServerBaseUrl(raw: String) {
        val normalized = ApiClient.normalizeServerUrl(raw)
        if (normalized == null) {
            update { it.copy(error = "请输入有效的 HTTPS 地址，例如 tongpin.example.com 或 https://tongpin.example.com/tongpin") }
            return
        }
        if (normalized == ApiClient.baseUrl()) {
            update { it.copy(serverBaseUrl = normalized, error = null) }
            return
        }
        RealtimeService.stop(getApplication())
        LocationSharingService.stop(getApplication())
        Prefs.clearCredentials()
        Prefs.serverBaseUrl = normalized
        stopPolling()
        lastRefreshAt = 0L
        update {
            it.copy(
                serverBaseUrl = normalized,
                pairing = PairingState(),
                feed = FeedState(),
                location = LocationFeed(),
                locationSharingEnabled = false,
                inviteCode = null,
                inviteExpiresAt = 0L,
                inviteKind = null,
                connectionState = "unknown",
                isBusy = false,
                error = null
            )
        }
    }

    fun resetServerBaseUrl() = saveServerBaseUrl(BuildConfig.SERVER_BASE_URL)

    suspend fun testServerBaseUrl(raw: String): String = ApiClient.testConnection(raw)

    fun createInvitation() {
        val name = _state.value.deviceName.trim()
        if (name.isEmpty()) {
            update { it.copy(error = "先填写设备名称") }
            return
        }
        viewModelScope.launch {
            update { it.copy(isBusy = true, error = null) }
            runCatching {
                ensureDevice(name)
                val invitation = ApiClient.createInvitation("couple")
                val code = invitation.getString("code")
                val expiresAt = invitation.getLong("expiresAt")
                Prefs.invitationCode = code
                Prefs.invitationExpiresAt = expiresAt
                Prefs.invitationKind = "couple"
                RealtimeService.start(getApplication())
                update { it.copy(inviteCode = code, inviteExpiresAt = expiresAt, inviteKind = "couple", isBusy = false) }
                startPolling()
            }.onFailure { error -> update { it.copy(isBusy = false, error = friendlyError(error)) } }
        }
    }

    fun createDeviceInvitation() {
        viewModelScope.launch {
            update { it.copy(isBusy = true, error = null) }
            runCatching {
                val invitation = ApiClient.createInvitation("device")
                val code = invitation.getString("code")
                val expiresAt = invitation.getLong("expiresAt")
                Prefs.invitationCode = code
                Prefs.invitationExpiresAt = expiresAt
                Prefs.invitationKind = "device"
                RealtimeService.start(getApplication())
                update { it.copy(inviteCode = code, inviteExpiresAt = expiresAt, inviteKind = "device", isBusy = false) }
                startPolling()
            }.onFailure { error -> update { it.copy(isBusy = false, error = friendlyError(error)) } }
        }
    }

    fun joinInvitation(code: String) {
        val name = _state.value.deviceName.trim()
        val normalized = code.filter { it.isDigit() }
        if (name.isEmpty()) {
            update { it.copy(error = "先填写设备名称") }
            return
        }
        if (normalized.length != 8) {
            update { it.copy(error = "配对码需要 8 位数字") }
            return
        }
        viewModelScope.launch {
            update { it.copy(isBusy = true, error = null) }
            runCatching {
                ensureDevice(name)
                ApiClient.joinInvitation(normalized)
                RealtimeService.start(getApplication())
                refreshNow()
                startPolling()
            }.onFailure { error -> update { it.copy(isBusy = false, error = friendlyError(error)) } }
        }
    }

    fun approveInvitation(invitationId: String, approved: Boolean) {
        viewModelScope.launch {
            update { it.copy(isBusy = true, error = null) }
            runCatching {
                ApiClient.respondInvitation(invitationId, approved)
                refreshNow()
            }.onFailure { error -> update { it.copy(isBusy = false, error = friendlyError(error)) } }
        }
    }

    fun toggleSharing(enabled: Boolean) {
        Prefs.sharingEnabled = enabled
        if (enabled) {
            Prefs.connectionState = "connecting"
            RealtimeService.start(getApplication())
        } else {
            Prefs.connectionState = "disabled"
            RealtimeService.stop(getApplication())
        }
        if (!enabled && Prefs.locationSharingEnabled) {
            Prefs.locationSharingEnabled = false
            LocationSharingService.stop(getApplication())
        }
        update { it.copy(locationSharingEnabled = if (enabled) it.locationSharingEnabled else false, connectionState = Prefs.connectionState, error = null) }
    }

    fun toggleLocationSharing(enabled: Boolean, granted: Boolean) {
        if (enabled && !granted) {
            update { it.copy(error = "请先允许定位权限") }
            return
        }
        Prefs.locationSharingEnabled = enabled
        if (enabled) LocationSharingService.start(getApplication()) else LocationSharingService.stop(getApplication())
        update { it.copy(locationSharingEnabled = enabled, error = null) }
    }

    fun toggleHidden(packageName: String, hidden: Boolean) {
        val current = Prefs.hiddenPackages.toMutableSet()
        if (hidden) current += packageName else current -= packageName
        Prefs.hiddenPackages = current
        update { it.copy(error = null) }
    }

    fun unpair() {
        viewModelScope.launch {
            update { it.copy(isBusy = true, error = null) }
            runCatching { if (Prefs.hasCredentials()) ApiClient.unpair() }
                .onSuccess {
                    RealtimeService.stop(getApplication())
                    Prefs.clearCredentials()
                    LocationSharingService.stop(getApplication())
                    update { it.copy(pairing = PairingState(), feed = FeedState(), location = LocationFeed(), locationSharingEnabled = false, inviteCode = null, inviteKind = null, isBusy = false) }
                }
                .onFailure { error -> update { it.copy(isBusy = false, error = friendlyError(error)) } }
        }
    }

    fun clearError() = update { it.copy(error = null) }

    private suspend fun ensureDevice(name: String): DeviceCredentials {
        Prefs.deviceName = name
        if (Prefs.hasCredentials()) return DeviceCredentials(Prefs.deviceId!!, Prefs.deviceToken!!, name)
        val credentials = ApiClient.registerDevice(name)
        Prefs.deviceId = credentials.deviceId
        Prefs.deviceToken = credentials.deviceToken
        Prefs.deviceName = credentials.name
        return credentials
    }

    private fun startPolling() {
        if (pollingJob?.isActive == true) return
        pollingJob = viewModelScope.launch {
            repeat(120) {
                delay(5_000)
                refreshNow()
                if (_state.value.pairing.state == "paired") return@launch
            }
        }
    }

    private fun stopPolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    private fun update(reducer: (TongpinUiState) -> TongpinUiState) {
        _state.value = reducer(_state.value)
    }

    private fun friendlyError(error: Throwable): String = when (error) {
        is ApiException -> error.message
        else -> error.message ?: "网络连接失败，请稍后重试"
    }

    override fun onCleared() {
        stopPolling()
        locationRefreshJob?.cancel()
        super.onCleared()
    }
}
