---
phase: 13-local-playback
plan: 02
subsystem: ui
tags: [cast, local-player, exoplayer, navigation, handoff]

requires:
  - phase: 13-01
    provides: LocalPlayerRoute destination + LocalPlayerScreen with startPositionMs support

provides:
  - CastViewModel.castUrl() with startPositionMs param — all cast protocols do delay+seek after handoff
  - CastViewModel.stopForLocalPlayback() — returns current position and stops cast session
  - VideoPickerSheet Play on Phone list item (onPlayLocal callback)
  - CastControlScreen Play on phone TextButton below transport controls

affects:
  - AppNavGraph (already uses LocalPlayerRoute)
  - BrowserScreen (updated call site)

tech-stack:
  added: []
  patterns:
    - "Best-effort seek after cast handoff: delay(2000) then seekTo() — receivers need ~2s to buffer before seeking"
    - "stopForLocalPlayback() pattern: capture position before stop(), return Long for navigation"
    - "Optional callback pattern for VideoPickerSheet: onPlayLocal defaults to null so all existing call sites compile unchanged"

key-files:
  created: []
  modified:
    - app/src/main/java/com/aircast/ui/cast/CastViewModel.kt
    - app/src/main/java/com/aircast/ui/browser/VideoPickerSheet.kt
    - app/src/main/java/com/aircast/ui/cast/CastControlScreen.kt
    - app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt

key-decisions:
  - "AirPlay/DLNA seekTo after handoff uses same delay(2000)+seekTo pattern as Chromecast — both have ICastProtocol.seekTo available"
  - "onPlayLocal shown for every video item (not just when !hasDevice) — always useful as secondary action even when device is selected"
  - "CastControlScreen Play on phone button is enabled only when isSessionActive — no-op guard preventing navigate with empty url"

patterns-established:
  - "Cast handoff seek: delay(2000L) before seekTo() for all protocols"

requirements-completed:
  - PLAY-04

duration: 4min
completed: 2026-03-17
---

# Phase 13 Plan 02: Cast Handoff Bridge Summary

**Bidirectional cast handoff wired: VideoPickerSheet Play on Phone option + CastControlScreen TV-to-phone button + CastViewModel.castUrl startPositionMs param preserving playhead across switches**

## Performance

- **Duration:** 4 min
- **Started:** 2026-03-17T04:06:36Z
- **Completed:** 2026-03-17T04:10:18Z
- **Tasks:** 2
- **Files modified:** 4

## Accomplishments
- `castUrl()` extended with `startPositionMs: Long = 0L` — all three protocols (Chromecast, DLNA, AirPlay) do a best-effort delay+seekTo after stream starts
- `stopForLocalPlayback()` added to CastViewModel — captures current position from Chromecast session or uiState, calls `stop()`, returns Long for caller to pass to LocalPlayerRoute
- VideoPickerSheet now shows a "Play on Phone" list item for every video URL when `onPlayLocal != null` (defaults to null — all existing callers unchanged)
- CastControlScreen has a "Play on phone" TextButton row below the transport controls calling `stopForLocalPlayback()` and navigating to `LocalPlayerRoute` with position

## Task Commits

1. **Task 1: CastViewModel castUrl startPositionMs + stopForLocalPlayback** - `3ea2506` (feat)
2. **Task 2: Play on Phone in VideoPickerSheet + CastControlScreen** - `e4489bd` (feat)

**Plan metadata:** (final commit below)

## Files Created/Modified
- `app/src/main/java/com/aircast/ui/cast/CastViewModel.kt` - castUrl + stopForLocalPlayback + castVia* helpers updated
- `app/src/main/java/com/aircast/ui/browser/VideoPickerSheet.kt` - hasDevice + onPlayLocal params, Play on Phone ListItem, Cast to TV headline
- `app/src/main/java/com/aircast/ui/cast/CastControlScreen.kt` - Play on phone TextButton row + imports
- `app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt` - VideoPickerSheet call site updated with hasDevice + onPlayLocal

## Decisions Made
- `AirPlayProtocol.seekTo()` and `DlnaProtocol.seekTo()` both exist on the ICastProtocol interface — no fallback needed, can call directly after delay
- "Play on Phone" shown for every video item unconditionally when `onPlayLocal != null` (not gated on `!hasDevice`) — the option is useful even when a device is selected, as a secondary action
- `stopForLocalPlayback()` reads `_uiState.value.positionMs` as fallback for non-Chromecast sessions (DLNA/AirPlay update positionMs via the position tick)

## Deviations from Plan

None — plan executed exactly as written. The `seekTo` calls on AirPlay/DLNA were confirmed available before implementation rather than needing the "skip silently" fallback mentioned in the plan.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Phase 13 local playback complete — LocalPlayerScreen (13-01) + handoff bridge (13-02) fully wired
- Both directions work: VideoPickerSheet → LocalPlayerRoute and CastControlScreen → LocalPlayerRoute with position
- Phone-to-TV direction: LocalPlayerScreen needs a "Cast to TV" button — this was out of scope for 13-02 but the infrastructure (castUrl with startPositionMs) is ready

---
*Phase: 13-local-playback*
*Completed: 2026-03-17*
