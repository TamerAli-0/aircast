---
phase: 06-subtitles-queue
plan: 05
subsystem: database, ui
tags: [room, history, sleep-timer, coroutines, compose, stateflow]

# Dependency graph
requires:
  - phase: 06-01
    provides: SubtitleChannel, CastOptionsProvider, NanoHTTPD

provides:
  - HistoryDao.findByVideoUrl() and updateProgress() — resume queries on existing table (no migration)
  - SleepTimerManager — coroutine-based countdown with start/cancel/remainingMs StateFlow
  - CastViewModel history recording on castUrl() and progress save on stop()
  - LibraryScreen — real LazyColumn history list replacing Phase 1 stub
  - CastControlScreen — sleep timer button with 4 presets + countdown badge + resume AlertDialog
  - SleepTimerTest (3 unit tests QUEUE-05/06 + remainingMs), HistoryDaoTest (instrumented)

affects: [07-performance, 08-polish]

# Tech tracking
tech-stack:
  added:
    - androidx.room:room-testing:2.7.1 (testImplementation + androidTestImplementation)
    - androidx.test:runner:1.6.2 (androidTestImplementation)
    - androidx.test.ext:junit:1.2.1 (androidTestImplementation)
  patterns:
    - SleepTimerManager uses pure coroutine delay ticks (not System.currentTimeMillis) for testability with advanceTimeBy
    - HistoryDao uses UPDATE query for progress saves, INSERT REPLACE for new entries (UUID PK prevents accidental upsert)
    - CastViewModel history-check on castUrl() is fire-and-forget launch — does not block cast start

key-files:
  created:
    - app/src/main/java/com/aircast/queue/SleepTimerManager.kt
    - app/src/test/java/com/aircast/queue/SleepTimerTest.kt
    - app/src/androidTest/java/com/aircast/data/db/HistoryDaoTest.kt
  modified:
    - app/src/main/java/com/aircast/data/db/HistoryDao.kt
    - app/src/main/java/com/aircast/ui/cast/CastViewModel.kt
    - app/src/main/java/com/aircast/ui/library/LibraryScreen.kt
    - app/src/main/java/com/aircast/ui/cast/CastControlScreen.kt
    - app/build.gradle.kts
    - gradle/libs.versions.toml

key-decisions:
  - "SleepTimerManager uses delay-tick countdown (not System.currentTimeMillis endTime) so advanceTimeBy in unit tests works correctly"
  - "HistoryDaoTest placed in androidTest/ not test/ — Room in-memory DB requires Android runtime (ApplicationProvider)"
  - "historyFlow exposed directly from CastViewModel (not a LibraryViewModel) to avoid cross-ViewModel coupling in LibraryScreen"

patterns-established:
  - "Pattern: Sleep timer as @Singleton injected into ViewModel — timer survives config change, ViewModel controls scope"
  - "Pattern: Resume dialog via StateFlow<HistoryEntry?> in ViewModel — null = hidden, non-null = show dialog"
  - "Pattern: formatMs() private helper in each screen file — no shared util to keep files self-contained"

requirements-completed: [QUEUE-03, QUEUE-04, QUEUE-05, QUEUE-06]

# Metrics
duration: 25min
completed: 2026-03-16
---

# Phase 06 Plan 05: History Resume + Sleep Timer Summary

**HistoryDao resume queries + SleepTimerManager coroutine countdown + LibraryScreen real history list + CastControlScreen sleep timer with countdown badge and resume AlertDialog**

## Performance

- **Duration:** ~25 min
- **Started:** 2026-03-16T00:00:00Z
- **Completed:** 2026-03-16
- **Tasks:** 2 (checkpoint skipped per instructions)
- **Files modified:** 7

## Accomplishments

- Added `findByVideoUrl()` and `updateProgress()` to `HistoryDao` — no Room migration needed (pure query methods)
- Created `SleepTimerManager` with coroutine-based countdown, fixed testability issue using delay-ticks instead of wall-clock (all 3 unit tests pass)
- `CastViewModel` now records history on `castUrl()`, saves progress on `stop()`, exposes `resumeEntry` StateFlow for UI, and wires `startSleepTimer`/`cancelSleepTimer`
- `LibraryScreen` replaced stub with real LazyColumn of `HistoryEntry` cards showing title, "Stopped at X:XX" progress, cast-again and delete buttons
- `CastControlScreen` has sleep timer button in top bar with 15/30/45/60 min dropdown, countdown badge overlay, and resume AlertDialog when video has prior progress

## Task Commits

1. **Task 1: HistoryDao + SleepTimerManager + CastViewModel history recording** - `450771c` (feat)
2. **Task 2: LibraryScreen history + CastControlScreen sleep timer + resume dialog** - `871ce6f` (feat)

## Files Created/Modified

- `app/src/main/java/com/aircast/data/db/HistoryDao.kt` - Added findByVideoUrl() and updateProgress()
- `app/src/main/java/com/aircast/queue/SleepTimerManager.kt` - New: coroutine countdown with start/cancel/remainingMs StateFlow
- `app/src/main/java/com/aircast/ui/cast/CastViewModel.kt` - Injected HistoryDao + SleepTimerManager, added history recording + resume + sleep timer controls
- `app/src/main/java/com/aircast/ui/library/LibraryScreen.kt` - Replaced stub with real history list
- `app/src/main/java/com/aircast/ui/cast/CastControlScreen.kt` - Added Timer icon button + DropdownMenu + countdown Badge + resume AlertDialog
- `app/src/test/java/com/aircast/queue/SleepTimerTest.kt` - New: 3 JVM unit tests (QUEUE-05/06 + remainingMs decreases)
- `app/src/androidTest/java/com/aircast/data/db/HistoryDaoTest.kt` - New: 3 instrumented tests (QUEUE-03/04)
- `app/build.gradle.kts` - Added room-testing, androidx.test.runner, ext.junit
- `gradle/libs.versions.toml` - Added androidxTestRunner, androidxTestExtJunit versions + library refs

## Decisions Made

- `SleepTimerManager` uses pure `delay()` ticks instead of `System.currentTimeMillis()` endTime — wall-clock doesn't advance in coroutine test scheduler, this makes `advanceTimeBy` work correctly in unit tests
- `HistoryDaoTest` placed in `androidTest/` not `test/` — Room in-memory DB via `Room.inMemoryDatabaseBuilder` requires `ApplicationProvider.getApplicationContext()` which needs Android runtime
- `historyFlow` exposed directly from `CastViewModel` rather than creating a separate `LibraryViewModel` — avoids cross-ViewModel coupling, LibraryScreen already gets `CastViewModel` via `hiltViewModel()`

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] SleepTimerManager used System.currentTimeMillis() causing unit test failures**
- **Found during:** Task 1 (SleepTimerTest verification)
- **Issue:** Original implementation computed `remaining = endTime - System.currentTimeMillis()` every loop iteration. In `runTest`, `advanceTimeBy` advances the coroutine scheduler virtual clock but not `System.currentTimeMillis()`, so `remaining` never decreased and the timer never fired
- **Fix:** Replaced wall-clock approach with accumulating delay-ticks: `var remaining = durationMs` decremented by `tick` after each `delay(tick)` call — purely coroutine-virtual-time-based
- **Files modified:** `app/src/main/java/com/aircast/queue/SleepTimerManager.kt`
- **Verification:** `./gradlew :app:testDebugUnitTest` — BUILD SUCCESSFUL, all 3 SleepTimerTest tests pass
- **Committed in:** `450771c` (Task 1 commit)

---

**Total deviations:** 1 auto-fixed (Rule 1 - bug)
**Impact on plan:** Fix was necessary for test correctness. No scope creep. Production behavior is identical (coroutine delay is still accurate in real usage).

## Issues Encountered

- KSP `FirDeclaration was not found` error on first build attempt after Task 2 — stale incremental cache. Resolved with `./gradlew :app:clean && ./gradlew :app:assembleDebug`.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 6 plan 05 complete — all 5 plans of Phase 6 (subtitles + queue) implemented
- Checkpoint task skipped per user instructions — user can verify on device: cast history, resume dialog, sleep timer countdown
- Phase 7 (performance) can begin; no blockers from this plan

---
*Phase: 06-subtitles-queue*
*Completed: 2026-03-16*
