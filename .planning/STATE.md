---
gsd_state_version: 1.0
milestone: v3.0
milestone_name: milestone
current_plan: 04-01 (next)
status: active
last_updated: "2026-04-04T06:38:28.143Z"
progress:
  total_phases: 7
  completed_phases: 3
  total_plans: 10
  completed_plans: 10
---

# State: AirCast v3.0

## Project Reference

See: .planning/PROJECT.md (updated 2026-04-03)

**Core value:** Cast or download any video from any website to any screen, on any device, with zero friction.
**Current focus:** Phase 1 — Code Cleanup

## Current Phase

**Phase 4: GeckoView Integration** — Up Next
**Current Plan:** 04-01 (next)

## Phase Status

| Phase | Name | Status | Progress |
|-------|------|--------|----------|
| 1 | Code Cleanup | Complete | Plans 1-3 complete |
| 2 | Bug Sweep & Settings Sync | Complete | Plans 4/4 (FIX-03 device test deferred — code complete) |
| 3 | UI Overhaul | Complete | Plans 3/3 complete |
| 4 | GeckoView Integration | Pending | 0% |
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

---
*Last session: 2026-04-04 — Completed 03-03-PLAN.md (2/2 tasks — animation upgrade + 10 unit tests)*

