---
phase: 01-foundation
plan: 02
subsystem: theme
tags: [android, kotlin, compose, haze, glassmorphism, material3, theme, navigation, settings, hilt, datastore]

# Dependency graph
requires:
  - 01-01 (ThemeVariant enum, PreferencesRepository, MainViewModel, Hilt DI graph)
provides:
  - 4 complete darkColorScheme() definitions with all 29 Material3 color tokens
  - AirCastTheme composable with LocalHazeState CompositionLocal
  - GlassCard and GlassSurface reusable glass components
  - AppNavGraph with frosted glass NavigationBar (hazeSource + hazeEffect wired)
  - SettingsViewModel with theme switching via DataStore
  - SettingsScreen with working 4-variant theme picker (persists across restarts)
affects:
  - "02+: all phase screens use GlassCard/GlassSurface for premium glass aesthetic"
  - "01-03: SettingsScreen already has Account/Subscription stub rows ready for auth/billing"

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "hazeSource on NavHost content, hazeEffect on NavigationBar — not Scaffold's bottomBar"
    - "GlassCard/GlassSurface read LocalHazeState — hazeSource stays at root (AppNavGraph)"
    - "ThemeVariant.primaryColor() + displayName() helpers in ColorSchemes.kt — no hardcoded hex outside scheme file"
    - "SettingsViewModel writes DataStore → PreferencesRepository → MainViewModel StateFlow → AirCastTheme recomposes"
    - "HazeEffectScope.tints takes List<HazeTint> — HazeTint(Color) constructor, not raw Color list"

key-files:
  created:
    - "app/src/main/java/com/aircast/ui/theme/ColorSchemes.kt — 4 full darkColorScheme() + primaryColor()/displayName() helpers"
    - "app/src/main/java/com/aircast/ui/theme/GlassComponents.kt — GlassCard (hazeEffect 20dp) + GlassSurface (hazeEffect 24dp)"
    - "app/src/main/java/com/aircast/ui/settings/SettingsViewModel.kt — @HiltViewModel, themeVariant StateFlow, setThemeVariant()"
  modified:
    - "app/src/main/java/com/aircast/ui/theme/AppTheme.kt — replaced partial stub; ThemeVariant moved to ColorSchemes.kt; clean LocalHazeState + AirCastTheme"
    - "app/src/main/java/com/aircast/ui/navigation/AppNavGraph.kt — Box+Alignment.BottomCenter replacing Scaffold bottomBar; hazeSource on NavHost, hazeEffect on NavigationBar"
    - "app/src/main/java/com/aircast/ui/settings/SettingsScreen.kt — full theme picker with AnimatedVisibility, GlassCard rows, Snackbar stubs"

key-decisions:
  - "Box+Alignment.BottomCenter instead of Scaffold bottomBar: Scaffold clips NavHost content, preventing Haze from capturing pixels below nav bar — Box allows NavigationBar to float over hazeSource content"
  - "NavHost bottom padding is 80.dp fixed + navigationBarsPadding(): approximates nav bar height without needing WindowInsets callbacks in Box layout"
  - "ThemeVariant.primaryColor() in ColorSchemes.kt: plan required no hardcoded hex outside ColorSchemes.kt, but swatch colors needed to be fixed per variant regardless of current theme — extension function on the enum solves both"
  - "HazeTint constructor: Haze 1.5.4 HazeEffectScope.tints is List<HazeTint>, not List<Color> — HazeTint(color) wraps each Color"
  - "MaterialTheme.colorScheme in hazeEffect lambda fix: Modifier lambda is not @Composable, so colorScheme must be captured as vals before the modifier block"

# Metrics
duration: 6min
completed: 2026-03-16
---

# Phase 1 Plan 2: Glassmorphism Theme Engine Summary

**Four-variant dark glassmorphism theme with switchable color palettes, Haze frosted glass navigation bar, reusable GlassCard/GlassSurface components, and a DataStore-backed theme picker in Settings**

## Performance

- **Duration:** 6 min
- **Started:** 2026-03-16T11:10:24Z
- **Completed:** 2026-03-16T11:16:31Z
- **Tasks:** 2 of 2
- **Files created/modified:** 6

## Accomplishments

- ColorSchemes.kt: full 29-color darkColorScheme() for all 4 variants (Electric Cyan, Violet Pulse, Amber Fire, Neon Mint) with correct surfaceContainer* tokens — no hardcoded hex anywhere outside this file
- AppTheme.kt: clean replacement of 01-01 partial stub; LocalHazeState CompositionLocal provides HazeState to all descendants
- GlassComponents.kt: GlassCard and GlassSurface composables using hazeEffect — only hazeSource lives in AppNavGraph (follows Haze docs pitfall pattern)
- AppNavGraph: replaced Scaffold+bottomBar with Box+Alignment.BottomCenter so NavigationBar floats over NavHost content; frosted glass effect via hazeSource on NavHost + hazeEffect on NavigationBar
- SettingsViewModel: @HiltViewModel with SharingStarted.Eagerly StateFlow; theme changes propagate through DataStore → PreferencesRepository → MainViewModel → AirCastTheme recompose
- SettingsScreen: theme picker with AnimatedVisibility expand/collapse, 4 swatch cards, selected indicator (border + checkmark), all rows wrapped in GlassCard

## Task Commits

1. **Task 1: Four-variant color schemes, AirCastTheme, GlassCard/GlassSurface** - `c4847ff`
2. **Task 2: Haze nav bar wiring, SettingsViewModel, theme picker in Settings** - `de751be`

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Fixed @Composable-in-Modifier lambda for HazeEffect tints**
- **Found during:** Task 2 (compile)
- **Issue:** `MaterialTheme.colorScheme.surface` called inside `hazeEffect { tints = ... }` lambda — Modifier lambdas are not @Composable, causing "invocations can only happen from the context of a @Composable function" error
- **Fix:** Captured `navBarSurfaceColor` and `navBarPrimaryColor` as vals in the composable scope before the modifier chain
- **Files modified:** `app/src/main/java/com/aircast/ui/navigation/AppNavGraph.kt`
- **Commit:** `de751be`

**2. [Rule 2 - Missing critical functionality] Added ThemeVariant.primaryColor() and displayName() to ColorSchemes.kt**
- **Found during:** Task 2 (SettingsScreen implementation)
- **Issue:** Plan required no hardcoded hex outside ColorSchemes.kt, but Settings theme picker needs each variant's primary color for swatch rendering — these must be the fixed variant colors, not the current theme's colors
- **Fix:** Added `ThemeVariant.primaryColor()` and `ThemeVariant.displayName()` extension functions in ColorSchemes.kt so SettingsScreen references scheme-defined colors via helper functions
- **Files modified:** `app/src/main/java/com/aircast/ui/theme/ColorSchemes.kt`
- **Commit:** `de751be`

## Self-Check

**Files verified:**
- `app/src/main/java/com/aircast/ui/theme/ColorSchemes.kt` — EXISTS
- `app/src/main/java/com/aircast/ui/theme/GlassComponents.kt` — EXISTS
- `app/src/main/java/com/aircast/ui/theme/AppTheme.kt` — EXISTS
- `app/src/main/java/com/aircast/ui/settings/SettingsViewModel.kt` — EXISTS
- `app/src/main/java/com/aircast/ui/settings/SettingsScreen.kt` — EXISTS
- `app/src/main/java/com/aircast/ui/navigation/AppNavGraph.kt` — EXISTS

**Commits verified:**
- `c4847ff` — EXISTS (Task 1)
- `de751be` — EXISTS (Task 2)

## Self-Check: PASSED

## Next Phase Readiness
- Theme engine complete: GlassCard/GlassSurface available for Phase 2 device cards
- All 4 theme variants ready; theme picker + persistence working
- Phase 2 device screens: use GlassCard as container, hazeSource already in AppNavGraph
- Plan 01-03: SettingsScreen Account/Subscription rows already stubbed, just need ViewModel logic wired

---
*Phase: 01-foundation*
*Completed: 2026-03-16*
