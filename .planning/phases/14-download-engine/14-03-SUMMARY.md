---
phase: 14-download-engine
plan: 03
subsystem: ui
tags: [compose, hilt, viewmodel, downloads, room, saf, foreground-service]

# Dependency graph
requires:
  - phase: 14-download-engine plan 01
    provides: Room DB schema (DownloadEntity, SegmentEntity, DownloadDao)
  - phase: 14-download-engine plan 02
    provides: DownloadRepository with enqueue/pause/resume/cancel/retry API and DownloadService
provides:
  - DownloadViewModel exposing downloads StateFlow and all 5 action methods
  - DownloadsScreen with status chip, progress bar, speed/ETA, context-appropriate action buttons
  - DownloadDialog in VideoPickerSheet (filename, segment slider 1-32, SAF folder picker)
  - Downloads tab (index 5) in LibraryScreen
  - BrowserScreen wired to DownloadViewModel + DownloadService start
affects: [LibraryScreen, BrowserScreen, VideoPickerSheet]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "hiltViewModel() in DownloadsScreen — self-contained download VM injection without prop drilling"
    - "Download dialog state lifted to sheet scope — overlays ModalBottomSheet correctly"
    - "resolveFileUri — SAF DocumentFile first, fallback to external files dir for open/share intents"

key-files:
  created:
    - app/src/main/java/com/aircast/ui/downloads/DownloadViewModel.kt
    - app/src/main/java//com/aircast/ui/downloads/DownloadsScreen.kt
  modified:
    - app/src/main/java/com/aircast/ui/browser/VideoPickerSheet.kt
    - app/src/main/java/com/aircast/ui/library/LibraryScreen.kt
    - app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt

key-decisions:
  - "Download dialog state hoisted to VideoPickerSheet scope (not inside LazyColumn items) — ensures AlertDialog overlays the bottom sheet and is not clipped by the LazyColumn"
  - "onDownload callback signature: (url, filename, segmentCount, folderUri) — matches DownloadViewModel.enqueue exactly, no intermediate transformation"
  - "DownloadsScreen injects its own DownloadViewModel via hiltViewModel() — no prop drilling from LibraryScreen, self-contained tab"
  - "resolveFileUri: SAF DocumentFile.fromTreeUri + findFile first; fallback to getExternalFilesDir for downloads without custom folder"

patterns-established:
  - "DownloadItemCard: Card + status-colored SuggestionChip + LinearProgressIndicator + action buttons per status"

requirements-completed: [DL-01, DL-03, DL-05, DL-07, DL-08]

# Metrics
duration: 3min
completed: 2026-03-17
---

# Phase 14 Plan 03: Download UI Summary

**Compose download UI: DownloadViewModel + DownloadsScreen with progress/speed/ETA, Download option in VideoPickerSheet with DownloadDialog, Downloads tab in LibraryScreen**

## Performance

- **Duration:** 3 min
- **Started:** 2026-03-17T03:50:08Z
- **Completed:** 2026-03-17T03:53:20Z
- **Tasks:** 2
- **Files modified:** 5

## Accomplishments
- DownloadViewModel exposes `downloads: StateFlow<List<DownloadEntity>>` and 5 action methods (pause/resume/cancel/retry/enqueue)
- DownloadsScreen renders each download with status chip (color-coded), linear progress bar, speed/ETA text, and status-appropriate action buttons
- Completed downloads have Open (Intent.ACTION_VIEW) and Share (Intent.ACTION_SEND) buttons resolving via SAF or external files dir
- VideoPickerSheet has new `onDownload` parameter and DownloadDialog composable with editable filename, 1-32 segment slider, SAF folder picker
- LibraryScreen has 6 tabs — "Downloads" at index 5 renders DownloadsScreen
- BrowserScreen injects DownloadViewModel, passes onDownload to VideoPickerSheet, starts DownloadService on enqueue

## Task Commits

Each task was committed atomically:

1. **Task 1: DownloadViewModel + DownloadsScreen** - `7662078` (feat)
2. **Task 2: VideoPickerSheet download option + LibraryScreen Downloads tab + nav wiring** - `8164003` (feat)

**Plan metadata:** (created next)

## Files Created/Modified
- `app/src/main/java/com/aircast/ui/downloads/DownloadViewModel.kt` - HiltViewModel with StateFlow + 5 action methods
- `app/src/main/java/com/aircast/ui/downloads/DownloadsScreen.kt` - Full download list screen with DownloadItemCard
- `app/src/main/java/com/aircast/ui/browser/VideoPickerSheet.kt` - Added onDownload param + DownloadDialog composable
- `app/src/main/java/com/aircast/ui/library/LibraryScreen.kt` - Added Downloads tab at index 5
- `app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt` - Injected DownloadViewModel, wired onDownload + DownloadService start

## Decisions Made
- Download dialog state lifted to VideoPickerSheet scope (not inside LazyColumn items block) — AlertDialog must be at Composable root level to overlay ModalBottomSheet correctly
- onDownload signature `(url, filename, segmentCount, folderUri)` maps directly to DownloadRepository.enqueue — caller (BrowserScreen) provides mime type as "video/mp4" since VideoPickerSheet doesn't know the mime type
- DownloadsScreen uses its own hiltViewModel() injection — no prop-drilling through LibraryScreen needed

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Phase 14 (Download Engine) is now complete — all 3 plans shipped
- Full download lifecycle available: trigger from browser, monitor in Library, pause/resume/cancel/retry/open/share
- Ready for Phase 9 bug fixes planning (`/gsd:plan-phase 9`)

---
*Phase: 14-download-engine*
*Completed: 2026-03-17*
