# Domain Pitfalls

**Domain:** Android casting + downloading + in-app browsing utility app
**Project:** AirCast v3.0
**Researched:** 2026-04-03

---

## Critical Pitfalls

Mistakes that cause Play Store rejection, rewrites, or app-killing crashes.

### Pitfall 1: R8/ProGuard Strips Media3/ExoPlayer at Build Time

**What goes wrong:** Debug APK works perfectly. Release APK with R8 minification crashes on cast start, media playback, or subtitle loading. R8 strips classes it thinks are unused because Media3 loads them via reflection (decoders, DRM sessions, renderers). The crash only surfaces in production because R8 only runs on release builds.

**Why it happens:** Media3 1.3.0 shipped with an invalid ProGuard rule. Even with fixed versions, Media3's modular architecture uses reflection-based instantiation for codec factories, DRM, and renderer factories. R8 sees no direct references and strips them.

**Consequences:** 100% crash rate on release APK for any media operation. If this ships, every user crashes. You cannot catch this in debug testing.

**Prevention:**
- Add explicit keep rules for `androidx.media3.**` in `proguard-rules.pro`
- Add keep rules for every library that uses reflection: Hilt, Retrofit, Moshi/Gson, NanoHTTPD
- Build a release APK and test EVERY feature on device before ANY store submission
- Run `./gradlew assembleRelease` and install via `adb install` as a gate before store upload

**Detection:** App works in debug, crashes in release. Logcat shows `ClassNotFoundException` or `NoSuchMethodError` in `androidx.media3` namespace.

**Phase:** Must be addressed in Play Store readiness phase. Create a dedicated R8 validation sub-task.

---

### Pitfall 2: Foreground Service Type Declarations Missing or Wrong

**What goes wrong:** Android 14+ (API 34+) requires every foreground service to declare a `foregroundServiceType` in the manifest. Downloads need `dataSync` type. Media playback needs `mediaPlayback` type. Device discovery (SSDP/NSD) needs `connectedDevice` type. Missing declarations cause immediate `MissingForegroundServiceTypeException` crash.

**Why it happens:** AirCast targets compileSdk 35 and minSdk 26. Services written before the Android 14 requirement may lack type declarations. The app has at least three distinct foreground service needs (downloads, playback, device scan) that each require different types.

**Consequences:** Crash on Android 14+ devices (the majority of new installs). Play Store automated testing will flag this during review.

**Prevention:**
- Audit every `Service` class in the manifest for `android:foregroundServiceType`
- Download service: `dataSync` (note: Android 15 imposes 6-hour time limit on `dataSync` -- large downloads must handle service restart)
- Cast/playback service: `mediaPlayback` (runs indefinitely, good)
- Device discovery: `connectedDevice` (requires `FOREGROUND_SERVICE_CONNECTED_DEVICE` permission)
- Add corresponding `<uses-permission>` entries for each type
- Test on Android 14 and Android 15 devices specifically

**Detection:** Crash with `MissingForegroundServiceTypeException` on Android 14+ only. Works fine on Android 13 and below.

**Phase:** Bug sweep / code architecture audit phase. Non-negotiable before store submission.

---

### Pitfall 3: Play Store Rejection for Download Functionality Framing

**What goes wrong:** Google's AI-driven review system (which blocked 1.75M apps in 2025) flags apps that appear to facilitate copyright infringement. An app that prominently features "download any video from any website" in its listing or UI gets flagged for Intellectual Property policy violation. Three DMCA takedown notices and the developer account is terminated.

**Why it happens:** Google applies automated content scanning to store listings, screenshots, and even in-app strings. Video download apps that don't distance themselves from piracy get caught. The PROJECT.md already excludes social media extractors -- good. But the framing matters as much as the functionality.

**Consequences:** App rejected during review. Repeated submissions with same framing lead to account warning. Competitor DMCA takedowns (WVC, 1DM competitors filing against each other is documented) can suspend the app for days.

**Prevention:**
- Frame as "casting app with offline viewing" not "video downloader"
- Store listing: lead with casting, browsing, and legitimate offline use cases
- Do NOT show download functionality in primary screenshots
- Add a DMCA compliance notice / terms of service in-app
- Implement a counter-notification process (you have 10 business days if a DMCA is filed)
- Never mention specific streaming sites (YouTube, Netflix, etc.) in listing or metadata
- The `Out of Scope` exclusion of social media extractors is correct -- enforce it permanently

**Detection:** Rejection email from Google Play citing "Intellectual Property" or "Deceptive Behavior" policy.

**Phase:** Play Store readiness phase. Store listing copy must be reviewed before first submission.

---

### Pitfall 4: Mali GPU BAD_ALLOC With WebView + Compose (Already Hit)

**What goes wrong:** Android WebView (Chromium) and Jetpack Compose both use GPU via Skia. On Mali GPUs (MediaTek budget chipsets like the Infinix X6833B test device), the shared GPU memory pool exhausts, throwing `BAD_ALLOC`. Software rendering works but is unusably sluggish.

**Why it happens:** Two independent GPU-accelerated renderers (Chromium's Skia for WebView, Android's Skia for Compose) fight over the same Mali GPU memory allocator. Adreno (Qualcomm) and Mali-G (Samsung) handle this better due to larger memory pools and better driver allocation. Budget Mali chips have ~2GB shared GPU memory and aggressive allocation limits.

**Consequences:** App is unusable on the primary target demographic (budget Android phones in Africa, India, SEA -- exactly where Infinix, Tecno, Itel dominate). This is already identified in PROJECT.md as requiring a browser engine replacement.

**Prevention:**
- Replace Android WebView with GeckoView (Mozilla's engine, uses its own GPU context separate from Android's Skia)
- GeckoView adds ~30MB APK size (acceptable per PROJECT.md constraints)
- Use GeckoView's `SurfaceView` display mode (better performance, though no animations -- fine for a browser)
- GeckoView's Gecko engine does NOT share the Android Skia GPU context, eliminating the BAD_ALLOC root cause
- Test on Infinix X6833B with GPU profiling (adb shell dumpsys gfxinfo) to confirm fix

**Detection:** Logcat shows `GL_OUT_OF_MEMORY` or `BAD_ALLOC` from `libGLES_mali.so`. App freezes or crashes during scroll/video load in browser.

**Phase:** Browser engine replacement phase (first priority -- blocks all other testing).

---

### Pitfall 5: CastPlayer State Desync After Session Interruption

**What goes wrong:** ExoPlayer's CastPlayer has documented bugs where `currentWindowIndex` returns incorrect values after setting media sources, `isSessionActive` reports true when no session exists, and playback fails to resume after stopping a cast (AudioTrack init failure requiring full app restart). AirCast already has the `isSessionActive=true` ghost state bug.

**Why it happens:** CastPlayer's `StatusListener` sometimes doesn't invoke `onSessionStarted`, which prevents `setRemoteMediaClient` from being called. This leaves the player in a half-initialized state. Network interruptions (WiFi drops, TV sleep, phone lock) make this worse because the Cast SDK's session lifecycle has edge cases that aren't documented.

**Consequences:** User sees cast controls but nothing plays. User must force-close the app. Cast bar appears with no active session (already happening). Resume after cast stop fails with audio errors.

**Prevention:**
- Implement a cast session health check: periodically verify `CastSession.isConnected()` AND `RemoteMediaClient.getMediaStatus() != null` -- both must be true for `isSessionActive`
- Add `SessionManagerListener` with explicit handling for `onSessionEnded`, `onSessionSuspended`, `onSessionResumeFailed`
- On ANY session end/error, force-reset all cast state: clear `RemoteMediaClient`, reset UI, release `CastPlayer`
- Never rely solely on `CastPlayer.isCastSessionAvailable()` -- cross-check with `CastContext.getSessionManager().getCurrentCastSession()`
- Test: start cast, kill WiFi, wait 30 seconds, reconnect -- verify state is clean

**Detection:** Cast bar visible with no TV connection. `isSessionActive` returns true after TV is off. App logs show `RemoteMediaClient` is null but session reports active.

**Phase:** Bug sweep phase. The ghost state bug is already known -- fix must include the health check pattern.

---

## Moderate Pitfalls

### Pitfall 6: Device Discovery Fails on Budget Routers (AP Isolation)

**What goes wrong:** SSDP multicast discovery (UDP 239.255.255.250:1900) fails silently when the router has AP/client isolation enabled. NSD (mDNS) also fails. The app shows "No devices found" even though a Chromecast/DLNA TV is on the same network.

**Why it happens:** Budget routers (common in target markets) enable AP isolation by default to prevent IoT devices from seeing each other. IGMP snooping misconfiguration causes SSDP group membership to expire after a few minutes, making devices appear then disappear.

**Prevention:**
- Manual IP entry (already in requirements) is the escape hatch -- make it prominent, not buried
- Add a troubleshooting card when discovery returns zero devices: "No devices found? Your router may block device discovery. Try manual IP or check router settings."
- Implement a longer SSDP discovery timeout (10+ seconds, not the typical 3)
- Retry SSDP discovery 3 times before showing empty state
- Consider adding a "test connection" button for manual IP that validates the device responds

**Detection:** Discovery works on home WiFi but fails on hotel/campus/budget router WiFi. Users report "no devices" despite TV being on same network.

**Phase:** Bug sweep or UI overhaul phase. Manual IP is already planned; the UX around discovery failure needs attention.

---

### Pitfall 7: Download Service Killed by Android 15 Time Limits

**What goes wrong:** Android 15 imposes a strict 6-hour time limit on `dataSync` foreground services. After 6 hours, the system force-stops the service even if a download is in progress. Large HLS streams with thousands of segments, or queued downloads on slow connections, can exceed this.

**Why it happens:** Google is tightening foreground service abuse. `dataSync` is the correct type for downloads, but it now has a hard ceiling.

**Prevention:**
- Implement download chunking: save segment-level progress to SQLite so interrupted downloads resume from exact position
- On service timeout, schedule a `WorkManager` job to restart the download service
- Show a notification explaining the pause: "Download paused by system. Tap to resume."
- For HLS/DASH: download segments independently and track per-segment completion (already in the 1DM-inspired architecture)
- Consider `FOREGROUND_SERVICE_SPECIAL_USE` as an alternative type if Google's policies allow for download managers (requires justification in Play Console)

**Detection:** Downloads silently stop after exactly 6 hours on Android 15 devices. No crash, just service death.

**Phase:** Download engine hardening phase. Per-segment state persistence is the key architectural decision.

---

### Pitfall 8: GeckoView Integration Complexity

**What goes wrong:** GeckoView is architecturally different from Android WebView. The migration is not a drop-in replacement. `shouldInterceptRequest` (used for ad blocking, video detection, header capture) does not exist in GeckoView. Content blocking uses a different API (GeckoView's built-in tracking protection or a custom `ContentBlockingController`). JavaScript bridge (`addJavascriptInterface`) is replaced by `WebExtension` message ports.

**Why it happens:** GeckoView is Firefox's engine, not Chrome's. The APIs are fundamentally different. Every WebView integration point must be reimplemented.

**Prevention:**
- Map every current WebView touchpoint before starting migration:
  - `shouldInterceptRequest` -> GeckoView `WebRequest` or `WebExtensionController`
  - `addJavascriptInterface` -> `WebExtension` with `MessageDelegate`
  - `WebViewClient` callbacks -> `GeckoSession.NavigationDelegate` + `ContentDelegate`
  - `WebSettings` -> `GeckoSessionSettings` + `GeckoRuntimeSettings`
- Ad blocker: Use GeckoView's built-in content blocking with custom block lists, OR implement as a WebExtension (uBlock Origin pattern)
- Video detection JS: Package as a WebExtension that communicates via message port to native code
- Budget 2-3x the estimated time for this migration. It touches EVERY browser feature.
- Use `SurfaceView` mode (not `TextureView`) -- better performance, lower memory

**Detection:** If you find yourself writing shims to make GeckoView behave like WebView, you're fighting the architecture. Embrace GeckoView's model instead of wrapping it.

**Phase:** Browser engine replacement phase. This is the single riskiest technical task. Needs a spike/prototype before committing to full migration.

---

### Pitfall 9: Settings Save-But-Don't-Read Pattern (Already Hit)

**What goes wrong:** DataStore preferences save correctly but the feature code never reads them. User changes download folder, segment count, concurrent downloads, WiFi-only toggle -- all save silently but the app uses hardcoded defaults. User thinks their settings are applied.

**Why it happens:** Settings UI was built in one pass, feature code in another. The wiring between DataStore and feature logic was never completed. This is a common pattern in rapid prototyping where UI and business logic develop independently.

**Consequences:** Users lose trust. "I set WiFi-only but it downloaded on mobile data and burned my plan." "I set 8 segments but downloads are slow because it's using 3." These are 1-star review generators.

**Prevention:**
- Create a `SettingsContract` interface that documents every setting key, its DataStore key, its default value, and which feature class reads it
- Every feature class must inject the DataStore and read on init -- no hardcoded defaults anywhere
- Write a test/verification checklist: change each setting, verify behavior changes (logcat evidence)
- The already-identified unwired settings: download folder URI, default segment count, max concurrent downloads, WiFi-only downloads

**Detection:** Change a setting, use the feature, check logcat for whether the new value is actually used. If the feature behavior doesn't change, it's unwired.

**Phase:** Bug sweep phase. This is known and documented -- just needs systematic wiring.

---

### Pitfall 10: Closed Testing 14-Day Engagement Requirement

**What goes wrong:** New Google Play developer accounts must pass a closed testing gate: 20+ testers must engage with the app for 14 consecutive days before the app can be promoted to production. Fake testers or testers who install but don't open the app don't count.

**Why it happens:** Google introduced this in 2024 to combat spam apps and developer account farming. It applies to all new developer accounts.

**Consequences:** Delays launch by minimum 2-3 weeks (setup + 14 days + review). If testers don't engage, the clock resets.

**Prevention:**
- Set up closed testing track FIRST, before any other Play Store work
- Recruit 25+ real testers (buffer above 20 minimum) who will actually use the app daily
- Provide testers with a testing checklist to ensure engagement (browse, cast, download)
- Start the 14-day clock as early as possible -- it runs in parallel with other development
- If you already have an established developer account, this may not apply -- verify account status

**Detection:** Play Console shows "Closed testing requirements not met" when trying to promote to production.

**Phase:** Play Store readiness phase. Must be started 3+ weeks before target launch date.

---

## Minor Pitfalls

### Pitfall 11: APK Size Bloat From Ad Block Lists + GeckoView

**What goes wrong:** StevenBlack 92K domain list (~3MB raw) + GeckoView native libraries (~30MB) + Media3/ExoPlayer + Hilt + Compose = APK approaching 60-70MB. Users on budget phones with 32GB storage and slow connections may skip the install.

**Prevention:**
- Use Android App Bundle (AAB) for Play Store -- Google strips unused ABIs, saving ~15MB on per-device installs
- Compress ad block list (gzip, load lazily at runtime)
- Strip unused GeckoView ABI variants in build config
- Target: under 50MB installed size per ABI

**Detection:** Check AAB size in Play Console before publishing. Check per-ABI APK sizes with `bundletool`.

**Phase:** Play Store readiness phase.

---

### Pitfall 12: Proxy Server Port Conflicts

**What goes wrong:** The NanoHTTPD local proxy server (for casting media through the phone) binds to a fixed port. If another app is using that port, or the previous instance didn't release it, the server fails to start. Cast sessions then fail because the TV can't reach the proxy URL.

**Prevention:**
- Use a dynamic port or try a fallback range (e.g., 31640-31650)
- Implement proper server lifecycle: bind in `onStart`, unbind in `onStop`, with try-catch on `BindException`
- Add a health check endpoint (`/ping`) that the app hits before building proxy URLs
- Log the actual bound port so debugging is possible

**Detection:** Cast fails with "connection refused" on the proxy URL. Logcat shows `BindException` from NanoHTTPD.

**Phase:** Cast reliability / bug sweep phase.

---

### Pitfall 13: WebView Cookie/Header Loss on Redirect Chains

**What goes wrong:** Video URLs often go through 3-4 redirects (CDN auth, geo-check, token exchange). The proxy server must forward cookies and headers from the FINAL resolved URL, not the initial one. If headers from redirect step 2 are lost, the CDN returns 403.

**Prevention:**
- Capture headers at every redirect step in `shouldInterceptRequest` / GeckoView equivalent
- The proxy server must replay the complete header chain, including `Referer` from the original page
- Implement cookie jar sharing between browser engine and proxy server
- Test with sites known for complex redirect chains (video hosting sites with geo-restrictions)

**Detection:** Video plays in browser but fails when cast (403/401 from CDN). Works for simple direct URLs but fails for redirect-heavy ones.

**Phase:** Cast reliability phase. The WVC proxy pattern (already documented in priorities) solves this -- implement it correctly.

---

## Phase-Specific Warnings

| Phase Topic | Likely Pitfall | Mitigation |
|-------------|---------------|------------|
| Browser engine replacement | GeckoView API mismatch (#8) | Spike prototype first, map all WebView touchpoints |
| UI overhaul | GPU memory (Compose + browser) (#4) | Verify GeckoView fixes BAD_ALLOC before investing in UI polish |
| Settings sync | Save-but-don't-read (#9) | Wire every setting with verification test |
| Bug sweep | Cast ghost state (#5) | Implement session health check pattern |
| Download engine | Android 15 time limit (#7) | Per-segment persistence, WorkManager fallback |
| Play Store readiness | R8 stripping (#1), listing framing (#3), closed testing delay (#10) | Release APK testing gate, framing review, start closed testing early |
| Cast reliability | Proxy port conflicts (#12), header loss (#13) | Dynamic port, full redirect chain capture |
| Device testing | Budget router AP isolation (#6) | Manual IP UX, discovery troubleshooting card |

---

## Sources

- [Google Play App Rejection Rate in 2026](https://primetestlab.com/blog/google-play-app-rejection-rate-2026)
- [Google blocked over 1.75 million Play Store apps in 2025](https://www.bleepingcomputer.com/news/security/google-blocked-over-175-million-play-store-app-submissions-in-2025/)
- [Google Play Developer Policy Changes 2026](https://openforge.io/google-play-developer-policy-changes-that-matter-in-2026/)
- [Google Play Intellectual Property Policy](https://support.google.com/googleplay/android-developer/answer/9888072?hl=en)
- [DMCA takedown restoration case (AFTVnews)](https://www.aftvnews.com/google-tosses-meritless-dmca-takedown-request-and-restores-my-downloader-app-in-the-google-play-store/)
- [All CastPlayer bugs - ExoPlayer #4168](https://github.com/google/ExoPlayer/issues/4168)
- [ExoPlayer can't resume after cast stop - Media #2382](https://github.com/androidx/media/issues/2382)
- [Media3 invalid ProGuard rule - Media #1187](https://github.com/androidx/media/issues/1187)
- [Android Foreground Service Types](https://developer.android.com/develop/background-work/services/fgs/service-types)
- [Android 15 Foreground Service Changes](https://developer.android.com/about/versions/15/changes/foreground-service-types)
- [Foreground Service Types Required (Android 14)](https://developer.android.com/about/versions/14/changes/fgs-types-required)
- [GeckoView Quick Start](https://firefox-source-docs.mozilla.org/mobile/android/geckoview/consumer/geckoview-quick-start.html)
- [GeckoView Architecture](https://firefox-source-docs.mozilla.org/mobile/android/geckoview/contributor/geckoview-architecture.html)
- [UPnP/DLNA discovery problems (Ubiquiti)](https://community.ui.com/questions/UPnP-DLNA-discovery-problem/5385711a-054b-4633-8ed6-bf25d1824d7b)
- [Mali GPU crashes on Android 14 (Unity)](https://discussions.unity.com/t/crashes-on-android-14-devices-with-mali-gpu-related-to-libgles-mali-so/1521941)
- [libGLES_mali.so crashes (Flutter #180277)](https://github.com/flutter/flutter/issues/180277)
- [Mobile App Retention Benchmarks 2025](https://uxcam.com/blog/mobile-app-retention-benchmarks/)
- [App Development Mistakes That Kill Retention](https://www.abbacustechnologies.com/mobile-app-development-mistakes-that-kill-user-retention/)
- [Android Foreground Services in 2026](https://dev.to/joe_wang_6a4a3e51566e8b52/android-foreground-services-in-2026-what-changed-and-how-to-adapt-2o3d)
- [R8 Obfuscation Void - Silent Killer](https://blog.stackademic.com/the-r8-obfuscation-void-the-silent-killer-of-android-apps-a73fd38410c6)
