package com.aircast.ui.browser

import com.aircast.data.headers.HeaderStore
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession

/**
 * Replaces BrowserWebViewClient for GeckoView.
 *
 * Wires three delegates:
 *  - NavigationDelegate: URL changes, back/forward state, load requests
 *  - ContentDelegate: page title changes
 *  - ProgressDelegate: page start/stop for loading indicator
 *
 * Header capture note: GeckoView has no shouldInterceptRequest equivalent.
 * HeaderStore is accepted here for API compatibility with BrowserViewModel
 * but is NOT populated in Phase 4. MediaProxyServer falls back to empty
 * headers — proxy casting works only for unprotected streams until Phase 5
 * adds the WebExtension native messaging bridge.
 *
 * onVideoDetected is a Phase 5 stub — receives no calls until the WebExtension
 * is bundled in Phase 5.
 */
class GeckoSessionAdapter(
    private val session: GeckoSession,
    @Suppress("UnusedPrivateMember")
    private val headerStore: HeaderStore,   // Phase 5 will populate this
    private val onPageChanged: (url: String, title: String, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    private val onLoadingChanged: (Boolean) -> Unit,
    @Suppress("UnusedPrivateMember")
    private val onVideoDetected: (String) -> Unit  // Phase 5 WebExtension stub
) {
    private var currentTitle: String = ""
    private var currentUrl: String = ""
    private var canGoBack: Boolean = false
    private var canGoForward: Boolean = false

    val navigationDelegate = object : GeckoSession.NavigationDelegate {
        override fun onLocationChange(
            session: GeckoSession,
            url: String?,
            perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
            hasUserGesture: Boolean
        ) {
            currentUrl = url ?: return
            onPageChanged(currentUrl, currentTitle, canGoBack, canGoForward)
        }

        override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
            this@GeckoSessionAdapter.canGoBack = canGoBack
            onPageChanged(currentUrl, currentTitle, canGoBack, this@GeckoSessionAdapter.canGoForward)
        }

        override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
            this@GeckoSessionAdapter.canGoForward = canGoForward
            onPageChanged(currentUrl, currentTitle, this@GeckoSessionAdapter.canGoBack, canGoForward)
        }

        override fun onLoadRequest(
            session: GeckoSession,
            request: GeckoSession.NavigationDelegate.LoadRequest
        ): GeckoResult<AllowOrDeny>? {
            // Allow all navigations — no header access available here.
            // Header/cookie bridging is deferred to Phase 5 WebExtension.
            return GeckoResult.allow()
        }
    }

    val contentDelegate = object : GeckoSession.ContentDelegate {
        override fun onTitleChange(session: GeckoSession, title: String?) {
            currentTitle = title ?: currentUrl
            onPageChanged(currentUrl, currentTitle, canGoBack, canGoForward)
        }
    }

    val progressDelegate = object : GeckoSession.ProgressDelegate {
        override fun onPageStart(session: GeckoSession, url: String) {
            onLoadingChanged(true)
        }

        override fun onPageStop(session: GeckoSession, success: Boolean) {
            onLoadingChanged(false)
        }
    }

    init {
        session.navigationDelegate = navigationDelegate
        session.contentDelegate = contentDelegate
        session.progressDelegate = progressDelegate
    }
}
