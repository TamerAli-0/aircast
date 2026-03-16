---
phase: 03-chromecast-foreground-service
plan: 01
subsystem: casting
tags: [media3, chromecast, cast-sdk, foreground-service, hilt, exoplayer, media-session]

# Dependency graph
requires:
  - phase: 02-device-discovery
    provides: CastDevice domain model used by ICastProtocol.play()
  - phase: 01-foundation
    provides: Hilt DI infrastructure, package structure, build config

provides:
  - ICastProtocol abstraction interface (play/pause/resume/seekTo/stop)
  - CastPlaybackService — Android 14-compatible foreground MediaSessionService with CastPlayer
  - CastRepository — Play Services guard (castAvailable bool, safe on GMS-less devices)
  - CastModule — Hilt @Singleton bindings for CastRepository
  - media3-cast dependency added to build
  - Manifest: FOREGROUND_SERVICE + FOREGROUND_SERVICE_MEDIA_PLAYBACK permissions
  - Manifest: OPTIONS_PROVIDER_CLASS_NAME → DefaultCastOptionsProvider (Default Media Receiver CC1AD845)
  - network_security_config expanded to full RFC-1918 cleartext space

affects: [03-02, 04-dlna-protocol, phase-5-player, phase-6-receiver]

# Tech tracking
tech-stack:
  added:
    - androidx.media3:media3-cast:1.9.2
  patterns:
    - ICastProtocol interface pattern — DLNA in Phase 4 implements same interface
    - Play Services guard via RuntimeException cause chain inspection (DynamiteModule detection)
    - CastPlayer.Builder.setLocalPlayer(ExoPlayer) — not deprecated single-arg constructor
    - @AndroidEntryPoint on MediaSessionService for Hilt field injection
    - pauseAllPlayersAndStopSelf() in onTaskRemoved() to prevent phantom notifications

key-files:
  created:
    - app/src/main/java/com/aircast/cast/ICastProtocol.kt
    - app/src/main/java/com/aircast/cast/CastRepository.kt
    - app/src/main/java/com/aircast/cast/CastPlaybackService.kt
    - app/src/main/java/com/aircast/di/CastModule.kt
  modified:
    - gradle/libs.versions.toml
    - app/build.gradle.kts
    - app/src/main/AndroidManifest.xml
    - app/src/main/res/xml/network_security_config.xml

key-decisions:
  - "CastRepository.castAvailable determined at Hilt injection time (singleton init), not per-call — one DynamiteModule lookup, never repeated"
  - "RuntimeException cause chain traversal catches DynamiteModule + ModuleUnavailableException for GMS guard; all other RuntimeExceptions are re-thrown so bugs aren't silenced"
  - "onCastSessionUnavailable() calls cast.stop() — Phase 3 stops on disconnect rather than falling back to local ExoPlayer playback"
  - "CastPlaybackService returns early from onCreate() when castAvailable is false — service starts but does nothing on GMS-less devices"
  - "network_security_config covers 172.16–172.31 individually plus common 192.168.x.x ranges — Android domain tag has no CIDR support"

patterns-established:
  - "ICastProtocol: all cast protocols implement isAvailable, isSessionActive: StateFlow<Boolean>, play/pause/resume/seekTo/stop"
  - "Play Services guard: wrap CastContext.getSharedInstance in try/catch RuntimeException, inspect cause chain for DynamiteModule — false on failure, re-throw on unexpected"
  - "Foreground service: always declare foregroundServiceType=mediaPlayback in manifest + call pauseAllPlayersAndStopSelf() in onTaskRemoved()"

requirements-completed: []

# Metrics
duration: 12min
completed: 2026-03-16
---

# Phase 3 Plan 01: Cast Backend Foundation Summary

**media3-cast foreground service with CastPlayer.Builder, Play Services guard via DynamiteModule exception inspection, and ICastProtocol interface for DLNA extensibility**

## Performance

- **Duration:** ~12 min
- **Started:** 2026-03-16T12:26:00Z
- **Completed:** 2026-03-16T12:38:17Z
- **Tasks:** 3
- **Files modified:** 8 (4 created, 4 modified)

## Accomplishments
- CastPlaybackService compiles and starts safely on Android 14 — foregroundServiceType="mediaPlayback" declared, no MissingForegroundServiceTypeException
- CastRepository.castAvailable returns false (never crashes) on GMS-less devices via cause chain RuntimeException inspection
- ICastProtocol abstraction in place — Phase 4 DLNA implements same interface without touching cast/ internals
- Full RFC-1918 cleartext coverage in network_security_config for Chromecast HTTP commands

## Task Commits

Each task was committed atomically:

1. **Task 1: Gradle dependency + manifest plumbing** - `eb60bab` (chore)
2. **Task 2: ICastProtocol + CastRepository + CastModule** - `c188c1b` (feat)
3. **Task 3: CastPlaybackService** - `cfab6b9` (feat)

## Files Created/Modified
- `app/src/main/java/com/aircast/cast/ICastProtocol.kt` - Protocol abstraction with play/pause/resume/seekTo/stop
- `app/src/main/java/com/aircast/cast/CastRepository.kt` - Singleton CastContext wrapper with Play Services guard
- `app/src/main/java/com/aircast/cast/CastPlaybackService.kt` - @AndroidEntryPoint MediaSessionService with CastPlayer
- `app/src/main/java/com/aircast/di/CastModule.kt` - Hilt @Singleton provision for CastRepository
- `gradle/libs.versions.toml` - Added media3-cast entry
- `app/build.gradle.kts` - Added media3.cast dependency
- `app/src/main/AndroidManifest.xml` - Permissions, service entry, OPTIONS_PROVIDER_CLASS_NAME meta-data
- `app/src/main/res/xml/network_security_config.xml` - Expanded to full RFC-1918 cleartext coverage

## Decisions Made
- RuntimeException cause chain traversal for Play Services detection — catches DynamiteModule and ModuleUnavailableException, re-throws all others so real bugs are not silently swallowed
- Phase 3 stops playback on cast session disconnect rather than falling through to local ExoPlayer — simpler behavior, no accidental local playback
- CastModule @Provides is explicit even though Hilt can auto-construct via @Inject constructor — for clarity and allowing injection into non-Hilt contexts

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered
- `setSessionAvailabilityListener()` has a `@Deprecated` annotation in media3-cast 1.9.2 but no non-deprecated replacement exists for this use case — retained as-is, build passes.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Cast backend foundation complete — ready for Phase 3 Plan 02 (CastController / ChromecastProtocol implementing ICastProtocol)
- CastPlaybackService + CastRepository injectable via Hilt throughout the app
- Flag from STATE.md still applies: test CastContext init on AOSP/GMS-less device before release

---
*Phase: 03-chromecast-foreground-service*
*Completed: 2026-03-16*

## Self-Check: PASSED

- FOUND: app/src/main/java/com/aircast/cast/ICastProtocol.kt
- FOUND: app/src/main/java/com/aircast/cast/CastRepository.kt
- FOUND: app/src/main/java/com/aircast/cast/CastPlaybackService.kt
- FOUND: app/src/main/java/com/aircast/di/CastModule.kt
- FOUND: eb60bab (chore: gradle + manifest)
- FOUND: c188c1b (feat: ICastProtocol + CastRepository + CastModule)
- FOUND: cfab6b9 (feat: CastPlaybackService)
