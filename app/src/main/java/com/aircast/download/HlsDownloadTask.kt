package com.aircast.download

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

// ──────────────────────────────────────────────────────────────────────────
// Data class
// ──────────────────────────────────────────────────────────────────────────

/**
 * One segment entry parsed from an HLS media playlist.
 *
 * @param url       Absolute URL of the .ts (or .fmp4) segment
 * @param keyUrl    Absolute URL of the AES-128 key, null if segment is unencrypted
 * @param iv        Explicit 16-byte IV from EXT-X-KEY IV= attribute; null → derive from sequence number
 */
internal data class HlsSegment(
    val url: String,
    val keyUrl: String?,
    val iv: ByteArray?
) {
    // Generated equals/hashCode to handle ByteArray comparison correctly
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is HlsSegment) return false
        return url == other.url &&
            keyUrl == other.keyUrl &&
            (iv == null && other.iv == null || iv != null && other.iv != null && iv.contentEquals(other.iv))
    }

    override fun hashCode(): Int {
        var result = url.hashCode()
        result = 31 * result + (keyUrl?.hashCode() ?: 0)
        result = 31 * result + (iv?.contentHashCode() ?: 0)
        return result
    }
}

// ──────────────────────────────────────────────────────────────────────────
// HlsDownloadTask
// ──────────────────────────────────────────────────────────────────────────

/**
 * Downloads all .ts segments from an HLS media playlist, decrypts AES-128 encrypted
 * segments inline, then merges them into a single {downloadId}_merged.tmp file.
 *
 * Drop-in companion to HttpDownloadTask — used by DownloadRepository for .m3u8 URLs.
 *
 * Pause/cancel: ensureActive() is called at the top of every segment iteration so
 * coroutine cancellation from DownloadRepository takes effect immediately.
 *
 * Resume: already-downloaded segment .tmp files are skipped (file existence check).
 *
 * Merged output: {tmpDir}/{downloadId}_merged.tmp
 */
class HlsDownloadTask(
    private val okHttpClient: OkHttpClient,
    private val downloadId: String,
    private val manifestUrl: String,
    private val headers: Map<String, String>,
    private val tmpDir: File,
    private val onSegmentProgress: suspend (completed: Int, total: Int) -> Unit
) {

    // ──────────────────────────────────────────────────────────────────────
    // Public API
    // ──────────────────────────────────────────────────────────────────────

    /**
     * Parse manifest → download all segments (skip existing) → merge.
     * Runs entirely on Dispatchers.IO.
     * Throws IOException / CancellationException — caller is responsible for catching.
     */
    suspend fun execute(): Unit = withContext(Dispatchers.IO) {
        val segments = parseManifest(manifestUrl, null, headers)

        // Key cache: avoid re-fetching the same AES key for every segment in the playlist
        val keyCache = mutableMapOf<String, ByteArray>()

        for (i in segments.indices) {
            // Allow pause/cancel between segments
            ensureActive()

            val segment = segments[i]
            val tmpFile = File(tmpDir, "${downloadId}_hls${i}.tmp")

            // Resume support: skip segments whose .tmp file already exists
            if (tmpFile.exists()) {
                onSegmentProgress(i + 1, segments.size)
                continue
            }

            // Fetch segment bytes
            val requestBuilder = Request.Builder().url(segment.url)
            for ((key, value) in headers) {
                requestBuilder.header(key, value)
            }
            val response = okHttpClient.newCall(requestBuilder.build()).execute()
            val rawBytes = response.use { resp ->
                resp.body?.bytes() ?: throw java.io.IOException("Empty segment body at index $i")
            }

            // Decrypt if segment is AES-128 encrypted
            val finalBytes = if (segment.keyUrl != null) {
                val key = keyCache.getOrPut(segment.keyUrl) { fetchKey(segment.keyUrl, headers) }
                val iv = segment.iv ?: buildDefaultIv(i)
                decryptAes128(rawBytes, key, iv)
            } else {
                rawBytes
            }

            // Write to tmp file
            FileOutputStream(tmpFile).use { it.write(finalBytes) }

            onSegmentProgress(i + 1, segments.size)
        }

        // Merge all segment .tmp files into one output file
        val mergedFile = File(tmpDir, "${downloadId}_merged.tmp")
        FileOutputStream(mergedFile).use { out ->
            for (i in segments.indices) {
                val segFile = File(tmpDir, "${downloadId}_hls${i}.tmp")
                if (segFile.exists()) {
                    segFile.inputStream().use { it.copyTo(out) }
                    segFile.delete()
                }
            }
        }
    }

    // ──────────────────────────────────────────────────────────────────────
    // Manifest parser
    // ──────────────────────────────────────────────────────────────────────

    /**
     * Parse an HLS manifest (media or master playlist) into an ordered list of HlsSegment.
     *
     * @param manifestUrl  Absolute URL of this manifest (used to resolve relative URLs)
     * @param manifestBody Pre-fetched manifest text; if null, fetched via OkHttp
     * @param headers      Request headers forwarded for manifest + key fetches
     */
    internal suspend fun parseManifest(
        manifestUrl: String,
        manifestBody: String?,
        headers: Map<String, String>
    ): List<HlsSegment> = withContext(Dispatchers.IO) {
        val body = manifestBody ?: fetchText(manifestUrl, headers)
        val lines = body.lines()

        // Master playlist detection: if any #EXT-X-STREAM-INF line is present,
        // pick the first variant and recurse once.
        if (lines.any { it.startsWith("#EXT-X-STREAM-INF") }) {
            val variantUrl = lines
                .dropWhile { !it.startsWith("#EXT-X-STREAM-INF") }
                .drop(1)
                .firstOrNull { it.isNotBlank() && !it.startsWith("#") }
                ?: return@withContext emptyList()
            val absoluteVariant = URI(manifestUrl).resolve(variantUrl.trim()).toString()
            return@withContext parseManifest(absoluteVariant, null, headers)
        }

        // Media playlist parsing
        val segments = mutableListOf<HlsSegment>()
        var currentKeyUrl: String? = null
        var currentIv: ByteArray? = null
        var expectMapSegment = false

        for (line in lines) {
            val trimmed = line.trim()
            when {
                // AES-128 key line
                trimmed.startsWith("#EXT-X-KEY") -> {
                    if (trimmed.contains("METHOD=NONE")) {
                        currentKeyUrl = null
                        currentIv = null
                    } else if (trimmed.contains("METHOD=AES-128")) {
                        // Extract URI="..."
                        val uriMatch = Regex("""URI="([^"]+)"""").find(trimmed)
                        if (uriMatch != null) {
                            val rawUri = uriMatch.groupValues[1]
                            currentKeyUrl = URI(manifestUrl).resolve(rawUri).toString()
                        }
                        // Extract IV=0x... (optional)
                        val ivMatch = Regex("""IV=0x([0-9a-fA-F]+)""").find(trimmed)
                        currentIv = if (ivMatch != null) {
                            parseIvHex(ivMatch.groupValues[1])
                        } else {
                            null
                        }
                    }
                }

                // Init segment for fMP4 HLS
                trimmed.startsWith("#EXT-X-MAP") -> {
                    val uriMatch = Regex("""URI="([^"]+)"""").find(trimmed)
                    if (uriMatch != null) {
                        val mapUrl = URI(manifestUrl).resolve(uriMatch.groupValues[1]).toString()
                        segments.add(HlsSegment(url = mapUrl, keyUrl = currentKeyUrl, iv = currentIv))
                    }
                }

                // Skip comment/tag lines (but not the segment URL lines below)
                trimmed.startsWith("#") || trimmed.isEmpty() -> { /* skip */ }

                // Non-comment, non-blank line = segment URL
                else -> {
                    val absoluteUrl = URI(manifestUrl).resolve(trimmed).toString()
                    segments.add(HlsSegment(url = absoluteUrl, keyUrl = currentKeyUrl, iv = currentIv))
                }
            }
        }

        segments
    }

    // ──────────────────────────────────────────────────────────────────────
    // Crypto helpers
    // ──────────────────────────────────────────────────────────────────────

    /**
     * AES-128-CBC decrypt with NoPadding.
     * HLS segments are padded to AES block boundary by the encoder (RFC 8216 §5.2).
     */
    internal fun decryptAes128(data: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/CBC/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        return cipher.doFinal(data)
    }

    /**
     * Fetch a 16-byte AES-128 key from the given URL.
     */
    internal fun fetchKey(url: String, headers: Map<String, String>): ByteArray {
        val reqBuilder = Request.Builder().url(url)
        for ((key, value) in headers) reqBuilder.header(key, value)
        return okHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
            resp.body?.bytes() ?: throw java.io.IOException("Empty key response from $url")
        }
    }

    /**
     * Build a default 16-byte IV from a segment sequence number.
     * Per RFC 8216 §5.2: the sequence number as a 128-bit big-endian integer.
     * Bytes 0-11 are zero; bytes 12-15 are the big-endian int.
     */
    internal fun buildDefaultIv(sequenceNumber: Int): ByteArray {
        val iv = ByteArray(16)
        iv[12] = (sequenceNumber ushr 24 and 0xFF).toByte()
        iv[13] = (sequenceNumber ushr 16 and 0xFF).toByte()
        iv[14] = (sequenceNumber ushr 8 and 0xFF).toByte()
        iv[15] = (sequenceNumber and 0xFF).toByte()
        return iv
    }

    // ──────────────────────────────────────────────────────────────────────
    // Network helpers
    // ──────────────────────────────────────────────────────────────────────

    private fun fetchText(url: String, headers: Map<String, String>): String {
        val reqBuilder = Request.Builder().url(url)
        for ((key, value) in headers) reqBuilder.header(key, value)
        return okHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
            resp.body?.string() ?: throw java.io.IOException("Empty manifest response from $url")
        }
    }

    private fun parseIvHex(hex: String): ByteArray {
        // Pad to 32 hex chars (16 bytes)
        val padded = hex.padStart(32, '0')
        return ByteArray(16) { i ->
            padded.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }
}
