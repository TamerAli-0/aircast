# Architecture Patterns

**Domain:** Android casting + browsing + download super-app
**Researched:** 2026-04-03
**Confidence:** HIGH (based on codebase audit + established Android patterns)

## Current Architecture Assessment

The app already follows a reasonable single-module Hilt architecture with ViewModel + Repository + DAO layers. The problem is not the pattern -- it is bloat, missing boundaries, and inconsistent data flow. The architecture does NOT need a rewrite; it needs a disciplined cleanup.

### What Works Well (Keep)

- **ICastProtocol interface** -- clean abstraction over Chromecast/DLNA/AirPlay. MultiCastManager delegates correctly.
- **Hilt DI** -- all singletons properly scoped, AppModule is clean.
- **Room DAOs** -- properly separated per entity (HistoryDao, BookmarkDao, DownloadDao, etc.)
- **PreferencesRepository** -- single source of truth for DataStore prefs with Flow-based reads.
- **MediaProxyServer** -- NanoHTTPD proxy correctly isolated as @Singleton with ConcurrentHashMap registry.

### What Needs Fixing

- **Screen files are god-objects** -- BrowserScreen.kt (751 lines), SettingsScreen.kt (730 lines), CastControlScreen.kt (570 lines) mix layout, state logic, callbacks, and inner composables.
- **CastViewModel is a god-VM** -- 556 lines, 14+ injected dependencies. Orchestrates casting, queue, subtitles, history, proxy, and UI state.
- **DownloadRepository is a god-class** -- 567 lines. Manages download queue, segment tracking, file I/O, HLS/DASH detection, and cleanup. Should be split into DownloadManager (orchestration) + DownloadEngine (I/O).
- **AppNavGraph.kt (526 lines)** -- contains inline UI (cast bar, volume sheet, bottom navigation) that belongs in separate composables.
- **Cross-cutting concerns leak** -- BrowserWebViewClient is imported by both DownloadRepository and MediaProxyServer for header capture. This is a hidden coupling.
- **Settings don't flow end-to-end** -- PreferencesRepository exposes Flows, but many features read settings once at init rather than collecting the Flow. Changes require restart.

## Recommended Architecture

**Single-module, feature-packaged, with clean layer separation.**

Multi-module (Gradle feature modules) is overkill for a 100-file app with one developer. The build time benefit only appears at 300+ files. Instead, use **package-level boundaries** enforced by convention.

### Target Package Structure

```
com.aircast/
  di/                          # Hilt modules (AppModule, CastModule, etc.)
  domain/
    model/                     # Data classes (CastDevice, DownloadEntity, etc.)
  data/
    datastore/                 # PreferencesRepository
    db/                        # Room Database, DAOs
    repository/                # SiteSettingsRepository
    discovery/                 # Device discovery sources

  # --- Feature packages (each self-contained) ---

  browser/
    BrowserScreen.kt           # Composable: URL bar + WebView container only
    BrowserToolbar.kt          # Composable: extracted toolbar with nav/share/bookmark
    BrowserViewModel.kt
    BrowserWebViewClient.kt
    VideoPickerSheet.kt
    BookmarksSheet.kt
    DevicePickerSheet.kt

  cast/
    ICastProtocol.kt
    ChromecastProtocol.kt
    ConnectSDKProtocol.kt
    AirPlayProtocol.kt
    CastRepository.kt
    CastSessionManager.kt
    MultiCastManager.kt
    PlaybackPositionTracker.kt
    CastPlaybackService.kt     # MediaSessionService
    SubtitleChannel.kt
    ui/
      CastControlScreen.kt     # Composable: now-playing controls only
      CastMediaInfo.kt         # Composable: artwork + title + progress
      CastTransportBar.kt      # Composable: play/pause/seek/volume
      RemoteScreen.kt
      GestureTouchpad.kt
      CastViewModel.kt

  download/
    DownloadManager.kt         # Orchestration: queue, concurrency, lifecycle
    DownloadEngine.kt          # I/O: segment downloading, byte-level resume
    HttpDownloadTask.kt
    HlsDownloadTask.kt
    DashDownloadTask.kt
    DownloadRepository.kt      # Room CRUD only (thin)
    DownloadService.kt         # Foreground service
    ui/
      DownloadsScreen.kt
      DownloadItemCard.kt      # Composable: extracted card with progress
      DownloadViewModel.kt

  player/
    LocalPlayerScreen.kt
    LocalPlayerViewModel.kt

  settings/
    SettingsScreen.kt           # Composable: scaffold + section list only
    BrowserSettingsSection.kt   # Composable: browser-specific toggles
    DownloadSettingsSection.kt
    PlayerSettingsSection.kt
    CastSettingsSection.kt
    AppearanceSection.kt
    SettingsViewModel.kt

  devices/
    DevicesScreen.kt
    DevicesViewModel.kt

  library/
    LibraryScreen.kt

  iptv/
    M3UParser.kt
    XmltvParser.kt
    M3UFetcher.kt
    IptvRepository.kt
    IptvViewModel.kt
    IptvScreen.kt

  smb/
    SmbRepository.kt
    SmbViewModel.kt
    SmbScreen.kt

  subtitle/
    SubtitleParser.kt
    SubtitleSyncEngine.kt
    SubtitleFileServer.kt
    OpenSubtitlesClient.kt
    TitleParser.kt
    VobSubParser.kt
    AutoSubtitleManager.kt
    SubtitleRepository.kt
    SubtitlePanel.kt
    SubtitleViewModel.kt

  proxy/
    MediaProxyServer.kt
    HeaderStore.kt              # NEW: extracted from BrowserWebViewClient

  adblock/
    AdBlockEngine.kt

  queue/
    QueueManager.kt
    QueueRepository.kt
    SleepTimerManager.kt
    QueueScreen.kt

  billing/
    BillingRepository.kt

  navigation/
    AppNavGraph.kt              # NavHost + destinations only
    Destinations.kt
    CastMiniBar.kt              # Composable: extracted from AppNavGraph
    BottomNavBar.kt             # Composable: extracted from AppNavGraph

  theme/
    AppTheme.kt
    ColorSchemes.kt
    Type.kt
    GlassComponents.kt

  util/
    TimeFormat.kt
```

### Component Boundaries

| Component | Responsibility | Communicates With | Direction |
|-----------|---------------|-------------------|-----------|
| **BrowserScreen** | URL navigation, WebView hosting, video detection display | BrowserViewModel, AdBlockEngine (via WebViewClient) | Screen -> ViewModel -> Repository |
| **BrowserViewModel** | URL state, history, bookmarks, detected videos | HistoryDao, BookmarkDao, PreferencesRepository | ViewModel -> DAO/Prefs |
| **CastViewModel** | Cast session lifecycle, playback state, queue coordination | CastSessionManager, ICastProtocol impls, MediaProxyServer, QueueManager, SubtitleManager | ViewModel -> Managers/Protocols |
| **CastSessionManager** | Chromecast session events, connection state | CastRepository (Play Services check) | Manager -> Repository |
| **ICastProtocol impls** | Protocol-specific cast commands (play/pause/seek/stop) | Cast devices (network) | Protocol -> Device |
| **MediaProxyServer** | URL proxying for cast devices, header forwarding, CORS | HeaderStore (browser headers), OkHttp (upstream fetch) | Server -> Network |
| **DownloadManager** | Download queue orchestration, concurrency limits | DownloadEngine, DownloadRepository, PreferencesRepository | Manager -> Engine/Repository |
| **DownloadEngine** | Byte-level I/O, segment management, resume logic | OkHttp, filesystem | Engine -> Network/Disk |
| **DeviceDiscoveryRepository** | NSD/SSDP/ConnectSDK device scanning | NsdDiscoverySource, ConnectSDKDiscoverySource, AirPlayDiscoverySource | Repository -> Sources |
| **PreferencesRepository** | DataStore read/write, Flow-based settings | DataStore | Repository -> DataStore |
| **AdBlockEngine** | Domain blocking, request filtering | StevenBlack hosts file (assets) | Engine -> Assets |
| **SubtitleRepository** | Subtitle search, parsing, sync | OpenSubtitlesClient, SubtitleParser | Repository -> Network/Parser |

### Data Flow

```
USER ACTION                    DATA PATH
-----------                    ---------

Browse to URL:
  BrowserScreen
    -> BrowserViewModel.navigate(url)
    -> WebView loads URL
    -> BrowserWebViewClient intercepts requests
       -> AdBlockEngine.shouldBlock(domain) -> block/allow
       -> HeaderStore.capture(url, headers)  -> stored for proxy
    -> BrowserWebViewClient.onVideoDetected(url)
    -> BrowserViewModel._detectedVideos.update()
    -> VideoPickerSheet displays list

Cast a video:
  VideoPickerSheet "Cast" button
    -> CastViewModel.castMedia(url, title)
    -> MediaProxyServer.register(url, HeaderStore.get(url))
       -> returns proxyUrl = http://PHONE_IP:PORT/proxy/{token}
    -> ICastProtocol.play(device, proxyUrl, title)
       -> Chromecast: CastSessionManager -> RemoteMediaClient.load()
       -> DLNA: ConnectSDK -> SOAP action to device
       -> AirPlay: HTTP to Apple TV
    -> PlaybackPositionTracker starts polling
    -> CastControlScreen observes CastUiState via CastViewModel

Download a video:
  VideoPickerSheet "Download" button
    -> DownloadViewModel.startDownload(url, title)
    -> DownloadManager.enqueue(url, headers, filename)
    -> DownloadEngine.execute(downloadEntity)
       -> HTTP Range requests (segments 1..N in parallel)
       -> DownloadRepository.updateProgress(entity) -> Room DB
    -> DownloadsScreen observes via DownloadViewModel -> DownloadRepository.allDownloads (Flow)

Settings change:
  SettingsScreen toggle
    -> SettingsViewModel.setAdBlockEnabled(true)
    -> PreferencesRepository.setAdBlockGlobal(true) -> DataStore
    -> AdBlockEngine collects adblockGlobalFlow -> enables/disables
    -> BrowserScreen shield icon collects same flow -> updates badge
    (ALL consumers collect the SAME Flow -- no stale state)
```

### Settings Reactivity Pattern (Critical Fix)

The current architecture has a settings sync bug: some features read preferences once at init. The fix is simple and does not require architecture changes:

**Pattern: Every feature that depends on a setting MUST collect the Flow, never call `.first()` at init.**

```kotlin
// WRONG -- reads once, stale after settings change
class AdBlockEngine @Inject constructor(prefs: PreferencesRepository) {
    private var enabled = runBlocking { prefs.adblockGlobal.first() }
}

// RIGHT -- always current
class AdBlockEngine @Inject constructor(prefs: PreferencesRepository) {
    // Collected in a CoroutineScope (viewModelScope or app scope)
    val isEnabled: StateFlow<Boolean> = prefs.adblockGlobal
        .stateIn(scope, SharingStarted.Eagerly, true)
}
```

### WebView + Compose GPU Coexistence

The Mali BAD_ALLOC crash is caused by both Compose (Skia/HWUI) and WebView (Chromium) competing for GPU memory. This is an architecture constraint, not a code bug.

**Current mitigation:** `LAYER_TYPE_SOFTWARE` on WebView -- works but slow.

**Architecture-level solutions (in order of preference):**

1. **GeckoView** -- runs in a separate process, uses its own GPU context. Compose and Gecko never share GPU memory. Adds ~30MB APK size. This is the approach WVC uses (they embed a custom Chromium, but the principle is identical: separate process for the browser engine).

2. **WebView in separate Activity** -- `android:process=":browser"` isolates GPU contexts at the OS level. Downside: communication between Compose UI and browser requires IPC (Messenger, AIDL, or shared prefs). Cast bar overlay becomes harder.

3. **Crosswalk/custom Chromium** -- dead project (Intel abandoned it 2019). Not viable.

**Recommendation:** GeckoView in a separate process. This is the only solution that both fixes the GPU conflict AND keeps the single-Activity architecture for smooth navigation.

## Patterns to Follow

### Pattern 1: Screen Decomposition (Splitting 700+ Line Files)

**What:** Extract composable sections from god-screen files into separate files by visual area.

**Rule of thumb:** If a composable has its own `remember` state or takes more than 40 lines, extract it.

```kotlin
// BrowserScreen.kt -- BEFORE: 751 lines, everything inline
// BrowserScreen.kt -- AFTER: ~200 lines, delegates to extracted composables

@Composable
fun BrowserScreen(viewModel: BrowserViewModel = hiltViewModel(), ...) {
    Scaffold(
        topBar = { BrowserToolbar(state, onNavigate, onBookmark, onShare) },
        floatingActionButton = { VideoBadgeFab(count, onClick) }
    ) {
        BrowserWebViewContainer(
            url = state.url,
            webViewClient = webViewClient,
            modifier = Modifier.fillMaxSize()
        )
    }

    if (showVideoPicker) {
        VideoPickerSheet(videos, onCast, onDownload, onDismiss)
    }
    if (showBookmarks) {
        BookmarksSheet(bookmarks, onSelect, onDismiss)
    }
}
```

### Pattern 2: ViewModel Decomposition (Splitting 556-Line ViewModels)

**What:** Extract domain-specific logic from fat ViewModels into UseCase or Manager classes. The ViewModel becomes a thin coordinator.

**When:** A ViewModel has 10+ injected dependencies or manages 3+ unrelated concerns.

CastViewModel currently manages: casting, queue, subtitles, history, proxy setup, position tracking. It should delegate:

```kotlin
@HiltViewModel
class CastViewModel @Inject constructor(
    private val castOrchestrator: CastOrchestrator,  // play/pause/seek/stop
    private val queueManager: QueueManager,           // queue operations
    private val subtitleManager: AutoSubtitleManager,  // subtitle search/attach
    private val prefsRepository: PreferencesRepository // settings
) : ViewModel() {
    // ViewModel only maps domain state -> UI state
    // All business logic lives in injected managers
}
```

### Pattern 3: HeaderStore Extraction (Breaking Hidden Coupling)

**What:** BrowserWebViewClient currently stores captured headers AND is referenced by both DownloadRepository and MediaProxyServer. Extract header storage into its own @Singleton.

```kotlin
@Singleton
class HeaderStore @Inject constructor() {
    private val headers = ConcurrentHashMap<String, Map<String, String>>()

    fun store(url: String, headers: Map<String, String>) { ... }
    fun get(url: String): Map<String, String> { ... }
    fun getForDomain(domain: String): Map<String, String> { ... }
}
```

Now BrowserWebViewClient writes to HeaderStore, and MediaProxyServer + DownloadRepository read from it. No cross-package imports of UI classes into data/infrastructure code.

## Anti-Patterns to Avoid

### Anti-Pattern 1: Multi-Module for Small Teams
**What:** Splitting into :core, :feature:browser, :feature:cast, :feature:download Gradle modules.
**Why bad:** Adds 10-20 seconds to every build for module resolution. Forces public API surfaces. One developer maintaining module boundaries is overhead with no payoff. The compilation benefit only appears at 300+ files or 3+ developers.
**Instead:** Package-level separation with clear import rules. If you ever need to enforce, use a lint rule or detekt.

### Anti-Pattern 2: MVI/Redux for Everything
**What:** Wrapping every screen in sealed Intent + Reducer + SideEffect.
**Why bad:** Massive boilerplate for screens like Settings or Library that are simple state holders. MVI adds value for complex state machines (cast playback), not for CRUD screens.
**Instead:** Use MVVM (StateFlow in ViewModel) for most screens. Reserve MVI for CastViewModel where state transitions are complex and need to be traceable.

### Anti-Pattern 3: Repository-per-Table
**What:** Creating BookmarkRepository, HistoryRepository, etc. that just wrap a DAO with no added logic.
**Why bad:** Adds a pass-through layer with zero value. Repository pattern is valuable when it aggregates multiple data sources or adds caching logic.
**Instead:** ViewModels inject DAOs directly for simple CRUD. Use Repository only when combining DAO + network + cache (like DownloadRepository, IptvRepository).

### Anti-Pattern 4: Shared ViewModel via activityViewModels()
**What:** Making CastViewModel shared across screens by scoping it to the Activity.
**Why bad:** It never gets cleared, holds references forever, and creates implicit coupling between screens.
**Instead:** Use Hilt's `@Singleton` managers for shared state (CastSessionManager already does this correctly). Each screen gets its own ViewModel that injects the shared managers.

## Scalability Considerations

| Concern | Current (1 dev) | At 3 devs | At 10+ features |
|---------|-----------------|-----------|-----------------|
| Build time | Single module, fast (<30s) | Still fine, single module | Consider feature modules only if >300 files |
| State conflicts | PreferencesRepository is single source | Add Flow-based observation everywhere | Consider typed settings objects per feature |
| Navigation | Single NavHost, manageable | Add deep link support | Consider nested NavGraphs per feature area |
| Testing | No tests currently | Add ViewModel unit tests first | Add integration tests for cast + proxy flow |
| GPU memory | Mali crash with WebView | GeckoView separate process | Monitor with `dumpsys meminfo` per-process |

## Suggested Build Order (Dependencies)

The restructuring should happen in this order because each step builds on the previous:

1. **HeaderStore extraction** -- unblocks clean package moves since it removes the BrowserWebViewClient cross-dependency
2. **Screen decomposition** (BrowserScreen, SettingsScreen, CastControlScreen, AppNavGraph) -- pure refactor, no behavior change, easiest to verify
3. **DownloadRepository split** (DownloadManager + DownloadEngine) -- isolated subsystem, can be done independently
4. **CastViewModel decomposition** -- depends on understanding which managers already exist vs need extraction
5. **Settings Flow audit** -- find all `.first()` calls on preferences, convert to `.stateIn()` collection
6. **Package reorganization** -- move files to target structure after all splits are done (single large commit, easy to review)
7. **GeckoView integration** -- largest change, requires new dependency, separate process config, and regression testing of all browser features

Steps 1-3 can happen in parallel. Steps 4-5 can happen in parallel. Step 6 depends on 1-5. Step 7 is independent but should come last because it changes the most user-facing behavior.

## Sources

- Codebase audit: all 100+ Kotlin files inspected for dependencies and patterns
- Android architecture guidelines (developer.android.com): ViewModel + Repository + DataSource pattern -- HIGH confidence
- Jetpack Compose decomposition: official guidance is extract composables at ~50-line boundaries -- HIGH confidence
- GeckoView multi-process: Mozilla documentation confirms separate GPU context per process -- MEDIUM confidence (need to verify on Mali specifically)
- Multi-module trade-offs: Google's NowInAndroid sample uses multi-module but targets 500+ file codebases with 10+ contributors -- HIGH confidence this is overkill for AirCast
