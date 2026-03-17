package com.aircast.download

import com.aircast.domain.model.SegmentEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Downloads a single segment using HTTP Range headers.
 *
 * Mirrors the 1DM HttpDownloadTask pattern but uses coroutines instead of Threads.
 * Writes to a .tmp file in append mode so partial downloads can be resumed.
 *
 * Temp file path: {tmpDir}/{downloadId}_seg{index}.tmp
 *
 * Threading: all network + file IO runs on Dispatchers.IO.
 */
class HttpDownloadTask(
    private val okHttpClient: OkHttpClient,
    private val segment: SegmentEntity,
    private val url: String,
    private val headers: Map<String, String>,   // from BrowserWebViewClient.headerCache
    private val tmpDir: File,
    private val onProgress: suspend (downloadedBytes: Long) -> Unit  // called every 64KB
) {

    /**
     * Download segment bytes [startByte + segment.downloadedBytes .. endByte] into
     * {downloadId}_seg{index}.tmp. If the tmp file already has bytes (partial resume),
     * append from that offset.
     *
     * Returns total bytes written in this run (not cumulative).
     * Throws IOException on network error — caller catches and marks segment FAILED.
     */
    suspend fun execute(): Long = withContext(Dispatchers.IO) {
        val resumeFrom = segment.startByte + segment.downloadedBytes
        val tmpFile = File(tmpDir, "${segment.downloadId}_seg${segment.index}.tmp")

        val requestBuilder = Request.Builder()
            .url(url)
            .header("Range", "bytes=$resumeFrom-${segment.endByte}")

        // Apply cached headers (cookies, referer, user-agent, etc.)
        for ((key, value) in headers) {
            // Don't override Range header we just set
            if (!key.equals("Range", ignoreCase = true)) {
                requestBuilder.header(key, value)
            }
        }

        val request = requestBuilder.build()
        val response = okHttpClient.newCall(request).await()

        response.use { resp ->
            // 200 OK (full content) or 206 Partial Content are both acceptable
            if (resp.code != 200 && resp.code != 206) {
                throw IOException("HTTP ${resp.code} for segment ${segment.index}")
            }

            val body = resp.body ?: throw IOException("Empty response body for segment ${segment.index}")

            // Append mode — if tmp file has partial bytes from a previous run, continue from there
            FileOutputStream(tmpFile, true).use { fileOut ->
                val buffer = ByteArray(65536)
                var bytesWritten = 0L
                var bytesSinceLastReport = 0L

                body.byteStream().use { inputStream ->
                    var read: Int
                    while (inputStream.read(buffer).also { read = it } != -1) {
                        fileOut.write(buffer, 0, read)
                        bytesWritten += read
                        bytesSinceLastReport += read

                        // Report progress every 64KB
                        if (bytesSinceLastReport >= 65536) {
                            bytesSinceLastReport = 0
                            onProgress(segment.downloadedBytes + bytesWritten)
                        }
                    }
                }

                // Final progress report for any remaining bytes
                if (bytesSinceLastReport > 0) {
                    onProgress(segment.downloadedBytes + bytesWritten)
                }

                bytesWritten
            }
        }
    }
}

/**
 * Coroutine-friendly OkHttp Call extension.
 * Used when okhttp3-coroutines artifact is not available.
 */
private suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
    enqueue(object : Callback {
        override fun onResponse(call: Call, response: Response) {
            cont.resume(response)
        }

        override fun onFailure(call: Call, e: IOException) {
            cont.resumeWithException(e)
        }
    })
    cont.invokeOnCancellation { cancel() }
}
