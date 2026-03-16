package com.aircast.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.aircast.ui.theme.LocalHazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

@Composable
fun AppNavGraph(navController: NavHostController) {
    val mainViewModel: MainViewModel = hiltViewModel()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val hazeState = LocalHazeState.current
    val navBarSurfaceColor = MaterialTheme.colorScheme.surface
    val navBarPrimaryColor = MaterialTheme.colorScheme.primary
    val subscriptionTier by mainViewModel.subscriptionTier.collectAsStateWithLifecycle()

    // Measure system nav bar inset so we don't hardcode dp values
    val navBarInsetDp = with(androidx.compose.ui.platform.LocalDensity.current) {
        WindowInsets.navigationBars.getBottom(this).toDp()
    }
    // NavigationBar default height is 80.dp; add system nav bar inset
    val bottomPadding = 80.dp + navBarInsetDp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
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
                val castViewModel: CastViewModel = hiltViewModel()
                DevicesScreen(onDeviceSelected = { device -> castViewModel.selectDevice(device) })
            }
            composable<QueueRoute> { QueueScreen() }
            composable<LibraryRoute> {
                val castViewModel: CastViewModel = hiltViewModel()
                LibraryScreen(
                    castViewModel = castViewModel,
                    onCastUrl = { url, title ->
                        castViewModel.castUrl(url, title)
                        navController.navigate(CastControlRoute)
                    }
                )
            }
            composable<SettingsRoute> { SettingsScreen() }
            composable<CastControlRoute> { CastControlScreen(navController = navController) }
            composable<RemoteRoute> { RemoteScreen(navController = navController) }
            composable<SpotifyRoute> { SpotifyScreen() }
        }

        // Nav bar floats over content — solid translucent background instead of GPU blur
        // (Haze blur + WebView causes MALI BAD ALLOC OOM on low-end GPUs like Infinix)
        NavigationBar(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding(),
            containerColor = navBarSurfaceColor.copy(alpha = 0.92f),
            tonalElevation = 0.dp
        ) {
            NavigationBarItem(
                selected = currentDestination?.hasRoute<BrowserRoute>() == true,
                onClick = {
                    navController.navigate(BrowserRoute) {
                        popUpTo(BrowserRoute) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(Icons.Default.Search, contentDescription = "Browser") },
                label = { Text("Browser") },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    unselectedTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                )
            )
            NavigationBarItem(
                selected = currentDestination?.hasRoute<DevicesRoute>() == true,
                onClick = {
                    navController.navigate(DevicesRoute) {
                        popUpTo(BrowserRoute) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(Icons.Default.Tv, contentDescription = "Devices") },
                label = { Text("Devices") },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    unselectedTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                )
            )
            NavigationBarItem(
                selected = currentDestination?.hasRoute<QueueRoute>() == true,
                onClick = {
                    navController.navigate(QueueRoute) {
                        popUpTo(BrowserRoute) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(Icons.Default.QueueMusic, contentDescription = "Queue") },
                label = { Text("Queue") },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    unselectedTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                )
            )
            NavigationBarItem(
                selected = currentDestination?.hasRoute<LibraryRoute>() == true,
                onClick = {
                    navController.navigate(LibraryRoute) {
                        popUpTo(BrowserRoute) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(Icons.Default.VideoLibrary, contentDescription = "Library") },
                label = { Text("Library") },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    unselectedTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                )
            )
            NavigationBarItem(
                selected = currentDestination?.hasRoute<SettingsRoute>() == true,
                onClick = {
                    navController.navigate(SettingsRoute) {
                        popUpTo(BrowserRoute) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                label = { Text("Settings") },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    unselectedTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                )
            )
        }
    }
}
