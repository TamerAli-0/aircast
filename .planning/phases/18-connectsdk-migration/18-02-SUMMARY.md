---
phase: 18-connectsdk-migration
plan: "02"
subsystem: cast-protocol, view-model
tags: [connectsdk, cast-protocol, dlna, roku, fire-tv, webos, samsung]
dependency_graph:
  requires: [connectsdk-classpath, expanded-protocol-enum]
  provides: [ConnectSDKProtocol, csdk-dispatch-in-castviewmodel]
  affects:
    - app/src/main/java/com/aircast/cast/ConnectSDKProtocol.kt
    - app/src/main/java/com/aircast/ui/cast/CastViewModel.kt
tech_stack:
  added: []
  patterns:
    - "connectAndWait() coroutine bridge: suspendCancellableCoroutine + ConnectableDeviceListener"
    - "getMediaPlayer()/getMediaControl()/getVolumeControl() direct method calls on ConnectableDevice"
    - "Protocol dispatch pattern: castViaCsdk() mirrors castViaDlna()/castViaAirPlay()"
key_files:
  created:
    - app/src/main/java/com/aircast/cast/ConnectSDKProtocol.kt
  modified:
    - app/src/main/java/com/aircast/ui/cast/CastViewModel.kt
decisions:
  - "ConnectableDevice.getMediaPlayer() / getMediaControl() / getVolumeControl() used instead of getCapability(Class) — ConnectSDK v2.0.0 exposes typed getters directly, getCapability(Class) does not exist in this version"
  - "MediaInfo.Builder uses setTitle+setDescription only — setImages() does not exist; Builder API confirmed via javap on classes.jar"
  - "castViaDlna() left intact but DLNA protocol case now routes to castViaCsdk() — old code becomes dead but still compiles; removed in a later plan"
metrics:
  duration: "~5 min"
  completed_date: "2026-03-17"
  tasks_completed: 2
  files_modified: 2
---

# Phase 18 Plan 02: ConnectSDKProtocol Summary

**One-liner:** ConnectSDKProtocol.kt created as single ICastProtocol wrapping ConnectSDK MediaPlayer/MediaControl, with CastViewModel dispatch extended to route DLNA/Roku/FireTV/WebOS/Samsung to it via castViaCsdk().

## Tasks Completed

| Task | Description | Commit |
|------|-------------|--------|
| 1 | Create ConnectSDKProtocol.kt | b005532 |
| 2 | Wire into CastViewModel + update dispatch | 1c41c2e |

## What Was Built

**ConnectSDKProtocol.kt:** New `@Singleton` class implementing `ICastProtocol`. Core flow: `setDevice()` attaches a `ConnectableDevice` → `play()` calls `connectAndWait()` (suspendCancellableCoroutine bridging `ConnectableDeviceListener.onDeviceReady`) → `getMediaPlayer().playMedia()` with MIME type detection. `pause()/resume()/seekTo()/stop()` delegate to `getMediaControl()` on the current device. `setVolume()` delegates to `getVolumeControl()`. Hilt auto-provides it via `@Singleton @Inject constructor`.

**CastViewModel.kt:** Four targeted changes:
1. `connectSdkProtocol: ConnectSDKProtocol` added to constructor (auto-injected by Hilt)
2. `castUrl()` dispatch extended — DLNA, ROKU, FIRE_TV, WEBOS, SAMSUNG all route to `castViaCsdk()`
3. `castViaCsdk()` new private function (mirrors `castViaDlna()` pattern)
4. `activeProtocol()` and `setVolume()` both check `connectSdkProtocol.isSessionActive` in priority chain

**CastModule.kt:** No changes needed — ConnectSDKProtocol has `@Singleton @Inject constructor`, Hilt auto-provides it.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] getCapability(Class) does not exist in ConnectSDK v2.0.0**
- **Found during:** Task 1 (JAR inspection before writing)
- **Issue:** Plan described `connectableDevice.getCapability(MediaPlayer::class.java)` but this method does not exist in the ConnectSDK v2.0.0 AAR. ConnectableDevice exposes typed getters: `getMediaPlayer()`, `getMediaControl()`, `getVolumeControl()` directly.
- **Fix:** Used `connectableDevice.getMediaPlayer()` / `getMediaControl()` / `getVolumeControl()` throughout ConnectSDKProtocol.kt
- **Files modified:** `ConnectSDKProtocol.kt`
- **Commit:** b005532

**2. [Rule 1 - Bug] MediaInfo.Builder.setImages() does not exist**
- **Found during:** Task 1 (javap inspection of MediaInfo.Builder)
- **Issue:** Plan included `.setImages(emptyList())` but `MediaInfo.Builder` has no `setImages()` method. The builder only has `setTitle`, `setDescription`, `setIcon`, `setSubtitleInfo`.
- **Fix:** Removed `setImages()` call; MediaInfo.Builder used with just `setTitle` and `setDescription`.
- **Files modified:** `ConnectSDKProtocol.kt`
- **Commit:** b005532

**3. [Rule 1 - Bug] ConnectableDeviceListener.onCapabilityUpdated uses List<String> not MutableList<String>**
- **Found during:** Task 1 (javap inspection of ConnectableDeviceListener)
- **Issue:** Plan used `MutableList<String>?` parameters in the onCapabilityUpdated override, but the interface declares `java.util.List<java.lang.String>` (maps to `List<String>?` in Kotlin)
- **Fix:** Changed override parameters from `MutableList<String>?` to `List<String>?`
- **Files modified:** `ConnectSDKProtocol.kt`
- **Commit:** b005532

## Self-Check: PASSED
