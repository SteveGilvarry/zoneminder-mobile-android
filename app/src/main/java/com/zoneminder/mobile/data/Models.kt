package com.zoneminder.mobile.data

data class Paginated<T>(
    val items: List<T>,
    val total: Int,
    val perPage: Int,
    val currentPage: Int,
    val lastPage: Int,
)

data class LoginResponse(
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String,
    val expiresIn: Long,
)

data class Monitor(
    val id: Int,
    val name: String,
    val width: Int,
    val height: Int,
    val orientation: String,
    val capturing: String,
    val analysing: String,
    val recording: String,
    val enabled: Int,
    val controllable: Int,
) {
    val isCapturing: Boolean get() = capturing != "None"
    val isEnabled: Boolean get() = enabled == 1
    val hasPtz: Boolean get() = controllable == 1

    /** Display rotation in degrees parsed from `orientation` (e.g. "ROTATE_90" -> 90f). */
    val rotationDegrees: Float get() = orientation.filter { it.isDigit() }.toFloatOrNull() ?: 0f
}

data class Event(
    val id: Long,
    val monitorId: Int,
    val name: String,
    val startDateTime: String?,
    val endDateTime: String?,
    val cause: String?,
    val frames: Int,
    val alarmFrames: Int,
    val maxScore: Int?,
    val archived: Int,
    val orientation: String?,
) {
    /**
     * Display rotation in degrees from the event's own recorded `orientation` (e.g. "Rotate90"
     * -> 90f). Events are stored un-rotated, so this drives playback rotation. Nullable so a
     * missing value never breaks decoding.
     */
    val rotationDegrees: Float get() = (orientation ?: "").filter { it.isDigit() }.toFloatOrNull() ?: 0f

    /** Useful label: ZoneMinder names many events "New Event" — fall back to the id then. */
    val displayName: String get() = if (name.isBlank() || name == "New Event") "Event $id" else name
}

data class LiveStartResponse(
    val monitorId: Int,
    val status: String,
    val hlsPlaylist: String?,
    val webrtcSignaling: String?,
)

data class EventVideoInfo(
    val eventId: Long,
    val videoCodec: String?,
    val width: Int,
    val height: Int,
    val durationSeconds: Double,
    val fileSize: Long,
    val playableDirect: Boolean,
    val recommendedMode: String,
) {
    val prefersHls: Boolean get() = recommendedMode.equals("hls", ignoreCase = true)
}

data class Frame(
    val id: Long,
    val eventId: Long,
    val frameId: Int,
    val type: String?,
    val timeStamp: String?,
    val delta: Double,
    val score: Int?,
) {
    val isAlarm: Boolean get() = type.equals("Alarm", ignoreCase = true)
}

data class PtzCapabilities(
    val monitorId: Int,
    val name: String,
    val protocol: String?,
    val canPan: Boolean,
    val canTilt: Boolean,
    val canMoveCon: Boolean,
    val canMoveDiag: Boolean,
    val canZoom: Boolean,
    val canZoomCon: Boolean,
    val canFocus: Boolean,
) {
    val canMove: Boolean get() = canPan || canTilt
}
