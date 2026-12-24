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
import app.tongpin.live.network.UpdateChecker
import app.tongpin.live.network.ApiException
import app.tongpin.live.service.RealtimeService
import app.tongpin.live.service.LocationSharingService
import app.tongpin.live.util.AppCatalog
import app.tongpin.live.util.InstalledApp
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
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

enum class HistoryScope { PARTNER, SELF }

private const val MIN_REFRESH_INTERVAL_MS = 800L
private const val POLL_INTERVAL_MS = 5_000L
/** Used only when the server has not told us an expiry yet (e.g. right after joining). */
private const val POLLING_FALLBACK_MS = 12 * 60_000L
/** After expiry, keep retrying the final check this long in case the network is briefly down. */
private const val POLLING_GRACE_MS = 60_000L

data class TongpinUiState(
    val pairing: PairingState = PairingState(),
    val feed: FeedState = FeedState(),
    val ownEvents: List<StatusEvent> = emptyList(),
    val historyScope: HistoryScope = HistoryScope.PARTNER,
    val location: LocationFeed = LocationFeed(),
    val ownLocation: LocationFeed = LocationFeed(),
    val inviteCode: String? = null,
    val inviteExpiresAt: Long = 0L,
    val inviteKind: String? = null,
    val recoveryCode: String? = null,
    val updateVersion: String? = null,
    val updateUrl: String? = null,
    val isCheckingUpdate: Boolean = false,
    val updateChecked: Boolean = false,
    /** The couple invitation this device created has expired; the waiting screen offers regenerate/cancel. */
    val inviteExpired: Boolean = false,
    val isCreatingInvitation: Boolean = false,
    val creatingInviteKind: String? = null,
    val isJoiningInvitation: Boolean = false,
    val isCancellingInvitation: Boolean = false,
    val deviceName: String = "我的手机",
    val serverBaseUrl: String = BuildConfig.SERVER_BASE_URL,
    val locationSharingEnabled: Boolean = false,
    val connectionState: String = "unknown",
    val selectedTab: AppTab = AppTab.HOME,
    val installedApps: List<InstalledApp> = emptyList(),
    val hiddenPackages: Set<String> = emptySet(),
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
        checkUpdate()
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
            update { it.copy(pairing = PairingState(), feed = FeedState(), ownEvents = emptyList(), location = LocationFeed(), ownLocation = LocationFeed(), isBusy = false) }
            return@withLock
        }
        val now = SystemClock.elapsedRealtime()
        if (now - lastRefreshAt < MIN_REFRESH_INTERVAL_MS) return@withLock
        lastRefreshAt = now
        runCatching {
            val pairing = ApiClient.getPairing()
            val feed: FeedState
            val location: LocationFeed
            val ownEvents: List<StatusEvent>
            val ownLocation: LocationFeed
            if (pairing.state == "paired") {
                coroutineScope {
                    val feedDeferred = async { ApiClient.getFeed() }
                    val locationDeferred = async { ApiClient.getLocation() }
                    val ownEventsDeferred = async { runCatching { ApiClient.getOwnEvents() }.getOrDefault(emptyList()) }
                    val ownLocationDeferred = async { runCatching { ApiClient.getOwnLocation() }.getOrDefault(LocationFeed()) }
                    feed = feedDeferred.await()
                    location = locationDeferred.await()
                    ownEvents = ownEventsDeferred.await()
                    ownLocation = ownLocationDeferred.await()
                }
            } else {
                feed = _state.value.feed
                location = _state.value.location
                ownEvents = _state.value.ownEvents
                ownLocation = _state.value.ownLocation
            }
            val keepDeviceInvite = Prefs.invitationKind == "device" || Prefs.invitationKind == "recovery"
            val previousState = _state.value.pairing.state
            val nowMs = System.currentTimeMillis()
            // Our own couple invitation just expired (or was rejected/cancelled) while we
            // were on the waiting screen: keep that screen up with a regenerate option
            // instead of silently bouncing back to setup.
            val inviteJustExpired = pairing.state == "unpaired" &&
                (previousState == "waiting" || previousState == "pending") &&
                Prefs.invitationKind == "couple" &&
                !Prefs.invitationCode.isNullOrBlank()
            // A stored invitation that already expired before this session (e.g. app
            // reopened later) is stale: drop it quietly and show the setup screen.
            val staleStoredInvite = pairing.state == "unpaired" &&
                previousState == "unpaired" &&
                !_state.value.inviteExpired &&
                Prefs.invitationExpiresAt in 1..nowMs
            if (staleStoredInvite) {
                Prefs.invitationCode = null
                Prefs.invitationKind = null
                Prefs.invitationExpiresAt = 0L
            }
            val serverExpiresAt = pairing.expiresAt?.takeIf { it > 0L }
            if (serverExpiresAt != null && !Prefs.invitationCode.isNullOrBlank()) {
                Prefs.invitationExpiresAt = serverExpiresAt
            }
            update {
                it.copy(
                    pairing = pairing,
                    feed = feed,
                    ownEvents = ownEvents,
                    location = location,
                    ownLocation = ownLocation,
                    connectionState = Prefs.connectionState,
                    inviteCode = when {
                        pairing.state == "paired" && !keepDeviceInvite -> null
                        staleStoredInvite -> null
                        else -> Prefs.invitationCode
                    },
                    inviteExpiresAt = if (staleStoredInvite) 0L else serverExpiresAt ?: Prefs.invitationExpiresAt,
                    inviteKind = when {
                        pairing.state == "paired" && !keepDeviceInvite -> null
                        staleStoredInvite -> null
                        else -> Prefs.invitationKind
                    },
                    inviteExpired = when {
                        pairing.state == "paired" -> false
                        inviteJustExpired -> true
                        pairing.state == "waiting" || pairing.state == "pending" -> false
                        else -> it.inviteExpired
                    },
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
                // A device invitation can still be outstanding while paired; keep
                // polling for it so its expiry is noticed too.
                if (keepDeviceInvite && !Prefs.invitationCode.isNullOrBlank() && Prefs.invitationExpiresAt > nowMs) {
                    if (pollingJob?.isActive != true) startPolling()
                } else {
                    stopPolling()
                }
            } else if (pairing.state == "waiting" || pairing.state == "pending") {
                if (pollingJob?.isActive != true) startPolling()
            }
        }.onFailure { error ->
            update { it.copy(isBusy = false, error = friendlyError(error)) }
        }
    }

    fun chooseTab(tab: AppTab) {
        update { it.copy(selectedTab = tab) }
        if (tab == AppTab.HISTORY) refresh()
        if (tab == AppTab.PRIVACY && _state.value.installedApps.isEmpty()) {
            viewModelScope.launch {
                val apps = AppCatalog.load(getApplication())
                update { it.copy(installedApps = apps, hiddenPackages = Prefs.hiddenPackages) }
            }
        }
    }

    fun chooseHistoryScope(scope: HistoryScope) {
        if (_state.value.historyScope == scope) return
        update { it.copy(historyScope = scope, error = null) }
        refresh()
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
                ownEvents = emptyList(),
                historyScope = HistoryScope.PARTNER,
                location = LocationFeed(),
                ownLocation = LocationFeed(),
                locationSharingEnabled = false,
                inviteCode = null,
                inviteExpiresAt = 0L,
                inviteKind = null,
                inviteExpired = false,
                connectionState = "unknown",
                isBusy = false,
                error = null
            )
        }
    }

    fun resetServerBaseUrl() = saveServerBaseUrl(BuildConfig.SERVER_BASE_URL)

    suspend fun testServerBaseUrl(raw: String): String = ApiClient.testConnection(raw)

    fun createInvitation() {
        // Guard synchronously so a double tap cannot create two invitations.
        if (_state.value.isCreatingInvitation || _state.value.isCancellingInvitation) return
        val name = _state.value.deviceName.trim()
        if (name.isEmpty()) {
            update { it.copy(error = "先填写设备名称") }
            return
        }
        update { it.copy(isCreatingInvitation = true, isBusy = true, error = null) }
        viewModelScope.launch {
            runCatching {
                ensureDevice(name)
                createInvitationNow("couple")
            }.onFailure { error -> update { it.copy(error = friendlyError(error)) } }
            update { it.copy(isCreatingInvitation = false, creatingInviteKind = null, isBusy = false) }
        }
    }

    /** Quiet daily check; manual=true from the Settings row. */
    fun checkUpdate(manual: Boolean = false) {
        if (_state.value.isCheckingUpdate) return
        val now = System.currentTimeMillis()
        if (!manual && now - Prefs.lastUpdateCheckAt < 24 * 60 * 60_000L) {
            // Drop a cached update that is no longer newer (e.g. just installed).
            val cached = Prefs.availableUpdateVersion
            if (cached.isNullOrBlank() || !UpdateChecker.isNewer(cached, BuildConfig.VERSION_NAME)) {
                Prefs.availableUpdateVersion = null
                Prefs.availableUpdateUrl = null
                update { it.copy(updateVersion = null, updateUrl = null) }
            } else {
                update { it.copy(updateVersion = cached, updateUrl = Prefs.availableUpdateUrl) }
            }
            return
        }
        update { it.copy(isCheckingUpdate = true) }
        viewModelScope.launch {
            val info = UpdateChecker.check()
            Prefs.lastUpdateCheckAt = System.currentTimeMillis()
            Prefs.availableUpdateVersion = info?.version
            Prefs.availableUpdateUrl = info?.downloadUrl
            update {
                it.copy(
                    updateVersion = info?.version,
                    updateUrl = info?.downloadUrl,
                    isCheckingUpdate = false,
                    updateChecked = true
                )
            }
        }
    }

    fun createRecoveryInvitation() {
        if (_state.value.isCreatingInvitation || _state.value.isCancellingInvitation) return
        update { it.copy(isCreatingInvitation = true, creatingInviteKind = "recovery", isBusy = true, error = null) }
        viewModelScope.launch {
            runCatching {
                createInvitationNow("recovery")
            }.onFailure { error -> update { it.copy(error = friendlyError(error)) } }
            update { it.copy(isCreatingInvitation = false, creatingInviteKind = null, isBusy = false) }
        }
    }

    fun createRecoveryCode() {
        if (_state.value.isBusy) return
        update { it.copy(isBusy = true, error = null) }
        viewModelScope.launch {
            runCatching {
                val code = ApiClient.createRecoveryCode()
                update { it.copy(recoveryCode = code) }
            }.onFailure { error -> update { it.copy(error = friendlyError(error)) } }
            update { it.copy(isBusy = false) }
        }
    }

    fun createDeviceInvitation() {
        if (_state.value.isCreatingInvitation || _state.value.isCancellingInvitation) return
        update { it.copy(isCreatingInvitation = true, creatingInviteKind = "device", isBusy = true, error = null) }
        viewModelScope.launch {
            runCatching {
                createInvitationNow("device")
            }.onFailure { error -> update { it.copy(error = friendlyError(error)) } }
            update { it.copy(isCreatingInvitation = false, creatingInviteKind = null, isBusy = false) }
        }
    }

    private suspend fun createInvitationNow(kind: String) {
        val invitation = ApiClient.createInvitation(kind)
        val code = invitation.getString("code")
        val expiresAt = invitation.getLong("expiresAt")
        Prefs.invitationCode = code
        Prefs.invitationExpiresAt = expiresAt
        Prefs.invitationKind = kind
        RealtimeService.start(getApplication())
        update {
            it.copy(
                // Move to the waiting screen immediately instead of waiting for the
                // next poll to discover the new state.
                pairing = if (kind == "couple") {
                    PairingState(state = "waiting", role = "owner", invitationKind = kind, expiresAt = expiresAt)
                } else {
                    it.pairing
                },
                inviteCode = code,
                inviteExpiresAt = expiresAt,
                inviteKind = kind,
                inviteExpired = false
            )
        }
        lastRefreshAt = 0L
        refreshNow()
        startPolling()
    }

    /**
     * Cancels the outstanding invitation and returns to the setup screen (couple) or
     * clears the device code (device). Best-effort on the server: older servers without
     * the cancel endpoint still let the user leave locally, and the code then simply
     * expires on its own within 10 minutes.
     */
    fun cancelInvitation() {
        if (_state.value.isCancellingInvitation || _state.value.isCreatingInvitation) return
        val kind = _state.value.inviteKind ?: _state.value.pairing.invitationKind
        val alreadyExpired = _state.value.inviteExpired ||
            (_state.value.inviteExpiresAt in 1..System.currentTimeMillis())
        update { it.copy(isCancellingInvitation = true, isBusy = true, error = null) }
        stopPolling()
        viewModelScope.launch {
            val serverConfirmed = runCatching {
                if (Prefs.hasCredentials()) ApiClient.cancelInvitation()
            }.isSuccess
            Prefs.invitationCode = null
            Prefs.invitationKind = null
            Prefs.invitationExpiresAt = 0L
            lastRefreshAt = 0L
            update {
                it.copy(
                    pairing = if (kind == "device" && it.pairing.state == "paired") it.pairing else PairingState(),
                    inviteCode = null,
                    inviteExpiresAt = 0L,
                    inviteKind = null,
                    inviteExpired = false,
                    isCancellingInvitation = false,
                    isBusy = false,
                    error = if (serverConfirmed || alreadyExpired) null else "已返回；服务端未确认取消，旧配对码最迟 10 分钟后失效"
                )
            }
            // Reconcile with the server (e.g. the other side approved in the meantime).
            refreshNow()
            // If the server still reports the invitation as outstanding (older server
            // without the cancel endpoint, or a join raced the cancel), honour the
            // user's cancel locally instead of bouncing back to the waiting screen.
            if (_state.value.pairing.state == "waiting" || _state.value.pairing.state == "pending") {
                stopPolling()
                update { it.copy(pairing = PairingState(), inviteExpired = false) }
            }
        }
    }

    fun joinInvitation(code: String) {
        if (_state.value.isJoiningInvitation || _state.value.isCancellingInvitation) return
        val name = _state.value.deviceName.trim()
        val normalized = code.filter { it.isDigit() }
        val recoveryRaw = code.filter { it.isLetterOrDigit() }
        val isRecoveryCode = normalized.length != 8 && recoveryRaw.length == 20
        if (name.isEmpty()) {
            update { it.copy(error = "先填写设备名称") }
            return
        }
        if (normalized.length != 8 && !isRecoveryCode) {
            update { it.copy(error = "请输入 8 位配对码，或 20 位恢复码") }
            return
        }
        update { it.copy(isJoiningInvitation = true, isBusy = true, error = null) }
        viewModelScope.launch {
            runCatching {
                ensureDevice(name)
                if (isRecoveryCode) ApiClient.claimRecoveryCode(code) else ApiClient.joinInvitation(normalized)
                RealtimeService.start(getApplication())
                lastRefreshAt = 0L
                refreshNow()
                startPolling()
            }.onFailure { error -> update { it.copy(error = friendlyError(error)) } }
            update { it.copy(isJoiningInvitation = false, isBusy = false) }
        }
    }

    fun approveInvitation(invitationId: String, approved: Boolean) {
        if (_state.value.isBusy) return
        update { it.copy(isBusy = true, error = null) }
        viewModelScope.launch {
            runCatching {
                ApiClient.respondInvitation(invitationId, approved)
                lastRefreshAt = 0L
                refreshNow()
            }.onFailure { error -> update { it.copy(error = friendlyError(error)) } }
            update { it.copy(isBusy = false) }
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
        // Drive the switch from UI state: reading SharedPreferences directly
        // in composition never recomposes, so toggles looked stuck.
        update { it.copy(hiddenPackages = current.toSet(), error = null) }
    }

    fun unpair() {
        viewModelScope.launch {
            update { it.copy(isBusy = true, error = null) }
            runCatching { if (Prefs.hasCredentials()) ApiClient.unpair() }
                .onSuccess {
                    RealtimeService.stop(getApplication())
                    Prefs.clearCredentials()
                    LocationSharingService.stop(getApplication())
                    stopPolling()
                    update { it.copy(pairing = PairingState(), feed = FeedState(), ownEvents = emptyList(), historyScope = HistoryScope.PARTNER, location = LocationFeed(), ownLocation = LocationFeed(), locationSharingEnabled = false, inviteCode = null, inviteExpiresAt = 0L, inviteKind = null, inviteExpired = false, isBusy = false) }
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

    /**
     * Polls pairing state until paired/unpaired, driven by the invitation's actual
     * expiry time rather than a fixed iteration count. The last check is scheduled
     * just after expiry so the server has already marked the invitation expired and
     * the UI can switch to the regenerate state instead of freezing at "0 分钟".
     */
    private fun startPolling() {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            val fallbackDeadline = System.currentTimeMillis() + POLLING_FALLBACK_MS
            while (isActive) {
                val expiresAt = maxOf(_state.value.inviteExpiresAt, _state.value.pairing.expiresAt ?: 0L)
                val deadline = if (expiresAt > 0L) expiresAt else fallbackDeadline
                val remainingMs = deadline - System.currentTimeMillis()
                val waitMs = if (remainingMs <= 0L) {
                    POLL_INTERVAL_MS
                } else {
                    minOf(POLL_INTERVAL_MS, remainingMs + 1_000L)
                }
                delay(waitMs)
                refreshNow()
                val state = _state.value
                val deviceInviteOutstanding = state.inviteKind == "device" &&
                    !state.inviteCode.isNullOrBlank() &&
                    state.inviteExpiresAt > System.currentTimeMillis()
                if (state.pairing.state == "unpaired") break
                if (state.pairing.state == "paired" && !deviceInviteOutstanding) break
                if (System.currentTimeMillis() > deadline + POLLING_GRACE_MS) break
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
