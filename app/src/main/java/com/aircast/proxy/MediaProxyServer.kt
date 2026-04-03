package com.aircast.proxy

import android.content.Context
import android.net.wifi.WifiManager
import com.aircast.data.headers.HeaderStore
import dagger.hilt.android.qualifiers.ApplicationContext
import fi.iki.elonen.NanoHTTPD
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * NanoHTTPD proxy server that acts as a media gateway.
 *
 * Architecture (mirrors WVC's MediaProxyServlet + BaseProxyServlet):
 * 1. Caller registers a source URL → gets back a proxy URL with an 8-char token.
 * 2. Cast device requests http://PHONE_IP:PORT/proxy/{token}/
 * 3. This server fetches upstream via OkHttp with ALL captured browser headers
 *    (including Cookie, Referer, User-Agent) — the TV never sees the real URL.
 * 4. HTTP 206 Partial Content is forwarded so DLNA devices can seek.
 * 5. CORS headers on every response — required by cast receiver WebApps.
 *
 * Thread safety: ConcurrentHashMap registry + OkHttp connection pool (10 conns).
 * NanoHTTPD spawns a thread per request internally — this class is safe for
 * concurrent HLS segment fetches hitting the same server simultaneously.
 *
 * [Phase 11 flag]: Multiple concurrent HLS segment requests must not block each
 * other — OkHttp ConnectionPool(10, 60s) and NanoHTTPD's default thread pool
 * handle this, but real-world validation needed before Phase 12 sign-off.
 */
@Singleton
class MediaProxyServer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val headerStore: HeaderStore
) : NanoHTTPD(0) {   // port 0 → OS assigns a free port

    // ── Registry ────────────────────────────────────────────────────────────

    private data class ProxyEntry(
        val sourceUrl: String,
        val headers: Map<String, String>,
        val mimeType: String? = null
    )

    private val registry = ConcurrentHashMap<String, ProxyEntry>()

    // ── OkHttp client (matches WVC's connection pool settings) ──────────────

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectionPool(ConnectionPool(10, 60, TimeUnit.SECONDS))
        .build()

    // ── Public API ───────────────────────────────────────────────────────────

    /**
     * Register [sourceUrl] for proxying and return a proxy URL.
     *
     * The proxy URL format is: `http://PHONE_IP:PORT/proxy/{8-char-token}/`
     *
     * Headers are merged: [headers] (explicit, highest priority) on top of
     * BrowserWebViewClient.getCachedHeaders([sourceUrl]) (captured from WebView).
     * This ensures Cookie/Referer/User-Agent are always forwarded even when the
     * caller doesn't supply them explicitly.
     *
     * Server is started on first call (lazy start).
     */
    fun register(
        sourceUrl: String,
        headers: Map<String, String> = emptyMap(),
        mimeType: String? = null
    ): String {
        val token = UUID.randomUUID().toString().replace("-", "").take(8)

        // Merge: cached browser headers as base, explicit headers override
        val mergedHeaders = mutableMapOf<String, String>()
        mergedHeaders.putAll(headerStore.getHeaders(sourceUrl))
        mergedHeaders.putAll(headers)

        registry[token] = ProxyEntry(sourceUrl, mergedHeaders, mimeType)

        if (!isAlive) start(SOCKET_READ_TIMEOUT, false)

        return "http://${getWifiIp()}:$listeningPort/proxy/$token/"
    }

    /**
     * Unregister a proxy entry by token.
     * Call when the cast session ends to free memory.
     */
    fun unregister(token: String) {
        registry.remove(token)
    }

    /**
     * Returns the proxy base URL for this server instance.
     * Useful for Phase 12 detection pipeline to check if a URL is already proxied.
     */
    fun getProxyBaseUrl(): String = "http://${getWifiIp()}:$listeningPort/proxy/"

    /**
     * Returns true if [url] is already a proxy URL served by this server.
     * Prevents double-proxying when a URL passes through the detection pipeline twice.
     */
    fun isProxyUrl(url: String): Boolean {
        if (!url.startsWith("http://")) return false
        if (!url.contains("/proxy/")) return false
        val port = listeningPort
        return port > 0 && url.contains(":$port/")
    }

    fun stopServer() {
        if (isAlive) stop()
    }

    // ── NanoHTTPD serve ──────────────────────────────────────────────────────

    override fun serve(session: IHTTPSession): Response {
        // Parse token from /proxy/{token}/ or /proxy/{token}
        val token = session.uri.removePrefix("/proxy/").trimEnd('/')
        if (token.isBlank()) {
            return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Not found")
        }

        val entry = registry[token]
            ?: return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Token not found")

        // ── Build OkHttp request ─────────────────────────────────────────────
        val requestBuilder = Request.Builder().url(entry.sourceUrl)

        // Forward ALL captured browser headers (Cookie, Referer, User-Agent, etc.)
        entry.headers.forEach { (name, value) ->
            requestBuilder.header(name, value)
        }

        // Forward Range header from cast device so upstream supports seeking
        session.headers["range"]?.let { range ->
            requestBuilder.header("Range", range)
        }

        val okRequest = requestBuilder.build()

        val upstreamResponse = try {
            okHttpClient.newCall(okRequest).execute()
        } catch (e: Exception) {
            return newFixedLengthResponse(
                Response.Status.INTERNAL_ERROR, MIME_PLAINTEXT,
                "Upstream fetch failed: ${e.message}"
            )
        }

        // Non-2xx and non-206 → propagate error
        val code = upstreamResponse.code
        if (code !in 200..299 && code != 206) {
            upstreamResponse.close()
            return newFixedLengthResponse(
                Response.Status.lookup(code) ?: Response.Status.INTERNAL_ERROR,
                MIME_PLAINTEXT, "Upstream returned $code"
            )
        }

        val contentType = upstreamResponse.header("Content-Type")
        val mimeType = entry.mimeType ?: contentType ?: "application/octet-stream"

        val body = upstreamResponse.body
            ?: return newFixedLengthResponse(
                Response.Status.INTERNAL_ERROR, MIME_PLAINTEXT, "Empty upstream body"
            )

        // ── HLS manifest rewriting ───────────────────────────────────────────
        // HLS manifests are small (<100KB) — safe to buffer entirely.
        // Segment responses (1-10MB each) must stream through — handled below.
        if (isHlsContent(contentType, entry.sourceUrl)) {
            val manifestBody = body.string()
            val rewritten = rewriteHlsManifest(manifestBody, entry.sourceUrl, entry.headers)
            val hlsResp = newFixedLengthResponse(
                Response.Status.OK,
                "application/vnd.apple.mpegurl",
                rewritten
            )
            hlsResp.addHeader("Access-Control-Allow-Origin", "*")
            hlsResp.addHeader("Accept-Ranges", "bytes")
            hlsResp.addHeader("Access-Control-Allow-Headers", "Range")
            return hlsResp
        }

        // ── Build NanoHTTPD response ─────────────────────────────────────────
        val resp = if (code == 206) {
            // HTTP 206 Partial Content — forward the range response for DLNA seek
            val r = newChunkedResponse(Response.Status.PARTIAL_CONTENT, mimeType, body.byteStream())
            upstreamResponse.header("Content-Range")?.let { r.addHeader("Content-Range", it) }
            upstreamResponse.header("Content-Length")?.let { r.addHeader("Content-Length", it) }
            r
        } else {
            val contentLength = body.contentLength()
            if (contentLength > 0) {
                newFixedLengthResponse(Response.Status.OK, mimeType, body.byteStream(), contentLength)
            } else {
                newChunkedResponse(Response.Status.OK, mimeType, body.byteStream())
            }
        }

        // CORS headers — required by Cast receiver WebApps and DLNA clients
        resp.addHeader("Access-Control-Allow-Origin", "*")
        resp.addHeader("Accept-Ranges", "bytes")
        resp.addHeader("Access-Control-Allow-Headers", "Range")

        return resp
    }

    // ── HLS manifest rewriting ───────────────────────────────────────────────

    /**
     * Returns true if the response is an HLS manifest.
     *
     * Checks Content-Type for "mpegurl" variants (application/vnd.apple.mpegurl,
     * audio/mpegurl, application/x-mpegurl) OR if the URL path ends with ".m3u8".
     * Mirrors WVC's HlsPlaylistParser + BaseProxyServlet key detection pattern.
     */
    private fun isHlsContent(contentType: String?, url: String): Boolean {
        if (contentType != null && contentType.lowercase().contains("mpegurl")) return true
        val pathWithoutQuery = url.substringBefore("?").lowercase()
        return pathWithoutQuery.endsWith(".m3u8")
    }

    /**
     * Rewrites all segment and key URLs in an HLS manifest to proxy URLs.
     *
     * For each line:
     * - `#EXT-X-KEY` with `URI="..."` → resolve key URL, register it, rewrite URI
     * - `#EXT-X-MAP` with `URI="..."` → resolve init segment URL, register, rewrite URI
     * - Non-comment, non-blank lines → segment URLs → resolve, register, replace
     * - All other lines pass through unchanged
     *
     * Relative URLs are resolved against [sourceUrl] (the manifest's own URL)
     * so that segment paths like `seg001.ts` or `../segments/seg001.ts` work correctly.
     *
     * This mirrors WVC's HlsPlaylistParser (C1415Nb0) behavior — every resource
     * referenced by the manifest goes through the proxy with the same auth headers,
     * so AES-128 key fetches and MPEG-TS segments all carry Cookie/Referer correctly.
     */
    private fun rewriteHlsManifest(
        manifestBody: String,
        sourceUrl: String,
        headers: Map<String, String>
    ): String {
        val lines = manifestBody.lines()
        val output = StringBuilder()

        for (line in lines) {
            when {
                // EXT-X-KEY: rewrite URI="..." for AES-128 key fetches
                line.startsWith("#EXT-X-KEY") && line.contains("URI=\"") -> {
                    output.appendLine(rewriteTagUri(line, sourceUrl, headers))
                }

                // EXT-X-MAP: rewrite URI="..." for MP4 init segments (fMP4 HLS)
                line.startsWith("#EXT-X-MAP") && line.contains("URI=\"") -> {
                    output.appendLine(rewriteTagUri(line, sourceUrl, headers))
                }

                // Segment line: not a comment, not blank → resolve & register
                !line.startsWith("#") && line.isNotBlank() -> {
                    val resolvedSegUrl = try {
                        URI(sourceUrl).resolve(line.trim()).toString()
                    } catch (_: Exception) {
                        line.trim() // fall back to original if resolution fails
                    }
                    val proxySegUrl = register(resolvedSegUrl, headers)
                    output.appendLine(proxySegUrl)
                }

                // All other lines (EXT tags, comments, blank) pass through unchanged
                else -> output.appendLine(line)
            }
        }

        // Remove trailing newline added by the last appendLine
        return output.toString().trimEnd('\n')
    }

    /**
     * Rewrites the `URI="..."` value inside an HLS tag line (EXT-X-KEY or EXT-X-MAP).
     * Resolves the URI against [sourceUrl], registers it as a proxy entry, and
     * substitutes the original URI value with the new proxy URL.
     */
    private fun rewriteTagUri(
        line: String,
        sourceUrl: String,
        headers: Map<String, String>
    ): String {
        val uriStart = line.indexOf("URI=\"") + 5
        val uriEnd = line.indexOf("\"", uriStart)
        if (uriStart < 5 || uriEnd < 0) return line

        val originalUri = line.substring(uriStart, uriEnd)
        val resolvedUri = try {
            URI(sourceUrl).resolve(originalUri).toString()
        } catch (_: Exception) {
            originalUri
        }
        val proxyUri = register(resolvedUri, headers)
        return line.substring(0, uriStart) + proxyUri + line.substring(uriEnd)
    }

    // ── Internals ────────────────────────────────────────────────────────────

    /**
     * Resolves the device's WiFi IP address.
     *
     * Uses modern ConnectivityManager API first (API 21+), falls back to
     * deprecated WifiManager for older devices or edge cases.
     * Returns loopback (127.0.0.1) only if WiFi is completely unavailable —
     * cast devices on the same LAN won't reach loopback, which surfaces the
     * problem immediately rather than silently failing.
     */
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
}
