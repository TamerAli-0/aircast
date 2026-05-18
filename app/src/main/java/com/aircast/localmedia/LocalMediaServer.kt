package com.aircast.localmedia

import android.content.Context
import android.net.Uri
import android.net.wifi.WifiManager
import dagger.hilt.android.qualifiers.ApplicationContext
import fi.iki.elonen.NanoHTTPD
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * NanoHTTPD server that serves local media files (content:// URIs) over HTTP.
 *
 * Supports HTTP 206 Partial Content (range requests) so DLNA TVs can seek
 * into files. Each URI is registered under a random token; the token is the
 * only coupling between the UI layer and the server.
 */
@Singleton
class LocalMediaServer @Inject constructor(
    @ApplicationContext private val context: Context
) : NanoHTTPD(0) {   // port 0 → OS assigns a free port

    private val registry = ConcurrentHashMap<String, Uri>()

    /**
     * Register [contentUri] and return an HTTP URL that the cast target can fetch.
     * Starts the server on first call.
     */
    fun register(contentUri: Uri): String {
        val token = UUID.randomUUID().toString()
        registry[token] = contentUri
        if (!isAlive) start(SOCKET_READ_TIMEOUT, false)
        return "http://${getWifiIp()}:$listeningPort/media/$token"
    }

    fun unregister(token: String) {
        registry.remove(token)
    }

    override fun serve(session: IHTTPSession): Response {
        val token = session.uri.removePrefix("/media/").takeIf { it.isNotBlank() }
            ?: return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Not found")

        val uri = registry[token]
            ?: return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Not found")

        val mimeType = context.contentResolver.getType(uri) ?: "video/mp4"
        val fileSize = getContentSize(uri)
        val rangeHeader = session.headers["range"]

        return if (rangeHeader != null && fileSize != null) {
            // ── Partial content (HTTP 206) ──────────────────────────────────
            val rangeMatch = Regex("bytes=(\\d+)-(\\d*)").find(rangeHeader)
            val start = rangeMatch?.groupValues?.get(1)?.toLongOrNull() ?: 0L
            val end = rangeMatch?.groupValues?.get(2)?.toLongOrNull()
                ?.takeIf { it > 0L } ?: (fileSize - 1)
            val length = end - start + 1

            val inputStream = context.contentResolver.openInputStream(uri)
                ?: return newFixedLengthResponse(
                    Response.Status.INTERNAL_ERROR, MIME_PLAINTEXT, "Cannot open file"
                )
            inputStream.skip(start)

            val response = newFixedLengthResponse(
                Response.Status.PARTIAL_CONTENT, mimeType, inputStream, length
            )
            response.addHeader("Content-Range", "bytes $start-$end/$fileSize")
            response.addHeader("Accept-Ranges", "bytes")
            response.addHeader("Access-Control-Allow-Origin", "*")
            response
        } else {
            // ── Full response (HTTP 200) ────────────────────────────────────
            val inputStream = context.contentResolver.openInputStream(uri)
                ?: return newFixedLengthResponse(
                    Response.Status.INTERNAL_ERROR, MIME_PLAINTEXT, "Cannot open file"
                )
            val response = if (fileSize != null)
                newFixedLengthResponse(Response.Status.OK, mimeType, inputStream, fileSize)
            else
                newChunkedResponse(Response.Status.OK, mimeType, inputStream)
            response.addHeader("Accept-Ranges", "bytes")
            response.addHeader("Access-Control-Allow-Origin", "*")
            response
        }
    }

    private fun getContentSize(uri: Uri): Long? =
        context.contentResolver.query(
            uri,
            arrayOf(android.provider.OpenableColumns.SIZE),
            null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0).takeIf { it > 0L } else null
        }

    private fun getWifiIp(): String {
        // Try modern ConnectivityManager approach first (API 21+)
        try {
            val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE)
                as android.net.ConnectivityManager
            val activeNetwork = connectivityManager.activeNetwork
            if (activeNetwork != null) {
                val linkProperties = connectivityManager.getLinkProperties(activeNetwork)
                linkProperties?.linkAddresses?.forEach { linkAddr ->
                    val addr = linkAddr.address
                    if (addr is java.net.Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress
                        if (ip != null) return ip
                    }
                }
            }
        } catch (_: Exception) { /* fall through to legacy */ }

        // Fallback: deprecated WifiManager approach
        val wifiManager = context.getSystemService(Context.WIFI_SERVICE) as WifiManager
        @Suppress("DEPRECATION")
        val ipInt = wifiManager.connectionInfo.ipAddress
        if (ipInt == 0) return "127.0.0.1" // No WiFi — return loopback (will fail gracefully)
        return String.format(
            "%d.%d.%d.%d",
            ipInt and 0xff,
            ipInt shr 8 and 0xff,
            ipInt shr 16 and 0xff,
            ipInt shr 24 and 0xff
        )
    }

    fun stopServer() {
        if (isAlive) stop()
    }
}
