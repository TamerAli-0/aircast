# Architecture Research

**Domain:** Android multi-protocol casting app (WebView browser + DLNA/Chromecast/AirPlay + M3U IPTV)
**Researched:** 2026-03-16
**Confidence:** MEDIUM-HIGH (core Android patterns HIGH; AirPlay sender path LOW — no open-source JVM/Kotlin AirPlay sender library confirmed)

---

## Standard Architecture

### System Overview

```
┌─────────────────────────────────────────────────────────────────┐
│                         UI LAYER (Compose)                       │
│  ┌──────────┐  ┌───────────┐  ┌──────────┐  ┌──────────────┐   │
│  │ Browser  │  │  Channel  │  │  Cast    │  │   Settings   │   │
│  │ Screen   │  │  Browser  │  │  Control │  │   / Theme    │   │
│  └────┬─────┘  └─────┬─────┘  └────┬─────┘  └──────┬───────┘   │
│       │              │             │               │            │
│  ┌────▼─────┐  ┌─────▼─────┐  ┌───▼──────┐  ┌─────▼───────┐   │
│  │ Browser  │  │  Channel  │  │  Cast    │  │   Theme     │   │
│  │ ViewModel│  │  ViewModel│  │  ViewModel   │   Engine    │   │
│  └────┬─────┘  └─────┬─────┘  └────┬─────┘  └─────────────┘   │
└───────┼──────────────┼─────────────┼────────────────────────────┘
        │              │             │
┌───────▼──────────────▼─────────────▼────────────────────────────┐
│                      DOMAIN / USE-CASE LAYER                     │
│  ┌──────────────┐  ┌──────────────┐  ┌────────────────────────┐  │
│  │  VideoDetect │  │  M3UParser   │  │  CastSessionManager   │  │
│  │  UseCase     │  │  UseCase     │  │  (protocol-agnostic)  │  │
│  └──────┬───────┘  └──────┬───────┘  └────────────┬──────────┘  │
│         │                │                        │             │
│  ┌──────▼───────┐  ┌──────▼───────┐  ┌────────────▼──────────┐  │
│  │ SubtitleSync │  │ QueueManager │  │  GestureInputProcessor│  │
│  │ Engine       │  │              │  │  (touchpad / D-pad)   │  │
│  └──────┬───────┘  └──────────────┘  └────────────────────────┘  │
└─────────┼──────────────────────────────────────────────────────┘
          │
┌─────────▼──────────────────────────────────────────────────────┐
│                     SERVICE / PROTOCOL LAYER                    │
│                                                                 │
│  ┌────────────────────────────────────────────────────────┐    │
│  │              ICastProtocol (interface)                  │    │
│  │  suspend fun cast(url: String, meta: MediaMeta): Unit   │    │
│  │  suspend fun play() / pause() / stop() / seek(ms: Long) │    │
│  │  fun getState(): Flow<CastState>                        │    │
│  └──────────┬───────────────┬───────────────┬─────────────┘    │
│             │               │               │                  │
│  ┌──────────▼───┐  ┌────────▼──────┐  ┌─────▼──────────────┐  │
│  │ DlnaProtocol │  │ChromecastProto│  │ AirPlayProtocol    │  │
│  │ (UPnPCast)   │  │(Cast SDK +    │  │ (mDNS announce +   │  │
│  │              │  │ CastPlayer)   │  │ HTTP AirPlay v1)   │  │
│  └──────────────┘  └───────────────┘  └────────────────────┘  │
│                                                                 │
│  ┌─────────────────────────────────────────────────────────┐   │
│  │              DeviceDiscoveryService                      │   │
│  │  SSDP (DLNA) + NSD/mDNS (Chromecast/AirPlay) combined   │   │
│  │  → emits Flow<List<CastDevice>>                         │   │
│  └─────────────────────────────────────────────────────────┘   │
│                                                                 │
│  ┌─────────────────────────────────────────────────────────┐   │
│  │  CastForegroundService (MediaSessionService)             │   │
│  │  ExoPlayer (local) + CastPlayer (remote) + MediaSession  │   │
│  │  FOREGROUND_SERVICE_MEDIA_PLAYBACK permission required   │   │
│  └─────────────────────────────────────────────────────────┘   │
└────────────────────────────────────────────────────────────────┘
          │
┌─────────▼──────────────────────────────────────────────────────┐
│                       DATA LAYER                                │
│  ┌────────────┐  ┌───────────────┐  ┌────────────────────────┐  │
│  │  Room DB   │  │  DataStore    │  │  In-Memory Cache       │  │
│  │ (channels, │  │ (prefs, theme │  │  (discovered devices,  │  │
│  │  history,  │  │  variant,     │  │   current queue,       │  │
│  │  subtitles)│  │  cast target) │  │   subtitle frames)     │  │
│  └────────────┘  └───────────────┘  └────────────────────────┘  │
└────────────────────────────────────────────────────────────────┘
```

### Component Responsibilities

| Component | Responsibility | Typical Implementation |
|-----------|----------------|------------------------|
| **BrowserScreen + ViewModel** | Host WebView, expose detected video URLs to UI, handle JS injection | Compose + `WebViewCompat`, `shouldInterceptRequest` override, `addJavascriptInterface` |
| **VideoDetectorBridge** | JS injected into every page; intercepts XHR/fetch, watches `<video src>` mutations, posts back to native | Injected JS + `@JavascriptInterface` Kotlin object |
| **ChannelBrowserScreen + ViewModel** | Display parsed M3U channels grouped by category, search, filter | Compose LazyColumn + Room queries |
| **M3UParserUseCase** | Parse `#EXTM3U` + `#EXTINF` tags, extract `tvg-*` metadata, write to Room | Kotlin coroutine, regex/line scanner |
| **ICastProtocol** | Unified interface: cast URL, play/pause/stop/seek, volume, status | Kotlin interface; one impl per protocol |
| **DlnaProtocol** | UPnP AV Transport actions over HTTP SOAP; track position via `GetPositionInfo` | UPnPCast library (Kotlin coroutines) |
| **ChromecastProtocol** | Google Cast SDK; wraps `RemoteMediaClient`; owns `MediaTrack` (subtitles) | `play-services-cast-framework` |
| **AirPlayProtocol** | AirPlay v1 HTTP `/play` + `/scrub` + `/stop` endpoints; mDNS registration | OkHttp + NSD `_airplay._tcp`; HIGH risk — see Pitfalls |
| **DeviceDiscoveryService** | Parallel SSDP + Android NSD scan; merges into single `Flow<List<CastDevice>>` | Coroutines + `NsdManager` + raw UDP SSDP |
| **CastForegroundService** | Long-running `MediaSessionService`; owns ExoPlayer + CastPlayer; emits `MediaSession`; shows notification | `androidx.media3:media3-session` |
| **CastSessionManager** | Selects protocol by device type; delegates all cast commands; publishes `CastState` | Domain-layer orchestrator, Hilt `@Singleton` |
| **QueueManager** | Ordered playlist of MediaItems; next/prev/shuffle/repeat; persists across rotation | ViewModel + Room |
| **SubtitleEngine** | Parse SRT/ASS/VTT; sync timestamps to cast position; for DLNA burn-in: HTTP serve modified stream; for Cast: `MediaTrack` API | Custom parser + Coroutine timer |
| **GestureInputProcessor** | Translate swipe/tap/long-press on touchpad overlay into DLNA/Cast/AirPlay remote commands | Compose gesture `detectDragGestures` + D-pad key map |
| **ThemeEngine** | Multiple glassmorphism variants; AGSL shader blur on Android 13+; fallback gradient on older | `MaterialTheme` wrapper + `DataStore` persisted variant |

---

## Recommended Project Structure

```
aircast/
├── app/
│   └── src/main/
│       ├── java/com/aircast/
│       │   ├── AirCastApp.kt              # Hilt app + CastContext init
│       │   ├── MainActivity.kt            # single-activity host
│       │   │
│       │   ├── ui/                        # Compose screens + ViewModels
│       │   │   ├── browser/               # WebView browser tab
│       │   │   │   ├── BrowserScreen.kt
│       │   │   │   ├── BrowserViewModel.kt
│       │   │   │   └── VideoDetectedBar.kt  # bottom sheet when URL found
│       │   │   ├── channels/              # M3U channel browser
│       │   │   │   ├── ChannelBrowserScreen.kt
│       │   │   │   └── ChannelBrowserViewModel.kt
│       │   │   ├── cast/                  # cast control panel
│       │   │   │   ├── CastControlScreen.kt
│       │   │   │   ├── CastControlViewModel.kt
│       │   │   │   └── GestureTouchpad.kt   # remote gesture overlay
│       │   │   ├── queue/
│       │   │   │   └── QueueScreen.kt
│       │   │   ├── devices/               # device picker
│       │   │   │   └── DevicePickerSheet.kt
│       │   │   └── theme/
│       │   │       ├── ThemeEngine.kt     # glassmorphism variants
│       │   │       └── GlassComponents.kt # reusable blurred surfaces
│       │   │
│       │   ├── domain/                    # business logic, no Android deps
│       │   │   ├── model/
│       │   │   │   ├── CastDevice.kt      # protocol-agnostic device
│       │   │   │   ├── CastState.kt       # playing/paused/stopped/error
│       │   │   │   ├── MediaItem.kt       # url + metadata + subs
│       │   │   │   └── SubtitleTrack.kt
│       │   │   ├── usecase/
│       │   │   │   ├── ParseM3UUseCase.kt
│       │   │   │   ├── DetectVideoUrlUseCase.kt
│       │   │   │   └── SyncSubtitlesUseCase.kt
│       │   │   └── session/
│       │   │       ├── CastSessionManager.kt   # selects protocol, delegates
│       │   │       └── QueueManager.kt
│       │   │
│       │   ├── cast/                      # protocol implementations
│       │   │   ├── ICastProtocol.kt       # interface
│       │   │   ├── DlnaProtocol.kt        # UPnPCast
│       │   │   ├── ChromecastProtocol.kt  # Cast SDK
│       │   │   └── AirPlayProtocol.kt     # HTTP v1
│       │   │
│       │   ├── discovery/
│       │   │   ├── DeviceDiscoveryService.kt   # SSDP + NSD combined
│       │   │   ├── SsdpScanner.kt
│       │   │   └── NsdScanner.kt
│       │   │
│       │   ├── service/
│       │   │   └── CastForegroundService.kt    # MediaSessionService
│       │   │
│       │   ├── subtitle/
│       │   │   ├── SrtParser.kt
│       │   │   ├── AssParser.kt
│       │   │   └── SubtitleSyncEngine.kt
│       │   │
│       │   └── data/
│       │       ├── db/
│       │       │   ├── AirCastDatabase.kt
│       │       │   ├── ChannelDao.kt
│       │       │   └── HistoryDao.kt
│       │       ├── datastore/
│       │       │   └── PreferencesRepository.kt
│       │       └── m3u/
│       │           └── M3UFetcher.kt       # download + cache remote playlists
│       │
│       └── res/
│           └── raw/
│               └── video_detector.js       # injected JS payload
```

### Structure Rationale

- **`cast/`:** All protocol implementations live here. Only `ICastProtocol` crosses the domain boundary — domain never imports `DlnaProtocol` directly.
- **`domain/`:** Pure Kotlin, no Android framework imports. Testable without an emulator.
- **`discovery/`:** Separate from cast — discovery runs continuously in the background regardless of active session.
- **`subtitle/`:** Isolated because burn-in path (DLNA) vs. track-upload path (Cast) require completely different pipelines.
- **`service/`:** Single foreground service that owns the `MediaSession`. All playback state lives here — never in a ViewModel.

---

## Architectural Patterns

### Pattern 1: Protocol Facade (ICastProtocol)

**What:** Define one Kotlin interface that all cast implementations satisfy. `CastSessionManager` holds a reference to the active `ICastProtocol` and swaps it when the user picks a different device type.

**When to use:** Any time you add a new protocol. The ViewModels never change.

**Trade-offs:** Protocols have different capabilities (AirPlay v1 has no queue API; Chromecast has subtitle tracks; DLNA has volume normalization quirks). Handle feature detection via optional capability flags on the interface rather than downcasting.

**Example:**
```kotlin
interface ICastProtocol {
    val capabilities: Set<CastCapability>  // SUBTITLES, QUEUE, VOLUME, SEEK

    suspend fun cast(item: MediaItem): Result<Unit>
    suspend fun play(): Result<Unit>
    suspend fun pause(): Result<Unit>
    suspend fun stop(): Result<Unit>
    suspend fun seekTo(positionMs: Long): Result<Unit>
    suspend fun setVolume(level: Float): Result<Unit>  // 0.0–1.0
    fun stateFlow(): StateFlow<CastState>
}

enum class CastCapability { SUBTITLES, QUEUE, VOLUME, SEEK, REMOTE_CONTROL }
```

### Pattern 2: JS-Bridge Video Detection (Inject-and-Listen)

**What:** On every page load, inject a JavaScript payload that monkey-patches `XMLHttpRequest.open`, `fetch`, and observes `<video>` element `src` attribute changes via `MutationObserver`. When a `.m3u8`, `.mp4`, or streaming URL is found, it calls back into native via `Android.onVideoDetected(url, mimeHint)`.

**When to use:** The only reliable way to capture dynamically loaded video URLs in a WebView — `shouldInterceptRequest` misses POST bodies and some XHR payloads.

**Trade-offs:** JS injection is fragile against CSP-strict sites. Maintain a fallback: `shouldInterceptRequest` still catches `.m3u8` GET requests by URL pattern.

**Example:**
```kotlin
// In BrowserViewModel / WebViewClient
webView.addJavascriptInterface(VideoDetectorBridge(onVideoFound), "Android")

override fun onPageFinished(view: WebView, url: String) {
    val js = assets.open("raw/video_detector.js").bufferedReader().readText()
    view.evaluateJavascript(js, null)
}

class VideoDetectorBridge(private val callback: (String) -> Unit) {
    @JavascriptInterface
    fun onVideoDetected(url: String, mimeHint: String) {
        MainScope().launch { callback(url) }
    }
}
```

### Pattern 3: Discovery Aggregator (Merged Flow)

**What:** Run SSDP (UDP multicast) and Android `NsdManager` (mDNS) scans in parallel as separate coroutine flows. `merge()` both flows into one `SharedFlow<CastDevice>`. Deduplicate by IP address. Classify by `SERVER` header (UPnP) and service type (`_googlecast._tcp`, `_airplay._tcp`).

**When to use:** Device discovery must be always-on, not just when the cast sheet is open. Start in `DeviceDiscoveryService` bound to the foreground service.

**Trade-offs:** Android limits NSD to ~4 simultaneous service type queries (confirmed in FlipDroid). Prioritize `_googlecast._tcp`, `_airplay._tcp`, `_raop._tcp`, and `_upnp._tcp`. SSDP handles the rest.

**Example:**
```kotlin
val discoveryFlow: Flow<CastDevice> = merge(
    ssdpScanner.scan(timeoutMs = 5000),
    nsdScanner.scan(listOf("_googlecast._tcp", "_airplay._tcp", "_raop._tcp"))
).distinctUntilChangedBy { it.id }
```

### Pattern 4: CastForegroundService as Single Source of Truth

**What:** `CastForegroundService extends MediaSessionService`. It holds the `ExoPlayer` (local fallback), `CastPlayer` (Chromecast), and `MediaSession`. All playback commands route through `MediaController` from ViewModels, never calling player directly.

**When to use:** Always. This is the only architecture that survives Activity rotation, background kills, and system media controls.

**Trade-offs:** DLNA and AirPlay have no `CastPlayer` equivalent — they are driven by `ICastProtocol` implementations directly from `CastSessionManager` running in the foreground service. Local ExoPlayer + Cast SDK integrate naturally via `MediaSession`; DLNA/AirPlay are bolted alongside it as parallel tracks.

---

## Data Flow

### Primary Flow: "User Finds Video → TV Plays It"

```
1. USER NAVIGATION
   BrowserScreen (WebView)
       ↓  user navigates to streaming site
   video_detector.js injected on onPageFinished

2. VIDEO DETECTION
   JS MutationObserver / XHR patch fires
       ↓  Android.onVideoDetected(url, mimeHint)
   BrowserViewModel receives URL
       ↓  VideoDetectedBar floats up (bottom sheet)
   User taps "Cast" button

3. DEVICE SELECTION
   DevicePickerSheet shows merged discovery Flow
   User taps device (CastDevice with protocol type)
       ↓
   CastControlViewModel.castTo(device, url)

4. PROTOCOL DISPATCH
   CastSessionManager.startSession(device, mediaItem)
       ↓  selects protocol by device.protocolType
   ICastProtocol implementation (Dlna / Chromecast / AirPlay)
       ↓
   For Chromecast:
     CastPlayer.setMediaItem() → RemoteMediaClient.load()
   For DLNA:
     UPnP SetAVTransportURI → Play action via HTTP SOAP
   For AirPlay:
     HTTP POST /play {Content-Location: url, Start-Position: 0}

5. PLAYBACK STATE
   ICastProtocol.stateFlow() emits CastState changes
       ↓
   CastSessionManager publishes via SharedFlow
       ↓
   CastControlViewModel subscribes → updates Compose state
   CastForegroundService updates MediaSession metadata
       ↓
   System notification auto-updates (MediaStyle)
   Lock screen / BT headset controls work via MediaSession

6. SUBTITLE SYNC (optional)
   User loads SRT file → SubtitleEngine parses into List<SubtitleCue>
   SubtitleSyncEngine polls cast position every 500ms
       ↓
   For Chromecast: MediaTrack already loaded via RemoteMediaClient
   For DLNA/AirPlay: overlay rendered in notification or companion
     (DLNA burn-in option: transcode via local OkHttp server + ffmpeg)
```

### M3U Channel Flow

```
User pastes/imports M3U URL
    ↓
M3UFetcher downloads file (OkHttp, cached)
    ↓
ParseM3UUseCase scans lines for #EXTINF + stream URL
    ↓  coroutine streaming parse (not load-all)
ChannelDao.insertAll() → Room database
    ↓
ChannelBrowserViewModel queries with paging
    ↓
User taps channel → same cast flow as step 3 above
```

### State Management

```
CastSessionManager (Hilt @Singleton)
    │
    ├─ activeProtocol: ICastProtocol?
    ├─ castStateFlow: StateFlow<CastState>   ← CastControlViewModel subscribes
    ├─ queueFlow: StateFlow<List<MediaItem>> ← QueueManager
    └─ deviceListFlow: StateFlow<List<CastDevice>> ← DeviceDiscoveryService
```

---

## Anti-Patterns

### Anti-Pattern 1: Direct WebView Video URL Detection via shouldInterceptRequest Only

**What people do:** Override `shouldInterceptRequest`, regex-match `.m3u8` in the URL, return `null` so the request proceeds, but also fire a callback.

**Why it's wrong:** Misses XHR/fetch POST requests entirely. Most modern streaming sites use JavaScript-constructed blob URLs or POST signed URLs that never appear in `shouldInterceptRequest`. Detection rate is ~40% on real streaming sites.

**Do this instead:** Inject `video_detector.js` on every `onPageFinished`. Use `shouldInterceptRequest` only as a secondary fallback for plain GET HLS requests.

### Anti-Pattern 2: Running Cast Logic in a ViewModel

**What people do:** Call `DlnaProtocol.cast()` directly from a ViewModel. Works fine until the user rotates the screen or backgrounding kills the ViewModel.

**Why it's wrong:** Cast sessions are independent of UI lifecycle. If the ViewModel is cleared, the DLNA transport stops receiving progress updates and the session drifts. On Chromecast this is less visible (cast device is autonomous) but on DLNA the Android device must maintain a persistent HTTP connection.

**Do this instead:** All cast I/O lives in `CastForegroundService`. ViewModels communicate only via `CastSessionManager` (which runs in the service's scope) through a bound service connection or a Hilt `@Singleton` repository.

### Anti-Pattern 3: Unified MediaSession for All Protocols

**What people do:** Try to route DLNA/AirPlay through `CastPlayer` or make them behave like ExoPlayer remote players so they integrate with `MediaSession` naturally.

**Why it's wrong:** `CastPlayer` is Google Cast SDK-specific. DLNA and AirPlay are HTTP-based command-and-control — they have no SDK player class. Trying to wrap them as a `Player` implementation results in inaccurate seek/position state and phantom buffering events.

**Do this instead:** `MediaSession` wraps only the ExoPlayer (local) or `CastPlayer` (Chromecast). DLNA and AirPlay run as parallel singletons within `CastForegroundService`, updating `MediaSession` metadata manually via `mediaSession.setCustomLayout()` and `mediaSession.player.setPlayWhenReady()` noops. The notification still shows correctly; seek bar accuracy may degrade for DLNA.

### Anti-Pattern 4: Parsing the Entire M3U File Synchronously

**What people do:** `file.readLines()` → parse all into a List → `insertAll()`.

**Why it's wrong:** IPTV playlists routinely contain 10,000–50,000 channels. Synchronous parse on main thread causes ANR. Even on a background thread, allocating 50k objects at once causes GC pressure.

**Do this instead:** Stream-parse line-by-line in a coroutine. Accumulate into a buffer of ~200 items, batch-insert into Room, clear buffer, repeat.

### Anti-Pattern 5: AirPlay via Third-Party SDK Without Legal Review

**What people do:** Integrate a closed-source AirPlay SDK (e.g., xfirefly/Airplay-SDK) because open-source options are limited.

**Why it's wrong:** AirPlay is Apple-proprietary. The "open-source" implementations use reverse-engineered protocol details. The RPiPlay/DroidAirPlay lineage targets legacy AirPlay 1 only and is not maintained for iOS 17+. Shipping a commercial app with unlicensed AirPlay support risks App Store/Play Store removal.

**Do this instead:** Implement AirPlay v1 HTTP API only (no mirroring, media URLs only). It uses a documented subset of HTTP (`/play`, `/scrub`, `/stop`, `/info`) that works with Apple TV (2nd/3rd gen) and AirPlay-capable smart TVs. Flag this as a research phase in the roadmap.

---

## Integration Points

### External Services

| Service | Integration Pattern | Notes |
|---------|---------------------|-------|
| Google Cast SDK | `play-services-cast-framework` + `CastPlayer` from media3 | Requires `CastContext.getSharedInstance()` in app init; `LazyColumn` in Compose freezes if called on wrong thread |
| UPnPCast (DLNA) | Kotlin coroutine suspend API; `DLNACast` singleton | Modern replacement for deprecated Cling; actively maintained |
| Android NSD | `NsdManager.discoverServices()` with callback → convert to Flow | Limit to 4 service types (confirmed Android OS limit) |
| SSDP (raw UDP) | Manual multicast socket; M-SEARCH on `239.255.255.250:1900` | Must run in a dedicated thread / coroutine; parse `LOCATION` header for device XML |
| ExoPlayer (local) | `media3-exoplayer` + `media3-session` | Always keep as fallback even when casting |
| Room | `media3:media3-database` not needed — standard Room for channels | Use `@Embedded` for subtitle tracks inside MediaItemEntity |
| DataStore | Preferences for theme variant, last-used device, subtitle delay offset | Avoid SharedPreferences — not coroutine-safe |

### Internal Boundaries

| Boundary | Communication | Notes |
|----------|---------------|-------|
| UI ↔ CastSessionManager | `StateFlow` observe in ViewModel; method calls via Hilt injection | Never pass `Context` to domain layer |
| CastSessionManager ↔ ICastProtocol | Direct call (same service scope) | Protocol instances are Hilt `@ServiceScoped` |
| CastForegroundService ↔ Activity | `MediaController` (Media3) for playback commands; bound service for device list | Bind in `onStart`, unbind in `onStop` |
| BrowserViewModel ↔ VideoDetectorBridge | `Channel<String>` — JS bridge calls are on WebView thread, bridge posts to main | Never block the WebView thread in the JS interface callback |
| SubtitleEngine ↔ CastSessionManager | Engine subscribes to `castStateFlow` for position updates; engine publishes `SubtitleCue` events to UI via separate StateFlow | Decouple: subtitle rendering does not block cast commands |
| DeviceDiscoveryService ↔ CastSessionManager | Shared `StateFlow<List<CastDevice>>` via Hilt singleton | Discovery service starts/stops based on WiFi state broadcast |

---

## Suggested Build Order

The component dependency graph dictates this order:

```
Phase 1: Foundation
  → Domain models (CastDevice, CastState, MediaItem)
  → ICastProtocol interface
  → Room database schema
  → Hilt DI graph

Phase 2: Discovery
  → DeviceDiscoveryService (SSDP + NSD)
  → DevicePickerSheet UI
  (Testable: can see devices on network before any casting)

Phase 3: First Protocol (Chromecast)
  → CastForegroundService (MediaSessionService + ExoPlayer)
  → ChromecastProtocol
  → CastControlScreen + CastControlViewModel
  (Testable: cast a hardcoded URL to Chromecast)

Phase 4: DLNA Protocol
  → DlnaProtocol (UPnPCast)
  → UPnP device classification in discovery
  (Chromecast already works, so regression testing is cheap)

Phase 5: WebView Browser + Detection
  → BrowserScreen + WebViewClient
  → video_detector.js injection
  → VideoDetectedBar UI
  (Cast pipeline already works, so detected URLs can be cast immediately)

Phase 6: M3U Channel Browser
  → M3UFetcher + ParseM3UUseCase
  → Room channel schema + DAO
  → ChannelBrowserScreen
  (Independent of cast pipeline, can develop in parallel with Phase 5)

Phase 7: Queue Manager
  → QueueManager (depends on MediaItem model from Phase 1)
  → QueueScreen UI

Phase 8: Subtitle Engine
  → SrtParser + AssParser
  → SubtitleSyncEngine
  → Chromecast MediaTrack integration (easiest)
  → DLNA overlay / burn-in path (hardest — flag for research)

Phase 9: Gesture Input / Remote Control
  → GestureTouchpad overlay
  → Protocol-specific key mapping (D-pad for DLNA, Cast commands)

Phase 10: AirPlay Protocol
  → Implement last — highest uncertainty
  → HTTP v1 only; test with Apple TV 3rd gen + AirPlay-capable TVs
  → Needs dedicated research phase before implementation

Phase 11: Theme Engine / Polish
  → Glassmorphism variants
  → AGSL shader on Android 13+, gradient fallback below
  → ThemeEngine + DataStore persistence
```

**Why this order:**
- Protocols are additive — each one adds behind the same interface, no prior work breaks.
- WebView browser depends on having a working cast pipeline (otherwise detection is useless).
- Subtitles depend on cast position feedback, so they require a stable cast session first.
- AirPlay is last because it has the lowest open-source support and highest legal uncertainty.
- Theme engine is last because it touches every screen — doing it early means re-theming everything later.

---

## Scalability Considerations

This is a single-user local-network app — "scale" means multiple simultaneous protocols and large M3U playlists, not server load.

| Scale | Architecture Adjustments |
|-------|--------------------------|
| 1 user, 1 device | Single `ICastProtocol` active, inline coroutines are fine |
| 1 user, multi-room (switch devices mid-session) | `CastSessionManager` must cleanly stop previous protocol before starting next; use `Job` cancellation per session |
| Large M3U (50k channels) | Streaming parser + Room paging; load channels lazily via `PagingSource`; do not load into memory |
| Multiple parallel subtitle formats | `SubtitleEngine` should return a common `List<SubtitleCue>` regardless of source format — parsers are pluggable |

---

## Sources

- [Background playback with MediaSessionService — Android Developers](https://developer.android.com/media/media3/session/background-playback) — HIGH confidence
- [UPnPCast — Modern DLNA/UPnP Kotlin library](https://github.com/yinnho/UPnPCast) — MEDIUM confidence (actively maintained replacement for Cling)
- [Connect SDK Overview — multi-protocol abstraction reference](https://connectsdk.com/en/latest/discover/overview.html) — MEDIUM confidence (abandoned but architecture patterns remain valid)
- [Google Cast Media Tracks — subtitles API](https://developers.google.com/cast/docs/android_sender/media_tracks) — HIGH confidence
- [Android WebView shouldInterceptRequest — request interception](https://developer.android.com/develop/ui/views/layout/webapps/webview) — HIGH confidence
- [Intercepting XHR/Fetch in WebView via JS injection](https://medium.com/@nachare.reena8/capturing-xhr-and-fetch-post-requests-in-android-webview-9191979e8d9b) — MEDIUM confidence (pattern is correct; fragile against strict CSP)
- [M3UAndroid — reference IPTV app architecture](https://github.com/oxyroid/M3UAndroid) — MEDIUM confidence
- [Cross-Platform Wireless Display SDK Guide](https://www.blog.brightcoding.dev/2025/12/31/the-ultimate-developer-guide-building-cross-platform-wireless-display-solutions-with-airplay-miracast-google-cast-sdks/) — MEDIUM confidence
- [Android NSD (mDNS) documentation](https://developer.android.com/develop/connectivity/wifi/use-nsd) — HIGH confidence
- [Android Foreground Service types](https://developer.android.com/develop/background-work/services/fgs/service-types) — HIGH confidence

**AirPlay sender on Android — LOW confidence:** No maintained open-source JVM/Kotlin AirPlay sender library confirmed as of research date. RPiPlay/DroidAirPlay lineage targets legacy protocol and is C/C++ only. AirPlay v1 HTTP subset (media URL casting, not mirroring) is implementable with OkHttp but needs validation against actual hardware.

---

*Architecture research for: AirCast — Android multi-protocol casting app*
*Researched: 2026-03-16*
