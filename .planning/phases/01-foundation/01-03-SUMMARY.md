---
phase: 01-foundation
plan: 03
subsystem: auth
tags: [google-sign-in, credential-manager, play-billing, admob, datastore, hilt, kotlin-coroutines]

# Dependency graph
requires:
  - phase: 01-02
    provides: SettingsViewModel, SettingsScreen, PreferencesRepository, DataStore

provides:
  - AuthRepository: Credential Manager sign-in/sign-out with DataStore-backed auth state Flow
  - AuthState: SignedOut / SignedIn sealed class with displayName, email, photoUrl
  - BillingRepository: BillingClient v8.3.0 wrapper, SubscriptionTier StateFlow (FREE/PREMIUM)
  - SubscriptionTier: FREE / PREMIUM enum, available globally via Hilt injection
  - AdBannerView: AdMob test banner composable, conditionally shown when tier == FREE
  - AuthModule / BillingModule: Hilt singleton bindings

affects: [02-casting, 03-player, 04-discovery, 05-extraction, 06-receiver, 07-library, 08-polish]

# Tech tracking
tech-stack:
  added:
    - "androidx.credentials 1.5.0 (Credential Manager for Google Sign-In)"
    - "com.google.android.libraries.identity.googleid 1.1.1 (GetGoogleIdOption)"
    - "com.android.billingclient:billing-ktx 8.3.0 (Play Billing v8)"
    - "com.google.android.gms:play-services-ads 25.0.0 (AdMob)"
  patterns:
    - "Credential Manager: filterByAuthorizedAccounts=true first (silent), fallback to false (account picker)"
    - "BillingClient v8: PendingPurchasesParams.newBuilder().enableOneTimeProducts() — no-arg form removed in v8"
    - "billing-ktx suspend extension queryProductDetails() returns ProductDetailsResult (not callback list)"
    - "queryProductDetailsAsync v8 callback: (BillingResult, QueryProductDetailsResult) — NOT (BillingResult, List<ProductDetails>)"
    - "AdMob initialized off main thread via CoroutineScope(Dispatchers.IO)"
    - "BuildConfig fields from local.properties via top-level Properties() load in build.gradle.kts"
    - "BillingRepository: CoroutineScope(Dispatchers.IO) for launchPurchaseFlow, withContext(Main) for launchBillingFlow"

key-files:
  created:
    - "app/src/main/java/com/aircast/data/auth/AuthRepository.kt"
    - "app/src/main/java/com/aircast/billing/BillingRepository.kt"
    - "app/src/main/java/com/aircast/di/AuthModule.kt"
    - "app/src/main/java/com/aircast/di/BillingModule.kt"
    - "app/src/main/java/com/aircast/ui/ads/AdBannerView.kt"
  modified:
    - "app/src/main/java/com/aircast/AirCastApp.kt"
    - "app/src/main/java/com/aircast/MainActivity.kt"
    - "app/src/main/java/com/aircast/ui/settings/SettingsViewModel.kt"
    - "app/src/main/java/com/aircast/ui/settings/SettingsScreen.kt"
    - "app/src/main/java/com/aircast/ui/main/MainViewModel.kt"
    - "app/src/main/java/com/aircast/ui/navigation/AppNavGraph.kt"
    - "app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt"
    - "app/build.gradle.kts"

key-decisions:
  - "Task 1 (checkpoint) skipped — code written with PLACEHOLDER_NOT_SET for GOOGLE_WEB_CLIENT_ID; user sets in local.properties when Google Cloud Console is configured"
  - "BillingClient v8 queryProductDetailsAsync callback changed to (BillingResult, QueryProductDetailsResult) — used billing-ktx suspend extension queryProductDetails() instead of raw callback"
  - "launchPurchaseFlow uses CoroutineScope(Dispatchers.IO) + withContext(Main) for the billing flow launch — avoids requiring Activity as a coroutine scope carrier"
  - "BrowserScreen accepts tier as parameter (not injecting SettingsViewModel) — avoids cross-ViewModel coupling"
  - "AuthRepository uses @Inject constructor with DataStore — no separate @Provides needed in AuthModule beyond CredentialManager"

patterns-established:
  - "Tier gating pattern: BrowserScreen(tier: SubscriptionTier) — pass tier as param from MainViewModel via AppNavGraph"
  - "Auth persistence: DataStore keys AUTH_NAME_KEY / AUTH_EMAIL_KEY / AUTH_PHOTO_KEY for cross-restart sign-in"
  - "Error surface: signInError StateFlow in SettingsViewModel, consumed via LaunchedEffect → Snackbar in SettingsScreen"
  - "BuildConfig from local.properties: top-level Properties() load in build.gradle.kts, not inside android block"

# Metrics
duration: 9min
completed: 2026-03-16
---

# Phase 1 Plan 3: Auth, Billing, and Ad Gating Summary

**Credential Manager Google Sign-In + Play Billing v8.3.0 wired into Hilt DI, auth state and subscription tier exposed as DataStore-backed Flows, AdMob test banner conditionally shown in BrowserScreen for FREE tier**

## Performance

- **Duration:** 9 min
- **Started:** 2026-03-16T11:19:59Z
- **Completed:** 2026-03-16T11:29:04Z
- **Tasks:** 2 (Task 1 checkpoint skipped per instructions)
- **Files modified:** 13

## Accomplishments

- AuthRepository with Credential Manager 1.5.0 — silent re-auth first, full account picker fallback, DataStore persistence across restarts
- BillingRepository with BillingClient v8.3.0 — correct PendingPurchasesParams API, SubscriptionTier StateFlow, purchase acknowledgment, launchPurchaseFlow using ktx suspend extension
- SettingsScreen fully wired: signed-out CTA / signed-in card with photo (Coil) + initial letter fallback, FREE tier amber-bordered card with upgrade button, PREMIUM Active card
- AdBannerView (AdMob test unit ID) placed at bottom of BrowserScreen, hidden when PREMIUM
- BillingClient connects on app start (AirCastApp.onCreate), re-queries on onResume (MainActivity)

## Task Commits

1. **Task 2: AuthRepository, BillingRepository, Hilt modules, Settings integration** — `a36e841` (feat)
2. **Task 3: AdBannerView composable with FREE tier gating in BrowserScreen** — `ba4a812` (feat)

## Files Created/Modified

- `app/src/main/java/com/aircast/data/auth/AuthRepository.kt` — sealed AuthState, Credential Manager sign-in/out, DataStore persistence
- `app/src/main/java/com/aircast/billing/BillingRepository.kt` — BillingClient v8, SubscriptionTier Flow, purchase acknowledgment, launchPurchaseFlow
- `app/src/main/java/com/aircast/di/AuthModule.kt` — Hilt @Provides CredentialManager singleton
- `app/src/main/java/com/aircast/di/BillingModule.kt` — marker module for billing DI group
- `app/src/main/java/com/aircast/ui/ads/AdBannerView.kt` — AndroidView wrapper for AdMob AdView, test unit ID
- `app/src/main/java/com/aircast/AirCastApp.kt` — inject BillingRepository, connect on onCreate, AdMob init off main thread
- `app/src/main/java/com/aircast/MainActivity.kt` — inject BillingRepository, queryActivePurchases in onResume
- `app/src/main/java/com/aircast/ui/settings/SettingsViewModel.kt` — auth + billing injected, signIn/signOut/purchasePremium, signInError StateFlow
- `app/src/main/java/com/aircast/ui/settings/SettingsScreen.kt` — full auth UI (signed-out CTA / signed-in card), subscription cards (free amber / premium primary)
- `app/src/main/java/com/aircast/ui/main/MainViewModel.kt` — injected BillingRepository, subscriptionTier StateFlow
- `app/src/main/java/com/aircast/ui/navigation/AppNavGraph.kt` — MainViewModel injected, tier passed to BrowserScreen
- `app/src/main/java/com/aircast/ui/browser/BrowserScreen.kt` — accepts SubscriptionTier param, AdBannerView at bottom when FREE
- `app/build.gradle.kts` — buildConfig = true, GOOGLE_WEB_CLIENT_ID + BILLING_PRODUCT_ID_PREMIUM_MONTHLY fields

## Decisions Made

- Task 1 checkpoint converted to code with `PLACEHOLDER_NOT_SET` — user sets `GOOGLE_WEB_CLIENT_ID` in `local.properties` when Google Cloud Console is ready
- Used billing-ktx `queryProductDetails()` suspend extension instead of raw `queryProductDetailsAsync` callback — v8 changed callback signature to `(BillingResult, QueryProductDetailsResult)` which caused type inference failures
- `BrowserScreen` accepts tier as parameter (not injecting SettingsViewModel directly) — clean separation, any future screen can receive tier the same way
- `launchPurchaseFlow` runs in `CoroutineScope(Dispatchers.IO)` with `withContext(Dispatchers.Main)` for the billing flow call — satisfies Play Billing's main-thread requirement without forcing callers to be coroutine-aware

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Fixed BillingClient v8 API signature mismatch in queryProductDetailsAsync**
- **Found during:** Task 2 (BillingRepository.launchPurchaseFlow)
- **Issue:** Plan's example used `(BillingResult, List<ProductDetails>)` callback, but v8 changed the second param to `QueryProductDetailsResult`. Kotlin type inference failed with "Unresolved reference: firstOrNull / isEmpty" on the platform type.
- **Fix:** Switched to `billing-ktx` suspend extension `queryProductDetails()` which returns `ProductDetailsResult` with a proper `productDetailsList: List<ProductDetails>?` property
- **Files modified:** `BillingRepository.kt`
- **Verification:** `./gradlew :app:assembleDebug` — BUILD SUCCESSFUL
- **Committed in:** a36e841 (Task 2 commit)

**2. [Rule 3 - Blocking] Fixed duplicate defaultConfig block in build.gradle.kts**
- **Found during:** Task 2 (build.gradle.kts edit)
- **Issue:** Edit tool appended a second `defaultConfig` block instead of merging into the existing one. Gradle script compilation failed.
- **Fix:** Rewrote build.gradle.kts as a clean file with a single merged `defaultConfig` block. Also moved `java.util.Properties()` to file top-level (outside `android {}`) to fix `Unresolved reference: util` in Kotlin script context.
- **Files modified:** `app/build.gradle.kts`
- **Verification:** `./gradlew :app:assembleDebug` — BUILD SUCCESSFUL
- **Committed in:** a36e841 (Task 2 commit)

---

**Total deviations:** 2 auto-fixed (2 blocking)
**Impact on plan:** Both fixes required for compilation. No scope creep — all fixes are within the scope of Task 2.

## Issues Encountered

- `java.util.Properties()` in Kotlin Gradle script (`.kts`) must be at file top-level, not inside `android {}` block — `import java.util.Properties` at top of file resolves it
- BillingClient v8 breaking API change: `queryProductDetailsAsync` callback now takes `QueryProductDetailsResult` not `List<ProductDetails>` — always use billing-ktx suspend extension for product queries going forward

## User Setup Required

Two external setups required before sign-in and billing can be fully tested:

**1. Google Sign-In Web Client ID (required for sign-in button to work)**
1. Go to console.cloud.google.com → Create project "AirCast"
2. Enable Google Sign-In API (APIs & Services → Library)
3. Create OAuth 2.0 client ID → Web application → copy Client ID
4. Add to `local.properties`: `GOOGLE_WEB_CLIENT_ID=your_client_id.apps.googleusercontent.com`
5. Rebuild app

**2. Play Console (required for purchase flow — billing client connects without it)**
- Create app with package `com.aircast.app`
- Create subscription product ID `premium_monthly`
- Upload signed APK to internal test track
- Note: app shows FREE tier correctly without Play Console setup — only purchase flow needs it

## Next Phase Readiness

- Auth and billing foundation complete — every Phase 2+ screen can inject BillingRepository for tier gating
- SubscriptionTier StateFlow available globally via Hilt (no singleton pattern, just @Inject)
- AuthState Flow available globally via AuthRepository @Inject
- Phase 1 foundation complete after this plan (01-01 scaffold, 01-02 theme, 01-03 auth/billing)
- Phase 2 (casting) can begin immediately — no blockers from this plan

## Self-Check: PASSED

All created files verified to exist. All task commits verified in git log.

- FOUND: AuthRepository.kt
- FOUND: BillingRepository.kt
- FOUND: AuthModule.kt
- FOUND: BillingModule.kt
- FOUND: AdBannerView.kt
- FOUND: a36e841 (Task 2 commit)
- FOUND: ba4a812 (Task 3 commit)

---
*Phase: 01-foundation*
*Completed: 2026-03-16*
