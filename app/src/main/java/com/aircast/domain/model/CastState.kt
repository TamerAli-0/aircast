package com.aircast.domain.model

sealed class CastState {
    object Idle : CastState()
    data class Connecting(val device: CastDevice) : CastState()
    data class Playing(
        val device: CastDevice,
        val mediaItem: MediaItem,
        val positionMs: Long
    ) : CastState()
    data class Paused(
        val device: CastDevice,
        val mediaItem: MediaItem,
        val positionMs: Long
    ) : CastState()
    data class Error(val device: CastDevice?, val message: String) : CastState()
}
