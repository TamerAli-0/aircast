package com.aircast.domain.model

data class CastDevice(
    val id: String,
    val name: String,
    val ipAddress: String,
    val port: Int,
    val protocol: CastProtocol,
    val isOnline: Boolean = true,
    val lastSeen: Long = System.currentTimeMillis(),
    val isConnected: Boolean = false
)
