package com.aircast.domain.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "iptv_channels",
    indices = [
        Index("playlist_id"),
        Index("group_title"),
        Index("name")
    ]
)
data class IptvChannelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "channel_id") val channelId: String,
    val name: String,
    @ColumnInfo(name = "logo_url") val logoUrl: String?,
    @ColumnInfo(name = "stream_url") val streamUrl: String,
    @ColumnInfo(name = "group_title") val groupTitle: String?,
    @ColumnInfo(name = "epg_id") val epgId: String?,
    @ColumnInfo(name = "playlist_id") val playlistId: Long,
    @ColumnInfo(name = "is_favorite") val isFavorite: Boolean = false
)
