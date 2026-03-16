package com.aircast.ui.browser

import android.graphics.Bitmap
import android.net.Uri
import android.webkit.DownloadListener
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.aircast.app.R
import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Badge
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.aircast.billing.SubscriptionTier
import com.aircast.ui.cast.CastViewModel

// Chrome Android UA — sites serve mobile layout but treat us as a real browser, not a WebView
private const val CHROME_MOBILE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6778.39 Mobile Safari/537.36"

/** Ad/tracker domains to block — keeps pages fast and saves RAM */
private val AD_DOMAINS = setOf(
    "doubleclick.net", "googlesyndication.com", "googleadservices.com",
    "google-analytics.com", "googletagmanager.com", "facebook.net",
    "facebook.com/tr", "adservice.google.com", "pagead2.googlesyndication.com",
    "ads.yahoo.com", "amazon-adsystem.com", "adnxs.com", "adsrvr.org",
    "bidswitch.net", "casalemedia.com", "criteo.com", "demdex.net",
    "moatads.com", "outbrain.com", "pubmatic.com", "rubiconproject.com",
    "scorecardresearch.com", "taboola.com", "turn.com", "quantserve.com",
    "popads.net", "popcash.net", "propellerads.com", "pushcrew.com",
    "betrad.com", "bluekai.com", "exoclick.com", "juicyads.com",
    "revcontent.com", "revjet.com", "serving-sys.com", "smartadserver.com",
    "smaato.net", "tapad.com", "zedo.com"
)

private fun isAdUrl(url: String): Boolean {
    val host = Uri.parse(url).host?.lowercase() ?: return false
    return AD_DOMAINS.any { host == it || host.endsWith(".$it") }
}

private val EMPTY_RESPONSE = WebResourceResponse("text/plain", "utf-8", "".byteInputStream())

/** Turn raw video URLs into human-readable labels for the picker sheet */
private fun labelVideoUrl(url: String): Pair<String, String> {
    val clean = url.substringBefore("?").substringBefore("#").lowercase()
    val filename = clean.substringAfterLast('/')

    // Detect quality from URL path/params
    val qualityRegex = Regex("(\\d{3,4})p|_(\\d{3,4})_|-(\\d{3,4})-|/(\\d{3,4})/", RegexOption.IGNORE_CASE)
    val qualityMatch = qualityRegex.find(url)
    val quality = qualityMatch?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.let { "${it}p" }

    // Detect format
    val format = when {
        clean.endsWith(".m3u8") || url.contains("m3u8", ignoreCase = true) -> "HLS"
        clean.endsWith(".mpd") || url.contains("dash", ignoreCase = true) -> "DASH"
        clean.endsWith(".mp4") -> "MP4"
        clean.endsWith(".webm") -> "WebM"
        clean.endsWith(".mkv") -> "MKV"
        else -> "Video"
    }

    // Detect if it's a master/adaptive playlist
    val isAdaptive = filename.contains("master") || filename.contains("playlist") ||
        filename.contains("manifest") || url.contains("master", ignoreCase = true)

    // Build label
    val label = when {
        isAdaptive && format == "HLS" -> "Auto Quality (Adaptive HLS)"
        isAdaptive && format == "DASH" -> "Auto Quality (Adaptive DASH)"
        isAdaptive -> "Auto Quality (Adaptive)"
        quality != null -> "$quality $format"
        format == "HLS" -> "Stream (HLS)"
        format == "DASH" -> "Stream (DASH)"
        else -> "$format Stream"
    }

    // Build subtitle — show domain + short path hint
    val host = Uri.parse(url).host ?: ""
    val shortHost = host.removePrefix("www.")
    val subtitle = if (quality != null) "$shortHost · $format" else shortHost

    return label to subtitle
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    tier: SubscriptionTier = SubscriptionTier.FREE,
    navController: NavController? = null,
    castViewModel: CastViewModel = hiltViewModel(),
    viewModel: BrowserViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle(initialValue = emptyList())
    val castAvailable = castViewModel.castAvailable

    var urlFieldValue by remember { mutableStateOf(TextFieldValue("")) }
    var isFocused by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.currentUrl) {
        if (!isFocused) {
            urlFieldValue = TextFieldValue(uiState.currentUrl)
        }
    }

    var webViewRef: WebView? = null

    val onPageChanged by rememberUpdatedState { url: String, title: String, back: Boolean, fwd: Boolean ->
        viewModel.onPageChanged(url, title, back, fwd)
    }
    val onLoadingChanged by rememberUpdatedState { loading: Boolean ->
        viewModel.onLoadingChanged(loading)
    }
    val onVideoDetected by rememberUpdatedState { url: String ->
        viewModel.onVideoDetected(url)
    }

    var showVideoPickerSheet by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {

            // ---- Compact toolbar: URL bar + icons ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Back/Forward inline
                IconButton(
                    onClick = { webViewRef?.goBack() },
                    enabled = uiState.canGoBack,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        modifier = Modifier.size(20.dp),
                        tint = if (uiState.canGoBack) MaterialTheme.colorScheme.onSurface
                               else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    )
                }
                IconButton(
                    onClick = { webViewRef?.goForward() },
                    enabled = uiState.canGoForward,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Forward",
                        modifier = Modifier.size(20.dp),
                        tint = if (uiState.canGoForward) MaterialTheme.colorScheme.onSurface
                               else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    )
                }

                OutlinedTextField(
                    value = urlFieldValue,
                    onValueChange = { urlFieldValue = it },
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { focusState ->
                            isFocused = focusState.isFocused
                            if (focusState.isFocused) {
                                urlFieldValue = TextFieldValue(uiState.currentUrl)
                            }
                        },
                    placeholder = { Text("Search or enter URL") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall,
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                        onDone = {
                            val url = BrowserViewModel.normalizeUrl(urlFieldValue.text)
                            webViewRef?.loadUrl(url)
                            isFocused = false
                        }
                    ),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        imeAction = androidx.compose.ui.text.input.ImeAction.Done
                    )
                )

                // Refresh/Stop
                IconButton(
                    onClick = {
                        if (uiState.isLoading) webViewRef?.stopLoading()
                        else webViewRef?.reload()
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (uiState.isLoading) Icons.Filled.Close else Icons.Filled.Refresh,
                        contentDescription = if (uiState.isLoading) "Stop" else "Refresh",
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Bookmark
                val isBookmarked = bookmarks.any { it.url == uiState.currentUrl }
                IconButton(
                    onClick = {
                        if (isBookmarked) viewModel.showBookmarks()
                        else viewModel.bookmarkCurrentPage()
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                        contentDescription = "Bookmark",
                        modifier = Modifier.size(20.dp),
                        tint = if (isBookmarked) MaterialTheme.colorScheme.primary
                               else MaterialTheme.colorScheme.onSurface
                    )
                }

                // Cast
                if (castAvailable && navController != null) {
                    IconButton(
                        onClick = {
                            navController.navigate(com.aircast.ui.navigation.DevicesRoute) {
                                popUpTo(com.aircast.ui.navigation.BrowserRoute) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cast,
                            contentDescription = "Devices",
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // ---- Loading progress ----
            AnimatedVisibility(visible = uiState.isLoading) {
                Column {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    AnimatedVisibility(visible = uiState.slowLoadWarning) {
                        Text(
                            text = "Slow connection — page is taking longer than usual",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f))
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // ---- WebView ----
            AndroidView(
                factory = { context ->
                    WebView(context).apply {
                        // --- Core settings ---
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.allowContentAccess = true
                        settings.cacheMode = android.webkit.WebSettings.LOAD_DEFAULT

                        // --- Chrome Mobile UA (real browser, mobile layout) ---
                        settings.userAgentString = CHROME_MOBILE_USER_AGENT

                        // --- Media & popups ---
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.javaScriptCanOpenWindowsAutomatically = true
                        settings.setSupportMultipleWindows(false)
                        settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW

                        // --- Cookies ---
                        android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                        // Load JS injection script
                        val jsScript = context.resources.openRawResource(R.raw.video_detector).use {
                            it.bufferedReader().readText()
                        }

                        val supportsDocumentStart =
                            WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)

                        // --- WebViewClient with ad blocking ---
                        webViewClient = object : BrowserWebViewClient(
                            onLoadingStarted = { onLoadingChanged(true) },
                            onLoadingFinished = { onLoadingChanged(false) },
                            onPageChanged = { url, title, canBack, canFwd ->
                                onPageChanged(url, title, canBack, canFwd)
                            },
                            onVideoDetected = { url -> onVideoDetected(url) }
                        ) {
                            override fun shouldInterceptRequest(
                                view: WebView,
                                request: WebResourceRequest
                            ): WebResourceResponse? {
                                val url = request.url.toString()
                                // Block ad/tracker domains
                                if (isAdUrl(url)) return EMPTY_RESPONSE
                                // Parent handles video detection
                                return super.shouldInterceptRequest(view, request)
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                // Inject video detector on all WebView versions
                                if (!supportsDocumentStart) {
                                    view?.evaluateJavascript(jsScript, null)
                                }
                            }

                            // SSL errors: only bypass for local network (DLNA/casting)
                            // Public sites with bad SSL are cancelled (Play Store policy)
                            override fun onReceivedSslError(
                                view: WebView?,
                                handler: android.webkit.SslErrorHandler?,
                                error: android.net.http.SslError?
                            ) {
                                val host = error?.url?.let { Uri.parse(it).host } ?: ""
                                if (host.startsWith("192.168.") || host.startsWith("10.") || host.startsWith("172.")) {
                                    handler?.proceed()
                                } else {
                                    handler?.cancel()
                                }
                            }

                            // Catch new window requests (popups) and load in same WebView
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val url = request?.url?.toString() ?: return false
                                // Block known popup/ad redirect patterns
                                if (isAdUrl(url)) return true
                                // Load everything else in same WebView
                                return false
                            }
                        }

                        // Document start JS injection (before page JS runs)
                        if (supportsDocumentStart) {
                            WebViewCompat.addDocumentStartJavaScript(this, jsScript, setOf("*"))
                        }

                        // JS->Kotlin bridge for video detection
                        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
                            WebViewCompat.addWebMessageListener(
                                this, "AirCastBridge", setOf("*")
                            ) { _, message, _, _, _ ->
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

                        // --- WebChromeClient: title updates + popup window handling ---
                        webChromeClient = object : WebChromeClient() {
                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                val url = view?.url ?: return
                                onPageChanged(url, title ?: url, view.canGoBack(), view.canGoForward())
                            }

                            // Catch window.open() popups — load in same WebView
                            override fun onCreateWindow(
                                view: WebView?, isDialog: Boolean, isUserGesture: Boolean,
                                resultMsg: android.os.Message?
                            ): Boolean {
                                val transport = resultMsg?.obj as? WebView.WebViewTransport
                                transport?.webView = view
                                resultMsg?.sendToTarget()
                                return true
                            }
                        }

                        // --- Download listener: catch download URLs and offer to cast ---
                        setDownloadListener(DownloadListener { url, _, _, mimetype, _ ->
                            if (mimetype?.startsWith("video/") == true ||
                                mimetype?.contains("mpegurl") == true ||
                                mimetype?.contains("dash") == true ||
                                url.substringBefore("?").lowercase().let { clean ->
                                    clean.endsWith(".mp4") || clean.endsWith(".m3u8") ||
                                    clean.endsWith(".mkv") || clean.endsWith(".webm") ||
                                    clean.endsWith(".mpd")
                                }
                            ) {
                                onVideoDetected(url)
                            }
                        })

                        webViewRef = this
                        loadUrl("https://www.google.com")
                    }
                },
                update = { webView -> webViewRef = webView },
                modifier = Modifier.weight(1f)
            )

            DisposableEffect(Unit) {
                onDispose {
                    webViewRef?.destroy()
                    webViewRef = null
                }
            }
        }

        // Floating Cast FAB
        AnimatedVisibility(
            visible = uiState.detectedVideoUrls.isNotEmpty(),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
        ) {
            Box {
                FloatingActionButton(
                    onClick = {
                        if (uiState.detectedVideoUrls.size == 1) {
                            val videoUrl = uiState.detectedVideoUrls.first()
                            val title = uiState.currentTitle.ifBlank { videoUrl }
                            castViewModel.castUrl(videoUrl, title, uiState.currentTitle)
                            navController?.navigate(com.aircast.ui.navigation.CastControlRoute)
                        } else {
                            showVideoPickerSheet = true
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(Icons.Default.Cast, contentDescription = "Cast detected video")
                }
                if (uiState.detectedVideoUrls.size > 1) {
                    Badge(modifier = Modifier.align(Alignment.TopEnd)) {
                        Text("${uiState.detectedVideoUrls.size}")
                    }
                }
            }
        }
    }

    // Video picker bottom sheet — smart labels for video URLs
    if (showVideoPickerSheet) {
        ModalBottomSheet(
            onDismissRequest = { showVideoPickerSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Text(
                text = "Cast Video",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            Text(
                text = "Tip: \"Auto Quality\" adapts to your internet speed",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
            )
            // Sort: adaptive/master first, then by quality (highest first), then others
            val sortedUrls = remember(uiState.detectedVideoUrls) {
                uiState.detectedVideoUrls.sortedWith(compareBy<String> { url ->
                    val fn = url.substringBefore("?").lowercase()
                    when {
                        fn.contains("master") || fn.contains("playlist") || fn.contains("manifest") -> 0
                        Regex("\\d{3,4}p|_\\d{3,4}_").containsMatchIn(url) -> 1
                        else -> 2
                    }
                }.thenByDescending { url ->
                    Regex("(\\d{3,4})").find(url.substringAfterLast('/'))?.groupValues?.get(1)?.toIntOrNull() ?: 0
                })
            }
            LazyColumn(
                modifier = Modifier.fillMaxWidth().navigationBarsPadding()
            ) {
                items(sortedUrls) { videoUrl ->
                    val (label, subtitle) = remember(videoUrl) { labelVideoUrl(videoUrl) }
                    val isAdaptive = label.startsWith("Auto")
                    ListItem(
                        headlineContent = {
                            Text(
                                text = label,
                                maxLines = 1,
                                color = if (isAdaptive) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface
                            )
                        },
                        supportingContent = {
                            Text(
                                text = subtitle, maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            )
                        },
                        trailingContent = {
                            if (isAdaptive) {
                                Text(
                                    "Recommended",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        modifier = Modifier.clickable {
                            showVideoPickerSheet = false
                            castViewModel.castUrl(videoUrl, uiState.currentTitle.ifBlank { label }, uiState.currentTitle)
                            navController?.navigate(com.aircast.ui.navigation.CastControlRoute)
                        }
                    )
                }
            }
        }
    }

    // Bookmarks bottom sheet
    if (uiState.showBookmarksSheet) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.hideBookmarks() },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Text(
                text = "Bookmarks",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            LazyColumn(
                modifier = Modifier.fillMaxWidth().navigationBarsPadding()
            ) {
                items(bookmarks, key = { it.url }) { bookmark ->
                    ListItem(
                        headlineContent = {
                            Text(bookmark.title, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        },
                        supportingContent = {
                            Text(
                                bookmark.url, maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        },
                        leadingContent = {
                            if (bookmark.faviconUrl != null) {
                                AsyncImage(model = bookmark.faviconUrl, contentDescription = null, modifier = Modifier.size(24.dp))
                            }
                        },
                        modifier = Modifier.clickable {
                            viewModel.hideBookmarks()
                            webViewRef?.loadUrl(bookmark.url)
                        }
                    )
                }
                if (bookmarks.isEmpty()) {
                    item {
                        Text(
                            "No bookmarks yet",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
        }
    }
}
