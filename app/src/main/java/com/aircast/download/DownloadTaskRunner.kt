package com.aircast.download

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.webkit.CookieManager
import androidx.documentfile.provider.DocumentFile
import com.aircast.data.db.DownloadDao
import com.aircast.data.headers.HeaderStore
import com.aircast.domain.model.DownloadEntity
import com.aircast.domain.model.DownloadStatus
import com.aircast.domain.model.SegmentEntity
import com.aircast.domain.model.SegmentStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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

private fun isHlsUrl(url: String) = url.substringBefore("?").lowercase().let {
    it.endsWith(".m3u8") || it.contains("m3u8")
}

private fun isDashUrl(url: String) = url.substringBefore("?").lowercase().let {
    it.endsWith(".mpd") || (it.contains("dash") && it.contains("manifest"))
}

/**
 * Executes the actual byte-range and stream download work for [DownloadScheduler].
 *
 * Responsible for:
 * - Parallel byte-range segment download (HTTP Range headers)
 * - HLS / DASH stream download dispatch
 * - Segment merging and output file placement
 * - 5-second rolling speed calculation
 * - Header + cookie construction
 */
@Singleton
class DownloadTaskRunner @Inject constructor(
    private val dao: DownloadDao,
    private val okHttpClient: OkHttpClient,
    @ApplicationContext private val context: Context,
    private val headerStore: HeaderStore
) {

    private val speedWindows = ConcurrentHashMap<String, ArrayDeque<Pair<Long, Long>>>()
    private val lastSpeedUpdate = ConcurrentHashMap<String, Long>()

    companion object {
        private const val SPEED_WINDOW_MS = 5000L
        private const val SPEED_UPDATE_INTERVAL_MS = 2000L
    }

    // ── Header helpers ───────────────────────────────────────────────────────

    /**
     * Returns cached browser headers for [url] with fresh cookies merged in.
     */
    fun buildHeadersWithCookies(url: String): Map<String, String> {
        val headers = headerStore.getHeaders(url).toMutableMap()
        CookieManager.getInstance().getCookie(url)?.takeIf { it.isNotBlank() }?.let {
            headers["Cookie"] = it
        }
        return headers
    }

    // ── Byte-range download ──────────────────────────────────────────────────

    fun startDownload(downloadId: String, scope: CoroutineScope, activeJobs: ConcurrentHashMap<String, kotlinx.coroutines.Job>) {
        val job = scope.launch(Dispatchers.IO) {
            dao.updateStatus(downloadId, DownloadStatus.DOWNLOADING)
            val entity = dao.getDownload(downloadId) ?: return@launch
            val segments = dao.getSegments(downloadId)
            val headers = buildHeadersWithCookies(entity.url)
            val tmpDir = context.cacheDir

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
                                dao.updateSegmentProgress(seg.id, progressBytes - seg.startByte, SegmentStatus.DOWNLOADING)
                                updateSpeed(downloadId, progressBytes, scope)
                            }
                            task.execute()
                            val segSize = if (seg.endByte == Long.MAX_VALUE) seg.downloadedBytes
                                         else seg.endByte - seg.startByte + 1
                            dao.updateSegmentProgress(seg.id, segSize, SegmentStatus.COMPLETED)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            dao.updateSegmentProgress(seg.id, seg.downloadedBytes, SegmentStatus.FAILED)
                            throw e
                        }
                    }
                }

            try {
                deferred.awaitAll()
                mergeSegments(entity)
                val totalDownloaded = dao.getSegments(downloadId).sumOf { it.downloadedBytes }
                dao.updateDownloadProgress(downloadId, DownloadStatus.COMPLETED, totalDownloaded, 0L)
                activeJobs.remove(downloadId)
            } catch (e: CancellationException) {
                activeJobs.remove(downloadId)
            } catch (e: Exception) {
                dao.updateDownloadProgress(downloadId, DownloadStatus.FAILED, 0L, 0L, e.message)
                activeJobs.remove(downloadId)
            }
        }
        activeJobs[downloadId] = job
    }

    // ── Stream (HLS / DASH) download ─────────────────────────────────────────

    fun startStreamDownload(
        downloadId: String,
        selectedRepresentation: DashRepresentation?,
        scope: CoroutineScope,
        activeJobs: ConcurrentHashMap<String, kotlinx.coroutines.Job>
    ) {
        val job = scope.launch(Dispatchers.IO) {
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
                    ) { completed, total -> updateStreamProgress(downloadId, completed, total, scope) }
                    task.execute()
                } else {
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
                    ) { completed, total -> updateStreamProgress(downloadId, completed, total, scope) }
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

    // ── Segment merge ────────────────────────────────────────────────────────

    /**
     * Concatenate all segment .tmp files in index order into the final output file.
     */
    suspend fun mergeSegments(entity: DownloadEntity) = withContext(Dispatchers.IO) {
        val outputStream: FileOutputStream = if (entity.folderUri.isNotEmpty()) {
            val treeUri = Uri.parse(entity.folderUri)
            val folder = DocumentFile.fromTreeUri(context, treeUri)
            val outFile = folder?.createFile(entity.mimeType, entity.filename)
            val outUri = outFile?.uri ?: throw IOException("Cannot create output file in SAF folder")
            context.contentResolver.openOutputStream(outUri) as? FileOutputStream
                ?: FileOutputStream(context.contentResolver.openFileDescriptor(outUri, "w")?.fileDescriptor
                    ?: throw IOException("Cannot open SAF output stream"))
        } else {
            val downloadsDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            FileOutputStream(File(downloadsDir, entity.filename))
        }

        outputStream.use { out ->
            val segments = dao.getSegments(entity.id)
            for (seg in segments.sortedBy { it.index }) {
                val tmpFile = File(context.cacheDir, "${entity.id}_seg${seg.index}.tmp")
                if (tmpFile.exists()) { FileInputStream(tmpFile).use { inp -> inp.copyTo(out) }; tmpFile.delete() }
            }
        }
    }

    private suspend fun mergeStreamOutput(entity: DownloadEntity) = withContext(Dispatchers.IO) {
        val mergedTmp = File(context.cacheDir, "${entity.id}_merged.tmp")
        if (!mergedTmp.exists()) return@withContext

        if (entity.folderUri.isNotEmpty()) {
            val treeUri = Uri.parse(entity.folderUri)
            val folder = DocumentFile.fromTreeUri(context, treeUri)
            val outFile = folder?.createFile(entity.mimeType, entity.filename)
            val outUri = outFile?.uri ?: throw IOException("Cannot create output file in SAF folder")
            val outStream = context.contentResolver.openOutputStream(outUri) as? FileOutputStream
                ?: FileOutputStream(context.contentResolver.openFileDescriptor(outUri, "w")?.fileDescriptor
                    ?: throw IOException("Cannot open SAF output stream"))
            outStream.use { out -> FileInputStream(mergedTmp).use { it.copyTo(out) } }
        } else {
            val downloadsDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            mergedTmp.copyTo(File(downloadsDir, entity.filename), overwrite = true)
        }
        mergedTmp.delete()
    }

    // ── Speed calculation ────────────────────────────────────────────────────

    private fun updateSpeed(downloadId: String, latestBytes: Long, scope: CoroutineScope) {
        val now = System.currentTimeMillis()
        val lastUpdate = lastSpeedUpdate[downloadId] ?: 0L
        if (now - lastUpdate < SPEED_UPDATE_INTERVAL_MS) return

        val window = speedWindows.getOrPut(downloadId) { ArrayDeque() }
        window.addLast(Pair(now, latestBytes))
        while (window.isNotEmpty() && now - window.first().first > SPEED_WINDOW_MS) window.removeFirst()

        val speedBytesPerSec: Long = if (window.size >= 2) {
            val oldest = window.first(); val newest = window.last()
            val elapsedSec = (newest.first - oldest.first) / 1000.0
            if (elapsedSec > 0) ((newest.second - oldest.second) / elapsedSec).toLong() else 0L
        } else 0L

        lastSpeedUpdate[downloadId] = now
        scope.launch {
            val entity = dao.getDownload(downloadId) ?: return@launch
            dao.updateDownloadProgress(downloadId, entity.status, entity.downloadedBytes, speedBytesPerSec)
        }
    }

    private fun updateStreamProgress(downloadId: String, completed: Int, total: Int, scope: CoroutineScope) {
        scope.launch {
            val entity = dao.getDownload(downloadId) ?: return@launch
            dao.updateDownloadProgress(downloadId, entity.status, entity.downloadedBytes, entity.speedBytesPerSec, "segment $completed/$total")
        }
    }

    // ── HEAD request ─────────────────────────────────────────────────────────

    suspend fun fetchContentLength(url: String, headers: Map<String, String>): Long =
        withContext(Dispatchers.IO) {
            try {
                val reqBuilder = Request.Builder().url(url).head()
                for ((key, value) in headers) reqBuilder.header(key, value)
                okHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    resp.header("Content-Length")?.toLongOrNull() ?: -1L
                }
            } catch (_: Exception) { -1L }
        }
}

// Extension to allow scope.launch in the task runner (mirrors the Kotlin stdlib pattern)
private fun CoroutineScope.launch(
    context: kotlin.coroutines.CoroutineContext = kotlinx.coroutines.Dispatchers.IO,
    block: suspend CoroutineScope.() -> Unit
) = kotlinx.coroutines.launch(context, block = block)
