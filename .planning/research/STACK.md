# Technology Stack: Browser Engine Replacement

**Project:** AirCast v3.0 — Browser Engine for GPU-Safe Browsing
**Researched:** 2026-04-03
**Overall confidence:** HIGH

## The Problem

Android WebView runs its GPU service **in-process** with the host app (confirmed via Chromium architecture docs). Jetpack Compose also renders via Skia on the GPU. On Mali GPUs (MediaTek budget chips like Infinix X6833B), sharing a single GPU context between WebView's Chromium compositor and Compose's Skia renderer exhausts GPU memory, producing `BAD_ALLOC` (0x3003) crashes. This is not a bug that will be fixed -- it is an architectural constraint of how Android WebView works. The WebView compositor must run synchronously with Android's widget layout system, which prevents Google from moving it to a separate GPU process.

**SOFTWARE rendering mode** works around this but makes scrolling sluggish and video playback unusable on budget devices. It is not a shipping solution.

## Recommendation: GeckoView

**Use Mozilla GeckoView.** It is the only viable embedded browser engine for Android that solves the GPU isolation problem.

### Why GeckoView Solves the Core Problem

GeckoView runs a **multi-process architecture** where the GPU process is a separate child process, not in-process with the host app. This means:

1. GeckoView's GPU commands execute in an isolated process with its own GPU context
2. Compose's Skia renderer keeps its own GPU context in the main process
3. Mali GPU never sees two competing contexts in the same process -- no BAD_ALLOC

This is the fundamental architectural difference. WebView cannot do this. GeckoView can.

### Why Not Alternatives

| Alternative | Status | Why Not |
|------------|--------|---------|
| **Chromium Embedded Framework (CEF)** | No Android support | CEF only supports Windows, macOS, Linux. Not portable to Android. Dead end. |
| **Crosswalk** | Deprecated since ~2017 | Intel abandoned it. No security updates. Would be reckless to ship. |
| **Bromite WebView** | No longer actively updated | Fork of Chromium but same architectural limitation (GPU in-process). Also stale. |
| **Custom Tabs** | Not embeddable | Launches Chrome externally. No video detection, no ad blocking, no URL interception. Not a browser-in-app. |
| **WebView with SOFTWARE layer** | Works but sluggish | Already tested. Functional but scroll/video performance unacceptable on budget devices. |
| **Vanadium/Mulch WebView** | Same Chromium architecture | GPU still runs in-process. Same BAD_ALLOC risk on Mali. |

## Recommended Stack

### Browser Engine

| Technology | Version | Purpose | Why | Confidence |
|------------|---------|---------|-----|------------|
| GeckoView | 149.x (stable, matching Firefox 149) | Embedded browser engine | Multi-process GPU isolation solves Mali BAD_ALLOC. Built-in content blocking. WebExtension support for video detection. | HIGH |

**Maven coordinates (per-ABI for size optimization):**
```gradle
// In repositories block
maven { url = uri("https://maven.mozilla.org/maven2/") }

// Per-ABI dependencies (keeps APK ~50MB per arch instead of 150MB universal)
val geckoviewChannel = "" // empty string for stable
val geckoviewVersion = "149.0.YYYYMMDDHHMMSS" // pin to latest stable build

// Architecture-specific (use with ABI splits or flavor dimensions)
"arm64Implementation"("org.mozilla.geckoview:geckoview${geckoviewChannel}-arm64-v8a:${geckoviewVersion}")
"armImplementation"("org.mozilla.geckoview:geckoview${geckoviewChannel}-armeabi-v7a:${geckoviewVersion}")
```

**Note on version:** GeckoView stable versions track Firefox release numbers. Firefox 149.0.1 is current stable as of March 31, 2026. Pin to the exact build timestamp from Maven (format: `149.0.20260324XXXXXX`). Check https://maven.mozilla.org/maven2/org/mozilla/geckoview/ for exact available builds.

### Video Detection (Bundled WebExtension)

| Technology | Version | Purpose | Why | Confidence |
|------------|---------|---------|-----|------------|
| Custom bundled WebExtension | N/A (built with app) | Intercept video URLs (mp4, m3u8, mpd) from page loads | GeckoView does not have `shouldInterceptRequest` like WebView. Instead, bundle a WebExtension in `/assets/` that uses `webRequest.onBeforeRequest` to sniff media URLs, then sends them to native Kotlin via `runtime.sendNativeMessage()`. | HIGH |

This is the **unique differentiator** approach. No other casting app uses GeckoView + WebExtension for video detection. WVC and 1DM both use WebView's `shouldInterceptRequest`. The WebExtension approach is more powerful because:

1. It runs in the browser engine's network stack (sees all requests including XHR/fetch)
2. It can inject content scripts to detect `<video>` and `<source>` elements in the DOM
3. It can use `webRequest.onHeadersReceived` to check Content-Type headers for media MIME types
4. It supports Firefox's full WebExtensions API, including `declarativeNetRequest` for ad blocking

### Ad Blocking

| Technology | Version | Purpose | Why | Confidence |
|------------|---------|---------|-----|------------|
| GeckoView ContentBlocking API | Built-in (v149) | Enhanced Tracking Protection (ETP) | Native API: `ContentBlocking.Settings` with tracker/cookie/fingerprint blocking. No external list needed for tracking. | HIGH |
| Bundled WebExtension (uBlock Origin rules) | Bundled with APK | Domain-level ad blocking (StevenBlack 92K list) | The same WebExtension that handles video detection can also block ad domains via `webRequest.onBeforeRequest`. Replaces the current StevenBlack domain list approach but with engine-level blocking instead of app-level. | MEDIUM |

### Compose Integration

| Technology | Version | Purpose | Why | Confidence |
|------------|---------|---------|-----|------------|
| AndroidView composable | Compose BOM (current) | Wrap GeckoView widget in Compose | GeckoView is a standard Android `View`. Wrap it in `AndroidView { GeckoView(it) }` exactly like the current WebView wrapper. GeckoSession replaces WebView's loading/navigation API. | HIGH |

### Existing Stack (Unchanged)

These remain as-is. GeckoView replaces only the browser component.

| Technology | Purpose | Status |
|------------|---------|--------|
| Kotlin 2.2.21 + Compose BOM | UI framework | Keep |
| Hilt | DI | Keep |
| Room | Local DB (bookmarks, history, downloads) | Keep |
| Media3/ExoPlayer | Local video playback | Keep |
| OkHttp | HTTP client for downloads/casting | Keep |
| ConnectSDK | DLNA/Chromecast discovery | Keep |
| DataStore | Settings persistence | Keep |
| NanoHTTPD | Local proxy server for casting | Keep |

## APK Size Impact

| Configuration | APK Size Impact | Play Store Approach |
|--------------|-----------------|---------------------|
| Universal (all ABIs) | +150MB | DO NOT USE |
| Per-ABI split (arm64-v8a) | +50MB | Use App Bundles (AAB). Play Store serves correct ABI automatically. |
| Per-ABI split (armeabi-v7a) | +50MB | Same -- AAB handles it. |
| Current app without GeckoView | ~15-20MB estimate | Baseline |
| **Final per-user download** | **~65-70MB** | Within the 60MB soft target (close), acceptable for the value delivered. |

**Mitigation:** Use Android App Bundle (AAB) for Play Store distribution. Google Play will serve only the correct ABI to each device, keeping the per-user download to ~50MB of GeckoView + app code. This is standard practice -- Firefox for Android itself is ~80MB.

## Key Integration Points

### GeckoSession Lifecycle

```kotlin
// One GeckoRuntime per app (singleton, managed by Hilt)
@Singleton
@Provides
fun provideGeckoRuntime(@ApplicationContext context: Context): GeckoRuntime {
    val settings = GeckoRuntimeSettings.Builder()
        .contentBlocking(ContentBlocking.Settings.Builder()
            .antiTracking(ContentBlocking.AntiTracking.DEFAULT)
            .cookieBehavior(ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS)
            .build())
        .build()
    return GeckoRuntime.create(context, settings)
}

// One GeckoSession per browser tab
// GeckoSession replaces WebView -- handles navigation, page loading, JS execution
```

### Video Detection WebExtension Architecture

```
[GeckoView page load]
    -> WebExtension background.js listens to webRequest.onBeforeRequest
    -> Filters URLs matching: *.mp4, *.m3u8, *.mpd, *.ts, video/* Content-Type
    -> Sends detected URLs via runtime.sendNativeMessage("aircast", { url, type, pageUrl })
    -> Kotlin MessageDelegate receives JSON, adds to detected videos list
    -> UI shows "Videos found" overlay (same UX as current app)
```

### Compose Wrapper

```kotlin
@Composable
fun GeckoBrowser(
    session: GeckoSession,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { context ->
            GeckoView(context).apply {
                setSession(session)
            }
        },
        modifier = modifier
    )
}
```

## Installation

```kotlin
// build.gradle.kts (app level)

// Add Mozilla Maven repository
repositories {
    maven { url = uri("https://maven.mozilla.org/maven2/") }
}

// GeckoView dependency (per-ABI)
val geckoviewVersion = "149.0.YYYYMMDDHHMMSS" // pin exact stable build

dependencies {
    // GeckoView — browser engine (replaces Android WebView)
    implementation("org.mozilla.geckoview:geckoview:$geckoviewVersion")
    // OR per-ABI for smaller APKs:
    // "arm64Implementation"("org.mozilla.geckoview:geckoview-arm64-v8a:$geckoviewVersion")
    // "armImplementation"("org.mozilla.geckoview:geckoview-armeabi-v7a:$geckoviewVersion")
}

// Ensure Java 17 compatibility (already set in current build.gradle.kts)
compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
```

## What Makes This Unique

No casting app on the Play Store uses GeckoView. WVC, 1DM, Castify -- they all use Android WebView. This gives AirCast three unique advantages:

1. **Works on every GPU** -- the only casting app that won't crash on budget Mali devices
2. **Real ad blocking** -- GeckoView's ContentBlocking API + WebExtension-based domain blocking is engine-level, not a hacky domain list filter
3. **Firefox-grade video detection** -- WebExtension `webRequest` API sees ALL network traffic including XHR/fetch-initiated streams that WebView's `shouldInterceptRequest` misses

This is a genuine differentiator, not a gimmick.

## Sources

- [GeckoView Official Site](https://mozilla.github.io/geckoview/) - HIGH confidence
- [GeckoView Architecture Docs](https://firefox-source-docs.mozilla.org/mobile/android/geckoview/contributor/geckoview-architecture.html) - HIGH confidence (multi-process GPU confirmation)
- [GeckoView Quick Start](https://firefox-source-docs.mozilla.org/mobile/android/geckoview/consumer/geckoview-quick-start.html) - HIGH confidence (Maven setup)
- [GeckoView WebExtensions Docs](https://firefox-source-docs.mozilla.org/mobile/android/geckoview/consumer/web-extensions.html) - HIGH confidence (bundled extension API)
- [GeckoView ContentBlocking.Settings API](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/ContentBlocking.Settings.html) - HIGH confidence
- [GeckoView API Changelog](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/doc-files/CHANGELOG) - HIGH confidence (v151 current nightly, v149 stable)
- [Chromium WebView Architecture](https://chromium.googlesource.com/chromium/src/+/HEAD/android_webview/docs/architecture.md) - HIGH confidence (GPU in-process confirmation)
- [Bug 1331109 - Enable GPU Process on Android](https://bugzilla.mozilla.org/show_bug.cgi?id=1331109) - HIGH confidence (GeckoView GPU process)
- [GeckoView APK Size Issue #166](https://github.com/mozilla/geckoview/issues/166) - MEDIUM confidence (size numbers)
- [CartonBrowser - GeckoView + Compose example](https://github.com/sonoaohi/CartonBrowser) - MEDIUM confidence (community project)
- [Firefox 149.0.1 Release Notes](https://www.firefox.com/en-US/firefox/android/149.0.1/releasenotes/) - HIGH confidence (current stable version)
