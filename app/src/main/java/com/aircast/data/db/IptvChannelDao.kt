package com.aircast.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.aircast.domain.model.IptvChannelEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface IptvChannelDao {

    @Query("SELECT * FROM iptv_channels WHERE playlist_id = :pid ORDER BY name")
    fun getByPlaylist(pid: Long): Flow<List<IptvChannelEntity>>

    @Query("SELECT * FROM iptv_channels WHERE playlist_id = :pid AND name LIKE '%' || :q || '%' ORDER BY name")
    fun search(pid: Long, q: String): Flow<List<IptvChannelEntity>>

    @Query("SELECT DISTINCT group_title FROM iptv_channels WHERE playlist_id = :pid AND group_title IS NOT NULL ORDER BY group_title")
    fun getGroups(pid: Long): Flow<List<String>>

    @Query("SELECT * FROM iptv_channels WHERE playlist_id = :pid AND group_title = :group ORDER BY name")
    fun getByGroup(pid: Long, group: String): Flow<List<IptvChannelEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(channels: List<IptvChannelEntity>)

    @Query("DELETE FROM iptv_channels WHERE playlist_id = :pid")
    suspend fun deleteByPlaylist(pid: Long)

    @Query("UPDATE iptv_channels SET is_favorite = :fav WHERE id = :id")
    suspend fun setFavorite(id: Long, fav: Boolean)
}
