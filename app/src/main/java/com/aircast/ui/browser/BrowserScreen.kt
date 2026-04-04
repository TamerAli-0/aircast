package com.aircast.ui.browser

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.aircast.adblock.AdBlockEngine
import com.aircast.billing.SubscriptionTier
import com.aircast.download.DownloadService
import com.aircast.ui.cast.CastViewModel
import com.aircast.ui.downloads.DownloadViewModel
import com.aircast.ui.navigation.LocalPlayerRoute
import org.mozilla.geckoview.GeckoSession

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
    val downloadFileSize by downloadViewModel.downloadFileSize.collectAsStateWithLifecycle()
    val desktopModeVal by viewModel.desktopMode.collectAsStateWithLifecycle()
    val jsEnabled by viewModel.browserJavascript.collectAsStateWithLifecycle()
    @Suppress("UNUSED_VARIABLE")
    val mseDisable by viewModel.mseDisableEnabled.collectAsStateWithLifecycle() // Phase 5 — GeckoView MSE control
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

    // GeckoSession is set via onSessionCreated callback from GeckoWebView.
    // Not remembered — GeckoWebView owns the session lifecycle.
    var sessionRef: GeckoSession? = null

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

    BackHandler(enabled = uiState.canGoBack) { sessionRef?.goBack() }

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
                    sessionRef?.load(GeckoSession.Loader().uri(viewModel.normalizeUrl(url)))
                    isFocused = false
                },
                onBack = { sessionRef?.goBack() },
                onForward = { sessionRef?.goForward() },
                onRefresh = {
                    if (uiState.isLoading) sessionRef?.stop() else sessionRef?.reload()
                },
                onBookmarkToggle = {
                    if (bookmarks.any { it.url == uiState.currentUrl }) viewModel.removeBookmark(uiState.currentUrl)
                    else viewModel.bookmarkCurrentPage()
                },
                onCastClick = { showDevicePickerSheet = true },
                adBlockEnabled = uiState.adBlockEnabled,
                onAdBlockToggle = { viewModel.toggleAdBlock() },
                desktopModeEnabled = desktopModeVal,
                onDesktopModeToggle = { viewModel.toggleDesktopMode() }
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

            BrowserStatusBar(
                isLoading = uiState.isLoading,
                slowLoadWarning = uiState.slowLoadWarning,
                adBlockEnabled = uiState.adBlockEnabled,
                desktopMode = desktopModeVal
            )

            GeckoWebView(
                runtime = viewModel.geckoRuntime,
                headerStore = viewModel.headerStore,
                onSessionCreated = { sessionRef = it },
                onPageChanged = onPageChanged,
                onLoadingChanged = onLoadingChanged,
                onVideoDetected = onVideoDetected,
                adBlockEnabled = uiState.adBlockEnabled,
                desktopMode = desktopModeVal,
                jsEnabled = jsEnabled,
                modifier = Modifier.weight(1f)
            )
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
            onDownloadTapped = { url ->
                downloadViewModel.loadPerSiteDefault(url)
                downloadViewModel.fetchDownloadSize(url)
            },
            fileSizeBytes = downloadFileSize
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
            onBookmarkClick = { url -> sessionRef?.load(GeckoSession.Loader().uri(url)) },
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
