package com.aircast.ui.browser

import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.aircast.app.R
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
import androidx.compose.foundation.layout.wrapContentHeight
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
import com.aircast.ui.ads.AdBannerView
import com.aircast.ui.cast.CastViewModel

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

    // Local URL bar text — shows current URL when not focused, editable when focused
    var urlFieldValue by remember { mutableStateOf(TextFieldValue("")) }
    var isFocused by remember { mutableStateOf(false) }

    // Sync URL bar with loaded URL when not focused
    LaunchedEffect(uiState.currentUrl) {
        if (!isFocused) {
            urlFieldValue = TextFieldValue(uiState.currentUrl)
        }
    }

    // Keep a ref to the WebView for button onClick handlers — NOT stored in ViewModel
    var webViewRef: WebView? = null

    // Stable lambda references via rememberUpdatedState so WebViewClient closures don't hold stale state
    val onPageChanged by rememberUpdatedState { url: String, title: String, back: Boolean, fwd: Boolean ->
        viewModel.onPageChanged(url, title, back, fwd)
    }
    val onLoadingChanged by rememberUpdatedState { loading: Boolean ->
        viewModel.onLoadingChanged(loading)
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showVideoPickerSheet by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {

            // ---- Toolbar: URL bar row ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = urlFieldValue,
                    onValueChange = { urlFieldValue = it },
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { focusState ->
                            isFocused = focusState.isFocused
                            if (focusState.isFocused) {
                                // Show full URL when focused for editing
                                urlFieldValue = TextFieldValue(uiState.currentUrl)
                            }
                        },
                    placeholder = { Text("Search or enter URL") },
                    singleLine = true,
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

                Spacer(modifier = Modifier.width(4.dp))

                // Bookmark icon — filled if current URL is already bookmarked
                val isBookmarked = bookmarks.any { it.url == uiState.currentUrl }
                IconButton(onClick = { viewModel.bookmarkCurrentPage() }) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                        contentDescription = "Bookmark",
                        tint = if (isBookmarked) MaterialTheme.colorScheme.primary
                               else MaterialTheme.colorScheme.onSurface
                    )
                }

                // Bookmarks list icon
                IconButton(onClick = { viewModel.showBookmarks() }) {
                    Icon(
                        imageVector = Icons.Filled.BookmarkBorder,
                        contentDescription = "Show bookmarks",
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                }

                // Cast route button — navigates to Devices tab
                if (castAvailable && navController != null) {
                    IconButton(onClick = {
                        navController.navigate(com.aircast.ui.navigation.DevicesRoute) {
                            popUpTo(com.aircast.ui.navigation.BrowserRoute) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }) {
                        Icon(
                            imageVector = Icons.Default.Cast,
                            contentDescription = "Devices",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            // ---- Navigation row ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { webViewRef?.goBack() },
                    enabled = uiState.canGoBack
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = if (uiState.canGoBack) MaterialTheme.colorScheme.onSurface
                               else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    )
                }

                IconButton(
                    onClick = { webViewRef?.goForward() },
                    enabled = uiState.canGoForward
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Forward",
                        tint = if (uiState.canGoForward) MaterialTheme.colorScheme.onSurface
                               else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    )
                }

                // Refresh/Stop toggle
                IconButton(
                    onClick = {
                        if (uiState.isLoading) webViewRef?.stopLoading()
                        else webViewRef?.reload()
                    }
                ) {
                    Icon(
                        imageVector = if (uiState.isLoading) Icons.Filled.Close else Icons.Filled.Refresh,
                        contentDescription = if (uiState.isLoading) "Stop" else "Refresh"
                    )
                }

                // Current page title (compact, truncated)
                Text(
                    text = uiState.currentTitle.ifBlank { uiState.currentUrl },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            // ---- Loading progress indicator ----
            AnimatedVisibility(visible = uiState.isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            // ---- WebView ----
            AndroidView(
                factory = { context ->
                    WebView(context).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true

                        // Load JS injection script from raw resources
                        val jsScript = context.resources.openRawResource(R.raw.video_detector).use {
                            it.bufferedReader().readText()
                        }

                        // Decide injection approach upfront
                        val supportsDocumentStart =
                            WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)

                        // Layer 0: BrowserWebViewClient handles page lifecycle + shouldInterceptRequest
                        webViewClient = if (supportsDocumentStart) {
                            BrowserWebViewClient(
                                onLoadingStarted = { onLoadingChanged(true) },
                                onLoadingFinished = { onLoadingChanged(false) },
                                onPageChanged = { url, title, canBack, canFwd ->
                                    onPageChanged(url, title, canBack, canFwd)
                                },
                                onVideoDetected = { url -> viewModel.onVideoDetected(url) }
                            )
                        } else {
                            // Fallback: inject JS via evaluateJavascript in onPageFinished
                            // (races with page JS, but static <video> tags are still detected)
                            object : BrowserWebViewClient(
                                onLoadingStarted = { onLoadingChanged(true) },
                                onLoadingFinished = { onLoadingChanged(false) },
                                onPageChanged = { url, title, canBack, canFwd ->
                                    onPageChanged(url, title, canBack, canFwd)
                                },
                                onVideoDetected = { url -> viewModel.onVideoDetected(url) }
                            ) {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    view?.evaluateJavascript(jsScript, null)
                                }
                            }
                        }

                        // Layer 1: addDocumentStartJavaScript injects before any page JS runs
                        if (supportsDocumentStart) {
                            WebViewCompat.addDocumentStartJavaScript(this, jsScript, setOf("*"))
                        }

                        // Layer 2: JS->Kotlin bridge — receives postMessage from video_detector.js
                        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
                            WebViewCompat.addWebMessageListener(
                                this, "AirCastBridge", setOf("*")
                            ) { _, message, _, _, _ ->
                                message.data?.let { url ->
                                    // addWebMessageListener fires on the main thread — safe to call directly
                                    viewModel.onVideoDetected(url)
                                }
                            }
                        } else {
                            // Fallback: addJavascriptInterface — works on all API levels
                            // @JavascriptInterface methods are called on a background thread,
                            // so we post to main thread via Handler.
                            addJavascriptInterface(
                                object : Any() {
                                    @android.webkit.JavascriptInterface
                                    fun postMessage(url: String) {
                                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                                            viewModel.onVideoDetected(url)
                                        }
                                    }
                                },
                                "AirCastBridge"
                            )
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                val url = view?.url ?: return
                                val back = view.canGoBack()
                                val fwd = view.canGoForward()
                                onPageChanged(url, title ?: url, back, fwd)
                            }
                        }

                        webViewRef = this
                        loadUrl("https://www.google.com")
                    }
                },
                update = { webView ->
                    // update callback intentionally minimal — URL changes driven by user input,
                    // not recomposition. webViewRef kept via outer var.
                    webViewRef = webView
                },
                modifier = Modifier.weight(1f)
            )

            DisposableEffect(Unit) {
                onDispose {
                    webViewRef?.destroy()
                    webViewRef = null
                }
            }

            // ---- Ad banner for FREE tier ----
            if (tier == SubscriptionTier.FREE) {
                AdBannerView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight()
                        .navigationBarsPadding()
                )
            }
        }

        // Floating Cast FAB — slides in from bottom when video URLs are detected on the page
        AnimatedVisibility(
            visible = uiState.detectedVideoUrls.isNotEmpty(),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = 16.dp,
                    bottom = if (tier == SubscriptionTier.FREE) 72.dp else 16.dp
                    // 72dp clears AdBannerView height (~50dp) + 16dp padding
                )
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
                    Icon(
                        imageVector = Icons.Default.Cast,
                        contentDescription = "Cast detected video"
                    )
                }
                // Badge showing count when more than one video detected
                if (uiState.detectedVideoUrls.size > 1) {
                    Badge(
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Text("${uiState.detectedVideoUrls.size}")
                    }
                }
            }
        }
    }

    // Video picker bottom sheet — shown when multiple videos detected
    if (showVideoPickerSheet) {
        ModalBottomSheet(
            onDismissRequest = { showVideoPickerSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Text(
                text = "Choose video to cast",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                items(uiState.detectedVideoUrls) { videoUrl ->
                    ListItem(
                        headlineContent = {
                            Text(
                                text = videoUrl.substringAfterLast('/').substringBefore('?')
                                    .ifBlank { videoUrl },
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        },
                        supportingContent = {
                            Text(
                                text = videoUrl,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        },
                        modifier = Modifier.clickable {
                            showVideoPickerSheet = false
                            val title = uiState.currentTitle.ifBlank { videoUrl }
                            castViewModel.castUrl(videoUrl, title, uiState.currentTitle)
                            navController?.navigate(com.aircast.ui.navigation.CastControlRoute)
                        }
                    )
                }
            }
        }
    }

    // ---- Bookmarks bottom sheet ----
    if (uiState.showBookmarksSheet) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.hideBookmarks() },
            sheetState = sheetState
        ) {
            Text(
                text = "Bookmarks",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                items(bookmarks, key = { it.url }) { bookmark ->
                    ListItem(
                        headlineContent = {
                            Text(
                                text = bookmark.title,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        },
                        supportingContent = {
                            Text(
                                text = bookmark.url,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        },
                        leadingContent = {
                            if (bookmark.faviconUrl != null) {
                                AsyncImage(
                                    model = bookmark.faviconUrl,
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp)
                                )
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
                            text = "No bookmarks yet",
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
