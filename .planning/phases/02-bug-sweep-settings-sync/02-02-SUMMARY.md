---
phase: 02-bug-sweep-settings-sync
plan: 02
subsystem: downloads
tags: [preferences, datastore, stateflow, coroutines, download-scheduler, viewmodel]

# Dependency graph
requires:
  - phase: 02-bug-sweep-settings-sync
    provides: PreferencesRepository with defaultSegmentCount Flow<Int>, DownloadScheduler with maxConcurrent field

provides:
  - DownloadViewModel.defaultSegmentCount driven by PreferencesRepository (not hardcoded MutableStateFlow(8))
  - DownloadScheduler.enqueueStream uses maxConcurrent field (not DEFAULT_MAX_CONCURRENT constant)
  - DownloadScheduler.enqueue resolves folderUri from prefs before first dao.insertDownload
  - DownloadSchedulerTest with 3 unit tests covering cancel status, concurrency field, folderUri resolution

affects: [03-ui-overhaul, 06-casting-downloads-hardening]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "StateFlow combine pattern: prefs Flow + override MutableStateFlow combined into single StateFlow"
    - "Preference wiring via stateIn(viewModelScope, SharingStarted.Eagerly, default)"

key-files:
  created:
    - app/src/test/java/com/aircast/download/DownloadSchedulerTest.kt
  modified:
    - app/src/main/java/com/aircast/ui/downloads/DownloadViewModel.kt
    - app/src/main/java/com/aircast/download/DownloadScheduler.kt

key-decisions:
  - "DownloadViewModel uses combine(prefsSegmentCount, _segmentOverride) — per-site override can supersede global pref without losing prefs-driven default"
  - "resolvedFolderUri computed before DownloadEntity construction — single insert, no duplicate entity"
  - "enqueueStream concurrency gate unified with enqueue: both use maxConcurrent field from prefs collector"

patterns-established:
  - "Pattern: prefs-driven StateFlow with optional override via MutableStateFlow<T?> + combine"

requirements-completed: [FIX-04, FIX-05, SYNC-02]

# Metrics
duration: 3min
completed: 2026-04-03
---

# Phase 2 Plan 2: Download Settings Sync & Scheduler Bug Fixes Summary

**PreferencesRepository-driven defaultSegmentCount in DownloadViewModel via combine, plus two-bug fix in DownloadScheduler (maxConcurrent field gate, pre-insert folderUri resolution)**

## Performance

- **Duration:** ~3 min
- **Started:** 2026-04-03T05:41:12Z
- **Completed:** 2026-04-03T05:44:14Z
- **Tasks:** 2/2
- **Files modified:** 3 (2 source, 1 test)

## Accomplishments

- DownloadViewModel now reads `defaultSegmentCount` from `PreferencesRepository.defaultSegmentCount` via a `combine`-based StateFlow — users who set a segment count in Settings now see it reflected in the download dialog
- DownloadScheduler.enqueueStream concurrency gate changed from constant `DEFAULT_MAX_CONCURRENT` to field `maxConcurrent` which is populated by the prefs collector in `init`
- DownloadScheduler.enqueue resolves `folderUri` from `defaultFolderUri` pref before the first `dao.insertDownload` — eliminates duplicate entity insert and ensures correct folder from the start
- Added `DownloadSchedulerTest` with 3 unit tests (cancel status, concurrency field, folderUri pre-insert logic)

## Task Commits

Each task was committed atomically:

1. **Task 1: Wire defaultSegmentCount from prefs into DownloadViewModel (SYNC-02)** - `911b167` (feat + test)
2. **Task 2: Fix DownloadScheduler enqueueStream concurrency and folderUri pre-insert** - `41cd5b1` (fix)

**Plan metadata:** (docs commit follows)

## Files Created/Modified

- `app/src/main/java/com/aircast/ui/downloads/DownloadViewModel.kt` - Injected PreferencesRepository; replaced MutableStateFlow(8) with combine-based prefs+override StateFlow
- `app/src/main/java/com/aircast/download/DownloadScheduler.kt` - Fixed enqueueStream to use maxConcurrent field; fixed enqueue to resolve folderUri before first insert
- `app/src/test/java/com/aircast/download/DownloadSchedulerTest.kt` - 3 unit tests for cancel, concurrency gate, folderUri resolution

## Decisions Made

- Used `combine(prefsSegmentCount, _segmentOverride)` pattern so per-site thread override still works — null override means pref value flows through naturally
- Single `resolvedFolderUri` variable computed once before entity construction; removes the stale duplicate `dao.insertDownload(entity.copy(...))` block entirely

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- FIX-04 (cancel sets FAILED), FIX-05 (progress bar guard already existed), SYNC-02 (segment count prefs wiring) all complete
- Download settings are now consistently sourced from PreferencesRepository for both concurrency and segment count
- Phase 2 Plan 3 can proceed
