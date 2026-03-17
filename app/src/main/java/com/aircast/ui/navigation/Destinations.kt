package com.aircast.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
object BrowserRoute

@Serializable
object DevicesRoute

@Serializable
object QueueRoute

@Serializable
object LibraryRoute

@Serializable
object SettingsRoute

@Serializable
object CastControlRoute

@Serializable
data object RemoteRoute

@Serializable
data object SpotifyRoute

@Serializable
data class LocalPlayerRoute(
    val url: String,
    val title: String,
    val startPositionMs: Long = 0L
)
