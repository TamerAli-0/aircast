package com.aircast.domain.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "history",
    indices = [androidx.room.Index(value = ["videoUrl"], unique = false)]
)
data class HistoryEntry(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val pageUrl: String,
    val videoUrl: String,
    val title: String,
    val thumbnailUrl: String?,
    val progressMs: Long = 0L,
    val lastWatchedAt: Long = System.currentTimeMillis()
)
