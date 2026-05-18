package com.spotify.protocol.types

data class PlayerState(
    val track: Track? = null,
    val isPaused: Boolean = true,
    val playbackPosition: Long = 0L
)

data class Track(
    val name: String? = null,
    val artist: Artist? = null,
    val album: Album? = null,
    val imageUri: ImageUri? = null,
    val duration: Long = 0L,
    val isPodcast: Boolean = false
)

data class Artist(val name: String? = null)
data class Album(val name: String? = null)
data class ImageUri(val raw: String? = null)
