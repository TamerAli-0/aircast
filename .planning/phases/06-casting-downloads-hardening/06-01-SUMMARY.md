---
phase: 06-casting-downloads-hardening
plan: 01
subsystem: casting
tags: [chromecast, exoplayer, media3, coroutines, unit-testing, isAdvancing, protocolActive]

# Dependency graph
requires:
  - phase: 02-bug-sweep-settings-sync
    provides: "protocolActive guard in PlaybackManager — Phase 2 decision being verified here"
  - phase: 01-code-cleanup
    provides: "QueueManager, PlaybackManager, CastSessionManager architecture"
provides:
  - "computeIsSessionActive() internal pure function in PlaybackManager for testability"
  - "CastBarVisibilityTest.kt — 4 tests verifying ghost-state prevention (CAST-01)"
  - "isAdvancing @Volatile guard in QueueManager preventing double-dequeue (CAST-03)"
  - "QueueManagerTest.kt — 4 tests (2 existing + 2 new double-fire tests)"
  - "CAST-02 timing documentation in DeviceDiscoveryRepository.startScan() KDoc"
affects: [07-play-store-launch, future-casting-phases]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Extract-to-pure-function for Android class testability: computeIsSessionActive() extracted from onPlaybackStateChanged to allow JVM unit tests without MediaController"
    - "@Volatile boolean guard with finally-block reset for coroutine idempotency"
    - "Dispatchers.setMain(StandardTestDispatcher) in @Before for testing coroutine code using Main dispatcher"

key-files:
  created:
    - app/src/test/java/com/aircast/cast/CastBarVisibilityTest.kt
  modified:
    - app/src/main/java/com/aircast/cast/PlaybackManager.kt
    - app/src/main/java/com/aircast/queue/QueueManager.kt
    - app/src/test/java/com/aircast/queue/QueueManagerTest.kt
    - app/src/main/java/com/aircast/data/discovery/DeviceDiscoveryRepository.kt

key-decisions:
  - "CAST-01 audit conclusion: Phase 2 protocolActive guard is sufficient for ghost state prevention — Cast SDK fires onSessionEnded before player STATE_ENDED, so isConnected.value is already false when the active computation runs. No RemoteMediaClient.mediaStatus null check needed."
  - "computeIsSessionActive() extracted as internal fun rather than tested via Player.Listener wiring — avoids needing a live MediaController, makes the logic directly testable as a pure function"
  - "QueueManager.Log.d removed (not TAG/companion retained) — android.util.Log is not mockable in JVM unit tests; logging was informational only, not required for correctness"
  - "Dispatchers.setMain(StandardTestDispatcher) used in QueueManagerTest instead of changing QueueManager's scope constructor — minimal invasive change, keeps production code clean"
  - "triggerAdvance() exposed as internal @VisibleForTesting — avoids making private advanceToNext() public, keeps API surface minimal"

patterns-established:
  - "Android class testability: extract logic to internal pure functions when Android framework dependencies (MediaController, Player) block unit testing"
  - "Coroutine guard pattern: @Volatile boolean + finally-reset for preventing duplicate coroutine launches from rapid-fire event sources"

requirements-completed: [CAST-01, CAST-02, CAST-03]

# Metrics
duration: 6min
completed: 2026-04-04
---

# Phase 6 Plan 1: Casting Session Hardening Summary

**Ghost cast bar prevention verified via computeIsSessionActive() pure-function audit; double-dequeue race eliminated with @Volatile isAdvancing guard and finally-block reset in QueueManager**

## Performance

- **Duration:** 6 min
- **Started:** 2026-04-04T20:32:00Z
- **Completed:** 2026-04-04T20:37:51Z
- **Tasks:** 2/2
- **Files modified:** 5

## Accomplishments
- CAST-01 audited and confirmed: Phase 2 protocolActive guard prevents ghost "Now Casting" state without additional mediaStatus null check — Cast SDK session-end callback fires before player state, so isConnected is already false when active is computed
- Created CastBarVisibilityTest.kt with 4 tests covering: no-protocol blocks bar, protocol+READY+media shows bar, STATE_ENDED hides bar, TV power-off ghost state prevented
- CAST-03 fixed: QueueManager.advanceToNext() now has @Volatile isAdvancing guard with finally-block reset — double STATE_ENDED fires dequeue only one item
- QueueManagerTest extended with 2 new tests: double-fire drops second call (queue item not skipped), isAdvancing resets after completion so next STATE_ENDED can advance
- CAST-02 documented: DeviceDiscoveryRepository.startScan() KDoc explains NSD push-callback architecture delivers devices within 2-3s, 5s delay is UI-state-only

## Task Commits

Each task was committed atomically:

1. **Task 1: CastBarVisibilityTest + CAST-01 audit** - `7491fb3` (feat)
2. **Task 2: CAST-03 isAdvancing guard + QueueManagerTest** - `ed1ae54` (feat)

## Files Created/Modified
- `app/src/test/java/com/aircast/cast/CastBarVisibilityTest.kt` - 4 ghost-state and protocol-active tests (CAST-01)
- `app/src/main/java/com/aircast/cast/PlaybackManager.kt` - computeIsSessionActive() extracted, CAST-01 audit KDoc added
- `app/src/main/java/com/aircast/queue/QueueManager.kt` - @Volatile isAdvancing guard, finally reset, triggerAdvance() test helper
- `app/src/test/java/com/aircast/queue/QueueManagerTest.kt` - 2 new double-fire tests, Dispatchers.setMain setup
- `app/src/main/java/com/aircast/data/discovery/DeviceDiscoveryRepository.kt` - CAST-02 timing KDoc on startScan()

## Decisions Made
- CAST-01 guard is sufficient — no additional mediaStatus null check needed (Cast SDK session-end precedes player state callback)
- computeIsSessionActive() extracted as internal fun — pure function enables JVM unit testing without Android dependencies
- triggerAdvance() marked @VisibleForTesting internal — minimal API surface, production access blocked

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Removed android.util.Log.d from advanceToNext() that blocked JVM unit tests**
- **Found during:** Task 2 (QueueManager isAdvancing guard implementation)
- **Issue:** `Log.d(TAG, ...)` call in advanceToNext() throws RuntimeException in JVM unit tests — android.util.Log methods are not mocked by default
- **Fix:** Removed Log.d call and unused TAG constant/companion object. Logging was informational only; guard logic and onAdvance invocation are unaffected.
- **Files modified:** app/src/main/java/com/aircast/queue/QueueManager.kt
- **Verification:** All 4 QueueManagerTest tests pass after removal
- **Committed in:** ed1ae54 (Task 2 commit)

**2. [Rule 1 - Bug] Added Dispatchers.setMain(StandardTestDispatcher) to QueueManagerTest to fix Main dispatcher absence**
- **Found during:** Task 2 (after Log.d fix, second failure)
- **Issue:** QueueManager.scope uses Dispatchers.Main; JVM tests throw IllegalStateException "Dispatchers.Main was accessed when platform dispatcher was absent"
- **Fix:** Added @Before Dispatchers.setMain(testDispatcher) and @After resetMain() to QueueManagerTest
- **Files modified:** app/src/test/java/com/aircast/queue/QueueManagerTest.kt
- **Verification:** All 4 tests pass after fix
- **Committed in:** ed1ae54 (Task 2 commit)

---

**Total deviations:** 2 auto-fixed (both Rule 1 bugs found during test execution)
**Impact on plan:** Both fixes necessary for test correctness. Production QueueManager behavior unchanged — Log.d was informational only, scope dispatcher unchanged.

## Issues Encountered
- JVM unit test environment incompatibilities with Android framework (Log, Dispatchers.Main) required two sequential fixes before QueueManagerTest green phase passed. Both are well-known patterns in Android unit testing.

## Next Phase Readiness
- CAST-01 and CAST-03 requirements satisfied and test-verified
- CAST-02 documented (no automated test possible for device discovery timing)
- Phase 6 Plan 2 can proceed — casting hardening foundation complete

## Self-Check: PASSED

- CastBarVisibilityTest.kt: FOUND
- PlaybackManager.kt: FOUND
- QueueManager.kt: FOUND
- QueueManagerTest.kt: FOUND
- 06-01-SUMMARY.md: FOUND
- Commit 7491fb3: FOUND
- Commit ed1ae54: FOUND

---
*Phase: 06-casting-downloads-hardening*
*Completed: 2026-04-04*
