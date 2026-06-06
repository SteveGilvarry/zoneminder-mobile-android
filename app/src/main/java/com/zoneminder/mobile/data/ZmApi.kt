package com.zoneminder.mobile.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Base64

class ZmApi(private val httpClient: OkHttpClient) {
    private val jsonMediaType = "application/json".toMediaType()

    suspend fun login(baseUrl: String, username: String, password: String): LoginResponse {
        val body = JSONObject()
            .put("username", username)
            .put("password", password)
            .toString()
            .toRequestBody(jsonMediaType)
        return executeJson(request(baseUrl, "/api/v3/auth/login").post(body).build())
            .readLoginResponse()
    }

    suspend fun refresh(baseUrl: String, refreshToken: String): LoginResponse {
        val body = JSONObject()
            .put("token", refreshToken)
            .toString()
            .toRequestBody(jsonMediaType)
        return executeJson(request(baseUrl, "/api/v3/auth/refresh").post(body).build())
            .readLoginResponse()
    }

    suspend fun getMonitors(baseUrl: String, token: String): Paginated<Monitor> {
        val json = executeJson(
            authedRequest(baseUrl, "/api/v3/monitors?page=1&page_size=100", token).get().build(),
        )
        return readPaginated(json) { obj ->
            Monitor(
                id = obj.optInt("id"),
                name = obj.optString("name", "Monitor " + obj.optInt("id")),
                width = obj.optInt("width", 16),
                height = obj.optInt("height", 9),
                orientation = obj.optString("orientation", "Rotate0"),
                capturing = obj.optString("capturing", "None"),
                analysing = obj.optString("analysing", "None"),
                recording = obj.optString("recording", "None"),
                enabled = obj.optInt("enabled", 0),
                controllable = obj.optInt("controllable", 0),
            )
        }
    }

    suspend fun getEvents(baseUrl: String, token: String, pageSize: Int): Paginated<Event> {
        val json = executeJson(
            authedRequest(baseUrl, "/api/v3/events?page=1&page_size=$pageSize&sort=start_time&direction=desc", token)
                .get()
                .build(),
        )
        return readPaginated(json) { obj ->
            Event(
                id = obj.optLong("id"),
                monitorId = obj.optInt("monitor_id"),
                name = obj.optString("name", "Event " + obj.optLong("id")),
                startDateTime = obj.optNullableString("start_date_time"),
                endDateTime = obj.optNullableString("end_date_time"),
                cause = obj.optNullableString("cause"),
                frames = obj.optInt("frames"),
                alarmFrames = obj.optInt("alarm_frames"),
                maxScore = obj.optNullableInt("max_score"),
                archived = obj.optInt("archived"),
                orientation = obj.optString("orientation", "Rotate0"),
            )
        }
    }

    suspend fun startLive(baseUrl: String, token: String, monitorId: Int): LiveStartResponse {
        val body = JSONObject().put("enable_hls", true).toString().toRequestBody(jsonMediaType)
        val obj = executeJson(
            authedRequest(baseUrl, "/api/v3/live/$monitorId/start", token)
                .post(body)
                .build(),
        )
        return LiveStartResponse(
            monitorId = obj.optInt("monitor_id"),
            status = obj.optString("status"),
            hlsPlaylist = obj.optNullableString("hls_playlist"),
            webrtcSignaling = obj.optNullableString("webrtc_signaling"),
        )
    }

    suspend fun stopLive(baseUrl: String, token: String, monitorId: Int) {
        execute(
            authedRequest(baseUrl, "/api/v3/live/$monitorId/stop", token)
                .delete()
                .build(),
        ).close()
    }

    fun hlsMasterUrl(baseUrl: String, monitorId: Int): String =
        "${baseUrl.trimEnd('/')}/api/v3/live/$monitorId/hls/master.m3u8"

    fun snapshotUrl(baseUrl: String, monitorId: Int, token: String): String =
        "${baseUrl.trimEnd('/')}/api/v3/monitors/$monitorId/snapshot?token=$token"

    fun eventVideoUrl(baseUrl: String, eventId: Long, token: String): String =
        "${baseUrl.trimEnd('/')}/api/v3/events/$eventId/stream/video.mp4?token=$token"

    fun eventStreamPlaylistUrl(baseUrl: String, eventId: Long): String =
        "${baseUrl.trimEnd('/')}/api/v3/events/$eventId/stream/playlist.m3u8"

    suspend fun getEventInfo(baseUrl: String, token: String, eventId: Long): EventVideoInfo {
        val obj = executeJson(
            authedRequest(baseUrl, "/api/v3/events/$eventId/info", token).get().build(),
        )
        return EventVideoInfo(
            eventId = obj.optLong("event_id", eventId),
            videoCodec = obj.optNullableString("video_codec"),
            width = obj.optInt("width"),
            height = obj.optInt("height"),
            durationSeconds = obj.optDouble("duration_seconds", 0.0),
            fileSize = obj.optLong("file_size"),
            playableDirect = obj.optBoolean("playable_direct", true),
            recommendedMode = obj.optString("recommended_mode", "direct"),
        )
    }

    suspend fun getEventFrames(baseUrl: String, token: String, eventId: Long, pageSize: Int = 1000): List<Frame> {
        val json = executeJson(
            authedRequest(
                baseUrl,
                "/api/v3/frames?page=1&page_size=$pageSize&event_id=$eventId&sort=frame_id&direction=asc",
                token,
            ).get().build(),
        )
        return readPaginated(json) { obj ->
            Frame(
                id = obj.optLong("id"),
                eventId = obj.optLong("event_id", eventId),
                frameId = obj.optInt("frame_id"),
                type = obj.optNullableString("type"),
                timeStamp = obj.optNullableString("time_stamp"),
                delta = obj.optDouble("delta", 0.0),
                score = obj.optNullableInt("score"),
            )
        }.items
    }

    fun eventThumbnailUrl(baseUrl: String, eventId: Long, token: String): String =
        "${baseUrl.trimEnd('/')}/api/v3/events/$eventId/thumbnail?token=$token"

    suspend fun getPtzCapabilities(baseUrl: String, token: String, monitorId: Int): PtzCapabilities {
        val obj = executeJson(
            authedRequest(baseUrl, "/api/v3/ptz/monitors/$monitorId/capabilities", token).get().build(),
        )
        val panTilt = obj.optJSONObject("pan_tilt")
        val zoom = obj.optJSONObject("zoom")
        val focus = obj.optJSONObject("focus")
        return PtzCapabilities(
            monitorId = obj.optInt("monitor_id", monitorId),
            name = obj.optString("name", "PTZ"),
            protocol = obj.optNullableString("protocol"),
            canPan = panTilt?.optBoolean("can_pan") ?: false,
            canTilt = panTilt?.optBoolean("can_tilt") ?: false,
            canMoveCon = panTilt?.optBoolean("can_move_con") ?: false,
            canMoveDiag = panTilt?.optBoolean("can_move_diag") ?: false,
            canZoom = zoom?.optBoolean("can") ?: false,
            canZoomCon = zoom?.optBoolean("can_con") ?: false,
            canFocus = focus?.optBoolean("can") ?: false,
        )
    }

    /**
     * Sends a PTZ command. [path] is the action segment, e.g. "move/up", "zoom/in", "move/stop".
     * Continuous-move/zoom endpoints accept an optional speed/duration body; stop endpoints take none.
     */
    suspend fun ptzCommand(
        baseUrl: String,
        token: String,
        monitorId: Int,
        path: String,
        speed: Int? = null,
        durationMs: Int? = null,
    ): Boolean {
        val builder = authedRequest(baseUrl, "/api/v3/ptz/monitors/$monitorId/$path", token)
        val payload = JSONObject()
        if (speed != null) {
            // move endpoints use pan_speed/tilt_speed; zoom/focus use speed.
            if (path.startsWith("move/")) {
                payload.put("pan_speed", speed).put("tilt_speed", speed)
            } else {
                payload.put("speed", speed)
            }
        }
        if (durationMs != null) payload.put("duration_ms", durationMs)
        val body = payload.toString().toRequestBody(jsonMediaType)
        val obj = executeJson(builder.post(body).build())
        return obj.optBoolean("success", true)
    }

    private fun request(baseUrl: String, path: String): Request.Builder =
        Request.Builder()
            .url("${baseUrl.trimEnd('/')}$path")
            .header("Content-Type", "application/json")

    private fun authedRequest(baseUrl: String, path: String, token: String): Request.Builder =
        request(baseUrl, path).header("Authorization", "Bearer $token")

    private suspend fun executeJson(request: Request): JSONObject {
        val body = execute(request).use { response ->
            if (!response.isSuccessful) throw ApiException(response.code, response.body?.string() ?: response.message)
            response.body?.string() ?: "{}"
        }
        return when (body.trim().firstOrNull()) {
            '[' -> JSONArray(body).optJSONObject(0) ?: JSONObject()
            else -> JSONObject(body)
        }
    }

    private suspend fun execute(request: Request) = withContext(Dispatchers.IO) {
        httpClient.newCall(request).execute()
    }

    private fun JSONObject.readLoginResponse(): LoginResponse {
        val tokenObject = if (has("access_token")) this else optJSONObject("Token") ?: this
        return LoginResponse(
            accessToken = tokenObject.getString("access_token"),
            refreshToken = tokenObject.getString("refresh_token"),
            tokenType = tokenObject.optString("token_type", "Bearer"),
            expiresIn = tokenObject.optLong("expires_in", tokenObject.optLong("expire_in", 0)),
        )
    }
}

class ApiException(val status: Int, message: String) : RuntimeException("HTTP $status: $message")

private fun JSONObject.optNullableString(name: String): String? =
    if (isNull(name)) null else optString(name)

private fun JSONObject.optNullableInt(name: String): Int? =
    if (isNull(name)) null else optInt(name)

private fun <T> readPaginated(json: JSONObject, decode: (JSONObject) -> T): Paginated<T> {
    val items = json.optJSONArray("items") ?: JSONArray()
    return Paginated(
        items = (0 until items.length()).mapNotNull { items.optJSONObject(it)?.let(decode) },
        total = json.optInt("total"),
        perPage = json.optInt("per_page"),
        currentPage = json.optInt("current_page"),
        lastPage = json.optInt("last_page"),
    )
}

fun jwtExpiresAtEpochSeconds(token: String): Long? = runCatching {
    val payload = token.split(".").getOrNull(1) ?: return@runCatching null
    val decoded = String(Base64.getUrlDecoder().decode(payload))
    JSONObject(decoded).optLong("exp").takeIf { it > 0 }
}.getOrNull()
