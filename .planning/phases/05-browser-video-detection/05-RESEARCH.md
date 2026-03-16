# Phase 5: Browser + Video Detection - Research

**Researched:** 2026-03-16
**Domain:** Android WebView, JS injection, video URL detection, PiP
**Confidence:** HIGH

---

## Summary

This phase replaces the current stub BrowserScreen with a real embedded WebView browser. The hardest problem is video detection — catching URLs before they play in the page so the user can cast them instead. The project already has all the database infrastructure (HistoryDao, BookmarkDao, Room entities) and the cast trigger point (CastViewModel.castUrl). The gap is: (1) a working WebView in Compose, (2) a JS injection layer that intercepts videos, (3) a floating Cast button that appears on detection, and (4) PiP so the user can navigate away while casting continues.

The video detection stack is a two-layer approach. The primary layer is JS injection via `addDocumentStartJavaScript` (AndroidX WebKit) which overrides XHR, fetch, and observes the DOM. The secondary layer is `shouldInterceptRequest` which catches requests the JS bridge misses (e.g., direct `<video src>` navigations, some HLS segment requests). Together these cover the vast majority of video sites. Blob/MediaSource URLs are partially catchable via JS but cannot be intercepted by `shouldInterceptRequest` — that is a known limitation of all apps in this space.

PiP in this context means: user finds a video, taps Cast, video starts playing on TV. User then backgrounding the app pops it into PiP. The WebView keeps running, the cast session continues. The PiP window just shows the browser (or a minimal "casting" overlay). This requires: `android:supportsPictureInPicture="true"` in manifest + `android:configChanges` to prevent recreation + `setPictureInPictureParams()` with `setAutoEnterEnabled(true)` for API 31+.

**Primary recommendation:** Use `AndroidView { WebView }` in Compose with AndroidX WebKit for JS injection. Two-layer detection: `addDocumentStartJavaScript` + `shouldInterceptRequest`. Keep `BrowserViewModel` as the bridge between WebView callbacks and Compose state.

---

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| BROW-01 | WebView browser with URL bar and navigation (back/forward/refresh) | AndroidView wrapping android.webkit.WebView; WebBackForwardList for state; onPageFinished for URL/title updates |
| BROW-02 | JS injection detects video URLs on any webpage (XHR/fetch/blob/MutationObserver) | addDocumentStartJavaScript + addWebMessageListener (AndroidX WebKit); shouldInterceptRequest fallback |
| BROW-03 | Floating "Cast" button appears when video detected | State in BrowserViewModel (detectedVideoUrls: StateFlow); AnimatedVisibility FAB in Compose |
| BROW-04 | User can bookmark websites | BookmarkDao.insert() already wired; toolbar bookmark icon reads WebView.url + WebView.title |
| BROW-05 | Browser history shows real URLs and page titles | onPageFinished provides real url+title; HistoryDao.insert() persists them |
| BROW-06 | Picture-in-Picture mode while casting | PictureInPictureParams + setAutoEnterEnabled(true) API 31+; onUserLeaveHint fallback for API 26-30 |
</phase_requirements>

---

## Standard Stack

### Core

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| `android.webkit.WebView` | platform (minSdk 26) | The embedded browser engine | Only embedded browser option on Android |
| `androidx.webkit:webkit` | 1.12.x (latest) | addDocumentStartJavaScript, addWebMessageListener, WebViewCompat | Backports modern WebView APIs, feature-gated |
| `androidx.compose.ui:ui` | via BOM 2024.12.01 | AndroidView Composable wraps WebView | Already in project |
| Hilt | 2.56.1 | BrowserViewModel injection | Already in project |
| Room | 2.7.1 | HistoryDao, BookmarkDao | Already in project, DAOs exist |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `androidx.core:core-ktx` | 1.13.1 | `Activity.enterPictureInPictureMode()`, PictureInPictureParams | PiP setup |
| Coil | 3.1.0 | Load favicon URLs in bookmarks list | Already in project |

### Additions Required

```kotlin
// Add to libs.versions.toml
webkit = "1.12.1"   // check latest at https://developer.android.com/jetpack/androidx/releases/webkit

// Add to [libraries]
webkit = { group = "androidx.webkit", name = "webkit", version.ref = "webkit" }

// Add to app/build.gradle.kts dependencies
implementation(libs.webkit)
```

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| `android.webkit.WebView` | Accompanist WebView | Accompanist web is deprecated — don't use it |
| `addDocumentStartJavaScript` | `evaluateJavascript` in `onPageFinished` | `onPageFinished` fires AFTER page scripts run — race condition means videos can load before injection; addDocumentStartJavaScript fires before any page JS |
| `addWebMessageListener` | `addJavascriptInterface` | Both work; addWebMessageListener is the modern API, requires feature check |

---

## Architecture Patterns

### Recommended Project Structure

```
ui/browser/
├── BrowserScreen.kt          # Composable — AndroidView(WebView), toolbar, cast FAB
├── BrowserViewModel.kt       # NEW — manages URL state, video detections, bookmark/history writes
├── VideoDetectionBridge.kt   # NEW — JS string constants + shouldInterceptRequest logic
└── BrowserWebViewClient.kt   # NEW — WebViewClient subclass wired to ViewModel callbacks
```

### Pattern 1: WebView in Compose via AndroidView

**What:** Wrap `android.webkit.WebView` in `AndroidView` composable. Hold the instance in `rememberSaveable` or pass through ViewModel. The WebView must survive recomposition.

**When to use:** Every time WebView is embedded in Compose. Never use Accompanist WebView (deprecated).

**Example:**
```kotlin
// Source: https://developer.android.com/develop/ui/views/layout/webapps/webview
@Composable
fun BrowserWebView(
    url: String,
    onVideoDetected: (String) -> Unit,
    onPageUrlChanged: (String, String) -> Unit, // url, title
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // rememberUpdatedState avoids stale lambda captures across recompositions
    val currentOnVideoDetected by rememberUpdatedState(onVideoDetected)
    val currentOnPageChanged by rememberUpdatedState(onPageUrlChanged)

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true

                webViewClient = BrowserWebViewClient(currentOnPageChanged)
                webChromeClient = object : WebChromeClient() {
                    override fun onReceivedTitle(view: WebView?, title: String?) {
                        // onReceivedTitle is the canonical way to get titles
                    }
                }

                // Modern API: inject JS before page scripts
                if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                    WebViewCompat.addDocumentStartJavaScript(
                        this,
                        VideoDetectionBridge.INJECT_SCRIPT,
                        setOf("*")
                    )
                }

                // Modern API: receive JS postMessage calls as native callbacks
                if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
                    WebViewCompat.addWebMessageListener(
                        this, "AirCastBridge", setOf("*")
                    ) { _, message, _, _, _ ->
                        message.data?.let { currentOnVideoDetected(it) }
                    }
                } else {
                    // Fallback: addJavascriptInterface
                    addJavascriptInterface(
                        VideoJsBridge { url -> currentOnVideoDetected(url) },
                        "AirCastBridge"
                    )
                }

                if (url.isNotBlank()) loadUrl(url)
            }
        },
        update = { webView ->
            // Called on recomposition — only load if URL changed
        },
        modifier = modifier
    )
}
```

### Pattern 2: Two-Layer Video Detection

**What:** JS injection catches most dynamic video URLs; `shouldInterceptRequest` catches requests the JS bridge misses.

**Layer 1 — JS injection script (runs before page JS):**
```javascript
// Source: pattern derived from Android WebView docs + open-source WebCast analysis
(function() {
    // 1. MutationObserver — catches dynamically added <video> elements
    const observer = new MutationObserver(mutations => {
        mutations.forEach(m => {
            m.addedNodes.forEach(node => {
                if (node.tagName === 'VIDEO' && node.src && !node.src.startsWith('blob:')) {
                    window.AirCastBridge.postMessage(node.src);
                }
                // Also check nested children
                node.querySelectorAll && node.querySelectorAll('video[src]').forEach(v => {
                    if (!v.src.startsWith('blob:')) window.AirCastBridge.postMessage(v.src);
                });
            });
        });
    });
    observer.observe(document, { childList: true, subtree: true });

    // 2. XHR intercept — catch video MIME responses
    const origOpen = XMLHttpRequest.prototype.open;
    XMLHttpRequest.prototype.open = function(method, url) {
        this._url = url;
        return origOpen.apply(this, arguments);
    };
    const origSend = XMLHttpRequest.prototype.send;
    XMLHttpRequest.prototype.send = function() {
        this.addEventListener('readystatechange', function() {
            if (this.readyState === 4) {
                const ct = this.getResponseHeader('content-type') || '';
                if (isVideoMime(ct) || isVideoUrl(this._url)) {
                    window.AirCastBridge.postMessage(this._url);
                }
            }
        });
        return origSend.apply(this, arguments);
    };

    // 3. Fetch intercept
    const origFetch = window.fetch;
    window.fetch = function(input, init) {
        const url = typeof input === 'string' ? input : input.url;
        return origFetch.apply(this, arguments).then(response => {
            const ct = response.headers.get('content-type') || '';
            if (isVideoMime(ct) || isVideoUrl(url)) {
                window.AirCastBridge.postMessage(url);
            }
            return response;
        });
    };

    // Helper: detect video MIME type
    function isVideoMime(ct) {
        return ct.startsWith('video/') || ct.includes('mpegurl') || ct.includes('x-mpegurl');
    }

    // Helper: detect video URL by extension
    function isVideoUrl(url) {
        if (!url) return false;
        const clean = url.split('?')[0].toLowerCase();
        return /\.(mp4|m3u8|webm|mkv|avi|mov|flv|ts|mpd)(\?|$)/.test(clean);
    }
})();
```

**Layer 2 — shouldInterceptRequest (Kotlin, fallback):**
```kotlin
// Source: https://developer.android.com/reference/android/webkit/WebViewClient#shouldInterceptRequest
override fun shouldInterceptRequest(
    view: WebView,
    request: WebResourceRequest
): WebResourceResponse? {
    val url = request.url.toString()
    if (isVideoUrl(url)) {
        onVideoDetected(url)
    }
    return null // always null — let WebView handle the request normally
}

private fun isVideoUrl(url: String): Boolean {
    val clean = url.substringBefore("?").lowercase()
    return clean.endsWith(".mp4") || clean.endsWith(".m3u8") ||
           clean.endsWith(".webm") || clean.endsWith(".mpd") ||
           clean.endsWith(".ts") || clean.endsWith(".mkv")
}
```

**Note:** `shouldInterceptRequest` runs on a background thread. Post to main thread before touching ViewModel state.

### Pattern 3: Floating Cast Button (AnimatedVisibility FAB)

**What:** A FAB that slides in from the bottom when `detectedVideoUrls` is non-empty.

```kotlin
// Source: Compose Material3 docs
val detectedVideos by viewModel.detectedVideoUrls.collectAsStateWithLifecycle()

AnimatedVisibility(
    visible = detectedVideos.isNotEmpty(),
    enter = slideInVertically { it } + fadeIn(),
    exit = slideOutVertically { it } + fadeOut()
) {
    FloatingActionButton(
        onClick = { viewModel.onCastVideoTapped(detectedVideos.first()) },
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 16.dp, bottom = if (tier == FREE) 72.dp else 16.dp)
            // 72dp clears the AdBannerView; 16dp for PREMIUM
    ) {
        Icon(Icons.Default.Cast, contentDescription = "Cast detected video")
    }
}
```

### Pattern 4: PiP Setup

**What:** Allow the browser activity to enter PiP when the user presses Home while a cast is active.

**Manifest changes required:**
```xml
<!-- In AndroidManifest.xml, update existing MainActivity entry -->
<activity
    android:name=".MainActivity"
    android:exported="true"
    android:supportsPictureInPicture="true"
    android:configChanges="orientation|screenLayout|screenSize|smallestScreenSize"
    android:theme="@style/Theme.AirCast"
    android:windowSoftInputMode="adjustResize">
```

**Compose PiP setup (in MainActivity or top-level composable):**
```kotlin
// Source: https://developer.android.com/develop/ui/compose/system/pip-setup
@Composable
fun SetupPipIfCasting(isCasting: Boolean) {
    val context = LocalContext.current

    // API 31+ auto-enter on Home press
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        LaunchedEffect(isCasting) {
            val params = PictureInPictureParams.Builder()
                .setAutoEnterEnabled(isCasting)
                .build()
            context.findActivity().setPictureInPictureParams(params)
        }
    }

    // API 26-30: manual enter in onUserLeaveHint
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        DisposableEffect(isCasting) {
            val listener = Runnable {
                if (isCasting) {
                    context.findActivity().enterPictureInPictureMode(
                        PictureInPictureParams.Builder().build()
                    )
                }
            }
            context.findActivity().addOnUserLeaveHintListener(listener)
            onDispose { context.findActivity().removeOnUserLeaveHintListener(listener) }
        }
    }
}

// Helper — required by PiP Compose APIs
fun Context.findActivity(): ComponentActivity {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is ComponentActivity) return ctx
        ctx = ctx.baseContext
    }
    throw IllegalStateException("findActivity() must be called in an Activity context")
}
```

### Anti-Patterns to Avoid

- **Creating a new WebView on every recomposition:** `AndroidView` factory runs once; don't call `loadUrl` inside `update {}` unconditionally — only when the URL has actually changed.
- **Calling `webView.evaluateJavascript` in `onPageFinished` for injection:** The JS script runs AFTER page JS. Use `addDocumentStartJavaScript` so the XHR/fetch overrides are in place before site code runs.
- **Returning a non-null `WebResourceResponse` from `shouldInterceptRequest` for video:** This would swallow the request — the video won't play in the page. Always return `null` for video URLs; just record them.
- **Storing WebView reference in ViewModel:** ViewModel outlives Activity — memory leak. Keep WebView reference in the Composable scope or a custom rememberWebView helper.
- **Blocking `shouldInterceptRequest`'s background thread:** This method is called on a non-main thread. Any ViewModel/StateFlow update must use `Handler(Looper.getMainLooper()).post {}` or `viewModelScope.launch(Dispatchers.Main)`.
- **Using `setAllowFileAccess(true)` + `setAllowUniversalAccessFromFileURLs(true)`:** Security risk; not needed for this use case.

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| URL normalization + http/https prefix | Custom regex | `Uri.parse()` + prepend `https://` if no scheme | Edge cases: `www.youtube.com`, `youtube.com`, `http://` |
| Favicon loading | Manual HTTP fetch | Coil `AsyncImage` with `https://www.google.com/s2/favicons?domain=$domain&sz=32` | No direct API needed, Google's favicon service works for all domains |
| Video URL deduplication | Custom Set with complex logic | `LinkedHashSet` in ViewModel — insert is idempotent | Simple and correct |
| WebView back stack | Custom history list | `webView.canGoBack()` + `webView.goBack()` | WebView manages its own back/forward list |
| History deduplication | Custom logic | `OnConflictStrategy.REPLACE` in HistoryDao with `pageUrl` as PK | Already in schema — just use it |
| WebView lifecycle handling in Compose | Manual reference management | `AndroidView` factory + `DisposableEffect` for `webView.destroy()` | Standard pattern |

**Key insight:** WebView already manages its own navigation history, cache, and cookies. Don't replicate what the WebView already does.

---

## Common Pitfalls

### Pitfall 1: addDocumentStartJavaScript Feature Not Supported

**What goes wrong:** `WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)` returns false on some devices. The JS injection silently doesn't happen. Video detection only works via `shouldInterceptRequest` (URL extension matching only).

**Why it happens:** `DOCUMENT_START_SCRIPT` requires a minimum WebView APK version. On Android 26-29 devices with older, un-updated WebView installs it may not be available.

**How to avoid:** Always check `WebViewFeature.isFeatureSupported` before calling. Fall back to `evaluateJavascript` in `onPageFinished` as a degraded mode — it won't catch dynamically loaded videos but works for static `<video>` tags.

**Warning signs:** Test on a clean API 26/27 emulator. If no videos are detected on a static page with a `<video>` tag, the injection isn't running.

### Pitfall 2: JS Bridge Object Name Collision

**What goes wrong:** `addWebMessageListener` registers `window.AirCastBridge` on the page. Some sites may use the same global name and overwrite it. `postMessage` calls stop arriving.

**Why it happens:** JavaScript global namespace pollution.

**How to avoid:** Use a unique, unlikely name (`window.__aircast__` or `window.AirCastBridge_v1`). Keep the name consistent between the injected JS and the `addWebMessageListener` call.

### Pitfall 3: shouldInterceptRequest Called on Background Thread

**What goes wrong:** `viewModel.addDetectedVideo(url)` called directly from `shouldInterceptRequest` → `StateFlow.value` updated from background thread → crash or missed updates.

**Why it happens:** `WebViewClient.shouldInterceptRequest` explicitly runs on a thread pool thread, not main thread.

**How to avoid:**
```kotlin
override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
    val url = request.url.toString()
    if (isVideoUrl(url)) {
        Handler(Looper.getMainLooper()).post { onVideoDetected(url) }
    }
    return null
}
```

**Warning signs:** `android.view.ViewRootImpl$CalledFromWrongThreadException` or `IllegalStateException: Only the original thread that created a view hierarchy can touch its views`.

### Pitfall 4: WebView Memory Leak via Compose

**What goes wrong:** WebView holds a reference to the Activity context. If recomposition recreates the WebView, the old one isn't destroyed. Memory grows unboundedly.

**Why it happens:** `AndroidView` factory creates a new instance on each factory invocation. If not handled, config changes or recompositions leak old instances.

**How to avoid:**
```kotlin
// In the AndroidView composable:
DisposableEffect(Unit) {
    onDispose { webView.destroy() }
}
```
Or use `key(url)` only when you explicitly want to recreate. Prefer `update` callback for URL changes.

### Pitfall 5: URL Bar Shows Redirected URL Instead of Typed URL

**What goes wrong:** User types `youtube.com`, gets redirected to `https://www.youtube.com/`. URL bar shows the original typed URL, not the final URL.

**Why it happens:** `onPageStarted` fires with the initial URL, `onPageFinished` fires with the final URL after redirects.

**How to avoid:** Update the URL bar in `onPageFinished(view, url)`, not `onPageStarted`. Also override `doUpdateVisitedHistory(view, url, isReload)` for single-page apps that use pushState.

### Pitfall 6: Blob URL Cannot Be Intercepted

**What goes wrong:** Sites that use MediaSource API create `blob:` URLs. Neither `shouldInterceptRequest` nor the XHR/fetch intercept will catch the actual stream URL.

**Why it happens:** Blob URLs are internal to the browser process. The underlying network request may come from a Web Worker or internal MediaSource buffer.

**How to avoid:** This is a fundamental limitation. Accept it. The JS injection approach can potentially catch the XHR request that fills the MediaSource, but the blob URL itself is useless to the cast pipeline. Document this as a known limitation.

**Warning signs:** Stream URL starts with `blob:https://`.

### Pitfall 7: PiP Crashes with Invalid Aspect Ratio

**What goes wrong:** `setAspectRatio(Rational(w, h))` with w or h = 0, or a ratio outside 2.39:1 to 1:2.39, causes `IllegalArgumentException`.

**Why it happens:** Android enforces PiP aspect ratio bounds strictly.

**How to avoid:** Don't set aspect ratio for the browser PiP window. The browser doesn't have a video — it's just showing the page. Use default aspect ratio (no `setAspectRatio` call), or use 16:9 as a safe default.

---

## Code Examples

Verified patterns from official sources:

### BrowserWebViewClient skeleton

```kotlin
// Source: https://developer.android.com/reference/android/webkit/WebViewClient
class BrowserWebViewClient(
    private val onPageChanged: (url: String, title: String) -> Unit,
    private val onVideoDetected: (url: String) -> Unit
) : WebViewClient() {

    override fun onPageFinished(view: WebView?, url: String?) {
        val resolvedUrl = url ?: return
        val title = view?.title ?: resolvedUrl
        onPageChanged(resolvedUrl, title)
    }

    override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
        // Catches SPA pushState navigations that don't trigger onPageFinished
        val resolvedUrl = url ?: return
        val title = view?.title ?: resolvedUrl
        if (!isReload) onPageChanged(resolvedUrl, title)
    }

    override fun shouldInterceptRequest(
        view: WebView,
        request: WebResourceRequest
    ): WebResourceResponse? {
        val url = request.url.toString()
        if (isVideoUrl(url)) {
            Handler(Looper.getMainLooper()).post { onVideoDetected(url) }
        }
        return null
    }

    private fun isVideoUrl(url: String): Boolean {
        val clean = url.substringBefore("?").lowercase()
        return VIDEO_EXTENSIONS.any { clean.endsWith(it) }
    }

    companion object {
        private val VIDEO_EXTENSIONS = listOf(".mp4", ".m3u8", ".webm", ".mpd", ".ts", ".mkv", ".mov")
    }
}
```

### BrowserViewModel skeleton

```kotlin
// Source: architecture pattern — Hilt + StateFlow
@HiltViewModel
class BrowserViewModel @Inject constructor(
    private val historyDao: HistoryDao,
    private val bookmarkDao: BookmarkDao,
    private val castViewModel: CastViewModel // or inject separately
) : ViewModel() {

    private val _currentUrl = MutableStateFlow("")
    val currentUrl: StateFlow<String> = _currentUrl.asStateFlow()

    private val _currentTitle = MutableStateFlow("")
    val currentTitle: StateFlow<String> = _currentTitle.asStateFlow()

    // Detected video URLs on the current page — cleared on navigation
    private val _detectedVideoUrls = MutableStateFlow<List<String>>(emptyList())
    val detectedVideoUrls: StateFlow<List<String>> = _detectedVideoUrls.asStateFlow()

    fun onPageChanged(url: String, title: String) {
        _currentUrl.value = url
        _currentTitle.value = title
        _detectedVideoUrls.value = emptyList() // clear detections on navigation
        viewModelScope.launch {
            historyDao.insert(
                HistoryEntry(
                    pageUrl = url,
                    videoUrl = "", // no video yet
                    title = title,
                    thumbnailUrl = null
                )
            )
        }
    }

    fun onVideoDetected(url: String) {
        val current = _detectedVideoUrls.value
        if (url !in current) {
            _detectedVideoUrls.value = current + url
        }
    }

    fun bookmarkCurrentPage() {
        val url = _currentUrl.value
        val title = _currentTitle.value
        if (url.isBlank()) return
        viewModelScope.launch {
            bookmarkDao.insert(
                Bookmark(
                    url = url,
                    title = title.ifBlank { url },
                    faviconUrl = "https://www.google.com/s2/favicons?domain=${Uri.parse(url).host}&sz=32"
                )
            )
        }
    }

    fun castVideo(videoUrl: String, title: String) {
        // Delegate to CastViewModel — already knows selected device + protocol
        // Either share CastViewModel or use a use-case/repository
    }
}
```

### URL normalization helper

```kotlin
// Source: derived from Uri.parse() docs
fun normalizeUrl(input: String): String {
    val trimmed = input.trim()
    return when {
        trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
        trimmed.contains(".") -> "https://$trimmed"
        else -> "https://www.google.com/search?q=${Uri.encode(trimmed)}"
    }
}
```

---

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Accompanist WebView composable | Raw `AndroidView { WebView }` | Accompanist web deprecated ~2023 | Must use AndroidView directly |
| `evaluateJavascript` in `onPageFinished` | `addDocumentStartJavaScript` | AndroidX WebKit 1.6.0 (2022) | Script runs before page JS — no race condition |
| `addJavascriptInterface` | `addWebMessageListener` | AndroidX WebKit 1.6.0 (2022) | Safer, origin-scoped, modern API; old one still works as fallback |
| Manual PiP entry (`enterPictureInPictureMode`) | `setAutoEnterEnabled(true)` | Android 12 (API 31) | Auto-enters on swipe-up/Home press; no button needed |

**Deprecated/outdated:**
- **Accompanist WebView:** Deprecated. Do not use `com.google.accompanist:accompanist-webview`. Use `AndroidView { WebView }`.
- **`addJavascriptInterface` without `@JavascriptInterface` annotation:** Causes security exception on API 17+. Always annotate bridge methods.

---

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | Android instrumented tests (JUnit4 + Espresso) or Robolectric for unit tests |
| Config file | None detected — Wave 0 gap |
| Quick run command | `./gradlew :app:testDebugUnitTest` |
| Full suite command | `./gradlew :app:connectedDebugAndroidTest` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| BROW-01 | URL normalization (no scheme → prepend https://) | unit | `./gradlew :app:testDebugUnitTest --tests "*.BrowserViewModelTest"` | ❌ Wave 0 |
| BROW-02 | Video URL detection via extension matching | unit | `./gradlew :app:testDebugUnitTest --tests "*.VideoDetectionTest"` | ❌ Wave 0 |
| BROW-03 | detectedVideoUrls StateFlow emits on video found | unit | `./gradlew :app:testDebugUnitTest --tests "*.BrowserViewModelTest"` | ❌ Wave 0 |
| BROW-04 | Bookmark insert writes to DB | unit (Room in-memory) | `./gradlew :app:testDebugUnitTest --tests "*.BookmarkTest"` | ❌ Wave 0 |
| BROW-05 | History insert on page navigation | unit (Room in-memory) | `./gradlew :app:testDebugUnitTest --tests "*.HistoryTest"` | ❌ Wave 0 |
| BROW-06 | PiP manifest flag present | manual / manifest inspection | manual | N/A |
| BROW-02 | JS injection script syntax valid | manual — load test page in emulator | manual | N/A |

### Sampling Rate
- **Per task commit:** `./gradlew :app:testDebugUnitTest`
- **Per wave merge:** `./gradlew :app:testDebugUnitTest`
- **Phase gate:** All unit tests green + manual browser smoke test on emulator

### Wave 0 Gaps

- [ ] `app/src/test/java/com/aircast/ui/browser/BrowserViewModelTest.kt` — covers BROW-01, BROW-03
- [ ] `app/src/test/java/com/aircast/ui/browser/VideoDetectionTest.kt` — covers BROW-02 URL matching logic
- [ ] `app/src/test/java/com/aircast/data/db/BookmarkTest.kt` — covers BROW-04
- [ ] `app/src/test/java/com/aircast/data/db/HistoryTest.kt` — covers BROW-05
- [ ] Framework install: `./gradlew :app:testDebugUnitTest` should already work — JUnit4 is standard Android

---

## Open Questions

1. **CastViewModel access from BrowserViewModel**
   - What we know: CastViewModel.castUrl() is the entry point for starting a cast. BrowserViewModel needs to trigger it.
   - What's unclear: Should BrowserViewModel inject CastViewModel directly (coupling) or use a shared repository/use-case layer?
   - Recommendation: Inject CastViewModel into BrowserViewModel via Hilt `@HiltViewModel` — both are scoped to the same NavBackStackEntry or use a shared Activity-scoped ViewModel. Keep it simple for this phase.

2. **Multiple detected videos UI**
   - What we know: Some pages have multiple `<video>` elements (ads + main content). `detectedVideoUrls` is a List.
   - What's unclear: Phase says "floating Cast button" (singular). Does tapping it cast the first? Show a picker?
   - Recommendation: Tap casts `detectedVideoUrls.first()`. If more than one found, show a small badge count. A picker can be deferred.

3. **`addDocumentStartJavaScript` on API 26-29 without feature support**
   - What we know: The feature requires a sufficiently new WebView APK, not necessarily a new Android OS version.
   - What's unclear: In practice, how many API 26-29 devices have an old-enough WebView to not have this feature?
   - Recommendation: Use `WebViewFeature.isFeatureSupported` runtime check. Fallback to `evaluateJavascript` in `onPageFinished`. Document the degraded experience.

4. **SPA navigation (pushState) and history**
   - What we know: `onPageFinished` doesn't fire for pushState navigations (React/Angular apps). `doUpdateVisitedHistory` fires for URL changes including pushState.
   - What's unclear: Page title may lag — `document.title` may not be updated when `doUpdateVisitedHistory` fires.
   - Recommendation: Use `doUpdateVisitedHistory` for URL but fetch title with `evaluateJavascript("document.title", ...)` callback. Or accept the lag — history entry will show URL if title is blank.

---

## Sources

### Primary (HIGH confidence)
- Android Developers — WebView docs: https://developer.android.com/develop/ui/views/layout/webapps/webview
- Android Developers — PiP Compose setup: https://developer.android.com/develop/ui/compose/system/pip-setup
- Android Developers — PiP overview: https://developer.android.com/develop/ui/compose/system/picture-in-picture
- AndroidX WebViewCompat API reference: https://developer.android.com/reference/kotlin/androidx/webkit/WebViewCompat
- AndroidX WebViewFeature API reference: https://developer.android.com/reference/androidx/webkit/WebViewFeature

### Secondary (MEDIUM confidence)
- AndroidX WebKit releases (addDocumentStartJavaScript added ~1.6.0, 2022): https://developer.android.com/jetpack/androidx/releases/webkit
- Android-WebCast open-source (shouldInterceptRequest + URL regex approach): https://github.com/warren-bank/Android-WebCast
- Intercepting requests in Android WebView (shouldInterceptRequest + null return): https://joshuatz.com/posts/2021/webview-intercepting-and-blocking-requests/

### Tertiary (LOW confidence)
- XHR/fetch interception technique (pattern from multiple sources, not officially documented): https://medium.com/@nachare.reena8/capturing-xhr-and-fetch-post-requests-in-android-webview-9191979e8d9b (403 on fetch)
- addDocumentStartJavaScript API 34 requirement claim (single source, may be device-specific): LOW — use `isFeatureSupported` regardless

---

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — WebView + AndroidX WebKit + Room DAOs are well-documented, all already in project or straightforward add
- Architecture: HIGH — AndroidView pattern, ViewModel/StateFlow wiring, shouldInterceptRequest are standard
- JS injection script: MEDIUM — XHR/fetch override pattern is widely used but not in official docs; MutationObserver is standard Web API
- Blob/MediaSource limitation: HIGH — fundamental browser limitation, confirmed by multiple sources
- addDocumentStartJavaScript availability on API 26-29: MEDIUM — WebView auto-updates on Play Services devices makes this likely available, but exact floor version not confirmed

**Research date:** 2026-03-16
**Valid until:** 2026-04-16 (stable APIs; WebKit releases every ~2 months)
