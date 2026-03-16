package com.aircast.domain.model

import java.util.UUID

data class MediaItem(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    val title: String,
    val thumbnailUrl: String? = null,
    val subtitleTracks: List<SubtitleTrack> = emptyList(),
    val mimeType: String? = null,
    val durationMs: Long? = null
)
