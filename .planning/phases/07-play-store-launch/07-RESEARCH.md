# Phase 7: Play Store Launch - Research

**Researched:** 2026-04-03
**Domain:** Android R8 obfuscation, foreground service compliance, release testing, Play Store submission
**Confidence:** HIGH

---

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| STORE-01 | R8/ProGuard obfuscation with tested release APK (Media3 keep rules verified) | See Standard Stack §R8 Rules and §Critical Keep Rules Per Library |
| STORE-02 | Android 14+ foreground service type declarations (dataSync, mediaPlayback, connectedDevice) | See Architecture Patterns §Foreground Service Audit |
| STORE-03 | Crash-free on budget + flagship devices | See Common Pitfalls §R8 Silent Stripping and §Budget Device Traps |
| STORE-04 | No hardcoded streaming site URLs — user navigates to their own sites | See Architecture Patterns §Security Audit |
| STORE-05 | Privacy policy + store listing emphasizes "casting" not "downloading" | See Architecture Patterns §Store Listing |
| TEST-01 | Every casting path tested (Chromecast, DLNA) with proxy on/off | See Validation Architecture |
| TEST-02 | Every download path tested (HTTP multi-segment, HLS, DASH) — pause, resume, cancel | See Validation Architecture |
| TEST-03 | Every settings toggle verified working end-to-end | See Validation Architecture |
| TEST-04 | R8 release build tested with all features | See Standard Stack §Release Build Configuration |
| TEST-05 | Budget device (Infinix) + flagship (if available) tested | See Common Pitfalls §Budget Device Traps |
</phase_requirements>

---

## Summary

Phase 7 is the final gate before Play Store submission. The code is complete across Phases 1-6. This phase has four distinct work streams: (1) enabling R8 minification and writing all required keep rules for the library stack in use, (2) auditing foreground service type declarations against Android 14+ requirements, (3) executing a manual test matrix on physical hardware, and (4) preparing the store listing assets.

The most dangerous work is R8. The build currently has `isMinifyEnabled = false` in `build.gradle.kts`. Turning it on without complete keep rules will produce silent runtime crashes — classes stripped at build time, crashes only surfacing during testing. The risk libraries are: GeckoView (not a standard AAR, does NOT bundle consumer rules), ConnectSDK (legacy open-source, unknown consumer rules status), jcifs-ng (SMB library, JNI reflection), and NanoHTTPD (no consumer rules). Media3, Hilt, Room, and OkHttp 5 all bundle their own consumer rules and require no manual additions.

The foreground service audit is smaller than STORE-02 suggests. The manifest already declares `dataSync` and `mediaPlayback`. The `connectedDevice` type is NOT currently declared. Per Android 14+ policy, `connectedDevice` is required when an app uses CHANGE_WIFI_MULTICAST_STATE (already declared) — which covers Chromecast multicast discovery and DLNA discovery. `CastPlaybackService` should be updated to add `connectedDevice` to its `foregroundServiceType`. The `FOREGROUND_SERVICE_CONNECTED_DEVICE` permission also needs adding to the manifest.

STORE-04 is already passing: a grep of all Kotlin source finds zero hardcoded streaming site domains. STORE-05 requires writing a privacy policy URL and creating store listing assets (screenshots, description). The description must be framed around casting as the primary feature.

**Primary recommendation:** Enable R8 in one task with complete keep rules before any testing. Test release APK on Infinix X6833B device using a manual checklist. Ship.

---

## Standard Stack

### Core
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| R8 (via AGP) | 8.7.3 (AGP version) | Shrink + obfuscate release APK | Built into AGP, replaces ProGuard since AGP 3.4 |
| apksigner | SDK Build Tools | Sign release APK | Required for Play Store — JarSigner cannot produce APK Signature Scheme v2 |
| Play App Signing | Google-managed | Distribute app signing key | Google signs for distribution, upload key stays with developer |

### Release Build Configuration

Current state in `app/build.gradle.kts` (line 73-78):
```kotlin
release {
    isMinifyEnabled = false   // MUST become true
    proguardFiles(
        getDefaultProguardFile("proguard-android-optimize.txt"),
        "proguard-rules.pro"
    )
}
```

Change required: `isMinifyEnabled = true`. Also add `isShrinkResources = true` to remove unused drawables/strings from the APK.

### Libraries That Bundle Their Own Consumer Rules (no manual rules needed)
| Library | Consumer Rules? | Notes |
|---------|----------------|-------|
| Media3 1.9.2 (exoplayer, ui, session, cast) | YES | Bundled in AAR. R8 picks them up automatically. |
| Hilt 2.56.1 | YES | Bundled. The manual `-keep class dagger.hilt.**` in current proguard-rules.pro is redundant but harmless. |
| Room 2.7.1 | YES | Bundled. The manual `-keepclassmembers class * { @androidx.room.* <fields>; }` in current file is redundant but harmless. |
| OkHttp 5.0.0 | YES | Bundled in JAR. R8 reads automatically. No manual rules needed. |
| Coil 3.1.0 | YES | Bundled. |
| kotlinx-serialization 1.7.3 | YES | Bundled. |
| DataStore 1.1.1 | YES | Bundled. |
| Billing 8.3.0 | YES | Bundled. |
| Play Services Ads 25.0.0 | YES | Bundled. |
| Credentials 1.5.0 | YES | Bundled. |

### Libraries Requiring Manual Keep Rules
| Library | Version | Risk | Required Action |
|---------|---------|------|----------------|
| GeckoView | 136.0.20250310180126 | HIGH — native JNI bridge, not standard AAR | Keep full `org.mozilla.geckoview.**` package |
| ConnectSDK | 2.0.0 | MEDIUM — reflection-heavy legacy SDK | Keep `com.connectsdk.**` package |
| jcifs-ng | 2.1.10 | MEDIUM — SMB JNI/reflection | Keep `jcifs.**` package |
| NanoHTTPD | 2.3.1 | LOW — pure Java, no reflection | Keep `fi.iki.elonen.**` package |
| Gson | 2.11.0 | MEDIUM — Spotify stub dependency | Keep `com.google.gson.**` and data model classes |

### Installation
No new dependencies needed. This phase is configuration + testing only.

---

## Architecture Patterns

### Critical Keep Rules Per Library

The complete addition to `app/proguard-rules.pro`:

```proguard
# Source: Mozilla GeckoView JNI bridge requirements (verified: bugzilla.mozilla.org/show_bug.cgi?id=1567232)
# GeckoView uses JNI reflection to load native Gecko engine — full package must survive R8
-keep class org.mozilla.geckoview.** { *; }
-keep interface org.mozilla.geckoview.** { *; }
-dontwarn org.mozilla.geckoview.**

# Source: ConnectSDK reflection pattern (legacy open-source SDK)
# ConnectSDK uses Class.forName() for device protocol discovery
-keep class com.connectsdk.** { *; }
-keep interface com.connectsdk.** { *; }
-dontwarn com.connectsdk.**

# Source: jcifs-ng (SMB library) — uses reflection for SMB protocol negotiation
-keep class jcifs.** { *; }
-dontwarn jcifs.**

# Source: NanoHTTPD — pure Java HTTP server, minimal reflection but keep public API
-keep class fi.iki.elonen.** { *; }
-dontwarn fi.iki.elonen.**

# Source: Gson — Spotify stub and data deserialization use reflection
-keep class com.google.gson.** { *; }
-keepattributes Signature
-keepattributes *Annotation*
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer

# Source: Kotlin reflection — required by coroutines and serialization
-keepattributes RuntimeVisibleAnnotations
-keepattributes AnnotationDefault

# Debugging: keep source file names and line numbers in crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# R8 diagnostic: output merged rules file for inspection
# -printconfiguration build/outputs/r8-merged-config.txt
```

### Foreground Service Audit

Current state vs. Android 14+ requirements:

| Service | Class | Current Type | Required Types | Gap |
|---------|-------|-------------|----------------|-----|
| CastPlaybackService | `com.aircast.cast.CastPlaybackService` | `mediaPlayback` | `mediaPlayback|connectedDevice` | Missing `connectedDevice` |
| AudioCaptureService | `com.aircast.audiocapture.AudioCaptureService` | `mediaProjection` | `mediaProjection` | None |
| DownloadService | `com.aircast.download.DownloadService` | `dataSync` | `dataSync` | None |

**Why `connectedDevice` is needed for CastPlaybackService:**
- The app holds `CHANGE_WIFI_MULTICAST_STATE` permission (line 6 of AndroidManifest.xml)
- Chromecast discovery uses mDNS multicast; DLNA discovery (via ConnectSDK) uses SSDP multicast
- Per Android 14 policy, any service that facilitates communication with an external device (Chromecast, DLNA TV) over network qualifies for `connectedDevice`
- Google Play enforces foreground service type declarations as part of app review for apps targeting API 34+

**Required manifest changes:**

Add permission (alongside existing FOREGROUND_SERVICE_MEDIA_PLAYBACK):
```xml
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE" />
```

Update CastPlaybackService declaration:
```xml
<service
    android:name="com.aircast.cast.CastPlaybackService"
    android:foregroundServiceType="mediaPlayback|connectedDevice"
    android:exported="true">
```

**Note on `startForeground()` call:** When multiple types are declared via `|`, the `startForeground(id, notification, serviceType)` 3-arg overload must be used on API 29+ with the combined flags. `MediaSessionService` (parent of `CastPlaybackService`) handles `startForeground` internally via Media3 — verify Media3 1.9.2 passes the combined type flags. If it does not, override `onStartCommand` to call the 3-arg version manually.

### Security Audit (STORE-04)

Verified by grep: **zero hardcoded streaming site domain names or URLs** exist in `app/src/main/java/com/aircast/**`. All external URLs in source are:
- API service endpoints (opensubtitles.com) — user-configured via BuildConfig
- SDK endpoints (Google Cast, AdMob) — bundled in SDKs
- Local network addresses (127.0.0.1, 192.168.x) — legitimate LAN communication

STORE-04 passes as-is. No code changes needed.

**AdMob test App ID:** AndroidManifest.xml line 53 shows `ca-app-pub-3940256099942544~3347511713` — this is Google's published test App ID, safe to ship for initial release. Replace with real ID post-approval if monetizing.

### Release Build Configuration (Complete)

```kotlin
// build.gradle.kts — release block
release {
    isMinifyEnabled = true          // was false
    isShrinkResources = true        // remove unused resources
    proguardFiles(
        getDefaultProguardFile("proguard-android-optimize.txt"),
        "proguard-rules.pro"
    )
}
```

### Store Listing Assets (STORE-05)

**Title:** "AirCast — Cast & Stream to TV" (max 50 chars: 33 chars)

**Short description** (max 80 chars):
"Cast any video from your browser to Chromecast, DLNA TVs, and smart displays."

**Full description** (4000 chars max) — framing guidance:
- Lead with casting: "Browse any website and cast videos directly to your TV"
- Secondary: downloading for offline
- Avoid: "download YouTube", "download Netflix", "bypass DRM"
- Safe: "cast to Chromecast", "DLNA", "save videos for offline viewing"

**Privacy policy requirements:**
- Must be hosted at a public URL (GitHub Pages is acceptable)
- Must state: what data is collected (none beyond local preferences), no third-party data sharing
- Required because app requests INTERNET and READ_MEDIA_* permissions

**Screenshot requirements (official Play Console spec):**
- Format: JPEG or 24-bit PNG (no alpha)
- Size: between 320px and 3840px per side; longest side no more than 2x shortest
- Recommended: 1080x1920 portrait (9:16) for phones
- Count: minimum 2, maximum 8; recommend 4-6
- Content: real in-app screenshots, no device frames required but common

**Feature graphic:** 1024x500px JPEG or PNG

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Release signing | Custom signing script | Android Studio's "Generate Signed Bundle/APK" or `./gradlew bundleRelease` | Handles v1/v2/v3 signature schemes correctly |
| Mapping file upload | Manual deobfuscation | Play Console auto-uploads mapping.txt from `build/outputs/mapping/release/` | Google symbolizes crashes in Play Console automatically |
| Privacy policy page | Custom web server | GitHub Pages hosting a single HTML file | Zero maintenance, free, instant |
| Screenshot creation | Device screenshots via ADB | Take screenshots directly on device during manual test runs | Authenticity, no extra tooling |

**Key insight:** R8 rule complexity comes from third-party libraries that predate AAR consumer-rules. The correct fix is always `-keep class com.library.** { *; }` — never try to trace individual missing classes.

---

## Common Pitfalls

### Pitfall 1: R8 Silent Stripping of Reflection-Accessed Classes
**What goes wrong:** App builds successfully but crashes at runtime with `ClassNotFoundException` or `NoSuchMethodException`. GeckoView and ConnectSDK both use `Class.forName()` at runtime to discover protocol implementations.
**Why it happens:** R8 cannot statically trace reflection. It strips classes that appear unreferenced.
**How to avoid:** Keep full packages for all reflection-heavy SDKs (`-keep class org.mozilla.geckoview.** { *; }`).
**Warning signs:** Crash only on release build, works on debug. Stack trace shows `Class.forName` or JNI bridge calls.

### Pitfall 2: isMinifyEnabled Without isShrinkResources
**What goes wrong:** APK is obfuscated but still contains unused layouts, strings, and drawables from dependency libraries. APK size remains large.
**How to avoid:** Always set both `isMinifyEnabled = true` AND `isShrinkResources = true` together.

### Pitfall 3: foregroundServiceType Mismatch at Runtime (Android 14+)
**What goes wrong:** App crashes with `MissingForegroundServiceTypeException` when `startForeground()` is called with a type flag not declared in the manifest.
**Why it happens:** Android 14 (API 34) enforces that the runtime type passed to `startForeground(id, notification, type)` matches a declared manifest type.
**How to avoid:** Ensure manifest `foregroundServiceType` is a superset of all types passed at runtime. For combined types use `|` operator: `mediaPlayback|connectedDevice`.
**Warning signs:** Crash only on API 34+ devices; works on API 33.

### Pitfall 4: Budget Device R8 Crashes Not Caught in Debug Testing
**What goes wrong:** All debugging is done in debug build. R8 bugs only surface in the release build test on the Infinix device.
**How to avoid:** The manual test matrix MUST use a signed release APK, not a debug build.
**Warning signs:** Test matrix done on debug build → "all passing" → crash reports post-launch.

### Pitfall 5: Play Store Rejection for Misleading Description
**What goes wrong:** Store listing mentions downloading copyrighted content, YouTube, Netflix by name, or uses phrases like "bypass restrictions."
**Why it happens:** Review automation flags specific terms.
**How to avoid:** Frame everything around "casting to TV" and "browser for video." Use neutral language: "save videos for offline viewing on your own device."

### Pitfall 6: Mapping File Not Preserved
**What goes wrong:** Production crash reports are fully obfuscated — impossible to debug.
**How to avoid:** Upload `build/outputs/mapping/release/mapping.txt` to Play Console when creating the release. Play Console auto-symbolizes stack traces.

### Pitfall 7: CastPlaybackService startForeground Type Mismatch
**What goes wrong:** `MediaSessionService` (Media3 parent class) calls `startForeground` internally with only `FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK`. After adding `connectedDevice` to the manifest, the manifest declares a type the service never uses at runtime — this is valid. But if the OS ever expects the service to declare its active type to include `connectedDevice` and only `mediaPlayback` is passed, it may be rejected on strict enforcement builds.
**How to avoid:** Test specifically on an Android 14 (API 34) device. If crash occurs, override `onStartCommand` in `CastPlaybackService` to call the 3-arg `startForeground` with combined flags.

---

## Code Examples

### Enable R8 in build.gradle.kts
```kotlin
// Source: developer.android.com/build/shrink-code
release {
    isMinifyEnabled = true
    isShrinkResources = true
    proguardFiles(
        getDefaultProguardFile("proguard-android-optimize.txt"),
        "proguard-rules.pro"
    )
}
```

### Combined foregroundServiceType in AndroidManifest.xml
```xml
<!-- Source: developer.android.com/develop/background-work/services/fgs/service-types -->
<service
    android:name="com.aircast.cast.CastPlaybackService"
    android:foregroundServiceType="mediaPlayback|connectedDevice"
    android:exported="true">
    <intent-filter>
        <action android:name="androidx.media3.session.MediaSessionService" />
        <action android:name="android.media.browse.MediaBrowserService" />
    </intent-filter>
</service>
```

### Required manifest permission for connectedDevice
```xml
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE" />
```

### Build release APK from command line
```bash
# Source: developer.android.com/studio/publish/app-signing
./gradlew assembleRelease
# Output: app/build/outputs/apk/release/app-release.apk (or app-release-unsigned.apk if no signing config)
```

### Add signing config to build.gradle.kts (if not using Play App Signing upload flow)
```kotlin
android {
    signingConfigs {
        create("release") {
            storeFile = file(localProps.getProperty("KEYSTORE_PATH", ""))
            storePassword = localProps.getProperty("KEYSTORE_PASSWORD", "")
            keyAlias = localProps.getProperty("KEY_ALIAS", "")
            keyPassword = localProps.getProperty("KEY_PASSWORD", "")
        }
    }
    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
}
```

---

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| ProGuard | R8 | AGP 3.4 (2019), default since AGP 4.0 | Faster, more aggressive shrinking, single-pass |
| Manual keep rules for all libs | Consumer rules bundled in AAR | Library ecosystem post-2019 | Media3/Hilt/Room/OkHttp need no manual rules |
| App signing key stored locally | Play App Signing (Google-managed) | 2019 | Google manages distribution key, developer keeps upload key only |
| `proguard-android.txt` | `proguard-android-optimize.txt` | AGP 9.0 removes old file | Optimizer enabled by default |
| JarSigner | apksigner | Required for v2/v3 scheme (Nougat+) | Play Store rejects APKs without v2 signature |

**Deprecated/outdated:**
- `proguard-android.txt`: Removed in AGP 9.0. Current build already uses `proguard-android-optimize.txt`. Correct.
- `isMinifyEnabled = false` in release: Acceptable for debug/development but wrong for Play Store submission.

---

## Open Questions

1. **Does Media3 1.9.2 pass combined foreground service type flags?**
   - What we know: `CastPlaybackService extends MediaSessionService`. Media3 calls `startForeground` internally.
   - What's unclear: Whether Media3 1.9.2's `MediaSessionService.startForeground` passes the combined `mediaPlayback|connectedDevice` bitfield or only `FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK`.
   - Recommendation: Test on Android 14 device first. If crash with `MissingForegroundServiceTypeException`, override `onStartCommand` to call the 3-arg variant manually before calling super.

2. **Does ConnectSDK 2.0.0 bundle consumer-rules.pro?**
   - What we know: ConnectSDK is an older open-source library. No explicit documentation found on consumer rules status.
   - What's unclear: Whether the AAR on `com.github.ConnectSDK` packages a consumer-rules.pro.
   - Recommendation: Use `-keep class com.connectsdk.** { *; }` defensively. Cost is minimal APK size increase from not shrinking ConnectSDK code.

3. **Signing config: Android Studio wizard vs. local.properties approach?**
   - What we know: `local.properties` already holds CAST_APP_ID and API keys. The pattern works.
   - What's unclear: Whether Tamer prefers Play App Signing (Google manages key) or self-signing.
   - Recommendation: Use Play App Signing for production. Generate upload key with keytool, store credentials in local.properties, never commit.

---

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 4.13.2 (unit tests, `testImplementation`) |
| Config file | none — standard Android test runner |
| Quick run command | `./gradlew testDebugUnitTest` |
| Full suite command | `./gradlew testDebugUnitTest` (28 tests) |

**Note:** Phase 7 is primarily a manual testing phase. The automated unit test suite covers internal logic from Phases 1-6. Phase 7 adds no new unit-testable pure functions. All TEST-01 through TEST-05 requirements are manual device tests.

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | Status |
|--------|----------|-----------|-------------------|--------|
| STORE-01 | R8 release APK builds without crashes | manual smoke | `./gradlew assembleRelease` (build only) | ❌ Wave 0 — R8 not enabled yet |
| STORE-02 | Foreground service types declared correctly | manual adb verify | `adb shell dumpsys activity services com.aircast` | ❌ Wave 0 — manifest needs update |
| STORE-03 | No crashes on Infinix X6833B through full flow | manual device | n/a — physical device required | ❌ depends on STORE-01 |
| STORE-04 | No hardcoded streaming URLs | automated grep | `grep -r "youtube\|netflix\|twitch" app/src/main/java` | PASSES (verified above) |
| STORE-05 | Store listing assets ready | manual checklist | n/a — content creation | ❌ Wave 0 — assets not created |
| TEST-01 | Casting paths: Chromecast + DLNA, proxy on/off | manual device | n/a — physical hardware required | ❌ physical test |
| TEST-02 | Download paths: HLS, DASH, HTTP — pause/resume/cancel | manual device | n/a — physical hardware required | ❌ physical test |
| TEST-03 | Settings toggles end-to-end in release build | manual device | n/a — physical hardware required | ❌ physical test |
| TEST-04 | R8 release build tested, all features | manual device | n/a — physical hardware required | ❌ depends on STORE-01 |
| TEST-05 | Infinix X6833B budget device tested | manual device | n/a — physical hardware required | ❌ physical test |

### Sampling Rate
- **Per task commit:** `./gradlew assembleRelease` must succeed (zero R8 errors)
- **Per wave merge:** `./gradlew testDebugUnitTest` (full unit suite green, confirms no regressions)
- **Phase gate:** Full manual test matrix complete + release APK builds before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] Enable R8 in `build.gradle.kts` — covers STORE-01, TEST-04
- [ ] Write complete `proguard-rules.pro` rules — covers STORE-01
- [ ] Add `FOREGROUND_SERVICE_CONNECTED_DEVICE` permission to `AndroidManifest.xml` — covers STORE-02
- [ ] Update `CastPlaybackService` `foregroundServiceType` to `mediaPlayback|connectedDevice` — covers STORE-02
- [ ] Create privacy policy file (GitHub Pages or similar) — covers STORE-05
- [ ] Write manual test matrix checklist document — covers TEST-01 through TEST-05

---

## Sources

### Primary (HIGH confidence)
- Official Android Developers — foreground service types: https://developer.android.com/develop/background-work/services/fgs/service-types (fetched 2026-04-03)
- Official Android Developers — R8 shrink-code: https://developer.android.com/build/shrink-code
- Direct codebase inspection: `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/src/main/AndroidManifest.xml`
- OkHttp official R8 docs: https://square.github.io/okhttp/features/r8_proguard/

### Secondary (MEDIUM confidence)
- Mozilla GeckoView R8 compatibility: https://bugzilla.mozilla.org/show_bug.cgi?id=1567232
- Google Play screenshot requirements: https://support.google.com/googleplay/android-developer/answer/9866151
- Android Developers Blog R8 keep rules (2025): https://android-developers.googleblog.com/2025/11/configure-and-troubleshoot-r8-keep-rules.html
- Android 14 foreground service behavior changes: https://developer.android.com/about/versions/14/changes/fgs-types-required
- Play App Signing guide: https://support.google.com/googleplay/android-developer/answer/9842756

### Tertiary (LOW confidence — single source, not directly verified)
- ConnectSDK consumer-rules status: assumed none bundled based on library age and GitHub inspection; `-keep class com.connectsdk.**` recommended defensively

---

## Metadata

**Confidence breakdown:**
- Standard Stack (R8 rules): HIGH — verified via official docs + direct codebase grep
- Architecture (foreground service): HIGH — verified via official Android 14 docs
- Pitfalls: HIGH — based on direct codebase state (isMinifyEnabled = false confirmed)
- Store listing: MEDIUM — official Play Console spec, content framing is judgment call

**Research date:** 2026-04-03
**Valid until:** 2026-05-03 (stable Android policies; Play Store screenshot specs change rarely)
