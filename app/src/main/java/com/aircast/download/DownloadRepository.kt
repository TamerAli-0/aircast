package com.aircast.download

import com.aircast.domain.model.DownloadEntity
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Thin facade that delegates all download operations to [DownloadScheduler].
 *
 * Kept for backwards compatibility with ViewModels that inject DownloadRepository.
 * New code should inject [DownloadScheduler] directly.
 */
@Singleton
class DownloadRepository @Inject constructor(
    private val scheduler: DownloadScheduler
) {
    suspend fun enqueue(url: String, filename: String, mimeType: String, segmentCount: Int = 8, folderUri: String = ""): String =
        scheduler.enqueue(url, filename, mimeType, segmentCount, folderUri)

    suspend fun enqueueStream(url: String, filename: String, selectedRepresentation: DashRepresentation? = null, folderUri: String = ""): String =
        scheduler.enqueueStream(url, filename, selectedRepresentation, folderUri)

    suspend fun pause(downloadId: String) = scheduler.pause(downloadId)
    suspend fun resume(downloadId: String) = scheduler.resume(downloadId)
    suspend fun cancel(downloadId: String) = scheduler.cancel(downloadId)
    suspend fun retry(downloadId: String) = scheduler.retry(downloadId)
    suspend fun deleteFile(entity: DownloadEntity) = scheduler.deleteFile(entity)
}
