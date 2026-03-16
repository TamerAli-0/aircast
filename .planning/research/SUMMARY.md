# Project Research Summary

**Project:** AirCast
**Domain:** Android multi-protocol video casting app (WebView browser + DLNA/Chromecast/AirPlay + M3U IPTV)
**Researched:** 2026-03-16
**Confidence:** MEDIUM-HIGH

## Executive Summary

AirCast is an Android app in an established category with clear technical patterns and well-understood competitor gaps. The core product is a WebView browser that detects video URLs via JS injection, combined with a multi-protocol casting engine that talks to Chromecast, DLNA smart TVs, and AirPlay devices. The recommended build uses Kotlin 2.0.21 + Jetpack Compose + Media3 1.9.2 as the local playback and Cast bridge layer, with UPnPCast for DLNA and the official Cast SDK for Chromecast. The architecture centers on an `ICastProtocol` interface that abstracts all three protocols behind a unified API, with all long-running cast logic living in a `CastForegroundService` rather than any ViewModel.

The competitive opportunity is clear: Web Video Caster (50M users) has surface-level video detection and a dated UI. BubbleUPnP and LocalCast focus on local media, not web video. No competitor combines deep JS-injection video detection with gesture-driven remote control and a premium glassmorphism UI. AirCast's v1 differentiators — deeper video interception (XHR/fetch/blob override), real-time subtitle sync slider, gesture remote, and ambient Now Playing screen — are all technically feasible and competitor-unmatched.

The critical risks are: (1) Samsung TVs 2019+ dropped DLNA entirely — target Samsung via Chromecast, not DLNA; (2) DLNA multicast discovery fails on ~40% of real home networks — retry logic and manual IP fallback are mandatory, not optional; (3) WebView JS injection fails on blob/MSE streams and CSP-strict sites — multi-layer interception strategy is required from day one; (4) AirPlay sender is legally encumbered — ship as "experimental HTTP v1 only" with no trademark claims; (5) CastContext async init must be used or the app crashes cold on devices without Google Play Services.

## Key Findings

### Recommended Stack

The stack matches the existing FlipDroid build config exactly, minimizing new dependency risk. Kotlin 2.0.21 + AGP 8.7.3 + KSP 2.0.21-1.0.28 + Hilt 2.51.1 + Room 2.7.1 are all confirmed-working from FlipDroid. The major new additions are Media3 1.9.2 (ExoPlayer + CastPlayer + MediaSession), UPnPCast 1.1.2 (Kotlin-native DLNA replacement for abandoned Cling), and Haze 1.7.2 (glassmorphism blur with real backdrop blur on Android 12+). The Compose BOM 2025.12.00 is current stable. Retrofit 3.0 and OkHttp 5.x are the HTTP layer.

**Core technologies:**
- Kotlin 2.0.21 + AGP 8.7.3 + KSP 2.0.21-1.0.28: existing build config — zero risk
- Media3 1.9.2 (ExoPlayer + media3-cast + media3-session): local playback, Cast bridge, background service, HLS/M3U8 — one BOM pins all versions
- UPnPCast 1.1.2: Kotlin-native DLNA/UPnP — replaces abandoned Cling (broken on Android 12+); MIT license
- play-services-cast-framework: only official Chromecast SDK — required, no alternative
- Haze 1.7.2: real backdrop blur on Android 12+, scrim fallback below — drives the glassmorphism identity
- Hilt 2.51.1: DI — confirmed compatible with Kotlin 2.0.21 and KSP
- Room 2.7.1: local DB — history, channels, queue, subtitle prefs — confirmed KSP-compatible
- JmDNS 3.5.x: mDNS discovery for AirPlay devices (`_airplay._tcp`) — no library for AirPlay protocol itself
- Spotify App Remote SDK 0.8.0: remote-controls Spotify app (does NOT stream) — legal, free, Apache 2.0

**What NOT to use:** Cling (dead 2016), standalone ExoPlayer (deprecated), ConnectSDK (dead 2022), KAPT (incompatible with Kotlin 2.0), librespot-java (Spotify ToS violation), any third-party AirPlay SDK without legal review.

### Expected Features

Research against Web Video Caster, BubbleUPnP, LocalCast, and AllCast confirms the feature landscape clearly. The table stakes are non-negotiable for launch. The differentiators are where AirCast wins.

**Must have (table stakes — v1):**
- Multi-device casting: Chromecast + DLNA — without this there is no app
- In-browser video detection with JS injection — the defining feature of the category
- Subtitle load from file (SRT/ASS) + OpenSubtitles search — every serious competitor has this
- Subtitle timing offset adjustment — users notice immediately when missing
- Video history with page URL + progress tracking — enables resume; Web Video Caster charges for this
- Queue management (add/remove/reorder) — users expect playlist management
- Gesture remote (swipe seek/volume, tap play/pause) — no competitor does this well
- Glassmorphism dark UI + ambient Now Playing screen — brand identity must be in from day one
- Local media casting (device storage) — required for "complete" feeling
- Device discovery and selection — obvious requirement

**Should have (competitive differentiators — v1.x):**
- M3U/IPTV playlist import with channel browser — cord-cutting segment
- EPG guide for IPTV — LocalCast has it; pairs with M3U
- Next episode auto-detection via DOM scraping — no competitor does this
- Sleep timer with fade-out — maps to ambient bedtime watching use case
- PiP browser while casting — no competitor offers this prominently
- Progress resume across sessions — store position, restore on reconnect
- Device auto-reconnect with position restore — cast session survives WiFi blips
- SMB/NAS browsing — extends local media

**Defer (v2+):**
- Audio capture casting (Spotify/Apple Music via AudioPlaybackCapture) — HIGH complexity
- Subtitle style visual editor — design work is significant; needs custom receiver in prod first
- Cloud drive browsing (Google Drive/Dropbox/OneDrive) — OAuth per provider, server costs
- VobSub/PGS subtitle support — power-user edge case
- Spotify Connect receiver mode — requires Spotify partnership or legally risky approaches

**Anti-features (explicitly exclude):**
- Screen mirroring — different tech stack, misleads users, degrades cast experience
- Built-in video downloader — DMCA risk, Play Store rejection
- DRM-protected stream support (Netflix, Disney+) — technically impossible without studio licenses
- YouTube casting in-browser — YouTube actively breaks it, ongoing maintenance trap

### Architecture Approach

AirCast follows a strict 4-layer architecture: Compose UI layer, domain/use-case layer (pure Kotlin, no Android deps), service/protocol layer, and data layer. The key architectural decision is the `ICastProtocol` interface that all three protocols (DLNA, Chromecast, AirPlay) implement, allowing `CastSessionManager` to swap protocols transparently without any ViewModel changes. All cast I/O must live in `CastForegroundService` (extends `MediaSessionService`) — never in a ViewModel — so sessions survive rotation, backgrounding, and battery optimization kills.

**Major components:**
1. `BrowserScreen` + `VideoDetectorBridge` — WebView with injected `video_detector.js`; intercepts XHR/fetch/MutationObserver; posts detected URLs to native
2. `ICastProtocol` interface + `DlnaProtocol` / `ChromecastProtocol` / `AirPlayProtocol` implementations — unified cast API; capability flags handle protocol differences
3. `DeviceDiscoveryService` — parallel SSDP + Android NSD merged into single `Flow<List<CastDevice>>`; deduplicates by IP; classifies by SERVER header
4. `CastForegroundService` (`MediaSessionService`) — owns ExoPlayer + CastPlayer + MediaSession; single source of truth for all playback state; DLNA/AirPlay run as parallel singletons within this service
5. `CastSessionManager` (Hilt @Singleton) — selects protocol by device type; publishes `StateFlow<CastState>` to all subscribers
6. `SubtitleEngine` — SRT/ASS/VTT parser + sync engine; different output paths for Chromecast (MediaTrack) vs. DLNA (serve modified stream or burn-in)
7. `ThemeEngine` — glassmorphism variants; AGSL shader on Android 13+; Haze blur on 12+; scrim fallback below

**Key patterns:**
- Protocol Facade: `ICastProtocol` with `capabilities: Set<CastCapability>` — ViewModels never change when protocols are added
- JS-Bridge detection: inject `video_detector.js` on `onPageFinished`; use `shouldInterceptRequest` as secondary fallback only
- Discovery aggregator: `merge(ssdpFlow, nsdFlow).distinctUntilChangedBy { it.id }` — always-on, not just when picker opens
- Custom Cast receiver WebApp: required for subtitle rendering, style control, and real-time sync on Chromecast — build this early

### Critical Pitfalls

1. **Samsung TVs 2019+ have no DLNA** — document in compatibility matrix day one; target Samsung exclusively via Chromecast; never promise Samsung DLNA unless tested on specific model with date
2. **DLNA multicast fails on ~40% of real networks** — implement SSDP retry at 500ms/2s/5s; add manual IP entry fallback; test on Eero/Deco mesh with AP isolation before shipping
3. **WebView JS detection misses blob URLs, MSE, and CSP-strict sites** — multi-layer strategy: inject XHR/fetch override in `onPageStarted` (before page scripts); `URL.createObjectURL()` override for blobs; `shouldInterceptRequest` for plain GET M3U8; accept MSE+DRM as unsupported and handle gracefully
4. **AirPlay sender is legally encumbered** — implement AirPlay v1 HTTP only (`/play`, `/scrub`, `/stop`); no trademark claims in Play Store listing; label as experimental; make go/no-go decision before writing any AirPlay code
5. **CastContext sync init crashes cold start** — use `CastContext.getSharedInstance(context, executor)` async exclusively; handle `ModuleUnavailableException` gracefully; test on Amazon Fire tablet (no Play Services) before release
6. **Foreground service type misconfiguration = Play Store rejection** — declare `android:foregroundServiceType="mediaPlayback"` + `FOREGROUND_SERVICE_MEDIA_PLAYBACK` permission for DLNA; do not use Cast SDK's foreground service management for DLNA; validate Play Console policy section before submission

## Implications for Roadmap

Based on combined research, the architecture's own build order (ARCHITECTURE.md Phase 1-11) and the feature dependency graph from FEATURES.md agree strongly. The suggested roadmap maps directly to this order.

### Phase 1: Foundation + Domain Models
**Rationale:** Domain models, `ICastProtocol` interface, Room schema, and Hilt DI graph are load-bearing for everything else. Building them first means no refactoring later. The AirPlay legal decision must also happen here before any protocol code is written.
**Delivers:** Compilable project skeleton; domain model (`CastDevice`, `CastState`, `MediaItem`, `SubtitleTrack`); DI graph; empty Room DB; AirPlay go/no-go decision documented
**Addresses:** Lays groundwork for all P1 features
**Avoids:** AirPlay legal pitfall (go/no-go decision made before code), Samsung DLNA scoping (documented in compatibility matrix)

### Phase 2: Device Discovery Engine
**Rationale:** Discovery must exist before any protocol can be tested. DLNA multicast reliability issues (Pitfall 2) must be solved here, not retrofitted. Manual IP fallback must be in this phase.
**Delivers:** `DeviceDiscoveryService` (SSDP + NSD merged flow); `DevicePickerSheet` UI; retry logic at 500ms/2s/5s; manual IP entry fallback
**Uses:** JmDNS, UPnPCast SSDP, Android NSD
**Avoids:** DLNA multicast reliability pitfall (retry + manual fallback built before any protocol ships)
**Research flag:** Test on mesh WiFi (Eero/Deco with AP isolation) before this phase is considered done

### Phase 3: Chromecast Protocol + Foreground Service
**Rationale:** Chromecast is the most reliable protocol and has the best SDK support. Building it first establishes the `CastForegroundService` pattern that DLNA and AirPlay will then slot into. Cast SDK's async init pitfall must be handled here.
**Delivers:** `CastForegroundService` (`MediaSessionService` + ExoPlayer + CastPlayer); `ChromecastProtocol` implementing `ICastProtocol`; `CastControlScreen`; background casting that survives rotation and app backgrounding; system media notification
**Avoids:** CastContext async init crash (Pitfall 6); foreground service type misconfiguration (Pitfall 5)

### Phase 4: DLNA Protocol
**Rationale:** DLNA is additive — plugs behind `ICastProtocol` interface already proven by Chromecast. MIME type header correctness for LG/Sony must be addressed here.
**Delivers:** `DlnaProtocol` (UPnPCast); UPnP AV transport control; DLNA device classification in discovery; MIME type headers for MP4/MKV/WebM/HLS
**Uses:** UPnPCast 1.1.2
**Avoids:** Hardcoded content-type headers (ARCHITECTURE anti-pattern 4); Samsung DLNA scoping (document pre-2019 only)

### Phase 5: WebView Browser + Video Detection
**Rationale:** Cast pipeline is proven before browser is built — detected URLs can be cast immediately. JS detection multi-layer strategy (Pitfall 3) must be implemented from the start.
**Delivers:** `BrowserScreen` + WebViewClient; `video_detector.js` (XHR/fetch/MutationObserver + `URL.createObjectURL` override); `shouldInterceptRequest` fallback; `VideoDetectedBar` bottom sheet; graceful "protected content" handling for MSE+DRM
**Avoids:** Single-layer JS detection pitfall (Pitfall 3); JS interface security (bind to trusted domains only)
**Research flag:** This phase needs validation against a 20-site test corpus (including Twitch, Dailymotion, CSP-strict sites) before release. Standard pattern exists but real-world failure modes are broad.

### Phase 6: Subtitle Engine + Custom Cast Receiver
**Rationale:** Custom Cast receiver WebApp is a load-bearing dependency for subtitle style control. The receiver must ship before the subtitle editor is useful. SRT/ASS are table stakes; Chromecast MediaTrack path is simpler than DLNA.
**Delivers:** `SrtParser` + `AssParser` + `SubtitleSyncEngine`; OpenSubtitles API integration; real-time offset slider; Chromecast `MediaTrack` subtitle integration; custom receiver WebApp; DLNA subtitle burn-in path (flag as research-required)
**Uses:** Media3 MediaTrack API
**Avoids:** CastPlayer subtitle sideloading limitation (subtitles must be URL-hosted for Cast)
**Research flag:** DLNA subtitle burn-in (local HTTP server serving modified stream) needs dedicated research — complexity is HIGH.

### Phase 7: M3U/IPTV Channel Browser
**Rationale:** Independent of cast pipeline; can proceed in parallel with Phase 5/6 if resources allow. M3U import adds the cord-cutting user segment. Streaming parser is required — synchronous parse of 50k channels causes ANR.
**Delivers:** `M3UFetcher` + `ParseM3UUseCase` (streaming line-by-line with 200-item batch Room inserts); `ChannelBrowserScreen` with search/filter/favorites; basic EPG via XMLTV parser
**Avoids:** Synchronous M3U parse anti-pattern (ARCHITECTURE anti-pattern 4)

### Phase 8: Queue Manager
**Rationale:** Queue and next-episode detection share a data model. Queue must exist before next-episode auto-detection is meaningful. `MediaItem` model from Phase 1 makes this straightforward.
**Delivers:** `QueueManager` with add/remove/reorder; `QueueScreen` UI; auto-advance to next queue item; foundation for next-episode detection

### Phase 9: Gesture Remote + PiP
**Rationale:** Polish phase that elevates the UX above competitors. Gesture remote has no architectural dependencies beyond an active `ICastProtocol`. PiP is a standard Android API.
**Delivers:** `GestureTouchpad` overlay (swipe seek, swipe volume, tap play/pause, long-press skip); `PictureInPictureParams` PiP browser; sleep timer with fade-out; ambient Now Playing screen

### Phase 10: AirPlay Protocol (conditional)
**Rationale:** Lowest confidence, highest legal risk. Built last so it doesn't delay anything if the legal go/no-go from Phase 1 is "no." AirPlay v1 HTTP only — no mirroring, no AirPlay 2.
**Delivers:** `AirPlayProtocol` HTTP v1 (`/play`, `/scrub`, `/stop`); mDNS `_airplay._tcp` discovery integration; labeled as "experimental" in UI
**Avoids:** AirPlay legal pitfall (HTTP v1 only, no trademark claims)
**Research flag:** Needs dedicated research phase — no maintained JVM/Kotlin AirPlay sender confirmed; test against real Apple TV hardware before committing.

### Phase 11: Theme Engine + Polish
**Rationale:** Theme engine is last because it touches every screen. Building it after all screens exist means one pass, not re-theming throughout. AGSL shaders require Android 13+; Haze handles graceful fallback.
**Delivers:** Multiple glassmorphism `darkColorScheme()` variants; `ThemeEngine` with `DataStore` persistence; AGSL shader blur on Android 13+; Haze blur on 12+; scrim fallback below 12; theme picker UI

### Phase Ordering Rationale

- The `ICastProtocol` interface in Phase 1 means protocols in Phases 3/4/10 are additive — prior work never breaks.
- Discovery (Phase 2) must precede any protocol implementation — no point building a cast session you can't test against a discovered device.
- Chromecast before DLNA because Cast SDK is better-documented and regression-tests DLNA cheaply — if Chromecast still works after DLNA is added, the interface abstraction is correct.
- WebView (Phase 5) after cast pipeline (Phases 3/4) because the detection is only useful if you can cast the result immediately during development.
- Subtitles (Phase 6) after stable cast sessions — subtitle sync polling requires a stable `CastState` position feed.
- Theme engine last — retrofitting one theme system onto finished screens is simpler than re-theming screens as each is built.

### Research Flags

Phases requiring deeper research during planning:

- **Phase 5 (WebView Detection):** JS injection failure modes are site-specific and unpredictable. Needs a test corpus of 20+ real streaming sites before this phase is signed off. Blob URL interception in particular needs prototype validation.
- **Phase 6 (DLNA Subtitle Burn-in):** No well-documented pattern for on-device subtitle burn-in into a live stream served to a DLNA renderer. May require ffmpeg integration or acceptance that DLNA subtitles are unsupported in v1.
- **Phase 10 (AirPlay):** No confirmed maintained JVM/Kotlin AirPlay sender library. Protocol details are reverse-engineered. Needs hardware testing (real Apple TV) and a legal review before code is written.

Phases with standard, well-documented patterns (research phase can be skipped):

- **Phase 3 (Chromecast):** Google Cast SDK is fully documented with official Android samples. `media3-cast` module is official. Standard patterns apply.
- **Phase 7 (M3U parsing):** M3U format is simple; streaming parse pattern is documented; Room batching is standard. No research needed.
- **Phase 9 (Gesture remote + PiP):** Both are standard Android APIs with official documentation and samples.
- **Phase 11 (Theme Engine):** Haze and Material3 are well-documented. AGSL shaders are new but Haze abstracts them.

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Stack | HIGH | Core stack matches existing FlipDroid config — confirmed working. Media3 1.9.2 verified via official release notes. UPnPCast 1.1.2 is MEDIUM (actively maintained but less battle-tested than Cast SDK). AirPlay LOW — no confirmed JVM sender library. |
| Features | MEDIUM-HIGH | Competitor feature sets verified via official sites and changelogs. User pain points from aggregated Play Store reviews. Audio capture mechanics confirmed via Android developer docs. DRM limitation is well-established fact. |
| Architecture | MEDIUM-HIGH | Core Android patterns (MediaSessionService, foreground service types, WebView JS bridge) are HIGH — official docs. UPnPCast integration patterns are MEDIUM — less community documentation than Cling era. AirPlay sender path is LOW. |
| Pitfalls | MEDIUM | Samsung DLNA drop and CastContext async init are well-documented. DLNA multicast reliability is community-verified (AVS Forum, Home Assistant). AirPlay legal risk is MEDIUM-LOW — real but severity unverified without legal counsel. |

**Overall confidence:** MEDIUM-HIGH

### Gaps to Address

- **AirPlay legal risk severity:** Research identifies the risk but cannot quantify it without legal review. Recommendation: treat as HIGH risk, ship v1 without AirPlay, add in a post-v1 update after assessing legal appetite.
- **UPnPCast real-device compatibility:** Library is actively maintained but younger than Cling. Needs testing against LG WebOS, Sony Bravia, and Philips DLNA targets specifically — not just Samsung (which dropped DLNA anyway).
- **DLNA subtitle burn-in feasibility:** No confirmed pattern for serving subtitle-burned streams from Android to a DLNA renderer in real time. May need to accept that DLNA subtitle support in v1 is "SRT file displayed on phone, not on TV."
- **WebView JS detection on modern sites:** The multi-layer approach is the right strategy, but exact success rate on real sites (Twitch, Dailymotion, etc.) is unknown until a prototype is tested. Build the test corpus in Phase 5 planning.
- **Play Services dependency for Chromecast:** `play-services-cast-framework` requires Google Play Services. On AOSP/Chinese phones without GMS, Chromecast is simply unavailable. Handle `ModuleUnavailableException` gracefully and hide Chromecast UI entirely when it fails to init.

## Sources

### Primary (HIGH confidence)
- Android Developers — Media3 1.9.2 release notes and MediaSessionService background playback guide
- Android Developers — Foreground service types (API 34+ requirements)
- Android Developers — Google Cast SDK release notes and CastContext async init deprecation
- Android Developers — WebView `shouldInterceptRequest` and `addJavascriptInterface` documentation
- Android Developers — AudioPlaybackCapture API
- Google Cast — Media Tracks API (subtitles)
- Haze 1.7.2 — official documentation (API 12+ real blur, fallback behavior confirmed)
- Compose BOM 2025.12.00 — official Android Developers blog announcement

### Secondary (MEDIUM confidence)
- UPnPCast GitHub (yinnho/UPnPCast) — v1.1.2, MIT license, Kotlin-native
- Web Video Caster version history (v2.45–2.52 changelogs) — feature baseline comparison
- BubbleUPnP, LocalCast, AllCast official sites — competitor feature sets
- Samsung DLNA removal (2021) — corroborated via Home Assistant community + en.tab-tv.com
- SSDP multicast issues — AVS Forum + Home Assistant community
- Connect SDK overview — architecture patterns (library abandoned but patterns valid)
- M3UAndroid GitHub — reference IPTV architecture
- Cross-platform wireless display SDK guide (brightcoding.dev, 2025-12-31)

### Tertiary (LOW confidence)
- AirPlay reverse engineering (HackerNews) — legal risk discussion; real but unquantified
- WebView blob download handling (single community article) — needs prototype validation
- openairplay/ap2-sender — Objective-C only, not Android; confirms AirPlay 2 complexity

---
*Research completed: 2026-03-16*
*Ready for roadmap: yes*
