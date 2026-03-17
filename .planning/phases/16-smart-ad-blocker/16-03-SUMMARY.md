---
phase: 16-smart-ad-blocker
plan: 03
subsystem: ui
tags: [adblock, datastore, viewmodel, compose, browser]

# Dependency graph
requires:
  - phase: 16-smart-ad-blocker
    provides: AdBlockEngine with shouldBlock/getCosmeticRules, BrowserWebViewClient.currentPageHost, adBlockEnabled hardcoded true in CastWebView

provides:
  - Per-site ad block toggle persisted in DataStore as pipe-separated domain set
  - adBlockDisabledDomains Flow and toggleAdBlock(domain) in PreferencesRepository
  - adBlockEnabled: Boolean in BrowserUiState driven by real disabled-domains state
  - Shield icon (Icons.Filled.Security) in BrowserToolbar — primary tint when on, 40% alpha when off
  - CastWebView receives uiState.adBlockEnabled (replaces hardcoded true from Plan 02)

affects: [browser, adblock, datastore]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - DataStore pipe-separated string set for boolean per-domain flags
    - ViewModel _disabledDomains StateFlow + init collector + updateAdBlockState() re-evaluates on each URL change
    - toggleAdBlock() derives host via Uri.parse + removePrefix("www.") before lookup/storage

key-files:
  created: []
  modified:
    - app/src/main/java/com/aircast/data/datastore/PreferencesRepository.kt
    - app/src/main/java/com/aircast/ui/browser/BrowserViewModel.kt
    - app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt

key-decisions:
  - "Per-site toggle stores domains as pipe-separated string in DataStore (no new DB table, consistent with subtitle domain offsets pattern)"
  - "adBlockEnabled derived in ViewModel from _disabledDomains StateFlow — collector re-evaluates on every domain-set change and on every URL change via onPageChanged"
  - "Shield icon uses Icons.Filled.Security — single icon, primary tint vs 40% alpha onSurface to indicate state without needing two icon drawables"

patterns-established:
  - "Per-domain boolean flags: store as pipe-separated string key, parse to Set<String> in Flow, toggle by add/remove in dataStore.edit"

requirements-completed: [ADBLK-04]

# Metrics
duration: 2min
completed: 2026-03-17
---

# Phase 16 Plan 03: Per-Site Ad Block Toggle Summary

**Shield icon in browser toolbar toggles ad blocking per domain, persisted in DataStore with real-time ViewModel state replacing hardcoded true**

## Performance

- **Duration:** ~2 min
- **Started:** 2026-03-17T04:31:29Z
- **Completed:** 2026-03-17T04:33:24Z
- **Tasks:** 2
- **Files modified:** 3

## Accomplishments
- DataStore persistence for disabled domains using pipe-separated string format
- BrowserViewModel now tracks adBlockEnabled per current URL, updated on navigation and on DataStore changes
- Shield icon added to BrowserToolbar with state-reactive tinting (primary when active, dimmed when disabled for site)
- CastWebView hardcoded `adBlockEnabled = true` replaced with `uiState.adBlockEnabled`

## Task Commits

Each task was committed atomically:

1. **Task 1: Add adblock persistence to PreferencesRepository + ViewModel toggle** - `6e4bc73` (feat)
2. **Task 2: Shield icon in BrowserToolbar + wire adBlockEnabled to CastWebView** - `d73a84f` (feat)

**Plan metadata:** (docs commit below)

## Files Created/Modified
- `app/src/main/java/com/aircast/data/datastore/PreferencesRepository.kt` - Added ADBLOCK_DISABLED_DOMAINS_KEY, adBlockDisabledDomains Flow, toggleAdBlock(domain)
- `app/src/main/java/com/aircast/ui/browser/BrowserViewModel.kt` - Added adBlockEnabled to BrowserUiState, PreferencesRepository injection, _disabledDomains StateFlow, init collector, updateAdBlockState(), toggleAdBlock()
- `app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt` - Icons.Filled.Security import, new BrowserToolbar params (adBlockEnabled/onAdBlockToggle), shield IconButton, CastWebView wired to uiState.adBlockEnabled

## Decisions Made
- Pipe-separated DataStore string for disabled domains — consistent with subtitle domain offsets pattern, no migration needed, lightweight
- updateAdBlockState() called both from init collector (domain-set changes) and from onPageChanged (URL changes) — ensures correct state at all times
- Icons.Filled.Security as single icon, tint-based state indication — simplest approach, no custom drawables needed

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- ADBLK-04 complete: per-site toggle shield icon, DataStore persistence, ViewModel state
- Ad blocker feature set is complete (ADBLK-01 through ADBLK-04): engine loading, network blocking, cosmetic injection, per-site toggle
- Phase 16 is now complete. Ready to plan Phase 9 (Bug Fixes)

---
*Phase: 16-smart-ad-blocker*
*Completed: 2026-03-17*
