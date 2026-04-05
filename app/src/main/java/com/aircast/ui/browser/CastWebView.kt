package com.aircast.ui.browser

import android.net.Uri
import android.webkit.DownloadListener
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.aircast.adblock.AdBlockEngine
import com.aircast.app.R
import com.aircast.data.headers.HeaderStore

internal const val CHROME_MOBILE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6778.39 Mobile Safari/537.36"

internal val EMPTY_RESPONSE = WebResourceResponse("text/plain", "utf-8", "".byteInputStream())

@Composable
internal fun CastWebView(
    userAgent: String,
    headerStore: HeaderStore,
    onWebViewCreated: (WebView) -> Unit,
    onWebViewClientCreated: (BrowserWebViewClient) -> Unit = {},
    onPageChanged: (String, String, Boolean, Boolean) -> Unit,
    onLoadingChanged: (Boolean) -> Unit,
    onVideoDetected: (String) -> Unit,
    adBlockEnabled: Boolean,
    desktopMode: Boolean = false,
    jsEnabled: Boolean = true,
    mseDisable: Boolean = true,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                // Mali GPU BAD_ALLOC: WebView + Compose cannot share GPU on this chipset.
                // WebView must use SOFTWARE. Performance optimized by renderer priority +
                // offscreen pre-raster to reduce re-draws.
                setLayerType(android.view.View.LAYER_TYPE_SOFTWARE, null)
                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, true)
                settings.offscreenPreRaster = true
                settings.javaScriptEnabled = jsEnabled
                settings.domStorageEnabled = true
                settings.databaseEnabled = true
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                settings.allowContentAccess = true
                settings.cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
                settings.userAgentString = userAgent
                settings.mediaPlaybackRequiresUserGesture = false
                settings.javaScriptCanOpenWindowsAutomatically = true
                settings.setSupportMultipleWindows(false)
                settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                val jsScript = ctx.resources.openRawResource(R.raw.video_detector).use {
                    it.bufferedReader().readText()
                }
                val supportsDocumentStart =
                    WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)

                val client = object : BrowserWebViewClient(
                    onLoadingStarted = { onLoadingChanged(true) },
                    onLoadingFinished = { onLoadingChanged(false) },
                    onPageChanged = { url, title, canBack, canFwd -> onPageChanged(url, title, canBack, canFwd) },
                    onVideoDetected = { url -> onVideoDetected(url) },
                    headerStore = headerStore
                ) {
                    override fun shouldInterceptRequest(
                        view: WebView, request: WebResourceRequest
                    ): WebResourceResponse? {
                        if (adBlockEnabled && AdBlockEngine.shouldBlock(request.url.toString(), currentPageHost)) {
                            return EMPTY_RESPONSE
                        }
                        return super.shouldInterceptRequest(view, request)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        if (!supportsDocumentStart) view?.evaluateJavascript(jsScript, null)
                        // ADBLK-02: Inject cosmetic CSS to hide ad DOM elements
                        if (adBlockEnabled && view != null && url != null) {
                            val host = Uri.parse(url).host ?: ""
                            val rules = AdBlockEngine.getCosmeticRules(host)
                            if (rules.isNotEmpty()) {
                                val css = rules.joinToString(" ") { "$it { display: none !important; }" }
                                val escapedCss = css.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
                                val js = """
                                    (function() {
                                        var s = document.getElementById('_aircast_adblock_style');
                                        if (!s) { s = document.createElement('style'); s.id = '_aircast_adblock_style'; document.head.appendChild(s); }
                                        s.textContent = "$escapedCss";
                                    })();
                                """.trimIndent()
                                view.evaluateJavascript(js, null)
                            }
                        }
                    }

                    override fun onReceivedSslError(
                        view: WebView?, handler: android.webkit.SslErrorHandler?,
                        error: android.net.http.SslError?
                    ) {
                        // Allow SSL errors only on local network devices
                        val host = error?.url?.let { Uri.parse(it).host } ?: ""
                        if (host.startsWith("192.168.") || host.startsWith("10.") || host.startsWith("172.")) {
                            handler?.proceed()
                        } else {
                            handler?.cancel()
                        }
                    }

                    override fun shouldOverrideUrlLoading(
                        view: WebView?, request: WebResourceRequest?
                    ): Boolean {
                        val url = request?.url?.toString() ?: return false
                        // Block ad-triggered navigations. ADBLK-03: only block non-gesture redirects.
                        // hasGesture() is true when user tapped a real link — never block those.
                        val isGesture = request?.hasGesture() ?: false
                        if (!isGesture && adBlockEnabled && AdBlockEngine.shouldBlock(url, currentPageHost)) return true
                        return false
                    }
                }
                webViewClient = client
                onWebViewClientCreated(client)

                if (supportsDocumentStart) {
                    WebViewCompat.addDocumentStartJavaScript(this, jsScript, setOf("*"))
                }

                if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
                    WebViewCompat.addWebMessageListener(this, "AirCastBridge", setOf("*")) { _, message, _, _, _ ->
                        message.data?.let { url -> onVideoDetected(url) }
                    }
                } else {
                    addJavascriptInterface(
                        object : Any() {
                            @android.webkit.JavascriptInterface
                            fun postMessage(url: String) {
                                android.os.Handler(android.os.Looper.getMainLooper()).post {
                                    onVideoDetected(url)
                                }
                            }
                        },
                        "AirCastBridge"
                    )
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onReceivedTitle(view: WebView?, title: String?) {
                        val url = view?.url ?: return
                        onPageChanged(url, title ?: url, view.canGoBack(), view.canGoForward())
                    }
                    override fun onCreateWindow(
                        view: WebView?, isDialog: Boolean, isUserGesture: Boolean,
                        resultMsg: android.os.Message?
                    ): Boolean {
                        // Block popup windows from ad domains (ADBLK-03)
                        if (!isUserGesture && adBlockEnabled) return false
                        val transport = resultMsg?.obj as? WebView.WebViewTransport
                        transport?.webView = view
                        resultMsg?.sendToTarget()
                        return true
                    }
                }

                setDownloadListener(DownloadListener { url, _, _, mimetype, _ ->
                    val isMedia = mimetype?.startsWith("video/") == true ||
                        mimetype?.contains("mpegurl") == true ||
                        mimetype?.contains("dash") == true ||
                        url.substringBefore("?").lowercase().let { c ->
                            c.endsWith(".mp4") || c.endsWith(".m3u8") ||
                            c.endsWith(".mkv") || c.endsWith(".webm") || c.endsWith(".mpd")
                        }
                    if (isMedia) onVideoDetected(url)
                })

                onWebViewCreated(this)
                loadUrl("https://www.google.com")
            }
        },
        update = { webView ->
            onWebViewCreated(webView)
            // Live-update settings when changed in SettingsScreen
            webView.settings.javaScriptEnabled = jsEnabled
            webView.settings.useWideViewPort = desktopMode
            webView.settings.loadWithOverviewMode = !desktopMode
            if (desktopMode) {
                webView.settings.userAgentString = webView.settings.userAgentString
                    .replace("Mobile ", "")
            }
        },
        modifier = modifier
    )
}
