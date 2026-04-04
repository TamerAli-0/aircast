package com.aircast.ui.browser

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.aircast.data.headers.HeaderStore
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView

/**
 * Compose wrapper for GeckoView. Replaces CastWebView.kt entirely.
 *
 * Key differences from CastWebView:
 * - NO software layer rendering — GPU isolation via fissionEnabled(true) handles Mali crashes
 * - NO evaluateJavascript / video_detector.js injection — deferred to Phase 5 WebExtension
 * - NO shouldInterceptRequest — GeckoView has no equivalent; header bridging deferred to Phase 5
 * - Desktop mode toggled live via LaunchedEffect — no session recreation needed
 *
 * onSessionCreated: passes GeckoSession to caller (BrowserScreen) for back/forward/reload control.
 * onVideoDetected: Phase 5 stub — receives no calls until WebExtension is installed.
 */
@Composable
internal fun GeckoWebView(
    runtime: GeckoRuntime,
    headerStore: HeaderStore,
    onSessionCreated: (GeckoSession) -> Unit,
    onPageChanged: (String, String, Boolean, Boolean) -> Unit,
    onLoadingChanged: (Boolean) -> Unit,
    onVideoDetected: (String) -> Unit,   // Phase 5 stub
    adBlockEnabled: Boolean,
    desktopMode: Boolean = false,
    jsEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val session = remember {
        GeckoSession(
            GeckoSessionSettings.Builder()
                .allowJavascript(true)
                .userAgentMode(GeckoSessionSettings.USER_AGENT_MODE_MOBILE)
                .viewportMode(GeckoSessionSettings.VIEWPORT_MODE_MOBILE)
                .build()
        )
    }

    @Suppress("UnusedVariable")
    val adapter = remember {
        GeckoSessionAdapter(
            session = session,
            headerStore = headerStore,
            onPageChanged = onPageChanged,
            onLoadingChanged = onLoadingChanged,
            onVideoDetected = onVideoDetected
        )
    }

    // Desktop mode: live toggle without recreating session (BROW-05)
    LaunchedEffect(desktopMode) {
        applyDesktopMode(session, desktopMode)
    }

    // JS toggle: live update without recreating session
    LaunchedEffect(jsEnabled) {
        session.settings.allowJavascript = jsEnabled
    }

    AndroidView(
        factory = { ctx ->
            GeckoView(ctx).also { geckoView ->
                // CRITICAL ORDER: open session before setSession to avoid blank render
                if (!session.isOpen) session.open(runtime)
                geckoView.setSession(session)
                onSessionCreated(session)
                session.load(GeckoSession.Loader().uri("https://www.google.com"))
            }
        },
        modifier = modifier
    )

    DisposableEffect(Unit) {
        onDispose {
            session.close()
        }
    }
}

/**
 * Applies desktop/mobile mode settings to an existing GeckoSession.
 * Extracted as top-level function for testability (BROW-05).
 *
 * Sets both viewportMode (layout width) and userAgentMode (UA string).
 * Must set both — setting only one produces inconsistent behavior.
 */
internal fun applyDesktopMode(session: GeckoSession, desktopMode: Boolean) {
    session.settings.viewportMode = if (desktopMode)
        GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
    else
        GeckoSessionSettings.VIEWPORT_MODE_MOBILE

    session.settings.userAgentMode = if (desktopMode)
        GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
    else
        GeckoSessionSettings.USER_AGENT_MODE_MOBILE
}
