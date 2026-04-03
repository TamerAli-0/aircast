package com.aircast.download

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.webkit.CookieManager
import androidx.documentfile.provider.DocumentFile
import com.aircast.data.db.DownloadDao
import com.aircast.domain.model.DownloadEntity
import com.aircast.domain.model.DownloadStatus
import com.aircast.domain.model.SegmentEntity
import com.aircast.domain.model.SegmentStatus
import com.aircast.data.headers.HeaderStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

// ── Stream type helpers (used by enqueueStream) ────────────────────────────
private fun isHlsUrl(url: String) = url.substringBefore("?").lowercase().let {
    it.endsWith(".m3u8") || it.contains("m3u8")
}
private fun isDashUrl(url: String) = url.substringBefore("?").lowercase().let {
    it.endsWith(".mpd") || (it.contains("dash") && it.contains("manifest"))
}

/**
 * Public API for the download engine.
 *
 * Manages up to 3 concurrent downloads. Splits files into N segments (default 8)
 * using HTTP Range headers. Persists segment progress to Room DB every 64KB so
 * resume picks up from the exact byte offset.
 *
 * All state management is coroutine-based — no Thread manipulation.
 */
@Singleton
class DownloadRepository @Inject constructor(
    private val dao: DownloadDao,
    private val okHttpClient: OkHttpClient,
    @ApplicationContext private val context: Context,
    private val preferencesRepository: com.aircast.data.datastore.PreferencesRepository,
    private val headerStore: HeaderStore
) {

    private val activeJobs = ConcurrentHashMap<String, Job>()       // downloadId -> coroutine Job
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // 5-second rolling speed window: downloadId -> deque of (timestampMs, totalBytesDownloaded)
    private val speedWindows = ConcurrentHashMap<String, ArrayDeque<Pair<Long, Long>>>()
    // Throttle speed updates: last update timestamp per download
    private val lastSpeedUpdate = ConcurrentHashMap<String, Long>()

    companion object {
        private const val DEFAULT_MAX_CONCURRENT = 3
        private const val SPEED_WINDOW_MS = 5000L
        private const val SPEED_UPDATE_INTERVAL_MS = 2000L
    }

    /** Read max concurrent from prefs, falling back to default */
    private suspend fun getMaxConcurrent(): Int =
        preferencesRepository.maxConcurrentDownloads.first()

    /** Read WiFi-only preference */
    private suspend fun isWifiOnly(): Boolean =
        preferencesRepository.wifiOnlyDownloads.first()

    /** Read default download folder from prefs */
    private suspend fun getDefaultFolderUri(): String? =
        preferencesRepository.downloadFolderUri.first()

    /** Check if currently on WiFi */
    private fun isOnWifi(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Header helpers
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * Returns cached browser headers for [url] with fresh cookies from
     * CookieManager merged in. CookieManager.getCookie() is thread-safe on
     * API 21+ for reads, so no main-thread dispatch is required.
     */
    private fun buildHeadersWithCookies(url: String): Map<String, String> {
        val headers = headerStore.getHeaders(url).toMutableMap()
        CookieManager.getInstance().getCookie(url)?.takeIf { it.isNotBlank() }?.let {
            headers["Cookie"] = it
        }
        return headers
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Public API
    // ──────────────────────────────────────────────────────────────────────────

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
        // HEAD request to determine content length
        val cachedHeaders = buildHeadersWithCookies(url)
        val contentLength = fetchContentLength(url, cachedHeaders)

        val entity = DownloadEntity(
            url = url,
            filename = filename,
            mimeType = mimeType,
            totalBytes = contentLength,
            segmentCount = segmentCount,
            folderUri = folderUri
        )
        dao.insertDownload(entity)

        // Build segments
        val segments: List<SegmentEntity> = if (contentLength > 0 && segmentCount > 1) {
            buildSegments(entity.id, contentLength, segmentCount)
        } else {
            // Unknown size (chunked/streaming) — single segment
            listOf(
                SegmentEntity(
                    downloadId = entity.id,
                    index = 0,
                    startByte = 0L,
                    endByte = Long.MAX_VALUE
                )
            )
        }
        dao.insertSegments(segments)

        // Check WiFi-only constraint
        if (isWifiOnly() && !isOnWifi()) {
            dao.updateDownloadProgress(entity.id, DownloadStatus.QUEUED, 0L, 0L, "Waiting for WiFi")
            return@withContext entity.id
        }

        // Use folder from prefs if not specified per-download
        if (folderUri.isBlank()) {
            val prefFolder = getDefaultFolderUri()
            if (!prefFolder.isNullOrBlank()) {
                dao.insertDownload(entity.copy(folderUri = prefFolder))
            }
        }

        // Enforce max concurrent limit — queue if at capacity
        val maxConcurrent = getMaxConcurrent()
        if (activeJobs.size >= maxConcurrent) {
            scope.launch {
                while (activeJobs.size >= maxConcurrent) {
                    delay(500)
                }
                startDownload(entity.id)
            }
        } else {
            startDownload(entity.id)
        }

        entity.id
    }

    /**
     * Pause a running download. Cancels the coroutine job and marks status PAUSED.
     * On resume, segments restart from their persisted downloadedBytes offset.
     */
    suspend fun pause(downloadId: String) {
        activeJobs[downloadId]?.cancel()
        activeJobs.remove(downloadId)
        // Mark DOWNLOADING segments back to PENDING so resume re-fetches from offset
        val segments = dao.getSegments(downloadId)
        segments.filter { it.status == SegmentStatus.DOWNLOADING }.forEach { seg ->
            dao.updateSegmentProgress(seg.id, seg.downloadedBytes, SegmentStatus.PENDING)
        }
        dao.updateStatus(downloadId, DownloadStatus.PAUSED)
    }

    /**
     * Resume a paused download. Re-launches from each segment's persisted downloadedBytes.
     */
    suspend fun resume(downloadId: String) {
        dao.updateStatus(downloadId, DownloadStatus.QUEUED)
        startDownload(downloadId)
    }

    /**
     * Cancel a download. Cancels the coroutine job, marks FAILED, and deletes all
     * .tmp segment files from cache.
     */
    suspend fun cancel(downloadId: String) {
        activeJobs[downloadId]?.cancel()
        activeJobs.remove(downloadId)
        dao.updateStatus(downloadId, DownloadStatus.FAILED)
        // Delete all tmp files for this download
        val segments = dao.getSegments(downloadId)
        segments.forEach { seg ->
            File(context.cacheDir, "${downloadId}_seg${seg.index}.tmp").delete()
        }
    }

    /**
     * Enqueue a new HLS (.m3u8) or DASH (.mpd) stream download.
     * Unlike [enqueue], stream tasks manage their own segment loop internally —
     * no byte-range SegmentEntity tracking required.
     *
     * @param selectedRepresentation  For DASH: the chosen quality variant. Null for HLS.
     * @return The download ID (UUID string)
     */
    suspend fun enqueueStream(
        url: String,
        filename: String,
        selectedRepresentation: DashRepresentation? = null,
        folderUri: String = ""
    ): String = withContext(Dispatchers.IO) {
        val entity = DownloadEntity(
            url = url,
            filename = filename,
            mimeType = "video/mp4",
            totalBytes = -1L,
            segmentCount = 1,   // stream tasks are not byte-range segmented
            folderUri = folderUri
        )
        dao.insertDownload(entity)
        // Single placeholder segment — used only to satisfy the DB schema; not used for byte-range splitting
        dao.insertSegments(
            listOf(
                SegmentEntity(
                    downloadId = entity.id,
                    index = 0,
                    startByte = 0L,
                    endByte = Long.MAX_VALUE
                )
            )
        )

        val maxConcurrent = DEFAULT_MAX_CONCURRENT  // Streams use default; prefs read is suspend
        if (activeJobs.size >= maxConcurrent) {
            scope.launch {
                while (activeJobs.size >= maxConcurrent) { delay(500) }
                startStreamDownload(entity.id, selectedRepresentation)
            }
        } else {
            startStreamDownload(entity.id, selectedRepresentation)
        }

        entity.id
    }

    /**
     * Retry a failed download from scratch. Resets all segments to PENDING,
     * deletes existing tmp files, and re-starts.
     */
    suspend fun retry(downloadId: String) {
        val entity = dao.getDownload(downloadId) ?: return
        val segments = dao.getSegments(downloadId)
        segments.forEach { seg ->
            dao.updateSegmentProgress(seg.id, 0L, SegmentStatus.PENDING)
            File(context.cacheDir, "${entity.id}_seg${seg.index}.tmp").delete()
        }
        startDownload(downloadId)
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Internal implementation
    // ──────────────────────────────────────────────────────────────────────────

    private fun startDownload(downloadId: String) {
        val job = scope.launch {
            dao.updateStatus(downloadId, DownloadStatus.DOWNLOADING)
            val entity = dao.getDownload(downloadId) ?: return@launch
            val segments = dao.getSegments(downloadId)
            val headers = buildHeadersWithCookies(entity.url)
            val tmpDir = context.cacheDir

            // Launch one coroutine per incomplete segment
            val deferred = segments
                .filter { it.status != SegmentStatus.COMPLETED }
                .map { seg ->
                    async {
                        try {
                            dao.updateSegmentProgress(seg.id, seg.downloadedBytes, SegmentStatus.DOWNLOADING)
                            val task = HttpDownloadTask(
                                okHttpClient = okHttpClient,
                                segment = seg,
                                url = entity.url,
                                headers = headers,
                                tmpDir = tmpDir
                            ) { progressBytes ->
                                // progressBytes is cumulative bytes for this segment since its startByte
                                dao.updateSegmentProgress(seg.id, progressBytes - seg.startByte, SegmentStatus.DOWNLOADING)
                                updateSpeed(downloadId, progressBytes)
                            }
                            task.execute()
                            // Mark segment complete — bytes = its full size
                            val segSize = if (seg.endByte == Long.MAX_VALUE) seg.downloadedBytes
                                         else seg.endByte - seg.startByte + 1
                            dao.updateSegmentProgress(seg.id, segSize, SegmentStatus.COMPLETED)
                        } catch (e: CancellationException) {
                            throw e  // propagate cancellation
                        } catch (e: Exception) {
                            dao.updateSegmentProgress(seg.id, seg.downloadedBytes, SegmentStatus.FAILED)
                            throw e
                        }
                    }
                }

            try {
                deferred.awaitAll()
                mergeSegments(entity)
                val totalDownloaded = computeTotalDownloaded(downloadId)
                dao.updateDownloadProgress(downloadId, DownloadStatus.COMPLETED, totalDownloaded, 0L)
                activeJobs.remove(downloadId)
            } catch (e: CancellationException) {
                // Paused or cancelled — status already set by pause()/cancel() caller
                activeJobs.remove(downloadId)
            } catch (e: Exception) {
                dao.updateDownloadProgress(downloadId, DownloadStatus.FAILED, 0L, 0L, e.message)
                activeJobs.remove(downloadId)
            }
        }
        activeJobs[downloadId] = job
    }

    /**
     * Concatenate all segment .tmp files in index order into the final output file.
     * Output location: SAF folder URI if set, otherwise app external downloads dir.
     */
    private suspend fun mergeSegments(entity: DownloadEntity) = withContext(Dispatchers.IO) {
        val outputStream: FileOutputStream = if (entity.folderUri.isNotEmpty()) {
            val treeUri = Uri.parse(entity.folderUri)
            val folder = DocumentFile.fromTreeUri(context, treeUri)
            val outFile = folder?.createFile(entity.mimeType, entity.filename)
            val outUri = outFile?.uri ?: throw IOException("Cannot create output file in SAF folder")
            context.contentResolver.openOutputStream(outUri) as? FileOutputStream
                ?: FileOutputStream(context.contentResolver.openFileDescriptor(outUri, "w")?.fileDescriptor
                    ?: throw IOException("Cannot open SAF output stream"))
        } else {
            val downloadsDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: context.filesDir
            FileOutputStream(File(downloadsDir, entity.filename))
        }

        outputStream.use { out ->
            val segments = dao.getSegments(entity.id)
            for (seg in segments.sortedBy { it.index }) {
                val tmpFile = File(context.cacheDir, "${entity.id}_seg${seg.index}.tmp")
                if (tmpFile.exists()) {
                    FileInputStream(tmpFile).use { inp -> inp.copyTo(out) }
                    tmpFile.delete()
                }
            }
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Stream (HLS / DASH) implementation
    // ──────────────────────────────────────────────────────────────────────────

    private fun startStreamDownload(downloadId: String, selectedRepresentation: DashRepresentation?) {
        val job = scope.launch {
            dao.updateStatus(downloadId, DownloadStatus.DOWNLOADING)
            val entity = dao.getDownload(downloadId) ?: return@launch
            val headers = buildHeadersWithCookies(entity.url)
            val tmpDir = context.cacheDir
            try {
                if (isHlsUrl(entity.url)) {
                    val task = HlsDownloadTask(
                        okHttpClient = okHttpClient,
                        downloadId = downloadId,
                        manifestUrl = entity.url,
                        headers = headers,
                        tmpDir = tmpDir
                    ) { completed, total -> updateStreamProgress(downloadId, completed, total) }
                    task.execute()
                } else {
                    // DASH — pick highest-bandwidth representation if none selected
                    val repr = selectedRepresentation
                        ?: parseMpd(okHttpClient, entity.url, headers).firstOrNull()
                        ?: throw IOException("DASH MPD has no representations")
                    val task = DashDownloadTask(
                        okHttpClient = okHttpClient,
                        downloadId = downloadId,
                        mpdUrl = entity.url,
                        selectedRepresentation = repr,
                        headers = headers,
                        tmpDir = tmpDir
                    ) { completed, total -> updateStreamProgress(downloadId, completed, total) }
                    task.execute()
                }
                mergeStreamOutput(entity)
                dao.updateDownloadProgress(downloadId, DownloadStatus.COMPLETED, 0L, 0L, null)
                activeJobs.remove(downloadId)
            } catch (e: CancellationException) {
                activeJobs.remove(downloadId)
                throw e
            } catch (e: Exception) {
                dao.updateDownloadProgress(downloadId, DownloadStatus.FAILED, 0L, 0L, e.message)
                activeJobs.remove(downloadId)
            }
        }
        activeJobs[downloadId] = job
    }

    /**
     * Move the merged tmp file produced by HlsDownloadTask/DashDownloadTask
     * ({downloadId}_merged.tmp in cacheDir) to the final output location.
     */
    private suspend fun mergeStreamOutput(entity: DownloadEntity) = withContext(Dispatchers.IO) {
        val mergedTmp = File(context.cacheDir, "${entity.id}_merged.tmp")
        if (!mergedTmp.exists()) return@withContext

        if (entity.folderUri.isNotEmpty()) {
            val treeUri = Uri.parse(entity.folderUri)
            val folder = DocumentFile.fromTreeUri(context, treeUri)
            val outFile = folder?.createFile(entity.mimeType, entity.filename)
            val outUri = outFile?.uri ?: throw IOException("Cannot create output file in SAF folder")
            val outStream = context.contentResolver.openOutputStream(outUri) as? FileOutputStream
                ?: FileOutputStream(
                    context.contentResolver.openFileDescriptor(outUri, "w")?.fileDescriptor
                        ?: throw IOException("Cannot open SAF output stream")
                )
            outStream.use { out -> FileInputStream(mergedTmp).use { it.copyTo(out) } }
        } else {
            val downloadsDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: context.filesDir
            mergedTmp.copyTo(File(downloadsDir, entity.filename), overwrite = true)
        }
        mergedTmp.delete()
    }

    /**
     * Write segment progress "segment N/total" into the errorMessage field so
     * DownloadsScreen can display it without a schema change.
     */
    private fun updateStreamProgress(downloadId: String, completed: Int, total: Int) {
        scope.launch {
            val entity = dao.getDownload(downloadId) ?: return@launch
            dao.updateDownloadProgress(
                downloadId,
                entity.status,
                entity.downloadedBytes,
                entity.speedBytesPerSec,
                "segment $completed/$total"
            )
        }
    }

    /**
     * Sum of all segment downloadedBytes (for COMPLETED downloads).
     */
    private suspend fun computeTotalDownloaded(downloadId: String): Long {
        return dao.getSegments(downloadId).sumOf { it.downloadedBytes }
    }

    /**
     * HEAD request to resolve content length before splitting into segments.
     * Falls back to -1 if server doesn't return Content-Length.
     */
    private suspend fun fetchContentLength(url: String, headers: Map<String, String>): Long =
        withContext(Dispatchers.IO) {
            try {
                val reqBuilder = Request.Builder().url(url).head()
                for ((key, value) in headers) reqBuilder.header(key, value)
                okHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    resp.header("Content-Length")?.toLongOrNull() ?: -1L
                }
            } catch (_: Exception) {
                -1L
            }
        }

    /**
     * Build byte-range segments for a given total size and segment count.
     */
    private fun buildSegments(downloadId: String, totalBytes: Long, segmentCount: Int): List<SegmentEntity> {
        val segSize = totalBytes / segmentCount
        return (0 until segmentCount).map { i ->
            val start = i * segSize
            val end = if (i == segmentCount - 1) totalBytes - 1 else start + segSize - 1
            SegmentEntity(
                downloadId = downloadId,
                index = i,
                startByte = start,
                endByte = end
            )
        }
    }

    /**
     * 5-second rolling window speed calculator. Updates DB at most every 2 seconds per download.
     * Called from segment coroutines — uses scope.launch to avoid blocking the segment.
     */
    private fun updateSpeed(downloadId: String, latestBytes: Long) {
        val now = System.currentTimeMillis()
        val lastUpdate = lastSpeedUpdate[downloadId] ?: 0L
        if (now - lastUpdate < SPEED_UPDATE_INTERVAL_MS) return

        val window = speedWindows.getOrPut(downloadId) { ArrayDeque() }
        window.addLast(Pair(now, latestBytes))

        // Remove entries older than 5 seconds
        while (window.isNotEmpty() && now - window.first().first > SPEED_WINDOW_MS) {
            window.removeFirst()
        }

        val speedBytesPerSec: Long = if (window.size >= 2) {
            val oldest = window.first()
            val newest = window.last()
            val elapsedSec = (newest.first - oldest.first) / 1000.0
            if (elapsedSec > 0) ((newest.second - oldest.second) / elapsedSec).toLong() else 0L
        } else 0L

        lastSpeedUpdate[downloadId] = now

        // Best-effort DB update — don't block segment download coroutine
        scope.launch {
            val entity = dao.getDownload(downloadId) ?: return@launch
            dao.updateDownloadProgress(downloadId, entity.status, entity.downloadedBytes, speedBytesPerSec)
        }
    }

    /**
     * Delete the downloaded file from disk (SAF folder or default directory).
     * Caller should also delete the Room entity via DAO.
     */
    suspend fun deleteFile(entity: DownloadEntity) = withContext(Dispatchers.IO) {
        try {
            if (entity.folderUri.isNotEmpty()) {
                val treeUri = Uri.parse(entity.folderUri)
                val folder = DocumentFile.fromTreeUri(context, treeUri)
                folder?.findFile(entity.filename)?.delete()
            } else {
                val downloadsDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                    ?: context.filesDir
                File(downloadsDir, entity.filename).delete()
            }
        } catch (_: Exception) {
            // File may already be gone — that's fine
        }
    }
}
