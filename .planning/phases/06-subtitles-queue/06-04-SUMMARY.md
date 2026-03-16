---
phase: 06-subtitles-queue
plan: 04
subsystem: queue
tags: [queue, state-flow, auto-advance, ui, cast]
dependency_graph:
  requires: [06-01]
  provides: [QueueRepository, QueueManager, QueueViewModel, QueueScreen]
  affects: [CastViewModel, CastControlScreen]
tech_stack:
  added: []
  patterns:
    - StateFlow-based in-memory queue (no Room)
    - Singleton QueueRepository with MutableStateFlow<List<QueueItem>>
    - QueueManager with own SupervisorJob scope + onAdvance callback
    - Player.Listener STATE_ENDED hook for auto-advance
    - SwipeToDismissBox (EndToStart) for swipe-to-delete queue items
key_files:
  created:
    - app/src/main/java/com/aircast/queue/QueueRepository.kt
    - app/src/main/java//com/aircast/queue/QueueManager.kt
    - app/src/main/java/com/aircast/queue/QueueViewModel.kt
    - app/src/test/java/com/aircast/queue/QueueRepositoryTest.kt
    - app/src/test/java/com/aircast/queue/QueueManagerTest.kt
  modified:
    - app/src/main/java/com/aircast/ui/queue/QueueScreen.kt (replaced stub)
    - app/src/main/java/com/aircast/ui/cast/CastViewModel.kt (QueueManager wiring + addToQueue)
    - app/src/main/java/com/aircast/ui/cast/CastControlScreen.kt (AddToQueue button)
    - app/build.gradle.kts (test deps)
    - gradle/libs.versions.toml (junit 4.13.2, coroutines-test 1.9.0)
decisions:
  - "[Queue] In-memory StateFlow only — no Room persistence; queue clears on app restart (per plan anti-pattern note)"
  - "[Queue] QueueManager has own SupervisorJob scope — survives ViewModel lifecycle, not leaked to CastViewModel scope"
  - "[Queue] onAdvance callback pattern — avoids circular Hilt dependency between QueueManager and CastViewModel"
  - "[CastViewModel] QueueManager.attach() called in MediaController future callback — guarantees Player is non-null"
metrics:
  duration: 12 min
  completed: 2026-03-16
---

# Phase 6 Plan 04: In-Memory Queue System Summary

StateFlow-based queue with auto-advance on Player.STATE_ENDED, SwipeToDismissBox UI, and QueueManager callback pattern to avoid Hilt circular dependency.

## Tasks Completed

| # | Task | Commit | Key Files |
|---|------|--------|-----------|
| 1 | QueueRepository + QueueManager + unit tests | 6911ba7 | QueueRepository.kt, QueueManager.kt, QueueRepositoryTest.kt, QueueManagerTest.kt |
| 2 | QueueViewModel + QueueScreen UI + CastViewModel wiring | 74bc06c | QueueViewModel.kt, QueueScreen.kt, CastViewModel.kt, CastControlScreen.kt |

## What Was Built

**QueueRepository** — `@Singleton` with `MutableStateFlow<List<QueueItem>>`. Operations: `add(MediaItem)`, `remove(id)`, `move(fromIndex, toIndex)`, `dequeue()`, `peek()`, `clear()`. Positions auto-reindex after every mutation.

**QueueManager** — `@Singleton` with its own `CoroutineScope(SupervisorJob + Dispatchers.Main)`. Attaches a `Player.Listener` that calls `advanceToNext()` on `STATE_ENDED`. Exposes `onAdvance: ((url, title) -> Unit)?` callback — CastViewModel sets this to `castUrl(url, title)` so QueueManager never needs a direct reference to CastViewModel.

**QueueViewModel** — `@HiltViewModel` exposing `queue: StateFlow<List<QueueItem>>` plus `remove`, `move`, `clear` pass-throughs to QueueRepository.

**QueueScreen** — Full replacement of stub. Shows queue count in header with "Clear all" button. Empty state with QueueMusic icon and hint text. Live queue renders as `LazyColumn` with `SwipeToDismissBox` (swipe EndToStart = delete). Each card shows position index, title, URL, and DragHandle icon.

**CastViewModel wiring** — `QueueManager` and `QueueRepository` injected. In `connectToService()` callback: `queueManager.attach(controller)` adds STATE_ENDED listener; `queueManager.onAdvance = { url, title -> castUrl(url, title) }` wires auto-advance. `addToQueue(url, title)` creates a `MediaItem` and calls `queueRepository.add()`.

**CastControlScreen** — `AddToQueue` icon button added to playback controls row. Enabled when `currentUrl` is non-empty. Calls `viewModel.addToQueue(uiState.currentUrl, uiState.currentTitle)`.

## Unit Tests

All 9 tests pass (`BUILD SUCCESSFUL`):

- `QueueRepositoryTest`: add, remove by id, move (reorder), position re-index after remove, dequeue (returns + removes), dequeue on empty (null), clear
- `QueueManagerTest`: onAdvance called with correct url+title, no advance when queue empty

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] CastViewModel had already evolved with HistoryDao + SleepTimerManager**
- **Found during:** Task 2
- **Issue:** CastViewModel.kt had additional fields (historyDao, sleepTimerManager, resumeEntry, historyFlow) added by phases 06-02/06-05 that weren't in the original file referenced by this plan
- **Fix:** Added QueueManager and QueueRepository as two additional constructor parameters after sleepTimerManager — no disruption to existing functionality
- **Files modified:** CastViewModel.kt
- **Commit:** 74bc06c

**2. [Rule 2 - Missing] Test dependencies not in build.gradle.kts**
- **Found during:** Task 1
- **Issue:** No junit or kotlinx-coroutines-test in dependencies — unit tests would not compile
- **Fix:** Added `testImplementation(libs.junit)` and `testImplementation(libs.kotlinx.coroutines.test)` to build.gradle.kts; added version entries to libs.versions.toml
- **Files modified:** app/build.gradle.kts, gradle/libs.versions.toml
- **Commit:** 6911ba7

## Self-Check: PASSED

All created files confirmed present. Both task commits verified in git log.
