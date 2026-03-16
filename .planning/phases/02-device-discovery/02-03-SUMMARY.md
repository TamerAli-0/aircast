---
phase: 02-device-discovery
plan: 03
subsystem: discovery
tags: [kotlin, hilt, coroutines, stateflow, multicastlock, nsd, ssdp, keep-alive]

# Dependency graph
requires:
  - phase: 02-02
    provides: NsdDiscoverySource (mDNS callbackFlow) + SsdpDiscoverySource (DLNA suspend scan)
  - phase: 02-01
    provides: CastDevice model with isOnline/lastSeen, PreferencesRepository with setSelectedDevice
provides:
  - DeviceDiscoveryRepository: StateFlow<List<CastDevice>> merged from NSD + SSDP
  - ScanState enum (IDLE/SCANNING/DONE/FAILED) importable by ViewModel
  - startScan/stopScan with MulticastLock lifecycle management
  - pruneStaleDevices() for 90-second staleness cutoff
  - startKeepAlive/stopKeepAlive for per-device 15-second reachability pings
  - addManualDevice(ip, port) with InetAddress IP validation
affects: [02-04-devices-viewmodel, 03-casting, phase-3-cast-session]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Repository as single source of truth: ViewModel only reads from repository StateFlow, never touches sources directly"
    - "Lazy MulticastLock: acquired on first scan only, never held at app init"
    - "Debounce pattern: if (scanJob?.isActive == true) return prevents double-scan on rapid calls"
    - "NSD as continuous push + SSDP as 30s polling loop run concurrently inside same scan job"
    - "mergeDevice() deduplicates by IP address — same device from both NSD and SSDP merged into one entry"

key-files:
  created:
    - app/src/main/java/com/aircast/data/discovery/DeviceDiscoveryRepository.kt
  modified: []

key-decisions:
  - "Task 2 was no-op: AppModule already provides PreferencesRepository; NsdDiscoverySource and SsdpDiscoverySource use @Inject constructor + @Singleton so Hilt resolves the full DI graph without additional @Provides"
  - "WifiManager not added as @Provides in AppModule — repository uses lazy context.getSystemService to avoid holding stale network info in a singleton"
  - "pruneStaleDevices() is called by ViewModel, not inside repository timer — ViewModel controls frequency to avoid over-coupling"
  - "InetAddress.isReachable(2000) used for keep-alive — no root needed, works via TCP echo on Android"

patterns-established:
  - "Auto-reconnect: keep-alive detects device return, updates isOnline=true, persists via PreferencesRepository so Phase 3 CastSession knows to re-establish"
  - "stale cutoff 90s: aligns with 30s re-scan interval (3 missed scans = stale)"

# Metrics
duration: 2min
completed: 2026-03-16
---

# Phase 2 Plan 03: DeviceDiscoveryRepository Summary

**Single-source-of-truth repository merging Chromecast mDNS + DLNA SSDP into a deduplicated StateFlow, with MulticastLock lifecycle, 30-second DLNA re-scan, 15-second keep-alive pings, and auto-reconnect via DataStore persistence.**

## Performance

- **Duration:** 2 min
- **Started:** 2026-03-16T12:04:35Z
- **Completed:** 2026-03-16T12:05:52Z
- **Tasks:** 2
- **Files modified:** 1 (created)

## Accomplishments
- `DeviceDiscoveryRepository` created with full scan lifecycle (startScan/stopScan with MulticastLock acquire/release in finally)
- NSD push collection + SSDP 30-second polling run concurrently; devices deduplicated by IP address via `mergeDevice()`
- Keep-alive pings every 15 seconds; device goes offline on unreachable, auto-reconnects + persists to DataStore when it returns
- `addManualDevice()` validates IP via `InetAddress.getByName`, creates DLNA entry and merges into list
- Task 2 (AppModule verification) confirmed no changes needed — Hilt DI graph resolves full dependency chain automatically

## Task Commits

Each task was committed atomically:

1. **Task 1: DeviceDiscoveryRepository — merged scan, MulticastLock, keep-alive** - `a78a7eb` (feat)
2. **Task 2: Hilt provider for NsdManager in AppModule** - no-op verification, no separate commit (AppModule unchanged)

## Files Created/Modified
- `app/src/main/java/com/aircast/data/discovery/DeviceDiscoveryRepository.kt` - Repository: merged StateFlow, MulticastLock, NSD+SSDP concurrency, keep-alive, auto-reconnect, manual device add

## Decisions Made
- Task 2 was a no-op: Hilt resolves `DeviceDiscoveryRepository` automatically via `@Inject constructor` on all three dependencies (`NsdDiscoverySource`, `SsdpDiscoverySource`, `PreferencesRepository`). No `@Provides` additions needed.
- `WifiManager` kept as `context.getSystemService` inside `lazy` — not added to AppModule as `@Singleton` to avoid holding stale WiFi state.

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None. The single Kotlin annotation warning (`@ApplicationContext` on constructor param) is the same pre-existing Hilt warning seen across all phases — not an error, build passes cleanly.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- `DeviceDiscoveryRepository` is fully injectable. Plan 02-04 (DevicesViewModel + DevicesScreen) can inject it directly and call `startScan(viewModelScope)`.
- `ScanState` enum is co-located in `DeviceDiscoveryRepository.kt` and importable for UI state rendering.
- Keep-alive is wired but not yet started — Plan 04 ViewModel should call `startKeepAlive(viewModelScope, deviceId)` when a device is selected.

---
*Phase: 02-device-discovery*
*Completed: 2026-03-16*
