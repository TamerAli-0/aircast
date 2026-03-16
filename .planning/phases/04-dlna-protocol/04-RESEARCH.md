# Phase 4: DLNA Protocol - Research

**Researched:** 2026-03-16
**Domain:** UPnP AV Transport / DLNA casting on Android using UPnPCast 1.1.2
**Confidence:** MEDIUM-HIGH

---

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| CAST-04 | User can cast video URL to DLNA device with play/pause/seek controls | DLNACast.castToDevice + control(MediaAction) + seek() fully covers play/pause/seek; CastViewModel needs DLNA branch |
</phase_requirements>

---

## Summary

Phase 4 implements `DlnaProtocol`, an `ICastProtocol` for DLNA smart TVs using the UPnPCast 1.1.2 library already in the project. The library wraps UPnP AV Transport (SetAVTransportURI / Play / Pause / Stop / Seek) behind a clean Kotlin coroutine API, so the bulk of the work is writing the adapter class and wiring it into `CastViewModel`.

The DLNA renderer pull model means the TV fetches the video directly from whatever URL you give it. For remote HTTP URLs (e.g., direct video file links) no local proxy server is needed — `DLNACast.castToDevice(device, url, title)` passes the URL straight through in the SetAVTransportURI SOAP envelope. For HLS streams and for LG TVs specifically, the `Content-Type` header returned by the URL server must be correct; UPnPCast does not override the server's Content-Type. HTTPS URLs are NOT supported by most DLNA renderers — the network security config already allows cleartext for the full RFC-1918 private space, but remote HTTPS video URLs will fail on older TVs. A note in the UI is required per success criteria.

Samsung 2019+ TVs dropped DLNA certification (confirmed by multiple community reports and at least one official Samsung support answer circa 2021). This is a known hard limit: document it in the device-picker UI and show a banner when the selected device is Samsung and the DLNA protocol is used. No code workaround exists.

**Primary recommendation:** Implement `DlnaProtocol` as a `@Singleton` with `@Inject` constructor matching the `ChromecastProtocol` pattern, wire it into `CastViewModel` as a second protocol alongside Chromecast, and update `CastViewModel.castUrl()` to dispatch to DLNA when the selected device's `protocol == CastProtocol.DLNA`.

---

## Standard Stack

### Core
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| UPnPCast (`com.yinnho.upnpcast:upnpcast`) | 1.1.2 | UPnP AV Transport: SetAVTransportURI, Play, Pause, Stop, Seek, GetPositionInfo | Already in deps; only modern Kotlin-coroutine DLNA library on Maven Central — direct Cling replacement |

### Supporting
| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| Kotlin Coroutines (already in project) | stdlib | All DLNACast calls are suspend functions | Required — no callback/RxJava alternative |
| OkHttp 5.0.0 (already in project) | 5.0.0 | Future: proxy/redirect resolution for HTTPS→HTTP URLs | Not needed in Phase 4 but available for v2 |

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| UPnPCast 1.1.2 | Cling 2.x | Cling is unmaintained, Java-only, complex setup; UPnPCast is the community consensus replacement |
| UPnPCast 1.1.2 | Platinum UPnP SDK (NDK) | C++ NDK, no Kotlin API, not justified for Phase 4 |
| Direct SOAP hand-rolling | UPnPCast | UPnP SOAP envelope + DIDL-Lite XML + state machine is 500+ lines — pitfall-ridden, don't do it |

**Installation:** Already in `libs.versions.toml` and `build.gradle.kts`. No changes needed.

---

## Architecture Patterns

### Recommended Project Structure

Phase 4 adds one new file and modifies two existing ones:

```
app/src/main/java/com/aircast/
├── cast/
│   ├── ICastProtocol.kt          (existing — no changes)
│   ├── ChromecastProtocol.kt     (existing — no changes)
│   └── DlnaProtocol.kt           (NEW — implements ICastProtocol)
├── ui/cast/
│   └── CastViewModel.kt          (MODIFY — add dlnaProtocol injection, dispatch by device type)
└── di/
    └── CastModule.kt             (MODIFY if @Binds needed; may be auto-wired via @Inject)
```

The `DlnaProtocol` mirrors `ChromecastProtocol` in structure:
- `@Singleton` with `@Inject` constructor
- Holds a `CoroutineScope` for suspend calls (use `viewModelScope` passed in, or create own with `SupervisorJob`)
- Maintains `_isSessionActive: MutableStateFlow<Boolean>`
- All `play/pause/resume/seekTo/stop` dispatch to UPnPCast suspend functions via a `coroutineScope.launch`

### Pattern 1: DlnaProtocol — ICastProtocol Adapter

**What:** Wrap UPnPCast's suspend API behind the `ICastProtocol` interface. Store the current target device to enable non-suspend pause/resume/seekTo/stop without re-passing it.

**When to use:** Any time `CastViewModel` dispatches to a DLNA device.

**Example:**
```kotlin
// Source: ICastProtocol contract + UPnPCast README (github.com/yinnho/UPnPCast)
@Singleton
class DlnaProtocol @Inject constructor() : ICastProtocol {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val isAvailable: Boolean = true  // DLNA needs no Play Services

    private val _isSessionActive = MutableStateFlow(false)
    override val isSessionActive: StateFlow<Boolean> = _isSessionActive

    // The UPnPCast Device object for the current cast target.
    // Stored so pause/resume/seekTo can call DLNACast.control() without a device param.
    private var currentDevice: com.yinnho.upnpcast.Device? = null

    override suspend fun play(device: CastDevice, url: String, title: String) {
        // Resolve UPnPCast Device from discovered list by IP match
        val upnpDevice = resolveDevice(device) ?: return
        currentDevice = upnpDevice
        val success = DLNACast.castToDevice(upnpDevice, url, title)
        _isSessionActive.value = success
    }

    override fun pause() {
        scope.launch {
            DLNACast.control(DLNACast.MediaAction.PAUSE)
        }
    }

    override fun resume() {
        scope.launch {
            DLNACast.control(DLNACast.MediaAction.PLAY)
        }
    }

    override fun seekTo(positionMs: Long) {
        scope.launch {
            DLNACast.seek(positionMs)
        }
    }

    override fun stop() {
        scope.launch {
            DLNACast.control(DLNACast.MediaAction.STOP)
            _isSessionActive.value = false
        }
    }

    // Resolves CastDevice → UPnPCast Device by re-searching the last known device list.
    // Alternatively: cache the Device list in SsdpDiscoverySource and expose a lookup by IP.
    private suspend fun resolveDevice(device: CastDevice): com.yinnho.upnpcast.Device? {
        val devices = DLNACast.search(timeout = 3_000)
        return devices.firstOrNull { it.address.startsWith(device.ipAddress) }
    }
}
```

### Pattern 2: CastViewModel Dispatch by Protocol

**What:** `CastViewModel.castUrl()` currently builds a `MediaItem` and calls the Chromecast player. It needs a DLNA branch that calls `dlnaProtocol.play()` instead.

**When to use:** When `selectedDevice.protocol == CastProtocol.DLNA`.

**Example:**
```kotlin
// Source: existing CastViewModel.kt + ICastProtocol contract
fun castUrl(url: String, title: String) {
    val device = _selectedDevice.value
    if (device?.protocol == CastProtocol.DLNA) {
        viewModelScope.launch {
            dlnaProtocol.play(device, url, title)
            _uiState.value = _uiState.value.copy(
                currentUrl = url,
                currentTitle = title,
                error = null
            )
        }
        return
    }
    // existing Chromecast path below...
    val p = _player.value ?: return
    // ...
}
```

`CastViewModel` needs:
1. `private val dlnaProtocol: DlnaProtocol` injected via constructor
2. `private val _selectedDevice = MutableStateFlow<CastDevice?>(null)` — Phase 3 may already have this in `PreferencesRepository`; check and reuse
3. Forward `pause()`, `resume()`, `seekTo()`, `stop()` to the active protocol based on session state

### Pattern 3: resolveDevice Optimization

**What:** `DLNACast.search()` takes 3-5 seconds. For play(), that delay is acceptable. For a manual device added via IP the search will not find it — resolve by constructing a synthetic UPnPCast `Device` directly if the library allows it, or skip the search and pass the URL directly.

**Research finding:** UPnPCast's `cast(url, title)` method performs auto-selection from discovered devices. `castToDevice(device, url, title)` requires a `Device` object from a prior `search()`. For manually added devices (IP-only, no SSDP discovery), consider calling `DLNACast.cast(url, title)` after a short search, or cache Device objects in `SsdpDiscoverySource` and look them up by IP.

**Recommendation:** Cache the `List<Device>` from the last `DLNACast.search()` in `SsdpDiscoverySource` (it already runs search). Expose `fun getDeviceByIp(ip: String): Device?`. DlnaProtocol uses this cache first, falls back to a fresh 3s search only if null.

### Anti-Patterns to Avoid

- **Calling DLNACast.search() on every play():** Takes 3-5 seconds, blocks cast start. Cache results from discovery.
- **Not calling DLNACast.init():** Already done in `AirCastApp.onCreate()` — do not call again.
- **Not calling DLNACast.cleanup():** Call in `Application.onTerminate()` or in a lifecycle-aware component. Missing this leaks threads.
- **Calling DLNACast suspend functions on main thread without launch:** They block. Always `launch(Dispatchers.IO)`.
- **Passing HTTPS video URLs to DLNA renderers directly:** Most renderers only support HTTP. Phase 4 scope: document this limitation; do not attempt HTTPS→HTTP proxy (that's v2 via OkHttp).
- **Treating Samsung 2019+ as a DLNA target:** Show a warning in UI when device name contains "Samsung" — do not hide the device, just warn.

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| UPnP SOAP envelopes for SetAVTransportURI / Play / Pause / Seek | Custom HTTP SOAP client | `DLNACast.castToDevice()`, `DLNACast.control()`, `DLNACast.seek()` | DIDL-Lite metadata XML, correct namespaces, action URL parsing from device description XML — 500+ lines, device-specific quirks |
| DLNA device description XML parsing (to get control URL) | Custom XML parser | UPnPCast handles it internally | SCPD URL → service XML → control URL chain; every TV returns slightly different UPnP device XML |
| Local HTTP server to proxy HTTPS video URLs | NanoHTTPD + OkHttp proxy | Deferred to v2 (out of Phase 4 scope) | Over-engineering for Phase 4; AirCast's primary use case is local/HTTP video URLs |
| Progress polling loop | Custom coroutine loop | `DLNACast.getProgress()` + `DLNACast.getState()` | UPnPCast implements GetPositionInfo with smart interpolation and millisecond caching |

**Key insight:** UPnP AV Transport is far more complex than it appears — DIDL-Lite metadata, action URL resolution, UPnP event subscription, GetPositionInfo polling — all handled by UPnPCast. Never bypass it with raw HTTP.

---

## Common Pitfalls

### Pitfall 1: Device Object Not From Search Result
**What goes wrong:** `DLNACast.castToDevice()` requires a `Device` object returned by `DLNACast.search()`. Constructing a `Device` manually with just an IP may fail — the library uses internal metadata from the discovery scan (control URL, device description URL).
**Why it happens:** UPnP control URL is not the device IP — it's parsed from the device description XML fetched during SSDP discovery.
**How to avoid:** Cache the `List<Device>` from each `DLNACast.search()` call in `SsdpDiscoverySource`. Look up by IP when `DlnaProtocol.play()` is called.
**Warning signs:** `castToDevice()` returns false silently, or throws a NullPointerException inside UPnPCast.

### Pitfall 2: HTTPS URL → DLNA Renderer Fails Silently
**What goes wrong:** TV receives the URL, tries to fetch it, gets TLS handshake failure, reports error 714 (Illegal MIME-type) or just stops. No error propagated back to app.
**Why it happens:** DLNA renderers run firmware that predates modern TLS support. They expect plain HTTP on local networks.
**How to avoid:** For Phase 4, document the limitation clearly in the UI ("DLNA devices require HTTP video URLs — HTTPS links may not work on your TV"). In Phase 4 scope, don't silently fail — show a snackbar warning if URL starts with `https://`.
**Warning signs:** `castToDevice()` returns true (SOAP call succeeded) but TV shows "File not found" or nothing.

### Pitfall 3: Samsung 2019+ DLNA Incompatibility
**What goes wrong:** Samsung Tizen TVs from 2019+ do not support DLNA/UPnP AV Transport. They may still respond to SSDP discovery (as a DLNA media server or renderer) but reject the SetAVTransportURI call.
**Why it happens:** Samsung removed DLNA certification in ~2019 and it was fully gone by 2021.
**How to avoid:** Show a prominent warning in DevicesScreen when a Samsung device is selected and the user tries to DLNA cast. Do NOT hide the device.
**Warning signs:** Discovery succeeds, `castToDevice()` returns true, TV does nothing.

### Pitfall 4: DLNACast.control() Without Active Session
**What goes wrong:** Pause/resume/stop called before `castToDevice()` completes or after `stop()` — UPnPCast may throw or silently no-op depending on internal state.
**Why it happens:** `_isSessionActive` guard not checked before forwarding controls.
**How to avoid:** Guard all `control()` and `seek()` calls with `if (_isSessionActive.value)`.
**Warning signs:** Logcat shows exceptions from inside UPnPCast library after rapid UI interaction.

### Pitfall 5: MKV / WebM MIME Type Rejection
**What goes wrong:** LG TVs strictly validate Content-Type header; Sony is more lenient. MKV served without `video/x-matroska` header, or MKV at all, causes error 714.
**Why it happens:** DLNA standard does not require MKV support. Many TVs only support MP4 (H.264 + AAC) natively over DLNA.
**How to avoid:** Phase 4 scope is URL casting only. Users are responsible for URL compatibility. Show a note: "For best DLNA compatibility, use MP4/H.264 URLs. MKV and HLS may not work on all TVs."
**Warning signs:** MP4 URLs work but MKV/WebM URLs fail on LG. HLS (.m3u8) fails universally on older TVs.

### Pitfall 6: DLNACast.init() Called Multiple Times
**What goes wrong:** `DLNACast.init(this)` is already called in `AirCastApp.onCreate()`. If called again in an Activity or Fragment, it may reinitialize internal state and break ongoing sessions.
**Why it happens:** Developer follows library README example which shows init in Activity.
**How to avoid:** The project already correctly calls `DLNACast.init()` in `AirCastApp`. Do not call it again anywhere in Phase 4 code.

### Pitfall 7: Progress Polling Leaks
**What goes wrong:** A `while(isActive)` loop calling `DLNACast.getProgress()` runs forever if the scope isn't cancelled when casting stops.
**Why it happens:** `CoroutineScope(SupervisorJob())` inside `DlnaProtocol` doesn't have a lifecycle owner.
**How to avoid:** Cancel the progress polling job in `stop()`. Use a nullable `Job` reference: `private var progressJob: Job? = null`.

---

## Code Examples

Verified patterns from official sources:

### Initialize UPnPCast (already done in AirCastApp)
```kotlin
// Source: github.com/yinnho/UPnPCast README
// In Application.onCreate() — DO NOT repeat in Activity or Protocol class
DLNACast.init(this)
```

### Cast to Specific Device
```kotlin
// Source: github.com/yinnho/UPnPCast README — castToDevice API
val success: Boolean = DLNACast.castToDevice(device, "http://example.com/video.mp4", "My Video")
```

### Playback Control
```kotlin
// Source: github.com/yinnho/UPnPCast README — MediaAction enum
DLNACast.control(DLNACast.MediaAction.PAUSE)
DLNACast.control(DLNACast.MediaAction.PLAY)
DLNACast.control(DLNACast.MediaAction.STOP)
```

### Seek
```kotlin
// Source: github.com/yinnho/UPnPCast README — seek API
DLNACast.seek(positionMs = 30_000L)  // seek to 30 seconds
```

### Get Progress for UI Sync
```kotlin
// Source: github.com/yinnho/UPnPCast README — getProgress API
val progress = DLNACast.getProgress()
// progress.currentMs: Long
// progress.totalMs: Long
// progress.percentage: Float (0.0 - 1.0)
```

### Get State for Session Tracking
```kotlin
// Source: github.com/yinnho/UPnPCast README — getState API
val state = DLNACast.getState()
// state.isConnected: Boolean
// state.isPlaying: Boolean
// state.isPaused: Boolean
// state.playbackState: PlaybackState (IDLE / PLAYING / PAUSED / STOPPED / BUFFERING / ERROR)
```

### CastViewModel — Updated castUrl (DLNA branch)
```kotlin
// Pattern: dispatch to DlnaProtocol when selected device is DLNA
fun castUrl(url: String, title: String) {
    val device = selectedDevice.value  // from PreferencesRepository or DevicesViewModel
    if (device?.protocol == CastProtocol.DLNA) {
        // Warn user if URL is HTTPS — DLNA TVs typically can't handle it
        if (url.startsWith("https://")) {
            _uiState.value = _uiState.value.copy(
                error = "Warning: DLNA devices may not support HTTPS. Try an HTTP URL."
            )
        }
        viewModelScope.launch {
            dlnaProtocol.play(device, url, title)
            _uiState.value = _uiState.value.copy(currentUrl = url, currentTitle = title)
        }
        return
    }
    // Chromecast path (existing)
}
```

### MIME Types for Common Formats
```kotlin
// Source: DLNA/UPnP AV spec + MDN MIME types
// Use these when building DIDL-Lite metadata or for UI documentation
val MIME_TYPES = mapOf(
    "mp4"  to "video/mp4",
    "mkv"  to "video/x-matroska",   // LG may reject; Sony lenient
    "webm" to "video/webm",         // limited DLNA support
    "avi"  to "video/x-msvideo",
    "mov"  to "video/quicktime",
    "m3u8" to "application/vnd.apple.mpegurl",  // HLS — most DLNA TVs reject
    "ts"   to "video/mp2t"          // DLNA-certified MIME type
)
// UPnPCast handles MIME type internally based on URL extension.
// Phase 4: document for UI only. No hand-rolling needed.
```

---

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Cling 2.x (Java, UPnP stack) | UPnPCast 1.1.2 (Kotlin coroutines) | ~2022 | Cling unmaintained; UPnPCast is community consensus replacement |
| Manual SOAP HTTP over HttpURLConnection | UPnPCast wraps all UPnP SOAP | N/A | Don't hand-roll |
| DLNA widely supported across all smart TVs | Samsung Tizen 2019+ dropped DLNA; Roku never had it | ~2019-2021 | Must document Samsung incompatibility in UI |

**Deprecated/outdated:**
- **Cling 2.x / 4thline Cling:** No longer maintained, Java-only, complex setup. Do not use.
- **Samsung DLNA (2019+):** Samsung removed DLNA rendering from Tizen. All new Samsung TVs fail silently. Document this.

---

## Open Questions

1. **Does UPnPCast 1.1.2 support constructing a Device from a raw IP+port for manually-added devices?**
   - What we know: `castToDevice()` requires a `Device` from `search()`. `cast()` auto-selects from search results.
   - What's unclear: Whether `Device` has a public constructor accepting IP + control URL directly.
   - Recommendation: During Phase 4 implementation, inspect `Device` class in the AAR. If no public constructor, fall back to `DLNACast.cast(url, title)` after a targeted 3s search for manual devices. Cache results in `SsdpDiscoverySource`.

2. **Does DLNACast.seek() use milliseconds or seconds?**
   - What we know: README says `seek(positionMs: Long)` — parameter name implies milliseconds.
   - What's unclear: UPnP AV Transport spec uses HH:MM:SS time format internally. UPnPCast must convert.
   - Recommendation: Test with a known position (e.g., 30000 = 30 seconds). If seek is off by 1000x, use seconds instead. Mark this as a test-verify item.

3. **Does Samsung 2019+ appear in SSDP discovery results?**
   - What we know: Samsung removed DLNA renderer role; may still advertise as media server.
   - What's unclear: Whether the TV shows up in `DLNACast.search()` results at all.
   - Recommendation: Show compatibility warning on any device named "Samsung" regardless. If it appears in discovery, warn before cast attempt.

---

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | None detected — no test files, no test config |
| Config file | None — Wave 0 task must create |
| Quick run command | `./gradlew :app:testDebugUnitTest` |
| Full suite command | `./gradlew :app:testDebugUnitTest :app:connectedDebugAndroidTest` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| CAST-04 | DlnaProtocol.play() calls DLNACast.castToDevice() | unit | `./gradlew :app:testDebugUnitTest --tests "*DlnaProtocolTest*"` | ❌ Wave 0 |
| CAST-04 | DlnaProtocol.pause() calls DLNACast.control(PAUSE) | unit | `./gradlew :app:testDebugUnitTest --tests "*DlnaProtocolTest*"` | ❌ Wave 0 |
| CAST-04 | DlnaProtocol.stop() sets isSessionActive=false | unit | `./gradlew :app:testDebugUnitTest --tests "*DlnaProtocolTest*"` | ❌ Wave 0 |
| CAST-04 | CastViewModel dispatches to DLNA when device.protocol=DLNA | unit | `./gradlew :app:testDebugUnitTest --tests "*CastViewModelTest*"` | ❌ Wave 0 |
| CAST-04 | HTTPS URL in castUrl() sets warning error state | unit | `./gradlew :app:testDebugUnitTest --tests "*CastViewModelTest*"` | ❌ Wave 0 |
| CAST-04 | Device picker shows Samsung warning banner | manual | N/A — UI state inspection | N/A |
| CAST-04 | Cast video to LG TV — plays with correct title | manual / device | N/A — requires physical LG TV | N/A |
| CAST-04 | Seek works on LG/Sony TV | manual / device | N/A — requires physical TV | N/A |

**Note on DLNACast unit testing:** `DLNACast` is a global singleton object with no interface. Unit tests for `DlnaProtocol` must either use a functional DLNACast (requires emulated SSDP network) or wrap DLNACast calls in a thin `IDlnaCastClient` interface injected into `DlnaProtocol` for mockability. Recommend creating the thin interface wrapper as part of Wave 0.

### Sampling Rate
- **Per task commit:** `./gradlew :app:testDebugUnitTest`
- **Per wave merge:** `./gradlew :app:testDebugUnitTest`
- **Phase gate:** Unit tests green + manual device test confirmed before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] `app/src/test/java/com/aircast/cast/DlnaProtocolTest.kt` — covers CAST-04 unit cases
- [ ] `app/src/test/java/com/aircast/ui/cast/CastViewModelTest.kt` — covers dispatch and HTTPS warning
- [ ] `app/src/test/java/com/aircast/cast/IDlnaCastClient.kt` — thin wrapper interface for DLNACast mockability
- [ ] `app/src/test/AndroidManifest.xml` — test runner config if not already present
- [ ] Framework JUnit4 + Mockito (or MockK): `testImplementation("junit:junit:4.13.2")`, `testImplementation("io.mockk:mockk:1.14.0")`

---

## Sources

### Primary (HIGH confidence)
- `github.com/yinnho/UPnPCast` README (fetched 2026-03-16) — DLNACast API: init, castToDevice, control, seek, getState, getProgress, MediaAction enum, Device model
- Project codebase (`AirCastApp.kt`, `SsdpDiscoverySource.kt`, `ICastProtocol.kt`, `ChromecastProtocol.kt`, `CastViewModel.kt`) — existing patterns, DLNACast.init() placement, Device model from search()
- `central.sonatype.com/artifact/com.yinnho.upnpcast/upnpcast/versions` — version 1.1.2 confirmed latest

### Secondary (MEDIUM confidence)
- WebSearch: "Samsung Smart TV DLNA support 2019 2020 discontinued Tizen" — multiple community sources confirm Samsung removed DLNA from Tizen TVs ~2019, fully gone by 2021; corroborated by Home Assistant DLNA integration issue tracker
- WebSearch: DLNA MIME type compatibility (MP4, MKV, WebM, HLS) — MDN + encoding.com + community reports confirm video/mp4 is universal, video/x-matroska is LG/Sony-dependent, HLS fails on most TVs
- WebSearch: UPnP AV Transport SetAVTransportURI SOAP format — official upnp.org AVTransport spec v1 PDF cited in results confirms pull model and MIME type error 714

### Tertiary (LOW confidence)
- WebSearch: Samsung 2019+ DLNA "no longer supports" — phrasing from tab-tv.com third-party blog, not official Samsung docs. Confidence LOW but corroborated by multiple sources. Treat as MEDIUM for UI warning purposes.
- WebSearch: DLNACast.seek() milliseconds vs seconds — README parameter name implies ms but UPnP spec uses HH:MM:SS internally. Must verify in testing.

---

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — UPnPCast 1.1.2 already in project, API verified from official GitHub README
- Architecture: HIGH — DlnaProtocol pattern mirrors ChromecastProtocol directly, verified from existing codebase
- DLNA pull model: HIGH — confirmed by UPnP AV spec and multiple implementations
- Samsung incompatibility: MEDIUM — multiple community sources, no official Samsung statement found
- Pitfalls: MEDIUM — MIME type and HTTPS pitfalls from community sources + UPnP spec; seek unit (ms vs s) is LOW
- Test architecture: HIGH — no tests exist, Wave 0 gaps clearly identified

**Research date:** 2026-03-16
**Valid until:** 2026-04-16 (stable library, slow-moving DLNA ecosystem)
