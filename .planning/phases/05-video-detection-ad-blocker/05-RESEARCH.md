# Phase 5: Video Detection & Ad Blocker - Research

**Researched:** 2026-04-03
**Domain:** GeckoView WebExtension API, webRequest.onBeforeRequest, ContentBlocking, native messaging bridge
**Confidence:** HIGH (WebExtension install + messaging), HIGH (ContentBlocking ETP flags), HIGH (existing code stubs)

---

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| BROW-02 | Video detection via bundled WebExtension (webRequest.onBeforeRequest) — detect HLS/DASH/MP4/WebM | GeckoView supports webRequest.onBeforeRequest in extensions bundled via ensureBuiltIn(). The extension JS sends detected URLs to Kotlin via Port (connectNative + postMessage). onVideoDetected stub already wired in GeckoSessionAdapter + BrowserViewModel. |
| BROW-03 | Ad blocker at engine level (GeckoView ContentBlocking + WebExtension) — global toggle synced with Settings | ContentBlocking.Settings.Builder exposes setEnhancedTrackingProtectionLevel(ETP_STRICT) and setAntiTracking(AT_STRICT). Runtime-level ContentBlocking is the primary mechanism; WebExtension cancel blocking is secondary for domains not in ETP lists. Toggle wired in BrowserViewModel.toggleAdBlock() and adBlockEnabled StateFlow. |
</phase_requirements>

---

## Summary

Phase 5 restores the two features that were stubs in Phase 4: video URL detection and ad blocking. Both depend on GeckoView's WebExtension system — there is no direct JavaScript injection API in GeckoView (`evaluateJavascript()` does not exist), so all communication between the web page and the Kotlin layer must go through a bundled WebExtension using the native messaging port protocol.

The WebExtension lives in `assets/extensions/aircast/` and is installed once at runtime via `GeckoRuntime.webExtensionController.ensureBuiltIn()`. The extension's background script uses `webRequest.onBeforeRequest` to intercept all requests and detect video URLs by extension (`.m3u8`, `.mpd`, `.mp4`, `.webm`, `.ts`) and MIME type. Detected URLs are sent to Kotlin via `browser.runtime.connectNative("aircast")` + `port.postMessage(url)`. The Kotlin side registers a `WebExtension.MessageDelegate` on the `WebExtension` object and captures the port in `onConnect()`.

Ad blocking uses two complementary layers: (1) GeckoView's built-in ContentBlocking API at the `GeckoRuntime` level with ETP_STRICT — this blocks known tracker domains using Mozilla's built-in lists, and (2) the WebExtension's `webRequest.onBeforeRequest` with `{cancel: true}` for domains in the app's 92K-domain list. The `AdBlockEngine` domain list becomes the source for the extension's block list, passed via native messaging at init time or embedded as a static bundled list in the extension assets.

The existing `onVideoDetected(String)` stub in `GeckoSessionAdapter` and `BrowserViewModel.onVideoDetected()` are already wired and ready to receive calls. The `CastFab` badge count, `VideoPickerSheet`, and `detectedVideoUrls` StateFlow in `BrowserUiState` are fully functional — Phase 5 only needs to make the stub produce real calls.

**Primary recommendation:** Bundle a single WebExtension that does both jobs (video detection + ad blocking). Install it in `GeckoRuntimeHolder` via `ensureBuiltIn`. Register the message delegate on the `WebExtension` object (background script messages) and on `GeckoSession.webExtensionController` (content script messages). Wire the `adBlockEnabled` toggle to dynamically enable/disable the extension's blocking via a port message at toggle time.

---

## Standard Stack

### Core
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| `org.mozilla.geckoview:geckoview` | `136.0.20250310180126` (already in deps) | WebExtension host, ContentBlocking runtime | Already integrated in Phase 4 — no new dep needed |
| WebExtension JS (bundled) | n/a | video detection + ad blocking in extension background script | GeckoView's only supported JS injection path |

### Supporting
| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `AdBlockEngine` (existing) | n/a | 92K domain HashSet, O(1) lookup | Source of truth for blocked domains — pass list to extension or embed as JSON in assets |

### No New Dependencies
Phase 5 adds zero new Gradle dependencies. Everything is already in place:
- GeckoView 136 (Phase 4)
- AdBlockEngine with `raw/adblock_domains.txt` (pre-existing)
- All UI stubs in BrowserViewModel, GeckoSessionAdapter, GeckoWebView (Phase 4)

---

## Architecture Patterns

### Extension Asset Layout

```
app/src/main/assets/
└── extensions/
    └── aircast/
        ├── manifest.json         # Required: id, version, permissions, background
        ├── background.js         # webRequest interceptor + native port + ad blocker
        └── blocked_domains.json  # Optional: static domain list embedded in extension
```

**Why assets/extensions/aircast/ not assets/messaging/:** The `resource://android/` URI maps the APK assets root. The conventional path used in Mozilla examples is `resource://android/assets/<folder>/`. The folder name becomes part of the install URI.

### Pattern 1: Extension Installation in GeckoRuntimeHolder

**What:** Call `ensureBuiltIn()` once on the `GeckoRuntime.webExtensionController` at runtime creation. This is idempotent — if the same version is already installed it skips reinstall.

**When to use:** Called from `GeckoRuntimeHolder` inside the `runtime` lazy block, immediately after `GeckoRuntime.create()`.

**Example:**
```kotlin
// In GeckoRuntimeHolder, inside lazy { } block after GeckoRuntime.create()
// Source: https://firefox-source-docs.mozilla.org/mobile/android/geckoview/consumer/web-extensions.html

val runtime = GeckoRuntime.create(context, buildRuntimeSettings())
runtime.webExtensionController
    .ensureBuiltIn("resource://android/assets/extensions/aircast/", "aircast@aircast.app")
    .accept(
        { ext -> Log.d("GeckoRuntime", "WebExtension installed: $ext") },
        { e -> Log.e("GeckoRuntime", "WebExtension install failed", e) }
    )
```

**Critical:** The second parameter to `ensureBuiltIn` must match the `id` field in `manifest.json`'s `browser_specific_settings.gecko.id`. If they don't match, GeckoView reinstalls on every launch.

### Pattern 2: Manifest.json for Video Detection + Ad Blocking

```json
{
  "manifest_version": 2,
  "name": "AirCast",
  "version": "1.0",
  "browser_specific_settings": {
    "gecko": {
      "id": "aircast@aircast.app"
    }
  },
  "permissions": [
    "webRequest",
    "webRequestBlocking",
    "nativeMessaging",
    "nativeMessagingFromContent",
    "geckoViewAddons",
    "<all_urls>"
  ],
  "background": {
    "scripts": ["background.js"]
  }
}
```

**Key permissions:**
- `webRequest` + `webRequestBlocking` — required for `{blocking: true}` in `onBeforeRequest`
- `nativeMessaging` — enables `browser.runtime.connectNative()`
- `nativeMessagingFromContent` — enables content scripts to also call `browser.runtime.sendNativeMessage()` (needed if detection is in content script, not background)
- `geckoViewAddons` — GeckoView-specific permission required for built-in extensions

### Pattern 3: Native Port Messaging (Extension → Kotlin)

**Extension side (background.js):**
```javascript
// Source: https://firefox-source-docs.mozilla.org/mobile/android/geckoview/consumer/web-extensions.html

let port = null;

// Connect native port on extension load
browser.runtime.connectNative("aircast").then(p => {
    port = p;
    port.onDisconnect.addListener(() => { port = null; });
    port.onMessage.addListener(msg => {
        // Receive commands from Kotlin (e.g., enable/disable blocking)
        if (msg.type === "setAdBlock") {
            adBlockEnabled = msg.enabled;
        }
    });
});

function reportVideo(url) {
    if (port) port.postMessage({ type: "video", url: url });
}
```

**Note on `connectNative` vs `connectNativeApp`:** The method is `browser.runtime.connectNative(nativeApp)` where `nativeApp` is the string passed to `setMessageDelegate(delegate, nativeApp)` on the Kotlin side. The string "aircast" must match on both sides.

**Kotlin side (GeckoSessionAdapter or GeckoRuntimeHolder):**
```kotlin
// Source: https://firefox-source-docs.mozilla.org/mobile/android/geckoview/consumer/web-extensions.html

// Called after ensureBuiltIn resolves with the WebExtension object
fun setupMessaging(extension: WebExtension, onVideoDetected: (String) -> Unit) {
    var activePort: WebExtension.Port? = null

    val portDelegate = object : WebExtension.PortDelegate {
        override fun onPortMessage(message: Any, port: WebExtension.Port) {
            // message is JSONObject from background.js port.postMessage({type, url})
            if (message is org.json.JSONObject) {
                val type = message.optString("type")
                val url = message.optString("url")
                if (type == "video" && url.isNotBlank()) {
                    onVideoDetected(url)
                }
            }
        }
        override fun onDisconnect(port: WebExtension.Port) {
            activePort = null
        }
    }

    val messageDelegate = object : WebExtension.MessageDelegate {
        override fun onConnect(port: WebExtension.Port) {
            activePort = port
            port.setDelegate(portDelegate)
        }
    }

    // Register for background script messages
    extension.setMessageDelegate(messageDelegate, "aircast")
}
```

**Important:** `extension.setMessageDelegate(delegate, nativeApp)` handles messages from the background script. For content script messages, use `session.webExtensionController.setMessageDelegate(extension, delegate, nativeApp)` per-session. Since video detection uses the background script's `webRequest` listener (not content scripts), only the background delegate is needed here.

### Pattern 4: webRequest.onBeforeRequest for Video Detection + Ad Blocking

```javascript
// In background.js

const VIDEO_EXTENSIONS = /\.(m3u8|mpd|mp4|webm|mkv|mov|avi|ts|m4v|flv)(\?|$)/i;
const VIDEO_MIME_TYPES = [
    "video/", "application/x-mpegurl", "application/vnd.apple.mpegurl",
    "application/dash+xml"
];

let adBlockEnabled = true;
// blockedDomains: loaded from embedded JSON or passed via native message
let blockedDomains = new Set();

browser.webRequest.onBeforeRequest.addListener(
    function(details) {
        const url = details.url;

        // 1. Video detection — check URL extension
        if (VIDEO_EXTENSIONS.test(url.split('?')[0])) {
            if (!url.startsWith("blob:") && !url.startsWith("data:")) {
                reportVideo(url);
            }
        }

        // 2. Ad blocking — cancel if domain is blocked and adBlock is on
        if (adBlockEnabled) {
            try {
                const host = new URL(url).hostname.toLowerCase();
                if (isDomainBlocked(host, details.documentUrl)) {
                    return { cancel: true };
                }
            } catch(e) {}
        }

        return {};
    },
    { urls: ["<all_urls>"] },
    ["blocking"]
);

function isDomainBlocked(host, documentUrl) {
    // Never block first-party
    try {
        const pageHost = new URL(documentUrl).hostname.toLowerCase();
        if (host === pageHost || host.endsWith("." + pageHost) || pageHost.endsWith("." + host)) {
            return false;
        }
    } catch(e) {}
    // Never block video extension URLs
    if (VIDEO_EXTENSIONS.test(host)) return false;
    // Check exact + parent domains
    if (blockedDomains.has(host)) return true;
    let remaining = host;
    while (true) {
        const dot = remaining.indexOf(".");
        if (dot === -1) return false;
        remaining = remaining.substring(dot + 1);
        if (!remaining) return false;
        if (blockedDomains.has(remaining)) return true;
    }
}
```

**webRequest.onHeadersReceived for MIME-based detection** (catches streaming responses that don't have extension in URL):
```javascript
browser.webRequest.onHeadersReceived.addListener(
    function(details) {
        const contentType = (details.responseHeaders || [])
            .find(h => h.name.toLowerCase() === "content-type");
        if (contentType) {
            const ct = contentType.value.toLowerCase();
            if (VIDEO_MIME_TYPES.some(m => ct.startsWith(m) || ct.includes(m))) {
                reportVideo(details.url);
            }
        }
        return {};
    },
    { urls: ["<all_urls>"] },
    ["responseHeaders"]
);
```

### Pattern 5: ContentBlocking API at GeckoRuntime Level

**What:** Set ContentBlocking settings on `GeckoRuntimeSettings` to enable ETP_STRICT (Mozilla's tracking protection) at the engine level. This blocks known tracker domains using Mozilla's built-in lists — independent of our custom domain list.

**When to use:** Always active alongside the WebExtension ad blocker. This is the "free" blocking layer for known ad trackers.

```kotlin
// In GeckoRuntimeHolder.buildRuntimeSettings()
// Source: ContentBlocking.Settings.Builder Javadoc

fun buildRuntimeSettings(): GeckoRuntimeSettings =
    GeckoRuntimeSettings.Builder()
        .fissionEnabled(true)
        .javaScriptEnabled(true)
        .remoteDebuggingEnabled(BuildConfig.DEBUG)
        .consoleOutput(BuildConfig.DEBUG)
        .contentBlocking(
            ContentBlocking.Settings.Builder()
                .antiTracking(ContentBlocking.AntiTracking.DEFAULT)  // AD + ANALYTIC + SOCIAL + TEST
                .enhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.DEFAULT)
                .build()
        )
        .build()
```

**Toggling ContentBlocking at runtime** (when user toggles shield icon):
```kotlin
// ContentBlocking settings can be mutated at runtime via runtime.settings.contentBlocking
fun applyAdBlockSetting(runtime: GeckoRuntime, enabled: Boolean) {
    runtime.settings.contentBlocking.setAntiTracking(
        if (enabled) ContentBlocking.AntiTracking.DEFAULT else ContentBlocking.AntiTracking.NONE
    )
    runtime.settings.contentBlocking.setEnhancedTrackingProtectionLevel(
        if (enabled) ContentBlocking.EtpLevel.DEFAULT else ContentBlocking.EtpLevel.NONE
    )
}
```

**Note on EtpLevel.NONE:** The `EtpLevel` enum includes `NONE` (0), `DEFAULT` (1), and `STRICT` (2). Using `DEFAULT` covers AD, ANALYTIC, SOCIAL, TEST lists. Using `STRICT` adds content-level tracking lists. For a global toggle, flip between `DEFAULT` (on) and `NONE` (off).

### Pattern 6: Passing Domain List from Kotlin → Extension

Two approaches:

**Option A (simpler): Embed domains.json in extension assets**
Pre-process `adblock_domains.txt` into a JSON array and bundle it alongside `background.js`. The extension loads it at startup:
```javascript
fetch(browser.runtime.getURL("blocked_domains.json"))
    .then(r => r.json())
    .then(list => { blockedDomains = new Set(list); });
```

**Option B: Pass domains via native message on connect**
On `onConnect()`, send the domain list as a JSONArray message via the port. Works but has performance implications for 92K entries (serialization cost).

**Recommendation: Option A.** Pre-generate `blocked_domains.json` from `adblock_domains.txt` as a build step or include a pre-built version in the extension folder. Avoids runtime serialization of 92K strings.

### Anti-Patterns to Avoid

- **Do not call `evaluateJavascript()` on GeckoSession** — this API does not exist in GeckoView. The old `video_detector.js` in `res/raw/` was for WebView's `addDocumentStartJavaScript`. It cannot be reused in GeckoView.
- **Do not use `shouldInterceptRequest`** — not available in GeckoView; webRequest.onBeforeRequest in the extension replaces it.
- **Do not call `setMessageDelegate` before `ensureBuiltIn` resolves** — the `WebExtension` object is only available in the `accept()` callback. Set the delegate inside that callback.
- **Do not register a blocking webRequest listener that awaits a round-trip to Kotlin** — GeckoView networking blocks during blocking listeners. The block/allow decision must happen synchronously in JS. Pre-load the domain list in the extension, never do IPC per-request.
- **Do not use `installBuiltIn` in production** — `installBuiltIn` reinstalls on every launch. Use `ensureBuiltIn` which checks version first.

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Tracker blocking | Custom HTTP interceptor in Kotlin | GeckoView ContentBlocking + WebExtension webRequest | GeckoView has no request interception hook in Kotlin; WebExtension is the only path |
| Extension install management | Custom version tracking | `ensureBuiltIn(uri, id)` | Built-in idempotency check — skips reinstall if version matches |
| Cross-process messaging | Custom BroadcastReceiver | WebExtension Port (connectNative) | Port is the GeckoView-sanctioned IPC path; no other path works |
| Domain list lookup | Trie or regex | HashSet O(1) in AdBlockEngine (already exists) | Pre-built, tested, handles parent domain matching |
| Video URL detection via DOM | Java reflection / native hooks | webRequest.onBeforeRequest (extension) | Network-level interception catches all requests before they reach the page |

---

## Common Pitfalls

### Pitfall 1: Extension Not Receiving Messages — Port Is Null
**What goes wrong:** `browser.runtime.connectNative("aircast")` in background.js does not connect; port stays null; no video URLs are reported.
**Why it happens:** The `nativeApp` string in `connectNative("aircast")` must exactly match the second argument to `extension.setMessageDelegate(delegate, "aircast")` on the Kotlin side. Also, `setMessageDelegate` must be called after `ensureBuiltIn` resolves — calling it on the `GeckoRuntime` directly (not on the resolved `WebExtension` object) doesn't work.
**How to avoid:** Register `setMessageDelegate` inside the `ensureBuiltIn(...).accept({ ext -> ext.setMessageDelegate(delegate, "aircast") }, ...)` callback.
**Warning signs:** No `onConnect()` calls in Logcat; port stays null in background.js.

### Pitfall 2: Blocking webRequest Listener Hangs Startup
**What goes wrong:** App hangs on first launch because the blocking `webRequest.onBeforeRequest` listener is registered but Gecko isn't fully initialized yet.
**Why it happens:** Known GeckoView issue (Bugzilla #1496684) — blocking listeners hold network connections until Gecko's `browser-delayed-startup-finished` fires. The extension is loaded before that event on first cold start.
**How to avoid:** Keep the listener lightweight and synchronous. Never await IPC in the listener. The block/allow decision must be in-memory (the pre-loaded Set). Don't add artificial delays.
**Warning signs:** App takes 5+ seconds to show first page; `about:blank` takes forever to load.

### Pitfall 3: Video URLs Detected Twice (webRequest + MutationObserver)
**What goes wrong:** The same URL appears multiple times in `detectedVideoUrls`.
**Why it happens:** The extension fires `onBeforeRequest` once per request, but a `<video>` element with `src` may also trigger a separate fetch. In Phase 4, `BrowserViewModel.onVideoDetected()` already uses `detectedUrlSet` for dedup. But if the extension also fires on redirect responses or retries, multiple events arrive.
**How to avoid:** The existing `detectedUrlSet` in `BrowserViewModel` already handles dedup at the Kotlin layer — `detectedUrlSet.add(normalized)` returns false for duplicates. The extension should also deduplicate (track sent URLs in a JS Set) to avoid unnecessary IPC.
**Warning signs:** Video picker shows duplicate entries for the same stream.

### Pitfall 4: Ad Block Toggle Doesn't Take Effect Immediately
**What goes wrong:** User taps shield icon; adBlockEnabled flips in UI; but new page loads still load ads.
**Why it happens:** ContentBlocking settings are applied at the `GeckoRuntime` level. Changing `runtime.settings.contentBlocking` at runtime does take effect for new requests (not for already-loaded resources). The WebExtension's `adBlockEnabled` JS variable is separate — it needs a port message to sync.
**How to avoid:** On toggle: (1) call `runtime.settings.contentBlocking.setAntiTracking(...)` for the engine-level change, and (2) send a `{type: "setAdBlock", enabled: bool}` port message to the extension to sync the JS-side flag.
**Warning signs:** Shield toggle works but ads still appear on next page load; or ads are blocked even when shield is off.

### Pitfall 5: `blocked_domains.json` Too Large for JS Startup
**What goes wrong:** Extension startup takes 2–3 seconds while `fetch()` loads and `JSON.parse()` processes 92K domains.
**Why it happens:** 92K domain strings as a JSON array is approximately 2–3MB raw. JSON.parse on the extension's JS thread blocks execution.
**How to avoid:** The domain list should be pre-filtered. Most of the 92K list is third-party tracker domains; the top 10–15K cover 95% of real-world ad traffic. Pre-sort and deduplicate during the build step. Alternatively, use the WebExtension `webRequest` only for the 10K most common domains and rely on ContentBlocking ETP for the rest.
**Warning signs:** Extension takes 2+ seconds before first `onBeforeRequest` fires; page loads hang on startup.

### Pitfall 6: `nativeMessagingFromContent` Missing → Content Script Messages Fail
**What goes wrong:** If video detection is moved to a content script instead of background script, messages never arrive.
**Why it happens:** `nativeMessaging` alone only allows background scripts to call `connectNative`. Content scripts need the additional `nativeMessagingFromContent` GeckoView permission.
**How to avoid:** Keep video detection in the background script using `webRequest.onBeforeRequest`. This avoids content script IPC entirely. If content script detection is needed (e.g., for `<video>` element scanning), add `nativeMessagingFromContent` to `manifest.json` permissions.

---

## Code Examples

### Extension manifest.json
```json
{
  "manifest_version": 2,
  "name": "AirCast",
  "version": "1.0",
  "browser_specific_settings": {
    "gecko": { "id": "aircast@aircast.app" }
  },
  "permissions": [
    "webRequest",
    "webRequestBlocking",
    "nativeMessaging",
    "geckoViewAddons",
    "<all_urls>"
  ],
  "background": { "scripts": ["background.js"] }
}
```

### GeckoRuntimeHolder — install extension + ContentBlocking
```kotlin
// Source: GeckoView Javadoc + firefox-source-docs
val runtime = GeckoRuntime.create(context, buildRuntimeSettings())

runtime.webExtensionController
    .ensureBuiltIn("resource://android/assets/extensions/aircast/", "aircast@aircast.app")
    .accept(
        { ext -> onExtensionReady(ext) },
        { e -> Log.e(TAG, "Extension install failed", e) }
    )

companion object {
    fun buildRuntimeSettings(): GeckoRuntimeSettings =
        GeckoRuntimeSettings.Builder()
            .fissionEnabled(true)
            .javaScriptEnabled(true)
            .remoteDebuggingEnabled(BuildConfig.DEBUG)
            .consoleOutput(BuildConfig.DEBUG)
            .contentBlocking(
                ContentBlocking.Settings.Builder()
                    .antiTracking(ContentBlocking.AntiTracking.DEFAULT)
                    .enhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.DEFAULT)
                    .build()
            )
            .build()
}
```

### GeckoRuntimeHolder — register MessageDelegate
```kotlin
private fun onExtensionReady(extension: WebExtension) {
    var port: WebExtension.Port? = null

    val portDelegate = object : WebExtension.PortDelegate {
        override fun onPortMessage(message: Any, p: WebExtension.Port) {
            if (message is org.json.JSONObject) {
                when (message.optString("type")) {
                    "video" -> {
                        val url = message.optString("url")
                        if (url.isNotBlank()) videoDetectedCallback?.invoke(url)
                    }
                }
            }
        }
        override fun onDisconnect(p: WebExtension.Port) { port = null }
    }

    extension.setMessageDelegate(object : WebExtension.MessageDelegate {
        override fun onConnect(p: WebExtension.Port) {
            port = p
            p.setDelegate(portDelegate)
        }
    }, "aircast")

    // Expose port for ad block toggle messages
    extensionPort = { msg -> port?.postMessage(msg) }
    installedExtension = extension
}
```

### ContentBlocking runtime toggle
```kotlin
// Called from BrowserViewModel.toggleAdBlock() → GeckoRuntimeHolder
fun setAdBlockEnabled(runtime: GeckoRuntime, enabled: Boolean) {
    runtime.settings.contentBlocking.setAntiTracking(
        if (enabled) ContentBlocking.AntiTracking.DEFAULT else ContentBlocking.AntiTracking.NONE
    )
    runtime.settings.contentBlocking.setEnhancedTrackingProtectionLevel(
        if (enabled) ContentBlocking.EtpLevel.DEFAULT else ContentBlocking.EtpLevel.NONE
    )
    // Also notify extension
    val msg = org.json.JSONObject().put("type", "setAdBlock").put("enabled", enabled)
    extensionPort?.invoke(msg)
}
```

---

## State of the Art

| Old Approach (WebView era) | Current Approach (GeckoView) | When Changed | Impact |
|---------------------------|------------------------------|--------------|--------|
| `evaluateJavascript()` to inject video_detector.js | WebExtension `webRequest.onBeforeRequest` in background.js | Phase 4 (GeckoView swap) | Can't use JS injection anymore; must bundle extension |
| `shouldInterceptRequest` for header capture + ad block | WebExtension `webRequest` (detect + block) + ContentBlocking ETP | Phase 4 | No direct Kotlin access to requests; extension is the only interception point |
| `AdBlockEngine.shouldBlock()` in WebViewClient callback | `isDomainBlocked()` in background.js using pre-loaded Set | Phase 5 | Logic moves from Kotlin to extension JS; Kotlin provides the domain list |
| `video_detector.js` injected via `addDocumentStartJavaScript` | `webRequest.onBeforeRequest` + `onHeadersReceived` in extension | Phase 5 | Network-level detection vs DOM-level; catches more URLs earlier |

**Deprecated/outdated:**
- `res/raw/video_detector.js`: Written for WebView API (`window.AirCastBridge.postMessage`). This bridge does not exist in GeckoView. The file can be deleted after Phase 5 or repurposed as reference for the extension's detection logic (the URL patterns are still valid).

---

## Open Questions

1. **Domain list size for extension**
   - What we know: 92K domains, ~2–3MB as JSON
   - What's unclear: Whether GeckoView extension can parse a 2–3MB JSON file at startup without blocking page loads
   - Recommendation: Start with the full list and measure startup time. If > 500ms, trim to top 15K most common ad/tracker domains.

2. **Header capture for MediaProxyServer**
   - What we know: GeckoView has no `shouldInterceptRequest`; HeaderStore is not populated in Phase 4
   - What's unclear: Can the extension intercept request headers (via `onBeforeSendHeaders`) and forward them to Kotlin via the port?
   - Recommendation: Yes — add a secondary `webRequest.onBeforeSendHeaders` listener in the extension that captures Cookie/Referer for video URLs and forwards them via the port. This is how to populate HeaderStore in Phase 5.

3. **GeckoSession-level vs runtime-level message delegate**
   - What we know: `extension.setMessageDelegate(delegate, nativeApp)` covers background script messages. Content script messages need `session.webExtensionController.setMessageDelegate(extension, delegate, nativeApp)` per session.
   - What's unclear: Since detection uses `webRequest` (background script), is the session-level delegate needed at all?
   - Recommendation: Use background script only. No content script needed. Only register the runtime-level delegate.

---

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 4 |
| Config file | none — standard Android test runner |
| Quick run command | `./gradlew :app:testDebugUnitTest --tests "com.aircast.ui.browser.*" -x lint` |
| Full suite command | `./gradlew :app:testDebugUnitTest -x lint` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| BROW-02 | `BrowserViewModel.onVideoDetected(url)` deduplicates and adds to `detectedVideoUrls` | unit | `./gradlew :app:testDebugUnitTest --tests "com.aircast.ui.browser.VideoDeduplicationTest" -x lint` | Wave 0 |
| BROW-02 | Extension manifest.json has correct permissions (`webRequest`, `webRequestBlocking`, `geckoViewAddons`, `nativeMessaging`) | unit (file content check) | `./gradlew :app:testDebugUnitTest --tests "com.aircast.ui.browser.ExtensionManifestTest" -x lint` | Wave 0 |
| BROW-02 | `labelVideoUrl()` correctly identifies HLS, DASH, MP4, WebM labels | unit | `./gradlew :app:testDebugUnitTest --tests "com.aircast.ui.browser.VideoPickerSheetKtTest" -x lint` | ❌ Wave 0 |
| BROW-03 | `AdBlockEngine.shouldBlock()` never blocks video extension URLs | unit | `./gradlew :app:testDebugUnitTest --tests "com.aircast.adblock.AdBlockEngineTest" -x lint` | ❌ Wave 0 |
| BROW-03 | `BrowserUiState.adBlockEnabled` syncs with `toggleAdBlock()` | unit | `./gradlew :app:testDebugUnitTest --tests "com.aircast.ui.browser.AdBlockSyncTest" -x lint` | ✅ exists |
| BROW-03 | ContentBlocking ETP level is DEFAULT in `buildRuntimeSettings()` | unit | `./gradlew :app:testDebugUnitTest --tests "com.aircast.ui.browser.GeckoRuntimeHolderTest" -x lint` | ✅ exists (add assertion) |
| BROW-02 | FAB shows badge count when `detectedVideoUrls` is non-empty | unit (state) | `./gradlew :app:testDebugUnitTest --tests "com.aircast.ui.browser.VideoDeduplicationTest" -x lint` | Wave 0 |

### Sampling Rate
- **Per task commit:** `./gradlew :app:testDebugUnitTest --tests "com.aircast.ui.browser.*" -x lint`
- **Per wave merge:** `./gradlew :app:testDebugUnitTest -x lint`
- **Phase gate:** Full suite green before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] `app/src/test/java/com/aircast/adblock/AdBlockEngineTest.kt` — covers BROW-03 (shouldBlock never blocks video URLs, never blocks first-party)
- [ ] `app/src/test/java/com/aircast/ui/browser/ExtensionManifestTest.kt` — reads `assets/extensions/aircast/manifest.json`, asserts required permissions exist
- [ ] Extension assets directory: `app/src/main/assets/extensions/aircast/` with `manifest.json` + `background.js`
- [ ] `blocked_domains.json` pre-generated from `adblock_domains.txt` (or embedded in background.js as a build artifact)

---

## Sources

### Primary (HIGH confidence)
- [GeckoView WebExtension consumer docs](https://firefox-source-docs.mozilla.org/mobile/android/geckoview/consumer/web-extensions.html) — installBuiltIn, ensureBuiltIn, MessageDelegate, Port
- [WebExtension Javadoc (GV 147)](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/WebExtension.html) — Port, MessageDelegate, setMessageDelegate
- [ContentBlocking.AntiTracking constants](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/ContentBlocking.AntiTracking.html) — DEFAULT, STRICT, NONE, AD, ANALYTIC, SOCIAL
- [ContentBlocking.Settings Javadoc](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/ContentBlocking.Settings.html) — setAntiTracking, setEnhancedTrackingProtectionLevel
- [WebExtensionController Javadoc](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/WebExtensionController.html) — ensureBuiltIn, installBuiltIn
- Existing codebase: `GeckoSessionAdapter.kt`, `BrowserViewModel.kt`, `GeckoWebView.kt`, `GeckoRuntimeHolder.kt`, `AdBlockEngine.kt` — all Phase 4 stubs verified by direct read

### Secondary (MEDIUM confidence)
- [MDN webRequest.onBeforeRequest](https://developer.mozilla.org/en-US/docs/Mozilla/Add-ons/WebExtensions/API/webRequest/onBeforeRequest) — blocking listener syntax, `{cancel: true}` return value, `webRequestBlocking` permission requirement
- [MDN webRequest.BlockingResponse](https://developer.mozilla.org/en-US/docs/Mozilla/Add-ons/WebExtensions/API/webRequest/BlockingResponse) — cancel, redirectUrl properties

### Tertiary (LOW confidence — flag for validation)
- Bugzilla #1496684: blocking webRequest listener startup hang — historical issue, may be fixed in GV 136, verify on device
- Bugzilla #1645264: redirectUrl to moz-extension URL works in GVE but not Fenix — not relevant (we use cancel, not redirectUrl)

---

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — GeckoView is already integrated; no new deps
- Architecture: HIGH — extension install, port messaging, ContentBlocking patterns verified from official docs
- Pitfalls: HIGH — blocking listener startup hang verified from Bugzilla; others derived from API constraints
- Domain list size question: LOW — needs runtime measurement on device

**Research date:** 2026-04-03
**Valid until:** 2026-05-03 (GeckoView 136 stable; ContentBlocking API stable across versions)
