package com.aircast.ui.browser

import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * WebViewClient wired to BrowserViewModel callbacks.
 *
 * Threading note: shouldInterceptRequest runs on a background thread.
 * All calls to onVideoDetected are posted to the main thread via Handler.
 *
 * Blob URL limitation: shouldInterceptRequest never sees blob: URLs —
 * they are internal to the WebView process. Documented known limitation.
 *
 * Header caching: Every request's headers (including Cookie) are stored in
 * headerCache so MediaProxyServer can replay them when fetching upstream.
 * This is the 1DM/WVC urlHeadersCache pattern — browser auth is captured
 * transparently without any user action.
 */
open class BrowserWebViewClient(
    private val onLoadingStarted: () -> Unit,
    private val onLoadingFinished: () -> Unit,
    private val onPageChanged: (url: String, title: String, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    private val onVideoDetected: (url: String) -> Unit
) : WebViewClient() {

    private val mainHandler = Handler(Looper.getMainLooper())

    /** Updated on every page start. Used by shouldInterceptRequest for first-party checks. */
    @Volatile var currentPageHost: String? = null

    /** Set by BrowserScreen via LaunchedEffect when uiState.currentCustomUserAgent changes. */
    @Volatile var customUserAgent: String? = null

    /** Captured from WebView on first page start; used as fallback when customUserAgent is null. */
    @Volatile private var originalUserAgent: String? = null

    override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
        onLoadingStarted()
        currentPageHost = url?.let { android.net.Uri.parse(it).host?.lowercase() }
        // Capture the WebView's default UA once, then apply custom UA if set
        if (originalUserAgent == null && view != null) {
            originalUserAgent = view.settings.userAgentString
        }
        view?.settings?.userAgentString = customUserAgent ?: (originalUserAgent ?: return)
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        onLoadingFinished()
        val resolvedUrl = url ?: return
        val title = view?.title ?: resolvedUrl
        onPageChanged(resolvedUrl, title, view?.canGoBack() ?: false, view?.canGoForward() ?: false)
    }

    override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
        // Fires on SPA pushState navigations that don't trigger onPageFinished
        if (!isReload) {
            val resolvedUrl = url ?: return
            val title = view?.title ?: resolvedUrl
            onPageChanged(resolvedUrl, title, view?.canGoBack() ?: false, view?.canGoForward() ?: false)
        }
    }

    override fun shouldInterceptRequest(
        view: WebView,
        request: WebResourceRequest
    ): WebResourceResponse? {
        val url = request.url.toString()

        // ── Header + Cookie caching (runs BEFORE video check) ─────────────
        // Cache headers for EVERY request so MediaProxyServer can replay them
        // upstream. This captures Auth, Referer, User-Agent, and Cookie headers
        // that sites require for DRM-free streams. Thread-safe: ConcurrentHashMap.
        val headers = mutableMapOf<String, String>()
        headers.putAll(request.requestHeaders)
        CookieManager.getInstance().getCookie(url)?.let { cookie ->
            headers["Cookie"] = cookie
        }
        headerCache[url] = headers
        // LRU eviction: keep at most MAX_CACHE_SIZE entries
        if (headerCache.size > MAX_CACHE_SIZE) {
            headerCache.keys.iterator().let { it.next(); it.remove() }
        }

        // ── Video detection ────────────────────────────────────────────────
        // Only check URLs that look like video — avoids posting to main thread on every request
        if (isVideoUrl(url)) {
            mainHandler.post { onVideoDetected(url) }
        }

        // ── Content-Type HEAD check (DETECT-02) ───────────────────────────
        // For URLs that don't match video extensions, do a lightweight HEAD
        // request to check Content-Type. Catches extensionless CDN video URLs.
        // Runs on shouldInterceptRequest's background thread — no main thread work.
        if (!isVideoUrl(url) && shouldHeadCheck(url) && headCheckedUrls.add(url)) {
            try {
                val headRequest = Request.Builder()
                    .url(url)
                    .head()
                    .build()
                headClient.newCall(headRequest).execute().use { response ->
                    val contentType = response.header("Content-Type") ?: ""
                    if (isVideoMime(contentType, url)) {
                        mainHandler.post { onVideoDetected(url) }
                    }
                }
            } catch (_: Exception) {
                // HEAD failed — not a problem, just skip this URL
            }
        }

        // Always return null — let WebView handle the request normally.
        // Returning non-null for video would swallow the request and break playback.
        return null
    }

    private fun isVideoUrl(url: String): Boolean {
        val clean = url.substringBefore("?").lowercase()
        return VIDEO_EXTENSIONS.any { clean.endsWith(it) }
    }

    private fun shouldHeadCheck(url: String): Boolean {
        val lower = url.lowercase()
        return SKIP_HEAD_PATTERNS.none { lower.contains(it) }
    }

    private fun isVideoMime(contentType: String, url: String = ""): Boolean {
        val lower = contentType.lowercase()
        if (lower.contains("application/octet-stream")) {
            // octet-stream is ambiguous — only treat as video if URL doesn't look like a known non-video file
            val cleanUrl = url.substringBefore("?").lowercase()
            val nonVideoOctet = listOf(".json", ".wasm", ".bin", ".dat", ".zip", ".gz", ".br", ".js", ".css")
            return nonVideoOctet.none { cleanUrl.endsWith(it) }
        }
        return VIDEO_MIME_PREFIXES.any { lower.contains(it) }
    }

    companion object {
        private val VIDEO_EXTENSIONS = listOf(
            ".mp4", ".m3u8", ".webm", ".mpd", ".ts", ".mkv", ".mov", ".m4v", ".avi", ".flv"
        )

        // Video MIME types that trigger detection (matches video_detector.js isVideoMime)
        private val VIDEO_MIME_PREFIXES = listOf(
            "video/",
            "application/x-mpegurl",
            "application/vnd.apple.mpegurl",
            "application/dash+xml",
            "application/octet-stream" // CDNs often serve video as octet-stream
        )

        // URL patterns to SKIP Content-Type checking (never videos)
        private val SKIP_HEAD_PATTERNS = listOf(
            ".js", ".css", ".png", ".jpg", ".jpeg", ".gif", ".svg", ".ico",
            ".woff", ".woff2", ".ttf", ".eot", ".json", ".xml",
            "google-analytics.com", "googletagmanager.com", "facebook.net",
            "doubleclick.net", "googlesyndication.com", "/api/", "/graphql"
        )

        // Lightweight OkHttp client for HEAD requests — 3s timeout, no redirects
        private val headClient = OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(3, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

        // Track URLs already HEAD-checked to avoid re-checking
        private val headCheckedUrls: MutableSet<String> = Collections.newSetFromMap(
            ConcurrentHashMap<String, Boolean>()
        )

        /** Clear HEAD-checked URL cache — call on page navigation */
        fun clearHeadCache() {
            headCheckedUrls.clear()
        }

        const val MAX_CACHE_SIZE = 500

        /**
         * Shared header cache across all BrowserWebViewClient instances.
         * Keyed by full URL → map of request headers including Cookie.
         * Populated by shouldInterceptRequest on every WebView request.
         */
        val headerCache = ConcurrentHashMap<String, Map<String, String>>()

        /**
         * Returns cached headers for [url].
         *
         * Lookup strategy:
         * 1. Exact URL match — most precise.
         * 2. Domain-level fallback — any cached URL sharing the same scheme+host.
         *    Cookies are domain-wide so this is safe and avoids misses on
         *    query-string variations of the same video URL.
         *
         * Returns empty map if nothing is cached for this URL or domain.
         */
        fun getCachedHeaders(url: String): Map<String, String> {
            // 1. Exact match
            headerCache[url]?.let { return it }

            // 2. Domain fallback — extract scheme+host and find any matching entry
            val schemeHost = runCatching {
                val parsed = java.net.URL(url)
                "${parsed.protocol}://${parsed.host}"
            }.getOrNull() ?: return emptyMap()

            return headerCache.entries
                .firstOrNull { it.key.startsWith(schemeHost) }
                ?.value
                ?: emptyMap()
        }
    }
}
