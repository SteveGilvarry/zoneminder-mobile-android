package com.zoneminder.mobile

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zoneminder.mobile.data.AuthRepository
import com.zoneminder.mobile.data.EncryptedPrefsTokenStore
import com.zoneminder.mobile.data.Event
import com.zoneminder.mobile.data.EventVideoInfo
import com.zoneminder.mobile.data.Frame
import com.zoneminder.mobile.data.Monitor
import com.zoneminder.mobile.data.PtzCapabilities
import com.zoneminder.mobile.data.ZmApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient

data class AppUiState(
    val baseUrl: String = "http://zoneminder.local:8080",
    val username: String = "",
    val password: String = "",
    val selectedTab: AppTab = AppTab.Console,
    val selectedMonitor: Monitor? = null,
    val watchingMonitor: Monitor? = null,
    val monitors: List<Monitor> = emptyList(),
    val events: List<Event> = emptyList(),
    val openEvent: Event? = null,
    val openEventInfo: EventVideoInfo? = null,
    val openEventFrames: List<Frame> = emptyList(),
    val openEventLoading: Boolean = false,
    val openEventError: String? = null,
    val ptzCapabilities: PtzCapabilities? = null,
    val ptzError: String? = null,
    val error: String? = null,
    val busy: Boolean = false,
    val authenticated: Boolean = false,
    val wallMode: WallMode = WallMode.Auto,
    /** Custom layout: rows of monitor ids (equal-height rows, equal-width cells). */
    val customRows: List<List<Int>> = emptyList(),
    val editingLayout: Boolean = false,
)

enum class AppTab { Console, Events, Settings }
enum class WallMode { Auto, Custom }

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val httpClient = OkHttpClient.Builder().build()
    private val tokenStore = EncryptedPrefsTokenStore(application)
    val api = ZmApi(httpClient)
    private val auth = AuthRepository(api, tokenStore)

    // Non-sensitive layout prefs (mode + custom rows), persisted across launches.
    private val layoutPrefs = application.getSharedPreferences("zm_layout", android.content.Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(
        AppUiState(
            wallMode = runCatching { WallMode.valueOf(layoutPrefs.getString("mode", "Auto")!!) }.getOrDefault(WallMode.Auto),
            customRows = decodeRows(layoutPrefs.getString("customRows", "") ?: ""),
        )
    )
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val restored = auth.restore()
            _state.update { it.copy(authenticated = restored) }
            if (restored) refreshOperatorData()
        }
    }

    // MARK: - Wall layout

    fun setWallMode(mode: WallMode) {
        layoutPrefs.edit().putString("mode", mode.name).apply()
        _state.update { it.copy(wallMode = mode) }
    }

    fun openLayoutEditor() = _state.update {
        it.copy(editingLayout = true, customRows = it.customRows.ifEmpty { seedRows(it.monitors) })
    }
    fun closeLayoutEditor() = _state.update { it.copy(editingLayout = false) }

    fun setCustomRows(rows: List<List<Int>>) {
        layoutPrefs.edit().putString("customRows", encodeRows(rows)).apply()
        _state.update { it.copy(customRows = rows) }
    }

    /** Seed a custom layout from current monitors, two per row. */
    private fun seedRows(monitors: List<Monitor>): List<List<Int>> =
        monitors.map { it.id }.chunked(2)

    private fun encodeRows(rows: List<List<Int>>): String =
        rows.joinToString(";") { it.joinToString(",") }

    private fun decodeRows(s: String): List<List<Int>> =
        if (s.isBlank()) emptyList()
        else s.split(";").map { row -> row.split(",").mapNotNull { it.toIntOrNull() } }.filter { it.isNotEmpty() }

    fun setBaseUrl(value: String) = _state.update { it.copy(baseUrl = value.trim()) }
    fun setUsername(value: String) = _state.update { it.copy(username = value) }
    fun setPassword(value: String) = _state.update { it.copy(password = value) }
    fun selectTab(tab: AppTab) = _state.update { it.copy(selectedTab = tab) }
    fun selectMonitor(monitor: Monitor?) = _state.update { it.copy(selectedMonitor = monitor) }
    fun openWatch(monitor: Monitor) = _state.update { it.copy(watchingMonitor = monitor) }
    fun closeWatch() = _state.update { it.copy(watchingMonitor = null) }

    fun login() = viewModelScope.launch {
        val snapshot = _state.value
        _state.update { it.copy(busy = true, error = null) }
        runCatching {
            auth.login(snapshot.baseUrl, snapshot.username, snapshot.password)
            refreshOperatorData()
        }.onSuccess {
            _state.update { it.copy(authenticated = true, busy = false, password = "") }
        }.onFailure { error ->
            _state.update { it.copy(busy = false, error = error.message ?: "Login failed") }
        }
    }

    fun logout() = viewModelScope.launch {
        auth.logout()
        _state.update {
            AppUiState(baseUrl = it.baseUrl)
        }
    }

    fun refreshOperatorData() = viewModelScope.launch {
        val baseUrl = _state.value.baseUrl
        _state.update { it.copy(busy = true, error = null) }
        runCatching {
            // Retry transient failures (cold-launch network not ready, etc.) so a single hiccup
            // doesn't strand the user on "Refresh failed"; auth-expiry breaks out immediately.
            var attempt = 0
            while (true) {
                try {
                    val monitors = auth.withAuth(baseUrl) { token -> api.getMonitors(baseUrl, token).items }
                    val events = auth.withAuth(baseUrl) { token -> api.getEvents(baseUrl, token, pageSize = 30).items }
                    return@runCatching monitors to events
                } catch (e: Throwable) {
                    if (isAuthExpiry(e) || attempt >= 2) throw e
                    attempt++
                    kotlinx.coroutines.delay(600L * attempt)
                }
            }
            @Suppress("UNREACHABLE_CODE") error("unreachable")
        }.onSuccess { (monitors, events) ->
            _state.update {
                it.copy(
                    monitors = monitors,
                    events = events,
                    selectedMonitor = it.selectedMonitor ?: monitors.firstOrNull(),
                    busy = false,
                )
            }
        }.onFailure { error ->
            // A persisted session whose tokens have expired can't be refreshed: drop it and show
            // the login screen rather than stranding the operator on an empty console.
            if (isAuthExpiry(error)) {
                auth.logout()
                _state.update { AppUiState(baseUrl = it.baseUrl) }
            } else {
                _state.update { it.copy(busy = false, error = error.message ?: "Refresh failed") }
            }
        }
    }

    /** True when an error means the stored session is dead (expired/invalid tokens). */
    private fun isAuthExpiry(error: Throwable): Boolean {
        val m = error.message.orEmpty()
        return Regex("\\b(401|unauthor|forbidden|token)", RegexOption.IGNORE_CASE).containsMatchIn(m)
    }

    suspend fun accessToken(): String? = auth.currentAccessToken()

    fun monitorName(id: Int): String? = _state.value.monitors.firstOrNull { it.id == id }?.name

    fun startLive(monitorId: Int) = viewModelScope.launch {
        val baseUrl = _state.value.baseUrl
        runCatching {
            auth.withAuth(baseUrl) { token -> api.startLive(baseUrl, token, monitorId) }
        }.onFailure { error ->
            // A stream that's already running for this monitor is fine — the backend returns a
            // CONFLICT and we just reuse the existing session, so don't surface it as an error.
            val msg = error.message.orEmpty()
            val alreadyRunning = msg.contains("CONFLICT", ignoreCase = true) ||
                msg.contains("already exists", ignoreCase = true)
            if (!alreadyRunning) {
                _state.update { it.copy(error = error.message ?: "Failed to start live stream") }
            }
        }
    }

    fun openEvent(event: Event) {
        _state.update {
            it.copy(
                openEvent = event,
                openEventInfo = null,
                openEventFrames = emptyList(),
                openEventLoading = true,
                openEventError = null,
            )
        }
        viewModelScope.launch {
            val baseUrl = _state.value.baseUrl
            // /info is best-effort: the backend returns 500/404 for some events even when the
            // direct video.mp4 exists, so a failure here must not block playback or show an error.
            val info = runCatching {
                auth.withAuth(baseUrl) { token -> api.getEventInfo(baseUrl, token, event.id) }
            }.getOrNull()
            val frames = runCatching {
                auth.withAuth(baseUrl) { token -> api.getEventFrames(baseUrl, token, event.id) }
            }.getOrDefault(emptyList())
            _state.update {
                it.copy(openEventInfo = info, openEventFrames = frames, openEventLoading = false)
            }
        }
    }

    fun closeEvent() = _state.update {
        it.copy(
            openEvent = null,
            openEventInfo = null,
            openEventFrames = emptyList(),
            openEventLoading = false,
            openEventError = null,
        )
    }

    fun loadPtzCapabilities(monitorId: Int) {
        _state.update { it.copy(ptzCapabilities = null, ptzError = null) }
        viewModelScope.launch {
            val baseUrl = _state.value.baseUrl
            runCatching {
                auth.withAuth(baseUrl) { token -> api.getPtzCapabilities(baseUrl, token, monitorId) }
            }.onSuccess { caps ->
                _state.update { it.copy(ptzCapabilities = caps) }
            }.onFailure { error ->
                _state.update { it.copy(ptzError = error.message ?: "PTZ unavailable") }
            }
        }
    }

    fun clearPtz() = _state.update { it.copy(ptzCapabilities = null, ptzError = null) }

    fun ptzCommand(monitorId: Int, path: String, speed: Int? = null, durationMs: Int? = null) =
        viewModelScope.launch {
            val baseUrl = _state.value.baseUrl
            runCatching {
                auth.withAuth(baseUrl) { token ->
                    api.ptzCommand(baseUrl, token, monitorId, path, speed, durationMs)
                }
            }.onFailure { error ->
                _state.update { it.copy(ptzError = error.message ?: "PTZ command failed") }
            }
        }
}
