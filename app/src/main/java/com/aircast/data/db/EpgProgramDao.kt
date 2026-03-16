package com.aircast.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.aircast.domain.model.EpgProgramEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EpgProgramDao {

    @Query("SELECT * FROM epg_programs WHERE channel_id = :channelId AND end_time > :nowMs ORDER BY start_time LIMIT 5")
    fun getUpcoming(channelId: String, nowMs: Long): Flow<List<EpgProgramEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(programs: List<EpgProgramEntity>)

    @Query("DELETE FROM epg_programs WHERE channel_id IN (SELECT channel_id FROM iptv_channels WHERE playlist_id = :pid)")
    suspend fun deleteByPlaylist(pid: Long)
}
