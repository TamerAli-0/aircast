---
phase: 05-browser-video-detection
plan: 02
subsystem: browser-video-detection
tags: [webkit, javascript, webview, video-detection, mutation-observer]
dependency_graph:
  requires: ["05-01"]
  provides: ["video_detector.js", "BrowserWebViewClient"]
  affects: ["05-03-FloatingCastBar"]
tech_stack:
  added: []
  patterns:
    - "addDocumentStartJavaScript / evaluateJavascript fallback for JS injection"
    - "addWebMessageListener / addJavascriptInterface fallback for JS bridge"
    - "shouldInterceptRequest posts to main thread via Handler(Looper.getMainLooper())"
    - "MutationObserver + XHR/fetch intercept for dynamic video detection"
key_files:
  created:
    - app/src/main/res/raw/video_detector.js
    - app/src/main/java/com/aircast/ui/browser/BrowserWebViewClient.kt
  modified:
    - app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt
decisions:
  - "BrowserWebViewClient made open class so fallback evaluateJavascript branch can subclass it"
  - "onLoadingFinished added as 4th BrowserWebViewClient param — prevents isLoading stuck true bug"
  - "shouldInterceptRequest always returns null — returning non-null for video breaks playback"
  - "Blob URLs filtered in both JS (startsWith blob:) and Kotlin (isVideoUrl skips blob: scheme implicitly via extension check)"
metrics:
  duration: "~8 min"
  completed: "2026-03-16"
  tasks_completed: 2
  tasks_total: 2
---

# Phase 05 Plan 02: JS Video Detection Engine Summary

**One-liner:** Two-layer video detection via MutationObserver+XHR/fetch JS injection and shouldInterceptRequest Kotlin fallback, wired through addDocumentStartJavaScript and addWebMessageListener with full API-level fallbacks.

## What Was Built

### video_detector.js (`app/src/main/res/raw/video_detector.js`)
JS injection script that runs before any page JS via `addDocumentStartJavaScript`. Three detection mechanisms:
1. **MutationObserver** — catches `<video src="...">` elements added dynamically to the DOM, including nested subtree elements and `loadstart` event for late-set `currentSrc`
2. **XHR intercept** — patches `XMLHttpRequest.prototype.open/send` to inspect response `content-type` headers for video MIME types and URL extension matching
3. **Fetch intercept** — patches `window.fetch` to inspect response headers on resolved promises

All three mechanisms filter blob: and data: URLs silently before calling `window.AirCastBridge.postMessage(url)`.

### BrowserWebViewClient (`app/src/main/java/com/aircast/ui/browser/BrowserWebViewClient.kt`)
`open` WebViewClient class with:
- `onPageStarted` → `onLoadingStarted()` lambda
- `onPageFinished` → `onLoadingFinished()` + `onPageChanged()` lambdas
- `doUpdateVisitedHistory` → `onPageChanged()` for SPA pushState navigations
- `shouldInterceptRequest` → extension-based video URL check, posts `onVideoDetected(url)` to main thread via `Handler(Looper.getMainLooper())`, always returns `null`

### BrowserScreen.kt wiring
The `AndroidView` factory now:
1. Reads `video_detector.js` from raw resources at WebView creation time
2. Checks `WebViewFeature.DOCUMENT_START_SCRIPT` support upfront
3. Sets `webViewClient` to `BrowserWebViewClient` (primary) or anonymous subclass that calls `evaluateJavascript` in `onPageFinished` (fallback)
4. Calls `WebViewCompat.addDocumentStartJavaScript` on supported WebView versions
5. Registers `AirCastBridge` via `addWebMessageListener` (primary) or `addJavascriptInterface` with Handler posting (fallback)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Missing onLoadingFinished caused isLoading stuck true**
- **Found during:** Task 2 — wiring BrowserWebViewClient into BrowserScreen
- **Issue:** The plan's BrowserWebViewClient constructor had 3 params: `onPageStarted`, `onPageChanged`, `onVideoDetected`. `onPageStarted` mapped to `onLoadingChanged(true)` but there was no param to call `onLoadingChanged(false)` in `onPageFinished`. The old inline client called `onLoadingChanged(false)` in its `onPageFinished`. Without it, the loading indicator would stick after every page load.
- **Fix:** Added `onLoadingFinished: () -> Unit` as a 4th constructor parameter to `BrowserWebViewClient`. Called in `onPageFinished` before `onPageChanged`. All factory sites pass `{ onLoadingChanged(false) }`.
- **Files modified:** `BrowserWebViewClient.kt`, `BrowserScreen.kt`
- **Commit:** `b02150c`

## Self-Check

- [x] `app/src/main/res/raw/video_detector.js` exists
- [x] `app/src/main/java/com/aircast/ui/browser/BrowserWebViewClient.kt` exists
- [x] `app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt` updated
- [x] Build passes: `./gradlew :app:assembleDebug` — BUILD SUCCESSFUL
- [x] `ff1b6b4` — Task 1 commit exists
- [x] `b02150c` — Task 2 commit exists
- [x] `shouldInterceptRequest` returns null (verified by code inspection — 2 return null statements, one in the extension function body)
- [x] `Looper.getMainLooper()` present in BrowserWebViewClient
- [x] `addDocumentStartJavaScript` + `addWebMessageListener` + `addJavascriptInterface` all present in BrowserScreen

## Self-Check: PASSED

## Phase 05 Readiness Notes

- 05-03 (FloatingCastBar) requires `BrowserUiState.detectedVideoUrls` — already populated by `onVideoDetected` in BrowserViewModel
- Blob URL limitation remains: sites using MediaSource API (Netflix, YouTube) will not trigger detection — documented in 05-RESEARCH.md
- JS injection failure modes are site-specific — 20-site corpus validation flagged for Phase 5 sign-off (existing STATE.md flag)
