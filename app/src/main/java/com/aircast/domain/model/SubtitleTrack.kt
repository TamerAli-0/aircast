package com.aircast.domain.model

data class SubtitleTrack(
    val url: String,
    val language: String,
    val format: SubtitleFormat,
    val isDefault: Boolean = false
)
