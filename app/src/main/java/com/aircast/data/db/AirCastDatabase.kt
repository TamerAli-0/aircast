package com.aircast.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.aircast.domain.model.Bookmark
import com.aircast.domain.model.HistoryEntry

@Database(
    entities = [HistoryEntry::class, Bookmark::class],
    version = 1,
    exportSchema = true
)
abstract class AirCastDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun bookmarkDao(): BookmarkDao
}
