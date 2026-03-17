package com.aircast.proxy

import android.content.Context
import android.net.wifi.WifiManager
import com.aircast.ui.browser.BrowserWebViewClient
import dagger.hilt.android.qualifiers.ApplicationContext
import fi.iki.elonen.NanoHTTPD
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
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
    @ApplicationContext private val context: Context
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
        mergedHeaders.putAll(BrowserWebViewClient.getCachedHeaders(sourceUrl))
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

        val mimeType = entry.mimeType
            ?: upstreamResponse.header("Content-Type")
            ?: "application/octet-stream"

        val body = upstreamResponse.body
            ?: return newFixedLengthResponse(
                Response.Status.INTERNAL_ERROR, MIME_PLAINTEXT, "Empty upstream body"
            )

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
