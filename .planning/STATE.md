---
gsd_state_version: 1.0
milestone: v1.0
milestone_name: Phases
status: planning
stopped_at: Completed 18-04-PLAN.md
last_updated: "2026-03-17T05:30:26.244Z"
last_activity: 2026-03-17 — v2.0 roadmap created (phases 9-13)
progress:
  total_phases: 18
  completed_phases: 17
  total_plans: 50
  completed_plans: 49
  percent: 0
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-03-17)

**Core value:** User finds any video or audio on the internet and casts it to their TV in under 3 taps — with the smoothest, most premium-feeling casting experience on Android.
**Current focus:** v2.0 — Stability & Casting Pipeline (Phases 9-13)

## Current Position

Phase: 9 — Bug Fixes (not started)
Plan: —
Status: Roadmap defined, ready to plan Phase 9
Last activity: 2026-03-17 — v2.0 roadmap created (phases 9-13)

Progress: [░░░░░░░░░░] 0% (v2.0)

## v1.0 Completed (Phases 1-8)

All 8 phases shipped. Foundation, discovery, Chromecast, DLNA, browser, subtitles, queue, IPTV/local media, gesture remote + ambient Now Playing.

## Performance Metrics

**Velocity (v1.0):**
- Total plans completed: 26
- Average duration: ~10-15 min/plan
- Total execution time: ~50-90 min (estimated across all phases)

**By Phase (v1.0):**

| Phase | Plans | Status |
|-------|-------|--------|
| 01-foundation | 3/3 | COMPLETE |
| 02-device-discovery | 5/5 | COMPLETE |
| 03-chromecast-foreground-service | 3/3 | COMPLETE |
| 04-dlna-protocol | 1/1 | COMPLETE |
| 05-browser-video-detection | 3/3 | COMPLETE |
| 06-subtitles-queue | 5/5 | COMPLETE |
| 07-m3u-iptv-local-media | 3/3 | COMPLETE |
| 08-gesture-remote-polish | 3/3 | COMPLETE |

*v2.0 velocity metrics will populate as plans complete*
| Phase 09-bug-fixes P01 | 1 | 1 tasks | 1 files |
| Phase 09-bug-fixes P02 | 2 | 2 tasks | 4 files |
| Phase 10-session-resilience P01 | 2 | 2 tasks | 4 files |
| Phase 11-proxy-server P01 | 3 | 2 tasks | 2 files |
| Phase 11-proxy-server P02 | 3 | 2 tasks | 2 files |
| Phase 12-enhanced-video-detection P01 | 145 | 2 tasks | 3 files |
| Phase 13-local-playback P01 | 2 | 2 tasks | 4 files |
| Phase 13-local-playback P02 | 4 | 2 tasks | 4 files |
| Phase 14-download-engine P01 | 1 | 2 tasks | 5 files |
| Phase 14-download-engine P02 | 3 | 2 tasks | 5 files |
| Phase 14-download-engine P03 | 3 | 2 tasks | 5 files |
| Phase 15-hls-dash-downloads P01 | 8 | 2 tasks | 1 files |
| Phase 15-hls-dash-downloads P02 | 8 | 2 tasks | 1 files |
| Phase 15-hls-dash-downloads P03 | 4 | 2 tasks | 5 files |
| Phase 16 P01 | 6 | 2 tasks | 3 files |
| Phase 16-smart-ad-blocker P02 | 8 | 2 tasks | 2 files |
| Phase 16-smart-ad-blocker P03 | 2 | 2 tasks | 3 files |
| Phase 17-per-site-settings P01 | 2 | 2 tasks | 5 files |
| Phase 17-per-site-settings P03 | 3 | 2 tasks | 4 files |
| Phase 17-per-site-settings P02 | 255 | 2 tasks | 4 files |
| Phase 18-connectsdk-migration P01 | 9m 6s | 3 tasks | 6 files |
| Phase 18-connectsdk-migration P02 | 5 min | 2 tasks | 2 files |
| Phase 18-connectsdk-migration P03 | 10m 40s | 2 tasks | 9 files |
| Phase 18-connectsdk-migration P04 | 2min | 1 tasks | 1 files |

## Accumulated Context

### Decisions

Decisions are logged in PROJECT.md Key Decisions table.
Recent decisions affecting current work:

- [Roadmap]: AirPlay deferred to v2 — legal risk HIGH, no confirmed JVM sender library, does not delay v1
- [Roadmap]: Samsung TVs 2019+ targeted via Chromecast only — DLNA documented as pre-2019 in compatibility matrix
- [Roadmap]: Custom Cast receiver WebApp built in Phase 6 — required for subtitle style/position control on TV
- [Roadmap]: Chromecast before DLNA — better SDK, proves ICastProtocol abstraction before adding second protocol
- [Roadmap]: DLNA multicast retry (500ms/2s/5s) + manual IP fallback mandatory in Phase 2 — not optional

- [v2.0 Roadmap]: NanoHTTPD chosen for proxy server (Phase 11) — already in project (SubtitleFileServer), single-file embeddable, lighter than Jetty
- [v2.0 Roadmap]: Phase 9 bug fixes ship before any v2 infrastructure — stabilize existing pipeline before adding proxy/detection layers
- [v2.0 Roadmap]: DETECT-04 depends on Phase 11 proxy being live — detection pipeline routes through proxy, so proxy must exist first
- [v2.0 Roadmap]: Phase 13 local playback is independent of proxy/detection — ships last per WVC analysis priority ranking, not because of technical dependency

- [01-01]: Kotlin upgraded to 2.2.21 (from 2.0.21) — billing-ktx 8.3.0 + play-services-ads 25.0.0 + okhttp 5.0.0 use Kotlin 2.2 metadata, incompatible with 2.0.x KSP
- [01-01]: KSP upgraded to 2.2.21-2.0.5 — must match Kotlin version exactly
- [01-01]: Compose BOM 2024.12.01 (not 2025.12.00) — 2025 BOM pulls lifecycle 2.9.x requiring AGP 8.9.1+ and compileSdk 36
- [01-01]: Navigation 2.8.9 (not 2.9.7) — 2.9.x pulls navigationevent 1.0.1 requiring AGP 8.9.1+
- [01-01]: Haze 1.5.4 (not 1.7.2) — 1.7.x uses JetBrains Compose 1.10.0 → activity 1.12.x → AGP 8.9.1+
- [01-01]: media3-bom does not exist — use individual media3 libs with version.ref
- [01-01]: material-icons-extended required — cast, Tv, QueueMusic etc are not in default Icons.Default

- [01-02]: Box+Alignment.BottomCenter for nav bar instead of Scaffold bottomBar — Scaffold clips NavHost, Haze can't see below the bar
- [01-02]: HazeEffectScope.tints requires List<HazeTint>, not List<Color> — wrap each Color in HazeTint(color)
- [01-02]: MaterialTheme.colorScheme in Modifier lambda fix — capture colors as vals in composable scope before modifier chain

- [01-03]: BillingClient v8 queryProductDetailsAsync callback changed — use billing-ktx suspend extension queryProductDetails() instead (returns ProductDetailsResult with productDetailsList)
- [01-03]: BrowserScreen accepts tier as parameter (not injecting SettingsViewModel) — avoids cross-ViewModel coupling
- [01-03]: java.util.Properties() in .kts must be at file top-level with import — not inside android {} block
- [01-03]: GOOGLE_WEB_CLIENT_ID left as PLACEHOLDER_NOT_SET — user sets in local.properties after Google Cloud Console setup

- [02-01]: UPnPCast 1.1.2 from Maven Central — no settings.gradle.kts change needed (mavenCentral already present)
- [02-01]: selectedDeviceName stored alongside id+address in DataStore so Phase 3 cast bar can display device name without re-scanning

- [02-03]: WifiManager kept as lazy context.getSystemService inside repository — not provided as @Singleton in AppModule to avoid holding stale WiFi state
- [02-03]: pruneStaleDevices() called by ViewModel, not internal repository timer — keeps repository stateless about timing, ViewModel controls frequency

- [02-04]: GlassCard only exposes modifier+content — DeviceCard uses Card + hazeEffect modifier inline for onClick/border support (identical visual result)
- [02-04]: DLNACast.init(this) placed first in AirCastApp.onCreate() before AdMob/BillingClient

- [03-01]: CastRepository.castAvailable determined at Hilt injection time — one DynamiteModule lookup, never repeated
- [03-01]: RuntimeException cause chain inspection for GMS guard — catches DynamiteModule + ModuleUnavailableException, re-throws all others
- [03-01]: Phase 3 stops playback on cast session disconnect rather than falling through to local ExoPlayer
- [03-01]: ICastProtocol interface established — Phase 4 DLNA implements same interface (play/pause/resume/seekTo/stop/isAvailable/isSessionActive)

- [03-02]: MediaRouteButton Compose API is androidx.media3.cast.MediaRouteButton (top-level Kt fun) — NOT in ui.compose subpackage; verified from media3-cast-1.9.2.aar class listing
- [03-02]: CastModule.provideCastRepository() removed — was a self-referential @Provides causing Dagger DependencyCycle; CastRepository is @Singleton @Inject constructor and auto-provided
- [03-02]: ViewModel-Protocol split pattern — CastViewModel owns MediaController lifecycle; ChromecastProtocol owns Player operations; ViewModel wires them via setPlayer()

- [03-03]: navController passed as nullable parameter to BrowserScreen (default null) — preview-safe, avoids mandatory parameter changes
- [03-03]: CastControlScreen seek bar uses local mutableFloatStateOf synced via LaunchedEffect — decouples drag from remote positionMs to prevent thumb jitter
- [03-03]: Stop button calls stop() then popBackStack() inline — UI state cleared before screen animates out

- [04-01]: DLNACast.getState() is synchronous (not suspend) — called directly in polling loop; plan described it as suspend but bytecode confirms it returns DLNACast.State directly
- [04-01]: DLNACast.Device is a nested class (DLNACast.Device) not top-level com.yinnho.upnpcast.Device — deviceCache and getDeviceByIp typed as DLNACast.Device
- [04-01]: DlnaProtocol uses internal CoroutineScope(SupervisorJob + Dispatchers.IO) — @Singleton protocol outlives individual ViewModels; not viewModelScope
- [04-01]: activeProtocol() dispatch pattern — CastViewModel routes pause/resume/seekTo/stop to whichever protocol has isSessionActive == true
- [Phase 09-bug-fixes]: 09-01: URL bar focus no longer calls onUrlTextChanged("") — preserves user text while editing; unfocus explicitly re-syncs urlText to uiState.currentUrl
- [Phase 09-02]: DLNACast.PlaybackState.STOPPED/ERROR ends DLNA session proactively in startProgressPolling() — prevents stale session after natural video end
- [Phase 09-02]: Buffering indicator: Box(contentAlignment=Center) wraps CircularProgressIndicator + Icon — icon shrinks to 24dp while spinner at 36dp; controls stay enabled during buffering
- [Phase 10-01]: setEnableReconnectionService(true) added to CastOptions.Builder — single SDK call enabling Cast framework built-in reconnection for WiFi blips and process death
- [Phase 10-01]: isSuspended StateFlow: set true on onSessionSuspended, NOT clearing isConnected — session preserved so CastViewModel shows 'Reconnecting...' not 'Connection failed'
- [Phase 10-01]: DLNA retry is consecutive-only: retryCount resets on each successful poll so intermittent blips don't accumulate; STOPPED/ERROR still end immediately (intentional states)
- [Phase 11-proxy-server]: MediaProxyServer.getCachedHeaders merges BrowserWebViewClient cache at register() time — headers captured when URL was first seen by WebView
- [Phase 11-proxy-server]: isProxyUrl() checks listeningPort > 0 before URL comparison — prevents false positives before server starts
- [Phase 11-proxy-server]: HLS manifest buffered entirely in serve() — manifests <100KB, safe to buffer; segments continue to stream through
- [Phase 11-proxy-server]: proxyUrl() single entry point in CastViewModel — all cast protocols receive only proxy URLs, double-proxy guard via isProxyUrl()
- [Phase 11-proxy-server]: DLNA HTTPS warning removed — proxy URL is always http://, limitation transparently solved by proxy
- [Phase 12]: MSE disabled via undefined (not null) — typeof returns 'undefined' which passes both === undefined and \!window.MediaSource site checks; application/octet-stream treated as video only when URL extension is not a known non-video file
- [Phase 13-local-playback]: System bar hiding uses legacy SYSTEM_UI_FLAG_ flags — compatible with minSdk 24 without API version guards
- [Phase 13-local-playback]: Seek bar decoupled from position polling via isDragging flag — prevents thumb jitter during drag
- [Phase 13-local-playback]: AirPlay/DLNA seekTo after handoff uses delay(2000)+seekTo pattern — both have ICastProtocol.seekTo available
- [Phase 13-local-playback]: stopForLocalPlayback() reads _uiState.value.positionMs as fallback for non-Chromecast sessions — DLNA/AirPlay update positionMs via position tick
- [Phase 14-download-engine]: AutoMigration(3->4) used with no MigrationSpec — additive-only schema change, Room handles automatically
- [Phase 14-download-engine]: SegmentEntity.CASCADE on downloadId — deleting a download automatically removes all its segments
- [Phase 14-download-engine]: Call.await() extension defined inline in HttpDownloadTask — no okhttp3-coroutines dependency needed
- [Phase 14-download-engine]: DownloadService reads dao.getAllDownloads() Flow directly (not repository) for notification — decouples notification lifecycle from job tracking
- [Phase 14-download-engine]: pause() resets DOWNLOADING segments to PENDING so resume recalculates Range start from persisted downloadedBytes
- [Phase 14-download-engine]: Download dialog state hoisted to VideoPickerSheet scope — AlertDialog must be at root level to overlay ModalBottomSheet
- [Phase 14-download-engine]: DownloadsScreen self-injects DownloadViewModel via hiltViewModel() — no prop drilling from LibraryScreen
- [Phase 15-hls-dash-downloads]: NoPadding for AES-128-CBC — RFC 8216 §5.2 mandates encoder pads to block boundary; PKCS7 unpadding would corrupt last block
- [Phase 15-hls-dash-downloads]: Key cache scoped to execute() call — same AES key URI reused across all segments in typical HLS stream, avoids N HTTP round-trips
- [Phase 15-hls-dash-downloads]: Resume via .tmp file existence check (not DB segment tracking) — HLS segments are whole atomic files, partial-byte resume not applicable
- [Phase 15-hls-dash-downloads]: parseMpd() takes OkHttpClient as explicit parameter — avoids singleton holder, caller (DownloadRepository) already owns the client
- [Phase 15-hls-dash-downloads]: awaitDash() private extension named to avoid conflict with HttpDownloadTask's await() in same package
- [Phase 15-hls-dash-downloads]: parseMpd() auto-called in startStreamDownload() with null representation — caller doesn't pre-parse MPD before enqueueStream()
- [Phase 15-hls-dash-downloads]: Placeholder SegmentEntity (index=0) inserted for stream downloads — satisfies DB FK constraint without byte-range splitting
- [Phase 15-hls-dash-downloads]: errorMessage field reused as segment progress carrier ('segment N/total') — avoids schema migration
- [Phase 16]: AdBlockEngine uses object singleton with volatile+synchronized double-checked init — no Hilt, safe for background WebView threads
- [Phase 16-smart-ad-blocker]: currentPageHost field on BrowserWebViewClient (not pageHostProvider lambda) — eliminates stale Compose state capture on shouldInterceptRequest background thread
- [Phase 16-smart-ad-blocker]: adBlockEnabled hardcoded true in CastWebView call — Plan 03 will wire it to uiState toggle
- [Phase 16-smart-ad-blocker]: Per-site toggle stores domains as pipe-separated string in DataStore (consistent with subtitle domain offsets pattern)
- [Phase 16-smart-ad-blocker]: Shield icon uses Icons.Filled.Security — primary tint vs 40% alpha onSurface, no custom drawables needed
- [Phase 17-per-site-settings]: AutoMigration(4->5) without MigrationSpec — adding new table is additive-only, Room handles automatically
- [Phase 17-per-site-settings]: Per-site domain key is bare domain (no scheme, no www) — consistent lookup key pattern
- [Phase 17-per-site-settings]: CookieManager.getCookie() called on IO thread directly — thread-safe for reads on API 21+, no main-thread dispatch needed
- [Phase 17-per-site-settings]: onDownloadTapped callback (not suspend) — loadPerSiteDefault() launches its own coroutine in ViewModel; StateFlow updates before dialog renders on next recomposition
- [Phase 17-per-site-settings]: originalUserAgent captured lazily on first onPageStarted — avoids passing Context to BrowserWebViewClient constructor
- [Phase 17-per-site-settings]: webViewClientRef captured via onWebViewClientCreated callback — exposes anonymous BrowserWebViewClient subclass without changing CastWebView factory signature
- [Phase 17-per-site-settings]: LaunchedEffect(currentCustomUserAgent) syncs UA to webViewClientRef with @Volatile var for cross-thread visibility
- [Phase 18-connectsdk-migration]: ConnectSDK v2.0.0 (official repo) used — niceprogramming fork doesn't exist on JitPack; v1.4.4 incompatible (uses com.android.support); v2.0.0 uses AndroidX
- [Phase 18-connectsdk-migration]: MultiCastManager.protocolFor() new enum branches fall back to dlnaProtocol — full implementations in Plans 18-02..18-06
- [Phase 18-connectsdk-migration]: ConnectableDevice typed getters (getMediaPlayer/getMediaControl/getVolumeControl) used instead of getCapability(Class) — v2.0.0 AAR has no such generic method
- [Phase 18-connectsdk-migration]: MediaInfo.Builder uses setTitle+setDescription only — setImages() not in v2.0.0 builder API
- [Phase 18-connectsdk-migration]: SsdpDiscoverySource deleted alongside DlnaProtocol — imported DLNACast which no longer compiles after UPnPCast removal; ConnectSDKDiscoverySource is its full replacement
- [Phase 18-connectsdk-migration]: awaitCancellation() replaces while(isActive) loop in DeviceDiscoveryRepository.startScan() — structured concurrency; child jobs cancelled when parent cancelled
- [Phase 18-connectsdk-migration]: PlaybackPositionTracker DLNA branch replaced with connectSdkProtocol stub positionMs=0 — MediaControl.getPosition() is async callback-based; deferred to future plan
- [Phase 18-connectsdk-migration]: ProtocolBadge uses hardcoded brand hex colors for Roku/Fire TV/WebOS/Samsung and theme colors for Cast/DLNA/AirPlay

### CRITICAL AGP Compatibility Ceiling (01-01)
**DO NOT upgrade** these until AGP is upgraded to 8.9.1+:
- Compose BOM: stays at 2024.12.01 (maps Compose 1.7.x, Material3 1.3.1)
- Navigation Compose: stays at 2.8.x
- Haze: stays at 1.5.4

- [05-01]: webViewRef stored as outer var in Composable scope — NOT in ViewModel (memory leak). Passed to button onClick via closure.
- [05-01]: DisposableEffect(Unit) destroys WebView on composable dispose
- [05-01]: doUpdateVisitedHistory used alongside onPageFinished to catch SPA pushState navigations
- [05-01]: URL bar uses TextFieldValue; syncs from uiState.currentUrl only when unfocused — prevents clobbering user input mid-edit
- [05-01]: webkit = 1.12.1 added to libs.versions.toml; resolves on Maven Central without settings.gradle.kts changes

- [05-02]: BrowserWebViewClient made open class — fallback evaluateJavascript branch needs to subclass it
- [05-02]: onLoadingFinished added as 4th param to BrowserWebViewClient — prevents isLoading stuck true (onPageStarted sets true, nothing cleared it without this)
- [05-02]: shouldInterceptRequest always returns null — returning non-null for video breaks playback
- [05-02]: addDocumentStartJavaScript path and addWebMessageListener path are primary; both have fallbacks for old WebView APK versions

- [05-03]: No setAspectRatio in PiP params — browser content has no fixed ratio; absence avoids IllegalArgumentException, Android falls back to window aspect ratio
- [05-03]: castViewModel in Activity uses same Hilt Activity ViewModel store as BrowserScreen hiltViewModel() — isSessionActive consistent between them
- [05-03]: DefaultLifecycleObserver onStart re-applies PiP params on Activity resume for correctness when session changes while backgrounded

- [06-01]: receiver/ is a standalone git repo (aircast-receiver) for GitHub Pages — not a submodule in main repo; receiver.html tracked only in aircast-receiver
- [06-01]: CAST_APP_ID defaults to CC1AD845 via localProps.getProperty fallback — app compiles and runs before Cast Developer Console registration
- [06-01]: SubtitleChannel uses @Serializable data classes + Json.encodeToString for type-safe custom channel messages
- [06-01]: Checkpoint (Cast Developer Console $5 registration) skipped per instructions — CC1AD845 fallback in use

- [06-02]: TestScope.currentTime unavailable in kotlinx-coroutines-test 1.9.0 runTest lambda — use mutable posMs var in closure instead
- [06-02]: SubtitleSyncEngine.start() coroutine scope is caller-owned — ViewModel/Manager must call stop() on dispose
- [06-02]: ASS parser textIndex dynamic detection from Format: line — not hardcoded to index 9

- [06-03]: HorizontalDivider used (not deprecated Divider) — matches codebase convention from SettingsScreen
- [06-03]: SubtitlePanel placed outside GlassSurface Column — ModalBottomSheet must be at composable root level to overlay correctly
- [06-03]: SubtitleViewModel.onCleared() stops both sync engine and NanoHTTPD server (both have independent lifecycles)

- [06-04]: QueueManager.onAdvance callback pattern avoids Hilt circular dependency between QueueManager and CastViewModel
- [06-04]: QueueManager has own SupervisorJob scope — not tied to CastViewModel lifetime; survives ViewModel recreation
- [06-04]: QueueManager.attach() called in MediaController future callback — ensures Player is non-null when listener registers
- [06-04]: Queue is in-memory StateFlow only — no Room persistence; clears on app restart (intentional)

- [06-05]: SleepTimerManager uses pure coroutine delay-ticks (not System.currentTimeMillis) so advanceTimeBy works in unit tests
- [06-05]: HistoryDaoTest in androidTest/ — Room.inMemoryDatabaseBuilder needs ApplicationProvider (Android runtime only)
- [06-05]: historyFlow exposed from CastViewModel directly (not a separate LibraryViewModel) to avoid cross-ViewModel coupling

- [07-01]: XmltvParser uses SAXParserFactory (javax.xml) not XmlPullParserFactory — XmlPullParserFactory.newInstance() is Android-mocked (throws in JVM unit tests); SAXParserFactory is JDK-native, works on JVM and Android with no new dependency
- [07-01]: IptvRepository.loadPlaylist() uses single OkHttp pass with inline EXTINF parsing — avoids double-fetch; reads #EXTM3U header and EXTINF blocks in one lineSequence pass
- [07-01]: M3UParser is a pure object (no Android deps) with Sequence return — IptvRepository handles playlistId assignment and 500-record batch inserts
- [07-03]: LocalMediaViewModel does NOT inject CastViewModel — cross-ViewModel Hilt dep avoided via pendingCast SharedFlow + onCastUrl lambda at composable level

- [07-02]: IptvViewModel.getEpg() returns Flow per channelId — lightweight; EpgProgramDao injected directly into ViewModel (EpgProgramDao already provided in AppModule)
- [07-02]: clearPlaylistSelection() added to IptvViewModel — selectPlaylist(Long) cannot null the StateFlow; dedicated method needed for back navigation in IptvScreen
- [07-02]: Local Files tab uses LocalMediaScreen directly (not placeholder stub) — 07-03 was already complete when 07-02 executed
- [07-03]: AppModule.kt unchanged — LocalMediaServer/Repository use @Inject constructor @Singleton (Hilt auto-provides, same as SubtitleFileServer)
- [07-03]: LibraryScreen Local Files tab wiring deferred to 07-02 — Plan 07-02 creates the 3-tab LibraryScreen and wires LocalMediaScreen at tab index 2

- [08-01]: DLNACast.setVolume(Int) is a suspend function (confirmed via JAR bytecode) — wrapped in scope.launch in DlnaProtocol
- [08-01]: ChromecastProtocol.getVolume() falls back to cached volumeLevel when deviceInfo range is 0 — avoids null propagation
- [08-01]: Volume sync for DLNA done in CastViewModel position tick, not DlnaProtocol callback — keeps protocol layer decoupled from ViewModel

- [08-02]: GestureTouchpad uses 3 separate pointerInput blocks — stacking suspending detectors in one block causes all but the first to never execute
- [08-02]: GestureTouchpad is lambda-only (no ViewModel reference) — CastControlScreen (Plan 03) wires lambdas to ViewModel calls; keeps composable reusable and preview-safe
- [08-02]: onSeekDelta fires fixed ±60f value (threshold itself) not raw pixels — each call maps cleanly to ±10_000ms at the call site without floating-point scaling
- [08-02]: RemoteRoute is data object (not object) — @Serializable data objects follow type-safe nav destination convention

- [08-03]: Screen-local HazeState for in-screen artwork blur — LocalHazeState is global nav bar source; using it for artwork would blur wrong content
- [08-03]: allowHardware(false) removed from Coil 3 — not available in ImageRequest.Builder; Palette extraction wrapped in try-catch for graceful degradation
- [08-03]: coil3.BitmapImage is top-level (not coil3.decode.BitmapImage) — no BitmapImage in decode package in Coil 3.1.0
- [08-03]: animateColorAsState is in androidx.compose.animation (not .core) — correct import package
- [08-03]: Palette.generate callback type must be explicitly annotated { palette: Palette? -> } to avoid Kotlin inference failure on Java interop nullable return

### Pending Todos

- User action needed: Set `GOOGLE_WEB_CLIENT_ID` in `local.properties` after Google Cloud Console setup (sign-in button shows Snackbar error with placeholder, everything else compiles and runs)
- User action needed: Play Console setup for billing sandbox (BillingClient connects without it, tier shows FREE correctly, only purchase flow needs it)
- User action needed: Cast Developer Console registration (cast.google.com/u/0/publish/, $5 one-time fee) → set `CAST_APP_ID=YOUR_ID` in `local.properties` to use custom receiver; until then CC1AD845 default receiver is used (no subtitle overlay on TV)
- User action needed: OpenSubtitles API key — create free account at opensubtitles.com → Settings → API Consumer → set `OPENSUBTITLES_API_KEY=your_key` in `local.properties`; without key subtitle search is disabled (local file loading still works)
- Device testing needed: Full v1.0 regression test before v2.0 work begins (cast a video, subtitle overlay, queue auto-advance, gesture remote, ambient Now Playing)

### Blockers/Concerns

- [Phase 5 flag]: JS injection failure modes are site-specific — needs 20-site test corpus validation before Phase 5 sign-off
- [Phase 6 flag]: DLNA subtitle burn-in has no confirmed Android pattern — may ship as "phone-side only" for v1 if infeasible
- [Phase 3 flag]: Test CastContext init on AOSP/GMS-less device before release (Amazon Fire, Chinese phones)
- [Phase 11 flag]: NanoHTTPD proxy must handle concurrent requests (multiple HLS segment fetches in flight simultaneously) — thread safety is critical

## Session Continuity

Last session: 2026-03-17T05:30:26.241Z
Stopped at: Completed 18-04-PLAN.md
Resume file: None
Next: Run `/gsd:plan-phase 9` to plan Phase 9 (Bug Fixes)
