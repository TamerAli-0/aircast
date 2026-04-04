---
phase: 07-play-store-launch
plan: 01
subsystem: infra
tags: [r8, proguard, minification, android, manifest, foreground-service, geckoview, connectsdk, jcifs-ng, nanohttpd, gson]

# Dependency graph
requires:
  - phase: 06-casting-downloads-hardening
    provides: complete cast/download pipeline that R8 rules must preserve
provides:
  - R8-enabled release APK builds cleanly with BUILD SUCCESSFUL
  - Complete proguard keep rules for 5 reflection-heavy libraries
  - Android 14+ foreground service compliance via connectedDevice type
  - Confirmed absence of hardcoded streaming site URLs
affects: [play-store-submission, signing, bundle-upload]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Downloadable font XML files must not contain self-referencing <font> child elements when using fontProviderAuthority"
    - "jcifs-ng transitive deps (snakeyaml, slf4j, eddsa) require -dontwarn suppression for Android R8"
    - "foregroundServiceType mediaPlayback|connectedDevice required for cast services on Android 14+"

key-files:
  created: []
  modified:
    - app/build.gradle.kts
    - app/proguard-rules.pro
    - app/src/main/AndroidManifest.xml
    - app/src/main/res/font/inter_bold.xml
    - app/src/main/res/font/inter_medium.xml
    - app/src/main/res/font/inter_regular.xml
    - app/src/main/res/font/inter_semibold.xml

key-decisions:
  - "jcifs-ng transitive deps suppressed via -dontwarn (not -ignorewarnings globally) — precise suppression avoids masking real issues"
  - "Font XML <font> child elements removed — fontProviderAuthority pattern does not use child font elements, self-reference is invalid"

patterns-established:
  - "R8 keep rules colocated in proguard-rules.pro alongside existing Room/Hilt rules"

requirements-completed: [STORE-01, STORE-02, STORE-04]

# Metrics
duration: 30min
completed: 2026-04-04
---

# Phase 7 Plan 1: R8 Minification & Manifest Compliance Summary

**R8-enabled release APK with complete keep rules for GeckoView/ConnectSDK/jcifs-ng/NanoHTTPD/Gson, plus Android 14+ foreground service type compliance on CastPlaybackService**

## Performance

- **Duration:** ~30 min
- **Started:** 2026-04-04T20:58:00Z
- **Completed:** 2026-04-04T21:28:44Z
- **Tasks:** 2/2
- **Files modified:** 7

## Accomplishments

- Release APK builds with `isMinifyEnabled=true` and `isShrinkResources=true` — `BUILD SUCCESSFUL`
- Complete proguard keep rules for all 5 reflection-heavy libraries (GeckoView, ConnectSDK, jcifs-ng, NanoHTTPD, Gson)
- `FOREGROUND_SERVICE_CONNECTED_DEVICE` permission + `mediaPlayback|connectedDevice` type on CastPlaybackService
- Zero hardcoded streaming site URLs confirmed in Kotlin source (STORE-04 pass)
- All unit tests pass with no regressions

## Task Commits

Each task was committed atomically:

1. **Task 1: Enable R8 and write complete proguard keep rules** - `2bbcb74` (feat)
2. **Task 2: Add connectedDevice foreground service type and verify no hardcoded URLs** - `f3b31d1` (feat)

## Files Created/Modified

- `app/build.gradle.kts` - Added `isMinifyEnabled=true`, `isShrinkResources=true` to release block
- `app/proguard-rules.pro` - Added keep rules for GeckoView, ConnectSDK, jcifs-ng, NanoHTTPD, Gson; dontwarn for jcifs-ng transitive deps
- `app/src/main/AndroidManifest.xml` - Added `FOREGROUND_SERVICE_CONNECTED_DEVICE` permission; updated CastPlaybackService foregroundServiceType
- `app/src/main/res/font/inter_bold.xml` - Removed self-referencing `<font>` child element (auto-fix)
- `app/src/main/res/font/inter_medium.xml` - Removed self-referencing `<font>` child element (auto-fix)
- `app/src/main/res/font/inter_regular.xml` - Removed self-referencing `<font>` child element (auto-fix)
- `app/src/main/res/font/inter_semibold.xml` - Removed self-referencing `<font>` child element (auto-fix)

## Decisions Made

- Used targeted `-dontwarn` rules per missing class (not `-ignorewarnings`) to preserve R8's ability to catch real missing class errors
- Removed `<font>` child elements from downloadable font XML files — the fontProviderAuthority pattern does not use child elements; they were causing ResourceCycle lint errors

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] jcifs-ng transitive dependency dontwarn rules missing**
- **Found during:** Task 1 (first R8 build attempt)
- **Issue:** R8 reported `Missing class` errors for `java.beans.*`, `org.slf4j.impl.StaticLoggerBinder`, `sun.security.x509.X509Key` — transitive deps of jcifs-ng not available on Android
- **Fix:** Added 7 targeted `-dontwarn` entries for `java.beans.*`, `org.slf4j.impl.StaticLoggerBinder`, `sun.security.x509.X509Key`
- **Files modified:** `app/proguard-rules.pro`
- **Verification:** R8 completed without errors on second build
- **Committed in:** `2bbcb74` (Task 1 commit)

**2. [Rule 1 - Bug] ResourceCycle lint fatal errors in downloadable font XML files**
- **Found during:** Task 1 (lintVitalRelease stage after R8 passed)
- **Issue:** All 4 Inter font XML files contained a `<font>` child element that referenced itself (e.g., `@font/inter_bold` inside `inter_bold.xml`). This is invalid for fontProviderAuthority-based fonts; the font is defined by the provider query, not by child elements.
- **Fix:** Removed the `<font>` child element from all 4 font XML files; kept the `<font-family>` with fontProviderAuthority/Query/Package/Certs attributes intact
- **Files modified:** `app/src/main/res/font/inter_bold.xml`, `inter_medium.xml`, `inter_regular.xml`, `inter_semibold.xml`
- **Verification:** `lintVitalRelease` passes, `assembleRelease` BUILD SUCCESSFUL
- **Committed in:** `2bbcb74` (Task 1 commit)

---

**Total deviations:** 2 auto-fixed (2x Rule 1 bugs)
**Impact on plan:** Both auto-fixes required for release build to succeed. No scope creep — both were blocking the primary task objective.

## Issues Encountered

- R8 completed on first pass but `lintVitalRelease` blocked the build due to pre-existing font XML `ResourceCycle` errors. These were blocking issues caused by the same task (enabling minification activates lintVitalRelease in release builds).

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Release APK build is clean and Play Store ready from a build-config perspective
- Next step in phase 7 will be signing configuration and AAB generation
- No blockers — all 5 critical libraries preserved through R8

## Self-Check: PASSED

- app/build.gradle.kts: FOUND
- app/proguard-rules.pro: FOUND
- app/src/main/AndroidManifest.xml: FOUND
- 07-01-SUMMARY.md: FOUND
- Commit 2bbcb74: FOUND
- Commit f3b31d1: FOUND

---
*Phase: 07-play-store-launch*
*Completed: 2026-04-04*
