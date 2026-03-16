---
phase: 04-dlna-protocol
plan: 01
subsystem: cast
tags: [dlna, upnpcast, cast-protocol, kotlin-coroutines, hilt]

# Dependency graph
requires:
  - phase: 03-chromecast-foreground-service
    provides: ICastProtocol interface, ChromecastProtocol reference implementation, CastViewModel structure
  - phase: 02-device-discovery
    provides: SsdpDiscoverySource, CastDevice model, CastProtocol enum

provides:
  - DlnaProtocol.kt — ICastProtocol implementation for DLNA via UPnPCast
  - SsdpDiscoverySource.getDeviceByIp() — Device object cache for IP-based lookup
  - CastViewModel DLNA dispatch — routes castUrl() to DLNA when device.protocol == DLNA
  - HTTPS warning in uiState.error for DLNA devices
  - activeProtocol() — protocol-aware pause/resume/seekTo/stop routing
  - Samsung 2019+ compatibility warning in DeviceCard

affects: [05-browser-js-extraction, 06-custom-cast-receiver, future DLNA subtitle phases]

# Tech tracking
tech-stack:
  added: []  # UPnPCast 1.1.2 already in deps from Phase 2
  patterns:
    - Cache-first protocol: DlnaProtocol looks up Device by IP from SsdpDiscoverySource cache before triggering re-scan
    - activeProtocol() dispatch: CastViewModel routes controls to whichever protocol has isSessionActive == true
    - Internal CoroutineScope on protocols: DlnaProtocol owns its own scope (SupervisorJob + Dispatchers.IO), outliving individual ViewModels
    - Session guard pattern: All control methods (pause/resume/seekTo/stop) guard with _isSessionActive check

key-files:
  created:
    - app/src/main/java/com/aircast/cast/DlnaProtocol.kt
  modified:
    - app/src/main/java/com/aircast/data/discovery/SsdpDiscoverySource.kt
    - app/src/main/java/com/aircast/ui/cast/CastViewModel.kt
    - app/src/main/java/com/aircast/ui/devices/DevicesScreen.kt

key-decisions:
  - "DLNACast.getState() is synchronous (not suspend) — plan described it as suspend; called directly in polling loop"
  - "DLNACast.Device is a nested class (DLNACast.Device) not a top-level class — deviceCache typed accordingly"
  - "DlnaProtocol uses internal CoroutineScope not viewModelScope — protocol survives ViewModel recreation"

patterns-established:
  - "Protocol-owned scope: @Singleton protocols hold their own CoroutineScope(SupervisorJob + Dispatchers.IO)"
  - "Cache-first device lookup: SsdpDiscoverySource.getDeviceByIp() checked before any re-scan"
  - "activeProtocol() pattern: CastViewModel routes all controls based on which protocol has active session"

requirements-completed: []

# Metrics
duration: 3min
completed: 2026-03-16
---

# Phase 4 Plan 1: DLNA Protocol Summary

**DlnaProtocol.kt implementing ICastProtocol via UPnPCast with cache-first device lookup, HTTPS warning, and Samsung compatibility banner in DevicesScreen**

## Performance

- **Duration:** 3 min
- **Started:** 2026-03-16T13:06:35Z
- **Completed:** 2026-03-16T13:09:32Z
- **Tasks:** 3
- **Files modified:** 4 (1 created, 3 modified)

## Accomplishments
- DlnaProtocol.kt: full ICastProtocol implementation with play/pause/resume/seekTo/stop, session guard pattern, and progress polling
- SsdpDiscoverySource: @Volatile deviceCache populated after scan(), getDeviceByIp() for zero-rescan casting
- CastViewModel: DLNA dispatch branch in castUrl(), HTTPS warning, activeProtocol() routing all controls
- DevicesScreen: Samsung 2019+ DLNA compatibility warning shown in DeviceCard when applicable

## Task Commits

Each task was committed atomically:

1. **Task 1: DlnaProtocol + SsdpDiscoverySource device cache** - `166a644` (feat)
2. **Task 2: CastViewModel DLNA dispatch + protocol-aware controls** - `0b19f7a` (feat)
3. **Task 3: Samsung DLNA compatibility warning in DeviceCard** - `7e628ac` (feat)

**Plan metadata:** `(pending)` (docs: complete plan)

## Files Created/Modified
- `app/src/main/java/com/aircast/cast/DlnaProtocol.kt` — @Singleton ICastProtocol for DLNA via UPnPCast; cache-first play(); progress polling loop; session guards throughout
- `app/src/main/java/com/aircast/data/discovery/SsdpDiscoverySource.kt` — Added @Volatile deviceCache, populated in scan(), exposed via getDeviceByIp(ip)
- `app/src/main/java/com/aircast/ui/cast/CastViewModel.kt` — Injected DlnaProtocol; added _selectedDevice + selectDevice(); DLNA branch in castUrl(); activeProtocol() for control dispatch
- `app/src/main/java/com/aircast/ui/devices/DevicesScreen.kt` — Samsung DLNA warning text in DeviceCard

## Decisions Made

- **DLNACast.getState() is synchronous:** The plan described calling it in a polling loop — verified from bytecode that it returns `DLNACast.State` directly (not suspend). Called directly in the while loop without await, which is correct.
- **DLNACast.Device is a nested class:** The plan referenced `com.yinnho.upnpcast.Device` but the actual type is `DLNACast.Device` (nested class). deviceCache and getDeviceByIp typed as `DLNACast.Device` accordingly.
- **DlnaProtocol uses its own CoroutineScope:** Protocol is @Singleton and outlives individual ViewModels, so an internal `CoroutineScope(SupervisorJob() + Dispatchers.IO)` is appropriate, not viewModelScope.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Corrected Device type reference from top-level to nested class**
- **Found during:** Task 1 (DlnaProtocol.kt creation)
- **Issue:** Plan specified `com.yinnho.upnpcast.Device` but the actual class is `DLNACast.Device` (nested inner class of DLNACast)
- **Fix:** Used `DLNACast.Device` throughout DlnaProtocol.kt and in SsdpDiscoverySource.deviceCache type
- **Files modified:** DlnaProtocol.kt, SsdpDiscoverySource.kt
- **Verification:** `./gradlew :app:compileDebugKotlin` — BUILD SUCCESSFUL
- **Committed in:** `166a644` (Task 1 commit)

---

**Total deviations:** 1 auto-fixed (Rule 1 — wrong type reference from plan using unverified API)
**Impact on plan:** Required for correct compilation. No scope creep.

## Issues Encountered
None beyond the type correction above.

## User Setup Required
None — no external service configuration required.

## Next Phase Readiness
- DlnaProtocol fully integrated alongside ChromecastProtocol
- CastViewModel now dispatches to the correct protocol automatically based on selected device
- Phase 5 (Browser JS extraction) can proceed — it calls castUrl() which routes to either protocol transparently
- Phase 6 (Custom cast receiver) may need to call selectDevice() before castUrl() if it controls device selection UI

## Self-Check: PASSED

All files verified present. All task commits verified in git log.

---
*Phase: 04-dlna-protocol*
*Completed: 2026-03-16*
