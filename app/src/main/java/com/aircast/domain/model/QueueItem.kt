package com.aircast.domain.model

data class QueueItem(
    val id: String,
    val mediaItem: MediaItem,
    val addedAt: Long = System.currentTimeMillis(),
    val position: Int
)
