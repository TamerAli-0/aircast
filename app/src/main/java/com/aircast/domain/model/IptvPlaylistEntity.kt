package com.aircast.domain.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "iptv_playlists")
data class IptvPlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "source_url") val sourceUrl: String,
    @ColumnInfo(name = "channel_count") val channelCount: Int = 0,
    @ColumnInfo(name = "last_refreshed") val lastRefreshed: Long? = null
)
