package com.zoneminder.mobile

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zoneminder.mobile.data.AuthRepository
import com.zoneminder.mobile.data.EncryptedPrefsTokenStore
import com.zoneminder.mobile.data.Event
import com.zoneminder.mobile.data.Monitor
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
    val error: String? = null,
    val busy: Boolean = false,
    val authenticated: Boolean = false,
)

enum class AppTab { Console, Wall, Events, Settings }

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val httpClient = OkHttpClient.Builder().build()
    private val tokenStore = EncryptedPrefsTokenStore(application)
    private val api = ZmApi(httpClient)
    private val auth = AuthRepository(api, tokenStore)

    private val _state = MutableStateFlow(AppUiState())
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val restored = auth.restore()
            _state.update { it.copy(authenticated = restored) }
            if (restored) refreshOperatorData()
        }
    }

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
            val monitors = auth.withAuth(baseUrl) { token -> api.getMonitors(baseUrl, token).items }
            val events = auth.withAuth(baseUrl) { token -> api.getEvents(baseUrl, token, pageSize = 30).items }
            monitors to events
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
            _state.update { it.copy(busy = false, error = error.message ?: "Refresh failed") }
        }
    }

    suspend fun accessToken(): String? = auth.currentAccessToken()

    fun startLive(monitorId: Int) = viewModelScope.launch {
        val baseUrl = _state.value.baseUrl
        runCatching {
            auth.withAuth(baseUrl) { token -> api.startLive(baseUrl, token, monitorId) }
        }.onFailure { error ->
            _state.update { it.copy(error = error.message ?: "Failed to start live stream") }
        }
    }
}
