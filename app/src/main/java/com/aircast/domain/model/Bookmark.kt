package com.aircast.domain.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "bookmarks")
data class Bookmark(
    @PrimaryKey val url: String,
    val title: String,
    val faviconUrl: String?,
    val addedAt: Long = System.currentTimeMillis()
)
