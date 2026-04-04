# Phase 4: GeckoView Integration - Research

**Researched:** 2026-04-03
**Domain:** GeckoView (Mozilla), Android WebView replacement, GPU process isolation
**Confidence:** HIGH (core API), MEDIUM (GPU isolation behavior on Mali), HIGH (JS injection constraint)

---

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| BROW-01 | Replace Android WebView with GeckoView — no GPU crashes on any device (Mali, Adreno, PowerVR) | GeckoRuntime runs Gecko in a separate process with optional GPU process isolation via `isolatedProcessEnabled(true)` — this is the architectural fix for Mali BAD_ALLOC |
| BROW-04 | Basic browser features: URL bar, back/forward, refresh, bookmarks, history | GeckoSession exposes `goBack()`, `goForward()`, `reload()`, `load()`. NavigationDelegate provides `onCanGoBack`/`onCanGoForward`. BookmarkDao/HistoryDao are engine-agnostic — no changes needed |
| BROW-05 | Desktop mode toggle in toolbar | `GeckoSessionSettings.setViewportMode(VIEWPORT_MODE_DESKTOP)` + `setUserAgentMode(USER_AGENT_MODE_DESKTOP)` — live toggle without recreating session |
| BROW-06 | Browser feels fast and responsive on budget devices (Infinix X6833B baseline) | GeckoView GPU process isolation eliminates BAD_ALLOC crash. GPU process runs in separate process — if it crashes, main app continues. Software fallback removed |
</phase_requirements>

---

## Summary

GeckoView is Mozilla's embeddable browser engine used in Firefox for Android. It replaces Android WebView entirely and runs the Gecko engine in a separate process, which is the architectural fix for Mali GPU BAD_ALLOC crashes — the crash happens inside the GPU process and is contained there, not in the main app.

The central constraint that shapes this entire phase: **GeckoView has no `evaluateJavascript()` API**. Unlike Android WebView, you cannot inject JavaScript directly into a page. The only supported path is to bundle a WebExtension (in `assets/`) and communicate via native messaging ports. For Phase 4, the video_detector.js injection is deferred to Phase 5 (WebExtension). Phase 4 focuses on getting GeckoView rendering pages correctly with full navigation, cookie/header bridging via the extension approach, and desktop mode.

The existing `BrowserWebViewClient` header-capture logic (which relies on `shouldInterceptRequest`) has no GeckoView equivalent. GeckoView does not expose request headers to the embedder. For header/cookie bridging to `MediaProxyServer`, the replacement strategy is: read cookies from GeckoView's internal cookie store using `StorageController`, and capture the current URL's cookies manually for the proxy when casting is initiated.

**Primary recommendation:** Wrap `GeckoView` in `AndroidView` composable (direct drop-in for the existing `CastWebView` composable), set `isolatedProcessEnabled(true)` on `GeckoRuntimeSettings`, implement the four key delegates (Navigation, Content, Progress, HistoryDelegate), and replace `BrowserWebViewClient` with a `GeckoSessionDelegateAdapter`.

---

## Standard Stack

### Core
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| `org.mozilla.geckoview:geckoview` | `136.0.*` (stable channel) | Mozilla Gecko engine embedded in Android | Only Mozilla-maintained embeddable Gecko; used by Firefox for Android, Focus |
| Maven repository | `https://maven.mozilla.org/maven2/` | GeckoView is not on Maven Central | Required — not in JCenter or Google Maven |

**Version selection:** Latest stable confirmed from Maven metadata is `136.0.*` (confirmed 2026-04 range). The artifact follows Firefox versioning — new major release every 4 weeks. Use `136.0.*` with a wildcard timestamp, or pin the full timestamp. Firefox 136 shipped stable March 2025. Latest nightly seen is 149 (March 2026). Recommend using stable `136.0.*` for Play Store launch path.

**Three artifact flavors (pick ONE):**
- `geckoview` — fat AAR, all ABIs bundled (largest APK, simplest Gradle)
- `geckoview-armeabi-v7a` / `geckoview-arm64-v8a` / `geckoview-x86_64` — per-ABI, use with ABI splits for smaller APK

For Phase 4, use the fat AAR during development. Add ABI splits in Phase 7 (Play Store).

### Supporting
| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| Existing `androidx.webkit:webkit` | already in deps | **Remove after GeckoView is working** — no longer needed | Remove |
| Existing `OkHttp` | already in deps | HEAD-check in BrowserWebViewClient — keep for proxy use, remove from browser layer | Keep for MediaProxyServer |

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| GeckoView stable | GeckoView nightly | Nightly has newest APIs but changes weekly, unstable for production |
| Fat geckoview AAR | Per-ABI splits | Per-ABI splits save ~30MB per user download but need ABI split Gradle config — defer to Phase 7 |

**Installation:**
```kotlin
// settings.gradle.kts — add Mozilla Maven
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://maven.mozilla.org/maven2/")
    }
}
```

```kotlin
// app/build.gradle.kts
implementation("org.mozilla.geckoview:geckoview:136.0.20250311064458")
```

**Remove:**
```kotlin
// Remove this — no longer needed once GeckoView is in:
// implementation(libs.webkit)
```

---

## Architecture Patterns

### Recommended Project Structure

```
ui/browser/
├── CastWebView.kt          → DELETE (replaced by GeckoWebView.kt)
├── BrowserWebViewClient.kt → DELETE (replaced by GeckoSessionAdapter.kt)
├── GeckoWebView.kt         → NEW: Compose AndroidView wrapper for GeckoView
├── GeckoSessionAdapter.kt  → NEW: Navigation + Content + Progress + History delegates
├── GeckoRuntimeHolder.kt   → NEW: Singleton GeckoRuntime (Application scope)
├── BrowserScreen.kt        → UPDATE: swap CastWebView ref → GeckoWebView ref
├── BrowserViewModel.kt     → MINOR UPDATE: remove WebView-specific refs
├── BrowserToolbar.kt       → NO CHANGE
└── (other files)           → NO CHANGE

di/
└── GeckoModule.kt          → NEW: @Singleton GeckoRuntime provider
```

### Pattern 1: GeckoRuntime Singleton (Application-scoped)

**What:** GeckoRuntime must be created once per process. Creating it twice crashes. Use a Hilt singleton.

**When to use:** Always — there is exactly one GeckoRuntime per app process.

```kotlin
// Source: https://firefox-source-docs.mozilla.org/mobile/android/geckoview/consumer/geckoview-quick-start.html
// GeckoRuntimeHolder.kt (or via Hilt module)
@Singleton
class GeckoRuntimeHolder @Inject constructor(
    @ApplicationContext private val context: Context
) {
    val runtime: GeckoRuntime by lazy {
        GeckoRuntime.create(
            context,
            GeckoRuntimeSettings.Builder()
                .isolatedProcessEnabled(true)   // GPU crash isolation — KEY for Mali fix
                .javaScriptEnabled(true)
                .remoteDebuggingEnabled(BuildConfig.DEBUG)
                .consoleOutput(BuildConfig.DEBUG)
                .build()
        )
    }
}
```

**Hilt module:**
```kotlin
@Module
@InstallIn(SingletonComponent::class)
object GeckoModule {
    @Provides @Singleton
    fun provideGeckoRuntime(holder: GeckoRuntimeHolder): GeckoRuntime = holder.runtime
}
```

### Pattern 2: GeckoWebView Compose Composable

**What:** Replace `CastWebView.kt` (AndroidView wrapping android.webkit.WebView) with `GeckoWebView.kt` (AndroidView wrapping org.mozilla.geckoview.GeckoView).

**When to use:** Called from BrowserScreen exactly where CastWebView is called now.

```kotlin
// Source: delegate pattern from official GeckoView quick-start docs
@Composable
internal fun GeckoWebView(
    runtime: GeckoRuntime,
    headerStore: HeaderStore,
    onSessionCreated: (GeckoSession) -> Unit,
    onPageChanged: (String, String, Boolean, Boolean) -> Unit,
    onLoadingChanged: (Boolean) -> Unit,
    onVideoDetected: (String) -> Unit,   // Phase 5 only — pass through for now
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

    val adapter = remember {
        GeckoSessionAdapter(
            session = session,
            headerStore = headerStore,
            onPageChanged = onPageChanged,
            onLoadingChanged = onLoadingChanged,
            onVideoDetected = onVideoDetected
        )
    }

    LaunchedEffect(desktopMode) {
        session.settings.viewportMode = if (desktopMode)
            GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
        else
            GeckoSessionSettings.VIEWPORT_MODE_MOBILE
        session.settings.userAgentMode = if (desktopMode)
            GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
        else
            GeckoSessionSettings.USER_AGENT_MODE_MOBILE
    }

    LaunchedEffect(jsEnabled) {
        session.settings.allowJavascript = jsEnabled
    }

    AndroidView(
        factory = { ctx ->
            GeckoView(ctx).also { geckoView ->
                if (!session.isOpen) session.open(runtime)
                geckoView.setSession(session)
                onSessionCreated(session)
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
```

### Pattern 3: GeckoSessionAdapter (replaces BrowserWebViewClient)

**What:** Implements the four delegate interfaces that replace WebViewClient + WebChromeClient.

```kotlin
// Source: API from https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/GeckoSession.html
class GeckoSessionAdapter(
    private val session: GeckoSession,
    private val headerStore: HeaderStore,
    private val onPageChanged: (url: String, title: String, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    private val onLoadingChanged: (Boolean) -> Unit,
    private val onVideoDetected: (String) -> Unit
) {
    private var currentTitle: String = ""
    private var currentUrl: String = ""
    private var canGoBack: Boolean = false
    private var canGoForward: Boolean = false

    val navigationDelegate = object : GeckoSession.NavigationDelegate {
        override fun onLocationChange(
            session: GeckoSession,
            url: String?,
            perms: MutableList<ContentPermission>,
            hasUserGesture: Boolean
        ) {
            currentUrl = url ?: return
            onPageChanged(currentUrl, currentTitle, canGoBack, canGoForward)
        }

        override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
            this@GeckoSessionAdapter.canGoBack = canGoBack
        }

        override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
            this@GeckoSessionAdapter.canGoForward = canGoForward
        }

        override fun onLoadRequest(
            session: GeckoSession,
            request: GeckoSession.NavigationDelegate.LoadRequest
        ): GeckoResult<AllowOrDeny>? {
            // No header access here — capture strategy: read from StorageController at cast time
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
```

### Pattern 4: Desktop Mode Toggle (BROW-05)

**What:** Live toggle without recreating session. GeckoSessionSettings are mutable after session creation.

```kotlin
// Source: https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/GeckoSessionSettings.html
// Called from LaunchedEffect(desktopMode) in GeckoWebView:
session.settings.viewportMode = if (desktopMode)
    GeckoSessionSettings.VIEWPORT_MODE_DESKTOP   // 980 CSS px width, treats page as desktop
else
    GeckoSessionSettings.VIEWPORT_MODE_MOBILE

session.settings.userAgentMode = if (desktopMode)
    GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
else
    GeckoSessionSettings.USER_AGENT_MODE_MOBILE
```

### Pattern 5: Cookie/Header Bridging for MediaProxyServer (BROW-01 subproblem)

**What:** `BrowserWebViewClient.shouldInterceptRequest` captured request headers and cookies for every network request and stored them in `HeaderStore`. GeckoView has NO equivalent hook.

**GeckoView header access constraint (HIGH confidence):** `NavigationDelegate.onLoadRequest` receives a `LoadRequest` with `uri`, `isDirectNavigation`, `hasUserGesture` — but **no request headers**. `StorageController` manages storage clearing/permissions — no `getCookies(url)` method exists.

**Replacement strategy:**
1. At cast time (when user taps the cast button), the app already has the current page URL.
2. Use `GeckoRuntime.storageController` to read cookies at cast-initiation time — but `StorageController` has no direct getCookies API.
3. **Actual solution:** Use a companion WebExtension (bundled in `assets/`) that runs `document.cookie` from the page context and sends it to the Android app via native messaging. **This is a Phase 5 concern** because it requires the WebExtension infrastructure.

**For Phase 4 (no WebExtension yet):** Accept that `HeaderStore` will not be populated by GeckoView. The existing MediaProxyServer falls back to empty headers when `HeaderStore.getHeaders()` returns empty. This means proxy-based casting may need manual cookie entry or will work only for unprotected streams until Phase 5.

**Phase 4 minimal bridge:** Store the current URL's cookies obtained at cast initiation time by reading from the GeckoView internal store through the WebExtension port if available, otherwise fall back to empty. Document this as a known limitation to be fixed in Phase 5.

### Anti-Patterns to Avoid

- **Creating GeckoRuntime more than once:** The second call crashes. Always use Hilt `@Singleton`.
- **Calling `evaluateJavascript` on GeckoSession:** This method does not exist on GeckoSession in production API. The test framework has `evaluateJS` for test infra only. Do not attempt to port video_detector.js injection to Phase 4 — defer to Phase 5 WebExtension.
- **Holding GeckoView in ViewModel:** GeckoView is an Android View — it must live in the Compose `AndroidView` factory, not in a ViewModel. Only `GeckoSession` can be held in ViewModel scope.
- **Opening a session that's already open:** Check `session.isOpen` before calling `session.open(runtime)`.
- **Setting `LAYER_TYPE_SOFTWARE` on GeckoView:** The entire point is to remove software rendering. Never set software layer type on GeckoView.
- **Calling `session.close()` on app backgrounding:** Only close on composable `onDispose`. GeckoSession survives Activity recreation via ViewModel if stored there.

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Request header interception | Custom network proxy in GeckoView | WebExtension native messaging (Phase 5) | GeckoView's security model explicitly excludes embedder header access — no API exists |
| JavaScript injection | Reflection or internal API | Bundled WebExtension (Phase 5) | GeckoView has no evaluateJavascript — the test evaluateJS is private infra |
| Process isolation for GPU crash | Software rendering fallback | `isolatedProcessEnabled(true)` in GeckoRuntimeSettings | GeckoView built-in GPU process isolation handles Mali crashes — crashes stay in GPU process, main app continues |
| Desktop mode UA | Custom UA string manipulation | `GeckoSessionSettings.USER_AGENT_MODE_DESKTOP` + `VIEWPORT_MODE_DESKTOP` | Official API handles UA, viewport width (980px), and all associated desktop rendering |
| Cookie reading from web content | Reflection into WebKit cookie jar | WebExtension `document.cookie` via messaging (Phase 5) | Gecko's internal cookie store is not exposed to embedder via public API |

**Key insight:** GeckoView's security model is stricter than WebView by design — the Gecko process boundary is intentional. All cross-boundary operations (JS injection, header capture, cookie read) go through the WebExtension protocol. Don't fight the architecture.

---

## Common Pitfalls

### Pitfall 1: GeckoRuntime Created Twice
**What goes wrong:** App crashes at startup with "GeckoRuntime already exists"
**Why it happens:** GeckoRuntime is a process singleton. Creating it in Activity and ViewModel separately.
**How to avoid:** Use Hilt `@Singleton` in `SingletonComponent`. Only one creation path.
**Warning signs:** Startup crash with `IllegalStateException` referencing GeckoRuntime.

### Pitfall 2: GeckoView Size Shock
**What goes wrong:** APK grows from ~25MB to ~60-90MB (fat AAR)
**Why it happens:** GeckoView bundles the full Gecko engine native library (libxul.so) which is ~50MB per ABI.
**How to avoid:** In Phase 4 development, accept the fat AAR. In Phase 7, add ABI splits: `splits { abi { enable true; reset(); include "arm64-v8a", "armeabi-v7a"; universalApk false } }`. Per-ABI APK is ~55MB vs multi-ABI ~150MB.
**Warning signs:** `aab` or `apk` size jump after adding GeckoView.

### Pitfall 3: Session Opened Before GeckoView Attached
**What goes wrong:** Blank GeckoView, no rendering
**Why it happens:** `session.open(runtime)` before `geckoView.setSession(session)` can cause rendering attachment issues on some versions.
**How to avoid:** In AndroidView `factory`, open session first, then `setSession`, then load URL.
**Warning signs:** GeckoView shows white/blank but session has no errors.

### Pitfall 4: Back Navigation Broken
**What goes wrong:** Device back button does nothing or exits app instead of going back in browser
**Why it happens:** `webViewRef?.goBack()` must change to `sessionRef?.goBack()`. `BackHandler` still works but needs the session reference.
**How to avoid:** In BrowserScreen, hold a `GeckoSession` ref (not GeckoView ref) and call `session.goBack()`.
**Warning signs:** Back button closes app rather than navigating back.

### Pitfall 5: Missing Maven Repository Causes Gradle Sync Failure
**What goes wrong:** `Could not resolve org.mozilla.geckoview:geckoview`
**Why it happens:** Mozilla Maven is not in Google Maven or Maven Central.
**How to avoid:** Add `maven("https://maven.mozilla.org/maven2/")` to `settings.gradle.kts` `dependencyResolutionManagement.repositories`.
**Warning signs:** Gradle sync fails with `Could not find org.mozilla.geckoview`.

### Pitfall 6: isolatedProcessEnabled Must Be Set Before First Page Load
**What goes wrong:** GPU process is not isolated even though setting appears correct
**Why it happens:** `isolatedProcessEnabled` must be set in `GeckoRuntimeSettings.Builder` at creation time — it cannot be changed after the runtime is created.
**How to avoid:** Always set it in `GeckoRuntimeSettings.Builder()` in `GeckoRuntimeHolder`, not via post-creation settings mutation.
**Warning signs:** Mali BAD_ALLOC crash still appears in logcat.

### Pitfall 7: video_detector.js Cannot Be Ported to Phase 4
**What goes wrong:** Developer attempts to port `WebViewCompat.addDocumentStartJavaScript` to GeckoView and finds no equivalent API.
**Why it happens:** GeckoView has no `evaluateJavascript` or document-start injection public API. The only path is WebExtension.
**How to avoid:** Do NOT attempt JS injection in Phase 4. The FAB video count will show 0 until Phase 5. This is expected — document it, don't hack around it.
**Warning signs:** Developer finds `GeckoSession.evaluateJS` only in test infrastructure source.

---

## Code Examples

Verified patterns from official sources:

### GeckoRuntime Initialization with GPU Isolation
```kotlin
// Source: https://firefox-source-docs.mozilla.org/mobile/android/geckoview/consumer/geckoview-quick-start.html
// + https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/GeckoRuntimeSettings.Builder.html
val runtime = GeckoRuntime.create(
    context,
    GeckoRuntimeSettings.Builder()
        .isolatedProcessEnabled(true)  // Gecko content in separate process — Mali BAD_ALLOC fix
        .javaScriptEnabled(true)
        .remoteDebuggingEnabled(BuildConfig.DEBUG)
        .build()
)
```

### GeckoSession Setup
```kotlin
// Source: https://firefox-source-docs.mozilla.org/mobile/android/geckoview/consumer/geckoview-quick-start.html
val session = GeckoSession(
    GeckoSessionSettings.Builder()
        .allowJavascript(true)
        .userAgentMode(GeckoSessionSettings.USER_AGENT_MODE_MOBILE)
        .viewportMode(GeckoSessionSettings.VIEWPORT_MODE_MOBILE)
        .build()
)
session.open(runtime)
geckoView.setSession(session)
session.load(GeckoSession.Loader().uri("https://www.google.com"))
```

### Navigation Delegate
```kotlin
// Source: https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/GeckoSession.NavigationDelegate.html
session.navigationDelegate = object : GeckoSession.NavigationDelegate {
    override fun onLocationChange(
        session: GeckoSession,
        url: String?,
        perms: MutableList<ContentPermission>,
        hasUserGesture: Boolean
    ) {
        url?.let { viewModel.onPageChanged(it, currentTitle, canGoBack, canGoForward) }
    }
    override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
        this@Holder.canGoBack = canGoBack
    }
    override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
        this@Holder.canGoForward = canGoForward
    }
}
```

### Progress Delegate
```kotlin
// Source: https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/GeckoSession.ProgressDelegate.html
session.progressDelegate = object : GeckoSession.ProgressDelegate {
    override fun onPageStart(session: GeckoSession, url: String) {
        onLoadingChanged(true)
    }
    override fun onPageStop(session: GeckoSession, success: Boolean) {
        onLoadingChanged(false)
    }
}
```

### Content Delegate (Title)
```kotlin
// Source: https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/GeckoSession.ContentDelegate.html
session.contentDelegate = object : GeckoSession.ContentDelegate {
    override fun onTitleChange(session: GeckoSession, title: String?) {
        currentTitle = title ?: ""
        onPageChanged(currentUrl, currentTitle, canGoBack, canGoForward)
    }
}
```

### Desktop Mode Live Toggle
```kotlin
// Source: https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/GeckoSessionSettings.html
fun setDesktopMode(session: GeckoSession, enabled: Boolean) {
    session.settings.viewportMode = if (enabled)
        GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
    else
        GeckoSessionSettings.VIEWPORT_MODE_MOBILE
    session.settings.userAgentMode = if (enabled)
        GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
    else
        GeckoSessionSettings.USER_AGENT_MODE_MOBILE
}
```

### WebExtension Install (for cookie/header bridge — Phase 5 prep pattern)
```kotlin
// Source: https://firefox-source-docs.mozilla.org/mobile/android/geckoview/consumer/web-extensions.html
// assets/aircast_ext/ must contain manifest.json
runtime.webExtensionController
    .ensureBuiltIn("resource://android/assets/aircast_ext/", "aircast@aircast.app")
    .accept(
        { extension ->
            extension?.setMessageDelegate(messageDelegate, "aircast")
        },
        { error -> Log.e(TAG, "Extension install failed", error) }
    )
```

### Back Navigation (replaces webViewRef?.goBack())
```kotlin
// In BrowserScreen:
var sessionRef: GeckoSession? = null  // held in Compose local var

BackHandler(enabled = uiState.canGoBack) { sessionRef?.goBack() }

// In toolbar:
onBack = { sessionRef?.goBack() },
onForward = { sessionRef?.goForward() },
onRefresh = {
    if (uiState.isLoading) sessionRef?.stop() else sessionRef?.reload()
},
```

---

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| `android.webkit.WebView` + software layer | `GeckoView` with `isolatedProcessEnabled(true)` | Phase 4 | Removes Mali BAD_ALLOC crash at root cause |
| `WebViewClient.shouldInterceptRequest` for headers | WebExtension native messaging | Phase 4→5 | No direct equivalent — defer to Phase 5 |
| `WebViewCompat.addDocumentStartJavaScript` for detection | WebExtension `webRequest.onBeforeRequest` | Phase 4→5 | JS injection → extension API |
| `WebChromeClient.onReceivedTitle` | `GeckoSession.ContentDelegate.onTitleChange` | Phase 4 | Direct replacement |
| `WebViewClient.onPageStarted/onPageFinished` | `GeckoSession.ProgressDelegate.onPageStart/onPageStop` | Phase 4 | Direct replacement |
| `WebView.goBack()` / `WebView.goForward()` | `GeckoSession.goBack()` / `GeckoSession.goForward()` | Phase 4 | Direct replacement |
| `webView.settings.userAgentString = "..."` (desktop) | `session.settings.userAgentMode = USER_AGENT_MODE_DESKTOP` | Phase 4 | Cleaner API, also sets viewport |
| AdBlock via `shouldInterceptRequest` + domain list | ContentBlocking API (Phase 4 lite) | Phase 4 | `GeckoRuntimeSettings` with ContentBlocking.Settings |

**Deprecated/outdated after Phase 4:**
- `CastWebView.kt` — deleted entirely, replaced by `GeckoWebView.kt`
- `BrowserWebViewClient.kt` — deleted entirely, replaced by `GeckoSessionAdapter.kt`
- `BrowserWebViewClient.clearHeadCache()` call in BrowserViewModel — remove (no equivalent needed)
- `android.webkit.*` imports throughout browser package — all removed
- `CHROME_MOBILE_USER_AGENT` constant — GeckoView uses `USER_AGENT_MODE_MOBILE`, no custom UA needed
- `EMPTY_RESPONSE` constant — no request interception in Phase 4

**AdBlock in Phase 4:** The existing `AdBlockEngine` (domain HashSet) cannot plug into GeckoView's `shouldInterceptRequest` equivalent because that hook doesn't exist. Two options:
1. **Phase 4:** Use GeckoView `ContentBlocking.Settings` with `AntiTracking.AD` flags — engine-level tracker blocking (no custom domain list). This gives basic protection.
2. **Phase 5:** Full WebExtension-based blocking with the existing 92K domain list.
For Phase 4, implement `ContentBlocking.Settings` with `EtpLevel.STRICT` as a bridge — wired to the existing ad block toggle in preferences.

---

## Open Questions

1. **Header/cookie capture for MediaProxyServer**
   - What we know: GeckoView exposes no `shouldInterceptRequest` equivalent. `StorageController` has no `getCookies(url)` method.
   - What's unclear: Whether proxy casting will work at all for sites that require Cookie/Referer headers, until Phase 5 adds the WebExtension bridge.
   - Recommendation: In Phase 4, `HeaderStore` is not populated for GeckoView sessions. `MediaProxyServer` will fall back to empty headers. Accept this as a Phase 4 known limitation, document it, fix in Phase 5. Casting unprotected streams still works.

2. **Mali BAD_ALLOC confirmation**
   - What we know: `isolatedProcessEnabled(true)` runs content+GPU in a child process. GPU crash is contained.
   - What's unclear: Whether the Infinix X6833B's specific Mali driver version triggers crashes at all with GeckoView (it did with WebView + Compose). May need physical device test.
   - Recommendation: Mark as "test required" in Phase 4 success criteria. Verify on device post-implementation.

3. **GeckoView APK size impact**
   - What we know: Fat AAR adds ~50MB native (arm64-v8a single ABI). Full multi-ABI ~150MB.
   - What's unclear: Exact final APK size with the rest of AirCast's deps.
   - Recommendation: Run `./gradlew assembleDebug` after Phase 4 and measure. If >100MB, add ABI splits in Phase 4 (not Phase 7) to keep developer builds practical.

---

## Validation Architecture

`workflow.nyquist_validation` is `true` — include this section.

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 4 + kotlinx-coroutines-test |
| Config file | none (standard Android test runner) |
| Quick run command | `./gradlew testDebugUnitTest --tests "com.aircast.ui.browser.*"` |
| Full suite command | `./gradlew testDebugUnitTest` |

### Phase Requirements → Test Map

GeckoView itself is an Android View — it cannot be unit tested without a real device or emulator. The unit tests for this phase test the **adapter/ViewModel logic** around GeckoView, not the view itself.

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| BROW-01 | GeckoRuntimeHolder creates runtime with isolatedProcessEnabled=true | unit | `./gradlew testDebugUnitTest --tests "com.aircast.ui.browser.GeckoRuntimeHolderTest"` | ❌ Wave 0 |
| BROW-04 | BrowserViewModel.onPageChanged updates canGoBack/canGoForward/url/title correctly | unit | `./gradlew testDebugUnitTest --tests "com.aircast.ui.browser.BrowserViewModelNavigationTest"` | ❌ Wave 0 |
| BROW-04 | BrowserViewModel.normalizeUrl handles search queries, bare domains, full URLs | unit (existing) | `./gradlew testDebugUnitTest --tests "com.aircast.ui.browser.*"` | partial (AdBlockSyncTest exists) |
| BROW-05 | Desktop mode toggle changes both viewportMode and userAgentMode on session settings | unit | `./gradlew testDebugUnitTest --tests "com.aircast.ui.browser.GeckoDesktopModeTest"` | ❌ Wave 0 |
| BROW-06 | No software rendering: GeckoView does NOT set LAYER_TYPE_SOFTWARE | code review / manual | n/a — verified by code inspection, not unit test | n/a |
| BROW-01 | GPU isolation: Mali crash does not crash app process | manual | physical device test (Infinix X6833B) | manual-only |

### Sampling Rate
- **Per task commit:** `./gradlew testDebugUnitTest --tests "com.aircast.ui.browser.*"`
- **Per wave merge:** `./gradlew testDebugUnitTest`
- **Phase gate:** Full suite green before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] `app/src/test/java/com/aircast/ui/browser/GeckoRuntimeHolderTest.kt` — covers BROW-01 (isolatedProcessEnabled assertion)
- [ ] `app/src/test/java/com/aircast/ui/browser/BrowserViewModelNavigationTest.kt` — covers BROW-04 (canGoBack/canGoForward state)
- [ ] `app/src/test/java/com/aircast/ui/browser/GeckoDesktopModeTest.kt` — covers BROW-05 (viewportMode + userAgentMode)

---

## Sources

### Primary (HIGH confidence)
- `https://firefox-source-docs.mozilla.org/mobile/android/geckoview/consumer/geckoview-quick-start.html` — GeckoRuntime + GeckoSession initialization, maven URL
- `https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/GeckoSession.html` — all delegate interfaces
- `https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/GeckoRuntimeSettings.Builder.html` — `isolatedProcessEnabled`, `javaScriptEnabled`, all runtime settings
- `https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/GeckoSessionSettings.html` — `USER_AGENT_MODE_*`, `VIEWPORT_MODE_*`, `setAllowJavascript`
- `https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/GeckoSession.NavigationDelegate.html` — `onLocationChange`, `onLoadRequest`, `onCanGoBack`, `onCanGoForward`
- `https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/GeckoSession.ProgressDelegate.html` — `onPageStart`, `onPageStop`
- `https://firefox-source-docs.mozilla.org/mobile/android/geckoview/consumer/web-extensions.html` — `ensureBuiltIn`, `setMessageDelegate`, native messaging pattern
- `https://maven.mozilla.org/maven2/org/mozilla/geckoview/geckoview-armeabi-v7a/maven-metadata.xml` — confirmed latest version 149.x (nightly), stable 136.x recommended
- `https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/StorageController.html` — confirmed NO getCookies API

### Secondary (MEDIUM confidence)
- GitHub issue #130 `mozilla/geckoview` — confirmed `evaluateJS` is test-framework-only, NOT a public API for production embedders
- GitHub issue #92 `mozilla/geckoview` — confirmed no `shouldInterceptRequest` equivalent in GeckoView
- `https://bugzilla.mozilla.org/show_bug.cgi?id=1762424` — GPU process restart fix on Android 12 using SurfaceControl, confirms GPU isolation architecture
- `https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/ContentBlocking.Settings.html` — `setAntiTracking`, `setEnhancedTrackingProtectionLevel` for Phase 4 ad block lite

### Tertiary (LOW confidence)
- APK size estimate (~50MB ARM64 single ABI) — from 2019-2023 community reports, actual size varies by version

---

## Metadata

**Confidence breakdown:**
- Standard stack (GeckoView version, maven URL): HIGH — verified from Maven metadata directly (149.x nightly March 2026)
- Architecture (runtime singleton, delegate pattern): HIGH — from official quick-start docs
- No evaluateJavascript: HIGH — verified via official GitHub issue + source code review
- No shouldInterceptRequest: HIGH — verified via official GitHub issue #92
- GPU isolation (isolatedProcessEnabled): HIGH — from GeckoRuntimeSettings.Builder javadoc
- APK size impact: MEDIUM — from community reports, exact numbers depend on version
- Mali BAD_ALLOC fix effectiveness: MEDIUM — architectural argument is sound, physical device test still needed

**Research date:** 2026-04-03
**Valid until:** 2026-05-03 (GeckoView stable channel, 30-day validity; nightly changes weekly)
