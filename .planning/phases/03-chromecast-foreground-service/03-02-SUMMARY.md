---
phase: 03-chromecast-foreground-service
plan: 02
subsystem: cast
tags: [media3, chromecast, cast-sdk, mediacontroller, session-token, viewmodel, compose, mediarouter]

# Dependency graph
requires:
  - phase: 03-01
    provides: ICastProtocol interface, CastPlaybackService (MediaSessionService), CastRepository (castAvailable guard)
  - phase: 02-04
    provides: BrowserScreen stub with URL bar and AdBannerView

provides:
  - ChromecastProtocol: ICastProtocol impl delegating to MediaController-supplied Player
  - CastViewModel: HiltViewModel binding MediaController to CastPlaybackService via SessionToken
  - CastViewModel.castUrl(): full URL → MediaItem → setMediaItem/prepare/play path
  - BrowserScreen: wired cast button (calls castUrl), MediaRouteButton device picker, session status row

affects:
  - 03-03 (cast playback controls / mini-player)
  - 04-dlna (DlnaProtocol implements same ICastProtocol; CastViewModel pattern reused)
  - 05-browser-js-injection (BrowserScreen is the integration point for detected video URLs)

# Tech tracking
tech-stack:
  added: []
  patterns:
    - MediaController.buildAsync() + SessionToken for service binding in ViewModel init{}
    - controllerFuture stored + releaseFuture(future) in onCleared() — no service binding leak pattern
    - castAvailable guard: all Cast UI gated on castRepository.castAvailable, never rendered on non-GMS devices
    - Compose MediaRouteButton from androidx.media3.cast (top-level Kt function, not a subpackage)

key-files:
  created:
    - app/src/main/java/com/aircast/cast/ChromecastProtocol.kt
    - app/src/main/java/com/aircast/ui/cast/CastViewModel.kt
  modified:
    - app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt
    - app/src/main/java/com/aircast/di/CastModule.kt

key-decisions:
  - "MediaRouteButton import is androidx.media3.cast.MediaRouteButton (top-level Kotlin fun) — NOT in ui.compose subpackage as plan suggested; verified from media3-cast-1.9.2.aar class listing"
  - "CastModule.provideCastRepository() removed — CastRepository is @Singleton @Inject constructor so Hilt provides it directly; explicit @Provides(repository) -> repository created a Dagger dependency cycle"

patterns-established:
  - "ViewModel-Protocol split: CastViewModel owns MediaController lifecycle; ChromecastProtocol owns Player operations — ViewModel wires them together via setPlayer()"
  - "trailingIcon guard: cast IconButton only rendered when castAvailable=true, hidden entirely on non-GMS devices"

requirements-completed: []

# Metrics
duration: 6min
completed: 2026-03-16
---

# Phase 3 Plan 02: ChromecastProtocol + CastViewModel + BrowserScreen Cast Wiring Summary

**ChromecastProtocol (ICastProtocol impl) + CastViewModel (MediaController SessionToken binding) wiring URL input in BrowserScreen to CastPlayer on TV via media3-cast MediaRouteButton**

## Performance

- **Duration:** 6 min
- **Started:** 2026-03-16T12:41:47Z
- **Completed:** 2026-03-16T12:47:52Z
- **Tasks:** 2
- **Files modified:** 4

## Accomplishments

- ChromecastProtocol implements ICastProtocol — delegates pause/resume/seekTo/stop to MediaController-supplied Player; setPlayer()/setSessionActive() called by CastViewModel after async service bind
- CastViewModel binds MediaController to CastPlaybackService via SessionToken + buildAsync(), exposes non-null Player StateFlow, and provides castUrl() that builds MediaItem then calls setMediaItem/prepare/play
- BrowserScreen now has a live cast button (calls castUrl when URL non-blank), a MediaRouteButton device picker (shown only when castAvailable), and a session status row with green icon, truncated title, and stop button

## Task Commits

1. **Task 1: ChromecastProtocol + CastViewModel** - `b72937f` (feat)
2. **Task 2: BrowserScreen cast wiring + MediaRouteButton** - `3fd5f4a` (feat)
3. **Auto-fix: Hilt dependency cycle in CastModule** - `0989b95` (fix)

## Files Created/Modified

- `app/src/main/java/com/aircast/cast/ChromecastProtocol.kt` — ICastProtocol implementation, delegates Player ops, setPlayer() injection point
- `app/src/main/java/com/aircast/ui/cast/CastViewModel.kt` — HiltViewModel, MediaController binding, CastUiState, castUrl/pause/resume/seekTo/stop
- `app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt` — CastViewModel injection, MediaRouteButton, live cast button, session status row
- `app/src/main/java/com/aircast/di/CastModule.kt` — Removed broken provideCastRepository @Provides

## Decisions Made

- MediaRouteButton Compose API is `androidx.media3.cast.MediaRouteButton` (top-level Kotlin function, media3 1.9.2). The plan suggested a `ui.compose` subpackage that does not exist — verified directly from the AAR class listing before writing any code.
- Removed `CastModule.provideCastRepository(repository): CastRepository = repository` — this was a self-referential `@Provides` that Dagger treated as a dependency cycle. `CastRepository` has `@Singleton @Inject constructor` so no explicit provide is needed.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Removed self-referential @Provides in CastModule causing Dagger cycle**
- **Found during:** assembleDebug verification after Task 2
- **Issue:** `CastModule.provideCastRepository(repository: CastRepository): CastRepository = repository` — a no-op @Provides that takes CastRepository and returns it; Dagger/Hilt reported a DependencyCycle in the generated SingletonC component
- **Fix:** Removed the method entirely; CastRepository is already a @Singleton with @Inject constructor so Hilt provides it automatically without any @Provides entry
- **Files modified:** app/src/main/java/com/aircast/di/CastModule.kt
- **Verification:** `./gradlew :app:assembleDebug` — BUILD SUCCESSFUL
- **Committed in:** `0989b95`

---

**Total deviations:** 1 auto-fixed (Rule 1 — bug)
**Impact on plan:** The broken @Provides existed from 03-01 but was harmless until CastRepository was actually used in injection. Fix is correct and non-breaking. No scope creep.

## Issues Encountered

- MediaRouteButton import path: plan cited `androidx.media3.cast.ui.compose.MediaRouteButton` (experimental subpackage). Actual path in media3-cast 1.9.2 is `androidx.media3.cast.MediaRouteButton` (top-level Kt function). Verified from AAR before writing the file — no trial-and-error needed.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Full cast path is wired: URL input → CastViewModel.castUrl() → MediaItem → CastPlayer → Chromecast
- MediaRouteButton provides device switching UI out of the box
- CastViewModel and ChromecastProtocol are ready to be extended with playback controls (mini-player, progress bar) in 03-03
- ICastProtocol abstraction confirmed working — Phase 4 DlnaProtocol can implement the same interface

---
*Phase: 03-chromecast-foreground-service*
*Completed: 2026-03-16*

## Self-Check: PASSED

All artifacts confirmed present. All commits confirmed in git log.
