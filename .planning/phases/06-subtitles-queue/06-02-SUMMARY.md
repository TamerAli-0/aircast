---
phase: 06-subtitles-queue
plan: 02
subsystem: subtitle
tags: [subtitle, srt, vtt, ass, parser, coroutines, unit-tests, junit]

# Dependency graph
requires:
  - phase: 06-01
    provides: SubtitleChannel JSON builders, SubtitleFormat enum, SubtitleTrack model

provides:
  - SubtitleCue data class (startMs, endMs, text)
  - SubtitleStyle data class with defaults and Default companion
  - SubtitleParser: parseSrt(), parseVtt(), parseAss(), srtToVtt() — pure Kotlin
  - SubtitleSyncEngine: 100ms coroutine polling, onCueChange fires only on text change
  - Full unit test suite: SubtitleParserTest, SubtitleSyncEngineTest, SubtitleStyleTest (18 tests)

affects: [06-03, 06-04, 06-05]

# Tech tracking
tech-stack:
  added: [junit:4.13.2 (already in catalog), kotlinx-coroutines-test:1.9.0 (already in catalog)]
  patterns:
    - pure Kotlin subtitle parsing — no external parser libs
    - SubtitleSyncEngine uses coroutine polling with text-diffing to avoid redundant callbacks
    - CAST_LATENCY_BIAS_MS=200 baked into sync engine to compensate CastPlayer position lag

key-files:
  created:
    - app/src/main/java/com/aircast/domain/model/SubtitleCue.kt
    - app/src/main/java/com/aircast/domain/model/SubtitleStyle.kt
    - app/src/main/java/com/aircast/subtitle/SubtitleParser.kt
    - app/src/main/java/com/aircast/subtitle/SubtitleSyncEngine.kt
    - app/src/test/java/com/aircast/subtitle/SubtitleParserTest.kt
    - app/src/test/java/com/aircast/subtitle/SubtitleSyncEngineTest.kt
    - app/src/test/java/com/aircast/subtitle/SubtitleStyleTest.kt
  modified: []

key-decisions:
  - "TestScope.currentTime unavailable in kotlinx-coroutines-test 1.9.0 runTest lambda — used mutable posMs var passed to getPositionMs lambda instead"
  - "SubtitleSyncEngine offsetMs is private set — callers use adjustOffset()/resetOffset() API only"
  - "ASS parser uses dynamic Format field index detection — textIndex computed from Format: line, not hardcoded to index 9"

patterns-established:
  - "SRT parser: split on double newline → find timestamp line → drop prior lines → joinToString remaining"
  - "VTT parser: drop WEBVTT header line → filter NOTE/REGION/STYLE blocks → strip <tag> HTML → same block logic as SRT"
  - "ASS parser: scan for [Events] section → read Format: → split Dialogue: with limit=textIndex+1 → strip {overrides} + convert \\N"
  - "SyncEngine start(): job?.cancel() before new launch → lastCueText diff check → delay(100ms)"

requirements-completed: [SUBT-01, SUBT-02, SUBT-03, SUBT-05, SUBT-06, SUBT-09]

# Metrics
duration: 13min
completed: 2026-03-16
---

# Phase 6 Plan 02: Subtitle Parsing Engine Summary

**Pure Kotlin SRT/VTT/ASS parsers + coroutine sync engine with 100ms polling and text-diff firing, 18 unit tests passing**

## Performance

- **Duration:** 13 min
- **Started:** 2026-03-16T14:20:22Z
- **Completed:** 2026-03-16T14:33:19Z
- **Tasks:** 2/2
- **Files modified:** 7 created

## Accomplishments
- SubtitleParser handles all three subtitle formats with no external libs — SRT (comma timestamps), VTT (dot timestamps + HTML tag strip), ASS (dynamic field index + override tag strip)
- SubtitleSyncEngine coroutine loop polls every 100ms, applies 200ms latency bias, fires callback only when text changes — prevents redundant Cast channel messages
- Full unit test suite: 18 tests across 3 test files covering SUBT-01 through SUBT-03, SUBT-05, SUBT-06, SUBT-09

## Task Commits

Each task was committed atomically:

1. **Task 1: Domain models + SubtitleParser** - `551876e` (feat)
2. **Task 2: SubtitleSyncEngine + unit tests** - `f645f99` (feat)

**Plan metadata:** (docs commit follows)

## Files Created/Modified
- `app/src/main/java/com/aircast/domain/model/SubtitleCue.kt` - data class with startMs/endMs/text
- `app/src/main/java/com/aircast/domain/model/SubtitleStyle.kt` - fontSizeSp/colorHex/bgColorHex/positionY defaults + Default companion
- `app/src/main/java/com/aircast/subtitle/SubtitleParser.kt` - parseSrt/parseVtt/parseAss/srtToVtt
- `app/src/main/java/com/aircast/subtitle/SubtitleSyncEngine.kt` - 100ms polling coroutine, offsetMs API
- `app/src/test/java/com/aircast/subtitle/SubtitleParserTest.kt` - 11 tests (SUBT-01, 02, 03, 09)
- `app/src/test/java/com/aircast/subtitle/SubtitleSyncEngineTest.kt` - 3 tests (SUBT-05)
- `app/src/test/java/com/aircast/subtitle/SubtitleStyleTest.kt` - 4 tests (SUBT-06)

## Decisions Made
- Used mutable `var posMs` passed to `getPositionMs` lambda in sync engine tests — `TestScope.currentTime` is not directly accessible as a property in the `runTest` lambda in `kotlinx-coroutines-test 1.9.0`
- ASS `textIndex` computed dynamically from `Format:` line, not hardcoded — handles non-standard field ordering gracefully

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Fixed SubtitleSyncEngineTest.kt using unavailable TestScope.currentTime**
- **Found during:** Task 2 (unit test compilation)
- **Issue:** Plan's test snippet used `engine.start { currentTime }` — `currentTime` is not a property directly available in `runTest` lambda scope in coroutines-test 1.9.0
- **Fix:** Replaced with `var posMs = 0L` mutable variable captured in closure; manually set `posMs` before advancing virtual time — semantically equivalent, tests all pass
- **Files modified:** app/src/test/java/com/aircast/subtitle/SubtitleSyncEngineTest.kt
- **Verification:** `./gradlew :app:testDebugUnitTest` — 18 tests pass, 0 failures
- **Committed in:** f645f99 (Task 2 commit)

---

**Total deviations:** 1 auto-fixed (Rule 1 — bug in plan's test snippet)
**Impact on plan:** No scope change, tests cover identical behavior. API under test unchanged.

## Issues Encountered
None beyond the `currentTime` fix above.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- SubtitleParser and SubtitleSyncEngine ready to be wired into SubtitleManager (06-03)
- SubtitleChannel (06-01) + SubtitleParser (this plan) + SubtitleSyncEngine (this plan) = complete pipeline for 06-03 to integrate
- Concern: SubtitleSyncEngine.start() uses coroutine scope passed in — caller (ViewModel or Manager) owns lifecycle and must call stop() on cleanup

---
*Phase: 06-subtitles-queue*
*Completed: 2026-03-16*

## Self-Check: PASSED

- SubtitleCue.kt: FOUND
- SubtitleStyle.kt: FOUND
- SubtitleParser.kt: FOUND
- SubtitleSyncEngine.kt: FOUND
- SubtitleParserTest.kt: FOUND
- SubtitleSyncEngineTest.kt: FOUND
- SubtitleStyleTest.kt: FOUND
- Commit 551876e: FOUND
- Commit f645f99: FOUND
