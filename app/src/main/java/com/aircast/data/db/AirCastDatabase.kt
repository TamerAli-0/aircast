package com.aircast.data.db

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import com.aircast.domain.model.Bookmark
import com.aircast.domain.model.EpgProgramEntity
import com.aircast.domain.model.HistoryEntry
import com.aircast.domain.model.IptvChannelEntity
import com.aircast.domain.model.IptvPlaylistEntity

@Database(
    entities = [
        HistoryEntry::class,
        Bookmark::class,
        IptvPlaylistEntity::class,
        IptvChannelEntity::class,
        EpgProgramEntity::class
    ],
    version = 3,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3)
    ]
)
abstract class AirCastDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun iptvPlaylistDao(): IptvPlaylistDao
    abstract fun iptvChannelDao(): IptvChannelDao
    abstract fun epgProgramDao(): EpgProgramDao
}
