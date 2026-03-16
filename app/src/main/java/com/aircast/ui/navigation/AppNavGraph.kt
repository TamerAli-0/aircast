package com.aircast.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberStandardBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import com.aircast.ui.browser.BrowserScreen
import com.aircast.ui.cast.CastControlScreen
import com.aircast.ui.cast.CastViewModel
import com.aircast.ui.cast.RemoteScreen
import com.aircast.ui.devices.DevicesScreen
import com.aircast.ui.library.LibraryScreen
import com.aircast.ui.main.MainViewModel
import com.aircast.ui.queue.QueueScreen
import com.aircast.ui.settings.SettingsScreen
import com.aircast.ui.spotify.SpotifyScreen
import kotlinx.coroutines.launch

/** Clean up raw mDNS names: "MiTV-AFKR0-5f0681fa..." → "MiTV-AFKR0" */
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
    val castUiState by castViewModel.uiState.collectAsStateWithLifecycle()
    val selectedDevice by castViewModel.selectedDevice.collectAsStateWithLifecycle()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val subscriptionTier by mainViewModel.subscriptionTier.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    val navBarSurfaceColor = MaterialTheme.colorScheme.surface
    val primaryColor = MaterialTheme.colorScheme.primary

    var showConnectionSheet by remember { mutableStateOf(false) }

    // System nav bar inset
    val navBarInsetDp = with(androidx.compose.ui.platform.LocalDensity.current) {
        WindowInsets.navigationBars.getBottom(this).toDp()
    }

    // Bottom sheet: 0 when nothing playing, 56dp mini player when casting
    val hasActiveSession = castUiState.isSessionActive || castUiState.currentUrl.isNotEmpty()
    val peekHeight = if (hasActiveSession) (56.dp + 80.dp + navBarInsetDp) else (80.dp + navBarInsetDp)

    val sheetState = rememberBottomSheetScaffoldState(
        bottomSheetState = rememberStandardBottomSheetState(
            initialValue = SheetValue.PartiallyExpanded
        )
    )

    BottomSheetScaffold(
        scaffoldState = sheetState,
        sheetPeekHeight = peekHeight,
        sheetContainerColor = navBarSurfaceColor.copy(alpha = 0.97f),
        sheetDragHandle = null,
        sheetContent = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // ---- Mini player bar (always visible when casting) ----
                if (hasActiveSession) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .background(primaryColor.copy(alpha = 0.1f))
                            .clickable {
                                scope.launch {
                                    if (sheetState.bottomSheetState.currentValue == SheetValue.PartiallyExpanded) {
                                        sheetState.bottomSheetState.expand()
                                    }
                                }
                            }
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CastConnected, null,
                            modifier = Modifier.size(20.dp), tint = primaryColor)
                        Spacer(Modifier.size(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                castUiState.currentTitle.ifBlank { "Casting..." },
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            selectedDevice?.let {
                                Text(
                                    cleanDeviceName(it.name),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = primaryColor.copy(alpha = 0.7f),
                                    maxLines = 1
                                )
                            }
                        }
                        // Quick controls
                        androidx.compose.material3.IconButton(
                            onClick = { castViewModel.seekRelative(-10_000L) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.FastRewind, "-10s", modifier = Modifier.size(18.dp))
                        }
                        androidx.compose.material3.IconButton(
                            onClick = {
                                if (castUiState.isPlaying) castViewModel.pause()
                                else castViewModel.resume()
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                if (castUiState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                "Play/Pause", modifier = Modifier.size(24.dp), tint = primaryColor
                            )
                        }
                        androidx.compose.material3.IconButton(
                            onClick = { castViewModel.seekRelative(10_000L) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.FastForward, "+10s", modifier = Modifier.size(18.dp))
                        }
                        androidx.compose.material3.IconButton(
                            onClick = { castViewModel.stop() },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.Stop, "Stop", modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                // ---- Nav bar ----
                NavigationBar(
                    containerColor = navBarSurfaceColor.copy(alpha = 0.92f),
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
                        icon = { Icon(Icons.Default.Search, "Browser") },
                        label = { Text("Browser") }, colors = navColors
                    )
                    NavigationBarItem(
                        selected = currentDestination?.hasRoute<DevicesRoute>() == true,
                        onClick = { navController.navigate(DevicesRoute) { popUpTo(BrowserRoute) { saveState = true }; launchSingleTop = true; restoreState = true } },
                        icon = { Icon(Icons.Default.Tv, "Devices") },
                        label = { Text("Devices") }, colors = navColors
                    )
                    NavigationBarItem(
                        selected = currentDestination?.hasRoute<QueueRoute>() == true,
                        onClick = { navController.navigate(QueueRoute) { popUpTo(BrowserRoute) { saveState = true }; launchSingleTop = true; restoreState = true } },
                        icon = { Icon(Icons.Default.QueueMusic, "Queue") },
                        label = { Text("Queue") }, colors = navColors
                    )
                    NavigationBarItem(
                        selected = currentDestination?.hasRoute<LibraryRoute>() == true,
                        onClick = { navController.navigate(LibraryRoute) { popUpTo(BrowserRoute) { saveState = true }; launchSingleTop = true; restoreState = true } },
                        icon = { Icon(Icons.Default.VideoLibrary, "Library") },
                        label = { Text("Library") }, colors = navColors
                    )
                    NavigationBarItem(
                        selected = currentDestination?.hasRoute<SettingsRoute>() == true,
                        onClick = { navController.navigate(SettingsRoute) { popUpTo(BrowserRoute) { saveState = true }; launchSingleTop = true; restoreState = true } },
                        icon = { Icon(Icons.Default.Settings, "Settings") },
                        label = { Text("Settings") }, colors = navColors
                    )
                }

                // ---- Expanded player controls (shown when sheet is swiped up) ----
                if (hasActiveSession) {
                    CastControlScreen(navController = navController)
                }
            }
        }
    ) { innerPadding ->
        // Main content
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .statusBarsPadding()
        ) {
            NavHost(
                navController = navController,
                startDestination = BrowserRoute,
                modifier = Modifier.fillMaxSize(),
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
            }
        }
    }

    // Connection info sheet
    if (showConnectionSheet) {
        ModalBottomSheet(onDismissRequest = { showConnectionSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 32.dp)
                    .navigationBarsPadding()
            ) {
                Text("Connected Device", style = MaterialTheme.typography.titleMedium,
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
