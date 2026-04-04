---
phase: 03-ui-overhaul
plan: "01"
subsystem: ui
tags: [inter, downloadable-fonts, typography, theme-picker, compose, material3]

# Dependency graph
requires:
  - phase: 02-bug-sweep
    provides: SettingsScreen with inline ThemePicker + SettingsViewModel.setThemeVariant
  - phase: 01-code-cleanup
    provides: ColorSchemes.kt with ThemeVariant enum, PureBlackColors, primaryColor/displayName extensions

provides:
  - InterFontFamily with 4 weights (Normal/Medium/SemiBold/Bold) via Android Downloadable Fonts
  - AirCastTypography with 4 named roles (bodyMedium, labelSmall, titleMedium, titleLarge)
  - ThemePicker.kt standalone composable replacing inline implementation in SettingsScreen
  - ThemeVariantTest.kt covering PureBlack surface/background and 6-variant contract

affects: [03-ui-overhaul, all screens using MaterialTheme typography, SettingsScreen]

# Tech tracking
tech-stack:
  added:
    - Android Downloadable Fonts API (GMS font provider for Inter)
    - GMS font certs (font_certs.xml — required for downloadable fonts in release builds)
  patterns:
    - Downloadable fonts via res/font/*.xml pointing to com.google.android.gms.fonts provider
    - Typography roles defined in Type.kt, consumed by AppTheme.kt via AirCastTypography
    - Composable extraction pattern: inner content of AnimatedVisibility moved to standalone ThemePicker.kt

key-files:
  created:
    - app/src/main/java/com/aircast/ui/theme/Type.kt
    - app/src/main/java/com/aircast/ui/settings/ThemePicker.kt
    - app/src/main/res/font/inter_regular.xml
    - app/src/main/res/font/inter_medium.xml
    - app/src/main/res/font/inter_semibold.xml
    - app/src/main/res/font/inter_bold.xml
    - app/src/main/res/values/font_certs.xml
    - app/src/test/java/com/aircast/ui/theme/ThemeVariantTest.kt
  modified:
    - app/src/main/java/com/aircast/ui/settings/SettingsScreen.kt

key-decisions:
  - "R import in Type.kt uses com.aircast.app.R (applicationId), not com.aircast.R — confirmed from build.gradle.kts"
  - "font_certs.xml created with dev+prod GMS certs — required by Android Downloadable Fonts API or resources fail to link"
  - "ThemePicker keeps allThemeVariants list private inside ThemePicker.kt — caller has no list management"
  - "CircleShape/background/border/Check imports kept in SettingsScreen — all still used by account section and other pickers"

patterns-established:
  - "Downloadable font pattern: res/font/*.xml with GMS provider + res/values/font_certs.xml for cert arrays"
  - "Composable extraction: AnimatedVisibility outer stays in caller, inner content moves to dedicated file"

requirements-completed: [UI-02, UI-03]

# Metrics
duration: 4min
completed: 2026-04-03
---

# Phase 3 Plan 1: Typography + ThemePicker Extraction Summary

**Inter downloadable font (4 weights) wired into AirCastTypography with 4 roles; inline theme picker extracted to standalone ThemePicker composable; 5 unit tests GREEN**

## Performance

- **Duration:** ~4 min
- **Started:** 2026-04-03T05:39:45Z
- **Completed:** 2026-04-03T05:44:07Z
- **Tasks:** 3/3
- **Files modified:** 9

## Accomplishments
- Replaced Roboto stub in Type.kt with Inter via Android Downloadable Fonts (GMS provider) with 4 weights and 4 named TextStyle roles
- Extracted inline theme picker (47 lines) from SettingsScreen into standalone ThemePicker composable with `current`/`onSelect` contract
- ThemeVariantTest.kt covers PureBlackColors surface/background == Color.Black, SYSTEM_DYNAMIC has primary color, 6 variants exist, all have non-blank display names — all 5 GREEN

## Task Commits

Each task was committed atomically:

1. **Task 1: Write ThemeVariant unit tests** - `90efe1b` (test)
2. **Task 2: Upgrade Type.kt with Inter downloadable font + 4 typography roles** - `64e3ec7` (feat)
3. **Task 3: Extract ThemePicker composable + update SettingsScreen** - `74cdaf9` (feat)

**Plan metadata:** _(docs commit follows)_

## Files Created/Modified

- `app/src/main/java/com/aircast/ui/theme/Type.kt` — InterFontFamily (4 weights) + AirCastTypography (4 roles)
- `app/src/main/java/com/aircast/ui/settings/ThemePicker.kt` — Standalone ThemePicker(current, onSelect) composable
- `app/src/main/java/com/aircast/ui/settings/SettingsScreen.kt` — Removed allThemeVariants list; replaced inline Row with ThemePicker call
- `app/src/main/res/font/inter_regular.xml` — Downloadable font declaration, weight 400
- `app/src/main/res/font/inter_medium.xml` — Downloadable font declaration, weight 500
- `app/src/main/res/font/inter_semibold.xml` — Downloadable font declaration, weight 600
- `app/src/main/res/font/inter_bold.xml` — Downloadable font declaration, weight 700
- `app/src/main/res/values/font_certs.xml` — GMS dev+prod certificate arrays for font provider
- `app/src/test/java/com/aircast/ui/theme/ThemeVariantTest.kt` — 5 unit tests for UI-02/UI-03 contracts

## Decisions Made

- **R import:** Type.kt imports `com.aircast.app.R` because the applicationId in build.gradle.kts is `com.aircast.app`, not `com.aircast`
- **font_certs.xml:** Android Downloadable Fonts requires `@array/com_google_android_gms_fonts_certs` to be resolvable at resource link time; missing certs cause build failure even before runtime
- **ThemePicker ownership of list:** `allThemeVariants` private val moved inside ThemePicker.kt — callers only pass `current` and `onSelect`
- **Import retention in SettingsScreen:** CircleShape, background, border, and Check all remain used by account avatar, SettingsCard border, and other inline pickers — no dead import removal needed

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Correct R class import in Type.kt**
- **Found during:** Task 2 (Type.kt implementation)
- **Issue:** Plan specified `import com.aircast.R` but applicationId is `com.aircast.app`, causing "Unresolved reference 'R'" compile error
- **Fix:** Changed import to `import com.aircast.app.R`
- **Files modified:** `app/src/main/java/com/aircast/ui/theme/Type.kt`
- **Verification:** `./gradlew :app:compileDebugKotlin` — BUILD SUCCESSFUL
- **Committed in:** `64e3ec7` (Task 2 commit)

**2. [Rule 3 - Blocking] Create font_certs.xml for GMS font provider**
- **Found during:** Task 2 (font XML files)
- **Issue:** Font XML files reference `@array/com_google_android_gms_fonts_certs` which must exist in res/values; missing it causes resource linking failure
- **Fix:** Created `app/src/main/res/values/font_certs.xml` with standard GMS dev+prod certificate arrays
- **Files modified:** `app/src/main/res/values/font_certs.xml` (created)
- **Verification:** Resource linking succeeds, `./gradlew :app:compileDebugKotlin` — BUILD SUCCESSFUL
- **Committed in:** `64e3ec7` (Task 2 commit)

---

**Total deviations:** 2 auto-fixed (2 blocking — Rule 3)
**Impact on plan:** Both fixes required for build to succeed. No scope creep — font_certs.xml is a standard companion to downloadable font XMLs.

## Issues Encountered
None beyond the two auto-fixed blocking issues above.

## User Setup Required
None — no external service configuration required.

## Next Phase Readiness
- Inter typography system is live; all screens using `MaterialTheme.typography` now render Inter at runtime (font download happens via GMS on first app launch)
- ThemePicker composable is standalone and reusable — can be embedded anywhere in the UI
- ThemeVariantTest baseline established — any future ColorSchemes changes will be caught
- Ready for Plan 03-02 (next UI overhaul plan)

---
*Phase: 03-ui-overhaul*
*Completed: 2026-04-03*

## Self-Check: PASSED

- Type.kt: FOUND
- ThemePicker.kt: FOUND
- inter_regular.xml: FOUND
- font_certs.xml: FOUND
- ThemeVariantTest.kt: FOUND
- 03-01-SUMMARY.md: FOUND
- Commit 90efe1b (test — Task 1): FOUND
- Commit 64e3ec7 (feat — Task 2): FOUND
- Commit 74cdaf9 (feat — Task 3): FOUND
