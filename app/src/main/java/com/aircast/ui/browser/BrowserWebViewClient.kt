package com.aircast.ui.browser

import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import java.util.concurrent.ConcurrentHashMap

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

    override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
        onLoadingStarted()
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
        // Always return null — let WebView handle the request normally.
        // Returning non-null for video would swallow the request and break playback.
        return null
    }

    private fun isVideoUrl(url: String): Boolean {
        val clean = url.substringBefore("?").lowercase()
        return VIDEO_EXTENSIONS.any { clean.endsWith(it) }
    }

    companion object {
        private val VIDEO_EXTENSIONS = listOf(
            ".mp4", ".m3u8", ".webm", ".mpd", ".ts", ".mkv", ".mov", ".m4v", ".avi", ".flv"
        )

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
