---
phase: 06-casting-downloads-hardening
plan: 03
subsystem: download
tags: [hls, ts-remux, mp4, mediamuxer, mediaextractor, notifications, rate-limiting]

# Dependency graph
requires:
  - phase: 06-01
    provides: CastBar visibility and QueueManager fixes
  - phase: 06-02
    provides: Download dialog file size and WiFi queue label
provides:
  - remuxTsToMp4() in DownloadTaskRunner — TS-to-MP4 remux using platform MediaExtractor/MediaMuxer
  - isHlsUrl() promoted to internal visibility for testability
  - shouldNotifyProgress() in DownloadService — 1-second rate gate for notification updates
  - HlsMp4RemuxerTest — 4 automated tests for isHlsUrl helper
  - NotificationRateLimitTest — 5 automated tests for shouldNotifyProgress helper
affects:
  - phase 07 (Play Store Launch) — download quality now produces valid MP4 files

# Tech tracking
tech-stack:
  added: []
  patterns:
    - Multi-pass MediaExtractor track iteration for correct A/V sync in TS-to-MP4 remux
    - Try-catch fallback on MediaExtractor failure — never loses a download
    - Rate gate via timestamp comparison (lastNotifyMs) before notification post
    - Internal package-level functions for pure logic extracted from Android services — enables JVM testing

key-files:
  created:
    - app/src/test/java/com/aircast/download/HlsMp4RemuxerTest.kt
    - app/src/test/java/com/aircast/download/NotificationRateLimitTest.kt
  modified:
    - app/src/main/java/com/aircast/download/DownloadTaskRunner.kt
    - app/src/main/java/com/aircast/download/DownloadService.kt

key-decisions:
  - "remuxTsToMp4 uses multi-pass (one pass per track) not interleaved — correct A/V sync per research pitfall #1"
  - "Remux failure deletes partial mp4 and falls back to raw TS copy — download is never lost"
  - "isHlsUrl promoted from private to internal — minimal change, enables test-package access without test companion"
  - "shouldNotifyProgress extracted as internal package-level function — pure Kotlin, zero Android deps, directly testable in JVM"
  - "Completion path (stopSelf) not gated by rate limiter — activeDownloads.isEmpty() check happens before rate gate"

patterns-established:
  - "Platform Android API wrappers (MediaExtractor/MediaMuxer) wrapped in try-catch with cleanup in finally"
  - "Pure rate gate logic extracted to testable package-level internal function separate from Android Service lifecycle"

requirements-completed: [DL-02, DL-03]

# Metrics
duration: 8min
completed: 2026-04-04
---

# Phase 06 Plan 03: Casting & Downloads Hardening — TS Remux + Notification Rate Gate Summary

**TS-to-MP4 remux via Android MediaExtractor/MediaMuxer with graceful fallback, plus 1-second notification rate gate preventing UI jank on high-segment-count HLS downloads**

## Performance

- **Duration:** ~8 min
- **Started:** 2026-04-04T20:45:00Z
- **Completed:** 2026-04-04T20:53:10Z
- **Tasks:** 2/2
- **Files modified:** 4

## Accomplishments

- Added `remuxTsToMp4()` to DownloadTaskRunner — multi-pass MediaExtractor/MediaMuxer remux producing real MP4 containers, with try-catch fallback to raw TS copy so no download is ever lost
- Updated `mergeStreamOutput()` to attempt remux for HLS URLs before copying to destination; falls back transparently if MediaExtractor fails to parse the TS file
- Added `shouldNotifyProgress()` as a pure internal function and wired a 1-second rate gate in `observeDownloads()` — completion path always runs unthrottled
- 9 new unit tests (4 HlsMp4RemuxerTest + 5 NotificationRateLimitTest) — all passing, full suite green

## Task Commits

Each task was committed atomically:

1. **Task 1: DL-02 — TS-to-MP4 remux in DownloadTaskRunner** - `20dd2f9` (feat)
2. **Task 2: DL-03 — Notification rate gate in DownloadService** - `6e7a298` (feat)

## Files Created/Modified

- `app/src/main/java/com/aircast/download/DownloadTaskRunner.kt` — Added remuxTsToMp4(), updated mergeStreamOutput() with remux + fallback, promoted isHlsUrl to internal, added MediaExtractor/MediaMuxer/ByteBuffer imports
- `app/src/main/java/com/aircast/download/DownloadService.kt` — Added shouldNotifyProgress() package-level internal function and lastNotifyMs rate gate in observeDownloads()
- `app/src/test/java/com/aircast/download/HlsMp4RemuxerTest.kt` — 4 tests covering isHlsUrl URL pattern matching
- `app/src/test/java/com/aircast/download/NotificationRateLimitTest.kt` — 5 tests covering shouldNotifyProgress boundary conditions

## Decisions Made

- Multi-pass remux (one pass per track) chosen over interleaved approach — avoids A/V sync issues at segment boundaries per research pitfall
- Remux failure path deletes partial mp4 and falls back to raw TS bytes — user always gets a file, never a corrupted empty one
- `isHlsUrl` promoted from `private` to `internal` (package-level) — minimal visibility change, directly importable by same-package tests without needing a companion or `@VisibleForTesting`
- `shouldNotifyProgress` extracted as package-level `internal fun` — pure Kotlin with no Android deps, directly testable in JVM unit tests without mocking NotificationManager or SystemClock

## Deviations from Plan

None — plan executed exactly as written.

## Issues Encountered

None — both tasks compiled and tested cleanly on first attempt.

## Next Phase Readiness

- All 6 download test files (CastBarVisibilityTest, QueueManagerTest, DownloadDialogSizeTest, WifiQueueLabelTest, HlsMp4RemuxerTest, NotificationRateLimitTest) pass
- Phase 06 complete — plans 01-03 all done
- Phase 07 (Play Store Launch) can proceed

---
*Phase: 06-casting-downloads-hardening*
*Completed: 2026-04-04*
