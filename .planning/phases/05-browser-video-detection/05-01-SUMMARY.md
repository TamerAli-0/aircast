---
phase: 05-browser-video-detection
plan: 01
subsystem: browser
tags: [webview, browser, history, bookmarks, viewmodel]
dependency_graph:
  requires: [01-foundation, HistoryDao, BookmarkDao]
  provides: [BrowserViewModel, BrowserUiState, BrowserScreen-WebView]
  affects: [05-02-js-injection, 05-03-detection-ui]
tech_stack:
  added: [androidx.webkit:webkit:1.12.1]
  patterns: [AndroidView-WebView, WebViewClient-subclass, ModalBottomSheet, collectAsStateWithLifecycle]
key_files:
  created:
    - app/src/main/java/com/aircast/ui/browser/BrowserViewModel.kt
  modified:
    - app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt
    - gradle/libs.versions.toml
    - app/build.gradle.kts
decisions:
  - "webViewRef stored as outer var in Composable scope, NOT in ViewModel — avoids memory leak"
  - "DisposableEffect(Unit) destroys WebView on composable dispose"
  - "doUpdateVisitedHistory used alongside onPageFinished to catch SPA pushState navigations"
  - "URL bar syncs from uiState.currentUrl only when not focused — prevents clobbering user input"
  - "Bookmark icon shows Bookmark (filled) vs BookmarkBorder based on bookmarks list membership"
metrics:
  duration: "6 min"
  completed: "2026-03-16"
---

# Phase 5 Plan 01: WebView Browser Foundation Summary

WebView browser replacing the URL-cast stub: functional embedded browser with URL bar, back/forward/refresh, history writes to Room, bookmarks bottom sheet, and TODO stubs for 05-02 video detection and 05-03 floating cast bar.

## Tasks Completed

| # | Task | Commit | Files |
|---|------|--------|-------|
| 1 | Add webkit dependency + create BrowserViewModel | e99ea44 | libs.versions.toml, build.gradle.kts, BrowserViewModel.kt |
| 2 | Rewrite BrowserScreen with WebView + navigation + bookmarks | 43c6621 | BrowserScreen.kt |

## What Was Built

### BrowserViewModel (new)
- `BrowserUiState`: currentUrl, currentTitle, isLoading, canGoBack, canGoForward, detectedVideoUrls, showBookmarksSheet
- `onPageChanged()` — updates state + writes `HistoryEntry` to Room via viewModelScope
- `onLoadingChanged()` — toggles progress indicator state
- `onVideoDetected()` — accumulates detected video URLs (cleared on navigation); bridge for 05-02
- `bookmarkCurrentPage()` — writes `Bookmark` with Google favicon URL to Room
- `showBookmarks()` / `hideBookmarks()` — bottom sheet visibility
- `normalizeUrl()` companion — handles `https://`, bare domain, or search query

### BrowserScreen (rewritten)
- `AndroidView { WebView }` with javaScriptEnabled, domStorageEnabled, useWideViewPort, loadWithOverviewMode
- `WebViewClient` subclass: onPageStarted, onPageFinished, doUpdateVisitedHistory (SPA support)
- `WebChromeClient.onReceivedTitle` for title updates after initial load
- URL `OutlinedTextField` with focus-aware behavior — syncs currentUrl when unfocused, editable when focused, IME Done triggers `BrowserViewModel.normalizeUrl` + `webView.loadUrl`
- Navigation row: back/forward (enabled/disabled from state), refresh↔stop toggle while loading
- `LinearProgressIndicator` shown via `AnimatedVisibility` while `isLoading`
- Bookmark icon (filled/outlined) + bookmarks list sheet icon + MediaRouteButton (when castAvailable)
- `ModalBottomSheet` showing bookmarks list — favicon via Coil `AsyncImage`, title, URL; tap to navigate
- `DisposableEffect(Unit)` destroys WebView on dispose
- AdBannerView preserved for FREE tier
- `CastViewModel` parameter preserved (for castAvailable + MediaRouteButton)

## Deviations from Plan

None — plan executed exactly as written. Two minor implementation choices made within plan scope:
- Used `TextFieldValue` (not plain `String`) for URL bar to preserve cursor position during editing
- Kept a separate "show bookmarks list" icon button alongside the "bookmark this page" icon for discoverability — both are in the URL bar row

## TODO Stubs Left for Future Plans

- `// TODO(05-02): video detection via shouldInterceptRequest` — in WebViewClient
- `// TODO(05-02): addDocumentStartJavaScript for video detection` — in WebView factory
- `// TODO(05-02): addWebMessageListener "AirCastBridge"` — in WebView factory
- `// TODO(05-03): FloatingCastBar anchored to BottomEnd` — in Box layout

## Self-Check: PASSED

Files exist:
- app/src/main/java/com/aircast/ui/browser/BrowserViewModel.kt — FOUND
- app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt — FOUND (modified)

Commits exist:
- e99ea44 — FOUND
- 43c6621 — FOUND

Build: `./gradlew :app:assembleDebug` — BUILD SUCCESSFUL (11s incremental after full 3m13s initial)
