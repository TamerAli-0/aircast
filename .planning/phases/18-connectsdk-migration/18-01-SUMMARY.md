---
phase: 18-connectsdk-migration
plan: "01"
subsystem: build-config, domain-model, app-init
tags: [connectsdk, gradle, domain-model, app-init]
dependency_graph:
  requires: []
  provides: [connectsdk-classpath, expanded-protocol-enum, protocol-label-field, discoverymgr-init]
  affects: [app/build.gradle.kts, gradle/libs.versions.toml, CastProtocol, CastDevice, AirCastApp, MultiCastManager]
tech_stack:
  added: ["com.github.ConnectSDK:Connect-SDK-Android:2.0.0"]
  patterns: ["DiscoveryManager singleton init in Application.onCreate"]
key_files:
  created: []
  modified:
    - gradle/libs.versions.toml
    - app/build.gradle.kts
    - app/src/main/java/com/aircast/domain/model/CastProtocol.kt
    - app/src/main/java/com/aircast/domain/model/CastDevice.kt
    - app/src/main/java/com/aircast/AirCastApp.kt
    - app/src/main/java/com/aircast/cast/MultiCastManager.kt
decisions:
  - "ConnectSDK v2.0.0 (official ConnectSDK/Connect-SDK-Android) used instead of niceprogramming fork — niceprogramming fork does not exist on JitPack; official repo has v1.4.4 and v2.0.0; v2.0.0 chosen because v1.4.4 depends on com.android.support (incompatible with AndroidX project)"
  - "DiscoveryManager.init(this) confirmed available in v2.0.0 via JAR inspection — plan's fallback to getInstance(this) not needed"
  - "MultiCastManager.protocolFor() when() extended with ROKU/FIRE_TV/WEBOS/SAMSUNG falling back to dlnaProtocol — avoids compile error while full implementations wait for Plans 18-02..18-06"
metrics:
  duration: "9m 6s"
  completed_date: "2026-03-17"
  tasks_completed: 3
  files_modified: 6
---

# Phase 18 Plan 01: ConnectSDK Foundation Summary

**One-liner:** ConnectSDK v2.0.0 added as Gradle dependency with expanded CastProtocol enum (7 entries) and DiscoveryManager initialized in Application.onCreate — full debug build passes.

## Tasks Completed

| Task | Description | Commit |
|------|-------------|--------|
| 1 | Add ConnectSDK dependency to Gradle | e141eac |
| 2 | Expand CastProtocol enum + add protocolLabel to CastDevice | fca649e |
| 3 | Initialize ConnectSDK DiscoveryManager in AirCastApp | 2a91a6f |

## What Was Built

**Gradle:** ConnectSDK v2.0.0 from `com.github.ConnectSDK/Connect-SDK-Android` added to `libs.versions.toml` and `app/build.gradle.kts`. JitPack was already declared in `settings.gradle.kts`, no change needed there.

**Domain model:** `CastProtocol` extended from 3 to 7 entries (CHROMECAST, DLNA, AIRPLAY, ROKU, FIRE_TV, WEBOS, SAMSUNG). `CastDevice` gains `protocolLabel: String = ""` for badge display — default empty string maintains full backward compatibility with all existing callsites.

**App init:** `DiscoveryManager.init(this)` called in `AirCastApp.onCreate()` after `DLNACast.init(this)`. ConnectSDK's DiscoveryManager is a singleton — this one call sets the context for all later `getInstance()` calls anywhere in the app.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] niceprogramming fork does not exist on JitPack**
- **Found during:** Task 1 (dependency resolution)
- **Issue:** Plan specified `com.github.niceprogramming:Connect-SDK-Android:1.28.0` but this repo/version doesn't exist on JitPack (`Repo not found` response)
- **Fix:** Switched to official `com.github.ConnectSDK:Connect-SDK-Android:2.0.0`. v1.4.4 rejected because it pulls `com.android.support:appcompat-v7:22.1.1` which is incompatible with this AndroidX project. v2.0.0 uses AndroidX deps and resolves cleanly.
- **Files modified:** `gradle/libs.versions.toml`
- **Commit:** e141eac

**2. [Rule 1 - Bug] MultiCastManager.protocolFor() non-exhaustive when() after enum expansion**
- **Found during:** Task 2 (compileDebugKotlin)
- **Issue:** `when (device.protocol)` at MultiCastManager.kt:89 was exhaustive over 3 values; adding 4 new enum entries made it a compile error
- **Fix:** Added ROKU/FIRE_TV/WEBOS/SAMSUNG branches falling back to `dlnaProtocol` with a comment explaining full implementations come in Plans 18-02..18-06
- **Files modified:** `app/src/main/java/com/aircast/cast/MultiCastManager.kt`
- **Commit:** fca649e

## Self-Check: PASSED

All 5 modified files exist on disk. All 3 task commits (e141eac, fca649e, 2a91a6f) confirmed in git log.
