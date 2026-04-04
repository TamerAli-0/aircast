---
phase: 05-video-detection-ad-blocker
plan: 02
subsystem: browser
tags: [geckoview, webextension, contentblocking, ad-blocker, video-detection, hilt]

# Dependency graph
requires:
  - phase: 05-01
    provides: WebExtension assets (manifest.json, background.js, blocked_domains.json) installed in assets/extensions/aircast/

provides:
  - GeckoRuntimeHolder with ensureBuiltIn, ContentBlocking ETP_DEFAULT, MessageDelegate, setAdBlockEnabled()
  - BrowserViewModel wired to GeckoRuntimeHolder — videoDetectedCallback active, toggleAdBlock() calls two-layer sync
  - GeckoRuntimeHolderTest with BROW-03 ContentBlocking assertions GREEN

affects: [06-casting-downloads-hardening, device-verification]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "GeckoRuntimeHolder lazy block: GeckoRuntime.create() → ensureBuiltIn() → onExtensionReady() — extension installs once at runtime creation"
    - "WebExtension port delegate captures extensionPort in onConnect() for later postMessage calls"
    - "Two-layer ad block toggle: runtime.settings.contentBlocking mutation + extensionPort?.postMessage({type:setAdBlock})"
    - "videoDetectedCallback lambda in GeckoRuntimeHolder set by BrowserViewModel in init block"

key-files:
  created: []
  modified:
    - app/src/main/java/com/aircast/ui/browser/GeckoRuntimeHolder.kt
    - app/src/main/java/com/aircast/ui/browser/BrowserViewModel.kt
    - app/src/test/java/com/aircast/ui/browser/GeckoRuntimeHolderTest.kt

key-decisions:
  - "videoDetectedCallback is a nullable lambda var on GeckoRuntimeHolder — BrowserViewModel sets it in init, no circular dependency"
  - "extensionPort captured inside onExtensionReady() via closure, nulled in onDisconnect() — always null-checked before postMessage"
  - "setAdBlockEnabled() called directly (no Handler) since BrowserViewModel.toggleAdBlock() runs on Main dispatcher via viewModelScope"
  - "geckoRuntime: GeckoRuntime kept as BrowserViewModel param (BrowserScreen uses viewModel.geckoRuntime for GeckoWebView) — geckoRuntimeHolder added alongside, not replacing"

patterns-established:
  - "Pattern: GeckoRuntimeHolder as central extension coordinator — installs extension, owns port, owns toggle"
  - "Pattern: videoDetectedCallback set in ViewModel.init — wires runtime detection to UI state flow without circular dependency"

requirements-completed: [BROW-02, BROW-03]

# Metrics
duration: 3min
completed: 2026-04-03
---

# Phase 5 Plan 02: Video Detection & Ad Blocker Wiring Summary

**GeckoRuntimeHolder now installs the WebExtension via ensureBuiltIn, registers a port delegate for video URL detection, adds ContentBlocking ETP_DEFAULT, and exposes setAdBlockEnabled() — BrowserViewModel wires the callback and two-layer toggle.**

## Performance

- **Duration:** 3 min
- **Started:** 2026-04-03T00:00:00Z
- **Completed:** 2026-04-03T00:03:12Z
- **Tasks:** 2/2
- **Files modified:** 3

## Accomplishments
- GeckoRuntimeHolder expanded: ContentBlocking ETP/AT DEFAULT in buildRuntimeSettings(), ensureBuiltIn() call in runtime lazy block, onExtensionReady() wiring MessageDelegate + PortDelegate, setAdBlockEnabled() for two-layer runtime + port sync
- BrowserViewModel wired: geckoRuntimeHolder injected, videoDetectedCallback set in init, toggleAdBlock() calls setAdBlockEnabled() for ContentBlocking + extension sync
- GeckoRuntimeHolderTest: 2 new BROW-03 ContentBlocking assertions added and GREEN alongside existing 3 tests

## Task Commits

Each task was committed atomically:

1. **Test RED: ContentBlocking assertions** - `6556b21` (test)
2. **Task 1: Expand GeckoRuntimeHolder** - `d8d37c0` (feat)
3. **Task 2: Wire BrowserViewModel** - `f2b9532` (feat)

_Note: TDD task 1 has separate RED commit then GREEN implementation commit_

## Files Created/Modified
- `app/src/main/java/com/aircast/ui/browser/GeckoRuntimeHolder.kt` - Added ContentBlocking settings, ensureBuiltIn, onExtensionReady(), videoDetectedCallback var, extensionPort, setAdBlockEnabled()
- `app/src/main/java/com/aircast/ui/browser/BrowserViewModel.kt` - Added geckoRuntimeHolder injection, videoDetectedCallback wiring in init, setAdBlockEnabled() call in toggleAdBlock()
- `app/src/test/java/com/aircast/ui/browser/GeckoRuntimeHolderTest.kt` - Added 2 ContentBlocking ETP and antiTracking assertions

## Decisions Made
- `videoDetectedCallback` is a nullable lambda var on GeckoRuntimeHolder — BrowserViewModel sets it in init, avoids circular dependency (GeckoRuntimeHolder doesn't import BrowserViewModel)
- `extensionPort` captured via closure in `onExtensionReady()`, nulled in `onDisconnect()` — always null-checked before `postMessage`
- `setAdBlockEnabled()` called directly without Handler — BrowserViewModel.toggleAdBlock() runs on Main dispatcher via viewModelScope, so main-thread requirement is satisfied
- Kept `geckoRuntime: GeckoRuntime` in BrowserViewModel constructor unchanged — BrowserScreen accesses `viewModel.geckoRuntime` for GeckoWebView; geckoRuntimeHolder added as a second param for toggle/callback wiring

## Deviations from Plan
None - plan executed exactly as written.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Phase 5 code is complete: WebExtension assets (Plan 01) + runtime wiring (Plan 02)
- On first app launch, GeckoRuntimeHolder will call ensureBuiltIn() and the extension will install
- Video URLs detected by background.js webRequest.onBeforeRequest will flow: port message → onPortMessage → videoDetectedCallback → BrowserViewModel.onVideoDetected() → detectedVideoUrls StateFlow → FAB badge
- Ad block toggle: shield tap → toggleAdBlock() → setAdBlockEnabled() → ContentBlocking mutation + port message to extension
- Device verification needed to confirm real extension install and video detection end-to-end

---
*Phase: 05-video-detection-ad-blocker*
*Completed: 2026-04-03*
