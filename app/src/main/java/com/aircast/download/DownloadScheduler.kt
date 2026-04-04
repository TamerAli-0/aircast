package com.aircast.download

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.aircast.data.datastore.PreferencesRepository
import com.aircast.data.db.DownloadDao
import com.aircast.domain.model.DownloadEntity
import com.aircast.domain.model.DownloadStatus
import com.aircast.domain.model.SegmentEntity
import com.aircast.domain.model.SegmentStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Public API for the download engine.
 *
 * Manages up to 3 concurrent downloads, enforces WiFi-only policy, tracks the active job map,
 * and delegates actual download execution to [DownloadTaskRunner].
 *
 * Preference fields are kept current via Flow collection in the init block.
 */
@Singleton
class DownloadScheduler @Inject constructor(
    private val dao: DownloadDao,
    @ApplicationContext private val context: Context,
    private val preferencesRepository: PreferencesRepository,
    private val taskRunner: DownloadTaskRunner
) {

    val activeJobs = ConcurrentHashMap<String, Job>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var maxConcurrent = DEFAULT_MAX_CONCURRENT
    private var wifiOnly = false
    private var defaultFolderUri: String? = null

    companion object {
        private const val DEFAULT_MAX_CONCURRENT = 3
    }

    init {
        scope.launch {
            launch { preferencesRepository.maxConcurrentDownloads.collect { maxConcurrent = it } }
            launch { preferencesRepository.wifiOnlyDownloads.collect { wifiOnly = it } }
            launch { preferencesRepository.downloadFolderUri.collect { defaultFolderUri = it } }
        }
    }

    // ── WiFi check ───────────────────────────────────────────────────────────

    private fun isOnWifi(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    // ── Public API ───────────────────────────────────────────────────────────

    /**
     * Enqueue a new download. Performs a HEAD request to get Content-Length,
     * creates the DownloadEntity + segments in DB, then starts downloading.
     *
     * @return The download ID (UUID string)
     */
    suspend fun enqueue(
        url: String,
        filename: String,
        mimeType: String,
        segmentCount: Int = 8,
        folderUri: String = ""
    ): String = withContext(Dispatchers.IO) {
        val headers = taskRunner.buildHeadersWithCookies(url)
        val contentLength = taskRunner.fetchContentLength(url, headers)

        // Resolve folderUri before first insert — apply pref if caller didn't specify one
        val resolvedFolderUri = if (folderUri.isBlank() && !defaultFolderUri.isNullOrBlank())
            defaultFolderUri!! else folderUri

        val entity = DownloadEntity(
            url = url, filename = filename, mimeType = mimeType,
            totalBytes = contentLength, segmentCount = segmentCount, folderUri = resolvedFolderUri
        )
        dao.insertDownload(entity)

        val segments: List<SegmentEntity> = if (contentLength > 0 && segmentCount > 1) {
            buildSegments(entity.id, contentLength, segmentCount)
        } else {
            listOf(SegmentEntity(downloadId = entity.id, index = 0, startByte = 0L, endByte = Long.MAX_VALUE))
        }
        dao.insertSegments(segments)

        if (wifiOnly && !isOnWifi()) {
            dao.updateDownloadProgress(entity.id, DownloadStatus.QUEUED, 0L, 0L, "Waiting for WiFi")
            return@withContext entity.id
        }

        if (activeJobs.size >= maxConcurrent) {
            scope.launch {
                while (activeJobs.size >= maxConcurrent) { delay(500) }
                taskRunner.startDownload(entity.id, scope, activeJobs)
            }
        } else {
            taskRunner.startDownload(entity.id, scope, activeJobs)
        }

        entity.id
    }

    /**
     * Enqueue a new HLS or DASH stream download.
     *
     * @return The download ID (UUID string)
     */
    suspend fun enqueueStream(
        url: String,
        filename: String,
        selectedRepresentation: DashRepresentation? = null,
        folderUri: String = ""
    ): String = withContext(Dispatchers.IO) {
        val entity = DownloadEntity(
            url = url, filename = filename, mimeType = "video/mp4",
            totalBytes = -1L, segmentCount = 1, folderUri = folderUri
        )
        dao.insertDownload(entity)
        dao.insertSegments(listOf(SegmentEntity(downloadId = entity.id, index = 0, startByte = 0L, endByte = Long.MAX_VALUE)))

        if (activeJobs.size >= maxConcurrent) {
            scope.launch {
                while (activeJobs.size >= maxConcurrent) { delay(500) }
                taskRunner.startStreamDownload(entity.id, selectedRepresentation, scope, activeJobs)
            }
        } else {
            taskRunner.startStreamDownload(entity.id, selectedRepresentation, scope, activeJobs)
        }

        entity.id
    }

    /**
     * Pause a running download.
     */
    suspend fun pause(downloadId: String) {
        activeJobs[downloadId]?.cancel()
        activeJobs.remove(downloadId)
        val segments = dao.getSegments(downloadId)
        segments.filter { it.status == SegmentStatus.DOWNLOADING }.forEach { seg ->
            dao.updateSegmentProgress(seg.id, seg.downloadedBytes, SegmentStatus.PENDING)
        }
        dao.updateStatus(downloadId, DownloadStatus.PAUSED)
    }

    /**
     * Resume a paused download.
     */
    suspend fun resume(downloadId: String) {
        dao.updateStatus(downloadId, DownloadStatus.QUEUED)
        taskRunner.startDownload(downloadId, scope, activeJobs)
    }

    /**
     * Cancel a download and delete its tmp files.
     */
    suspend fun cancel(downloadId: String) {
        activeJobs[downloadId]?.cancel()
        activeJobs.remove(downloadId)
        dao.updateStatus(downloadId, DownloadStatus.FAILED)
        val segments = dao.getSegments(downloadId)
        segments.forEach { seg ->
            File(context.cacheDir, "${downloadId}_seg${seg.index}.tmp").delete()
        }
    }

    /**
     * Retry a failed download from scratch.
     */
    suspend fun retry(downloadId: String) {
        val entity = dao.getDownload(downloadId) ?: return
        val segments = dao.getSegments(downloadId)
        segments.forEach { seg ->
            dao.updateSegmentProgress(seg.id, 0L, SegmentStatus.PENDING)
            File(context.cacheDir, "${entity.id}_seg${seg.index}.tmp").delete()
        }
        taskRunner.startDownload(downloadId, scope, activeJobs)
    }

    /**
     * Delete the downloaded file from disk.
     */
    suspend fun deleteFile(entity: DownloadEntity) = withContext(Dispatchers.IO) {
        try {
            if (entity.folderUri.isNotEmpty()) {
                val treeUri = android.net.Uri.parse(entity.folderUri)
                val folder = androidx.documentfile.provider.DocumentFile.fromTreeUri(context, treeUri)
                folder?.findFile(entity.filename)?.delete()
            } else {
                val downloadsDir = context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
                File(downloadsDir, entity.filename).delete()
            }
        } catch (_: Exception) { }
    }

    // ── Internal helpers ─────────────────────────────────────────────────────

    private fun buildSegments(downloadId: String, totalBytes: Long, segmentCount: Int): List<SegmentEntity> {
        val segSize = totalBytes / segmentCount
        return (0 until segmentCount).map { i ->
            val start = i * segSize
            val end = if (i == segmentCount - 1) totalBytes - 1 else start + segSize - 1
            SegmentEntity(downloadId = downloadId, index = i, startByte = start, endByte = end)
        }
    }
}
