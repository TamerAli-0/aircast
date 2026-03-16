---
phase: 02-device-discovery
plan: 04
subsystem: ui
tags: [compose, hilt, viewmodel, stateflow, glassmorphism, dlna, upnpcast]

# Dependency graph
requires:
  - phase: 02-03
    provides: DeviceDiscoveryRepository with startScan/stopScan/addManualDevice/startKeepAlive/pruneStaleDevices
  - phase: 02-01
    provides: PreferencesRepository with selectedDeviceId/setSelectedDevice/clearSelectedDevice
  - phase: 01-02
    provides: GlassComponents (GlassCard, GlassSurface), LocalHazeState, hazeEffect/hazeSource pattern
provides:
  - DevicesViewModel: HiltViewModel owning scan lifecycle, type filter, device selection, manual IP
  - DevicesScreen: full device picker UI with live list, filter chips, glassmorphism cards, manual IP sheet
  - DLNACast.init() wired in AirCastApp so DLNA scans function correctly
  - Phase 2 user-facing delivery: working device discovery UI end-to-end
affects: [phase-03-casting, cast-session-management, bottom-nav-selected-device-display]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - HiltViewModel collecting from repository StateFlows via stateIn(SharingStarted.WhileSubscribed(5_000))
    - GlassCard pattern adapted: Card with hazeEffect modifier + Color.Transparent + RoundedCornerShape replaces GlassCard when onClick/border needed
    - DeviceTypeFilter enum in same file as ViewModel, imported by Screen
    - Auto-scan on ViewModel init, prune timer in viewModelScope loop

key-files:
  created:
    - app/src/main/java/com/aircast/ui/devices/DevicesViewModel.kt
  modified:
    - app/src/main/java/com/aircast/ui/devices/DevicesScreen.kt
    - app/src/main/java/com/aircast/AirCastApp.kt

key-decisions:
  - "GlassCard does not accept onClick or border — DeviceCard uses Card + hazeEffect modifier directly for clickable + bordered glassmorphism"
  - "AppNavGraph already called DevicesScreen() without ViewModel — hiltViewModel() resolved inside the screen itself, no NavGraph change needed"
  - "DLNACast.init() placed first in AirCastApp.onCreate(), before AdMob and BillingClient"

patterns-established:
  - "Pattern: When GlassCard API insufficient, inline hazeEffect on Card directly — matches GlassCard internals exactly"
  - "Pattern: ViewModel collects repository flows via stateIn with WhileSubscribed(5_000) for battery-friendly upstream cancellation"

# Metrics
duration: 12min
completed: 2026-03-16
---

# Phase 2 Plan 04: DevicesViewModel + DevicesScreen Summary

**HiltViewModel driving live DLNA/Chromecast device list with type filter chips, glassmorphism cards, selection persistence, and manual IP entry bottom sheet — completing Phase 2's user-facing delivery**

## Performance

- **Duration:** ~12 min
- **Started:** 2026-03-16T12:00:00Z
- **Completed:** 2026-03-16T12:11:14Z
- **Tasks:** 3
- **Files modified:** 3 (1 created, 2 modified)

## Accomplishments
- DevicesViewModel: HiltViewModel injecting DeviceDiscoveryRepository + PreferencesRepository, auto-scans on init, exposes filtered devices/scanState/selectedDeviceId/typeFilter StateFlows, prunes stale devices every 60s, stops all background work in onCleared()
- DevicesScreen: replaces Phase 1 stub — live LazyColumn device list with glassmorphism cards, All/TVs/Speakers filter chips, selected device primary border highlight, FAB + ModalBottomSheet for manual IP entry, empty state with "Can't find your device?" prompt
- AirCastApp: DLNACast.init(this) wired in onCreate() before any DLNA scan calls

## Task Commits

Each task was committed atomically:

1. **Task 1: DevicesViewModel** - `9e559ef` (feat)
2. **Task 2: DevicesScreen full UI** - `f490696` (feat)
3. **Task 3: DLNACast.init + AppNavGraph verify** - `f052851` (feat)

**Plan metadata:** (docs commit below)

## Files Created/Modified
- `app/src/main/java/com/aircast/ui/devices/DevicesViewModel.kt` - HiltViewModel for scan lifecycle, type filter, device selection, manual IP
- `app/src/main/java/com/aircast/ui/devices/DevicesScreen.kt` - Full device picker UI (replaced Phase 1 stub)
- `app/src/main/java/com/aircast/AirCastApp.kt` - Added DLNACast.init(this) in onCreate()

## Decisions Made
- **GlassCard API adaptation:** GlassCard only exposes `modifier` + `content` (no `onClick` or `border`). DeviceCard uses `Card` with the same `hazeEffect` modifier inline — identical visual result with full Card interactivity (click ripple + border support).
- **AppNavGraph unchanged:** The Phase 1 stub `DevicesScreen()` composable call already works because hiltViewModel() is resolved inside the screen. No NavGraph change required.
- **DLNACast.init() placement:** Placed first in onCreate() before AdMob and BillingClient to ensure DLNA can start scanning the moment any screen triggers the ViewModel.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] GlassCard onClick/border API mismatch**
- **Found during:** Task 2 (DevicesScreen implementation)
- **Issue:** Plan specified `GlassCard(onClick = ..., border = ...)` but actual GlassCard only accepts `modifier` and `content` — passing unsupported parameters would cause compile failure
- **Fix:** DeviceCard uses `Card(onClick=..., border=...)` with `hazeEffect` modifier inline, matching GlassCard's internal implementation exactly
- **Files modified:** DevicesScreen.kt
- **Verification:** `./gradlew :app:compileDebugKotlin` BUILD SUCCESSFUL
- **Committed in:** `f490696` (Task 2 commit)

---

**Total deviations:** 1 auto-fixed (Rule 1 — API mismatch, compile-time fix)
**Impact on plan:** Fix required for compilation. Visual result is identical to plan intent.

## Issues Encountered
None beyond the GlassCard API mismatch documented above.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Phase 2 complete: all 4 plans done (02-01 through 02-04)
- DevicesViewModel + DevicesScreen ready for Phase 3 cast session management
- Phase 3 can read `prefsRepository.selectedDeviceId` and `selectedDeviceName` to display selected device in cast bar
- `startKeepAlive()` already signals reconnect events — Phase 3 CastSession can observe online status changes

## Self-Check: PASSED
- `DevicesViewModel.kt` exists at expected path
- `DevicesScreen.kt` exists at expected path (Phase 1 stub fully replaced)
- `AirCastApp.kt` modified with DLNACast.init()
- Commits `9e559ef`, `f490696`, `f052851` confirmed in git log
- `./gradlew :app:assembleDebug` BUILD SUCCESSFUL

---
*Phase: 02-device-discovery*
*Completed: 2026-03-16*
