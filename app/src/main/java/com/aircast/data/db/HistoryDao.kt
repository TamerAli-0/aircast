package com.aircast.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.aircast.domain.model.HistoryEntry
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY lastWatchedAt DESC")
    fun getAll(): Flow<List<HistoryEntry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: HistoryEntry)

    @Delete
    suspend fun delete(entry: HistoryEntry)

    @Query("DELETE FROM history")
    suspend fun clearAll()

    @Query("SELECT * FROM history WHERE videoUrl = :url LIMIT 1")
    suspend fun findByVideoUrl(url: String): HistoryEntry?

    @Query("UPDATE history SET progressMs = :progressMs, lastWatchedAt = :ts WHERE videoUrl = :url")
    suspend fun updateProgress(
        url: String,
        progressMs: Long,
        ts: Long = System.currentTimeMillis()
    )
}
