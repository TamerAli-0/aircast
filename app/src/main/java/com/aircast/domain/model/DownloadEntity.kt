package com.aircast.domain.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val url: String,
    val filename: String,
    val mimeType: String,
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val segmentCount: Int = 8,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val folderUri: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val speedBytesPerSec: Long = 0L,
    val errorMessage: String? = null
)

enum class DownloadStatus { QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED }
