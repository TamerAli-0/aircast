# Stack Research

**Domain:** Android casting / streaming app (AirCast)
**Researched:** 2026-03-16
**Confidence:** MEDIUM-HIGH (core stack HIGH, AirPlay LOW)

---

## Recommended Stack

### Core Technologies

| Technology | Version | Purpose | Why Recommended |
|------------|---------|---------|-----------------|
| Kotlin | 2.0.21 | Primary language | Matches existing FlipDroid build config; KSP2 requires 2.0+ |
| AGP | 8.7.3 | Build system | Matches existing config; required for Compose compiler plugin in 2.0+ era |
| Jetpack Compose BOM | 2025.12.00 | UI framework | Latest stable (Dec 2025); includes Material3 1.4 + Compose 1.10 with scroll perf parity to Views |
| Material3 | 1.4.0 (via BOM) | Design system | Glassmorphism-friendly surfaces, dark theme, adaptive color — included in BOM |
| Hilt | 2.51.1 | Dependency injection | Matches existing config; 2.51.1 is KSP-compatible and stable with Kotlin 2.0.21 |
| KSP | 2.0.21-1.0.28 | Annotation processing | Matches existing; required for Hilt + Room — do not use KAPT |
| Media3 (ExoPlayer) | 1.9.2 | Local media playback + HLS/DASH/M3U8 + subtitles | Latest stable (Feb 2025); built-in HLS module, SubtitleView, SRT/VTT/ASS parsing; Cast module in 1.9.0+ |
| OkHttp | 5.x | HTTP client (stream probing, subtitle fetch, API) | Latest stable 2025; Kotlin-native, Happy Eyeballs IPv4+IPv6, used by ExoPlayer's data sources |
| Retrofit | 3.0 | REST API client (Spotify Web API, Apple Music API) | Released May 2025; native suspend function support, Kotlin-first, backwards-compatible |
| Coroutines | 1.x (via Kotlin stdlib) | Async orchestration for device discovery, casting state | Standard; all casting operations are inherently async |
| Haze | 1.7.2 | Background blur / glassmorphism in Compose | Latest stable (Feb 2025); uses GraphicsLayer API (Compose 1.7+); real backdrop blur on Android 12+, graceful scrim fallback below |

### Casting Protocol Libraries

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| UPnPCast | 1.1.2 | DLNA/UPnP device discovery + media casting | Primary DLNA library — Kotlin-native, coroutines, MIT license, tested on Xiaomi/Samsung/LG/Sony TVs; replaces discontinued Cling |
| google-cast-sdk (play-services-cast-framework) | latest via Google | Chromecast / Google Cast sender | Only option for Chromecast — closed-source but free; requires Google Play Services on device |
| media3-cast | 1.9.2 | ExoPlayer-to-Cast session bridge | New module in Media3 1.9.0 — manages local-to-Cast player switching transparently |
| DM-UPnP | fork of Cling | Fallback UPnP if UPnPCast is insufficient | Use only if UPnPCast lacks a specific control feature; more complete but heavier |

**AirPlay (LOW confidence — see notes below):**

| Library | Version | Purpose | Notes |
|---------|---------|---------|-------|
| Custom implementation via JmDNS + HTTP | N/A | AirPlay 1 sender (video URL push) | AirPlay 1 video-only casting is just HTTP POST to `http://[device]:7000/play` with the video URL — no library needed, just OkHttp + JmDNS for device discovery |
| JmDNS | 3.5.x | mDNS / Bonjour discovery for AirPlay devices | Standard Java mDNS library; use for finding `_airplay._tcp` services on LAN |

### Supporting Libraries

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| media3-exoplayer-hls | 1.9.2 (via BOM) | HLS / M3U8 stream parsing and playback | Always — needed for IPTV/M3U playlist support |
| media3-exoplayer-dash | 1.9.2 (via BOM) | DASH stream support | Include for completeness; some cast targets use DASH |
| media3-session | 1.9.2 (via BOM) | MediaSession + MediaSessionService for background casting | Always — required for background playback, lock screen controls, notification |
| media3-ui | 1.9.2 (via BOM) | PlayerView + SubtitleView | Use SubtitleView for local preview; skip PlayerView (using Compose surface instead) |
| Cloudy | 0.5.0 | Secondary blur option (GPU-accelerated, KMP) | Use as fallback if Haze has issues on specific API levels; supports API 23+; liquid glass effect bonus |
| Spotify Android App Remote | 0.8.0 | Remote-control Spotify playback from AirCast | Use for Spotify integration — requires Spotify app installed, free SDK, Apache 2.0; does NOT stream, controls the Spotify app |
| Apple MusicKit for Android | latest | Apple Music playback integration | Requires Apple Developer account; SDK available but token-gated; assess feasibility in dedicated phase |
| Room | 2.7.1 | Local persistence (cast history, M3U playlists, subtitle prefs) | Matches FlipDroid config; works with KSP 2.0.21 |
| DataStore Preferences | 1.x | App settings (theme, gesture sensitivity, subtitle defaults) | Prefer over SharedPreferences; async, Coroutines-native |
| Coil | 3.x | Image loading (device thumbnails, album art) | Kotlin-first, Compose-native; replaces Glide for Compose projects |
| Accompanist (deprecated — use Compose APIs) | N/A | Previously for permissions, pager | Accompanist is mostly merged into Compose itself; use `rememberPermissionState` from accompanist-permissions only if needed |
| Kotlinx Serialization | 1.7.x | JSON parsing for API responses, M3U metadata | Kotlin-native, zero reflection; use instead of Gson |

### Development Tools

| Tool | Purpose | Notes |
|------|---------|-------|
| Android Studio | IDE | Requires Ladybug or later for AGP 8.7.3 |
| KSP 2.0.21-1.0.28 | Annotation processing | Must match Kotlin version exactly |
| LeakCanary | Memory leak detection | Add to `debugImplementation` only; critical for long-running casting service |
| Compose UI Testing | Compose component tests | `androidx.compose.ui:ui-test-junit4` |

---

## Build Config (Gradle Dependencies)

```kotlin
// BOM — pins all Media3 versions together
implementation(platform("androidx.media3:media3-bom:1.9.2"))
implementation("androidx.media3:media3-exoplayer")
implementation("androidx.media3:media3-exoplayer-hls")
implementation("androidx.media3:media3-exoplayer-dash")
implementation("androidx.media3:media3-session")
implementation("androidx.media3:media3-cast")
implementation("androidx.media3:media3-ui")

// Compose BOM — pins all Compose versions
implementation(platform("androidx.compose:compose-bom:2025.12.00"))
implementation("androidx.compose.ui:ui")
implementation("androidx.compose.material3:material3")
implementation("androidx.compose.ui:ui-tooling-preview")

// Casting protocols
implementation("io.github.yinnho:upnpcast:1.1.2")
implementation("com.google.android.gms:play-services-cast-framework:latest.release")

// Blur / glassmorphism
implementation("dev.chrisbanes.haze:haze:1.7.2")

// Networking
implementation("com.squareup.okhttp3:okhttp:5.0.0")
implementation("com.squareup.retrofit2:retrofit:3.0.0")
implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

// DI
implementation("com.google.dagger:hilt-android:2.51.1")
ksp("com.google.dagger:hilt-android-compiler:2.51.1")

// Storage
implementation("androidx.room:room-runtime:2.7.1")
implementation("androidx.room:room-ktx:2.7.1")
ksp("androidx.room:room-compiler:2.7.1")
implementation("androidx.datastore:datastore-preferences:1.1.1")

// Image loading
implementation("io.coil-kt.coil3:coil-compose:3.1.0")

// Spotify
implementation("com.spotify.android:app-remote:0.8.0")

// mDNS for AirPlay discovery
implementation("org.jmdns:jmdns:3.5.12")

// Debug only
debugImplementation("com.squareup.leakcanary:leakcanary-android:2.14")
```

---

## Alternatives Considered

| Recommended | Alternative | When to Use Alternative |
|-------------|-------------|-------------------------|
| UPnPCast | Cling (4thline) | Never — Cling is abandoned since 2016, fails on modern Android |
| UPnPCast | DM-UPnP (DistriMind fork) | If UPnPCast missing UPnP AV device control; heavier dependency |
| UPnPCast | Connect SDK | Connect SDK last updated Aug 2022, lacks active maintenance; only worth it if you need its webOS/LG SSAP protocol support out of the box |
| Media3 ExoPlayer | old standalone ExoPlayer | Never — google/ExoPlayer repo is deprecated, explicitly redirects to androidx/media |
| Haze | Cloudy | If you need liquid glass effects or KMP in future; both are valid, Haze has better Compose integration |
| Haze | RenderScript blur | Deprecated in API 31; Android itself deprecated RenderScript |
| Retrofit 3 + OkHttp 5 | Ktor | Ktor is valid for KMP; for Android-only Retrofit 3 has better ecosystem familiarity |
| Kotlinx Serialization | Gson | Gson has no Kotlin null-safety; Moshi also valid but KX-Serialization is compile-time |
| Coil 3 | Glide | Glide is Java-first; Coil 3 is Kotlin/Compose-native, supports KMP |
| DataStore | SharedPreferences | SharedPreferences is synchronous, no type safety, no Flow |
| Custom AirPlay 1 over HTTP | DroidPlay (tutikka) | DroidPlay is an app, not a library; last commit 2021; unusable as a dependency |

---

## What NOT to Use

| Avoid | Why | Use Instead |
|-------|-----|-------------|
| Cling (org.fourthline.cling) | Abandoned 2016, broken on Android 12+ due to Java module restrictions | UPnPCast 1.1.2 |
| google/ExoPlayer (standalone) | Explicitly deprecated by Google; no new releases | androidx/media Media3 1.9.2 |
| ConnectSDK | Last release Aug 2022, no Kotlin support, Jetifier required, incompatible with AGP 8.x | UPnPCast (DLNA) + media3-cast (Chromecast) separately |
| RenderScript (blur) | Deprecated in API 31, removed in API 35 | Haze 1.7.2 (uses GraphicsLayer + AGSL shaders) |
| KAPT | Slower than KSP, incompatible with Kotlin 2.0 incremental compilation | KSP 2.0.21-1.0.28 |
| Gson | Not Kotlin-null-safe, reflection-based, slower | Kotlinx Serialization |
| librespot-java | Reverse-engineered Spotify client library — violates Spotify ToS, ban risk for app | Spotify App Remote SDK (official) |
| libspotify | Explicitly deprecated by Spotify since 2022 | Spotify App Remote SDK |
| AccompanistWebView | Deprecated in Accompanist; no longer maintained | Use Android WebView directly via AndroidView composable |

---

## Stack Patterns by Variant

**For DLNA casting:**
- Use UPnPCast for discovery (SSDP) + control (UPnP AV)
- Serve media via a local HTTP server (NanoHTTPD or Ktor server) so DLNA renderer can pull the stream
- DLNA renderers pull content — they don't receive a push stream like Chromecast

**For Chromecast casting:**
- Use `play-services-cast-framework` for session management
- Use `media3-cast` to bridge ExoPlayer ↔ CastPlayer — same API, seamless local-to-cast switch
- Requires Custom Receiver app on Chromecast OR use Default Media Receiver (no setup needed for basic video URLs)

**For AirPlay casting:**
- AirPlay 1 (video URL mode): HTTP POST to `http://[device-ip]:7000/play` with body `Content-Location: [url]\nStart-Position: 0\n` — zero library needed beyond OkHttp
- AirPlay 2: Significantly more complex (PTP, NTP sync, Fair Play encryption) — no production-grade open-source Android sender exists; LOW confidence any library covers this cleanly
- Recommend: Phase AirPlay as "AirPlay 1 video push" in MVP, defer AirPlay 2 audio sync to later phase

**For background casting persistence:**
- Use `MediaSessionService` (Media3 session module) — extends `Service`, handles foreground service type `mediaPlayback` automatically
- Declare `foregroundServiceType="mediaPlayback"` in manifest (required Android 14+)
- Cast session state lives in the service; UI reconnects via `MediaController`

**For glassmorphism UI:**
- Use `haze` modifier on containers that need frosted-glass appearance
- Wrap navigation bars, bottom sheets, and card overlays with `HazeState`
- Android 12+ gets real blur; below 12 gets a semi-transparent scrim — acceptable for min SDK 26+
- Theme variants: implement as `ColorScheme` swaps in Material3 `MaterialTheme`; 4 dark variants = 4 `darkColorScheme()` definitions

**For M3U / IPTV:**
- Media3's `HlsMediaSource` handles M3U8 playlists natively
- For M3U playlist parsing (channel list format), write a lightweight parser — no well-maintained library exists; M3U is simple enough (300 lines of Kotlin)
- Map parsed channels to `MediaItem` list; feed to ExoPlayer or cast session

**For subtitle casting:**
- SRT/VTT: Media3 parses natively when attached as `SubtitleConfiguration` to `MediaItem`
- ASS/SSA: Media3 has limited ASS support (basic styling only); for full ASS rendering consider `libass` via NDK or accept styling loss
- When casting to DLNA: side-load subtitles as SRT via `<res protocolInfo="http-get:*:text/srt:*">` in DIDLite
- When casting to Chromecast: WebVTT only via `TextTrackStyle` in Cast SDK

---

## Version Compatibility

| Package | Compatible With | Notes |
|---------|-----------------|-------|
| Hilt 2.51.1 | KSP 2.0.21-1.0.28, Kotlin 2.0.21 | Confirmed working (matches FlipDroid build) |
| Room 2.7.1 | KSP 2.0.21-1.0.28 | Room 2.6.1 + KSP 2.2.x breaks — 2.7.1 fixes this (learned from FlipDroid) |
| Media3 1.9.2 | minSdk 23, targetSdk 35 | 1.9.0 bumped min SDK from 21 to 23 |
| Haze 1.7.2 | Compose BOM 2025.12.00 (Compose 1.10) | Requires Compose 1.7+ for GraphicsLayer API |
| Compose BOM 2025.12.00 | AGP 8.7.3, Kotlin 2.0.21 | Stable Dec 2025 |
| UPnPCast 1.1.2 | Android API 21+ | MIT license, no conflict with other libs |
| play-services-cast-framework | Requires Google Play Services | Will not work on AOSP/Chinese phones without GMS |
| Spotify App Remote 0.8.0 | Requires Spotify app installed | Last SDK release Jul 2023; still operational |

---

## AirPlay Notes (LOW confidence)

AirPlay 2 on Android as a sender has no reliable, maintained open-source library as of 2026-03. The protocol requires:
- PTP time sync
- RTSP over TCP with Fair Play DRM (for protected content)
- Homekit pairing for AirPlay 2 devices

The only viable approach for AirPlay 1 (all Apple TVs pre-4K-2nd-gen, older AirPort Express, many third-party receivers) is the raw HTTP API — discoverable via mDNS `_airplay._tcp`, controllable via HTTP to port 7000. This covers a useful subset of real-world devices.

AirPlay 2 requires a dedicated research phase before implementation commitment.

---

## Sources

- [Media3 1.9.2 GitHub Releases](https://github.com/androidx/media/releases) — version verified HIGH confidence
- [Android Developers Blog: Media3 1.9.0](https://android-developers.googleblog.com/2025/12/media3-190-whats-new.html) — media3-cast module confirmed
- [UPnPCast GitHub](https://github.com/yinnho/UPnPCast) — v1.1.2, MIT license, Kotlin-native, MEDIUM confidence
- [Haze 1.7.2 GitHub Releases](https://github.com/chrisbanes/haze/releases) — version verified HIGH confidence
- [Cloudy 0.5.0 GitHub](https://github.com/skydoves/Cloudy) — MEDIUM confidence
- [Haze docs](https://chrisbanes.github.io/haze/latest/) — API 12+ real blur, fallback behavior confirmed HIGH confidence
- [Compose BOM 2025.12.00 announcement](https://android-developers.googleblog.com/2025/12/whats-new-in-jetpack-compose-december.html) — HIGH confidence
- [Google Cast SDK Release Notes](https://developers.google.com/cast/docs/release-notes) — MEDIUM confidence
- [ConnectSDK Android GitHub](https://github.com/ConnectSDK/Connect-SDK-Android) — last release 2022, LOW confidence for current use
- [Retrofit 3.0 release](https://github.com/square/retrofit/releases) — MEDIUM confidence
- [OkHttp changelog](https://square.github.io/okhttp/changelogs/changelog/) — MEDIUM confidence
- [Spotify Android SDK GitHub](https://github.com/spotify/android-sdk) — v0.8.0 Jul 2023, confirmed remote control only, HIGH confidence
- [Android Foreground Services docs](https://developer.android.com/develop/background-work/services/fgs/service-types) — mediaPlayback type required, HIGH confidence
- [Media3 Background Playback](https://developer.android.com/media/media3/session/background-playback) — MediaSessionService pattern, HIGH confidence
- [openairplay/ap2-sender](https://github.com/openairplay/ap2-sender) — Objective-C only, not Android, LOW confidence for AirPlay 2
- [DM-UPnP GitHub](https://github.com/DistriMind/DM-UPnP) — Cling fork, LOW-MEDIUM confidence

---

*Stack research for: AirCast — Android casting app*
*Researched: 2026-03-16*
