# Phase 1 Research: Code Cleanup

## Current State

### BrowserScreen.kt — 751 lines
Contains 6 composables in one file:
- `BrowserScreen` (main orchestrator ~170 lines)
- `BrowserToolbar` (~85 lines)
- `SiteInfoCard` (~45 lines)
- `CastWebView` (~160 lines — the WebView factory + config)
- `SiteSettingsSheet` (~55 lines)
- `CastFab` (~30 lines)

Plus 2 status alert cards added this session. The CastWebView composable is the heaviest — it creates the WebView, sets up all clients, JS injection, ad blocking, video detection.

### CastViewModel.kt — 556 lines, 14 constructor dependencies
God object that handles:
- Device selection + reachability checking
- Casting (proxy URL generation, protocol dispatch)
- Chromecast polling + session observation
- Player state (isPlaying, isBuffering, position, duration)
- Queue management
- History recording
- Sleep timer
- Auto-subtitles
- Volume control
- Resume from position

### DownloadRepository.kt — 567 lines
Handles:
- Enqueue (HTTP + stream)
- Segment creation + parallel download
- Merge segments
- HLS/DASH task dispatch
- Pause/resume/cancel/retry
- Speed calculation
- File deletion

### Header Coupling
`BrowserWebViewClient` (UI layer) stores captured HTTP headers in a static cache.
Both `DownloadRepository` and `MediaProxyServer` (data/infra layer) import it to read headers.
This is a layer violation — data layer should not depend on UI layer.

### Preference .first() calls
3 calls in DownloadRepository read preferences with `.first()` — this gives a snapshot, not a live value. If user changes a setting, the repository won't see it until next download.

## Decomposition Plan

### BrowserScreen → 4 files
1. `BrowserScreen.kt` — main composable, state management (~150 lines)
2. `BrowserToolbar.kt` — toolbar row with URL bar, buttons (~100 lines)
3. `CastWebView.kt` — WebView factory, new file in `ui/browser/` (~180 lines)
4. `BrowserSheets.kt` — SiteInfoCard, SiteSettingsSheet, CastFab (~130 lines)

### CastViewModel → thin VM + 2 managers
1. `CastViewModel.kt` — thin coordinator, delegates to managers (~150 lines)
2. `CastSessionCoordinator.kt` — device selection, session observation, protocol dispatch (~150 lines)
3. `PlaybackManager.kt` — position tracking, volume, play/pause/seek/stop (~120 lines)

### DownloadRepository → scheduler + runner
1. `DownloadScheduler.kt` — enqueue, max concurrent enforcement, WiFi check, retry (~200 lines)
2. `DownloadTaskRunner.kt` — actual HTTP segment download, merge, speed calc (~250 lines)

### HeaderStore extraction
1. Create `data/headers/HeaderStore.kt` — singleton, stores/retrieves cached headers
2. `BrowserWebViewClient` writes to it
3. `DownloadRepository` and `MediaProxyServer` read from it
4. No UI-layer imports in data/infra code

### Preference Flow conversion
Replace `.first()` with `.stateIn()` in DownloadRepository init block. Preferences become `StateFlow<T>` properties that update live.
