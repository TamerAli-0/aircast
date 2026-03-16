# Feature Research

**Domain:** Android casting app (web video detection + local/network media + IPTV)
**Researched:** 2026-03-16
**Confidence:** MEDIUM — competitor feature sets verified via official sites, Play Store listings, and changelogs. User pain points from aggregated reviews. Audio capture mechanics confirmed via Android developer docs.

---

## Feature Landscape

### Table Stakes (Users Expect These)

Features users assume exist. Missing these = product feels incomplete.

| Feature | Why Expected | Complexity | Notes |
|---------|--------------|------------|-------|
| Multi-device casting (Chromecast, DLNA, Roku, Fire TV, Apple TV) | Every competitor supports all major protocols. Users own mixed-device households. | MEDIUM | Cast SDK + UPnP/DLNA stack. BubbleUPnP and LocalCast both cover 200+ devices. |
| In-browser video detection | Core promise of the app category. Web Video Caster built its 50M user base on this. | MEDIUM | WebView + JS injection to intercept network requests / media element src. HTML5 video detection + XHR interception are the two patterns. |
| Subtitle loading from file (SRT, ASS, SSA) | Most users have local subtitle files and expect drag-and-drop or file-picker load. | LOW | File picker → subtitle renderer on Cast receiver. LocalCast auto-detects adjacent SRT files. |
| OpenSubtitles search integration | Web Video Caster has this; LocalCast has it. Users expect it as baseline. | LOW | OpenSubtitles REST API. Web Video Caster added "download subtitles from video choices screen" in v2.52. |
| Subtitle timing offset (sync) adjustment | Subtitles are frequently out of sync. Web Video Caster v2.46 fixed subtitle timing bugs. Users notice immediately when it's missing. | LOW | +/- offset in ms applied before sending to receiver or rendered client-side. |
| Video history (recently played) | Users return to half-watched content. Web Video Caster lists history as a premium feature. | LOW | Room DB with URL, title, thumbnail, timestamp, progress offset. |
| Bookmarks / favorites | Users save sites and videos they return to. Web Video Caster v2.48 added bookmark enhancements. | LOW | Room DB. |
| Local media casting (storage, SMB/NAS, cloud drives) | Users expect to cast files from their phone and NAS. BubbleUPnP, LocalCast, AllCast all support this. | MEDIUM | SMB client, SAF, Google Drive/Dropbox/OneDrive APIs. |
| Queue / playlist management | Users queue up episodes or tracks. Web Video Caster internal player added playlist/next/previous in v5.9.2. BubbleUPnP has editable playlists. | MEDIUM | Ordered list with add/remove/reorder. |
| Volume and seek controls in notification | Users expect to control playback without unlocking phone. Android MediaSession / Cast SDK handles this. | LOW | MediaSession + Cast remote media client. Auto-handled by Cast SDK. |
| Background casting persistence | Cast session should survive app switching. Cast SDK handles reconnect on session resume. | LOW | Cast SDK manages session lifecycle. App just needs to not call `endSession()` on backgrounding. |
| M3U / IPTV playlist import | LocalCast has IPTV+EPG, Web Video Caster supports M3U8/W3U/RSS, improved header support in v2.48. Users with cord-cut setups expect this. | MEDIUM | M3U parser + channel browser UI + HLS player. |
| Format support (MKV, MP4, AVI, WebM, MOV) | Users cast files in various formats. Web Video Caster added MKV/FLV/AVI/WebM/OGG in v2.52. | MEDIUM | Hardware decoder path for supported codecs; transcoding fallback (BubbleUPnP Server pattern) for unsupported. |
| Progress resume (continue watching) | Users stop mid-video and expect to resume. Web Video Caster added resume playback in v2.45. | LOW | Store progress position per video URL in Room. |
| Device discovery and selection UI | Obvious requirement — users must select their TV. | LOW | Cast SDK device discovery + DLNA SSDP. |
| No audio gap between reconnect | Users notice if casting drops mid-session and doesn't recover. Cast SDK handles reconnect automatically. | LOW | Trust Cast SDK; handle `RECONNECTING` state in UI. |

---

### Differentiators (Competitive Advantage)

Features that set the product apart. Not required, but valued.

| Feature | Value Proposition | Complexity | Notes |
|---------|-------------------|------------|-------|
| JS injection video detection (deep) | Web Video Caster uses JS injection but it breaks on sites with Cloudflare/bot detection (v2.46 changelog explicitly fixes this). AirCast can go deeper: intercept XHR, fetch, blob URL unwrapping, MediaSource API sniffing. This catches videos that Web Video Caster misses. | HIGH | WebView with `WebViewClient.shouldInterceptRequest()` + JS bridge + native network interceptor. Blob URL requires additional JS to convert to Blob then base64 or redirect via proxy. |
| Real-time subtitle sync adjustment with visual feedback | Competitors allow offset but it's buried in menus. A visible +/- slider that updates in real-time while casting (user sees immediate change on TV) is a UX win competitors haven't polished. | MEDIUM | Adjust subtitle track timing offset → re-render or re-send subtitle segment. On Cast: burn subtitles into video stream OR use receiver WebApp with adjustable offset. |
| Subtitle style editor (font, size, color, background, position) | Web Video Caster added separate subtitle styles for casting vs in-app in v5.12.4. But style editing UX is minimal. A visual editor with live TV preview is a differentiator. | MEDIUM | Custom Cast receiver WebApp renders subtitles as overlay with CSS-controllable style. Push style config JSON to receiver. |
| External subtitle file formats: VobSub (.sub/.idx), PGS, TTML | Most apps support SRT/ASS. VobSub/PGS are common with MKV rips. Supporting these wins power users. | HIGH | Requires software subtitle rendering (convert to timed text or render frames). |
| Next episode auto-detection | No competitor does this well. Web Video Caster detects videos on page but doesn't auto-advance. AirCast can detect "next episode" link on the same page via DOM parsing and auto-cast when current video ends. | HIGH | At video end: re-run JS DOM scrape looking for "next episode" link patterns (common streaming site patterns: `a[href*="episode"]`, Netflix-style DOM, etc.). Confirm with user or auto-play based on setting. |
| Smart watch history with per-site grouping and real URL storage | Web Video Caster history stores video entries. AirCast can store the actual page URL + video URL + thumbnail + progress + season/episode metadata, grouped by site domain. Users can return to the exact page, not just replay the raw video URL (which may have expired). | MEDIUM | Room DB with page URL, video URL, title, thumbnail, domain, progress, timestamp. Group by domain in UI. Expire check on re-open. |
| M3U/IPTV with EPG guide, favorites, and channel search | LocalCast has M3U+EPG. TiviMate (Android TV only) is the gold standard but phone-only users are underserved. A polished phone IPTV experience with EPG, channel search, and favorites is a gap. | HIGH | M3U parser + XMLTV EPG parser + channel grid UI + search. Xtream Codes API support as bonus. |
| Gesture-based remote control | Most casting apps have button-based controls. A gesture remote (swipe right/left = seek ±10s, swipe up/down = volume, double-tap = play/pause, long-press = skip intro) maps naturally to phone usage patterns. | MEDIUM | GestureDetector on fullscreen remote surface. Map gestures to Cast RemoteMediaClient commands. |
| Sleep timer with fade-out | BubbleUPnP has sleep timer for music. Video casting apps don't. Users watching in bed want auto-stop after N minutes, ideally with volume fade. | LOW | CountDownTimer → `remoteMediaClient.pause()` or `endSession()`. Fade: decrease volume via Cast API at T-30s. |
| Audio capture casting (Spotify, Apple Music, YouTube Music → TV) | BubbleUPnP uses Android 10+ `AudioPlaybackCapture` API to capture audio from Spotify, Apple Music, Amazon Music, etc. and stream to DLNA/Chromecast. This is a unique high-value feature — users want Spotify on their hi-fi system. Note: apps can opt out via `allowAudioPlaybackCapture=false`. Spotify does NOT opt out. Apple Music does NOT opt out on Android 10+. | HIGH | `AudioPlaybackCaptureConfiguration` → `AudioRecord` → encode to PCM/FLAC/Opus → stream via UPnP renderer or Cast audio track. Requires `FOREGROUND_SERVICE_MEDIA_PROJECTION`. |
| PiP browser (watch on phone while browsing in background) | Video & TV Cast mentions PiP. Web Video Caster doesn't prominently feature it for the phone player. Users browsing for the next episode while current one plays benefit from this. | LOW | Android `PictureInPictureParams` + `enterPictureInPictureMode()`. Standard Android API since 8.0. |
| Device auto-reconnect with session restore | Cast SDK handles reconnect but apps often don't restore playback position after WiFi blip. AirCast can detect session loss, reconnect, and seek to last known position. | MEDIUM | Store last position in SharedPreferences every 5s → on reconnect, seek to stored position. |
| Glassmorphism premium UI / relaxation-focused UX | No casting app prioritizes visual comfort. Dark glassmorphism with calm transitions, reduced motion option, and a "Now Playing" ambient screen (show album art or video thumbnail fullscreen on phone while casting) is unique. | MEDIUM | Jetpack Compose + blur API (RenderEffect on API 31+) + custom design system. |
| Spotify Connect receiver mode (cast to AirCast-enabled device) | Different from audio capture — this makes Android device running AirCast act as a Spotify Connect target. Niche but appealing for multi-room audio. | HIGH | Spotify Partner API (requires approval) or libspotify shim. HIGH risk: Spotify restricts this. Flag as speculative. MEDIUM confidence. |

---

### Anti-Features (Commonly Requested, Often Problematic)

| Feature | Why Requested | Why Problematic | Alternative |
|---------|---------------|-----------------|-------------|
| Screen mirroring | Users conflate casting and mirroring. Requests come in constantly. | Completely different technical stack (Miracast/WFD or screen capture API). Increases scope by 2x. Misleads users — mirroring is high-latency and unsuitable for video. | Explicitly exclude from description. "Video casting" not "screen mirroring". |
| Built-in video downloader | Users want to save videos they cast. | Legal/DMCA risk. DRM-protected content can't be downloaded anyway. Causes app store rejections. | Provide "copy video URL" action. Let users choose their own downloader. |
| Social / watch-party with friends | Seems premium. | Requires backend infrastructure, user accounts, real-time sync, latency management. Out of scope for v1 through v2. | Single-user polish first. |
| User accounts / cloud sync | Users want bookmarks synced across devices. | Backend server, auth, privacy policy, GDPR surface. Adds server costs and maintenance. | Local-first with optional export/import. Consider offering in v2 after validating the app. |
| Support for DRM-protected streams (Netflix, Disney+) | Most-requested single feature on Web Video Caster reviews. | Widevine DRM requires EME which Cast's web receiver supports but getting a content decryption key requires licensing agreements with studios. Not possible without a deal. | Document this limitation clearly in onboarding. Don't let users discover it through frustration. |
| YouTube casting via built-in browser | Users want to cast YouTube videos. | YouTube aggressively blocks third-party casting. They break Web Video Caster frequently (v2.52 changelog specifically mentions "YT video detection fix"). Ongoing maintenance burden with no permanent solution. | Explicitly tell users to use official YouTube app cast button. Focus on non-YouTube sites where AirCast is irreplaceable. |
| Real-time transcoding on-device | Unsupported formats need transcoding. | CPU/battery intensive. Modern Android handles most codecs natively. Transcoding on phone is 2-8x real-time — unacceptable latency for live content. | Use hardware decoder; for unsupported formats, offer BubbleUPnP Server integration (handles transcoding server-side). |

---

## Feature Dependencies

```
[In-browser video detection]
    └──requires──> [WebView with JS bridge]
                       └──enables──> [Next episode auto-detection]
                       └──enables──> [Smart history with page URL]

[M3U/IPTV import]
    └──requires──> [M3U parser]
                       └──enables──> [EPG guide]
                       └──enables──> [Channel favorites / search]

[Queue management]
    └──requires──> [Video detection / local media browsing]
                       └──enables──> [Auto-play next from queue]

[Subtitle loading from file]
    └──requires──> [Custom Cast receiver WebApp]
                       └──enables──> [Subtitle style editor]
                       └──enables──> [Real-time sync adjustment]

[Audio capture casting]
    └──requires──> [Android 10+ AudioPlaybackCapture API]
                       └──requires──> [Foreground service with MediaProjection]
                       └──enables──> [Spotify/Apple Music → DLNA/Chromecast]

[Progress resume]
    └──requires──> [Video history DB]

[Device auto-reconnect with position restore]
    └──requires──> [Progress tracking (every 5s)]
                       └──requires──> [Video history DB]

[Gesture remote]
    └──requires──> [Active Cast session]
    └──enhances──> [PiP browser] (gesture remote + PiP = watch + browse simultaneously)

[Sleep timer]
    └──requires──> [Active Cast session]

[Glassmorphism ambient Now Playing screen]
    └──requires──> [Active Cast session]
    └──enhances──> [Sleep timer] (ambient screen + sleep timer = bedtime experience)
```

### Dependency Notes

- **Custom Cast receiver WebApp is a load-bearing dependency**: subtitle rendering, style editing, and real-time sync all require deploying a custom receiver. Without it, subtitles are sent to the default Cast receiver which has no style control. Build this in Phase 1.
- **Video history DB unlocks 3 features**: history UI, progress resume, and device reconnect with position restore. Build Room schema early even if UI comes later.
- **Queue management and next episode detection share a data model**: both produce an ordered list of video URLs with metadata. Design the queue data model to serve both use cases.
- **Audio capture conflicts with screen mirroring**: if we ever add screen mirroring (anti-feature above), it would conflict with AudioPlaybackCapture because both use MediaProjection. Reinforces the anti-feature decision.

---

## MVP Definition

### Launch With (v1)

Minimum viable product — what's needed to displace Web Video Caster as primary casting app.

- [ ] Multi-device casting: Chromecast + DLNA (covers 95% of users) — without this there is no app
- [ ] In-browser video detection with JS injection (web video + XHR interception) — the core differentiator over LocalCast/BubbleUPnP which are local-media focused
- [ ] Custom Cast receiver WebApp — enables subtitle rendering and future style control; without this v1 subtitles are degraded
- [ ] Subtitle load from file (SRT/ASS) + OpenSubtitles search — table stakes, users won't switch without it
- [ ] Subtitle timing offset (real-time slider) — small feature, huge user satisfaction impact
- [ ] Video history with page URL and progress tracking — enables resume; users notice immediately if missing
- [ ] Queue management (add/remove/reorder) — Web Video Caster's internal player has basic playlist; AirCast should match and exceed
- [ ] Gesture remote (swipe seek, swipe volume, tap play/pause) — immediately differentiates UX from button-heavy competitors
- [ ] Glassmorphism dark UI with ambient Now Playing screen — brand identity from day one; can't retrofit premium feel later
- [ ] Local media casting (device storage) — required for "complete" feeling; SMB/NAS can be v1.x

### Add After Validation (v1.x)

Features to add once core is working.

- [ ] M3U/IPTV playlist import with channel browser — high-demand feature; adds cord-cutting segment; add when core casting is stable
- [ ] EPG guide for IPTV — requires M3U first; XMLTV parser is moderate complexity
- [ ] Sleep timer with fade — low complexity; adds bedtime UX dimension; add when ambient screen is in
- [ ] PiP browser — standard Android API; add alongside sleep timer for the "comfort watching" phase
- [ ] Next episode auto-detection — requires thorough testing per streaming site; add after JS detection is robust
- [ ] SMB/NAS browsing — extends local media; moderate complexity; add after device storage is stable
- [ ] Progress resume across sessions — requires history DB (already in v1) + seek on reconnect logic
- [ ] Device auto-reconnect with position restore — depends on progress tracking being solid

### Future Consideration (v2+)

Features to defer until product-market fit is established.

- [ ] Audio capture casting (Spotify/Apple Music) — HIGH complexity, needs extensive testing per app. `allowAudioPlaybackCapture` behavior varies. Worth the investment but not for v1.
- [ ] Subtitle style visual editor — needs custom receiver in production first; design work is significant
- [ ] VobSub/PGS subtitle support — power-user feature; defer until SRT/ASS is battle-tested
- [ ] Cloud drive browsing (Google Drive, Dropbox, OneDrive) — requires OAuth + API integration per provider; v2 feature
- [ ] Spotify Connect receiver mode — requires Spotify partnership or hacky approaches; HIGH risk; research only in v2

---

## Feature Prioritization Matrix

| Feature | User Value | Implementation Cost | Priority |
|---------|------------|---------------------|----------|
| Multi-device casting (CC + DLNA) | HIGH | MEDIUM | P1 |
| JS injection video detection | HIGH | MEDIUM | P1 |
| Custom Cast receiver WebApp | HIGH (enabler) | MEDIUM | P1 |
| Subtitle from file + OpenSubtitles | HIGH | LOW | P1 |
| Subtitle sync offset (real-time) | HIGH | LOW | P1 |
| Video history + progress tracking | HIGH | LOW | P1 |
| Queue management | HIGH | MEDIUM | P1 |
| Gesture remote | HIGH | MEDIUM | P1 |
| Glassmorphism UI + ambient Now Playing | HIGH (brand) | MEDIUM | P1 |
| M3U/IPTV import + channel browser | HIGH | MEDIUM | P2 |
| Sleep timer with fade | MEDIUM | LOW | P2 |
| PiP browser | MEDIUM | LOW | P2 |
| Next episode auto-detection | HIGH | HIGH | P2 |
| EPG guide | MEDIUM | HIGH | P2 |
| Device auto-reconnect + position restore | MEDIUM | MEDIUM | P2 |
| Progress resume across sessions | HIGH | LOW | P2 |
| Audio capture casting (Spotify/AM) | HIGH (niche) | HIGH | P3 |
| Subtitle style visual editor | MEDIUM | MEDIUM | P3 |
| VobSub/PGS subtitle support | LOW | HIGH | P3 |
| Cloud drive browsing | MEDIUM | HIGH | P3 |
| Spotify Connect receiver | LOW | HIGH | P3 |

**Priority key:**
- P1: Must have for launch
- P2: Should have, add when possible
- P3: Nice to have, future consideration

---

## Competitor Feature Analysis

| Feature | Web Video Caster | BubbleUPnP | LocalCast | AllCast | AirCast (planned) |
|---------|-----------------|------------|-----------|---------|-------------------|
| Web browser video detection | YES (core feature, JS-based) | NO (local/network only) | YES (built-in browser) | NO | YES + deeper JS injection |
| DLNA support | YES | YES (best in class) | YES | YES | YES |
| Chromecast support | YES | YES | YES | YES | YES |
| Subtitle from file | YES (SRT, ASS) | YES | YES (SRT, ASS, SSA) | YES (SRT) | YES (SRT, ASS, SSA + VobSub in v2) |
| OpenSubtitles integration | YES (v2.52) | NO | YES | NO | YES |
| Subtitle timing sync | YES | NO | YES | NO | YES (real-time slider) |
| Subtitle style editor | BASIC | NO | BASIC | NO | FULL visual editor (v2) |
| Queue / playlist | BASIC (v5.9.2) | YES (editable) | YES | NO | YES (full drag/reorder) |
| Video history | YES (premium) | NO | YES | NO | YES (with page URL + thumbnail) |
| Bookmarks | YES (premium) | YES | YES | NO | YES |
| Progress resume | YES (v2.45) | NO | NO | NO | YES |
| M3U/IPTV support | YES (M3U8, W3U) | NO | YES + EPG | NO | YES + EPG |
| Gesture remote | NO | NO | BASIC | NO | YES (swipe seek/volume/tap) |
| Sleep timer | NO (video) | YES (audio) | NO | NO | YES (with fade) |
| PiP | NO | NO | NO | NO | YES |
| Audio capture (Spotify etc.) | NO | YES (Android 10+) | NO | NO | YES (v2+) |
| Device auto-reconnect | BASIC | NO | NO | NO | YES (with position restore) |
| Next episode auto-detect | NO | NO | NO | NO | YES (v1.x) |
| Glassmorphism / premium UI | NO | NO | NO | NO | YES (core identity) |
| Ambient Now Playing screen | NO | NO | NO | NO | YES |

---

## Sources

- Web Video Caster official site: https://www.webvideocaster.com/
- Web Video Caster version history (APK4Fun): https://www.apk4fun.com/history/114159/
- Web Video Caster changelog via soft112: https://web-video-cast-browser-to-tv-ios.soft112.com/ (version 2.45–2.52 changelogs)
- BubbleUPnP official site: https://bubblesoftapps.com/bubbleupnp/
- LocalCast official site: https://www.localcast.app/
- AllCast presskit: https://www.allcast.io/presskit/index.html
- Android AudioPlaybackCapture API (official): https://developer.android.com/media/platform/av-capture
- Google Cast SDK docs: https://developers.google.com/cast/docs/android_sender/integrate
- Google Cast Intelligent Device Suggestions API (Oct 2025): https://developers.google.com/cast
- Apple TV app Google Cast support (Dec 2025): https://9to5google.com/2025/12/15/apple-tv-google-cast/
- LocalCast cast-to-tv features: https://www.localcast.app/cast-to-tv-app
- Netflix casting removal (Nov 2025): https://www.androidcentral.com/streaming-tv/chromecast/netflix-starts-pulling-back-chromecast-support
- MakeTechEasier DLNA apps survey: https://www.maketecheasier.com/dlna-streaming-apps-android/
- OpenSubtitles blog on Web Video Caster: https://blog.opensubtitles.com/opensubtitles/web-video-caster-is-the-worlds-best-mobile-browserfor-casting-and-streaming

---
*Feature research for: Android casting app (AirCast)*
*Researched: 2026-03-16*
