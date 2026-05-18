package com.aircast.domain.model

data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
)
