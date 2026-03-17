---
phase: 09-bug-fixes
plan: "01"
subsystem: ui
tags: [browser, compose, url-bar, focus, text-sync]

# Dependency graph
requires:
  - phase: 05-browser-video-detection
    provides: BrowserScreen.kt with URL bar and focus state
provides:
  - URL bar that preserves user input on focus (no clear-on-tap)
  - URL bar that re-syncs to current page URL on unfocus even if currentUrl did not change
affects:
  - browser UX in all future phases

# Tech tracking
tech-stack:
  added: []
  patterns: []

key-files:
  created: []
  modified:
    - app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt

key-decisions:
  - "09-01: URL bar focus no longer calls onUrlTextChanged(\"\") — preserves user text while editing"
  - "09-01: onFocusChanged callback explicitly re-syncs urlText to uiState.currentUrl on unfocus — fixes timing issue where LaunchedEffect(uiState.currentUrl) wouldn't re-fire if currentUrl didn't change during focus"

patterns-established: []

requirements-completed:
  - FIX-01

# Metrics
duration: 1min
completed: 2026-03-17
---

# Phase 9 Plan 01: URL Bar Focus/Sync Bug Fix Summary

**URL bar no longer clears user input on tap; unfocus always re-syncs to current page URL regardless of whether currentUrl changed during editing**

## Performance

- **Duration:** ~1 min
- **Started:** 2026-03-17T02:18:39Z
- **Completed:** 2026-03-17T02:19:50Z
- **Tasks:** 1
- **Files modified:** 1

## Accomplishments
- Removed the `onUrlTextChanged("")` call from `BrowserToolbar`'s `LaunchedEffect(isFocused)` that was aggressively clearing the URL bar on every tap
- Added explicit `urlText = uiState.currentUrl` assignment in the `onFocusChanged` callback to force re-sync on unfocus — fixes timing hole where `LaunchedEffect(uiState.currentUrl)` would not re-fire if `currentUrl` was unchanged during the focused editing period
- URL bar now shows the current page URL on focus (editable), and always shows the current page URL after unfocus

## Task Commits

Each task was committed atomically:

1. **Task 1: Fix URL bar focus clear and unfocus sync** - `0531599` (fix)

**Plan metadata:** (docs commit below)

## Files Created/Modified
- `app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt` - Removed clear-on-focus, added explicit unfocus re-sync

## Decisions Made
- Stayed with the minimal String-based approach (no TextFieldValue migration) — the two-line fix achieves the intended UX without introducing new state types
- Unfocus re-sync is done in the callback rather than in a new LaunchedEffect to avoid any additional recomposition edge cases

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- URL bar sync bug fixed; browser UX stabilized for remaining Phase 9 bug fixes
- No blockers for Phase 9 Plan 02

## Self-Check: PASSED

- `app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt` — FOUND
- Commit `0531599` — FOUND
