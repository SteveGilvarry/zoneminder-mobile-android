package com.zoneminder.mobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.zoneminder.mobile.AppTab
import com.zoneminder.mobile.WallMode
import com.zoneminder.mobile.MainViewModel
import com.zoneminder.mobile.data.Event
import com.zoneminder.mobile.data.Frame
import com.zoneminder.mobile.data.Monitor
import com.zoneminder.mobile.data.PtzCapabilities
import com.zoneminder.mobile.streaming.CameraVideo
import com.zoneminder.mobile.streaming.HlsPlayer
import com.zoneminder.mobile.streaming.buildEventPlayer
import com.zoneminder.mobile.ui.theme.Zm
import kotlinx.coroutines.delay
import kotlin.math.ceil

@Composable
fun ZmMobileApp(viewModel: MainViewModel) {
    val state by viewModel.state.collectAsState()
    if (!state.authenticated) {
        LoginScreen(viewModel)
        return
    }

    state.openEvent?.let { event ->
        BackHandler { viewModel.closeEvent() }
        EventDetailScreen(event, viewModel)
        return
    }

    state.watchingMonitor?.let { monitor ->
        BackHandler { viewModel.closeWatch() }
        MonitorWatchScreen(state.baseUrl, monitor, viewModel)
        return
    }

    if (state.editingLayout) {
        BackHandler { viewModel.closeLayoutEditor() }
        CustomLayoutEditorScreen(viewModel)
        return
    }

    // Wide screens (tablets, sw>=600dp) get a left navigation rail; phones keep the bottom bar.
    val wide = LocalConfiguration.current.screenWidthDp >= 600

    Scaffold(
        containerColor = Zm.void,
        bottomBar = { if (!wide) ZmBottomBar(state.selectedTab, viewModel::selectTab) },
    ) { inner ->
        Row(Modifier.fillMaxSize().padding(inner)) {
            if (wide) ZmNavRail(state.selectedTab, viewModel::selectTab)
            Column(Modifier.weight(1f).fillMaxSize()) {
                Header(
                    subtitle = state.baseUrl,
                    busy = state.busy,
                    showLayout = state.selectedTab == AppTab.Console,
                    wallMode = state.wallMode,
                    onSetMode = viewModel::setWallMode,
                    onEditLayout = viewModel::openLayoutEditor,
                    onRefresh = viewModel::refreshOperatorData,
                    onLogout = viewModel::logout,
                )
                state.error?.let { ErrorBanner(friendlyError(it)) }
                Box(Modifier.weight(1f).fillMaxSize()) {
                    when (state.selectedTab) {
                        AppTab.Console -> ConsoleWall(state.baseUrl, state.monitors, viewModel, fitAll = wide)
                        AppTab.Events -> EventsScreen(state.baseUrl, state.events, viewModel)
                        AppTab.Settings -> SettingsScreen(state.baseUrl)
                    }
                }
            }
        }
    }
}

// MARK: - Chrome

@Composable
private fun ZmBottomBar(selected: AppTab, onSelect: (AppTab) -> Unit) {
    NavigationBar(containerColor = Zm.voidHi) {
        data class Item(val tab: AppTab, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)
        val items = listOf(
            Item(AppTab.Console, "Console", Icons.Filled.GridView),
            Item(AppTab.Events, "Events", Icons.Filled.Movie),
            Item(AppTab.Settings, "Settings", Icons.Filled.Settings),
        )
        items.forEach { item ->
            NavigationBarItem(
                selected = selected == item.tab,
                onClick = { onSelect(item.tab) },
                icon = { Icon(item.icon, contentDescription = item.label) },
                label = { Text(item.label, fontSize = 11.sp) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Zm.cyan,
                    selectedTextColor = Zm.cyan,
                    indicatorColor = Zm.cyan.copy(alpha = 0.15f),
                    unselectedIconColor = Zm.muted,
                    unselectedTextColor = Zm.muted,
                ),
            )
        }
    }
}

private data class NavItem(val tab: AppTab, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val navItems = listOf(
    NavItem(AppTab.Console, "Console", Icons.Filled.GridView),
    NavItem(AppTab.Events, "Events", Icons.Filled.Movie),
    NavItem(AppTab.Settings, "Settings", Icons.Filled.Settings),
)

@Composable
private fun ZmNavRail(selected: AppTab, onSelect: (AppTab) -> Unit) {
    NavigationRail(containerColor = Zm.voidHi) {
        navItems.forEach { item ->
            NavigationRailItem(
                selected = selected == item.tab,
                onClick = { onSelect(item.tab) },
                icon = { Icon(item.icon, contentDescription = item.label) },
                label = { Text(item.label, fontSize = 11.sp) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = Zm.cyan,
                    selectedTextColor = Zm.cyan,
                    indicatorColor = Zm.cyan.copy(alpha = 0.15f),
                    unselectedIconColor = Zm.muted,
                    unselectedTextColor = Zm.muted,
                ),
            )
        }
    }
}

@Composable
private fun Header(
    subtitle: String,
    busy: Boolean,
    showLayout: Boolean,
    wallMode: WallMode,
    onSetMode: (WallMode) -> Unit,
    onEditLayout: () -> Unit,
    onRefresh: () -> Unit,
    onLogout: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(if (busy) Zm.amber else Zm.emerald, size = 8)
                Spacer(Modifier.width(8.dp))
                Text("ZONEMINDER", color = Zm.text, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, fontSize = 18.sp)
            }
            Text(subtitle, color = Zm.faint, fontFamily = Zm.mono, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (busy) {
            CircularProgressIndicator(Modifier.size(20.dp), color = Zm.cyan, strokeWidth = 2.dp)
            Spacer(Modifier.width(4.dp))
        }
        if (showLayout) {
            var menuOpen by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.Dashboard, "Layout", tint = if (wallMode == WallMode.Custom) Zm.cyan else Zm.muted)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Auto layout") },
                        leadingIcon = { if (wallMode == WallMode.Auto) Icon(Icons.Filled.Check, null) },
                        onClick = { onSetMode(WallMode.Auto); menuOpen = false },
                    )
                    DropdownMenuItem(
                        text = { Text("Custom layout") },
                        leadingIcon = { if (wallMode == WallMode.Custom) Icon(Icons.Filled.Check, null) },
                        onClick = { onSetMode(WallMode.Custom); menuOpen = false },
                    )
                    DropdownMenuItem(
                        text = { Text("Edit custom layout…") },
                        onClick = { menuOpen = false; onEditLayout() },
                    )
                }
            }
        }
        IconButton(onClick = onRefresh) { Icon(Icons.Filled.Refresh, "Refresh", tint = Zm.muted) }
        IconButton(onClick = onLogout) { Icon(Icons.Filled.Logout, "Logout", tint = Zm.muted) }
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(10.dp)).background(Zm.amber.copy(alpha = 0.12f)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(message, color = Zm.amber, fontFamily = Zm.mono, fontSize = 12.sp)
    }
}

// MARK: - Console (live wall)

/** Box aspect that follows camera rotation: portrait (9:16) for quarter turns, else 16:9. */
private fun mediaAspect(rotationDegrees: Float): Float {
    val quarter = ((rotationDegrees % 360f) + 360f) % 360f % 180f != 0f
    return if (quarter) 9f / 16f else 16f / 9f
}

@Composable
private fun ConsoleWall(baseUrl: String, monitors: List<Monitor>, viewModel: MainViewModel, fitAll: Boolean) {
    val state by viewModel.state.collectAsState()
    var token by remember { mutableStateOf<String?>(null) }
    val live = monitors.filter { it.isCapturing }
    LaunchedEffect(monitors) {
        token = viewModel.accessToken()
        live.forEach { viewModel.startLive(it.id) }
    }
    if (live.isEmpty()) {
        EmptyState(Icons.Filled.Videocam, "No live monitors")
        return
    }
    when (state.wallMode) {
        WallMode.Auto -> AutoWall(baseUrl, live, token, viewModel)
        WallMode.Custom -> CustomWall(baseUrl, monitors, state.customRows.ifEmpty { live.map { it.id }.chunked(2) }, token, viewModel)
    }
}

/** 2D slicing-tree wall: places a tall portrait beside a stacked column, etc., filling the screen
 *  far better than a fixed grid while keeping every camera's true aspect. */
@Composable
private fun AutoWall(baseUrl: String, live: List<Monitor>, token: String?, viewModel: MainViewModel) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val placements = WallLayout.optimal(
            aspects = live.map { mediaAspect(it.rotationDegrees) },
            width = maxWidth.value, height = maxHeight.value, gap = 6f,
        )
        placements.forEach { p ->
            val m = live[p.index]
            StreamTile(
                baseUrl, m, token,
                Modifier.offset(p.x.dp, p.y.dp).size(p.width.dp, p.height.dp),
                fill = false,
            ) { viewModel.openWatch(m) }
        }
    }
}

/** Custom splits: equal-height rows, each split into equal-width cells, filling the screen. */
@Composable
private fun CustomWall(baseUrl: String, monitors: List<Monitor>, rows: List<List<Int>>, token: String?, viewModel: MainViewModel) {
    val valid = rows.map { row -> row.filter { id -> monitors.any { it.id == id } } }.filter { it.isNotEmpty() }
    if (valid.isEmpty()) { EmptyState(Icons.Filled.Videocam, "Empty layout"); return }
    val gap = 6.dp
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
        valid.forEach { row ->
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(gap)) {
                row.forEach { id ->
                    monitors.firstOrNull { it.id == id }?.let { m ->
                        StreamTile(baseUrl, m, token, Modifier.fillMaxHeight().weight(1f), fill = false) {
                            viewModel.openWatch(m)
                        }
                    }
                }
            }
        }
    }
}

// MARK: - Custom layout editor

/** Editor for the custom wall layout: rows of equal-width cells, each assigned a camera. Mirrors
 *  the iOS editor — add/remove rows, set columns per row, pick the camera for each cell. */
@Composable
private fun CustomLayoutEditorScreen(viewModel: MainViewModel) {
    val state by viewModel.state.collectAsState()
    val monitors = state.monitors
    val rows = state.customRows

    fun update(transform: (MutableList<MutableList<Int>>) -> Unit) {
        val mutable = rows.map { it.toMutableList() }.toMutableList()
        transform(mutable)
        viewModel.setCustomRows(mutable.map { it.toList() })
    }

    Column(Modifier.fillMaxSize().background(Zm.void)) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = viewModel::closeLayoutEditor) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Zm.text)
            }
            Spacer(Modifier.width(8.dp))
            Text("Custom layout", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = viewModel::closeLayoutEditor) { Text("Done", color = Zm.cyan) }
        }
        SectionHeader("Rows", Modifier.padding(horizontal = 16.dp))
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(rows) { rIdx, row ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Zm.surface).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Row ${rIdx + 1}", color = Zm.text, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { update { if (it[rIdx].size > 1) it[rIdx].removeAt(it[rIdx].lastIndex) } }) {
                            Icon(Icons.Filled.Remove, "Fewer columns", tint = Zm.muted)
                        }
                        Text("${row.size}", color = Zm.text, fontFamily = Zm.mono)
                        IconButton(onClick = { update { it[rIdx].add(monitors.firstOrNull()?.id ?: 0) } }) {
                            Icon(Icons.Filled.Add, "More columns", tint = Zm.muted)
                        }
                        IconButton(onClick = { update { it.removeAt(rIdx) } }) {
                            Icon(Icons.Filled.Delete, "Delete row", tint = Zm.crimson)
                        }
                    }
                    row.forEachIndexed { cIdx, id ->
                        CameraPickerRow(cIdx, id, monitors) { newId -> update { it[rIdx][cIdx] = newId } }
                    }
                }
            }
            item {
                TextButton(onClick = { update { it.add(mutableListOf(monitors.firstOrNull()?.id ?: 0)) } }) {
                    Icon(Icons.Filled.Add, null, tint = Zm.cyan)
                    Spacer(Modifier.width(6.dp))
                    Text("Add row", color = Zm.cyan)
                }
            }
        }
    }
}

@Composable
private fun CameraPickerRow(cIdx: Int, id: Int, monitors: List<Monitor>, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val name = monitors.firstOrNull { it.id == id }?.name ?: "Unassigned"
    Box {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Zm.voidHi)
                .clickable { open = true }.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Cell ${cIdx + 1}", color = Zm.faint, fontFamily = Zm.mono, fontSize = 11.sp)
            Spacer(Modifier.weight(1f))
            Text(name, color = Zm.text, fontFamily = Zm.mono, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            monitors.forEach { m ->
                DropdownMenuItem(text = { Text(m.name) }, onClick = { onPick(m.id); open = false })
            }
        }
    }
}

@Composable
private fun StreamTile(baseUrl: String, monitor: Monitor, token: String?, modifier: Modifier, fill: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Zm.surface)
            .clickable { onClick() },
    ) {
        if (token != null) {
            HlsPlayer(
                playlistUrl = "${baseUrl.trimEnd('/')}/api/v3/live/${monitor.id}/hls/master.m3u8",
                accessToken = token,
                modifier = Modifier.fillMaxSize(),
                rotationDegrees = monitor.rotationDegrees,
                fill = fill,
            )
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Videocam, null, tint = Zm.faint)
            }
        }
        // bottom scrim for legibility
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0.55f to Color.Transparent, 1f to Zm.void.copy(alpha = 0.9f)),
            ),
        )
        // top row: LIVE + PTZ
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (monitor.isCapturing) LiveBadge()
            Spacer(Modifier.weight(1f))
            if (monitor.hasPtz) Chip("PTZ", Zm.cyan)
        }
        // bottom: record dot + name
        Row(
            Modifier.align(Alignment.BottomStart).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusDot(recordColor(monitor.recording), size = 7)
            Spacer(Modifier.width(6.dp))
            Text(
                monitor.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// MARK: - Monitor watch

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

    Column(Modifier.fillMaxSize().background(Zm.void).padding(16.dp)) {
        DetailHeader(
            title = monitor.name,
            subtitle = "${monitor.capturing} / ${monitor.recording}",
            onClose = viewModel::closeWatch,
        )
        Spacer(Modifier.height(12.dp))
        // Constrain the player to the remaining space (weight) and letterbox inside it — never
        // force aspectRatio on full width, which overflows for portrait cameras on wide screens
        // and pushes the header (and back control) off-screen.
        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(14.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
            if (token != null) {
                HlsPlayer(
                    playlistUrl = "${baseUrl.trimEnd('/')}/api/v3/live/${monitor.id}/hls/master.m3u8",
                    accessToken = token!!,
                    modifier = Modifier.fillMaxSize(),
                    rotationDegrees = monitor.rotationDegrees,
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Zm.cyan)
                }
            }
        }
        if (monitor.hasPtz) {
            Spacer(Modifier.height(16.dp))
            SectionHeader("PTZ")
            Spacer(Modifier.height(8.dp))
            val caps = state.ptzCapabilities
            when {
                state.ptzError != null && caps == null ->
                    Text(friendlyError(state.ptzError), color = Zm.amber, fontFamily = Zm.mono, fontSize = 12.sp)
                caps == null ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = Zm.cyan, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Loading capabilities", color = Zm.muted)
                    }
                else -> PtzPad(monitor.id, caps, viewModel)
            }
        }
    }
}

// MARK: - Events

@Composable
private fun EventsScreen(baseUrl: String, events: List<Event>, viewModel: MainViewModel) {
    var token by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { token = viewModel.accessToken() }
    if (events.isEmpty()) {
        EmptyState(Icons.Filled.Movie, "No events")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(events) { event -> EventCard(baseUrl, event, token, viewModel) { viewModel.openEvent(event) } }
    }
}

@Composable
private fun EventCard(baseUrl: String, event: Event, token: String?, viewModel: MainViewModel, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Zm.surface)
            .clickable { onClick() }.padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Uniform square thumbnail with a gentle centre-crop — reads cleanly in a scannable list.
        // The thumbnail JPEG is raw (no EXIF), so it needs app-side rotation to sit upright.
        Box(Modifier.size(72.dp).clip(RoundedCornerShape(8.dp)).background(Zm.voidHi), contentAlignment = Alignment.Center) {
            if (token != null) {
                RotatedImage(
                    url = viewModel.api.eventThumbnailUrl(baseUrl, event.id, token),
                    rotationDegrees = event.rotationDegrees,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(Icons.Filled.Movie, null, tint = Zm.faint, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(event.displayName, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(event.startDateTime ?: "Unknown time", color = Zm.muted, fontFamily = Zm.mono, fontSize = 11.sp)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                viewModel.monitorName(event.monitorId)?.let { Chip(it, Zm.cyan) }
                if (event.alarmFrames > 0) Chip("ALARM ${event.alarmFrames}", Zm.crimson)
            }
        }
    }
}

/** Network image rotated by a camera's orientation, centre-cropped to fill the box. Used for raw
 *  (no-EXIF) thumbnails in a uniform square; the centre-crop keeps the list tidy. */
@Composable
private fun RotatedImage(url: String, rotationDegrees: Float, modifier: Modifier) {
    BoxWithConstraints(modifier) {
        val quarter = ((rotationDegrees % 360f) + 360f) % 360f % 180f != 0f
        val inner = if (quarter) Modifier.width(maxHeight).height(maxWidth)
                    else Modifier.width(maxWidth).height(maxHeight)
        AsyncImage(
            model = url,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = inner.align(Alignment.Center).rotate(rotationDegrees),
        )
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

    Column(Modifier.fillMaxSize().background(Zm.void).padding(16.dp)) {
        DetailHeader(
            title = event.displayName,
            subtitle = "${viewModel.monitorName(event.monitorId) ?: "Monitor ${event.monitorId}"}  ·  ${event.startDateTime ?: ""}",
            onClose = viewModel::closeEvent,
        )
        Spacer(Modifier.height(12.dp))

        val info = state.openEventInfo
        val accessToken = token
        // Events are stored un-rotated: prefer the event's own orientation, fall back to the monitor.
        val rotation = if (event.rotationDegrees != 0f) event.rotationDegrees
            else state.monitors.firstOrNull { it.id == event.monitorId }?.rotationDegrees ?: 0f

        if (accessToken == null || (state.openEventLoading && info == null)) {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(14.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Zm.cyan)
            }
        } else {
            // In-progress events (no end time) have no finalized MP4 yet — they only play via the
            // growing EVENT HLS playlist. Completed events use direct MP4 unless /info prefers HLS.
            val inProgress = event.endDateTime == null
            val useHls = inProgress || info?.prefersHls == true
            val url = if (useHls) viewModel.api.eventStreamPlaylistUrl(state.baseUrl, event.id)
                      else viewModel.api.eventVideoUrl(state.baseUrl, event.id, accessToken)
            EventVideoPlayer(context, url, accessToken, useHls, state.openEventFrames, rotation)
        }

        state.openEventError?.let { Spacer(Modifier.height(8.dp)); ErrorBanner(friendlyError(it)) }
        info?.let {
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Zm.surface).padding(14.dp)) {
                Text(
                    "Codec ${it.videoCodec ?: "?"}   ${it.width}×${it.height}   ${"%.1f".format(it.durationSeconds)}s   mode=${it.recommendedMode}",
                    color = Zm.muted, fontFamily = Zm.mono, fontSize = 12.sp,
                )
            }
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
    rotationDegrees: Float,
) {
    val player = remember(url) { buildEventPlayer(context, url, accessToken, useHls) }
    DisposableEffect(player) { onDispose { player.release() } }

    var durationMs by remember(url) { mutableLongStateOf(0L) }
    var positionMs by remember(url) { mutableLongStateOf(0L) }
    var playing by remember(url) { mutableStateOf(true) }
    var scrubbing by remember(url) { mutableStateOf(false) }
    var scrubValue by remember(url) { mutableFloatStateOf(0f) }

    LaunchedEffect(player) {
        while (true) {
            if (!scrubbing) {
                val d = player.duration
                if (d > 0) durationMs = d
                positionMs = player.currentPosition.coerceAtLeast(0L)
            }
            playing = player.isPlaying
            delay(250)
        }
    }

    // Recorded MP4s carry a rotation display matrix (e.g. rotation=-90) that ExoPlayer honors
    // automatically, so we must NOT apply app-side rotation here — that would double-rotate and
    // cancel out. The box aspect still follows the camera rotation so the decoder's auto-rotated
    // frame is framed correctly. (Live HLS has no such metadata, so live keeps app-side rotation.)
    Box(Modifier.fillMaxWidth().aspectRatio(mediaAspect(rotationDegrees)).clip(RoundedCornerShape(14.dp)).background(Color.Black)) {
        CameraVideo(player = player, rotationDegrees = 0f, modifier = Modifier.fillMaxSize())
    }

    Spacer(Modifier.height(10.dp))

    val effectiveDuration = durationMs.coerceAtLeast(1L)
    val sliderPos = if (scrubbing) scrubValue else positionMs.toFloat()
    Slider(
        value = sliderPos.coerceIn(0f, effectiveDuration.toFloat()),
        onValueChange = { scrubbing = true; scrubValue = it },
        onValueChangeFinished = { player.seekTo(scrubValue.toLong()); positionMs = scrubValue.toLong(); scrubbing = false },
        valueRange = 0f..effectiveDuration.toFloat(),
        colors = SliderDefaults.colors(thumbColor = Zm.cyan, activeTrackColor = Zm.cyan, inactiveTrackColor = Zm.hairline),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(formatMs(sliderPos.toLong()), color = Zm.muted, fontFamily = Zm.mono, fontSize = 12.sp)
        val alarmCount = frames.count { it.isAlarm }
        Text(
            if (frames.isEmpty()) "" else "${frames.size} frames · $alarmCount alarm",
            color = Zm.cyan, fontFamily = Zm.mono, fontSize = 12.sp,
        )
        Text(formatMs(durationMs), color = Zm.muted, fontFamily = Zm.mono, fontSize = 12.sp)
    }
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { player.seekTo((player.currentPosition - 10_000).coerceAtLeast(0L)) }) {
            Icon(Icons.Filled.Replay10, "Back 10s", tint = Zm.text)
        }
        Spacer(Modifier.width(16.dp))
        FilledIconButton(onClick = { player.playWhenReady = !player.playWhenReady }) {
            Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Play/Pause")
        }
        Spacer(Modifier.width(16.dp))
        IconButton(onClick = { player.seekTo(player.currentPosition + 10_000) }) {
            Icon(Icons.Filled.Forward10, "Forward 10s", tint = Zm.text)
        }
    }
}

// MARK: - Settings + shared bits

@Composable
private fun SettingsScreen(baseUrl: String) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader("Connection")
        Text(baseUrl, color = Zm.muted, fontFamily = Zm.mono)
        Spacer(Modifier.height(8.dp))
        Text("Notifications are intentionally deferred for v1.", color = Zm.faint, fontSize = 13.sp)
        Text("Self-signed HTTPS will require explicit trust configuration.", color = Zm.faint, fontSize = 13.sp)
    }
}

@Composable
private fun DetailHeader(title: String, subtitle: String, onClose: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClose) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Zm.text)
        }
        Spacer(Modifier.width(4.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = Zm.muted, fontFamily = Zm.mono, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Button(onClick = onClose) { Text("Close") }
    }
}

@Composable
private fun EmptyState(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, null, tint = Zm.faint, modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(10.dp))
        Text(text, color = Zm.muted, fontFamily = Zm.mono)
    }
}

@Composable
private fun LoginScreen(viewModel: MainViewModel) {
    val state by viewModel.state.collectAsState()
    Column(
        modifier = Modifier.fillMaxSize().background(Zm.void).padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("ZoneMinder", style = MaterialTheme.typography.displaySmall, color = Zm.cyan, fontWeight = FontWeight.Bold)
        Text("Native operator console", color = Zm.muted, letterSpacing = 1.sp)
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(state.baseUrl, viewModel::setBaseUrl, label = { Text("API base URL") }, singleLine = true)
        OutlinedTextField(state.username, viewModel::setUsername, label = { Text("Username") }, singleLine = true)
        OutlinedTextField(
            state.password, viewModel::setPassword, label = { Text("Password") },
            visualTransformation = PasswordVisualTransformation(), singleLine = true,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = viewModel::login, enabled = !state.busy) {
            Text(if (state.busy) "Connecting…" else "Connect")
        }
        state.error?.let { Spacer(Modifier.height(12.dp)); Text(friendlyError(it), color = Zm.amber, fontFamily = Zm.mono, fontSize = 12.sp) }
    }
}

// MARK: - PTZ

@Composable
private fun PtzPad(monitorId: Int, caps: PtzCapabilities, viewModel: MainViewModel) {
    val ptzState by viewModel.state.collectAsState()
    val speed = 50
    fun press(path: String) = viewModel.ptzCommand(monitorId, path, speed = speed)
    fun release() = viewModel.ptzCommand(monitorId, "move/stop")
    fun releaseZoom() = viewModel.ptzCommand(monitorId, "zoom/stop")

    caps.protocol?.let {
        Text("Protocol $it", color = Zm.muted, fontFamily = Zm.mono, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PtzButton("↖", caps.canMove && caps.canMoveDiag, { press("move/up-left") }, ::release)
                PtzButton("↑", caps.canTilt, { press("move/up") }, ::release)
                PtzButton("↗", caps.canMove && caps.canMoveDiag, { press("move/up-right") }, ::release)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PtzButton("←", caps.canPan, { press("move/left") }, ::release)
                PtzButton("■", caps.canMove, ::release, {})
                PtzButton("→", caps.canPan, { press("move/right") }, ::release)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PtzButton("↙", caps.canMove && caps.canMoveDiag, { press("move/down-left") }, ::release)
                PtzButton("↓", caps.canTilt, { press("move/down") }, ::release)
                PtzButton("↘", caps.canMove && caps.canMoveDiag, { press("move/down-right") }, ::release)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("ZOOM", color = Zm.muted, fontFamily = Zm.mono, fontSize = 12.sp)
            PtzButton("+", caps.canZoom, { viewModel.ptzCommand(monitorId, "zoom/in", speed = speed) }, ::releaseZoom)
            PtzButton("−", caps.canZoom, { viewModel.ptzCommand(monitorId, "zoom/out", speed = speed) }, ::releaseZoom)
        }
    }
    ptzState.ptzError?.let {
        Spacer(Modifier.height(8.dp))
        Text(friendlyError(it), color = Zm.amber, fontFamily = Zm.mono, fontSize = 12.sp)
    }
}

@Composable
private fun PtzButton(label: String, enabled: Boolean, onPress: () -> Unit, onRelease: () -> Unit) {
    FilledIconButton(
        onClick = {},
        enabled = enabled,
        modifier = Modifier.size(56.dp).pointerInput(enabled) {
            if (!enabled) return@pointerInput
            detectTapGestures(onPress = { onPress(); tryAwaitRelease(); onRelease() })
        },
    ) {
        Text(label, fontFamily = FontFamily.Monospace, fontSize = 20.sp)
    }
}

private fun formatMs(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
