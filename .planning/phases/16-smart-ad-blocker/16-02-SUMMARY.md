---
phase: 16-smart-ad-blocker
plan: 02
subsystem: ui
tags: [adblock, webview, kotlin, android, browser]

requires:
  - phase: 16-01
    provides: AdBlockEngine singleton with shouldBlock() and getCosmeticRules() APIs

provides:
  - BrowserScreen wired to AdBlockEngine for network-level domain blocking
  - Cosmetic CSS injection on page load to hide ad DOM elements
  - Non-gesture popup and redirect blocking via shouldOverrideUrlLoading + onCreateWindow
  - currentPageHost field on BrowserWebViewClient for first-party checks on background threads
affects:
  - 16-03 (will add adBlockEnabled toggle UI wired to uiState)

tech-stack:
  added: []
  patterns:
    - "currentPageHost @Volatile field on WebViewClient updated in onPageStarted — avoids capturing stale Compose state on background threads"
    - "CSS injection via _aircast_adblock_style element in onPageFinished — idempotent style node reuse pattern"
    - "Non-gesture guard: hasGesture()/isUserGesture checks before blocking navigations and popups"

key-files:
  created: []
  modified:
    - app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt
    - app/src/main/java/com/aircast/ui/browser/BrowserWebViewClient.kt

key-decisions:
  - "currentPageHost field on BrowserWebViewClient (not pageHostProvider lambda) — eliminates stale Compose state capture on shouldInterceptRequest background thread"
  - "adBlockEnabled hardcoded true in CastWebView call — Plan 03 will wire it to uiState toggle"
  - "Non-gesture-only popup blocking — isUserGesture false means JS-triggered popup (ad), not user tap"

patterns-established:
  - "AdBlockEngine init via LaunchedEffect(Unit) + Dispatchers.IO — file loading off main thread at BrowserScreen entry"
  - "CSS injection uses simple string escaping (replace backslash/quote/newline) — no serialization dependency needed"

requirements-completed: [ADBLK-02, ADBLK-03, ADBLK-05]

duration: 8min
completed: 2026-03-17
---

# Phase 16 Plan 02: Smart Ad Blocker — Engine Wiring Summary

**AdBlockEngine wired into BrowserScreen with network-level blocking, cosmetic CSS injection, and non-gesture popup/redirect guards replacing the hardcoded AD_DOMAINS stub**

## Performance

- **Duration:** ~8 min
- **Started:** 2026-03-17T04:26:41Z
- **Completed:** 2026-03-17T04:34:00Z
- **Tasks:** 2
- **Files modified:** 2

## Accomplishments
- Removed hardcoded AD_DOMAINS set + isAdUrl() stub, replaced with AdBlockEngine.shouldBlock()
- CSS cosmetic injection on onPageFinished injects `_aircast_adblock_style` element hiding ad DOM selectors
- shouldOverrideUrlLoading blocks non-gesture redirects to ad domains (hasGesture() guard preserves user clicks)
- onCreateWindow blocks non-gesture popup windows (isUserGesture guard preserves user-initiated windows)
- currentPageHost @Volatile field added to BrowserWebViewClient, set in onPageStarted — clean background-thread-safe first-party check

## Task Commits

Each task was committed atomically:

1. **Task 1: Wire AdBlockEngine into BrowserScreen.kt** - `ded52f2` (feat)
2. **Task 2: Add shouldOverrideUrlLoading to BrowserWebViewClient base class** - `eba063b` (feat)

**Plan metadata:** TBD (docs commit)

## Files Created/Modified
- `app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt` - AD_DOMAINS removed; AdBlockEngine init + blocking + CSS injection + popup guard wired
- `app/src/main/java/com/aircast/ui/browser/BrowserWebViewClient.kt` - currentPageHost field + onPageStarted update

## Decisions Made
- Used `currentPageHost` field on BrowserWebViewClient instead of `pageHostProvider` lambda closure — captures current page host at onPageStarted time on the main thread, then reads it from background shouldInterceptRequest thread via @Volatile. This avoids capturing potentially stale Compose StateFlow state via a lambda closure.
- `adBlockEnabled` hardcoded to `true` in the CastWebView call site for now — Plan 03 will connect it to a toggle in uiState.
- Non-gesture popup blocking is intentionally broad: any JS-triggered popup (isUserGesture=false) while adBlockEnabled is blocked outright, not just ad-domain popups. This is correct behavior — legitimate sites rarely open popups without user interaction.

## Deviations from Plan

None - plan executed exactly as written. Task 2 noted that pageHostProvider lambda should be replaced by currentPageHost field; this was already incorporated into Task 1's implementation (no pageHostProvider was ever added — currentPageHost was used directly from the start).

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- AdBlockEngine is fully active (hardcoded true) — domain blocking, CSS injection, popup blocking all live
- Plan 03 needs to: add adBlockEnabled to BrowserUiState, wire toggle button in BrowserToolbar, pass adBlockEnabled from uiState to CastWebView
- No blockers for Plan 03

---
*Phase: 16-smart-ad-blocker*
*Completed: 2026-03-17*

## Self-Check: PASSED

- FOUND: app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt
- FOUND: app/src/main/java/com/aircast/ui/browser/BrowserWebViewClient.kt
- FOUND: .planning/phases/16-smart-ad-blocker/16-02-SUMMARY.md
- FOUND commit: ded52f2 (feat: wire AdBlockEngine into BrowserScreen)
- FOUND commit: eba063b (feat: add currentPageHost to BrowserWebViewClient)
