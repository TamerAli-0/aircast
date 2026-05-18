package com.aircast.domain.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "segments",
    foreignKeys = [ForeignKey(
        entity = DownloadEntity::class,
        parentColumns = ["id"],
        childColumns = ["downloadId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["downloadId"])]
)
data class SegmentEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val downloadId: String,
    val index: Int,
    val startByte: Long,
    val endByte: Long,
    val downloadedBytes: Long = 0L,
    val status: SegmentStatus = SegmentStatus.PENDING
)

enum class SegmentStatus { PENDING, DOWNLOADING, COMPLETED, FAILED }
