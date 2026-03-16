---
phase: 08-gesture-remote-polish
plan: 01
subsystem: cast
tags: [media3, dlna, chromecast, volume, seek, coroutines, palette]

# Dependency graph
requires:
  - phase: 04-dlna-protocol
    provides: DlnaProtocol ICastProtocol implementation, DLNACast.getState() confirmed synchronous
  - phase: 03-chromecast-foreground-service
    provides: ChromecastProtocol, ICastProtocol interface, CastViewModel with activeProtocol() dispatch

provides:
  - ICastProtocol.setVolume(Float) and getVolume(): Float? interface methods
  - ChromecastProtocol volume implementation via COMMAND_SET_DEVICE_VOLUME + Player.volume fallback
  - DlnaProtocol volume implementation with cachedVolume field updated from polling loop
  - CastUiState.artworkUrl and CastUiState.volumeLevel fields
  - CastViewModel.seekRelative(Long) using live positionMs
  - CastViewModel.setVolume(Float) routing to active protocol
  - CastViewModel 1-second position tick (startPositionTick) keeping positionMs/durationMs fresh
  - androidx.palette:palette:1.0.0 dependency for ambient Now Playing screen

affects:
  - 08-02-gesture-touchpad
  - 08-03-ambient-now-playing

# Tech tracking
tech-stack:
  added:
    - androidx.palette:palette:1.0.0
  patterns:
    - cachedVolume backing field in DlnaProtocol updated from polling loop, read by ViewModel tick
    - 1-second position tick in CastViewModel polling both protocol volume values
    - COMMAND_SET_DEVICE_VOLUME guard with Player.volume fallback for Chromecast volume control

key-files:
  created: []
  modified:
    - app/build.gradle.kts
    - app/src/main/java/com/aircast/cast/ICastProtocol.kt
    - app/src/main/java/com/aircast/cast/ChromecastProtocol.kt
    - app/src/main/java/com/aircast/cast/DlnaProtocol.kt
    - app/src/main/java/com/aircast/ui/cast/CastViewModel.kt

key-decisions:
  - "DLNACast.setVolume(Int) is suspend — called via scope.launch in DlnaProtocol.setVolume() (confirmed from JAR bytecode)"
  - "ChromecastProtocol.getVolume() falls back to volumeLevel field when deviceInfo range is 0 (instead of returning null) to avoid spurious null propagation"
  - "startPositionTick always runs delay(1_000) regardless of session state — avoids hot loop; session check inside loop skips the update when idle"
  - "DLNA volume sync happens in position tick rather than callback — avoids coupling DlnaProtocol to CastViewModel; keeps DlnaProtocol stateless wrt ViewModel"

patterns-established:
  - "Protocol volume methods: setVolume(Float) clamps to 0..1, caches locally, dispatches to device; getVolume() returns null when session inactive"
  - "CastViewModel tick pattern: single 1-second coroutine reads multiple protocol states per tick, copies all updates in one block per branch"

requirements-completed: []

# Metrics
duration: 8min
completed: 2026-03-16
---

# Phase 8 Plan 01: Gesture Remote Polish — Volume & Seek Foundation Summary

**ICastProtocol volume API + CastViewModel seekRelative/setVolume/position-tick wiring both protocols for gesture touchpad and ambient screen**

## Performance

- **Duration:** 8 min
- **Started:** 2026-03-16T11:33:00Z
- **Completed:** 2026-03-16T11:41:00Z
- **Tasks:** 2
- **Files modified:** 5

## Accomplishments
- Protocol layer extended: ICastProtocol gains setVolume/getVolume; ChromecastProtocol uses COMMAND_SET_DEVICE_VOLUME guard; DlnaProtocol caches volume from polling loop
- CastViewModel extended: seekRelative, setVolume, 1-second position tick; CastUiState gains artworkUrl and volumeLevel
- All 31 unit tests pass, zero compile errors
- androidx.palette dependency added for ambient Now Playing screen (Plan 03)

## Task Commits

1. **Task 1: Add palette dep + volume/seek to ICastProtocol, ChromecastProtocol, DlnaProtocol** - `2c1ae5d` (feat)
2. **Task 2: Extend CastViewModel with seekRelative, setVolume, position tick, volumeLevel state** - `37a771e` (feat)

## Files Created/Modified
- `app/build.gradle.kts` - Added androidx.palette:palette:1.0.0
- `app/src/main/java/com/aircast/cast/ICastProtocol.kt` - Added setVolume(Float) and getVolume(): Float? interface methods
- `app/src/main/java/com/aircast/cast/ChromecastProtocol.kt` - Implemented volume via COMMAND_SET_DEVICE_VOLUME with Player.volume fallback; added volumeLevel backing field
- `app/src/main/java/com/aircast/cast/DlnaProtocol.kt` - Implemented volume via cachedVolume + DLNACast.setVolume(Int); polling loop updates cachedVolume from state.volume
- `app/src/main/java/com/aircast/ui/cast/CastViewModel.kt` - Added artworkUrl/volumeLevel to CastUiState; added seekRelative, setVolume, startPositionTick; added onDeviceVolumeChanged listener; wired tick from connectToService()

## Decisions Made
- `DLNACast.setVolume(Int)` is a suspend function (confirmed via JAR bytecode inspection) — wrapped in `scope.launch` in DlnaProtocol.setVolume()
- ChromecastProtocol.getVolume() falls back to cached `volumeLevel` field when deviceInfo volume range is 0, rather than returning null — avoids spurious null propagation into the position tick
- Volume polling done in CastViewModel's position tick rather than in DlnaProtocol callbacks — keeps DlnaProtocol decoupled from ViewModel

## Deviations from Plan

None — plan executed exactly as written.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Plan 08-02 (GestureTouchpad): can call `castViewModel.seekRelative(offsetMs)` and `castViewModel.setVolume(level)` — both wired and tested
- Plan 08-03 (Ambient Now Playing): can read `uiState.volumeLevel` and `uiState.artworkUrl` from CastUiState; palette dependency available
- No blockers

---
*Phase: 08-gesture-remote-polish*
*Completed: 2026-03-16*

## Self-Check: PASSED
- All 5 source files found
- Both task commits verified (2c1ae5d, 37a771e)
- 08-01-SUMMARY.md created
