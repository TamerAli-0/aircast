package com.aircast.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.toRoute
import com.aircast.domain.model.DownloadStatus
import com.aircast.ui.browser.BrowserScreen
import com.aircast.ui.cast.CastControlScreen
import com.aircast.ui.cast.CastViewModel
import com.aircast.ui.cast.RemoteScreen
import com.aircast.ui.devices.DevicesScreen
import com.aircast.ui.downloads.DownloadViewModel
import com.aircast.ui.library.LibraryScreen
import com.aircast.ui.main.MainViewModel
import com.aircast.ui.queue.QueueScreen
import com.aircast.ui.settings.SettingsScreen
import com.aircast.ui.player.LocalPlayerScreen
import com.aircast.ui.spotify.SpotifyScreen

private fun cleanDeviceName(name: String): String {
    if (name.length > 20 && name.contains("-")) {
        val parts = name.split("-")
        return if (parts.size >= 2) "${parts[0]}-${parts[1]}" else name.take(20)
    }
    return name
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavGraph(navController: NavHostController) {
    val mainViewModel: MainViewModel = hiltViewModel()
    val castViewModel: CastViewModel = hiltViewModel()
    val downloadViewModel: DownloadViewModel = hiltViewModel()
    val castUiState by castViewModel.uiState.collectAsStateWithLifecycle()
    val selectedDevice by castViewModel.selectedDevice.collectAsStateWithLifecycle()
    val skipIntervalMs by castViewModel.skipIntervalMs.collectAsStateWithLifecycle()
    val downloads by downloadViewModel.downloads.collectAsStateWithLifecycle()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val subscriptionTier by mainViewModel.subscriptionTier.collectAsStateWithLifecycle()

    val navBarSurfaceColor = MaterialTheme.colorScheme.surface
    val primaryColor = MaterialTheme.colorScheme.primary

    var showConnectionSheet by remember { mutableStateOf(false) }
    var showPlayerSheet by remember { mutableStateOf(false) }

    // Live status strip state
    val activeDownloads = remember(downloads) { downloads.filter { it.status == DownloadStatus.DOWNLOADING } }
    val totalDownloadProgress = remember(activeDownloads) {
        if (activeDownloads.isEmpty()) 0f
        else {
            val totalBytes = activeDownloads.sumOf { it.totalBytes }
            val downloadedBytes = activeDownloads.sumOf { it.downloadedBytes }
            if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else -1f
        }
    }
    val totalSpeed = remember(activeDownloads) { activeDownloads.sumOf { it.speedBytesPerSec } }
    val hasActiveDownloads = activeDownloads.isNotEmpty()

    val navBarInsetDp = with(LocalDensity.current) {
        WindowInsets.navigationBars.getBottom(this).toDp()
    }

    val hasActiveSession = castUiState.isSessionActive

    // Bottom padding: nav bar (80dp) + mini player if active (56dp) + system nav bar
    val statusStripHeight = if (hasActiveDownloads && !hasActiveSession) 36.dp else 0.dp
    val bottomPadding = 80.dp + navBarInsetDp + (if (hasActiveSession) 56.dp else 0.dp) + statusStripHeight

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // ---- Main content ----
        NavHost(
            navController = navController,
            startDestination = BrowserRoute,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = bottomPadding),
            enterTransition = { fadeIn(animationSpec = tween(220)) },
            exitTransition = { fadeOut(animationSpec = tween(180)) },
            popEnterTransition = { fadeIn(animationSpec = tween(220)) },
            popExitTransition = { fadeOut(animationSpec = tween(180)) }
        ) {
            composable<BrowserRoute> { BrowserScreen(tier = subscriptionTier, navController = navController) }
            composable<DevicesRoute> {
                DevicesScreen(onDeviceSelected = { device -> castViewModel.selectDevice(device) })
            }
            composable<QueueRoute> { QueueScreen() }
            composable<LibraryRoute> {
                LibraryScreen(
                    castViewModel = castViewModel,
                    onCastUrl = { url, title -> castViewModel.castUrl(url, title) }
                )
            }
            composable<SettingsRoute> { SettingsScreen() }
            composable<CastControlRoute> { CastControlScreen(navController = navController) }
            composable<RemoteRoute> { RemoteScreen(navController = navController) }
            composable<SpotifyRoute> { SpotifyScreen() }
            composable<LocalPlayerRoute> { backStackEntry ->
                val route = backStackEntry.toRoute<LocalPlayerRoute>()
                LocalPlayerScreen(route = route, navController = navController)
            }
        }

        // ---- Mini player bar (above nav bar, only when casting) ----
        AnimatedVisibility(
            visible = hasActiveSession,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 80.dp + navBarInsetDp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .background(navBarSurfaceColor.copy(alpha = 0.95f))
                    .clickable { showPlayerSheet = true }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.CastConnected, null,
                    modifier = Modifier.size(20.dp), tint = primaryColor)
                Spacer(Modifier.size(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        castUiState.currentTitle.ifBlank { "Now Casting" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    selectedDevice?.let {
                        Text(
                            cleanDeviceName(it.name),
                            style = MaterialTheme.typography.labelSmall,
                            color = primaryColor.copy(alpha = 0.7f)
                        )
                    }
                }
                IconButton(onClick = { castViewModel.seekRelative(-skipIntervalMs) }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.FastRewind, "-${skipIntervalMs / 1000}s", modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = { if (castUiState.isPlaying) castViewModel.pause() else castViewModel.resume() },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        if (castUiState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        "Play/Pause", modifier = Modifier.size(24.dp), tint = primaryColor
                    )
                }
                IconButton(onClick = { castViewModel.seekRelative(skipIntervalMs) }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.FastForward, "+${skipIntervalMs / 1000}s", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { castViewModel.stop() }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Stop, "Stop", modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.error)
                }
            }
        }

        // ---- Connected device chip (when device selected but NOT casting) ----
        if (selectedDevice != null && !hasActiveSession) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 80.dp + navBarInsetDp + 4.dp)
                    .background(primaryColor.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
                    .clickable { showConnectionSheet = true }
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.Tv, null, modifier = Modifier.size(14.dp), tint = primaryColor)
                Text(
                    cleanDeviceName(selectedDevice!!.name),
                    style = MaterialTheme.typography.labelSmall, color = primaryColor, maxLines = 1
                )
            }
        }

        // ---- Live Status Strip (downloads active, above nav bar) ----
        AnimatedVisibility(
            visible = hasActiveDownloads && !hasActiveSession,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 80.dp + navBarInsetDp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .background(navBarSurfaceColor.copy(alpha = 0.95f))
                    .clickable {
                        navController.navigate(LibraryRoute) {
                            popUpTo(BrowserRoute) { saveState = true }
                            launchSingleTop = true; restoreState = true
                        }
                    }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.Download, null,
                    modifier = Modifier.size(14.dp),
                    tint = primaryColor
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    "${activeDownloads.size} downloading",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.weight(1f))
                if (totalDownloadProgress >= 0f) {
                    LinearProgressIndicator(
                        progress = { totalDownloadProgress },
                        modifier = Modifier
                            .weight(2f)
                            .height(4.dp)
                            .padding(horizontal = 8.dp),
                        color = primaryColor,
                        trackColor = primaryColor.copy(alpha = 0.15f)
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        "${(totalDownloadProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = primaryColor
                    )
                }
                if (totalSpeed > 0) {
                    Spacer(Modifier.size(6.dp))
                    val speedText = if (totalSpeed > 1_000_000) "${"%.1f".format(totalSpeed / 1_000_000.0)} MB/s"
                        else "${totalSpeed / 1000} KB/s"
                    Text(
                        speedText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                }
            }
        }

        // ---- Nav bar (always at bottom) ----
        NavigationBar(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding(),
            containerColor = navBarSurfaceColor.copy(alpha = 0.85f),
            tonalElevation = 0.dp
        ) {
            val navColors = NavigationBarItemDefaults.colors(
                selectedIconColor = primaryColor,
                selectedTextColor = primaryColor,
                unselectedIconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                unselectedTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                indicatorColor = primaryColor.copy(alpha = 0.15f)
            )
            NavigationBarItem(
                selected = currentDestination?.hasRoute<BrowserRoute>() == true,
                onClick = { navController.navigate(BrowserRoute) { popUpTo(BrowserRoute) { saveState = true }; launchSingleTop = true; restoreState = true } },
                icon = { Icon(Icons.Default.Search, "Browser") }, label = { Text("Browser") }, colors = navColors
            )
            NavigationBarItem(
                selected = currentDestination?.hasRoute<DevicesRoute>() == true,
                onClick = { navController.navigate(DevicesRoute) { popUpTo(BrowserRoute) { saveState = true }; launchSingleTop = true; restoreState = true } },
                icon = { Icon(Icons.Default.Tv, "Devices") }, label = { Text("Devices") }, colors = navColors
            )
            NavigationBarItem(
                selected = currentDestination?.hasRoute<QueueRoute>() == true,
                onClick = { navController.navigate(QueueRoute) { popUpTo(BrowserRoute) { saveState = true }; launchSingleTop = true; restoreState = true } },
                icon = { Icon(Icons.Default.QueueMusic, "Queue") }, label = { Text("Queue") }, colors = navColors
            )
            NavigationBarItem(
                selected = currentDestination?.hasRoute<LibraryRoute>() == true,
                onClick = { navController.navigate(LibraryRoute) { popUpTo(BrowserRoute) { saveState = true }; launchSingleTop = true; restoreState = true } },
                icon = { Icon(Icons.Default.VideoLibrary, "Library") }, label = { Text("Library") }, colors = navColors
            )
            NavigationBarItem(
                selected = currentDestination?.hasRoute<SettingsRoute>() == true,
                onClick = { navController.navigate(SettingsRoute) { popUpTo(BrowserRoute) { saveState = true }; launchSingleTop = true; restoreState = true } },
                icon = { Icon(Icons.Default.Settings, "Settings") }, label = { Text("Settings") }, colors = navColors
            )
        }

        // ---- Error display (connecting/error messages) ----
        castUiState.error?.let { error ->
            Text(
                text = error,
                style = MaterialTheme.typography.labelSmall,
                color = if (error.startsWith("Connecting")) primaryColor else MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = bottomPadding + 4.dp)
                    .background(navBarSurfaceColor.copy(alpha = 0.9f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }

    // ---- Player controls sheet (tap mini player to open) ----
    if (showPlayerSheet && hasActiveSession) {
        ModalBottomSheet(
            onDismissRequest = { showPlayerSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = navBarSurfaceColor
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 24.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Title
                Text(
                    castUiState.currentTitle.ifBlank { "Now Casting" },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                selectedDevice?.let {
                    Text(
                        "Casting to ${cleanDeviceName(it.name)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = primaryColor
                    )
                }

                // Seek bar — isDragging prevents polling from overwriting position
                if (castUiState.durationMs > 0) {
                    var sliderPos by remember { mutableStateOf(0f) }
                    var isDragging by remember { mutableStateOf(false) }
                    if (!isDragging) {
                        LaunchedEffect(castUiState.positionMs, castUiState.durationMs) {
                            sliderPos = castUiState.positionMs.toFloat() / castUiState.durationMs.toFloat()
                        }
                    }
                    Slider(
                        value = sliderPos,
                        onValueChange = { isDragging = true; sliderPos = it },
                        onValueChangeFinished = {
                            castViewModel.seekTo((sliderPos * castUiState.durationMs).toLong())
                            isDragging = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val pos = castUiState.positionMs / 1000
                        val dur = castUiState.durationMs / 1000
                        Text("${pos / 60}:%02d".format(pos % 60), style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                        Text("${dur / 60}:%02d".format(dur % 60), style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                    }
                }

                // Volume
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.VolumeUp, "Vol", modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                    Slider(
                        value = castUiState.volumeLevel,
                        onValueChange = { castViewModel.setVolume(it) },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Control buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { castViewModel.seekRelative(-skipIntervalMs) }) {
                        Icon(Icons.Default.FastRewind, "-${skipIntervalMs / 1000}s", modifier = Modifier.size(28.dp))
                    }
                    IconButton(
                        onClick = { if (castUiState.isPlaying) castViewModel.pause() else castViewModel.resume() },
                        modifier = Modifier.size(56.dp)
                    ) {
                        Icon(
                            if (castUiState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            "Play/Pause", modifier = Modifier.size(36.dp), tint = primaryColor
                        )
                    }
                    IconButton(onClick = { castViewModel.seekRelative(skipIntervalMs) }) {
                        Icon(Icons.Default.FastForward, "+${skipIntervalMs / 1000}s", modifier = Modifier.size(28.dp))
                    }
                    IconButton(onClick = {
                        castViewModel.stop()
                        showPlayerSheet = false
                    }) {
                        Icon(Icons.Default.Stop, "Stop", modifier = Modifier.size(28.dp),
                            tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    // ---- Connection info sheet ----
    if (showConnectionSheet) {
        ModalBottomSheet(onDismissRequest = { showConnectionSheet = false }, containerColor = navBarSurfaceColor) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 32.dp)
                    .navigationBarsPadding()
            ) {
                val isDlna = selectedDevice?.protocol == com.aircast.domain.model.CastProtocol.DLNA
                Text(
                    if (isDlna) "Selected Device" else "Connected Device",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 12.dp))
                selectedDevice?.let { device ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.Tv, null, modifier = Modifier.size(32.dp), tint = primaryColor)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cleanDeviceName(device.name), style = MaterialTheme.typography.titleSmall, color = primaryColor)
                            Text("${device.ipAddress}:${device.port}", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                            Text("Protocol: ${device.protocol.name}", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { castViewModel.selectDevice(null); showConnectionSheet = false },
                            modifier = Modifier.weight(1f)) { Text("Disconnect") }
                        Button(onClick = {
                            showConnectionSheet = false
                            navController.navigate(DevicesRoute) { popUpTo(BrowserRoute) { saveState = true }; launchSingleTop = true; restoreState = true }
                        }, modifier = Modifier.weight(1f)) { Text("All Devices") }
                    }
                }
            }
        }
    }
}
