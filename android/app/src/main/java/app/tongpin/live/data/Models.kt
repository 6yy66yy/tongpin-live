package app.tongpin.live.data

data class DeviceSummary(
    val id: String,
    val name: String,
    val lastSeenAt: Long = 0L
)

data class DeviceCredentials(
    val deviceId: String,
    val deviceToken: String,
    val name: String
)

data class PairingState(
    val state: String = "unpaired",
    val role: String? = null,
    val invitationKind: String? = null,
    val invitationId: String? = null,
    val expiresAt: Long? = null,
    val joiningDevice: DeviceSummary? = null,
    val ownerDevice: DeviceSummary? = null,
    val partner: DeviceSummary? = null,
    val memberDeviceCount: Int = 1,
    val canAddDevice: Boolean = false,
    val pendingDeviceRequest: DeviceRequest? = null
)

data class DeviceRequest(
    val invitationId: String,
    val device: DeviceSummary,
    val kind: String? = null
)

data class StatusEvent(
    val eventId: String? = null,
    val deviceId: String? = null,
    val deviceName: String? = null,
    val kind: String,
    val packageName: String? = null,
    val appName: String? = null,
    val startedAt: Long,
    val receivedAt: Long,
    val screenState: String = "unknown",
    val batteryPercent: Int? = null,
    val isCharging: Boolean? = null
)

data class PartnerDeviceStatus(
    val id: String,
    val name: String,
    val lastSeenAt: Long = 0L,
    val batteryPercent: Int? = null,
    val isCharging: Boolean? = null,
    val currentAppName: String? = null,
    val currentStatusKind: String? = null,
    val screenState: String = "unknown",
    val statusReceivedAt: Long = 0L,
    val batteryUpdatedAt: Long = 0L,
    val locationUpdatedAt: Long = 0L,
    val isLocationSource: Boolean = false,
    val stepsToday: Int? = null
)

data class FeedState(
    val partner: DeviceSummary? = null,
    val status: StatusEvent? = null,
    val events: List<StatusEvent> = emptyList(),
    val devices: List<PartnerDeviceStatus> = emptyList()
)

data class LocationPoint(
    val eventId: String? = null,
    val deviceId: String? = null,
    val deviceName: String? = null,
    val latitude: Double,
    val longitude: Double,
    val accuracy: Double = 0.0,
    val recordedAt: Long,
    val receivedAt: Long
)

data class LocationFeed(
    val partner: DeviceSummary? = null,
    val current: LocationPoint? = null,
    val points: List<LocationPoint> = emptyList()
)
