package com.aircast.domain.model

// Not a Room entity yet — Phase 7 adds the DB table
data class IptvChannel(
    val id: String,
    val name: String,
    val logoUrl: String?,
    val streamUrl: String,
    val groupTitle: String?,
    val epgId: String?
)
