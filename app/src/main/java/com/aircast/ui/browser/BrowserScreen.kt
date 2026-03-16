package com.aircast.ui.browser

import android.net.Uri
import android.webkit.DownloadListener
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Badge
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.aircast.billing.SubscriptionTier
import com.aircast.data.discovery.DeviceDiscoveryRepository
import com.aircast.domain.model.CastDevice
import com.aircast.ui.cast.CastViewModel

// Chrome Android UA — sites serve mobile layout but treat us as a real browser
private const val CHROME_MOBILE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6778.39 Mobile Safari/537.36"

/** Ad/tracker domains to block */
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

/** Turn raw video URLs into human-readable labels */
private fun labelVideoUrl(url: String): Pair<String, String> {
    val clean = url.substringBefore("?").substringBefore("#").lowercase()
    val filename = clean.substringAfterLast('/')
    val qualityRegex = Regex("(\\d{3,4})p|_(\\d{3,4})_|-(\\d{3,4})-|/(\\d{3,4})/", RegexOption.IGNORE_CASE)
    val qualityMatch = qualityRegex.find(url)
    val quality = qualityMatch?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.let { "${it}p" }
    val format = when {
        clean.endsWith(".m3u8") || url.contains("m3u8", ignoreCase = true) -> "HLS"
        clean.endsWith(".mpd") || url.contains("dash", ignoreCase = true) -> "DASH"
        clean.endsWith(".mp4") -> "MP4"
        clean.endsWith(".webm") -> "WebM"
        clean.endsWith(".mkv") -> "MKV"
        else -> "Video"
    }
    val isAdaptive = filename.contains("master") || filename.contains("playlist") ||
        filename.contains("manifest") || url.contains("master", ignoreCase = true)
    val label = when {
        isAdaptive && format == "HLS" -> "Auto Quality (Adaptive HLS)"
        isAdaptive && format == "DASH" -> "Auto Quality (Adaptive DASH)"
        isAdaptive -> "Auto Quality (Adaptive)"
        quality != null -> "$quality $format"
        format == "HLS" -> "Stream (HLS)"
        format == "DASH" -> "Stream (DASH)"
        else -> "$format Stream"
    }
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
    val selectedDevice by castViewModel.selectedDevice.collectAsStateWithLifecycle()
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    var urlText by remember { mutableStateOf("") }
    var isFocused by remember { mutableStateOf(false) }

    // Sync URL bar with page URL only when not focused
    LaunchedEffect(uiState.currentUrl) {
        if (!isFocused) {
            urlText = uiState.currentUrl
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
    var showDevicePickerSheet by remember { mutableStateOf(false) }
    var showUrlOptionsSheet by remember { mutableStateOf(false) }

    // Intercept system back — go back in WebView history instead of exiting
    BackHandler(enabled = uiState.canGoBack) {
        webViewRef?.goBack()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {

            // ---- Compact toolbar ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Back/Forward
                IconButton(
                    onClick = { webViewRef?.goBack() },
                    enabled = uiState.canGoBack,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack, "Back",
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
                        Icons.AutoMirrored.Filled.ArrowForward, "Forward",
                        modifier = Modifier.size(20.dp),
                        tint = if (uiState.canGoForward) MaterialTheme.colorScheme.onSurface
                               else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    )
                }

                // URL bar — two modes: display (Text) and edit (TextField)
                val focusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
                val focusManager = androidx.compose.ui.platform.LocalFocusManager.current

                if (!isFocused) {
                    // DISPLAY MODE — shows current URL, tappable to enter edit mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                RoundedCornerShape(8.dp)
                            )
                            .clickable {
                                urlText = ""
                                isFocused = true
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = uiState.currentUrl.ifBlank { "Search or enter URL" },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (uiState.currentUrl.isBlank())
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    // EDIT MODE — empty field, ready to type/paste
                    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
                    LaunchedEffect(Unit) {
                        focusRequester.requestFocus()
                        keyboardController?.show()
                    }
                    OutlinedTextField(
                        value = urlText,
                        onValueChange = { urlText = it },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester)
                            .onFocusChanged { state ->
                                if (!state.isFocused) {
                                    isFocused = false
                                    if (urlText.isBlank()) urlText = uiState.currentUrl
                                }
                            },
                        placeholder = { Text("Search or paste URL", maxLines = 1) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall,
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                            onDone = {
                                val url = BrowserViewModel.normalizeUrl(urlText)
                                webViewRef?.loadUrl(url)
                                isFocused = false
                                focusManager.clearFocus()
                            }
                        ),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            imeAction = androidx.compose.ui.text.input.ImeAction.Done
                        )
                    )
                }

                // Refresh/Stop
                IconButton(
                    onClick = {
                        if (uiState.isLoading) webViewRef?.stopLoading()
                        else webViewRef?.reload()
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        if (uiState.isLoading) Icons.Filled.Close else Icons.Filled.Refresh,
                        if (uiState.isLoading) "Stop" else "Refresh",
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Bookmark toggle — tap to bookmark, tap again to unbookmark
                val isBookmarked = bookmarks.any { it.url == uiState.currentUrl }
                IconButton(
                    onClick = {
                        if (isBookmarked) viewModel.removeBookmark(uiState.currentUrl)
                        else viewModel.bookmarkCurrentPage()
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                        "Bookmark",
                        modifier = Modifier.size(20.dp),
                        tint = if (isBookmarked) MaterialTheme.colorScheme.primary
                               else MaterialTheme.colorScheme.onSurface
                    )
                }

                // Cast — opens device picker sheet, NOT tab navigation
                // Purple when connected, grey when not
                val isConnected = selectedDevice != null
                IconButton(
                    onClick = { showDevicePickerSheet = true },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        if (isConnected) Icons.Default.CastConnected else Icons.Default.Cast,
                        if (isConnected) "Connected to ${selectedDevice?.name}" else "Connect to device",
                        modifier = Modifier.size(20.dp),
                        tint = if (isConnected) MaterialTheme.colorScheme.primary
                               else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                }
            }

            // ---- Current site card (Chrome-style) — shown when URL bar is focused ----
            AnimatedVisibility(visible = isFocused && uiState.currentUrl.isNotBlank()) {
                val domain = remember(uiState.currentUrl) {
                    Uri.parse(uiState.currentUrl).host?.removePrefix("www.") ?: ""
                }
                val faviconUrl = remember(domain) {
                    if (domain.isNotBlank()) "https://www.google.com/s2/favicons?domain=$domain&sz=32" else null
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    // Site info row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (faviconUrl != null) {
                            AsyncImage(
                                model = faviconUrl,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                uiState.currentTitle.ifBlank { domain },
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                domain,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                maxLines = 1
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    // Action icons row — centered
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        // Edit — puts current URL back in field for editing
                        IconButton(onClick = { urlText = uiState.currentUrl },
                            modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.Edit, "Edit URL", modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                        }
                        // Copy
                        IconButton(onClick = {
                            clipboardManager.setText(AnnotatedString(uiState.currentUrl))
                        }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.ContentCopy, "Copy URL", modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                        }
                        // Share
                        IconButton(onClick = {
                            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(android.content.Intent.EXTRA_TEXT, uiState.currentUrl)
                            }
                            context.startActivity(android.content.Intent.createChooser(intent, "Share URL"))
                        }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.Share, "Share URL", modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                        }
                        // Save to history
                        IconButton(onClick = {
                            viewModel.saveToHistory()
                            isFocused = false
                        }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.Bookmark, "Save page", modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                        }
                    }
                }
            }

            // ---- Loading progress + slow warning ----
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
                factory = { ctx ->
                    WebView(ctx).apply {
                        // Software rendering — prevents MALI BAD ALLOC on low-end Mali GPUs
                        // WebView's Chromium renderer competes with Compose for GPU textures
                        setLayerType(android.view.View.LAYER_TYPE_SOFTWARE, null)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.allowContentAccess = true
                        settings.cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
                        settings.userAgentString = CHROME_MOBILE_USER_AGENT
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

                        webViewClient = object : BrowserWebViewClient(
                            onLoadingStarted = { onLoadingChanged(true) },
                            onLoadingFinished = { onLoadingChanged(false) },
                            onPageChanged = { url, title, canBack, canFwd ->
                                onPageChanged(url, title, canBack, canFwd)
                            },
                            onVideoDetected = { url -> onVideoDetected(url) }
                        ) {
                            override fun shouldInterceptRequest(
                                view: WebView, request: WebResourceRequest
                            ): WebResourceResponse? {
                                val url = request.url.toString()
                                if (isAdUrl(url)) return EMPTY_RESPONSE
                                return super.shouldInterceptRequest(view, request)
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                if (!supportsDocumentStart) {
                                    view?.evaluateJavascript(jsScript, null)
                                }
                            }

                            override fun onReceivedSslError(
                                view: WebView?, handler: android.webkit.SslErrorHandler?,
                                error: android.net.http.SslError?
                            ) {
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
                                if (isAdUrl(url)) return true
                                return false
                            }
                        }

                        if (supportsDocumentStart) {
                            WebViewCompat.addDocumentStartJavaScript(this, jsScript, setOf("*"))
                        }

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

                        webChromeClient = object : WebChromeClient() {
                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                val url = view?.url ?: return
                                onPageChanged(url, title ?: url, view.canGoBack(), view.canGoForward())
                            }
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

                        setDownloadListener(DownloadListener { url, _, _, mimetype, _ ->
                            if (mimetype?.startsWith("video/") == true ||
                                mimetype?.contains("mpegurl") == true ||
                                mimetype?.contains("dash") == true ||
                                url.substringBefore("?").lowercase().let { c ->
                                    c.endsWith(".mp4") || c.endsWith(".m3u8") ||
                                    c.endsWith(".mkv") || c.endsWith(".webm") || c.endsWith(".mpd")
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
                            // Mini player bar appears automatically via BottomSheetScaffold
                        } else {
                            showVideoPickerSheet = true
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(Icons.Default.Cast, "Cast detected video")
                }
                if (uiState.detectedVideoUrls.size > 1) {
                    Badge(modifier = Modifier.align(Alignment.TopEnd)) {
                        Text("${uiState.detectedVideoUrls.size}")
                    }
                }
            }
        }
    }

    // ---- Video picker sheet ----
    if (showVideoPickerSheet) {
        ModalBottomSheet(
            onDismissRequest = { showVideoPickerSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Text(
                "Cast Video",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            Text(
                "Tip: \"Auto Quality\" adapts to your internet speed",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
            )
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
            LazyColumn(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
                items(sortedUrls) { videoUrl ->
                    val (label, subtitle) = remember(videoUrl) { labelVideoUrl(videoUrl) }
                    val isAdaptive = label.startsWith("Auto")
                    ListItem(
                        headlineContent = {
                            Text(label, maxLines = 1,
                                color = if (isAdaptive) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface)
                        },
                        supportingContent = {
                            Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                        },
                        trailingContent = {
                            if (isAdaptive) Text("Recommended",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary)
                        },
                        modifier = Modifier.clickable {
                            showVideoPickerSheet = false
                            castViewModel.castUrl(videoUrl, uiState.currentTitle.ifBlank { label }, uiState.currentTitle)
                            // Mini player bar appears automatically via BottomSheetScaffold
                        }
                    )
                }
            }
        }
    }

    // ---- Device picker sheet (from cast icon — no tab switch) ----
    if (showDevicePickerSheet) {
        ModalBottomSheet(
            onDismissRequest = { showDevicePickerSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Cast to device", style = MaterialTheme.typography.titleMedium)
                    if (selectedDevice != null) {
                        TextButton(onClick = {
                            castViewModel.selectDevice(null)
                        }) { Text("Disconnect") }
                    }
                }

                // Currently connected
                selectedDevice?.let { device ->
                    ListItem(
                        headlineContent = { Text(device.name, color = MaterialTheme.colorScheme.primary) },
                        supportingContent = { Text("Connected · ${device.protocol.name}") },
                        leadingContent = {
                            Icon(Icons.Default.CastConnected, null,
                                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                        },
                        modifier = Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                }

                // Available devices from discovery
                val devicesViewModel: com.aircast.ui.devices.DevicesViewModel = hiltViewModel()
                val devices by devicesViewModel.devices.collectAsStateWithLifecycle()
                val scanState by devicesViewModel.scanState.collectAsStateWithLifecycle()

                if (devices.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.Tv, null, modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f))
                        Spacer(Modifier.height(8.dp))
                        Text("No devices found",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                        Text("Make sure your TV is on the same WiFi",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f))
                        Spacer(Modifier.height(12.dp))
                        TextButton(onClick = { devicesViewModel.scan() }) { Text("Scan again") }
                    }
                } else {
                    devices.forEach { device ->
                        val isCurrent = device.id == selectedDevice?.id
                        ListItem(
                            headlineContent = {
                                Text(device.name,
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurface)
                            },
                            supportingContent = { Text("${device.ipAddress} · ${device.protocol.name}") },
                            leadingContent = {
                                Icon(Icons.Default.Tv, null, modifier = Modifier.size(24.dp),
                                    tint = if (isCurrent) MaterialTheme.colorScheme.primary
                                           else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                            },
                            modifier = Modifier.clickable {
                                castViewModel.selectDevice(device)
                                devicesViewModel.selectDevice(device)
                                showDevicePickerSheet = false
                            }
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // ---- Bookmarks sheet ----
    if (uiState.showBookmarksSheet) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.hideBookmarks() },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Text("Bookmarks", style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            LazyColumn(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
                items(bookmarks, key = { it.url }) { bookmark ->
                    ListItem(
                        headlineContent = {
                            Text(bookmark.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        supportingContent = {
                            Text(bookmark.url, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                        },
                        leadingContent = {
                            if (bookmark.faviconUrl != null) {
                                AsyncImage(model = bookmark.faviconUrl, contentDescription = null,
                                    modifier = Modifier.size(24.dp))
                            }
                        },
                        trailingContent = {
                            IconButton(onClick = { viewModel.removeBookmark(bookmark.url) }) {
                                Icon(Icons.Default.Delete, "Remove",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.6f))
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
                        Text("No bookmarks yet",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            modifier = Modifier.padding(16.dp))
                    }
                }
            }
        }
    }
}
