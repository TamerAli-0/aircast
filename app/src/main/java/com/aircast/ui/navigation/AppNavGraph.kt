package com.aircast.ui.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import com.aircast.ui.browser.BrowserScreen
import com.aircast.ui.devices.DevicesScreen
import com.aircast.ui.library.LibraryScreen
import com.aircast.ui.queue.QueueScreen
import com.aircast.ui.settings.SettingsScreen

@Composable
fun AppNavGraph(navController: NavHostController) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    Scaffold(
        bottomBar = {
            NavigationBar {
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
                    label = { Text("Browser") }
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
                    label = { Text("Devices") }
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
                    label = { Text("Queue") }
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
                    label = { Text("Library") }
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
                    label = { Text("Settings") }
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = BrowserRoute,
            modifier = Modifier.padding(innerPadding),
            enterTransition = { fadeIn(animationSpec = tween(220)) },
            exitTransition = { fadeOut(animationSpec = tween(180)) },
            popEnterTransition = { fadeIn(animationSpec = tween(220)) },
            popExitTransition = { fadeOut(animationSpec = tween(180)) }
        ) {
            composable<BrowserRoute> { BrowserScreen() }
            composable<DevicesRoute> { DevicesScreen() }
            composable<QueueRoute> { QueueScreen() }
            composable<LibraryRoute> { LibraryScreen() }
            composable<SettingsRoute> { SettingsScreen() }
        }
    }
}
