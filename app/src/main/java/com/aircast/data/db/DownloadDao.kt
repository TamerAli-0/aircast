package com.aircast.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.aircast.domain.model.DownloadEntity
import com.aircast.domain.model.DownloadStatus
import com.aircast.domain.model.SegmentEntity
import com.aircast.domain.model.SegmentStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDownload(download: DownloadEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSegments(segments: List<SegmentEntity>)

    @Query("UPDATE downloads SET status = :status, downloadedBytes = :downloadedBytes, speedBytesPerSec = :speed, errorMessage = :error WHERE id = :id")
    suspend fun updateDownloadProgress(id: String, status: DownloadStatus, downloadedBytes: Long, speed: Long, error: String? = null)

    @Query("UPDATE segments SET downloadedBytes = :bytes, status = :status WHERE id = :id")
    suspend fun updateSegmentProgress(id: String, bytes: Long, status: SegmentStatus)

    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun getAllDownloads(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM segments WHERE downloadId = :downloadId ORDER BY `index` ASC")
    suspend fun getSegments(downloadId: String): List<SegmentEntity>

    @Query("SELECT * FROM downloads WHERE id = :id")
    suspend fun getDownload(id: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE status IN ('QUEUED','DOWNLOADING','PAUSED')")
    suspend fun getActiveDownloads(): List<DownloadEntity>

    @Query("UPDATE downloads SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: String, status: DownloadStatus)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteDownload(id: String)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM downloads WHERE status = :status")
    suspend fun deleteByStatus(status: DownloadStatus)
}
