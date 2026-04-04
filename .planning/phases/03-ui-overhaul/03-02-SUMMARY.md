---
phase: 03-ui-overhaul
plan: "02"
subsystem: ui/library
tags: [compose, library, carousel, ux, ui-overhaul]
dependency_graph:
  requires: []
  provides: [LibraryScreen-carousel, LibrarySectionRow, MediaCard, ContinueWatchingCard, DownloadProgressCard]
  affects: [AppNavGraph, LibraryRoute]
tech_stack:
  added: []
  patterns: [LazyColumn-sections, LibraryCarousel, hiltViewModel-multi-inject, conditional-section-hide]
key_files:
  created:
    - app/src/main/java/com/aircast/ui/library/LibrarySectionRow.kt
    - app/src/main/java/com/aircast/ui/library/MediaCard.kt
    - app/src/test/java/com/aircast/ui/library/LibrarySectionVisibilityTest.kt
  modified:
    - app/src/main/java/com/aircast/ui/library/LibraryScreen.kt
decisions:
  - "DownloadProgressCard computes progress from downloadedBytes/totalBytes — DownloadEntity has no progressPercent field"
  - "LocalMediaItem import is com.aircast.localmedia.LocalMediaItem (top-level, not nested in repository class)"
  - "IptvViewModel.channels returns emptyList when no playlist selected — section correctly hidden by default"
  - "AppNavGraph call site passes castViewModel explicitly — new signature accepts it as first param with hiltViewModel() default"
metrics:
  duration_seconds: 212
  tasks_completed: 3
  tasks_total: 3
  files_created: 3
  files_modified: 1
  completed_date: "2026-04-03"
---

# Phase 3 Plan 2: Library Screen Carousel Redesign Summary

**One-liner:** LazyColumn with 5 conditional section carousels (Continue Watching, Downloads, Local Media, IPTV, NAS) replaces the tab-based LibraryScreen, using MediaCard/ContinueWatchingCard/DownloadProgressCard composables.

## Tasks Completed

| Task | Name | Commit | Files |
|------|------|--------|-------|
| 1 | LibrarySectionVisibilityTest (TDD Wave 0) | 627d873 | LibrarySectionVisibilityTest.kt (created) |
| 2 | Create LibrarySectionRow.kt and MediaCard.kt | 8a3a497 | LibrarySectionRow.kt, MediaCard.kt (created) |
| 3 | Rewrite LibraryScreen.kt with LazyColumn | 3e85502 | LibraryScreen.kt (replaced) |

## What Was Built

**LibrarySectionRow.kt** — Two composables:
- `LibrarySectionHeader(title, onSeeAll)` — Row with `titleMedium` title + "See All" TextButton in `primary` color
- `LibraryCarousel<T>(items, content)` — Generic `LazyRow` with 16dp start/end padding and 8dp item spacing

**MediaCard.kt** — Three composables:
- `MediaCard(thumbnailUrl, title, subtitle, modifier, bottomOverlay)` — 160x100dp card with Coil `AsyncImage` (surfaceVariant placeholder/error), title/subtitle overlay at bottom with scrim, optional `BoxScope` slot for progress indicators
- `ContinueWatchingCard(entry, onClick)` — MediaCard with resume progress bar (progress estimated as `progressMs / 7200000`, capped at 0.95)
- `DownloadProgressCard(entity)` — MediaCard with download progress bar computed from `downloadedBytes / totalBytes`

**LibraryScreen.kt** (rewritten):
- Removed: `ScrollableTabRow`, `HistoryTabContent`, `HistoryCard`, embedded screen imports
- Added: 5 `hiltViewModel()` injections (CastViewModel, DownloadViewModel, LocalMediaViewModel, IptvViewModel, SmbViewModel)
- Layout: `LazyColumn` with 5 `if (items.isNotEmpty())` section blocks + full-screen empty state when all sections empty
- Empty state copy: "Nothing here yet" / "Browse a site and save videos, or add IPTV channels in Settings."

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Fixed unused LocalMediaItem import causing compile error**
- **Found during:** Task 2
- **Issue:** Plan template imported `com.aircast.localmedia.LocalMediaRepository.LocalMediaItem` but `LocalMediaItem` is defined at top-level in `com.aircast.localmedia` (not nested). The import was also unused in MediaCard.kt since it's consumed in LibraryScreen.kt directly.
- **Fix:** Removed unused import entirely from MediaCard.kt; LibraryScreen.kt accesses LocalMediaItem via the ViewModel's StateFlow type without explicit import.
- **Files modified:** MediaCard.kt
- **Commit:** 8a3a497

**2. [Rule 1 - Bug] Fixed DownloadProgressCard field names**
- **Found during:** Task 2
- **Issue:** Plan template used `entity.title` and `entity.progressPercent` / `entity.speedBps` but `DownloadEntity` has `filename`, `downloadedBytes`, `totalBytes` — no `title` or `progressPercent` fields.
- **Fix:** Used `entity.filename`, computed `progressFraction = downloadedBytes.toFloat() / totalBytes`
- **Files modified:** MediaCard.kt
- **Commit:** 8a3a497

**3. [Rule 1 - Bug] Fixed ContinueWatchingCard invalid nested let{} pattern**
- **Found during:** Task 2
- **Issue:** Plan template contained a `let {}` invocation that is not valid Compose. Used the corrected pattern from the plan's own fix note.
- **Fix:** Used direct `MediaCard(modifier = modifier.clickable(onClick = onClick))` pattern.
- **Files modified:** MediaCard.kt
- **Commit:** 8a3a497

## Verification

- `./gradlew :app:testDebugUnitTest --tests "com.aircast.ui.library.LibrarySectionVisibilityTest"` — PASS (6/6)
- `./gradlew :app:compileDebugKotlin` — BUILD SUCCESSFUL, zero errors
- `grep "ScrollableTabRow" LibraryScreen.kt` — no output (removed)
- `grep "LazyColumn" LibraryScreen.kt` — confirmed present

## Self-Check: PASSED

All files present on disk. All commits found in git log (627d873, 8a3a497, 3e85502).
