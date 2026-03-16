---
phase: 01-foundation
plan: 01
subsystem: infra
tags: [android, kotlin, hilt, room, compose, navigation, datastore, haze, material3]

# Dependency graph
requires: []
provides:
  - Compilable Android app with Kotlin 2.2.21, AGP 8.7.3, KSP 2.2.21-2.0.5
  - Hilt 2.56.1 DI graph wired (AppModule, SingletonComponent)
  - Room DB v1 with HistoryEntry + Bookmark entities and DAOs
  - DataStore PreferencesRepository with ThemeVariant Flow
  - 5 type-safe @Serializable Navigation routes with fadeIn/fadeOut transitions
  - 4-variant dark theme system (Electric Cyan, Violet Pulse, Amber Fire, Neon Mint)
  - All Phase 1 domain models (CastDevice, CastState, MediaItem, SubtitleTrack, QueueItem, HistoryEntry, Bookmark, IptvChannel, IptvPlaylist)
  - All dependency stubs for Phase 2+ (OkHttp, Coil, Media3, Billing, AdMob, Credentials)
affects:
  - "01-02: theme/settings VM depends on ThemeVariant enum + PreferencesRepository"
  - "01-03: auth/billing uses AppModule + AirCastApp lifecycle hooks"
  - "02+: all phases use domain models and Hilt DI graph from this plan"

# Tech tracking
tech-stack:
  added:
    - "Kotlin 2.2.21 (upgraded from 2.0.21 for library compat — see deviations)"
    - "AGP 8.7.3"
    - "KSP 2.2.21-2.0.5 (matched to Kotlin 2.2.21)"
    - "Hilt 2.56.1 + hiltAndroidx 1.2.0"
    - "Room 2.7.1"
    - "Compose BOM 2024.12.01 (Compose 1.7.x, Material3 1.3.1)"
    - "Navigation Compose 2.8.9 (type-safe Serializable routes)"
    - "Haze 1.5.4 (glassmorphism via hazeSource/hazeEffect)"
    - "DataStore 1.1.1"
    - "OkHttp 5.0.0 (stub)"
    - "Coil 3.1.0 (stub)"
    - "Media3 1.9.2 (stubs: exoplayer, ui, session)"
    - "Play Billing 8.3.0 (stub)"
    - "Play Services Ads 25.0.0 (stub)"
    - "Credentials 1.5.0 (stub)"
  patterns:
    - "Single-activity architecture: MainActivity hosts NavHost"
    - "Type-safe navigation: @Serializable object routes, composable<Route> destinations"
    - "Hilt @Singleton modules: Room/DataStore/OkHttp provided in AppModule"
    - "ThemeVariant drives MaterialTheme via StateFlow in MainViewModel"
    - "HazeState via CompositionLocal (LocalHazeState) — not ViewModel"
    - "Room exportSchema=true with ksp arg room.schemaLocation for migration safety"

key-files:
  created:
    - "gradle/libs.versions.toml — version catalog for all Phase 1 dependencies"
    - "app/src/main/java/com/aircast/AirCastApp.kt — @HiltAndroidApp Application"
    - "app/src/main/java/com/aircast/MainActivity.kt — @AndroidEntryPoint, setContent"
    - "app/src/main/java/com/aircast/ui/navigation/AppNavGraph.kt — NavHost + NavigationBar"
    - "app/src/main/java/com/aircast/ui/navigation/Destinations.kt — 5 @Serializable routes"
    - "app/src/main/java/com/aircast/ui/theme/AppTheme.kt — AirCastTheme + ThemeVariant + LocalHazeState"
    - "app/src/main/java/com/aircast/data/db/AirCastDatabase.kt — Room DB v1"
    - "app/src/main/java/com/aircast/di/AppModule.kt — Hilt @Singleton providers"
    - "app/schemas/com.aircast.data.db.AirCastDatabase/1.json — Room schema v1"
  modified:
    - "gradle/libs.versions.toml — updated kotlin/ksp/haze/composeBom/navigation versions from plan (see deviations)"

key-decisions:
  - "Kotlin 2.2.21 instead of 2.0.21: billing-ktx 8.3.0, play-services-ads 25.0.0, okhttp 5.0.0 compile with Kotlin 2.2 metadata — incompatible with 2.0.x KSP"
  - "Compose BOM 2024.12.01 instead of 2025.12.00: newer BOM maps lifecycle to 2.9.x which requires AGP 8.9.1+ and compileSdk 36"
  - "Navigation 2.8.9 instead of 2.9.7: 2.9.x pulls navigationevent 1.0.1 and activity 1.12.x requiring AGP 8.9.1+"
  - "Haze 1.5.4 instead of 1.7.2: 1.7.x depends on JetBrains Compose 1.10.0 which pulls activity 1.12.x"
  - "android:Theme.Black.NoTitleBar as XML parent: no Material3/MaterialComponents XML theme available without extra dependency"
  - "material-icons-extended added: standard Icons.Default missing Cast, Tv, QueueMusic, VideoLibrary, Palette, Stars, ChevronRight"
  - "Media3 individual libs instead of BOM: media3-bom does not exist on Maven/Google"

patterns-established:
  - "AGP 8.7.3 ceiling: do NOT upgrade past Compose BOM 2024.12.01 or Navigation 2.8.x until AGP is upgraded to 8.9.1+"
  - "Kotlin version must match library metadata: check kotlin_module metadata version when adding new Google/JetBrains libs"

# Metrics
duration: 29min
completed: 2026-03-16
---

# Phase 1 Plan 1: AirCast Android Project Foundation Summary

**Compilable Android app with 5-tab dark-themed scaffold, Hilt DI wired, Room DB initialized, type-safe Navigation with fadeIn/fadeOut transitions, all domain models, and dependency stubs for Phase 2–8**

## Performance

- **Duration:** 29 min
- **Started:** 2026-03-16T10:35:39Z
- **Completed:** 2026-03-16T11:05:31Z
- **Tasks:** 2 of 2
- **Files created:** 38

## Accomplishments
- Android project bootstrapped from zero with AGP 8.7.3 + Kotlin 2.2.21, compiles to 28MB debug APK
- Hilt DI graph fully wired: Room DB, DataStore, OkHttp as @Singleton providers in AppModule
- 5-screen bottom navigation with @Serializable type-safe routes and fadeIn(220ms)/fadeOut(180ms) tab transitions
- 9 domain models (pure Kotlin), 2 Room entities with DAOs, Room schema v1 exported
- 4-variant dark theme system with HazeState via CompositionLocal, driven by MainViewModel StateFlow
- All Phase 2–8 dependency stubs declared (OkHttp, Coil, Media3, Billing, AdMob, Credentials)

## Task Commits

Each task was committed atomically:

1. **Task 1: Gradle modules, version catalog, all dependencies** - `4c181a3` (chore)
2. **Task 2: Domain models, Hilt DI, Room DB, Navigation, 5-screen scaffold** - `6131acd` (feat)

## Files Created/Modified

- `settings.gradle.kts` — project structure, plugin + dependency repos
- `build.gradle.kts` — root plugin declarations
- `gradle/libs.versions.toml` — version catalog (38 libraries)
- `gradle.properties` — android.useAndroidX=true, parallel builds
- `app/build.gradle.kts` — app module: applicationId, minSdk 26, compileSdk 35, all deps
- `app/src/main/AndroidManifest.xml` — INTERNET permission, AdMob test ID, network security
- `app/src/main/res/xml/network_security_config.xml` — cleartext for local IPs (DLNA Phase 4)
- `app/src/main/res/values/themes.xml` — dark window background, no white flash
- `app/src/main/java/com/aircast/AirCastApp.kt` — @HiltAndroidApp
- `app/src/main/java/com/aircast/MainActivity.kt` — single-activity host, setContent
- `app/src/main/java/com/aircast/ui/navigation/Destinations.kt` — BrowserRoute, DevicesRoute, QueueRoute, LibraryRoute, SettingsRoute
- `app/src/main/java/com/aircast/ui/navigation/AppNavGraph.kt` — NavHost + NavigationBar with fade transitions
- `app/src/main/java/com/aircast/ui/theme/AppTheme.kt` — ThemeVariant enum, 4 darkColorScheme()s, AirCastTheme, LocalHazeState
- `app/src/main/java/com/aircast/ui/theme/Type.kt` — AirCastTypography (Material3 default)
- `app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt` — URL bar + disabled cast icon
- `app/src/main/java/com/aircast/ui/devices/DevicesScreen.kt` — empty state + scan snackbar
- `app/src/main/java/com/aircast/ui/queue/QueueScreen.kt` — empty state
- `app/src/main/java/com/aircast/ui/library/LibraryScreen.kt` — tab row (History/Bookmarks)
- `app/src/main/java/com/aircast/ui/settings/SettingsScreen.kt` — list items with chevrons
- `app/src/main/java/com/aircast/ui/main/MainViewModel.kt` — @HiltViewModel, themeVariant StateFlow
- `app/src/main/java/com/aircast/domain/model/` — 9 data class files
- `app/src/main/java/com/aircast/data/db/` — AirCastDatabase, HistoryDao, BookmarkDao
- `app/src/main/java/com/aircast/data/datastore/PreferencesRepository.kt`
- `app/src/main/java/com/aircast/di/AppModule.kt` — 6 @Singleton providers
- `app/schemas/com.aircast.data.db.AirCastDatabase/1.json` — Room schema export

## Decisions Made

All library version changes from the plan's research file were forced by AGP 8.7.3 compatibility:
- Compose BOM 2025.12.00 → 2024.12.01: BOM 2025 maps lifecycle to 2.9.x which requires AGP 8.9.1+ and compileSdk 36
- Navigation 2.9.7 → 2.8.9: 2.9.x transitively pulls `androidx.navigationevent:1.0.1` requiring AGP 8.9.1+
- Haze 1.7.2 → 1.5.4: Haze 1.7.x uses JetBrains Compose 1.10.0 → activity 1.12.x → AGP 8.9.1+ required
- Kotlin 2.0.21 → 2.2.21: billing-ktx 8.3.0 and play-services-ads 25.0.0 are compiled with Kotlin 2.2.0 metadata, incompatible with Kotlin 2.0.x KSP processor
- KSP 2.0.21-1.0.28 → 2.2.21-2.0.5: must match Kotlin version exactly

**Key insight:** AGP 8.7.3 is the ceiling for this project. The entire dependency chain must stay below the AGP 8.9.1 / compileSdk 36 requirement boundary. For Plan 01-02 onward, do NOT upgrade Compose BOM above 2024.12.01 or Navigation above 2.8.x.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Added Kotlin Compose Compiler plugin**
- **Found during:** Task 1 (Gradle configuration)
- **Issue:** Kotlin 2.0+ requires the explicit `org.jetbrains.kotlin.plugin.compose` plugin; build failed with "Starting in Kotlin 2.0, the Compose Compiler Gradle plugin is required"
- **Fix:** Added `id("org.jetbrains.kotlin.plugin.compose")` to root and app build files; removed manual `composeOptions.kotlinCompilerExtensionVersion`
- **Files modified:** `build.gradle.kts`, `app/build.gradle.kts`
- **Verification:** Build no longer fails with compose compiler error
- **Committed in:** `4c181a3` (Task 1 commit)

**2. [Rule 3 - Blocking] Replaced media3-bom with individual Media3 libs**
- **Found during:** Task 1 (dependency resolution)
- **Issue:** `androidx.media3:media3-bom` does not exist on Google Maven or Maven Central — 404
- **Fix:** Replaced BOM dependency with individual stubs: `media3-exoplayer`, `media3-ui`, `media3-session` at version 1.9.2
- **Files modified:** `gradle/libs.versions.toml`, `app/build.gradle.kts`
- **Verification:** Dependencies resolve without error
- **Committed in:** `4c181a3` (Task 1 commit)

**3. [Rule 3 - Blocking] Downgraded Compose BOM, Navigation, Haze for AGP 8.7.3 compatibility**
- **Found during:** Task 1 (dependency check) and Task 2 (first build attempt)
- **Issue:** Compose BOM 2025.12.00 + Navigation 2.9.7 + Haze 1.7.2 all transitively pull `androidx.activity:1.12.2` and `navigationevent:1.0.1` which require AGP 8.9.1+ and compileSdk 36
- **Fix:** BOM → 2024.12.01, Navigation → 2.8.9, Haze → 1.5.4
- **Files modified:** `gradle/libs.versions.toml`
- **Verification:** `checkDebugAarMetadata` no longer reports AGP 8.9.1 requirements
- **Committed in:** `6131acd` (Task 2 commit)

**4. [Rule 3 - Blocking] Upgraded Kotlin 2.0.21 → 2.2.21 + KSP 2.2.21-2.0.5**
- **Found during:** Task 2 (first Kotlin compile)
- **Issue:** `billing-ktx:8.3.0`, `play-services-ads:25.0.0`, `okhttp:5.0.0` compiled with Kotlin metadata 2.2.0; KSP 2.0.21 treats this as "incompatible version" and fails
- **Fix:** Upgraded kotlin and ksp in libs.versions.toml and root build.gradle.kts
- **Files modified:** `gradle/libs.versions.toml`, `build.gradle.kts`
- **Verification:** `compileDebugKotlin` produces only warnings, no errors
- **Committed in:** `6131acd` (Task 2 commit)

**5. [Rule 3 - Blocking] Added material-icons-extended dependency**
- **Found during:** Task 2 (first compile attempt)
- **Issue:** Icons used in screens (Cast, Tv, QueueMusic, VideoLibrary, Palette, Stars, ChevronRight) are not in the default `Icons.Default` set — they're in `material-icons-extended`
- **Fix:** Added `compose-material-icons-extended` to libs.versions.toml and app/build.gradle.kts
- **Files modified:** `gradle/libs.versions.toml`, `app/build.gradle.kts`
- **Verification:** All icon references resolve without "Unresolved reference" errors
- **Committed in:** `6131acd` (Task 2 commit)

**6. [Rule 1 - Bug] Fixed PreferenceDataStoreFactory import**
- **Found during:** Task 2 (compile)
- **Issue:** Wrong import `androidx.datastore.preferences.PreferenceDataStoreFactory` — correct is `androidx.datastore.preferences.core.PreferenceDataStoreFactory`
- **Fix:** Corrected import in AppModule.kt
- **Files modified:** `app/src/main/java/com/aircast/di/AppModule.kt`
- **Committed in:** `6131acd` (Task 2 commit)

**7. [Rule 1 - Bug] Fixed Haze rememberHazeState() missing**
- **Found during:** Task 2 (compile)
- **Issue:** `rememberHazeState()` does not exist in Haze 1.5.4; API uses plain `HazeState()` constructor
- **Fix:** Replaced `rememberHazeState()` with `remember { HazeState() }` in AppTheme.kt
- **Files modified:** `app/src/main/java/com/aircast/ui/theme/AppTheme.kt`
- **Committed in:** `6131acd` (Task 2 commit)

**8. [Rule 3 - Blocking] Fixed XML theme parent to android:Theme.Black.NoTitleBar**
- **Found during:** Task 2 (resource processing)
- **Issue:** Plan specified `Theme.Material3.DayNight.NoActionBar` as XML parent but this requires a separate Material3 XML dependency not in scope; AAPT fails with "resource not found"
- **Fix:** Used built-in `android:Theme.Black.NoTitleBar` — window appearance controlled entirely by Compose after launch anyway
- **Files modified:** `app/src/main/res/values/themes.xml`
- **Committed in:** `6131acd` (Task 2 commit)

---

**Total deviations:** 8 auto-fixed (5 Rule 3 blocking, 2 Rule 1 bug, 1 Rule 3 blocking)
**Impact on plan:** All fixes necessary for compilation. No scope changes. Core deliverables match plan exactly. Version corrections documented for future phases.

## Issues Encountered

- AGP 8.7.3 is incompatible with the library versions specified in the research file. The research was accurate for a newer AGP — the plan's version table needs to be used as a reference but every version must be validated against the AGP ceiling. The deviations section documents the exact compatibility boundary.
- `media3-bom` artifact does not exist despite being a common documentation recommendation — individual Media3 libs must always be used with explicit version refs.

## Self-Check

**Files verified:**
- `app/build/outputs/apk/debug/app-debug.apk` — EXISTS (28MB)
- `app/schemas/com.aircast.data.db.AirCastDatabase/1.json` — EXISTS (Room schema v1)
- `app/src/main/java/com/aircast/di/AppModule.kt` — EXISTS

**Commits verified:**
- `4c181a3` — EXISTS (Task 1: Gradle scaffold)
- `6131acd` — EXISTS (Task 2: All Kotlin sources)

## Self-Check: PASSED

## Next Phase Readiness
- Foundation complete: app compiles and produces APK, ready for Plan 01-02 (theme/settings) and 01-03 (auth/billing)
- Plan 01-02: ThemeVariant enum + PreferencesRepository + MainViewModel all wired and ready
- Plan 01-03: AppModule has OkHttp stub, BillingClient and CredentialManager deps declared — just need to add providers
- **IMPORTANT for all future plans:** Stay on Compose BOM 2024.12.01 + Navigation 2.8.x until AGP is upgraded to 8.9.1+. See deviations section for full compatibility boundary.

---
*Phase: 01-foundation*
*Completed: 2026-03-16*
