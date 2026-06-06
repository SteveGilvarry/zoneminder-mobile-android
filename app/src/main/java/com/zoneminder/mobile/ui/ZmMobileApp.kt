package com.zoneminder.mobile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.zoneminder.mobile.AppTab
import com.zoneminder.mobile.MainViewModel
import com.zoneminder.mobile.data.Event
import com.zoneminder.mobile.data.Monitor
import com.zoneminder.mobile.streaming.HlsPlayer

@Composable
fun ZmMobileApp(viewModel: MainViewModel) {
    val state by viewModel.state.collectAsState()
    if (!state.authenticated) {
        LoginScreen(viewModel)
        return
    }

    state.watchingMonitor?.let { monitor ->
        MonitorWatchScreen(state.baseUrl, monitor, viewModel)
        return
    }

    Row(Modifier.fillMaxSize().background(Color(0xFF05070C))) {
        NavigationRail(containerColor = Color(0xFF0A0F16)) {
            AppTab.entries.forEach { tab ->
                NavigationRailItem(
                    selected = state.selectedTab == tab,
                    onClick = { viewModel.selectTab(tab) },
                    icon = { Text(tab.name.take(1), fontFamily = FontFamily.Monospace) },
                    label = { Text(tab.name) },
                )
            }
        }
        Column(Modifier.fillMaxSize().padding(20.dp)) {
            Header(
                title = "ZoneMinder",
                subtitle = state.baseUrl,
                busy = state.busy,
                onRefresh = viewModel::refreshOperatorData,
                onLogout = viewModel::logout,
            )
            state.error?.let { ErrorBanner(it) }
            Spacer(Modifier.height(16.dp))
            when (state.selectedTab) {
                AppTab.Console -> ConsoleScreen(state.monitors, state.events, viewModel::openWatch)
                AppTab.Wall -> WallScreen(state.baseUrl, state.monitors, viewModel)
                AppTab.Events -> EventsScreen(state.events)
                AppTab.Settings -> SettingsScreen(state.baseUrl)
            }
        }
    }
}

@Composable
private fun LoginScreen(viewModel: MainViewModel) {
    val state by viewModel.state.collectAsState()
    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFF05070C)).padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("ZoneMinder", style = MaterialTheme.typography.displaySmall, color = Color(0xFF00D4FF))
        Text("Native operator console", color = Color(0xFF93A4B8))
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(state.baseUrl, viewModel::setBaseUrl, label = { Text("API base URL") })
        OutlinedTextField(state.username, viewModel::setUsername, label = { Text("Username") })
        OutlinedTextField(
            state.password,
            viewModel::setPassword,
            label = { Text("Password") },
            visualTransformation = PasswordVisualTransformation(),
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = viewModel::login, enabled = !state.busy) {
            Text(if (state.busy) "Connecting..." else "Connect")
        }
        state.error?.let { ErrorBanner(it) }
    }
}

@Composable
private fun Header(title: String, subtitle: String, busy: Boolean, onRefresh: () -> Unit, onLogout: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = Color.White)
            Text(subtitle, color = Color(0xFF93A4B8), fontFamily = FontFamily.Monospace)
        }
        if (busy) CircularProgressIndicator(Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Button(onClick = onRefresh) { Text("Refresh") }
        Spacer(Modifier.width(8.dp))
        Button(onClick = onLogout) { Text("Logout") }
    }
}

@Composable
private fun ConsoleScreen(monitors: List<Monitor>, events: List<Event>, onMonitor: (Monitor) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(monitors) { monitor -> MonitorRow(monitor, onMonitor) }
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(events) { event -> EventRow(event) }
        }
    }
}

@Composable
private fun WallScreen(baseUrl: String, monitors: List<Monitor>, viewModel: MainViewModel) {
    var token by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(monitors) {
        token = viewModel.accessToken()
        monitors.take(4).forEach { viewModel.startLive(it.id) }
    }
    LazyVerticalGrid(columns = GridCells.Fixed(2), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(monitors.filter { it.isCapturing }.take(4)) { monitor ->
            StreamTile(baseUrl, monitor, token)
        }
    }
}

@Composable
private fun MonitorWatchScreen(baseUrl: String, monitor: Monitor, viewModel: MainViewModel) {
    var token by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(monitor.id) {
        viewModel.startLive(monitor.id)
        token = viewModel.accessToken()
    }
    Column(Modifier.fillMaxSize().background(Color(0xFF05070C)).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(monitor.name, color = Color.White, style = MaterialTheme.typography.headlineSmall)
                Text(
                    "${monitor.capturing} / ${monitor.recording}",
                    color = Color(0xFF93A4B8),
                    fontFamily = FontFamily.Monospace,
                )
            }
            Button(onClick = viewModel::closeWatch) { Text("Close") }
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black)) {
            if (token != null) {
                HlsPlayer(
                    playlistUrl = "${baseUrl.trimEnd('/')}/api/v3/live/${monitor.id}/hls/master.m3u8",
                    accessToken = token!!,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text("Waiting for token", Modifier.align(Alignment.Center), color = Color.White)
            }
        }
        if (monitor.hasPtz) {
            Spacer(Modifier.height(16.dp))
            Text("PTZ", color = Color(0xFF00D4FF), style = MaterialTheme.typography.titleMedium)
            Text(
                "Pan/tilt/zoom controls are wired in a later phase.",
                color = Color(0xFF93A4B8),
            )
        }
    }
}

@Composable
private fun StreamTile(baseUrl: String, monitor: Monitor, token: String?) {
    Card(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (token != null) {
                HlsPlayer(
                    playlistUrl = "${baseUrl.trimEnd('/')}/api/v3/live/${monitor.id}/hls/master.m3u8",
                    accessToken = token,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text("Waiting for token", Modifier.align(Alignment.Center), color = Color.White)
            }
            Text(
                text = "LIVE  ${monitor.name}",
                color = Color.White,
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}

@Composable
private fun EventsScreen(events: List<Event>) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(events) { event -> EventRow(event) }
    }
}

@Composable
private fun SettingsScreen(baseUrl: String) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Connection", color = Color.White, style = MaterialTheme.typography.titleLarge)
        Text(baseUrl, color = Color(0xFF93A4B8), fontFamily = FontFamily.Monospace)
        Text("Notifications are intentionally deferred for v1.", color = Color(0xFF93A4B8))
        Text("Self-signed HTTPS will require explicit trust configuration.", color = Color(0xFF93A4B8))
    }
}

@Composable
private fun MonitorRow(monitor: Monitor, onMonitor: (Monitor) -> Unit) {
    Card(Modifier.fillMaxWidth().clickable { onMonitor(monitor) }) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(monitor.name, color = Color.White, style = MaterialTheme.typography.titleMedium)
                Text("${monitor.capturing} / ${monitor.recording}", color = Color(0xFF93A4B8))
            }
            Text(if (monitor.hasPtz) "PTZ" else "FIXED", color = Color(0xFF00D4FF), fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
private fun EventRow(event: Event) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Text(event.name, color = Color.White, style = MaterialTheme.typography.titleMedium)
            Text(event.startDateTime ?: "Unknown time", color = Color(0xFF93A4B8), fontFamily = FontFamily.Monospace)
            Text("Monitor ${event.monitorId}  Frames ${event.frames}  Alarm ${event.alarmFrames}", color = Color(0xFF00D4FF))
        }
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Text(
        text = message,
        color = Color(0xFFFFB020),
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        fontFamily = FontFamily.Monospace,
    )
}
