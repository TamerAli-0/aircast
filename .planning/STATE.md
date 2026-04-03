# State: AirCast v3.0

## Project Reference

See: .planning/PROJECT.md (updated 2026-04-03)

**Core value:** Cast or download any video from any website to any screen, on any device, with zero friction.
**Current focus:** Phase 1 — Code Cleanup

## Current Phase

**Phase 1: Code Cleanup** — In Progress
**Current Plan:** 4 of N (plans 01-01, 01-02, 01-03 complete)

## Phase Status

| Phase | Name | Status | Progress |
|-------|------|--------|----------|
| 1 | Code Cleanup | In Progress | Plans 1-3 complete |
| 2 | Bug Sweep & Settings Sync | Pending | 0% |
| 3 | UI Overhaul | Pending | 0% |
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

## Performance Metrics

| Phase | Plan | Duration (s) | Tasks | Files |
|-------|------|-------------|-------|-------|
| 1 | 01 | 321 | 5/5 | 7 |
| 1 | 02 | 492 | 4/4 | 4 |
| 1 | 03 | 484 | 4/4 | 7 |

---
*Last session: 2026-04-03 — Completed 01-03-PLAN.md (Decompose CastViewModel + Split DownloadRepository)*
