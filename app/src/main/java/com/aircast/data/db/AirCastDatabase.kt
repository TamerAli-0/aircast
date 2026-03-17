package com.aircast.data.db

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import com.aircast.domain.model.Bookmark
import com.aircast.domain.model.DownloadEntity
import com.aircast.domain.model.EpgProgramEntity
import com.aircast.domain.model.HistoryEntry
import com.aircast.domain.model.IptvChannelEntity
import com.aircast.domain.model.IptvPlaylistEntity
import com.aircast.domain.model.SegmentEntity
import com.aircast.domain.model.SiteSettingsEntity

@Database(
    entities = [
        HistoryEntry::class,
        Bookmark::class,
        IptvPlaylistEntity::class,
        IptvChannelEntity::class,
        EpgProgramEntity::class,
        DownloadEntity::class,
        SegmentEntity::class,
        SiteSettingsEntity::class
    ],
    version = 5,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5)
    ]
)
abstract class AirCastDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun iptvPlaylistDao(): IptvPlaylistDao
    abstract fun iptvChannelDao(): IptvChannelDao
    abstract fun epgProgramDao(): EpgProgramDao
    abstract fun downloadDao(): DownloadDao
    abstract fun siteSettingsDao(): SiteSettingsDao
}
