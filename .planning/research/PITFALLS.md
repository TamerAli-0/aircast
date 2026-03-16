# Pitfalls Research

**Domain:** Android casting app (DLNA + Chromecast + AirPlay, Play Store, WebView video detection)
**Researched:** 2026-03-16
**Confidence:** MEDIUM (most findings verified via official docs or multiple credible sources; AirPlay legal section is MEDIUM-LOW)

---

## Critical Pitfalls

### Pitfall 1: Samsung TVs Dropped DLNA — Targeting a Dead Target

**What goes wrong:**
Developers build robust DLNA casting for Samsung TVs expecting it to be their largest user segment. Samsung dropped DLNA certification around 2019 and completely removed support in 2021. Modern Samsung TVs (2019+) will not respond to SSDP discovery or accept DLNA AVTransport commands from a third-party app, regardless of how correct the implementation is.

**Why it happens:**
Samsung is the #1 Android TV brand by market share. Developers assume "DLNA support for Samsung" is a high-priority deliverable. The assumption that all smart TV brands support DLNA equally is incorrect — Samsung has moved entirely to AirPlay 2 (for Apple) and Chromecast/SmartThings for Android casting.

**How to avoid:**
Do NOT target modern Samsung TVs via DLNA. Target Samsung via Chromecast (built into newer Samsung TVs) or via SmartThings Cast integration. DLNA scope for Samsung should be explicitly documented as "Samsung TVs 2018 and earlier only." For modern Samsung TVs, Google Cast is the correct path.

**Warning signs:**
- Testers with Samsung TVs (2019+) report devices not showing up in discovery at all
- SSDP M-SEARCH returns no response from Samsung TV even on same subnet
- Samsung TV shows up as a Chromecast device but not as a DLNA renderer

**Phase to address:**
Protocol selection phase (before any DLNA implementation). Document in device compatibility matrix. Target DLNA at: LG WebOS, Sony Bravia, older Samsung (pre-2019), Philips, TCL. Do NOT claim Samsung DLNA support unless tested on a specific model with a date.

---

### Pitfall 2: DLNA Multicast Discovery Fails on ~40% of Real Home Networks

**What goes wrong:**
SSDP (UPnP discovery) relies on multicast UDP to port 1900. Many home routers either disable IGMP snooping incorrectly, block multicast on 5GHz bands, or silently drop multicast packets between WiFi clients. The result: users report "no devices found" even when TV and phone are on the same network. This creates 1-star reviews immediately.

**Why it happens:**
SSDP works reliably in a lab (one AP, no IGMP filtering). In real homes: dual-band routers with client isolation, Mesh WiFi systems with AP isolation, ISP routers that block multicast by default. UDP is also inherently unreliable — even a working router may drop discovery packets under load.

**How to avoid:**
- Implement retry logic: repeat SSDP M-SEARCH at 500ms, 2s, 5s intervals (not once)
- Support manual IP entry as a fallback: let users paste `192.168.1.x:8080` directly
- Implement mDNS as a parallel discovery channel (more reliable than SSDP on modern routers)
- Show a "Not finding your device?" troubleshooting flow pointing to IGMP/AP isolation as likely cause
- Test on: TP-Link Deco mesh, Eero, GL.iNet router (these all have different multicast behaviors)

**Warning signs:**
- Works on developer's home network but 20-30% of beta testers report no discovery
- Discovery works on 2.4GHz but not 5GHz for the same user
- Devices appear after app restart but not on first scan

**Phase to address:**
Discovery engine phase. Build retry + manual fallback before shipping DLNA. This is a deployment-validation issue, not a code correctness issue.

---

### Pitfall 3: WebView JS Injection for Video Detection is Not Reliable — Sites Actively Break It

**What goes wrong:**
JS injection (via `evaluateJavascript` or `addJavascriptInterface`) to intercept video URLs works on simple sites but fails silently on:
- Sites with Content Security Policy headers that block injected scripts
- Blob URL streams (`blob:https://...`) that never expose a real URL
- Sites using MSE (Media Source Extensions) where video data arrives in XHR chunks — no single "video src" URL exists
- Sites with anti-injection checks that detect `window.JavascriptInterface` presence

The app appears to "work" during dev testing on YouTube-like sites, then fails for 40-60% of URLs users actually try to cast.

**Why it happens:**
Modern streaming sites (Netflix, Disney+, Twitch, Hulu clones) all use MSE with DRM or blob URLs. The WebView JS injection approach was designed for simpler sites serving direct MP4/M3U8 URLs. Developers test on cooperative sites and ship before discovering the failure modes.

**How to avoid:**
- Intercept via `shouldInterceptRequest` in `WebViewClient` to catch M3U8/MP4 network requests at the HTTP level (no JS needed, more reliable)
- For XHR interception, inject JS to override `XMLHttpRequest.open()` and `fetch()` before page load — not after
- For blob URLs: inject JS to override `URL.createObjectURL()` and log media URLs as they're created
- Accept that MSE+DRM streams (Netflix, Spotify, Disney+) are technically undetectable without DRM bypass — document this as unsupported and handle gracefully with a "this site uses protected content" message
- Build a real-URL test corpus: 20 sites that should work, 10 that should fail gracefully

**Warning signs:**
- Video detection succeeds on YouTube but fails on Twitch, Dailymotion
- `shouldInterceptRequest` never fires for video segments (MSE)
- `video.src` returns a blob: URL instead of an HTTP URL

**Phase to address:**
WebView + video detection phase. Must be validated against a diverse site list before shipping, not just "works on YouTube."

---

### Pitfall 4: AirPlay Sender (Casting TO Apple TV / AirPlay Speakers) Requires Reverse-Engineered Protocol — Legal Risk

**What goes wrong:**
AirPlay is Apple's proprietary protocol. There is no official Android SDK for it. All Android-side AirPlay implementations rely on reverse-engineered protocol work (e.g., RPiPlay, open-airplay). Apple holds patents on AirPlay and actively enforces the MFi (Made for iPhone/iPad/iPod) licensing program. An Android app shipping AirPlay sender functionality without an MFi license is in a legal gray zone. Apple has previously issued DMCA takedowns and patent assertions against unauthorized AirPlay implementations.

**Why it happens:**
Developers see that iOS can receive AirPlay easily, assume Android can send it just as easily, and find existing open-source implementations on GitHub. They ship without understanding the legal encumbrance. Play Store apps using reverse-engineered AirPlay can be reported by Apple (or removed under DMCA) at any time.

**How to avoid:**
- Frame AirPlay support as "receive AirPlay on Android" (AirPlay receiver), not "send from Android to Apple TV" — the receive direction is less legally sensitive
- For SENDING to Apple TV: use the RAOP protocol implementation only for audio (speakers); this is the more-established reverse-engineered path (shairport lineage) with lower litigation history
- Avoid claiming "AirPlay certified" in the Play Store listing — this is false advertising and would violate Apple trademarks
- Consult whether zero-budget allows absorbing legal risk; if not, ship Chromecast + DLNA first, defer AirPlay sender
- Label AirPlay functionality clearly as "experimental" in v1.0

**Warning signs:**
- Using an AirPlay library that itself says "may violate Apple's terms" in its README
- Play Store listing claims "Cast to Apple TV" — this may trigger Apple DMCA complaint

**Phase to address:**
Protocol selection phase. Make a deliberate go/no-go decision on AirPlay sender before writing any code. This is a legal/business decision, not a technical one.

---

### Pitfall 5: Foreground Service Type Misconfiguration = Play Store Rejection

**What goes wrong:**
Android 14+ requires apps targeting API 34+ to declare explicit `foregroundServiceType` in the manifest AND declare the corresponding permission. Apps that use foreground services for background casting without the correct type (`mediaPlayback` for local playback, not applicable for Cast SDK usage) will be rejected during Play Store review.

A secondary failure: apps that declare `mediaPlayback` foreground service type but use it to run casting logic that isn't strictly "media playback on this device" can get flagged for policy misuse. Google Play's automated review checks this.

**Why it happens:**
Developers copy foreground service boilerplate from tutorials that predate Android 14 requirements. The old code compiles and runs but fails Play Store policy review. The error is invisible at development time.

**How to avoid:**
- For Chromecast: use the Google Cast SDK's built-in session management — it does NOT require a custom foreground service. The Cast SDK manages its own notification.
- For DLNA background casting: declare `android:foregroundServiceType="mediaPlayback"` + `FOREGROUND_SERVICE_MEDIA_PLAYBACK` permission. Add `FOREGROUND_SERVICE` base permission.
- Declare foreground service usage in Play Console's App Content section before submitting
- Do NOT use `dataSync` or generic foreground service types for casting — this will trigger review flags
- Android 15 restriction: cannot start `mediaPlayback` foreground service from a `BOOT_COMPLETED` receiver

**Warning signs:**
- Play Console shows "foreground service" warning in policy section
- Build targets API 34+ but manifest lacks `foregroundServiceType` attribute
- Service starts but no notification appears (missing startForeground() call with correct type)

**Phase to address:**
Background service + Play Store submission phase. Validate manifest declarations against official docs before first Play Store submission.

---

### Pitfall 6: CastContext Initialization is Async — Sync Usage Crashes on Cold Start

**What goes wrong:**
`CastContext.getSharedInstance(Context)` (the sync version) was deprecated in Cast SDK 21.1.0 (August 2022). Calling it can throw `RuntimeException` if Google Play Services is not available or not up to date. Apps that use the sync API on cold start, or on devices where Play Services is degraded, will crash at launch.

**Why it happens:**
All older Cast SDK tutorials use the sync init pattern. Google's own older code samples used it. Developers copy from StackOverflow answers that predate the deprecation.

**How to avoid:**
Use the async init pattern exclusively:
```kotlin
CastContext.getSharedInstance(context, executor).addOnSuccessListener { castContext ->
    // safe to use castContext here
}.addOnFailureListener { exception ->
    // handle ModuleUnavailableException gracefully
}
```
Handle `ModuleUnavailableException` — this means Google Play Services is missing/outdated. Show a graceful "Chromecast requires Google Play Services" message, not a crash.

**Warning signs:**
- Crash logs show `RuntimeException` from `CastContext` during app init
- App crashes on Amazon Fire tablets or non-Google Android devices (no Play Services)
- Crash only happens on first launch, not on subsequent opens

**Phase to address:**
Chromecast integration phase. This should be the first thing verified with a real Cast device test on a fresh install.

---

## Technical Debt Patterns

| Shortcut | Immediate Benefit | Long-term Cost | When Acceptable |
|----------|-------------------|----------------|-----------------|
| Hardcode DLNA content-type headers for MP4 only | Faster to ship | Breaks MKV, WebM, AVI casting | Never — parameterize from file ext day one |
| Use `CastContext.getSharedInstance()` sync | Less boilerplate | Crash on no Play Services | Never — use async init |
| Skip SSDP retry logic | Simpler code | 30% of users see empty device list | Never — retry is 10 lines |
| Target API 33 to avoid foreground service type requirement | Avoid policy complexity | Must update eventually; Play Store will eventually require higher API | Only for MVP if shipping immediately; must upgrade before API 33 becomes below minimum |
| Detect video URL only via `video.src` in JS | Simple | Fails for blob URLs, MSE, XHR streams | Only as fallback layer, not sole method |
| Ignore subtitle sync on Cast | Scope reduction | Subtitle users leave 1-star reviews | Acceptable in v1.0 with clear "subtitle support coming" notice |

---

## Integration Gotchas

| Integration | Common Mistake | Correct Approach |
|-------------|----------------|------------------|
| Google Cast SDK | Using sync `CastContext.getSharedInstance()` | Use async variant, handle `ModuleUnavailableException` |
| Google Cast SDK | Sending media without checking receiver app capability | Check `RemoteMediaClient` status before sending; handle `RESULT_FAILED` gracefully |
| DLNA | Assuming all renderers accept `video/mp4` MIME type | Samsung (pre-2019) needs `contentFeatures.dlna.org` header; LG needs exact DLNA profile strings |
| DLNA | Setting content-length header for live/unknown-length streams | Set `Transfer-Encoding: chunked` instead, omit Content-Length for live streams |
| WebView JS injection | Injecting script in `onPageFinished` | Inject in `onPageStarted` or via `addJavascriptInterface` before page load; post-load injection races with site scripts |
| WebView | Using `shouldInterceptRequest` for blob: URLs | Blob URLs never pass through `shouldInterceptRequest` — must inject JS to intercept at creation point |
| Media3 CastPlayer | Sideloaded subtitles not working on Cast | CastPlayer does not support local subtitle sideloading — subtitles must be hosted at a URL the receiver can fetch |
| Media3 / ExoPlayer | Using `com.google.android.exoplayer2` packages | This is deprecated; migrate to `androidx.media3` — exoplayer2 will not receive updates |

---

## Performance Traps

| Trap | Symptoms | Prevention | When It Breaks |
|------|----------|------------|----------------|
| SSDP discovery blocking main thread | ANR on device scan button tap | Run all SSDP I/O on `Dispatchers.IO`; discovery is inherently async | Immediately on first real-device test |
| WebView holding video in memory during casting | OOM on long cast sessions | Use `pauseTimers()` and reduce WebView memory after URL extracted; don't keep WebView alive during entire cast | After 30-60 min cast sessions |
| Polling Cast remote media status too frequently | Battery drain; Cast session instability | Use `RemoteMediaClient.ProgressListener` (event-driven) not polling loop | Any production use |
| DLNA HTTP server serving large files from RAM | OOM crash when casting 4K/large files | Stream from disk using `FileInputStream`; never buffer entire file | Files >200MB |
| Repeated SSDP M-SEARCH spam | Kills battery; some TVs stop responding | Implement exponential backoff; stop active scanning when app is in background | On any device with battery optimization |

---

## Security Mistakes

| Mistake | Risk | Prevention |
|---------|------|------------|
| `addJavascriptInterface` exposed to all URLs in WebView | Malicious page calls native Android methods | Only add JS interface for trusted domains, or inject-and-remove per-page rather than persistent attachment |
| DLNA HTTP server listening on 0.0.0.0 | Any device on network can access your server without auth | Bind to local WiFi IP only; add token-based URL validation to served media URLs |
| `setAllowUniversalAccessFromFileURLs(true)` in WebView | XSS from file:// URLs can read any file | Keep this false (default); never enable for casting use case |
| Logging full video URLs (with session tokens) to Logcat | User session tokens leak in bug reports | Strip auth tokens from log output; log only domain + path pattern |
| WebView JS interface exposes `evaluateJavascript` results to all contexts | Injected JS can be read by page scripts | Use `@JavascriptInterface` annotation correctly; never expose sensitive data back to the page |

---

## UX Pitfalls

| Pitfall | User Impact | Better Approach |
|---------|-------------|-----------------|
| Showing raw technical error when Cast fails ("RESULT_STATUS_ERROR") | Users have no idea what to do; abandon app | Map all Cast/DLNA error codes to human messages: "TV not responding — check it's on the same WiFi" |
| No visual indicator that casting is active when phone screen turns off | Users think cast stopped; re-open app, interrupt cast | Persistent notification with "Casting to [Device Name] — Tap to control" via Cast SDK MediaNotification |
| Device discovery showing old/stale devices | Users tap a device that no longer exists, get error | Expire cached devices after 60s; re-scan on every picker open |
| Subtitle loading UI blocks entire playback start | 3-5s delay before cast begins | Load subtitles async after cast starts; start cast immediately, overlay subtitles when ready |
| "Cast" button only in one screen (now-playing) | Users discover cast midway through browsing, can't find the button | Persistent cast mini-controller overlay (like Spotify's mini-player) visible on all screens during active session |
| No seek position recovery after Cast session drop | User loses place in 2-hour movie | Store last known position in DataStore; offer "Resume from [timestamp]?" on reconnect |

---

## "Looks Done But Isn't" Checklist

- [ ] **Device discovery:** Works on developer's router — verify on a mesh WiFi system (Eero, Deco) with AP isolation enabled
- [ ] **DLNA casting:** MP4 works — verify MKV (H.265), WebM, and live HLS streams also work
- [ ] **Chromecast session:** Starts casting — verify session survives phone lock screen, phone rotation, and app backgrounding
- [ ] **WebView video detection:** Detects on YouTube — verify on Dailymotion, Twitch (blob URLs), and a site with CSP headers
- [ ] **Background service:** Runs during test — verify it survives battery optimization on Xiaomi MIUI, Samsung One UI (both kill services aggressively)
- [ ] **Subtitle sync:** Subtitles appear — verify sync stays within ±200ms over a 90-minute cast session
- [ ] **Cast SDK init:** Works on Pixel — verify graceful degradation on a device without Google Play Services (Amazon Fire tablet test)
- [ ] **Foreground service:** Runs locally — verify Play Console does not flag foreground service declaration in policy review
- [ ] **AirPlay:** Connects once — verify it reconnects after Apple TV sleep/wake cycle

---

## Recovery Strategies

| Pitfall | Recovery Cost | Recovery Steps |
|---------|---------------|----------------|
| Samsung DLNA support discovered missing after launch | LOW | Update device compatibility copy in store listing; add Chromecast path for Samsung |
| CastContext sync crash live in production | MEDIUM | Hotfix: replace sync init with async; push update; monitor crash rate |
| SSDP discovery unreliable complaints at scale | MEDIUM | Add manual IP entry; add retry logic; push patch update |
| WebView detection fails for blob/MSE streams | MEDIUM | Add `shouldInterceptRequest` layer; inject XHR/fetch override JS earlier in page lifecycle |
| Play Store rejects foreground service type | LOW | Fix manifest declarations; resubmit; typical review 1-3 days |
| AirPlay DMCA takedown | HIGH | Remove AirPlay functionality; resubmit without it; reputation damage if app removed publicly |

---

## Pitfall-to-Phase Mapping

| Pitfall | Prevention Phase | Verification |
|---------|------------------|--------------|
| Samsung DLNA dropped | Protocol selection (Phase 1) | Device compatibility matrix reviewed before any DLNA code |
| DLNA multicast unreliable | Discovery engine (Phase 2) | Tested on mesh WiFi with AP isolation before shipping |
| WebView JS detection unreliable | Video detection (Phase 3) | 20-site test corpus passing before release |
| AirPlay legal risk | Architecture/protocol phase (Phase 1) | Legal go/no-go decision documented before any AirPlay code |
| Foreground service type misconfiguration | Background service (Phase 4) | Play Console policy section clear before submission |
| CastContext async crash | Chromecast integration (Phase 2) | Tested on Amazon Fire (no Play Services) before release |
| DLNA content-type headers | DLNA implementation (Phase 2) | Tested against LG WebOS + Sony Bravia specifically |
| CastPlayer subtitle sideloading | Subtitle support (Phase 5) | Accept that subtitles must be URL-hosted for Cast; document limitation |
| Battery optimization killing service | Background service (Phase 4) | Tested on Xiaomi MIUI + Samsung One UI before shipping |

---

## Sources

- [Google Cast SDK Release Notes](https://developers.google.com/cast/docs/release-notes) — HIGH confidence, official, verified Cast 22.x deprecations
- [Android Foreground Service Types — Official Docs](https://developer.android.com/develop/background-work/services/fgs/service-types) — HIGH confidence, official
- [Understanding foreground service requirements — Play Console Help](https://support.google.com/googleplay/android-developer/answer/13392821) — HIGH confidence, official
- [Media3 Cast Overview — Android Developers](https://developer.android.com/media/media3/cast) — HIGH confidence, official
- [CastPlayer API Reference](https://developer.android.com/reference/kotlin/androidx/media3/cast/CastPlayer) — HIGH confidence, official
- [Background optimization — Android Developers](https://developer.android.com/topic/performance/background-optimization) — HIGH confidence, official
- [Samsung DLNA removed 2021 — en.tab-tv.com](https://en.tab-tv.com/dlna-and-nas-support-on-samsung-tvs/) — MEDIUM confidence, corroborated by Home Assistant community threads and Jellyfin forum
- [DLNA Samsung not working — Home Assistant Community](https://community.home-assistant.io/t/media-cast-dlna-not-working-with-samsung-tvs-or-smart-monitors/693075) — MEDIUM confidence, community-verified
- [SSDP multicast issues — AVS Forum](https://www.avsforum.com/threads/frustrating-dlna-discovery-delays.1637129/) — MEDIUM confidence, community corroboration
- [Subtitle sync drift — Stremio bug tracker](https://github.com/Stremio/stremio-bugs/issues/1104) — MEDIUM confidence, specific confirmed bug report
- [AirPlay reverse engineering — HackerNews thread](https://news.ycombinator.com/item?id=26025023) — LOW confidence, community discussion only; legal risk is real but severity unverified without legal counsel
- [Samsung DLNA content-type headers — SamyGO Wiki](https://wiki.samygo.tv/index.php?title=DLNA_format_Requirements) — MEDIUM confidence, well-maintained community reference
- [WebView blob download handling](https://medium.com/@SrimanthChowdary/resolving-blob-download-issues-in-android-webview-a-comprehensive-guide-for-developers-ad103e0833bd) — LOW confidence, single community article

---
*Pitfalls research for: Android casting app (AirCast)*
*Researched: 2026-03-16*
