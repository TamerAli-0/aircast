---
phase: 14-download-engine
plan: "02"
subsystem: download
tags: [okhttp, coroutines, foreground-service, room, saf, range-headers, segments]

requires:
  - phase: 14-01
    provides: DownloadDao, DownloadEntity, SegmentEntity — Room DB layer for the download engine

provides:
  - HttpDownloadTask: coroutine-based single-segment OkHttp downloader with Range header + resume
  - DownloadRepository: public API — enqueue/pause/resume/cancel/retry with max-3 concurrent limit
  - DownloadService: foreground service with persistent progress notification and PAUSE/CANCEL actions
  - Segment merge logic: concatenates .tmp files in order to SAF folder URI or external downloads dir

affects:
  - 14-03-download-ui: will inject DownloadRepository and start DownloadService from UI
  - AppModule: provideDownloadRepository now registered

tech-stack:
  added: []
  patterns:
    - "Parallel segment download: N async{} coroutines per download, awaitAll() to merge"
    - "Resume-safe: FileOutputStream append mode; segment.downloadedBytes offset survives pause/kill"
    - "Speed tracking: 5-second rolling window, DB update throttled to every 2 seconds"
    - "SAF output: DocumentFile.fromTreeUri + createFile for user-selected folder"
    - "Foreground service notification: dao.getAllDownloads() Flow drives notification updates"

key-files:
  created:
    - app/src/main/java/com/aircast/download/HttpDownloadTask.kt
    - app/src/main/java/com/aircast/download/DownloadRepository.kt
    - app/src/main/java/com/aircast/download/DownloadService.kt
  modified:
    - app/src/main/AndroidManifest.xml
    - app/src/main/java/com/aircast/di/AppModule.kt

key-decisions:
  - "Call.await() extension defined inline in HttpDownloadTask — no okhttp3-coroutines dependency needed"
  - "DownloadService uses dao.getAllDownloads() Flow directly (not repository) to observe notification state — decouples service notification lifecycle from repository job lifecycle"
  - "SAF output stream falls back to contentResolver.openFileDescriptor when openOutputStream returns non-FileOutputStream — handles DocumentsProvider quirks"
  - "updateSpeed() uses scope.launch (fire-and-forget) so speed DB write never blocks the segment download coroutine"
  - "pause() resets DOWNLOADING segments to PENDING — ensures resume recalculates from persisted downloadedBytes on next startDownload() call"

patterns-established:
  - "Download directory: com.aircast.download package, separate from domain/data layers"
  - "Segment onProgress callback: passes cumulative bytes since startByte (not total file bytes) — DownloadRepository subtracts seg.startByte to get relative offset for DB"

requirements-completed: [DL-02, DL-03, DL-04, DL-05, DL-06]

duration: 3min
completed: 2026-03-17
---

# Phase 14 Plan 02: Download Engine Core Summary

**Parallel coroutine download engine with OkHttp Range segments, pause/resume via persisted byte offsets, SAF merge, and foreground notification service**

## Performance

- **Duration:** 3 min
- **Started:** 2026-03-17T03:44:05Z
- **Completed:** 2026-03-17T03:47:00Z
- **Tasks:** 2
- **Files modified:** 5

## Accomplishments

- HttpDownloadTask downloads a single byte range to a .tmp file; appends on resume; reports progress every 64KB
- DownloadRepository splits files into N segments, launches parallel async{} coroutines, enforces 3-download max, merges on completion
- DownloadService shows persistent foreground notification (filename, %, KB/s) with PAUSE and CANCEL intent actions; auto-stops when no active downloads remain

## Task Commits

1. **Task 1: HttpDownloadTask — single segment coroutine downloader** - `3f779e8` (feat)
2. **Task 2: DownloadRepository + DownloadService foreground service** - `96e3361` (feat)

## Files Created/Modified

- `app/src/main/java/com/aircast/download/HttpDownloadTask.kt` - Coroutine OkHttp segment downloader; Range header, append FileOutputStream, Call.await() extension
- `app/src/main/java/com/aircast/download/DownloadRepository.kt` - Full download engine: enqueue/pause/resume/cancel/retry, parallel segments, speed window, segment merge
- `app/src/main/java/com/aircast/download/DownloadService.kt` - Foreground service; observes getAllDownloads() Flow for notification; handles PAUSE/CANCEL intents
- `app/src/main/AndroidManifest.xml` - Added POST_NOTIFICATIONS + FOREGROUND_SERVICE_DATA_SYNC permissions; DownloadService entry with foregroundServiceType=dataSync
- `app/src/main/java/com/aircast/di/AppModule.kt` - Added provideDownloadRepository @Singleton binding

## Decisions Made

- No okhttp3-coroutines artifact needed — defined `Call.await()` extension inline.
- DownloadService reads `dao.getAllDownloads()` directly rather than going through repository, which cleanly decouples notification lifecycle from job tracking.
- `pause()` resets DOWNLOADING segment statuses to PENDING so `startDownload()` on resume correctly re-uses persisted `downloadedBytes` as the Range start offset.

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- DownloadRepository is injectable via Hilt (`@Singleton`) and ready for Plan 03 UI wiring
- DownloadService must be started via `Intent(context, DownloadService::class.java)` from the enqueue call site (Plan 03 will do this)
- SAF folder URI comes from the Storage Access Framework folder picker — Plan 03 needs to request folder access and pass the URI to `enqueue()`

---
*Phase: 14-download-engine*
*Completed: 2026-03-17*
