package com.aircast.domain.model

data class IptvPlaylist(
    val id: String,
    val name: String,
    val sourceUrl: String,
    val channelCount: Int = 0,
    val lastRefreshed: Long? = null
)
