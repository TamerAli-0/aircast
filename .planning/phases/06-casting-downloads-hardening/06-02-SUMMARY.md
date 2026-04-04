---
phase: 06-casting-downloads-hardening
plan: 02
subsystem: downloads-ui
tags: [downloads, ui, tdd, file-size, wifi-queue]
dependency_graph:
  requires: []
  provides: [DL-01, DL-04]
  affects: [VideoPickerSheet, DownloadViewModel, DownloadsScreen, BrowserScreen]
tech_stack:
  added: []
  patterns: [pure-function-extraction, StateFlow, TDD-red-green]
key_files:
  created:
    - app/src/test/java/com/aircast/download/DownloadDialogSizeTest.kt
    - app/src/test/java/com/aircast/download/WifiQueueLabelTest.kt
  modified:
    - app/src/main/java/com/aircast/ui/browser/VideoPickerSheet.kt
    - app/src/main/java/com/aircast/ui/downloads/DownloadViewModel.kt
    - app/src/main/java/com/aircast/ui/downloads/DownloadsScreen.kt
    - app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt
decisions:
  - "formatFileSize/computeSizeLabel extracted as internal top-level functions — testable without Android context, no Compose preview dependency"
  - "fileSizeBytes passed as parameter to VideoPickerSheet (not owned internally) — BrowserScreen collects downloadFileSize StateFlow and passes down, keeping composables stateless"
  - "computeStatusLabel extracted as internal top-level function for the same reason — pure Kotlin with DownloadStatus enum (no Android deps)"
  - "WIFI_SENTINEL defined as private const val in DownloadsScreen.kt — single source of truth matching DownloadScheduler sentinel string"
metrics:
  duration_seconds: 337
  completed_date: "2026-04-04"
  tasks_completed: 2
  tasks_total: 2
  files_created: 2
  files_modified: 4
---

# Phase 06 Plan 02: DL-01 and DL-04 UI Enhancements Summary

**One-liner:** File size display in DownloadDialog via HEAD-fetched StateFlow + "Waiting for WiFi" chip in DownloadsScreen using sentinel-based status label extraction.

## Tasks Completed

| Task | Name | Commit | Files |
|------|------|--------|-------|
| 1 | DL-01 — File size in DownloadDialog | b08f647 | VideoPickerSheet.kt, DownloadViewModel.kt, BrowserScreen.kt, DownloadDialogSizeTest.kt |
| 2 | DL-04 — "Waiting for WiFi" status label | 30ea4bf | DownloadsScreen.kt, WifiQueueLabelTest.kt |

## What Was Built

### DL-01: File Size Estimation in DownloadDialog

- `formatFileSize(bytes: Long): String` — pure function formatting bytes to "~X GB/MB/KB/B"
- `computeSizeLabel(fileSizeBytes: Long?): String` — null → "Fetching size...", -1L → "Unknown size", else formatFileSize
- Both are `internal` top-level functions in `VideoPickerSheet.kt` — importable by JVM tests
- `DownloadDialog` now accepts `fileSizeBytes: Long? = null` and renders the size label below the filename field
- `VideoPickerSheet` accepts `fileSizeBytes: Long? = null` and threads it to `DownloadDialog`
- `DownloadViewModel` gains `DownloadTaskRunner` injection, `downloadFileSize: StateFlow<Long?>`, and `fetchDownloadSize(url)` coroutine that resets to null then fetches via HEAD request
- `BrowserScreen` collects `downloadViewModel.downloadFileSize` as state, calls `fetchDownloadSize()` in `onDownloadTapped` (alongside existing `loadPerSiteDefault`), and passes `fileSizeBytes` to `VideoPickerSheet`

### DL-04: "Waiting for WiFi" Status Label

- `computeStatusLabel(status: DownloadStatus, errorMessage: String?): String` — `internal` top-level function in `DownloadsScreen.kt`
- QUEUED + errorMessage == "Waiting for WiFi" → returns "Waiting for WiFi"; otherwise "Queued"
- `WIFI_SENTINEL = "Waiting for WiFi"` private const matches the sentinel written by `DownloadScheduler`
- `DownloadItemCard` now uses `computeStatusLabel(download.status, download.errorMessage)` instead of inline when-expression
- Added WiFi explanation text row: "WiFi required — download will start automatically" shown below card info when QUEUED + sentinel matches

## Test Results

- `DownloadDialogSizeTest`: 5/5 passing
- `WifiQueueLabelTest`: 5/5 passing
- `./gradlew :app:testDebugUnitTest --tests "com.aircast.download.*" -x lint`: BUILD SUCCESSFUL
- `./gradlew :app:compileDebugKotlin -x lint`: BUILD SUCCESSFUL

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Missing `asStateFlow` import in DownloadViewModel**
- **Found during:** Task 1 GREEN phase (first compile run)
- **Issue:** `_downloadFileSize.asStateFlow()` unresolved — `kotlinx.coroutines.flow.asStateFlow` not imported
- **Fix:** Added `import kotlinx.coroutines.flow.asStateFlow`
- **Files modified:** DownloadViewModel.kt
- **Commit:** b08f647 (included in same task commit)

## Self-Check: PASSED
