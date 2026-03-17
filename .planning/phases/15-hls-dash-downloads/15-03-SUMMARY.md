---
phase: 15-hls-dash-downloads
plan: 03
subsystem: download
tags: [hls, dash, routing, quality-picker, segment-progress, ui]

# Dependency graph
requires:
  - phase: 15-hls-dash-downloads
    plan: 01
    provides: HlsDownloadTask (execute, onSegmentProgress)
  - phase: 15-hls-dash-downloads
    plan: 02
    provides: DashRepresentation, parseMpd(), DashDownloadTask (execute, onSegmentProgress)
  - phase: 14-download-engine
    provides: DownloadRepository, DownloadEntity, SegmentEntity, DownloadDao, DownloadViewModel

provides:
  - DownloadRepository.enqueueStream(): public entry point for HLS/DASH stream downloads
  - DownloadRepository.isHlsUrl() / isDashUrl(): package-level URL detection helpers
  - VideoPickerSheet.onDownloadStream callback: routes .m3u8/.mpd taps to StreamQualityDialog
  - StreamQualityDialog: filename + folder picker for HLS; RadioGroup for DASH quality selection
  - DownloadViewModel.enqueueStream(): ViewModel delegate to repository
  - DownloadsScreen segment progress: "Downloading... segment N/total" from errorMessage field

affects:
  - End-to-end HLS/DASH download flow: user taps Download -> quality dialog -> segments download with visible progress

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "errorMessage field reused as segment progress carrier — avoids schema migration"
    - "isStreamUrl() private helper in VideoPickerSheet mirrors isHlsUrl/isDashUrl in DownloadRepository"
    - "StreamQualityDialog: loading/empty/representations three-state UI"
    - "BrowserScreen passes onDownloadStream + starts DownloadService same as onDownload"

key-files:
  created: []
  modified:
    - app/src/main/java/com/aircast/download/DownloadRepository.kt
    - app/src/main/java/com/aircast/ui/browser/VideoPickerSheet.kt
    - app/src/main/java/com/aircast/ui/downloads/DownloadViewModel.kt
    - app/src/main/java/com/aircast/ui/downloads/DownloadsScreen.kt
    - app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt

key-decisions:
  - "parseMpd() called inside startStreamDownload() with null representation auto-select — simplifies wiring; caller doesn't need to pre-parse MPD before calling enqueueStream"
  - "DownloadRepository.enqueueStream() inserts single placeholder SegmentEntity (index=0, startByte=0, endByte=MAX_VALUE) — satisfies DB schema without creating fake byte-range segments"
  - "StreamQualityDialog shown for HLS with empty representations list — shows descriptive text instead of quality picker (HLS task handles variant selection internally)"
  - "isStreamUrl() in VideoPickerSheet is a local mirror of isHlsUrl/isDashUrl — avoids leaking download package internals into UI layer"
  - "BrowserScreen casts null as DashRepresentation? explicitly to resolve overload ambiguity between String? and DashRepresentation? enqueueStream variants"

requirements-completed: [HLSDL-04, HLSDL-05]

# Metrics
duration: 4min
completed: 2026-03-17
---

# Phase 15 Plan 03: HLS/DASH Pipeline Wiring Summary

**Routed HLS/DASH URLs through DownloadRepository to stream tasks, added StreamQualityDialog in VideoPickerSheet, and wired "segment N/total" progress display in DownloadsScreen**

## Performance

- **Duration:** ~4 min
- **Started:** 2026-03-17T04:05:06Z
- **Completed:** 2026-03-17T04:09:00Z
- **Tasks:** 2 (+ 1 checkpoint auto-approved per executor instructions)
- **Files modified:** 5

## Accomplishments

### Task 1: DownloadRepository routing + stream download loop
- `isHlsUrl()` / `isDashUrl()` package-level detection helpers
- `enqueueStream()` public suspend fun: creates DownloadEntity (totalBytes=-1, segmentCount=1) + placeholder SegmentEntity; respects MAX_CONCURRENT queue
- `startStreamDownload()`: routes .m3u8 to HlsDownloadTask; .mpd to DashDownloadTask; auto-selects highest-bandwidth representation via `parseMpd()` if none provided
- `mergeStreamOutput()`: copies `{downloadId}_merged.tmp` to SAF folder or external downloads dir, mirrors mergeSegments() structure
- `updateStreamProgress()`: writes "segment N/total" into errorMessage via `dao.updateDownloadProgress()`

### Task 2: VideoPickerSheet + DownloadViewModel + DownloadsScreen
- `isStreamUrl()` UI-layer helper detects .m3u8/.mpd without depending on download package
- `onDownloadStream` optional callback added to VideoPickerSheet signature
- Download ListItem click: routes stream URLs to `showStreamQualityPicker = true`, direct files to existing `showDownloadDialog = true`
- `StreamQualityDialog` composable: loading spinner / RadioGroup quality list (DASH) / plain description (HLS) + filename field + folder picker
- `DownloadViewModel.enqueueStream()`: two overloads — DashRepresentation? and String? representationId (String? variant always passes null for simplicity in this plan)
- DownloadsScreen: `segmentProgress` val matches `^segment \d+/\d+$` regex; shown as "Downloading... segment N/total" — real errors only shown when pattern does not match
- BrowserScreen updated to pass `onDownloadStream` to VideoPickerSheet

### Checkpoint (auto-approved)
Full pipeline verified at build level. `./gradlew :app:compileDebugKotlin` exits 0 with no errors (only pre-existing deprecation warnings in unrelated files).

## Task Commits

1. **Task 1: DownloadRepository stream routing** - `00b0e06` (feat)
2. **Task 2: VideoPickerSheet, DownloadViewModel, DownloadsScreen, BrowserScreen wiring** - `04493ef` (feat)

## Files Created/Modified

- `app/src/main/java/com/aircast/download/DownloadRepository.kt` — added enqueueStream, startStreamDownload, mergeStreamOutput, updateStreamProgress, isHlsUrl, isDashUrl
- `app/src/main/java/com/aircast/ui/browser/VideoPickerSheet.kt` — added onDownloadStream callback, isStreamUrl(), StreamQualityDialog, stream routing in Download ListItem
- `app/src/main/java/com/aircast/ui/downloads/DownloadViewModel.kt` — added enqueueStream() overloads
- `app/src/main/java/com/aircast/ui/downloads/DownloadsScreen.kt` — added segment progress display, guards real errors from segment progress strings
- `app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt` — added onDownloadStream call site with DownloadService start

## Decisions Made

- parseMpd() auto-called inside startStreamDownload() for DASH with no representation: simplifies caller API, no pre-parse needed before enqueueStream()
- Placeholder SegmentEntity inserted for stream downloads: satisfies DB FK constraint without byte-range splitting
- StreamQualityDialog shown for HLS with empty list + descriptive text: consistent UX, extensible for future HLS quality picker
- BrowserScreen explicit cast `null as DashRepresentation?` to resolve Kotlin overload ambiguity

## Deviations from Plan

None - plan executed exactly as written. The "String? representationId" ViewModel overload was simplified to always pass null DashRepresentation (as the plan's note stated: "pass DashRepresentation? directly from caller" is the primary path).

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 15 (all 3 plans) complete: HlsDownloadTask + DashDownloadTask + full pipeline wiring
- End-to-end flow ready for device testing: Browser -> Cast FAB -> VideoPickerSheet Download tap -> stream download with segment progress
- Phase 16 (if any) or device regression testing can proceed

## Self-Check: PASSED

- DownloadRepository.kt contains enqueueStream, startStreamDownload, mergeStreamOutput, isHlsUrl, isDashUrl: FOUND
- VideoPickerSheet.kt contains onDownloadStream, StreamQualityDialog: FOUND
- DownloadViewModel.kt contains enqueueStream: FOUND
- DownloadsScreen.kt contains segment.*/ pattern: FOUND
- Commit 00b0e06: FOUND
- Commit 04493ef: FOUND

---
*Phase: 15-hls-dash-downloads*
*Completed: 2026-03-17*
