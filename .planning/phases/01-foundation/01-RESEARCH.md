# Phase 1: Foundation - Research

**Researched:** 2026-03-16
**Domain:** Android project scaffold — Hilt DI, Room DB, Material3 multi-theme, Haze glassmorphism, Credential Manager (Google Sign-In), Play Billing 8
**Confidence:** HIGH (all major findings verified via official docs or official releases)

---

## Summary

Phase 1 establishes every load-bearing layer: the project compiles, the DI graph is wired, all domain models exist, Room is initialized, the glassmorphism theme system renders 4 switchable variants, Google Sign-In persists across restarts, and the Play Billing subscription flow completes in sandbox. Every subsequent phase builds on top of this without refactoring.

The stack matches the developer's existing FlipDroid/OmniStream-Beta build config almost exactly, with three version corrections discovered during research: Hilt must be **2.56.1** (not 2.51.1 — outdated; 2.59+ dropped AGP 8 support; 2.56.2 has a Gradle sync bug), Play Billing must be **8.3.0** (7.x is the minimum compliance threshold but not the recommended starting point for a new project), and Credentials must be **1.5.0 stable** (the old Google Sign-In SDK is deprecated and being removed in 2025). Navigation is now at 2.9.7 with type-safe `@Serializable` routes — a significant ergonomics improvement over string-based routes.

The glassmorphism system requires two cooperative decisions: Haze 1.7.x drives the blur via `hazeSource`/`hazeEffect` modifiers, while Material3 provides the four `darkColorScheme()` objects that vary accent colors across theme variants. These must be wired together in Phase 1 because every subsequent screen inherits from the theme system — retrofitting it later would require touching every screen. AdMob (GMA SDK 25.0.0) is a Phase 1 concern only as an initialization stub; real ad placements happen when specific screens are built.

**Primary recommendation:** Scaffold with Hilt 2.56.1, set up 4 `darkColorScheme()` objects, wire Haze via `LocalHazeState` composition local, stub auth + billing with real SDK init (so later phases don't have to add dependencies), and declare all domain models as Hilt-injectable data classes with no logic.

---

## Standard Stack

### Core (Phase 1 specific — confirmed versions)

| Library | Version | Purpose | Why This Version |
|---------|---------|---------|-----------------|
| Kotlin | 2.0.21 | Language | Existing build config; required for KSP 2.0.21-1.0.28 |
| AGP | 8.7.3 | Build system | Existing config; ceiling for Hilt (2.59+ drops AGP 8) |
| KSP | 2.0.21-1.0.28 | Annotation processor | Exact match required for Kotlin 2.0.21; never mix versions |
| Hilt | **2.56.1** | DI | Last Hilt release before AGP 9 requirement; 2.56.2 has Gradle sync bug; 2.51.1 is outdated |
| androidx.hilt | 1.2.0 | Hilt ViewModel + Navigation extensions | Required companion to Hilt 2.56.x for `@HiltViewModel` |
| Room | 2.7.1 | Local DB | KSP-compatible; confirmed working with KSP 2.0.21 (FlipDroid lesson) |
| Compose BOM | 2025.12.00 | Pins all Compose versions | Latest stable Dec 2025; includes Material3 1.4 + Compose 1.10 |
| Material3 | 1.4.0 (via BOM) | Design system + color schemes | Included in BOM; provides `darkColorScheme()` for 4 variants |
| Navigation Compose | 2.9.7 | Screen routing | Type-safe `@Serializable` routes — no string route bugs |
| Haze | 1.7.2 | Glassmorphism blur | Real backdrop blur Android 12+; scrim fallback below; `hazeSource`/`hazeEffect` API |
| DataStore Preferences | 1.1.1 | Persist theme selection, auth state | Async, Flow-based; replaces SharedPreferences |
| androidx.credentials | **1.5.0** | Credential Manager (Google Sign-In) | Stable March 2025; old Google Sign-In SDK deprecated |
| googleid | latest | Google ID token for Credential Manager | Companion lib for `GetGoogleIdOption` |
| Play Billing | **8.3.0** | In-app subscriptions | Latest stable Dec 2025; version 7 is minimum compliance but 8 is recommended for new projects |
| GMA SDK (AdMob) | **25.0.0** | Banner ads for free tier | Latest stable 2025; `AndroidView` wrapper for Compose |

### Supporting (Phase 1 as stubs — wired in later phases)

| Library | Version | Purpose | Phase 1 Role |
|---------|---------|---------|-------------|
| Media3 BOM | 1.9.2 | Pins all Media3 versions | Add dependency now; actual usage in Phase 3 |
| OkHttp | 5.0.0 | HTTP client | Add dependency now; actual network calls in Phase 2+ |
| Kotlinx Serialization | 1.7.3 | JSON + type-safe Navigation | Needed in Phase 1 for `@Serializable` route classes |
| Coil 3 | 3.1.0 | Image loading | Add dependency; first use in Phase 2 device thumbnails |

### Version Correction Table (vs. pre-existing project research)

| Library | Pre-Existing Research Version | Correct Version | Reason |
|---------|-------------------------------|-----------------|--------|
| Hilt | 2.51.1 | **2.56.1** | 2.51.1 outdated; 2.56.1 is last AGP-8-compatible stable without the 2.56.2 Gradle sync bug |
| Play Billing | 7.x | **8.3.0** | 8.3.0 is current stable (Dec 2025); v7 is minimum compliance floor, not recommended for new projects |
| Credentials | (not specified) | **1.5.0** | Stable March 2025; old Google Sign-In deprecated; Credential Manager is the current API |
| Navigation | (not specified) | **2.9.7** | Type-safe routes via `@Serializable` — major ergonomic improvement |
| AdMob GMA SDK | (not in stack) | **25.0.0** | Required for AUTH-03 free tier with ads |

**Installation (libs.versions.toml additions):**

```toml
[versions]
kotlin = "2.0.21"
agp = "8.7.3"
ksp = "2.0.21-1.0.28"
hilt = "2.56.1"
hiltAndroidx = "1.2.0"
room = "2.7.1"
composeBom = "2025.12.00"
navigationCompose = "2.9.7"
haze = "1.7.2"
datastore = "1.1.1"
credentials = "1.5.0"
billingKtx = "8.3.0"
playAds = "25.0.0"
kotlinxSerialization = "1.7.3"
media3 = "1.9.2"
okhttp = "5.0.0"
coil = "3.1.0"

[libraries]
hilt-android = { group = "com.google.dagger", name = "hilt-android", version.ref = "hilt" }
hilt-compiler = { group = "com.google.dagger", name = "hilt-android-compiler", version.ref = "hilt" }
hilt-navigation-compose = { group = "androidx.hilt", name = "hilt-navigation-compose", version.ref = "hiltAndroidx" }
room-runtime = { group = "androidx.room", name = "room-runtime", version.ref = "room" }
room-ktx = { group = "androidx.room", name = "room-ktx", version.ref = "room" }
room-compiler = { group = "androidx.room", name = "room-compiler", version.ref = "room" }
compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }
navigation-compose = { group = "androidx.navigation", name = "navigation-compose", version.ref = "navigationCompose" }
haze = { group = "dev.chrisbanes.haze", name = "haze", version.ref = "haze" }
datastore-preferences = { group = "androidx.datastore", name = "datastore-preferences", version.ref = "datastore" }
credentials = { group = "androidx.credentials", name = "credentials", version.ref = "credentials" }
credentials-play-services = { group = "androidx.credentials", name = "credentials-play-services-auth", version.ref = "credentials" }
googleid = { group = "com.google.android.libraries.identity.googleid", name = "googleid", version = "1.1.1" }
billing-ktx = { group = "com.android.billingclient", name = "billing-ktx", version.ref = "billingKtx" }
play-services-ads = { group = "com.google.android.gms", name = "play-services-ads", version.ref = "playAds" }
kotlinx-serialization-json = { group = "org.jetbrains.kotlinx", name = "kotlinx-serialization-json", version.ref = "kotlinxSerialization" }
media3-bom = { group = "androidx.media3", name = "media3-bom", version.ref = "media3" }
okhttp = { group = "com.squareup.okhttp3", name = "okhttp", version.ref = "okhttp" }
coil-compose = { group = "io.coil-kt.coil3", name = "coil-compose", version.ref = "coil" }
leakcanary = { group = "com.squareup.leakcanary", name = "leakcanary-android", version = "2.14" }
```

---

## Architecture Patterns

### Recommended Project Structure

```
app/src/main/java/com/aircast/
├── AirCastApp.kt                  # @HiltAndroidApp + BillingClient + MobileAds init
├── MainActivity.kt                # @AndroidEntryPoint, single-activity host, NavHost
│
├── ui/                            # Compose screens + ViewModels
│   ├── navigation/
│   │   ├── AppNavGraph.kt         # NavHost with all @Serializable destinations
│   │   └── Destinations.kt        # @Serializable sealed objects for all routes
│   ├── browser/
│   ├── devices/
│   ├── queue/
│   ├── library/
│   ├── settings/
│   │   └── SettingsScreen.kt      # Theme picker entry point
│   └── theme/
│       ├── AppTheme.kt            # Root MaterialTheme + Haze CompositionLocal wrapper
│       ├── ColorSchemes.kt        # 4 darkColorScheme() definitions
│       ├── Type.kt                # Typography
│       └── GlassComponents.kt    # Reusable hazeEffect-decorated surfaces
│
├── domain/
│   └── model/                    # Pure Kotlin data classes — no Android imports
│       ├── CastDevice.kt
│       ├── CastState.kt          # sealed class: Idle, Connecting, Playing, Paused, Error
│       ├── MediaItem.kt
│       ├── SubtitleTrack.kt
│       ├── QueueItem.kt
│       ├── HistoryEntry.kt
│       ├── Bookmark.kt
│       ├── IptvChannel.kt
│       └── IptvPlaylist.kt
│
├── data/
│   ├── db/
│   │   ├── AirCastDatabase.kt    # @Database with all entity classes
│   │   ├── HistoryDao.kt
│   │   ├── BookmarkDao.kt
│   │   └── IptvChannelDao.kt
│   ├── datastore/
│   │   └── PreferencesRepository.kt  # theme variant, auth state, last device
│   └── auth/
│       └── AuthRepository.kt     # Credential Manager sign-in/sign-out
│
├── billing/
│   └── BillingRepository.kt      # BillingClient wrapper, subscription state Flow
│
└── di/
    ├── AppModule.kt               # Room, DataStore, OkHttp bindings
    ├── AuthModule.kt              # CredentialManager binding
    └── BillingModule.kt           # BillingClient binding
```

### Pattern 1: Single-Activity with Type-Safe Navigation

**What:** One `MainActivity` hosts a `NavHost`. All screens are Composables. Routes are `@Serializable` data objects/classes — no string literals.

**When to use:** Always — this is the standard Compose navigation pattern as of Navigation 2.8+.

```kotlin
// Source: developer.android.com/jetpack/androidx/releases/navigation (2.9.7)

// Destinations.kt
@Serializable object BrowserRoute
@Serializable object DevicesRoute
@Serializable object QueueRoute
@Serializable object LibraryRoute
@Serializable object SettingsRoute

// AppNavGraph.kt
@Composable
fun AppNavGraph(navController: NavHostController) {
    NavHost(navController, startDestination = BrowserRoute) {
        composable<BrowserRoute> { BrowserScreen() }
        composable<DevicesRoute> { DevicesScreen() }
        composable<QueueRoute> { QueueScreen() }
        composable<LibraryRoute> { LibraryScreen() }
        composable<SettingsRoute> { SettingsScreen() }
    }
}
```

### Pattern 2: Four-Variant Theme System

**What:** 4 `darkColorScheme()` objects, selected by enum, stored in DataStore, passed to `MaterialTheme`. Haze `HazeState` is provided via `CompositionLocal` so any composable can blur against the background.

**When to use:** Wrap `MaterialTheme` at the root of the Compose tree in `MainActivity`.

```kotlin
// Source: developer.android.com/develop/ui/compose/designsystems/material3

// ColorSchemes.kt
enum class ThemeVariant { ELECTRIC_CYAN, VIOLET_PULSE, AMBER_FIRE, NEON_MINT }

val ElectricCyanColors = darkColorScheme(
    background = Color(0xFF0A0A0F),
    surface = Color(0xFF14141F),
    primary = Color(0xFF00E5FF),
    secondary = Color(0xFF00B8D4),
    onBackground = Color(0xFFE0E0E0),
    onSurface = Color(0xFFE0E0E0)
    // ... full set of 29 colors
)
val VioletPulseColors = darkColorScheme(
    background = Color(0xFF0D0B1A),
    surface = Color(0xFF1A1530),
    primary = Color(0xFF7C4DFF),
    // ...
)
val AmberFireColors = darkColorScheme(
    background = Color(0xFF000000),
    surface = Color(0xFF141210),
    primary = Color(0xFFFFB020),
    // ...
)
val NeonMintColors = darkColorScheme(
    background = Color(0xFF101015),
    surface = Color(0xFF181820),
    primary = Color(0xFF00F5A0),
    // ...
)

// AppTheme.kt
val LocalHazeState = compositionLocalOf { HazeState() }

@Composable
fun AirCastTheme(
    variant: ThemeVariant = ThemeVariant.ELECTRIC_CYAN,
    content: @Composable () -> Unit
) {
    val colorScheme = when (variant) {
        ThemeVariant.ELECTRIC_CYAN -> ElectricCyanColors
        ThemeVariant.VIOLET_PULSE  -> VioletPulseColors
        ThemeVariant.AMBER_FIRE    -> AmberFireColors
        ThemeVariant.NEON_MINT     -> NeonMintColors
    }
    val hazeState = rememberHazeState()
    CompositionLocalProvider(LocalHazeState provides hazeState) {
        MaterialTheme(colorScheme = colorScheme, content = content)
    }
}
```

### Pattern 3: Haze Glassmorphism — hazeSource + hazeEffect

**What:** The background container gets `hazeSource(hazeState)`; foreground cards get `hazeEffect(hazeState)`. The effect produces real backdrop blur on Android 12+.

**When to use:** Navigation bar, bottom sheets, floating cards, top app bar.

```kotlin
// Source: chrisbanes.github.io/haze/latest/usage/

@Composable
fun HomeScreen() {
    val hazeState = LocalHazeState.current
    Box(Modifier.fillMaxSize()) {
        // Background layer — what gets blurred through
        BackgroundContent(Modifier.hazeSource(hazeState))

        // Foreground glass card
        Card(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .hazeEffect(state = hazeState) {
                    blurRadius = 20.dp
                    // tint uses theme accent at low opacity
                    tints = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                    )
                    noise = 0.12f
                }
        ) { /* card content */ }
    }
}
```

**Per-theme tint:** Derive the tint from `MaterialTheme.colorScheme.primary` — it automatically follows the active theme variant without hardcoding colors.

### Pattern 4: Hilt DI Graph — Minimal @Singleton Modules

**What:** Provide DB, DataStore, CredentialManager as `@Singleton` in Hilt modules. ViewModels use `@HiltViewModel`. No manual injection.

```kotlin
// Source: developer.android.com/training/dependency-injection/hilt-android

// AirCastApp.kt
@HiltAndroidApp
class AirCastApp : Application()

// MainActivity.kt
@AndroidEntryPoint
class MainActivity : ComponentActivity() { ... }

// di/AppModule.kt
@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton
    fun provideDatabase(@ApplicationContext ctx: Context): AirCastDatabase =
        Room.databaseBuilder(ctx, AirCastDatabase::class.java, "aircast.db").build()

    @Provides @Singleton
    fun provideDataStore(@ApplicationContext ctx: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { ctx.preferencesDataStoreFile("prefs") }
}

// A ViewModel example
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefs: PreferencesRepository
) : ViewModel() {
    val themeVariant: StateFlow<ThemeVariant> = prefs.themeVariant.stateIn(
        viewModelScope, SharingStarted.Eagerly, ThemeVariant.ELECTRIC_CYAN
    )
}
```

### Pattern 5: Credential Manager Google Sign-In

**What:** Use `CredentialManager.getCredential()` with `GetGoogleIdOption` — NOT the deprecated `GoogleSignIn` API.

**When to use:** Sign-in button tap. First try `filterByAuthorizedAccounts = true` (returning users auto-sign-in). On `NoCredentialException`, retry with `false` (shows account picker).

```kotlin
// Source: developer.android.com/identity/sign-in/credential-manager-siwg-implementation

// di/AuthModule.kt
@Module @InstallIn(SingletonComponent::class)
object AuthModule {
    @Provides @Singleton
    fun provideCredentialManager(@ApplicationContext ctx: Context): CredentialManager =
        CredentialManager.create(ctx)
}

// AuthRepository.kt — sign-in flow
suspend fun signIn(activityContext: Context): Result<GoogleIdTokenCredential> {
    val option = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(WEB_CLIENT_ID)
        .setAutoSelectEnabled(true)
        .build()
    return try {
        val result = credentialManager.getCredential(
            GetCredentialRequest.Builder().addCredentialOption(option).build(),
            activityContext
        )
        val credential = result.credential as CustomCredential
        val idTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
        Result.success(idTokenCredential)
    } catch (e: NoCredentialException) {
        // Retry with all accounts (new user or first time)
        signInWithAllAccounts(activityContext)
    }
}

suspend fun signOut() {
    credentialManager.clearCredentialState(ClearCredentialStateRequest())
}
```

**Note:** `WEB_CLIENT_ID` comes from Google Cloud Console OAuth 2.0 credentials — **not** the Android client ID. The web client ID is required for ID token issuance.

### Pattern 6: Play Billing 8 — BillingClient Setup

**What:** Initialize `BillingClient` in `BillingRepository` (Hilt `@Singleton`). Call `startConnection()` at app start. Query products + expose subscription state as `StateFlow<SubscriptionTier>`.

```kotlin
// Source: developer.android.com/google/play/billing/integrate (v8.3.0)

enum class SubscriptionTier { FREE, PREMIUM }

@Singleton
class BillingRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val _tier = MutableStateFlow(SubscriptionTier.FREE)
    val tier: StateFlow<SubscriptionTier> = _tier.asStateFlow()

    private val billingClient = BillingClient.newBuilder(context)
        .setListener { billingResult, purchases ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                purchases?.forEach { handlePurchase(it) }
            }
        }
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
        )
        .enableAutoServiceReconnection()
        .build()

    fun connect() {
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    queryActivePurchases()
                }
            }
            override fun onBillingServiceDisconnected() { /* auto-reconnect handles this */ }
        })
    }

    private fun queryActivePurchases() {
        billingClient.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        ) { _, purchases ->
            val hasPremium = purchases.any {
                it.purchaseState == Purchase.PurchaseState.PURCHASED
            }
            _tier.value = if (hasPremium) SubscriptionTier.PREMIUM else SubscriptionTier.FREE
        }
    }

    private fun handlePurchase(purchase: Purchase) {
        if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED && !purchase.isAcknowledged) {
            billingClient.acknowledgePurchase(
                AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(purchase.purchaseToken).build()
            ) { /* handle result */ }
        }
    }
}
```

**Critical:** Call `queryPurchasesAsync()` in `onResume()` of MainActivity (catches purchases made while app was closed). Acknowledge within 3 days or Play Store auto-refunds.

### Pattern 7: Room DB — Entity Structure

**What:** Define all Phase 1 entities. Later phases add tables via migration. Use `@TypeConverter` for complex fields (e.g., `List<String>`).

```kotlin
// Source: developer.android.com/training/data-storage/room

@Entity(tableName = "history")
data class HistoryEntry(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val pageUrl: String,
    val videoUrl: String,
    val title: String,
    val thumbnailUrl: String?,
    val progressMs: Long = 0L,
    val lastWatchedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "bookmarks")
data class Bookmark(
    @PrimaryKey val url: String,
    val title: String,
    val faviconUrl: String?,
    val addedAt: Long = System.currentTimeMillis()
)

@Database(
    entities = [HistoryEntry::class, Bookmark::class],
    version = 1,
    exportSchema = true
)
abstract class AirCastDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun bookmarkDao(): BookmarkDao
}
```

**Note:** `IptvChannel`, `QueueItem` are Phase 7 and Phase 6 entities respectively. Add them with migrations when those phases land — do NOT pre-declare empty tables in Phase 1.

### Anti-Patterns to Avoid

- **String-based navigation routes:** Navigation 2.9.7 has type-safe routes — never use `navController.navigate("screen/name")`. Use `@Serializable` objects.
- **Deprecated GoogleSignIn API:** `GoogleSignIn.getClient()` and `GoogleSignInOptions` are deprecated and being removed. Use `CredentialManager` only.
- **Sync BillingClient connection check:** Never call `BillingClient.isReady` on a state that may not be connected — use the `onBillingSetupFinished` callback pattern with `enableAutoServiceReconnection()`.
- **Hardcoding theme colors in components:** All colors must come from `MaterialTheme.colorScheme.*` — never hardcode `Color(0xFF00E5FF)` in a component. This ensures theme switching works without touching component code.
- **Providing HazeState from ViewModel:** `HazeState` is a Compose-lifecycle object — it must be created with `rememberHazeState()` in a Composable and shared via `CompositionLocal`. Never put it in a ViewModel.
- **Creating Room DB before Hilt is initialized:** Room's `@Provides` function must use `@ApplicationContext` — never use `Activity` context for DB initialization (leaks).

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Backdrop blur effect | Custom RenderEffect or RenderScript blur | Haze 1.7.2 | RenderScript deprecated API 31; RenderEffect requires API 31+ with no fallback; Haze handles all API levels |
| Theme persistence | Custom SharedPreferences wrapper | DataStore Preferences 1.1.1 | SharedPreferences is synchronous, not Flow-compatible; DataStore handles concurrent reads safely |
| Google Sign-In | Custom OAuth2 flow or WebView auth | Credential Manager + `googleid` | Handles token refresh, account picker UI, nonce security, Play Services fallback automatically |
| In-app purchase receipt validation | Custom HTTP request to Play Store API | `BillingClient.acknowledgePurchase()` + server-side validation | Client-side validation is bypassable; Play Billing handles the purchase dialog and receipt |
| DI container | Manual singleton pattern / ServiceLocator | Hilt | Hilt generates correct scope/lifecycle-aware graphs; manual DI breaks on process death |
| Color scheme switching | Manual recomposition trigger | `MaterialTheme` wrapping with state-driven scheme | MaterialTheme propagates changes automatically to all children through CompositionLocal |

**Key insight:** The glassmorphism UI, auth, and billing are each a known-hard problem with well-established Android library solutions. The cost of hand-rolling any of these is not lower code count — it's undiscovered edge cases in production (blur API levels, token refresh timing, purchase acknowledgment windows).

---

## Common Pitfalls

### Pitfall 1: Hilt 2.59+ Breaks With AGP 8.7.3

**What goes wrong:** Upgrading Hilt to 2.59 or later causes Gradle sync to fail — these versions require AGP 9.0+.
**Why it happens:** Hilt 2.59 dropped support for AGP 8.x Gradle plugin compatibility.
**How to avoid:** Cap Hilt at **2.56.1**. Do not upgrade past 2.58.x until AGP is also upgraded to 9.0+.
**Warning signs:** Gradle sync error mentioning Hilt Gradle plugin incompatibility; build fails after `./gradlew --refresh-dependencies`.

### Pitfall 2: Old Google Sign-In SDK Deprecated and Removing

**What goes wrong:** Using `com.google.android.gms:play-services-auth` with `GoogleSignIn.getClient()` — this is the old SDK being actively removed in 2025.
**Why it happens:** Older tutorials and StackOverflow answers still show the old pattern. The `play-services-auth` library still compiles but the auth flow may stop working.
**How to avoid:** Use `androidx.credentials:credentials:1.5.0` with `CredentialManager`. The `GetGoogleIdOption` → `getCredential()` → `GoogleIdTokenCredential` pipeline is the current pattern.
**Warning signs:** Deprecation warnings on `GoogleSignInOptions`, `GoogleSignInAccount`, `GoogleSignIn` classes.

### Pitfall 3: Play Billing `enablePendingPurchases()` API Changed in v8

**What goes wrong:** Calling `BillingClient.newBuilder(ctx).enablePendingPurchases()` (no-argument version) throws a compile error in Play Billing 8+ — it was removed.
**Why it happens:** PBL 8 changed the API to require explicit `PendingPurchasesParams`.
**How to avoid:**
```kotlin
// v8 correct pattern:
.enablePendingPurchases(
    PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
)
```
**Warning signs:** Build error "Cannot resolve method enablePendingPurchases()" after upgrading from v7.

### Pitfall 4: Haze `hazeSource` Must Wrap the Actual Background Content

**What goes wrong:** Developers apply `hazeSource` to a container that doesn't render anything visible, so the blur has no content to sample — results in transparent or black blur.
**Why it happens:** Misunderstanding that `hazeSource` must be the modifier on the composable whose rendered pixels will be blurred through.
**How to avoid:** Apply `hazeSource(hazeState)` to the `Box` or `Scaffold` that renders the background content (wallpaper, gradient, list). Apply `hazeEffect(hazeState)` to the overlaid cards/navigation bar.
**Warning signs:** Bottom bar appears black/transparent instead of frosted; blur works in preview but not on device.

### Pitfall 5: Theme Switching Requires Activity Recomposition — Not Just ViewModel Change

**What goes wrong:** Theme variant changes in a ViewModel `StateFlow` but the UI doesn't update because the `MaterialTheme` call is above the ViewModel scope.
**Why it happens:** If `MaterialTheme` is called inside `setContent {}` in `MainActivity`, it must collect the theme `StateFlow` from a ViewModel that `MainActivity` has access to — not a screen-level ViewModel.
**How to avoid:** Inject `PreferencesRepository` into a `@HiltViewModel MainViewModel` held by `MainActivity`. Collect `themeVariant` at the `setContent` level and pass down to `AirCastTheme(variant = themeVariant)`.
**Warning signs:** Settings screen shows theme switch UI but nothing changes visually until app restart.

### Pitfall 6: Room `@Database` exportSchema = false Causes Production Issues

**What goes wrong:** Setting `exportSchema = false` suppresses schema export warnings but makes migration validation impossible — schema diffs cannot be verified.
**Why it happens:** Developers suppress the lint warning without understanding the tradeoff.
**How to avoid:** Set `exportSchema = true` and add the schema export directory to `build.gradle`:
```kotlin
ksp { arg("room.schemaLocation", "$projectDir/schemas") }
```
Add `schemas/` to `.gitignore` to avoid committing generated files.
**Warning signs:** `IllegalStateException: A migration from X to Y was required but not found` after adding a new entity.

### Pitfall 7: `WEB_CLIENT_ID` vs Android Client ID for Google Sign-In

**What goes wrong:** Using the Android OAuth client ID (from Firebase/Google Cloud) instead of the Web client ID causes `GoogleIdTokenCredential` creation to fail or return a token that cannot be validated on any server.
**Why it happens:** Google Cloud Console creates multiple OAuth clients — one per platform. The Credential Manager requires the **web** client ID specifically.
**How to avoid:** In Google Cloud Console, find the "Web application" OAuth 2.0 client ID (not "Android"). Store it as a `BuildConfig` field or in `local.properties` (never commit to git).
**Warning signs:** `GoogleIdTokenParsingException` or silent sign-in failure with no error; token validation fails on any backend.

---

## Code Examples

### Complete Theme Setup Connecting Haze + Material3

```kotlin
// AppTheme.kt
// Source: Haze docs (chrisbanes.github.io/haze/latest/) + M3 docs

val LocalHazeState = compositionLocalOf<HazeState> {
    error("No HazeState provided — wrap with AirCastTheme")
}

@Composable
fun AirCastTheme(
    variant: ThemeVariant,
    content: @Composable () -> Unit
) {
    val colorScheme = when (variant) {
        ThemeVariant.ELECTRIC_CYAN -> ElectricCyanColors
        ThemeVariant.VIOLET_PULSE  -> VioletPulseColors
        ThemeVariant.AMBER_FIRE    -> AmberFireColors
        ThemeVariant.NEON_MINT     -> NeonMintColors
    }
    val hazeState = rememberHazeState()
    CompositionLocalProvider(LocalHazeState provides hazeState) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AirCastTypography,
            content = content
        )
    }
}

// MainActivity.kt
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val variant by viewModel.themeVariant.collectAsStateWithLifecycle()
            AirCastTheme(variant = variant) {
                AppNavGraph(rememberNavController())
            }
        }
    }
}
```

### Glass Card Reusable Component

```kotlin
// GlassComponents.kt
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val hazeState = LocalHazeState.current
    Card(
        modifier = modifier.hazeEffect(state = hazeState) {
            blurRadius = 20.dp
            tints = listOf(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))
            noise = 0.10f
        },
        colors = CardDefaults.cardColors(
            containerColor = Color.Transparent
        ),
        content = content
    )
}
```

### Domain Models (Phase 1 complete set)

```kotlin
// domain/model/CastDevice.kt
data class CastDevice(
    val id: String,
    val name: String,
    val ipAddress: String,
    val port: Int,
    val protocol: CastProtocol,    // enum: CHROMECAST, DLNA, AIRPLAY
    val isConnected: Boolean = false
)

// domain/model/CastState.kt
sealed class CastState {
    object Idle : CastState()
    data class Connecting(val device: CastDevice) : CastState()
    data class Playing(val device: CastDevice, val mediaItem: MediaItem, val positionMs: Long) : CastState()
    data class Paused(val device: CastDevice, val mediaItem: MediaItem, val positionMs: Long) : CastState()
    data class Error(val device: CastDevice?, val message: String) : CastState()
}

// domain/model/MediaItem.kt
data class MediaItem(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    val title: String,
    val thumbnailUrl: String? = null,
    val subtitleTracks: List<SubtitleTrack> = emptyList(),
    val mimeType: String? = null,
    val durationMs: Long? = null
)

// domain/model/SubtitleTrack.kt
data class SubtitleTrack(
    val url: String,
    val language: String,
    val format: SubtitleFormat,   // enum: SRT, VTT, ASS
    val isDefault: Boolean = false
)
```

### BillingRepository — Connect at App Start

```kotlin
// AirCastApp.kt
@HiltAndroidApp
class AirCastApp : Application() {
    @Inject lateinit var billingRepository: BillingRepository

    override fun onCreate() {
        super.onCreate()
        // Initialize AdMob on background thread (official recommendation)
        CoroutineScope(Dispatchers.IO).launch {
            MobileAds.initialize(this@AirCastApp) {}
        }
        // Start billing connection
        billingRepository.connect()
    }
}
```

---

## State of the Art

| Old Approach | Current Approach | Changed | Impact |
|--------------|------------------|---------|--------|
| `GoogleSignIn.getClient()` / `play-services-auth` | `CredentialManager` + `androidx.credentials:1.5.0` | 2024 (deprecated); 2025 (removal in progress) | Must use new API — old SDK being removed |
| String-based nav routes `"screen/{id}"` | `@Serializable` data objects/classes | Navigation 2.8+ (stable Nov 2024) | No more runtime type errors from route strings |
| `BillingClient.enablePendingPurchases()` (no args) | `enablePendingPurchases(PendingPurchasesParams)` | Play Billing 8.0 (June 2025) | Compile error if old API used with v8 |
| RenderScript blur | Haze 1.7.x (`hazeSource`/`hazeEffect` via GraphicsLayer) | RenderScript deprecated API 31 (2021) | Only current correct blur approach |
| KAPT annotation processor | KSP 2.x | Kotlin 2.0+ (KAPT incompatible) | All annotations (Hilt, Room) must use KSP |
| Hilt 2.51.x | Hilt 2.56.1 | Multiple releases through 2025 | 2.51.1 misses Kotlin 2.0 targeting improvements |

**Deprecated/outdated:**
- `GoogleSignIn` / `GoogleSignInOptions`: Deprecated, removing in 2025 — use Credential Manager
- `querySkuDetailsAsync()`: Removed in Play Billing 8 — use `queryProductDetailsAsync()`
- `BillingClient.enablePendingPurchases()` (no params): Removed in PBL 8 — use `PendingPurchasesParams`
- `kapt` Gradle plugin: Incompatible with Kotlin 2.0 incremental compilation — KSP only
- RenderScript: Deprecated API 31, removed API 35 — Haze handles this

---

## Open Questions

1. **Google Cloud Web Client ID availability**
   - What we know: Credential Manager requires the Web OAuth client ID (not Android client ID) from Google Cloud Console
   - What's unclear: Whether the developer has created a Google Cloud project and registered AirCast — this is a manual setup step
   - Recommendation: Create Google Cloud project + OAuth consent screen + Web client ID before starting Plan 01-03. Store in `local.properties` as `GOOGLE_WEB_CLIENT_ID=...`. Never commit.

2. **Play Console configuration for subscription products**
   - What we know: `queryProductDetailsAsync()` requires product IDs registered in Play Console as subscription products; sandbox testing requires a test account enrolled in the internal test track
   - What's unclear: Whether any product IDs have been created yet
   - Recommendation: Create at minimum a `premium_monthly` subscription product in Play Console before working on Plan 01-03. Testing the billing flow in sandbox requires an APK uploaded to internal testing.

3. **AdMob app ID availability**
   - What we know: `MobileAds.initialize()` requires the AdMob app ID added to `AndroidManifest.xml` as a `meta-data` element; without it the app crashes at init
   - What's unclear: Whether an AdMob account and app have been registered
   - Recommendation: For Phase 1, use the AdMob test app ID (`ca-app-pub-3940256099942544~3347511713`) to avoid crash. Real ID can be swapped in before Play Store submission.

4. **Hilt 2.56.1 + KSP 2.0.21-1.0.28 exact compatibility**
   - What we know: Hilt 2.56 targets Kotlin 2.0; 2.56.1 is more stable than 2.56.2 (Gradle sync bug); the combination with KSP 2.0.21-1.0.28 is a minor version mismatch vs. 2.56's tested KSP (1.9.24-1.0.20)
   - What's unclear: Whether KSP 2.0.21-1.0.28 works cleanly with Hilt 2.56.1 without a KSP version bump
   - Recommendation: During scaffold, test compile with these exact versions. If KSP processor errors appear, try KSP `2.0.21-1.0.29` (the next patch) which was released and confirmed working on multiple projects (github.com/google/ksp #2447). Confidence: MEDIUM — minor version should be fine but warrants a compile-time check.

---

## Sources

### Primary (HIGH confidence)
- [developer.android.com/identity/sign-in/credential-manager-siwg-implementation](https://developer.android.com/identity/sign-in/credential-manager-siwg-implementation) — Credential Manager Sign-In implementation, GetGoogleIdOption, token handling
- [developer.android.com/google/play/billing/integrate](https://developer.android.com/google/play/billing/integrate) — BillingClient v8 setup, queryProductDetails, launchBillingFlow, acknowledgePurchase
- [developer.android.com/google/play/billing/release-notes](https://developer.android.com/google/play/billing/release-notes) — v8.3.0 Dec 2025 confirmed latest
- [developer.android.com/develop/ui/compose/designsystems/material3](https://developer.android.com/develop/ui/compose/designsystems/material3) — Multiple darkColorScheme() patterns, MaterialTheme usage
- [developer.android.com/jetpack/androidx/releases/navigation](https://developer.android.com/jetpack/androidx/releases/navigation) — Navigation 2.9.7 stable, @Serializable type-safe routes
- [developer.android.com/jetpack/androidx/releases/credentials](https://developer.android.com/jetpack/androidx/releases/credentials) — credentials 1.5.0 stable March 2025
- [chrisbanes.github.io/haze/latest/usage/](https://chrisbanes.github.io/haze/latest/usage/) — hazeSource, hazeEffect, HazeEffectScope, blurRadius, tints, noise APIs
- [github.com/google/dagger/releases](https://github.com/google/dagger/releases) — Hilt version history: 2.56.1, 2.56.2 (buggy), 2.59 (AGP 9 only)
- [developers.google.com/admob/android/quick-start](https://developers.google.com/admob/android/quick-start) — GMA SDK 25.0.0, MobileAds.initialize()

### Secondary (MEDIUM confidence)
- [github.com/google/dagger/issues/4694](https://github.com/google/dagger/issues/4694) — 2.56.x Hilt Gradle plugin not compatible with Gradle 8.10.2 or below (scope note)
- [github.com/google/dagger/issues/4803](https://github.com/google/dagger/issues/4803) — Hilt 2.56.2 Gradle sync ZipException bug confirmed
- [qonversion.io/blog/google-play-billing-library-8-0](https://qonversion.io/blog/google-play-billing-library-8-0-release-notes-and-action-checklist/) — PBL 8 migration checklist, API removal details
- [developer.android.com/google/play/billing/migrate-gpblv8](https://developer.android.com/google/play/billing/migrate-gpblv8) — Official PBL 8 migration from v6/7
- [github.com/google/ksp/issues/2447](https://github.com/google/ksp/issues/2447) — KSP 2.0.21-1.0.29 release notes

### Tertiary (LOW confidence, marked for validation)
- Hilt 2.56.1 + KSP 2.0.21-1.0.28 exact compatibility — inferred from version matching, not a confirmed test matrix entry. Validate at scaffold time.

---

## Metadata

**Confidence breakdown:**
- Standard stack versions: HIGH — all verified via official release pages or official docs
- Architecture patterns: HIGH — Hilt, Room, Material3, Navigation patterns are official API with official docs
- Haze glassmorphism: HIGH — official docs show hazeSource/hazeEffect API clearly
- Credential Manager auth: HIGH — official implementation guide
- Play Billing 8: HIGH — official integration guide + confirmed v8.3.0 latest
- AdMob integration: MEDIUM — version confirmed, Compose integration via AndroidView wrapper (standard pattern, not AdMob-specific docs)
- Hilt 2.56.1 + KSP 2.0.21 combination: MEDIUM — version selection rationale is solid but exact pair not found in a single authoritative source

**Research date:** 2026-03-16
**Valid until:** 2026-04-16 (30 days — all libraries are stable releases; Play Billing has been shipping patches but core API is stable)
