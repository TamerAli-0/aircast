---
phase: 02-device-discovery
plan: 01
subsystem: domain
tags: [castdevice, datastore, upnpcast, dlna, ssdp, manifest, permissions]

# Dependency graph
requires:
  - phase: 01-foundation
    provides: DataStore wiring, Hilt DI graph, PreferencesRepository base

provides:
  - CastDevice domain model with isOnline + lastSeen fields
  - PreferencesRepository selectedDevice persistence (id/address/name Flows + set/clear)
  - UPnPCast 1.1.2 on classpath (DLNA/SSDP library)
  - Multicast manifest permissions (ACCESS_WIFI_STATE, CHANGE_WIFI_MULTICAST_STATE, ACCESS_NETWORK_STATE)

affects:
  - 02-device-discovery (plans 02-03-04 consume CastDevice model and selectedDevice keys)
  - 03-cast-session (reconnects to last device via selectedDeviceAddress at app open)
  - 04-cast-bar (reads selectedDeviceName for display without re-scanning)

# Tech tracking
tech-stack:
  added:
    - com.yinnho.upnpcast:upnpcast:1.1.2
  patterns:
    - Domain model fields use default values for backward compatibility (isOnline/lastSeen/isConnected all default)
    - PreferencesRepository companion object holds all DataStore keys — single source of truth for key names

key-files:
  created: []
  modified:
    - app/src/main/java/com/aircast/domain/model/CastDevice.kt
    - app/src/main/java/com/aircast/data/datastore/PreferencesRepository.kt
    - gradle/libs.versions.toml
    - app/build.gradle.kts
    - app/src/main/AndroidManifest.xml

key-decisions:
  - "UPnPCast 1.1.2 from Maven Central — mavenCentral() already present in dependencyResolutionManagement, no settings change needed"
  - "selectedDeviceName stored alongside id+address so Phase 3 cast bar can display device name without re-scanning"

patterns-established:
  - "DataStore keys follow SCREAMING_SNAKE_CASE naming in companion object: SELECTED_DEVICE_ID_KEY"
  - "clearSelectedDevice() removes all three keys atomically in single dataStore.edit block"

# Metrics
duration: 10min
completed: 2026-03-16
---

# Phase 2 Plan 1: Device Discovery Foundation Summary

**CastDevice extended with isOnline/lastSeen fields, PreferencesRepository gains three-key selectedDevice persistence, and UPnPCast 1.1.2 added with multicast manifest permissions — foundation for all Phase 2 discovery work**

## Performance

- **Duration:** 10 min
- **Started:** 2026-03-16T11:48:12Z
- **Completed:** 2026-03-16T11:58:12Z
- **Tasks:** 3
- **Files modified:** 5

## Accomplishments

- CastDevice domain model extended with `isOnline: Boolean = true` and `lastSeen: Long` fields for scan-state tracking and device aging
- PreferencesRepository gains device selection persistence: three DataStore keys, three Flow properties, and `setSelectedDevice`/`clearSelectedDevice` suspend functions
- UPnPCast 1.1.2 on compile + runtime classpath; ACCESS_WIFI_STATE, CHANGE_WIFI_MULTICAST_STATE, ACCESS_NETWORK_STATE added to manifest

## Task Commits

Each task was committed atomically:

1. **Task 1: Extend CastDevice model with isOnline + lastSeen** - `8b2750d` (feat)
2. **Task 2: Add selectedDevice persistence to PreferencesRepository** - `2fc2ffd` (feat)
3. **Task 3: Add UPnPCast dependency and manifest permissions** - `1da3157` (feat)

## Files Created/Modified

- `app/src/main/java/com/aircast/domain/model/CastDevice.kt` — Added isOnline + lastSeen fields with defaults; isConnected retained unchanged
- `app/src/main/java/com/aircast/data/datastore/PreferencesRepository.kt` — Added SELECTED_DEVICE_ID/ADDRESS/NAME_KEY constants, three Flows, setSelectedDevice() and clearSelectedDevice()
- `gradle/libs.versions.toml` — Added upnpcast = "1.1.2" under [versions] and library alias under [libraries]
- `app/build.gradle.kts` — Added implementation(libs.upnpcast) after OkHttp line
- `app/src/main/AndroidManifest.xml` — Added three network/multicast permissions before <application> tag

## Decisions Made

- `selectedDeviceName` stored alongside id+address so Phase 3 cast bar can display device name without requiring a re-scan
- No changes to `settings.gradle.kts` — `mavenCentral()` already present in `dependencyResolutionManagement`

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Plans 02-02 (discovery sources), 02-03 (DeviceRepository), and 02-04 (ViewModel/UI) all have their foundation: CastDevice fields and selectedDevice persistence are in place
- UPnPCast on classpath — 02-02 can import and use `UPnPCast` immediately
- Multicast permissions declared — SSDP scanning will not hit a runtime security exception

---
*Phase: 02-device-discovery*
*Completed: 2026-03-16*
