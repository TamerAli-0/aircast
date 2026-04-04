# Phase 2: Bug Sweep & Settings Sync - Research

**Researched:** 2026-04-03
**Domain:** Android Kotlin / Jetpack Compose / DataStore / Cast SDK / Download Engine
**Confidence:** HIGH — all findings sourced directly from the live codebase

## Summary

Phase 2 is entirely about wiring and correctness inside the existing codebase. Unlike Phase 1 (which split files), Phase 2 fixes behavioral bugs and verifies that every Settings toggle actually changes something in the running app. The code is already well-structured after Phase 1: PreferencesRepository exposes all toggles as Flow, DownloadScheduler already collects those flows in its `init` block, and SettingsViewModel already exposes all the right StateFlows. The surface area is small and mostly audit work — verify the DataStore key/reader/consumer chain for each setting, find the breaks, fix them.

The biggest risks are: (1) cast bar falsely showing without an active session, (2) the ad-blocker shield toggling the wrong thing (per-site vs global), and (3) auto-connect, auto-resume, and skip-interval being wired in SettingsViewModel but not consumed anywhere. The proxy and download mechanics are already solid.

**Primary recommendation:** Audit each requirement as a three-point check — PreferencesRepository key, ViewModel StateFlow, consumer read-site. Fix the gap in the chain, not the symptom.

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| FIX-01 | Cast bar never shows without an active cast session | `hasActiveSession = castUiState.isSessionActive` in AppNavGraph; `isSessionActive` in CastUiState starts false and is only set true in CastUrlDispatcher callbacks + PlaybackManager.onPlaybackStateChanged; need dual health check per CAST-01 |
| FIX-02 | Ad blocker shield is global toggle synced with Settings | BrowserViewModel.toggleAdBlock() writes PreferencesRepository.adBlockGlobal AND flips _adBlockGlobal; SettingsViewModel.setAdBlockGlobal() writes same key; shield icon reads uiState.adBlockEnabled which is driven by _adBlockGlobal — chain is correct but toolbar action description says "for this site" which is wrong |
| FIX-03 | WebView casting works — proxy sends correct Referer + cookies | MediaProxyServer already merges HeaderStore.getHeaders(sourceUrl) + explicit headers; need to verify HeaderStore is populated by the time castUrl is called |
| FIX-04 | Downloads: delete from list, delete file, cancel, clear completed all work | DownloadViewModel has removeFromList (dao.deleteById), deleteFile (repo.deleteFile + dao.deleteById), cancel (repo.cancel), clearCompleted (dao.deleteByStatus) — all wired in DownloadsScreen |
| FIX-05 | Completed downloads don't show progress bars | DownloadsScreen already guards `if (download.status != DownloadStatus.COMPLETED)` before rendering LinearProgressIndicator — this appears already fixed |
| FIX-06 | Video picker shows clean cards (one per video) | VideoPickerSheet uses LazyColumn `items(sortedUrls)` — one card per URL; duplicate URLs are deduped at source in BrowserViewModel.onVideoDetected via detectedUrlSet — need to verify dedup works after navigation |
| SYNC-01 | Settings toggles reflect in UI icons instantly | desktopMode/adBlockGlobal are stateIn(Eagerly) in BrowserViewModel; shield icon driven by uiState.adBlockEnabled; desktop mode not reflected in any toolbar icon yet |
| SYNC-02 | Download folder, segment count, max concurrent, WiFi-only read by DownloadRepository | DownloadScheduler.init collects maxConcurrentDownloads, wifiOnlyDownloads, downloadFolderUri; defaultSegmentCount is NOT collected — it comes from the UI/DownloadDialog only |
| SYNC-03 | Auto-connect, auto-resume, skip interval verified working end-to-end | SettingsViewModel exposes StateFlows but no consumer reads autoConnectLastDevice or autoResume or defaultSkipInterval at runtime — these are dead wires |
| SYNC-04 | MSE disable, proxy toggle, subtitle language verified working | proxyEnabled: CastViewModel collects it and calls coordinator.proxyEnabled(); mseDisableEnabled: BrowserViewModel.mseDisableEnabled stateIn → passed to CastWebView; subtitleLanguage: SettingsViewModel uses one-shot getSubtitleLanguage() — not a live Flow |
</phase_requirements>

## Standard Stack

### Core (already in use — no new dependencies needed)
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| DataStore Preferences | already in gradle | Persistent settings storage | The project's existing preference system |
| Kotlin Coroutines Flow / StateFlow | already in gradle | Reactive settings propagation | Used throughout the project |
| Hilt | already in gradle | DI for ViewModels and Singletons | Project-wide DI pattern |
| JUnit 4 + kotlinx-coroutines-test | already in gradle | Unit testing | Already in test dependencies |

### No new libraries needed for this phase.
All work is wiring existing code correctly.

## Architecture Patterns

### Settings Sync Pattern (used throughout the project)
**What:** DataStore key → PreferencesRepository Flow → ViewModel StateFlow (stateIn Eagerly) → UI reads via collectAsStateWithLifecycle → consumer reacts
**When to use:** Every Settings toggle
**Chain:**
```kotlin
// 1. PreferencesRepository (source of truth)
val autoResume: Flow<Boolean> = dataStore.data.map { (it[AUTO_RESUME_KEY] ?: "true") == "true" }

// 2. SettingsViewModel (writer)
fun setAutoResume(enabled: Boolean) { viewModelScope.launch { prefs.setAutoResume(enabled) } }

// 3. Consumer ViewModel (reader)
val autoResume: StateFlow<Boolean> = prefsRepository.autoResume
    .stateIn(viewModelScope, SharingStarted.Eagerly, true)

// 4. Consumer uses it
init {
    viewModelScope.launch {
        autoResume.collect { enabled -> localPlayerManager.setAutoResume(enabled) }
    }
}
```

### Dual Health Check Pattern (for FIX-01)
**What:** Cast bar should only show when BOTH session is connected AND media is active
**When to use:** `isSessionActive` determination in CastUiState
```kotlin
// In CastViewModel / PlaybackManager
val isSessionActive = castSessionManager.isConnected.value &&
    castSessionManager.remoteMediaClient?.mediaStatus != null
// OR for non-Chromecast:
val isSessionActive = connectSdkProtocol.isSessionActive.value ||
    airPlayProtocol.isSessionActive.value
```

### Dead Wire Investigation Pattern
**What:** Trace a setting from DataStore key → PreferencesRepository → consuming ViewModel init block → actual runtime effect
**When to use:** For every SYNC-0x requirement
**Example — auto-connect (dead wire):**
```
PreferencesRepository.autoConnectLastDevice ✅ (key exists, flow exists)
SettingsViewModel.autoConnectLastDevice ✅ (StateFlow exposed)
CastSessionCoordinator.init {} ❌ — nobody reads autoConnectLastDevice at startup
```

### Anti-Patterns to Avoid
- **One-shot `first()` reads for live settings:** `SettingsViewModel.subtitleLanguage` uses `getSubtitleLanguage()` (suspend + `first()`) in init. This does not react to changes. Replace with `stateIn`.
- **Writing to DataStore but not updating in-memory state:** `BrowserViewModel.toggleAdBlock()` correctly updates both `_adBlockGlobal` and DataStore. Follow this pattern everywhere.
- **Checking `wifiOnly` once at enqueue time only:** DownloadScheduler checks `wifiOnly` at enqueue. WiFi-only should also queue already-running downloads if WiFi drops — but that is out of scope for Phase 2 (Phase 2 just verifies the setting is read correctly).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Reactive settings | Manual polling | DataStore Flow + stateIn(Eagerly) | Already the project pattern; DataStore guarantees atomic writes |
| Download file deletion (SAF URIs) | Custom file system code | `DocumentFile.fromTreeUri().findFile().delete()` | Already implemented in DownloadScheduler.deleteFile |
| Cast session health check | Custom ping | `CastSession.isConnected + remoteMediaClient?.mediaStatus` | SDK provides both; no network round-trip needed |
| Subtitle language persistence | In-memory only | DataStore SUBTITLE_LANGUAGE_KEY | Already exists, just needs `stateIn` wiring |

## Common Pitfalls

### Pitfall 1: Cast Bar Shows on Device-Connected but No Media
**What goes wrong:** `hasActiveSession = castUiState.isSessionActive`. `isSessionActive` is set true in `CastUrlDispatcher.castViaChromecast` when `castSessionManager.castVideo()` returns true. But if the app is killed and restored, `isConnected.value = true` yet `isSessionActive` in CastUiState is still false (default). The cast bar correctly stays hidden. However, there may be a path where `isSessionActive` becomes true via polling even when no media is playing.
**Root cause:** `PlaybackManager.observePlayerState` sets `chromecastProtocol.setSessionActive(active)` which drives `PlaybackPositionTracker` snapshot's `isActive` field → fed back into `CastUiState.isSessionActive`. If `controller.mediaItemCount > 0` and state is READY from a stale queue, the bar shows.
**How to avoid:** The dual-check: `isActive` in snapshots should require both `isSessionActive` from the protocol AND actual media status not null.
**Warning signs:** Cast bar visible after stop() is called, or after app restart.

### Pitfall 2: Shield Icon Toggling Per-Site Instead of Global
**What goes wrong:** `BrowserToolbar` shows the shield icon and calls `onAdBlockToggle`. `BrowserViewModel.toggleAdBlock()` flips `_adBlockGlobal` and writes `PreferencesRepository.setAdBlockGlobal()`. This is the global toggle — CORRECT. But the icon's `contentDescription` says "tap to disable for this site" — misleading. There is a separate per-site system (`adBlockDisabledDomains`) that is NOT wired to the shield icon. FIX-02 is about ensuring the global toggle is what the shield icon does.
**Root cause:** The content description is wrong; the code itself is correct.
**How to avoid:** Fix the content description; audit that per-site toggle (unused in toolbar) is not accidentally called.

### Pitfall 3: DownloadViewModel.defaultSegmentCount Not From Prefs
**What goes wrong:** `DownloadViewModel._defaultSegmentCount` is a `MutableStateFlow(8)` hardcoded. It gets updated only when `loadPerSiteDefault(url)` is called. The user-configured default from Settings (PreferencesRepository.defaultSegmentCount) is never read by DownloadViewModel.
**Root cause:** SYNC-02 gap — DownloadScheduler reads the prefs flows but DownloadViewModel does not.
**How to avoid:** Wire `preferencesRepository.defaultSegmentCount.stateIn(...)` into DownloadViewModel so the Download dialog initialises from the user-configured value.
**Warning signs:** User sets 16 segments in Settings, opens video picker, dialog shows 8.

### Pitfall 4: Auto-Connect, Auto-Resume, Skip Interval Are Dead Wires
**What goes wrong:** SettingsViewModel exposes `autoConnectLastDevice`, `autoResume`, and `defaultSkipInterval` StateFlows. SettingsScreen renders them with working toggles. But no runtime consumer reads these flows and acts on them.
- `autoConnectLastDevice`: CastSessionCoordinator.init does not check this before auto-reconnecting.
- `autoResume`: LocalPlayerViewModel and CastViewModel do not read it before showing the resume dialog.
- `defaultSkipInterval`: CastControlScreen and RemoteScreen hardcode 10_000L for seek.
**How to avoid:** For each: find the runtime consumer, inject PreferencesRepository, collect the flow in init.

### Pitfall 5: Subtitle Language Not Reactive
**What goes wrong:** `SettingsViewModel.subtitleLanguage` is a `MutableStateFlow("en")` loaded once via `prefs.getSubtitleLanguage()` (suspend + first()). If the user changes the language, the StateFlow is updated in SettingsViewModel. BUT `AutoSubtitleManager.findAndLoad()` gets `lang` from where? It needs to read from PreferencesRepository directly or accept it as a parameter at call-time.
**Root cause:** SYNC-04 partial — subtitle language is saved correctly but `AutoSubtitleManager` may not read the current value.
**How to avoid:** Verify `AutoSubtitleManager.findAndLoad` reads language from a live source, not a stale captured variable.

### Pitfall 6: enqueueStream Ignores maxConcurrent From Prefs
**What goes wrong:** `DownloadScheduler.enqueueStream()` uses `DEFAULT_MAX_CONCURRENT` (the hardcoded constant `3`), not the `maxConcurrent` field that is updated from preferences. The `enqueue()` method correctly uses `activeJobs.size >= maxConcurrent`.
**Root cause:** Copy-paste — the stream enqueue path was added later and references the constant instead of the field.
**How to avoid:** Replace `DEFAULT_MAX_CONCURRENT` with `maxConcurrent` in `enqueueStream`.

### Pitfall 7: FolderUri Not Applied on First Enqueue
**What goes wrong:** In `DownloadScheduler.enqueue()`, when `folderUri.isBlank()`, the code reads `defaultFolderUri` and calls `dao.insertDownload(entity.copy(folderUri = prefFolder))`. This inserts a SECOND row for the same download (new random UUID = same UUID since entity is reused? No — `entity.id` is the same, so this is an upsert if DAO uses `INSERT OR REPLACE`, or a duplicate if `INSERT OR IGNORE`). The entity was already inserted above without the folder URI.
**Root cause:** Logic inversion — the folder should be applied BEFORE the first insert.
**How to avoid:** Apply `defaultFolderUri` when building the entity, before `dao.insertDownload(entity)`.

## Code Examples

### How isSessionActive Is Set (source: CastViewModel + PlaybackManager)
```kotlin
// In PlaybackManager.observePlayerState (via onPlaybackStateChanged callback):
val active = hasMedia && (playbackState == Player.STATE_READY || playbackState == Player.STATE_BUFFERING)
onPlaybackStateChanged?.invoke(active, buffering)  // → CastViewModel._ui.value = copy(isSessionActive = active)

// In CastUrlDispatcher.castViaChromecast (via onStateUpdate callback):
onStateUpdate(CastUrlResult(isSessionActive = success, ...))  // → CastViewModel._ui.value = copy(isSessionActive = ...)
```

### How Ad Block State Flows (correct chain)
```kotlin
// PreferencesRepository
val adBlockGlobal: Flow<Boolean> = dataStore.data.map { (it[ADBLOCK_GLOBAL_KEY] ?: "true") == "true" }

// BrowserViewModel.init
viewModelScope.launch {
    preferencesRepository.adBlockGlobal.collect { global ->
        _adBlockGlobal = global
        updateAdBlockState()  // → _uiState.value.copy(adBlockEnabled = _adBlockGlobal)
    }
}

// BrowserToolbar reads uiState.adBlockEnabled — icon tint driven by this value
```

### Dead-Wire Fix Pattern: Auto-Resume
```kotlin
// In LocalPlayerViewModel (or wherever resume dialog is shown):
private val autoResume: StateFlow<Boolean> = prefsRepository.autoResume
    .stateIn(viewModelScope, SharingStarted.Eagerly, true)

// Before showing resume dialog:
if (autoResume.value && progressMs > MIN_RESUME_MS) showResumeDialog()
```

### DataStore Key Types for Boolean Prefs (important: use String not Boolean key)
```kotlin
// All boolean prefs use String keys, NOT booleanPreferencesKey
val PROXY_ENABLED_KEY = stringPreferencesKey("proxy_enabled")  // stored as "true"/"false"
// Reader pattern:
val proxyEnabled: Flow<Boolean> = dataStore.data.map { (it[PROXY_ENABLED_KEY] ?: "true") == "true" }
```

### Download Segment Count Fix
```kotlin
// In DownloadViewModel — replace hardcoded MutableStateFlow with prefs-driven:
val defaultSegmentCount: StateFlow<Int> = preferencesRepository.defaultSegmentCount
    .stateIn(viewModelScope, SharingStarted.Eagerly, 8)
// Remove _defaultSegmentCount MutableStateFlow entirely
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| `.first()` blocking calls for prefs | `.stateIn(Eagerly)` flows | Phase 1 (CODE-04) | Prefs now propagate instantly; Phase 2 assumes this is complete |
| CastViewModel as single 556-line class | CastViewModel + CastSessionCoordinator + PlaybackManager + CastUrlDispatcher | Phase 1 (CODE-02) | Each manager has a narrow responsibility; Phase 2 fixes/wires each independently |
| DownloadRepository as monolith | DownloadRepository (thin facade) + DownloadScheduler + DownloadTaskRunner | Phase 1 (CODE-05) | Prefs consumed in DownloadScheduler.init; Phase 2 verifies gaps |

## Open Questions

1. **Auto-connect implementation scope**
   - What we know: `autoConnectLastDevice` pref exists and is saved. `PreferencesRepository` stores device address and name.
   - What's unclear: Should auto-connect happen in `CastSessionCoordinator.init`? Or when the app comes to foreground? The Phase 2 success criterion says "verified working" — does that mean implementing it from scratch, or verifying that a partial implementation is correct?
   - Recommendation: Implement: in `CastSessionCoordinator.init`, if `autoConnectLastDevice == true`, read saved device info from prefs and call `selectDevice`. This is a small addition.

2. **Skip interval consumer location**
   - What we know: The setting exists. `CastControlScreen` and `RemoteScreen` call `seekRelative(-10_000L)` hardcoded.
   - What's unclear: Is `defaultSkipInterval` in seconds or milliseconds in the pref? PreferencesRepository stores it as an `Int` (seconds, default 10). CastViewModel.seekRelative takes milliseconds.
   - Recommendation: Pass `defaultSkipInterval * 1000L` to `seekRelative` calls.

3. **FIX-03 proxy correctness — needs live test**
   - What we know: MediaProxyServer.register() calls `headerStore.getHeaders(sourceUrl)` which returns headers captured by BrowserWebViewClient. If the page was visited, headers exist. If the user detects a video without browsing the site first (e.g., paste URL), HeaderStore may be empty.
   - Recommendation: The code is architecturally correct. Verification requires a live device test on 3 streaming sites (success criterion requirement). Flag for manual testing, not a code fix.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 4 + kotlinx-coroutines-test |
| Config file | app/build.gradle.kts (testImplementation entries) |
| Quick run command | `./gradlew :app:testDebugUnitTest` |
| Full suite command | `./gradlew :app:testDebugUnitTest` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| FIX-01 | `isSessionActive` false when no media | unit | `./gradlew :app:testDebugUnitTest` | ❌ Wave 0 |
| FIX-02 | Shield icon driven by global adblock state | unit | `./gradlew :app:testDebugUnitTest` | ❌ Wave 0 |
| FIX-04 | Cancel sets status FAILED, clears tmp files | unit | `./gradlew :app:testDebugUnitTest` | ❌ Wave 0 |
| FIX-05 | No progress bar on COMPLETED status | unit | `./gradlew :app:testDebugUnitTest` | ✅ (logic exists, test needed) |
| FIX-06 | Duplicate URLs deduped in onVideoDetected | unit | `./gradlew :app:testDebugUnitTest` | ❌ Wave 0 |
| SYNC-02 | DownloadViewModel.defaultSegmentCount from prefs | unit | `./gradlew :app:testDebugUnitTest` | ❌ Wave 0 |
| SYNC-03 | Auto-resume flag gates resume dialog | unit | `./gradlew :app:testDebugUnitTest` | ❌ Wave 0 |
| SYNC-04 | Proxy toggle reaches CastUrlDispatcher | unit | `./gradlew :app:testDebugUnitTest` | ❌ Wave 0 |
| FIX-03 | Proxy sends correct headers | manual-only | Live device test, 3 streaming sites | N/A |
| SYNC-01 | Settings toggle → UI icon update latency | manual-only | Toggle 5x, observe icon | N/A |
| SYNC-03 | Skip interval used in seek calls | unit | `./gradlew :app:testDebugUnitTest` | ❌ Wave 0 |

### Sampling Rate
- **Per task commit:** `./gradlew :app:testDebugUnitTest`
- **Per wave merge:** `./gradlew :app:testDebugUnitTest`
- **Phase gate:** Full suite green before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] `app/src/test/java/com/aircast/cast/CastBarVisibilityTest.kt` — covers FIX-01
- [ ] `app/src/test/java/com/aircast/ui/browser/AdBlockSyncTest.kt` — covers FIX-02, SYNC-01
- [ ] `app/src/test/java/com/aircast/download/DownloadSchedulerTest.kt` — covers FIX-04, SYNC-02
- [ ] `app/src/test/java/com/aircast/ui/browser/VideoDeduplicationTest.kt` — covers FIX-06
- [ ] `app/src/test/java/com/aircast/settings/SettingsSyncTest.kt` — covers SYNC-03, SYNC-04

## Sources

### Primary (HIGH confidence)
- Direct codebase reading — all findings traced to actual `.kt` source files
  - `AppNavGraph.kt` — cast bar visibility logic (FIX-01)
  - `BrowserViewModel.kt` — ad block toggle chain (FIX-02)
  - `MediaProxyServer.kt` — proxy header forwarding (FIX-03)
  - `DownloadsScreen.kt` + `DownloadViewModel.kt` — download actions (FIX-04, FIX-05)
  - `VideoPickerSheet.kt` + `BrowserViewModel.onVideoDetected` — dedup (FIX-06)
  - `SettingsViewModel.kt` + `PreferencesRepository.kt` — all SYNC requirements
  - `DownloadScheduler.kt` — prefs collection in init (SYNC-02)
  - `CastViewModel.kt` — proxy and skip interval (SYNC-03, SYNC-04)
  - `PlaybackManager.kt` — isSessionActive lifecycle (FIX-01)
  - `CastSessionManager.kt` — connection lifecycle (FIX-01)

### Secondary (MEDIUM confidence)
- Test runner verified: `./gradlew :app:testDebugUnitTest` — 31 tasks, BUILD SUCCESSFUL

## Metadata

**Confidence breakdown:**
- Bug identification: HIGH — each bug traced to specific lines in source files
- Settings sync gaps: HIGH — each dead wire traced to missing init{} collection or missing consumer
- Auto-connect implementation: MEDIUM — pref and persistence exist, implementation approach inferred from coordinator init pattern
- Proxy correctness (FIX-03): MEDIUM — code is correct structurally, live behaviour requires device test

**Research date:** 2026-04-03
**Valid until:** 2026-05-03 (stable codebase, no external API dependencies)
