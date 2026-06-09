package com.zoneminder.mobile.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zoneminder.mobile.MainViewModel
import com.zoneminder.mobile.data.Monitor
import com.zoneminder.mobile.streaming.HlsPlayer
import com.zoneminder.mobile.ui.WallLayout
import com.zoneminder.mobile.ui.friendlyError
import com.zoneminder.mobile.ui.theme.Zm

private fun aspectOf(m: Monitor): Float {
    val q = ((m.rotationDegrees % 360f) + 360f) % 360f % 180f != 0f
    return if (q) 9f / 16f else 16f / 9f
}

@Composable
fun ZmTvApp(viewModel: MainViewModel) {
    val state by viewModel.state.collectAsState()
    if (!state.authenticated) {
        TvLogin(viewModel)
        return
    }
    state.watchingMonitor?.let { monitor ->
        BackHandler { viewModel.closeWatch() }
        TvWatch(state.baseUrl, monitor, viewModel)
        return
    }
    TvWall(state.baseUrl, state.monitors, viewModel)
}

@Composable
private fun TvLogin(viewModel: MainViewModel) {
    val state by viewModel.state.collectAsState()
    val usernameFocus = remember { FocusRequester() }
    // Focus the first field on entry so the leanback on-screen keyboard appears immediately —
    // remote-only text entry is otherwise impossible (the field never gets focus).
    LaunchedEffect(Unit) { usernameFocus.requestFocus() }
    Column(
        Modifier.fillMaxSize().background(Zm.void).padding(64.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("ZoneMinder", color = Zm.cyan, fontWeight = FontWeight.Bold, fontSize = 44.sp)
        Text("Live Wall", color = Zm.muted, fontSize = 18.sp)
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(state.username, viewModel::setUsername, label = { Text("Username") },
            singleLine = true, modifier = Modifier.width(520.dp).focusRequester(usernameFocus))
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(state.password, viewModel::setPassword, label = { Text("Password") },
            singleLine = true, visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.width(520.dp))
        Spacer(Modifier.height(20.dp))
        Button(onClick = viewModel::login, enabled = !state.busy) {
            Text(if (state.busy) "Connecting…" else "Connect")
        }
        state.error?.let {
            Spacer(Modifier.height(12.dp))
            Text(friendlyError(it), color = Zm.amber, fontFamily = Zm.mono, fontSize = 13.sp)
        }
    }
}

/** Focus-driven live wall: the 2D optimizer places tiles; the focused tile gets a cyan border;
 *  selecting (D-pad centre) opens a full-screen live view. */
@Composable
private fun TvWall(baseUrl: String, monitors: List<Monitor>, viewModel: MainViewModel) {
    var token by remember { mutableStateOf<String?>(null) }
    val live = monitors.filter { it.isCapturing }
    LaunchedEffect(monitors) {
        token = viewModel.accessToken()
        live.forEach { viewModel.startLive(it.id) }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (live.isEmpty()) {
            Text("No live monitors", color = Zm.muted, fontFamily = Zm.mono,
                modifier = Modifier.align(Alignment.Center))
            return@Box
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val placements = WallLayout.optimal(
                aspects = live.map { aspectOf(it) },
                width = maxWidth.value, height = maxHeight.value, gap = 6f,
            )
            placements.forEach { p ->
                val m = live[p.index]
                TvTile(
                    baseUrl, m, token,
                    Modifier.offset(p.x.dp, p.y.dp).size(p.width.dp, p.height.dp),
                ) { viewModel.openWatch(m) }
            }
        }
    }
}

@Composable
private fun TvTile(baseUrl: String, monitor: Monitor, token: String?, modifier: Modifier, onSelect: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable { onSelect() }
            .border(if (focused) 4.dp else 0.dp, if (focused) Zm.cyan else Color.Transparent)
            .background(Color.Black),
    ) {
        if (token != null) {
            HlsPlayer(
                playlistUrl = "${baseUrl.trimEnd('/')}/api/v3/live/${monitor.id}/hls/master.m3u8",
                accessToken = token,
                modifier = Modifier.fillMaxSize(),
                rotationDegrees = monitor.rotationDegrees,
                fill = false,
            )
        }
        Row(
            Modifier.align(Alignment.BottomStart).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(if (monitor.isCapturing) Zm.cyan else Zm.faint))
            Spacer(Modifier.width(6.dp))
            Text(monitor.name, color = Color.White, fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun TvWatch(baseUrl: String, monitor: Monitor, viewModel: MainViewModel) {
    var token by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(monitor.id) {
        viewModel.startLive(monitor.id)
        token = viewModel.accessToken()
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (token != null) {
            HlsPlayer(
                playlistUrl = "${baseUrl.trimEnd('/')}/api/v3/live/${monitor.id}/hls/master.m3u8",
                accessToken = token!!,
                modifier = Modifier.fillMaxSize(),
                rotationDegrees = monitor.rotationDegrees,
                fill = false,
            )
        } else {
            CircularProgressIndicator(Modifier.align(Alignment.Center), color = Zm.cyan)
        }
        Text(
            monitor.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 28.sp,
            modifier = Modifier.align(Alignment.TopStart).padding(40.dp),
        )
    }
}
