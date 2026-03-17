---
phase: 18-connectsdk-migration
plan: "03"
subsystem: discovery, casting
tags: [connectsdk, dlna, discovery, upnpcast-removal, device-discovery]
dependency_graph:
  requires:
    - phase: 18-01
      provides: connectsdk-classpath, discoverymgr-init
    - phase: 18-02
      provides: ConnectSDKProtocol, connectSdkProtocol in CastViewModel
  provides:
    - ConnectSDKDiscoverySource Flow adapter with deviceRegistry
    - DeviceDiscoveryRepository feeds from ConnectSDK instead of SSDP
    - UPnPCast fully removed (dependency + DLNACast.init + DlnaProtocol + SsdpDiscoverySource)
    - CastViewModel.selectDevice() calls connectSdkProtocol.setDevice() for non-Chromecast devices
  affects:
    - app/src/main/java/com/aircast/data/discovery/ConnectSDKDiscoverySource.kt
    - app/src/main/java/com/aircast/data/discovery/DeviceDiscoveryRepository.kt
    - app/src/main/java/com/aircast/ui/cast/CastViewModel.kt
    - app/src/main/java/com/aircast/AirCastApp.kt
    - app/build.gradle.kts
    - gradle/libs.versions.toml
tech_stack:
  added: []
  patterns:
    - "callbackFlow + DiscoveryManagerListener adapter: flow emits on onDeviceAdded/onDeviceUpdated, awaitClose removes listener"
    - "deviceRegistry ConcurrentHashMap<id, ConnectableDevice>: companion object lookup by stripped csdk_ prefix"
    - "5s DONE timeout: launch{delay(5000); if SCANNING set DONE} prevents infinite scan state"
    - "awaitCancellation() instead of while(isActive) loop: cleaner structured concurrency for long-lived scan jobs"
key_files:
  created:
    - app/src/main/java/com/aircast/data/discovery/ConnectSDKDiscoverySource.kt
  modified:
    - app/src/main/java/com/aircast/data/discovery/DeviceDiscoveryRepository.kt
    - app/src/main/java/com/aircast/ui/cast/CastViewModel.kt
    - app/src/main/java/com/aircast/AirCastApp.kt
    - app/build.gradle.kts
    - gradle/libs.versions.toml
    - app/src/main/java/com/aircast/cast/MultiCastManager.kt
    - app/src/main/java/com/aircast/cast/PlaybackPositionTracker.kt
  deleted:
    - app/src/main/java/com/aircast/cast/DlnaProtocol.kt
    - app/src/main/java/com/aircast/data/discovery/SsdpDiscoverySource.kt
key_decisions:
  - "SsdpDiscoverySource deleted alongside DlnaProtocol — it imported DLNACast which no longer compiles; replacing with ConnectSDKDiscoverySource is its full replacement"
  - "awaitCancellation() replaces while(isActive) loop in startScan() — structured concurrency pattern; child jobs (nsdJob, airPlayJob, connectSdkJob) are cancelled when parent is cancelled"
  - "PlaybackPositionTracker DLNA polling branch replaced with connectSdkProtocol stub returning positionMs=0 — ConnectSDK position via getPosition() callback is async, not synchronous; deferred to future plan"
  - "MultiCastManager dlnaProtocol replaced with connectSdkProtocol — DLNA now handled through ConnectSDK like all other non-Chromecast protocols"
requirements-completed: [CSDK-01, CSDK-02, CSDK-03, CSDK-04, CSDK-05]
duration: "10m 40s"
completed: "2026-03-17"
---

# Phase 18 Plan 03: Discovery Migration Summary

**ConnectSDKDiscoverySource replaces UPnPCast SSDP scan — DeviceDiscoveryRepository now feeds DLNA/Roku/FireTV/WebOS/Samsung devices via ConnectSDK DiscoveryManager; UPnPCast dependency and DlnaProtocol deleted.**

## Performance

- **Duration:** ~11 min
- **Started:** 2026-03-17T05:15:26Z
- **Completed:** 2026-03-17T05:26:06Z
- **Tasks:** 2
- **Files modified:** 9 (7 modified, 2 deleted, 1 created)

## Accomplishments
- `ConnectSDKDiscoverySource.kt` created — `callbackFlow` adapter over `DiscoveryManagerListener`, `deviceRegistry` companion for CastViewModel lookup, protocol resolution via service name matching
- `DeviceDiscoveryRepository` wired with ConnectSDK: SSDP while-loop replaced with parallel connectSdkJob + 5s DONE timeout + `awaitCancellation()` structured concurrency
- `CastViewModel.selectDevice()` calls `connectSdkProtocol.setDevice()` for non-Chromecast/AirPlay devices via `deviceRegistry[id.removePrefix("csdk_")]`
- UPnPCast fully removed: `DLNACast.init()` from AirCastApp, `implementation(libs.upnpcast)` from build.gradle.kts, `upnpcast` from libs.versions.toml
- `DlnaProtocol.kt` and `SsdpDiscoverySource.kt` deleted; `MultiCastManager` and `PlaybackPositionTracker` updated to use `connectSdkProtocol`

## Task Commits

1. **Task 1: Create ConnectSDKDiscoverySource.kt** - `dad7bbd` (feat)
2. **Task 2: Wire + remove UPnPCast** - `d05b5a9` (feat)

## Files Created/Modified
- `app/src/main/java/com/aircast/data/discovery/ConnectSDKDiscoverySource.kt` — new Flow<CastDevice> adapter
- `app/src/main/java/com/aircast/data/discovery/DeviceDiscoveryRepository.kt` — ConnectSDK wired, SSDP removed
- `app/src/main/java/com/aircast/ui/cast/CastViewModel.kt` — setDevice() in selectDevice(), dlnaProtocol removed
- `app/src/main/java/com/aircast/AirCastApp.kt` — DLNACast.init() removed
- `app/build.gradle.kts` — upnpcast dependency removed
- `gradle/libs.versions.toml` — upnpcast version + library removed
- `app/src/main/java/com/aircast/cast/MultiCastManager.kt` — dlnaProtocol → connectSdkProtocol
- `app/src/main/java/com/aircast/cast/PlaybackPositionTracker.kt` — DLNACast polling → connectSdkProtocol stub
- DELETED: `DlnaProtocol.kt`, `SsdpDiscoverySource.kt`

## Decisions Made
- `SsdpDiscoverySource` deleted (not just removed from constructor) because it imports `DLNACast` which is no longer a dependency — keeping it would be a dead file that fails to compile
- `PlaybackPositionTracker` DLNA branch replaced with stub returning `positionMs=0` — `MediaControl.getPosition()` is async callback-based; proper implementation requires position subscription (future plan)
- `awaitCancellation()` preferred over `while(isActive)` for the scan job — cleaner way to keep the coroutine alive until cancellation without busy-looping

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] SsdpDiscoverySource imports DLNACast — fails to compile after UPnPCast removal**
- **Found during:** Task 2 (UPnPCast removal)
- **Issue:** Plan specified removing UPnPCast dependency and DlnaProtocol but didn't mention SsdpDiscoverySource which also imports `com.yinnho.upnpcast.DLNACast`; removing the dep causes compile failure
- **Fix:** Deleted SsdpDiscoverySource.kt (it's fully replaced by ConnectSDKDiscoverySource); removed ssdpSource from DeviceDiscoveryRepository constructor
- **Files modified:** DeviceDiscoveryRepository.kt (removed ssdpSource param); SsdpDiscoverySource.kt (deleted)
- **Commit:** d05b5a9

**2. [Rule 3 - Blocking] MultiCastManager.kt references DlnaProtocol — fails to compile after deletion**
- **Found during:** Task 2 (DlnaProtocol deletion)
- **Issue:** MultiCastManager had `dlnaProtocol: DlnaProtocol` constructor param and used it in `protocolFor()`
- **Fix:** Replaced `dlnaProtocol: DlnaProtocol` with `connectSdkProtocol: ConnectSDKProtocol` in constructor; updated `protocolFor()` to route DLNA+ConnectSDK protocols to `connectSdkProtocol`
- **Files modified:** MultiCastManager.kt
- **Commit:** d05b5a9

**3. [Rule 3 - Blocking] PlaybackPositionTracker.kt references DLNACast + DlnaProtocol — fails to compile**
- **Found during:** Task 2 (UPnPCast removal)
- **Issue:** PlaybackPositionTracker imported `com.yinnho.upnpcast.DLNACast` and had `dlnaProtocol: DlnaProtocol` in constructor; both removed by this plan
- **Fix:** Replaced `dlnaProtocol: DlnaProtocol` with `connectSdkProtocol: ConnectSDKProtocol`; replaced DLNACast.getState()/getProgress() DLNA polling branch with a stub PlaybackSnapshot — ConnectSDK position polling is async callback-based, returns positionMs=0 for now
- **Files modified:** PlaybackPositionTracker.kt
- **Commit:** d05b5a9

**4. [Rule 1 - Bug] isActive import missing from DeviceDiscoveryRepository after import cleanup**
- **Found during:** Task 2 (compile error: "Unresolved reference: isActive" at line 189)
- **Issue:** When replacing `import kotlinx.coroutines.isActive` was accidentally omitted; `startKeepAlive()` still uses `while (isActive)` loop
- **Fix:** Added `import kotlinx.coroutines.isActive` back to imports
- **Files modified:** DeviceDiscoveryRepository.kt
- **Commit:** d05b5a9

---

**Total deviations:** 4 auto-fixed (3 blocking Rule 3, 1 Rule 1 bug)
**Impact on plan:** All fixes necessary due to cascading effects of removing UPnPCast. No scope creep.

## Issues Encountered
None beyond the cascading compilation failures documented above.

## Next Phase Readiness
- ConnectSDK discovery pipeline is complete — devices are discovered via DiscoveryManager and stored in deviceRegistry
- CastViewModel.selectDevice() properly calls setDevice() before play()
- Phase 18-04 can proceed with further ConnectSDK protocol improvements (e.g. async position polling)

---
*Phase: 18-connectsdk-migration*
*Completed: 2026-03-17*

## Self-Check: PASSED

All created files confirmed on disk. Both task commits (dad7bbd, d05b5a9) confirmed in git log. DlnaProtocol.kt and SsdpDiscoverySource.kt confirmed deleted. BUILD SUCCESSFUL.
