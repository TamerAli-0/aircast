package com.aircast.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.aircast.domain.model.IptvPlaylistEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface IptvPlaylistDao {

    @Query("SELECT * FROM iptv_playlists ORDER BY name")
    fun getAll(): Flow<List<IptvPlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(playlist: IptvPlaylistEntity): Long

    @Query("DELETE FROM iptv_playlists WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE iptv_playlists SET channel_count = :count, last_refreshed = :ts WHERE id = :id")
    suspend fun updateStats(id: Long, count: Int, ts: Long)
}
