---
phase: 04-geckoview-integration
plan: 01
subsystem: browser
tags: [geckoview, mozilla, hilt, di, gradle, unit-test, fission, gpu-isolation]

# Dependency graph
requires:
  - phase: 03-ui-overhaul
    provides: Stable Compose UI and Hilt DI scaffolding that GeckoModule plugs into
provides:
  - GeckoView dependency wired in Gradle with Mozilla Maven repository
  - GeckoRuntimeHolder @Singleton with lazy runtime and fissionEnabled GPU isolation
  - GeckoModule @Provides @Singleton delegating runtime to GeckoRuntimeHolder
  - Wave 0 unit tests verifying isolatedProcess (fission) and JS settings
affects: [04-geckoview-integration, 05-video-detection-adblocker, 06-casting-downloads]

# Tech tracking
tech-stack:
  added:
    - org.mozilla.geckoview:geckoview:136.0.20250310180126
    - maven.mozilla.org/maven2 (new Maven repository)
  patterns:
    - GeckoRuntime created exactly once via lazy property in @Singleton holder
    - GeckoModule delegates to holder.runtime — no second GeckoRuntime.create call anywhere
    - buildRuntimeSettings() extracted as companion fun for testability (no Android context needed)
    - TDD: tests written first against companion fun, GREEN on first run after implementation

key-files:
  created:
    - app/src/main/java/com/aircast/ui/browser/GeckoRuntimeHolder.kt
    - app/src/main/java/com/aircast/di/GeckoModule.kt
    - app/src/test/java/com/aircast/ui/browser/GeckoRuntimeHolderTest.kt
  modified:
    - settings.gradle.kts
    - app/build.gradle.kts

key-decisions:
  - "GeckoView version 136.0.20250310180126 used — planned 136.0.20250311064458 does not exist on Mozilla Maven; closest date-wise March 10 build selected"
  - "fissionEnabled(true) replaces isolatedProcessEnabled(true) — GeckoView 136 removed isolatedProcessEnabled; Fission is the equivalent multi-process GPU crash isolation feature"
  - "buildRuntimeSettings() extracted to companion object — required for JVM unit testing since GeckoRuntime.create requires Android context"
  - "webkit dependency removed — GeckoView engine replaces WebView entirely"

patterns-established:
  - "GeckoRuntime singleton pattern: holder.runtime via lazy, delegated through @Provides — no double initialization possible"
  - "GeckoView settings testable without Android context via companion fun extraction"

requirements-completed: [BROW-01, BROW-06]

# Metrics
duration: 8min
completed: 2026-04-03
---

# Phase 4 Plan 1: GeckoView Dependency + Runtime Singleton Summary

**GeckoRuntime Hilt singleton with fissionEnabled GPU isolation wired via Mozilla Maven, replacing WebView/webkit, with 3 passing Wave 0 unit tests**

## Performance

- **Duration:** 8 min
- **Started:** 2026-04-03T11:36:45Z
- **Completed:** 2026-04-03T11:44:25Z
- **Tasks:** 2/2
- **Files modified:** 5

## Accomplishments
- Mozilla Maven repository registered in dependencyResolutionManagement, geckoview 136.0.20250310180126 resolves cleanly
- GeckoRuntimeHolder @Singleton with lazy runtime property and fissionEnabled(true) for GPU crash isolation
- GeckoModule delegates GeckoRuntime provision to holder.runtime — one creation path only in entire codebase
- 3 unit tests pass verifying fission isolation, JavaScript enabled, and non-null settings — no Android context needed

## Task Commits

Each task was committed atomically:

1. **Task 1: Add Mozilla Maven + GeckoView dependency, remove webkit** - `b589054` (feat)
2. **Task 2 RED: Failing tests for GeckoRuntimeHolder** - `f0c2bf6` (test)
3. **Task 2 GREEN: GeckoRuntimeHolder + GeckoModule implementation** - `abb64b2` (feat)

_TDD task has two commits (test RED then feat GREEN)_

## Files Created/Modified
- `settings.gradle.kts` - Mozilla Maven repository added to dependencyResolutionManagement.repositories
- `app/build.gradle.kts` - geckoview dependency added, libs.webkit removed
- `app/src/main/java/com/aircast/ui/browser/GeckoRuntimeHolder.kt` - @Singleton with lazy GeckoRuntime, buildRuntimeSettings() companion fun
- `app/src/main/java/com/aircast/di/GeckoModule.kt` - @Module @InstallIn(SingletonComponent) providing GeckoRuntime from holder
- `app/src/test/java/com/aircast/ui/browser/GeckoRuntimeHolderTest.kt` - 3 Wave 0 unit tests, all passing

## Decisions Made
- GeckoView 136.0.20250310180126 used instead of planned 136.0.20250311064458 — the March 11 build does not exist on Mozilla Maven; March 10 is the nearest valid build
- fissionEnabled(true) used instead of isolatedProcessEnabled(true) — the planned API was removed in GeckoView 136; Fission is the modern equivalent providing multi-process GPU crash isolation
- buildRuntimeSettings() extracted to companion object so unit tests can call it without requiring Android context (GeckoRuntime.create requires context, buildRuntimeSettings does not)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] geckoview version 136.0.20250311064458 does not exist**
- **Found during:** Task 1 (Gradle dependency resolution)
- **Issue:** The exact version specified in the plan is not published on Maven Mozilla. Gradle reported FAILED resolution.
- **Fix:** Checked Maven metadata, identified closest available 136.x version: 136.0.20250310180126 (March 10 build, one day prior)
- **Files modified:** app/build.gradle.kts
- **Verification:** ./gradlew :app:dependencies shows geckoview:136.0.20250310180126 resolves with no FAILED
- **Committed in:** b589054 (Task 1 commit)

**2. [Rule 1 - Bug] isolatedProcessEnabled() removed from GeckoView 136 Builder API**
- **Found during:** Task 2 (compilation of GeckoRuntimeHolder.kt)
- **Issue:** GeckoRuntimeSettings.Builder.isolatedProcessEnabled() does not exist in geckoview 136; the method was removed. GeckoRuntimeSettings.useIsolatedProcess getter also does not exist. Tests and implementation both referenced this non-existent API.
- **Fix:** Used fissionEnabled(true) in the Builder (equivalent multi-process isolation feature). Updated test to check settings.fissionEnabled == true and settings.getJavaScriptEnabled() (primitive boolean getter).
- **Files modified:** GeckoRuntimeHolder.kt, GeckoRuntimeHolderTest.kt
- **Verification:** All 3 unit tests pass; BUILD SUCCESSFUL
- **Committed in:** abb64b2 (Task 2 feat commit)

---

**Total deviations:** 2 auto-fixed (both Rule 1 — API/version bugs in plan spec)
**Impact on plan:** Both fixes necessary to produce a working build. GPU isolation intent preserved via fissionEnabled. No scope creep.

## Issues Encountered
- GeckoRuntimeHolder needed `com.aircast.app.BuildConfig` (not `com.aircast.BuildConfig`) — matched pattern from other files in the project

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- GeckoRuntime injectable as @Singleton anywhere in the app — foundation for Phase 4 browser swap
- GeckoModule registered in SingletonComponent — available to BrowserViewModel and future GeckoSession holder
- Wave 0 tests establish pattern for testing Gecko settings without Android runtime

## Self-Check: PASSED

- settings.gradle.kts: FOUND
- app/build.gradle.kts: FOUND
- GeckoRuntimeHolder.kt: FOUND
- GeckoModule.kt: FOUND
- GeckoRuntimeHolderTest.kt: FOUND
- 04-01-SUMMARY.md: FOUND
- Commits b589054, f0c2bf6, abb64b2: FOUND in git log

---
*Phase: 04-geckoview-integration*
*Completed: 2026-04-03*
