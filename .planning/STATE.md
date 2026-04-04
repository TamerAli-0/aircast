---
gsd_state_version: 1.0
milestone: v3.0
milestone_name: milestone
current_plan: Not started
status: unknown
last_updated: "2026-04-04T21:34:15.205Z"
progress:
  total_phases: 7
  completed_phases: 6
  total_plans: 21
  completed_plans: 20
---

# State: AirCast v3.0

## Project Reference

See: .planning/PROJECT.md (updated 2026-04-03)

**Core value:** Cast or download any video from any website to any screen, on any device, with zero friction.
**Current focus:** Phase 1 — Code Cleanup

## Current Phase

**Phase 4: GeckoView Integration** — Complete (awaiting device checkpoint verification)
**Current Plan:** Not started

## Phase Status

| Phase | Name | Status | Progress |
|-------|------|--------|----------|
| 1 | Code Cleanup | Complete | Plans 1-3 complete |
| 2 | Bug Sweep & Settings Sync | Complete | Plans 4/4 (FIX-03 device test deferred — code complete) |
| 3 | UI Overhaul | Complete | Plans 3/3 complete |
| 4 | GeckoView Integration | Complete (device verify pending) | Plans 3/3 complete |
| 5 | Video Detection & Ad Blocker | Pending | 0% |
| 6 | Casting & Downloads Hardening | Pending | 0% |
| 7 | Play Store Launch | Pending | 0% |

## Decisions

| Phase | Decision |
|-------|----------|
| 1-1 | HeaderStore keyed by host (not URL) — O(sites) not O(requests), matches domain-fallback pattern |
| 1-1 | HeaderStore injected via BrowserViewModel (HiltViewModel) and exposed as val — no extra @EntryPoint needed |
| 1-1 | Preference fields use Flow.collect in init block — eliminates blocking .first() snapshots |
| 1-2 | BrowserStatusBar extracted to group loading bar + status alerts — keeps BrowserScreen.kt under 250 without a fifth dedicated file |
| 1-2 | CHROME_MOBILE_USER_AGENT and EMPTY_RESPONSE moved to CastWebView.kt (sole consumer) with internal visibility |
| 1-3 | CastSessionCoordinator uses own CoroutineScope (not ViewModelScope) — cast state persists across screen navigations |
| 1-3 | PlaybackManager exposes lambda callbacks for player state — decouples from CastUiState |
| 1-3 | DownloadRepository kept as 28-line thin facade — backward compatible, zero ViewModel changes needed |
| 1-3 | AppModule provideDownloadRepository removed — all new classes use @Singleton @Inject constructor |
| 2-1 | protocolActive guard in PlaybackManager: any of Chromecast/AirPlay/ConnectSDK must be active before isSessionActive=true fires from MediaController |
| 2-1 | BrowserToolbar shield contentDescription uses 'Disable/Enable ad blocker (global)' — two distinct state strings, always references global scope |
| 2-2 | DownloadViewModel uses combine(prefsSegmentCount, _segmentOverride) — per-site override can supersede global pref without losing prefs-driven default |
| 2-2 | resolvedFolderUri computed before DownloadEntity construction — single insert, no duplicate entity |
| 2-2 | enqueueStream concurrency gate uses maxConcurrent field from prefs collector, not DEFAULT_MAX_CONCURRENT constant |
| 2-3 | skipIntervalMs computed as seconds * 1000L in CastViewModel — single conversion point, all UI consumers read Long directly |
| 2-3 | autoResume.value read as StateFlow snapshot in recordHistory — avoids coroutine overhead, StateFlow is always current |
| 2-3 | auto-connect reconstructs CastDevice with CHROMECAST protocol and port 8009 — only Chromecast devices are persisted via setSelectedDevice |
| 2-4 | subtitleLanguage Flow added alongside getSubtitleLanguage() suspend fun — AutoSubtitleManager uses one-shot at cast time, SettingsViewModel observes reactive Flow |
| 2-4 | stateIn(SharingStarted.Eagerly) used for subtitleLanguage StateFlow — matches all other settings in SettingsViewModel |
| 3-1 | R import in Type.kt uses com.aircast.app.R (applicationId), not com.aircast.R |
| 3-1 | font_certs.xml created with dev+prod GMS certs — required by Android Downloadable Fonts API |
| 3-1 | ThemePicker owns allThemeVariants private list — callers only pass current+onSelect |
| 3-2 | DownloadProgressCard computes progress from downloadedBytes/totalBytes — DownloadEntity has no progressPercent field |
| 3-2 | LibraryScreen injects 5 ViewModels via hiltViewModel() — no aggregating LibraryViewModel needed |
| 3-3 | expandVertically/shrinkVertically used instead of expandIn/shrinkOut in SettingsScreen — Alignment.Top is Alignment.Vertical not full Alignment type; expandVertically is the correct API |
| 4-1 | geckoview 136.0.20250310180126 used — planned .20250311064458 build does not exist on Mozilla Maven |
| 4-1 | fissionEnabled(true) replaces isolatedProcessEnabled(true) — API removed in geckoview 136; Fission provides equivalent multi-process GPU crash isolation |
| 4-1 | GeckoRuntimeHolder.buildRuntimeSettings() extracted to companion object — enables JVM unit testing of settings without Android context |
| 4-2 | AllowOrDeny imported from top-level org.mozilla.geckoview package — not nested in NavigationDelegate as plan spec assumed |
| 4-2 | ContentPermission is GeckoSession.PermissionDelegate.ContentPermission in GeckoView 136 — not GeckoSession.ContentPermission |
| 4-2 | LAYER_TYPE_SOFTWARE removed from GeckoWebView.kt KDoc comment — structural test checks file content; comment would cause false positive on the anti-pattern assertion |
| 4-3 | sessionRef is a plain var (not remembered) — GeckoWebView owns session lifecycle; BrowserScreen only holds reference for imperative calls |
| 4-3 | BrowserWebViewClient.clearHeadCache() removed — HEAD cache is WebView-only; GeckoSessionAdapter has no equivalent |
| 4-3 | mseDisableEnabled flow still collected in BrowserScreen (suppressed) — Phase 5 MSE control will use it; removing would break settings wiring |
- [Phase 5-1]: blocked_domains.json trimmed to 15K entries — full 91,974-domain list is 2.05MB JSON (exceeds 2MB threshold); trimmed to 0.30MB
- [Phase 5-1]: ExtensionManifestTest reads manifest via File('src/main/assets/...') — Gradle unit test CWD is app/ module root, not project root
- [Phase 05]: videoDetectedCallback is nullable lambda var on GeckoRuntimeHolder — BrowserViewModel sets it in init, no circular dependency
- [Phase 05]: geckoRuntime: GeckoRuntime kept in BrowserViewModel (BrowserScreen uses viewModel.geckoRuntime for GeckoWebView) — geckoRuntimeHolder added alongside for toggle/callback wiring
- [Phase 05]: setAdBlockEnabled() called directly (no Handler) — BrowserViewModel.toggleAdBlock() runs on Main dispatcher via viewModelScope
- [Phase 06]: CAST-01 audit: Phase 2 protocolActive guard is sufficient for ghost state prevention — Cast SDK fires onSessionEnded before player STATE_ENDED fires, no RemoteMediaClient.mediaStatus null check needed
- [Phase 06]: computeIsSessionActive() extracted as internal pure function in PlaybackManager — enables JVM unit testing without Android framework dependencies
- [Phase 06]: QueueManager.isAdvancing: @Volatile guard with finally-block reset prevents double-dequeue from rapid STATE_ENDED fires; Log.d removed to allow JVM unit testing
- [Phase 06-02]: formatFileSize/computeSizeLabel extracted as internal top-level functions — testable without Android context
- [Phase 06-02]: fileSizeBytes passed as parameter to VideoPickerSheet — BrowserScreen collects downloadFileSize StateFlow and passes down, keeping composables stateless
- [Phase 06-02]: computeStatusLabel extracted as internal top-level function — pure Kotlin with DownloadStatus enum, no Android deps, WIFI_SENTINEL private const matches DownloadScheduler sentinel
- [Phase 06-03]: remuxTsToMp4 uses multi-pass (one pass per track) — correct A/V sync, fallback to raw TS on failure so download is never lost
- [Phase 06-03]: shouldNotifyProgress extracted as internal package-level function — pure Kotlin, zero Android deps, JVM testable, completion path not gated
- [Phase 07-01]: jcifs-ng transitive deps suppressed via targeted -dontwarn (not -ignorewarnings globally) — precise suppression avoids masking real issues
- [Phase 07-01]: Font XML <font> child elements removed — fontProviderAuthority pattern does not use child font elements; self-reference is invalid and causes ResourceCycle lint errors
- [Phase 07-02]: Store listing copy uses casting-first framing — no streaming service names (YouTube/Netflix/Twitch), no bypass/DRM language anywhere in Play Store description
- [Phase 07-02]: Privacy policy hosted on GitHub Pages — URL template https://[username].github.io/aircast-privacy/ provided; AdMob is sole third-party data processor

## Performance Metrics

| Phase | Plan | Duration (s) | Tasks | Files |
|-------|------|-------------|-------|-------|
| 1 | 01 | 321 | 5/5 | 7 |
| 1 | 02 | 492 | 4/4 | 4 |
| 1 | 03 | 484 | 4/4 | 7 |
| 2 | 01 | 165 | 2/2 | 5 |
| 2 | 02 | 182 | 2/2 | 3 |
| 2 | 03 | 240 | 2/2 | 7 |
| 2 | 04 | 3 | 2/3 | 3 |
| 3 | 01 | 262 | 3/3 | 9 |
| 3 | 02 | 212 | 3/3 | 4 |
| 3 | 03 | 241 | 2/2 | 5 |
| 4 | 01 | 467 | 2/2 | 5 |
| 4 | 02 | 345 | 2/2 | 4 |
| 4 | 03 | 720 | 1/1 | 4 |

---
*Last session: 2026-04-03 — Completed 04-03-PLAN.md (1/1 auto tasks — BrowserScreen GeckoView cutover, CastWebView+BrowserWebViewClient deleted, awaiting device verify checkpoint)*
| Phase 05 P01 | 290 | 2 tasks | 5 files |
| Phase 05 P02 | 192 | 2 tasks | 3 files |
| Phase 06 P01 | 351 | 2 tasks | 5 files |
| Phase 06 P02 | 337 | 2 tasks | 6 files |
| Phase 06 P03 | 480 | 2 tasks | 4 files |
| Phase 07 P01 | 1800 | 2 tasks | 7 files |
| Phase 07 P02 | 102 | 2 tasks | 2 files |

