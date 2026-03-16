---
phase: 02-device-discovery
plan: 02
subsystem: discovery
tags: [nsd, mdns, ssdp, dlna, chromecast, upnpcast, callbackflow, coroutines]

# Dependency graph
requires:
  - phase: 02-01
    provides: CastDevice model with isOnline/lastSeen fields, CastProtocol enum, UPnPCast 1.1.2 dependency

provides:
  - NsdDiscoverySource: callbackFlow-wrapped NsdManager discovery for _googlecast._tcp, emits CastDevice(CHROMECAST)
  - SsdpDiscoverySource: DLNACast.search() wrapped as suspend fun, returns List<CastDevice(DLNA)>
  - data/discovery/ package created

affects: [02-03-repository, 02-04-viewmodel, casting-pipeline]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - callbackFlow for wrapping callback-based Android APIs (NsdManager)
    - Fresh listener instance per NsdManager.resolveService() call — prevents FAILURE_ALREADY_ACTIVE
    - withContext(Dispatchers.IO) as explicit contract inside suspend fun
    - try/catch returning emptyList() for network sources that may fail silently

key-files:
  created:
    - app/src/main/java/com/aircast/data/discovery/NsdDiscoverySource.kt
    - app/src/main/java/com/aircast/data/discovery/SsdpDiscoverySource.kt
  modified: []

key-decisions:
  - "DLNACast.search() is a suspend function on the singleton object — called as DLNACast.search(timeout=5000L)"
  - "parseAddress uses lastIndexOf(':') not split(':') — safe for IPv6 addresses with colons"
  - "SsdpDiscoverySource swallows all exceptions and returns emptyList — SSDP fails silently on mesh WiFi"
  - "NsdDiscoverySource does NOT close channel on onServiceLost — device loss handled by repository layer"

patterns-established:
  - "Discovery sources are pure data emitters — no lifecycle management, no MulticastLock (that belongs in repository)"
  - "callbackFlow + awaitClose: stop the listener in awaitClose, wrap in try/catch since it can throw if never started"

# Metrics
duration: 8min
completed: 2026-03-16
---

# Phase 2 Plan 02: Discovery Sources Summary

**callbackFlow NsdManager for Chromecast mDNS + UPnPCast DLNACast.search() for DLNA one-shot scan, both mapping to CastDevice**

## Performance

- **Duration:** 8 min
- **Started:** 2026-03-16T11:01:06Z
- **Completed:** 2026-03-16T11:09:00Z
- **Tasks:** 2
- **Files modified:** 2 created

## Accomplishments
- NsdDiscoverySource: continuous Chromecast device discovery via NsdManager wrapped in callbackFlow, fresh ResolveListener per call to prevent FAILURE_ALREADY_ACTIVE
- SsdpDiscoverySource: one-shot DLNA scan via DLNACast.search(5000ms) on Dispatchers.IO, silent error handling for mesh WiFi environments
- Both sources map to CastDevice domain model with correct protocols — ready for repository merge in 02-03

## Task Commits

Each task was committed atomically:

1. **Task 1: NsdDiscoverySource** - `1373f0f` (feat)
2. **Task 2: SsdpDiscoverySource** - `a5867e6` (feat)

**Plan metadata:** (docs commit follows)

## Files Created/Modified
- `app/src/main/java/com/aircast/data/discovery/NsdDiscoverySource.kt` - callbackFlow wrapping NsdManager for _googlecast._tcp Chromecast discovery
- `app/src/main/java/com/aircast/data/discovery/SsdpDiscoverySource.kt` - suspend fun wrapping DLNACast.search() for DLNA one-shot scans

## Decisions Made
- Verified DLNACast API from bytecode: `search(timeout: Long)` is a suspend fun on the singleton object, not a static companion method — called as `DLNACast.search(timeout = SCAN_TIMEOUT_MS)`
- Verified DLNACast.Device fields from bytecode: `id: String`, `name: String`, `address: String`, `isTV: Boolean` — plan's address parsing logic confirmed correct
- `parseAddress` uses `lastIndexOf(':')` — safe for IPv6 (`2001:db8::1:8080` → ip=`2001:db8::1`, port=`8080`)

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered
- None. DLNACast API inspection via `javap` confirmed the plan's usage was accurate before writing code.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Both discovery sources are complete and independently testable
- 02-03 (DeviceDiscoveryRepository) can merge NsdDiscoverySource.discover() Flow and SsdpDiscoverySource.scan() results
- MulticastLock acquisition belongs in 02-03 (repository init), not in sources
- NsdDiscoverySource warns: `resolveService` is deprecated in newer Android — acceptable for v1, replacement API (ServiceInfoCallback) requires API 34+

---
*Phase: 02-device-discovery*
*Completed: 2026-03-16*

## Self-Check: PASSED

- FOUND: app/src/main/java/com/aircast/data/discovery/NsdDiscoverySource.kt
- FOUND: app/src/main/java/com/aircast/data/discovery/SsdpDiscoverySource.kt
- FOUND commit: 1373f0f (NsdDiscoverySource)
- FOUND commit: a5867e6 (SsdpDiscoverySource)
- assembleDebug: BUILD SUCCESSFUL
