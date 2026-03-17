---
phase: 17-per-site-settings
plan: 03
subsystem: download-pipeline
tags: [download, cookies, per-site, thread-count, viewmodel, compose]

# Dependency graph
requires:
  - phase: 17-per-site-settings
    plan: 01
    provides: SiteSettingsRepository with getSettings(domain)
  - phase: 14-download-engine
    provides: DownloadRepository, DownloadViewModel, VideoPickerSheet, DownloadDialog
provides:
  - Cookie auto-attach in DownloadRepository.enqueue/startDownload/startStreamDownload via buildHeadersWithCookies()
  - Per-site maxThreads default wired into DownloadDialog slider via DownloadViewModel.loadPerSiteDefault()
affects: []

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "android.webkit.CookieManager.getInstance().getCookie() is thread-safe for reads on API 21+ — no main-thread dispatch needed"
    - "onDownloadTapped callback pattern: fires before dialog shows, ViewModel updates StateFlow, recomposition picks up new default"

key-files:
  created: []
  modified:
    - app/src/main/java/com/aircast/download/DownloadRepository.kt
    - app/src/main/java/com/aircast/ui/downloads/DownloadViewModel.kt
    - app/src/main/java/com/aircast/ui/browser/VideoPickerSheet.kt
    - app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt

key-decisions:
  - "CookieManager.getCookie() called directly on IO thread — thread-safe for reads on API 21+, no withContext(Main) dispatch needed"
  - "onDownloadTapped callback (not suspend lambda) chosen to avoid suspend propagation through Compose lambda chain; loadPerSiteDefault() is fast enough that StateFlow updates before dialog renders"
  - "BrowserScreen.kt added to files_modified — two localized additions: defaultSegmentCount collect + two VideoPickerSheet params"

# Metrics
duration: 3min
completed: 2026-03-17
---

# Phase 17 Plan 03: Download Pipeline Cookie + Per-Site Threads Summary

**Cookie auto-attach via CookieManager in DownloadRepository and per-site segment count default wired through DownloadViewModel into DownloadDialog slider**

## Performance

- **Duration:** ~3 min
- **Started:** 2026-03-17T04:46:40Z
- **Completed:** 2026-03-17T04:49:57Z
- **Tasks:** 2
- **Files modified:** 4

## Accomplishments

- `DownloadRepository.buildHeadersWithCookies()` merges fresh WebKit cookies on top of cached browser headers; all three download entry points (`enqueue`, `startDownload`, `startStreamDownload`) now use it
- `DownloadViewModel` injects `SiteSettingsRepository`, exposes `defaultSegmentCount: StateFlow<Int>`, and implements `loadPerSiteDefault(url)` which strips the domain and fetches `maxThreads` (falls back to 8)
- `DownloadDialog` accepts `defaultSegmentCount: Int = 8` parameter; slider `mutableIntStateOf` initializes to this value
- `VideoPickerSheet` accepts `defaultSegmentCount: Int = 8` and `onDownloadTapped: (url: String) -> Unit = {}` — calls `onDownloadTapped` before setting `showDownloadDialog = true`, threads `defaultSegmentCount` into `DownloadDialog`
- `BrowserScreen` collects `defaultSegmentCount` from `DownloadViewModel` and passes both new params to `VideoPickerSheet`

## Task Commits

1. **Task 1: Cookie auto-attach in DownloadRepository** - `850459d` (feat)
2. **Task 2: Per-site thread default in DownloadDialog + DownloadViewModel** - `26f4568` (feat)

## Files Created/Modified

- `app/src/main/java/com/aircast/download/DownloadRepository.kt` - Added `buildHeadersWithCookies()` helper + replaced 3 `getCachedHeaders()` callsites + imported `android.webkit.CookieManager`
- `app/src/main/java/com/aircast/ui/downloads/DownloadViewModel.kt` - Injected `SiteSettingsRepository`, added `defaultSegmentCount` StateFlow, added `loadPerSiteDefault()`
- `app/src/main/java/com/aircast/ui/browser/VideoPickerSheet.kt` - Added `defaultSegmentCount` and `onDownloadTapped` params to `VideoPickerSheet`; added `defaultSegmentCount` param to `DownloadDialog`; calls `onDownloadTapped` on download tap
- `app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt` - Collects `defaultSegmentCount` from `DownloadViewModel`; passes `defaultSegmentCount` and `onDownloadTapped` to `VideoPickerSheet`

## Decisions Made

- `CookieManager.getCookie()` called directly on the IO thread — Android docs confirm reads are thread-safe on API 21+, no main thread dispatch needed. This keeps the helper a simple synchronous function.
- `onDownloadTapped` callback (not suspend) — propagating suspend through the Compose lambda chain would require `rememberCoroutineScope()` inside the composable. The ViewModel's `loadPerSiteDefault()` launches its own coroutine; by the time the dialog renders on the next recomposition the StateFlow has typically already updated.

## Deviations from Plan

None — plan executed exactly as written.

## Issues Encountered

None.

## User Setup Required

None.

## Self-Check: PASSED
