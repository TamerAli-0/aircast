package com.aircast.ui.browser

import android.os.Handler
import android.os.Looper
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient

/**
 * WebViewClient wired to BrowserViewModel callbacks.
 *
 * Threading note: shouldInterceptRequest runs on a background thread.
 * All calls to onVideoDetected are posted to the main thread via Handler.
 *
 * Blob URL limitation: shouldInterceptRequest never sees blob: URLs —
 * they are internal to the WebView process. Documented known limitation.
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
    }
}
