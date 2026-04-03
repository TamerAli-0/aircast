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
import com.aircast.adblock.AdBlockEngine
import com.aircast.app.R
import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Badge
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import android.content.Intent
import com.aircast.billing.SubscriptionTier
import com.aircast.data.headers.HeaderStore
import com.aircast.domain.model.CastDevice
import com.aircast.download.DownloadService
import com.aircast.ui.cast.CastViewModel
import com.aircast.ui.downloads.DownloadViewModel
import com.aircast.ui.navigation.LocalPlayerRoute

private const val CHROME_MOBILE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6778.39 Mobile Safari/537.36"

private val EMPTY_RESPONSE = WebResourceResponse("text/plain", "utf-8", "".byteInputStream())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    tier: SubscriptionTier = SubscriptionTier.FREE,
    navController: NavController? = null,
    castViewModel: CastViewModel = hiltViewModel(),
    viewModel: BrowserViewModel = hiltViewModel(),
    downloadViewModel: DownloadViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle(initialValue = emptyList())
    val selectedDevice by castViewModel.selectedDevice.collectAsStateWithLifecycle()
    val defaultSegmentCount by downloadViewModel.defaultSegmentCount.collectAsStateWithLifecycle()
    val desktopModeVal by viewModel.desktopMode.collectAsStateWithLifecycle()
    val jsEnabled by viewModel.browserJavascript.collectAsStateWithLifecycle()
    val mseDisable by viewModel.mseDisableEnabled.collectAsStateWithLifecycle()
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            AdBlockEngine.init(context)
        }
    }

    var urlText by remember { mutableStateOf("") }
    var isFocused by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.currentUrl) {
        if (!isFocused) urlText = uiState.currentUrl
    }

    var webViewRef: WebView? = null
    var webViewClientRef: BrowserWebViewClient? = null

    LaunchedEffect(uiState.currentCustomUserAgent) {
        webViewClientRef?.customUserAgent = uiState.currentCustomUserAgent
    }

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

    BackHandler(enabled = uiState.canGoBack) { webViewRef?.goBack() }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {

            BrowserToolbar(
                uiState = uiState,
                urlText = urlText,
                isFocused = isFocused,
                isBookmarked = bookmarks.any { it.url == uiState.currentUrl },
                isConnected = selectedDevice != null,
                selectedDeviceName = selectedDevice?.name,
                onUrlTextChanged = { urlText = it },
                onFocusChanged = { focused ->
                    isFocused = focused
                    if (!focused) urlText = uiState.currentUrl
                },
                onNavigate = { url ->
                    webViewRef?.loadUrl(viewModel.normalizeUrl(url))
                    isFocused = false
                },
                onBack = { webViewRef?.goBack() },
                onForward = { webViewRef?.goForward() },
                onRefresh = {
                    if (uiState.isLoading) webViewRef?.stopLoading() else webViewRef?.reload()
                },
                onBookmarkToggle = {
                    if (bookmarks.any { it.url == uiState.currentUrl }) viewModel.removeBookmark(uiState.currentUrl)
                    else viewModel.bookmarkCurrentPage()
                },
                onCastClick = { showDevicePickerSheet = true },
                adBlockEnabled = uiState.adBlockEnabled,
                onAdBlockToggle = { viewModel.toggleAdBlock() }
            )

            SiteInfoCard(
                visible = isFocused && uiState.currentUrl.isNotBlank(),
                currentUrl = uiState.currentUrl,
                currentTitle = uiState.currentTitle,
                onEditUrl = { urlText = uiState.currentUrl },
                onCopyUrl = { clipboardManager.setText(AnnotatedString(uiState.currentUrl)) },
                onShareUrl = {
                    val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(android.content.Intent.EXTRA_TEXT, uiState.currentUrl)
                    }
                    context.startActivity(android.content.Intent.createChooser(intent, "Share URL"))
                },
                onSave = {
                    viewModel.saveToHistory()
                    isFocused = false
                }
            )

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

            // Status alerts
            com.aircast.ui.theme.StatusAlertCard(
                visible = !uiState.adBlockEnabled,
                icon = Icons.Filled.Security,
                message = "Ad blocker is off",
                color = MaterialTheme.colorScheme.error
            )
            com.aircast.ui.theme.StatusAlertCard(
                visible = desktopModeVal,
                icon = Icons.Filled.Cast,
                message = "Desktop mode active",
                color = MaterialTheme.colorScheme.tertiary
            )

            CastWebView(
                userAgent = CHROME_MOBILE_USER_AGENT,
                headerStore = viewModel.headerStore,
                onWebViewCreated = { webViewRef = it },
                onWebViewClientCreated = { webViewClientRef = it },
                onPageChanged = onPageChanged,
                onLoadingChanged = onLoadingChanged,
                onVideoDetected = onVideoDetected,
                adBlockEnabled = uiState.adBlockEnabled,
                desktopMode = desktopModeVal,
                jsEnabled = jsEnabled,
                mseDisable = mseDisable,
                modifier = Modifier.weight(1f)
            )

            DisposableEffect(Unit) {
                onDispose {
                    webViewRef?.destroy()
                    webViewRef = null
                }
            }
        }

        CastFab(
            videoCount = uiState.detectedVideoUrls.size,
            onSingleCast = {
                val videoUrl = uiState.detectedVideoUrls.first()
                castViewModel.castUrl(videoUrl, uiState.currentTitle.ifBlank { videoUrl }, uiState.currentTitle)
            },
            onShowPicker = { showVideoPickerSheet = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
        )
    }

    if (showVideoPickerSheet) {
        VideoPickerSheet(
            videoUrls = uiState.detectedVideoUrls,
            pageTitle = uiState.currentTitle,
            onCast = { url, title -> castViewModel.castUrl(url, title, uiState.currentTitle) },
            onDismiss = { showVideoPickerSheet = false },
            hasDevice = selectedDevice != null,
            onPlayLocal = { url, title ->
                navController?.navigate(LocalPlayerRoute(url, title))
            },
            onDownload = { url, filename, segmentCount, folderUri ->
                downloadViewModel.enqueue(url, filename, "video/mp4", segmentCount, folderUri)
                context.startService(Intent(context, DownloadService::class.java))
            },
            onDownloadStream = { url, filename, folderUri ->
                downloadViewModel.enqueueStream(url, filename, null as com.aircast.download.DashRepresentation?, folderUri)
                context.startService(Intent(context, DownloadService::class.java))
            },
            defaultSegmentCount = defaultSegmentCount,
            onDownloadTapped = { url -> downloadViewModel.loadPerSiteDefault(url) }
        )
    }

    if (showDevicePickerSheet) {
        DevicePickerSheet(
            selectedDevice = selectedDevice,
            onDeviceSelected = { castViewModel.selectDevice(it) },
            onDisconnect = { castViewModel.selectDevice(null) },
            onDismiss = { showDevicePickerSheet = false }
        )
    }

    if (uiState.showBookmarksSheet) {
        BookmarksSheet(
            bookmarks = bookmarks,
            onBookmarkClick = { url -> webViewRef?.loadUrl(url) },
            onRemoveBookmark = { url -> viewModel.removeBookmark(url) },
            onSiteSettings = { url ->
                viewModel.hideBookmarks()
                viewModel.openSiteSettings(url)
            },
            onDismiss = { viewModel.hideBookmarks() }
        )
    }

    if (uiState.showSiteSettingsSheet) {
        SiteSettingsSheet(
            domain = uiState.siteSettingsDomain,
            currentUserAgent = uiState.siteSettingsUserAgent,
            onSave = { ua -> viewModel.saveSiteUserAgent(ua) },
            onClear = { viewModel.clearSiteUserAgent() },
            onDismiss = { viewModel.dismissSiteSettings() }
        )
    }
}

// ── Sub-composables ──────────────────────────────────────────────────────────

@Composable
private fun BrowserToolbar(
    uiState: BrowserUiState,
    urlText: String,
    isFocused: Boolean,
    isBookmarked: Boolean,
    isConnected: Boolean,
    selectedDeviceName: String?,
    onUrlTextChanged: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onRefresh: () -> Unit,
    onBookmarkToggle: () -> Unit,
    onCastClick: () -> Unit,
    adBlockEnabled: Boolean,
    onAdBlockToggle: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(isFocused) {
        if (isFocused) {
            // Don't clear — keep current URL so user sees what they're editing.
            // The OutlinedTextField is editable (readOnly=false when focused) and
            // the keyboard opens so user can type over or edit the URL.
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, enabled = uiState.canGoBack, modifier = Modifier.size(36.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", modifier = Modifier.size(20.dp),
                tint = if (uiState.canGoBack) MaterialTheme.colorScheme.onSurface
                       else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f))
        }
        IconButton(onClick = onForward, enabled = uiState.canGoForward, modifier = Modifier.size(36.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, "Forward", modifier = Modifier.size(20.dp),
                tint = if (uiState.canGoForward) MaterialTheme.colorScheme.onSurface
                       else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f))
        }

        OutlinedTextField(
            value = if (isFocused) urlText else uiState.currentUrl.ifBlank { "" },
            onValueChange = { if (isFocused) onUrlTextChanged(it) },
            readOnly = !isFocused,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .onFocusChanged { state ->
                    if (state.isFocused && !isFocused) onFocusChanged(true)
                    else if (!state.isFocused && isFocused) onFocusChanged(false)
                },
            placeholder = {
                Text(if (isFocused) "Search or paste URL" else "Search or enter URL",
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodySmall,
            keyboardActions = KeyboardActions(onDone = {
                onNavigate(urlText)
                focusManager.clearFocus()
            }),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
        )

        IconButton(onClick = onRefresh, modifier = Modifier.size(36.dp)) {
            Icon(if (uiState.isLoading) Icons.Filled.Close else Icons.Filled.Refresh,
                if (uiState.isLoading) "Stop" else "Refresh", modifier = Modifier.size(20.dp))
        }

        IconButton(onClick = onBookmarkToggle, modifier = Modifier.size(36.dp)) {
            Icon(if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                "Bookmark", modifier = Modifier.size(20.dp),
                tint = if (isBookmarked) MaterialTheme.colorScheme.primary
                       else MaterialTheme.colorScheme.onSurface)
        }

        IconButton(onClick = onCastClick, modifier = Modifier.size(36.dp)) {
            Icon(if (isConnected) Icons.Default.CastConnected else Icons.Default.Cast,
                if (isConnected) "Connected to $selectedDeviceName" else "Connect to device",
                modifier = Modifier.size(20.dp),
                tint = if (isConnected) MaterialTheme.colorScheme.primary
                       else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
        }

        IconButton(onClick = onAdBlockToggle, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.Filled.Security,
                contentDescription = if (adBlockEnabled) "Ad blocker on — tap to disable for this site" else "Ad blocker off — tap to enable",
                modifier = Modifier.size(20.dp),
                tint = if (adBlockEnabled) MaterialTheme.colorScheme.primary
                       else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
            )
        }
    }
}

@Composable
private fun SiteInfoCard(
    visible: Boolean,
    currentUrl: String,
    currentTitle: String,
    onEditUrl: () -> Unit,
    onCopyUrl: () -> Unit,
    onShareUrl: () -> Unit,
    onSave: () -> Unit
) {
    AnimatedVisibility(visible = visible) {
        val domain = remember(currentUrl) { Uri.parse(currentUrl).host?.removePrefix("www.") ?: "" }
        val faviconUrl = remember(domain) {
            if (domain.isNotBlank()) "https://www.google.com/s2/favicons?domain=$domain&sz=32" else null
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                if (faviconUrl != null) {
                    AsyncImage(model = faviconUrl, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(currentTitle.ifBlank { domain }, style = MaterialTheme.typography.bodySmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(domain, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), maxLines = 1)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                IconButton(onClick = onEditUrl, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.Edit, "Edit URL", modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                }
                IconButton(onClick = onCopyUrl, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.ContentCopy, "Copy URL", modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                }
                IconButton(onClick = onShareUrl, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.Share, "Share URL", modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                }
                IconButton(onClick = onSave, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.Bookmark, "Save page", modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                }
            }
        }
    }
}

@Composable
private fun CastWebView(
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SiteSettingsSheet(
    domain: String,
    currentUserAgent: String,
    onSave: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    var uaText by remember(currentUserAgent) { mutableStateOf(currentUserAgent) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .navigationBarsPadding()
        ) {
            Text(
                text = "Site Settings — $domain",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            OutlinedTextField(
                value = uaText,
                onValueChange = { uaText = it },
                label = { Text("Custom User Agent") },
                placeholder = { Text("Leave empty to use WebView default") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onClear,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Reset to Default")
                }
                Button(
                    onClick = { onSave(uaText) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save")
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun CastFab(
    videoCount: Int,
    onSingleCast: () -> Unit,
    onShowPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = videoCount > 0,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = modifier
    ) {
        Box {
            FloatingActionButton(
                onClick = { if (videoCount == 1) onSingleCast() else onShowPicker() },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Default.Cast, "Cast detected video")
            }
            if (videoCount > 1) {
                Badge(modifier = Modifier.align(Alignment.TopEnd)) {
                    Text("$videoCount")
                }
            }
        }
    }
}
