package com.zoneminder.mobile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import com.zoneminder.mobile.AppTab
import com.zoneminder.mobile.MainViewModel
import com.zoneminder.mobile.data.Event
import com.zoneminder.mobile.data.Frame
import com.zoneminder.mobile.data.Monitor
import com.zoneminder.mobile.data.PtzCapabilities
import com.zoneminder.mobile.streaming.HlsPlayer
import com.zoneminder.mobile.streaming.buildEventPlayer
import kotlinx.coroutines.delay

@Composable
fun ZmMobileApp(viewModel: MainViewModel) {
    val state by viewModel.state.collectAsState()
    if (!state.authenticated) {
        LoginScreen(viewModel)
        return
    }

    state.openEvent?.let { event ->
        EventDetailScreen(event, viewModel)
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
                AppTab.Console -> ConsoleScreen(state.monitors, state.events, viewModel::openWatch, viewModel::openEvent)
                AppTab.Wall -> WallScreen(state.baseUrl, state.monitors, viewModel)
                AppTab.Events -> EventsScreen(state.events, viewModel::openEvent)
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
private fun ConsoleScreen(
    monitors: List<Monitor>,
    events: List<Event>,
    onMonitor: (Monitor) -> Unit,
    onEvent: (Event) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(monitors) { monitor -> MonitorRow(monitor, onMonitor) }
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(events) { event -> EventRow(event, onEvent) }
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
    val state by viewModel.state.collectAsState()
    var token by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(monitor.id) {
        viewModel.startLive(monitor.id)
        token = viewModel.accessToken()
        if (monitor.hasPtz) viewModel.loadPtzCapabilities(monitor.id)
    }
    DisposableEffect(monitor.id) { onDispose { viewModel.clearPtz() } }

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
            val caps = state.ptzCapabilities
            when {
                state.ptzError != null && caps == null ->
                    Text(state.ptzError!!, color = Color(0xFFFFB020), fontFamily = FontFamily.Monospace)
                caps == null ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Loading capabilities", color = Color(0xFF93A4B8))
                    }
                else -> PtzPad(monitor.id, caps, viewModel)
            }
        }
    }
}

@Composable
private fun PtzPad(monitorId: Int, caps: PtzCapabilities, viewModel: MainViewModel) {
    val ptzState by viewModel.state.collectAsState()
    val speed = 50
    fun press(path: String) = viewModel.ptzCommand(monitorId, path, speed = speed)
    fun release() = viewModel.ptzCommand(monitorId, "move/stop")
    fun releaseZoom() = viewModel.ptzCommand(monitorId, "zoom/stop")

    Spacer(Modifier.height(8.dp))
    caps.protocol?.let {
        Text("Protocol $it", color = Color(0xFF93A4B8), fontFamily = FontFamily.Monospace)
        Spacer(Modifier.height(8.dp))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
        // Directional pad
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PtzButton("↖", enabled = caps.canMove && caps.canMoveDiag, onPress = { press("move/up-left") }, onRelease = ::release)
                PtzButton("↑", enabled = caps.canTilt, onPress = { press("move/up") }, onRelease = ::release)
                PtzButton("↗", enabled = caps.canMove && caps.canMoveDiag, onPress = { press("move/up-right") }, onRelease = ::release)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PtzButton("←", enabled = caps.canPan, onPress = { press("move/left") }, onRelease = ::release)
                PtzButton("■", enabled = caps.canMove, onPress = ::release, onRelease = {})
                PtzButton("→", enabled = caps.canPan, onPress = { press("move/right") }, onRelease = ::release)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PtzButton("↙", enabled = caps.canMove && caps.canMoveDiag, onPress = { press("move/down-left") }, onRelease = ::release)
                PtzButton("↓", enabled = caps.canTilt, onPress = { press("move/down") }, onRelease = ::release)
                PtzButton("↘", enabled = caps.canMove && caps.canMoveDiag, onPress = { press("move/down-right") }, onRelease = ::release)
            }
        }
        // Zoom column
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("ZOOM", color = Color(0xFF93A4B8), fontFamily = FontFamily.Monospace)
            PtzButton("+", enabled = caps.canZoom, onPress = { viewModel.ptzCommand(monitorId, "zoom/in", speed = speed) }, onRelease = ::releaseZoom)
            PtzButton("−", enabled = caps.canZoom, onPress = { viewModel.ptzCommand(monitorId, "zoom/out", speed = speed) }, onRelease = ::releaseZoom)
        }
    }
    ptzState.ptzError?.let {
        Spacer(Modifier.height(8.dp))
        Text(it, color = Color(0xFFFFB020), fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun PtzButton(
    label: String,
    enabled: Boolean,
    onPress: () -> Unit,
    onRelease: () -> Unit,
) {
    FilledIconButton(
        onClick = {},
        enabled = enabled,
        modifier = Modifier
            .size(56.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        onPress()
                        tryAwaitRelease()
                        onRelease()
                    },
                )
            },
    ) {
        Text(label, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.titleLarge)
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun EventDetailScreen(event: Event, viewModel: MainViewModel) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    var token by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(event.id) {
        viewModel.openEvent(event)
        token = viewModel.accessToken()
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF05070C)).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(event.name, color = Color.White, style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Monitor ${event.monitorId}  ${event.startDateTime ?: "Unknown time"}",
                    color = Color(0xFF93A4B8),
                    fontFamily = FontFamily.Monospace,
                )
            }
            Button(onClick = viewModel::closeEvent) { Text("Close") }
        }
        Spacer(Modifier.height(12.dp))

        val info = state.openEventInfo
        val accessToken = token
        if (accessToken == null || (state.openEventLoading && info == null)) {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black)) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            }
        } else {
            val useHls = info?.prefersHls == true
            val url = if (useHls) {
                viewModel.api.eventStreamPlaylistUrl(state.baseUrl, event.id)
            } else {
                viewModel.api.eventVideoUrl(state.baseUrl, event.id, accessToken)
            }
            EventVideoPlayer(
                context = context,
                url = url,
                accessToken = accessToken,
                useHls = useHls,
                frames = state.openEventFrames,
            )
        }

        state.openEventError?.let { ErrorBanner(it) }
        info?.let {
            Spacer(Modifier.height(8.dp))
            Text(
                "Codec ${it.videoCodec ?: "?"}  ${it.width}x${it.height}  ${"%.1f".format(it.durationSeconds)}s  mode=${it.recommendedMode}",
                color = Color(0xFF93A4B8),
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun EventVideoPlayer(
    context: android.content.Context,
    url: String,
    accessToken: String,
    useHls: Boolean,
    frames: List<Frame>,
) {
    val player = remember(url) { buildEventPlayer(context, url, accessToken, useHls) }
    DisposableEffect(player) { onDispose { player.release() } }

    var durationMs by remember(url) { mutableLongStateOf(0L) }
    var positionMs by remember(url) { mutableLongStateOf(0L) }
    var scrubbing by remember(url) { mutableStateOf(false) }
    var scrubValue by remember(url) { mutableFloatStateOf(0f) }

    // Poll player position/duration for the scrubber while not actively dragging.
    LaunchedEffect(player) {
        while (true) {
            if (!scrubbing) {
                val d = player.duration
                if (d > 0) durationMs = d
                positionMs = player.currentPosition.coerceAtLeast(0L)
            }
            delay(250)
        }
    }

    Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black)) {
        AndroidPlayerView(player, Modifier.fillMaxSize())
    }

    Spacer(Modifier.height(8.dp))

    val effectiveDuration = durationMs.coerceAtLeast(1L)
    val sliderPos = if (scrubbing) scrubValue else positionMs.toFloat()
    Slider(
        value = sliderPos.coerceIn(0f, effectiveDuration.toFloat()),
        onValueChange = {
            scrubbing = true
            scrubValue = it
        },
        onValueChangeFinished = {
            player.seekTo(scrubValue.toLong())
            positionMs = scrubValue.toLong()
            scrubbing = false
        },
        valueRange = 0f..effectiveDuration.toFloat(),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(formatMs(sliderPos.toLong()), color = Color(0xFF93A4B8), fontFamily = FontFamily.Monospace)
        val alarmCount = frames.count { it.isAlarm }
        Text(
            if (frames.isEmpty()) "" else "${frames.size} frames  $alarmCount alarm",
            color = Color(0xFF00D4FF),
            fontFamily = FontFamily.Monospace,
        )
        Text(formatMs(durationMs), color = Color(0xFF93A4B8), fontFamily = FontFamily.Monospace)
    }
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { player.seekTo((player.currentPosition - 10_000).coerceAtLeast(0L)) }) { Text("-10s") }
        Button(onClick = { player.playWhenReady = !player.playWhenReady }) { Text("Play/Pause") }
        Button(onClick = { player.seekTo(player.currentPosition + 10_000) }) { Text("+10s") }
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun AndroidPlayerView(player: Player, modifier: Modifier) {
    androidx.compose.ui.viewinterop.AndroidView(
        modifier = modifier,
        factory = { PlayerView(it).apply { this.player = player } },
        update = { it.player = player },
    )
}

private fun formatMs(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val m = totalSeconds / 60
    val s = totalSeconds % 60
    return "%d:%02d".format(m, s)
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
private fun EventsScreen(events: List<Event>, onEvent: (Event) -> Unit) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(events) { event -> EventRow(event, onEvent) }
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
private fun EventRow(event: Event, onEvent: (Event) -> Unit) {
    Card(Modifier.fillMaxWidth().clickable { onEvent(event) }) {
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
