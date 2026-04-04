---
phase: 02-bug-sweep-settings-sync
plan: 03
subsystem: ui
tags: [kotlin, android, compose, datastore, castviewmodel, settings-sync]

# Dependency graph
requires:
  - phase: 02-bug-sweep-settings-sync
    provides: PreferencesRepository with defaultSkipInterval, autoResume, autoConnectLastDevice flows
provides:
  - skipIntervalMs StateFlow<Long> in CastViewModel driven by prefs (seconds * 1000L)
  - autoResume gate in CastViewModel.recordHistory prevents spurious resume dialog
  - CastSessionCoordinator.attemptAutoConnect() auto-connects on app start when pref is true
  - BrowserToolbar Computer icon reflects desktopMode StateFlow from BrowserViewModel
  - toggleDesktopMode() in BrowserViewModel persists desktop mode toggle to DataStore
affects: [ui-overhaul, casting-hardening, geckoview-integration]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Settings StateFlow pattern: prefsRepository.flow.stateIn(viewModelScope, Eagerly, default)"
    - "Auto-connect pattern: check pref flag first, early-return if unset/disabled, reconstruct CastDevice from saved address/name/id"
    - "Toolbar icon state pattern: tint switches between primary and onSurface.copy(alpha=0.5f) for enabled/disabled"

key-files:
  created:
    - app/src/test/java/com/aircast/settings/SettingsSyncTest.kt
  modified:
    - app/src/main/java/com/aircast/ui/cast/CastViewModel.kt
    - app/src/main/java/com/aircast/ui/cast/CastControlScreen.kt
    - app/src/main/java/com/aircast/ui/navigation/AppNavGraph.kt
    - app/src/main/java/com/aircast/cast/CastSessionCoordinator.kt
    - app/src/main/java/com/aircast/ui/browser/BrowserToolbar.kt
    - app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt
    - app/src/main/java/com/aircast/ui/browser/BrowserViewModel.kt

key-decisions:
  - "skipIntervalMs computed as seconds * 1000L in CastViewModel.stateIn — single conversion point, all UI consumers read Long directly"
  - "autoResume gated as autoResume.value check inside recordHistory — StateFlow snapshot read avoids coroutine overhead for each cast event"
  - "CastSessionCoordinator.attemptAutoConnect uses CHROMECAST protocol with port 8009 as default — only Chromecast devices are persisted via setSelectedDevice"
  - "BrowserViewModel.toggleDesktopMode reads desktopMode.value from StateFlow snapshot — no coroutine needed to read current value before write"

patterns-established:
  - "Dead-wire fix pattern: add StateFlow to ViewModel -> collect in Composable -> replace literal with variable"
  - "Auto-connect guard: check flag first, check address second, reconstruct device, call selectDevice silently"

requirements-completed: [SYNC-01, SYNC-03]

# Metrics
duration: 4min
completed: 2026-04-04
---

# Phase 2 Plan 3: Settings Sync Dead-Wire Fix Summary

**Three dead settings (skip interval, auto-resume, auto-connect) wired to runtime consumers plus desktop mode toolbar icon reflecting BrowserViewModel.desktopMode StateFlow**

## Performance

- **Duration:** 4 min
- **Started:** 2026-04-04T05:28:35Z
- **Completed:** 2026-04-04T05:33:03Z
- **Tasks:** 2/2
- **Files modified:** 7

## Accomplishments
- CastViewModel exposes `skipIntervalMs: StateFlow<Long>` and `autoResume: StateFlow<Boolean>` driven by PreferencesRepository; recordHistory gates resume dialog on autoResume.value
- All 9 hardcoded `10_000L` seek calls replaced with `skipIntervalMs` in CastControlScreen (5) and AppNavGraph (4) — user-configured skip interval now takes effect at runtime
- CastSessionCoordinator.init calls `attemptAutoConnect()` which reads autoConnectLastDevice pref and reconstructs+selects the saved Chromecast device on app start
- BrowserToolbar Computer icon added reflecting `desktopMode` StateFlow; `toggleDesktopMode()` persists the toggle via DataStore

## Task Commits

1. **Task 1: Wire skip interval + auto-resume into CastViewModel + write SettingsSyncTest** - `32b3742` (feat + test, TDD)
2. **Task 2: Wire skipIntervalMs into seek calls, auto-connect, desktop mode icon** - `b10caac` (feat)

## Files Created/Modified
- `app/src/test/java/com/aircast/settings/SettingsSyncTest.kt` - 6 unit tests covering auto-resume gate and skip interval conversion (all pass)
- `app/src/main/java/com/aircast/ui/cast/CastViewModel.kt` - Added skipIntervalMs + autoResume StateFlows; gated recordHistory on autoResume.value
- `app/src/main/java/com/aircast/ui/cast/CastControlScreen.kt` - Collect skipIntervalMs; replace 5 hardcoded 10_000L seeks
- `app/src/main/java/com/aircast/ui/navigation/AppNavGraph.kt` - Collect skipIntervalMs; replace 4 hardcoded 10_000L seeks
- `app/src/main/java/com/aircast/cast/CastSessionCoordinator.kt` - Add PreferencesRepository injection; add attemptAutoConnect() in init
- `app/src/main/java/com/aircast/ui/browser/BrowserToolbar.kt` - Add desktopModeEnabled param and Computer icon
- `app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt` - Pass desktopModeVal/onDesktopModeToggle to BrowserToolbar
- `app/src/main/java/com/aircast/ui/browser/BrowserViewModel.kt` - Add toggleDesktopMode()

## Decisions Made
- `skipIntervalMs` computed as `seconds * 1000L` inside CastViewModel stateIn map — single conversion point, all UI reads Long directly
- `autoResume.value` read as StateFlow snapshot in `recordHistory` — avoids coroutine overhead on each cast event, StateFlow is always current
- auto-connect reconstructs CastDevice with CHROMECAST protocol and port 8009 — only Chromecast devices are persisted via `setSelectedDevice`
- `toggleDesktopMode()` reads `desktopMode.value` (StateFlow snapshot) before negating — no extra coroutine needed

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered
None.

## Next Phase Readiness
- All SYNC-03 dead wires are now live; skip interval, auto-resume, and auto-connect settings have runtime effect
- Desktop mode toolbar icon (SYNC-01) reflects live state from BrowserViewModel
- Phase 2 has 4/4 plans complete, ready for Phase 3 UI Overhaul

## Self-Check: PASSED
- All key files exist on disk
- Commits 32b3742 and b10caac verified in git log

---
*Phase: 02-bug-sweep-settings-sync*
*Completed: 2026-04-04*
