# AirCast

## What This Is

A premium Android casting app that lets users cast any video, audio, or IPTV stream from their phone to any TV or speaker. Features a built-in browser with intelligent video detection, M3U/IPTV playlist support, Spotify integration, video queue, subtitle casting, and gesture-based remote control. Dark glassmorphism UI with multiple theme variants. Published on Google Play Store with Google Sign-In and subscription model.

## Core Value

User finds any video or audio on the internet and casts it to their TV in under 3 taps — with the smoothest, most premium-feeling casting experience on Android.

## Requirements

### Validated

(None yet — ship to validate)

### Active

- [ ] Built-in WebView browser with smart video/audio URL detection (JS injection, not just HTTP intercept)
- [ ] Cast to DLNA/UPnP devices (Samsung, LG, Sony, Xiaomi, most smart TVs)
- [ ] Cast to Chromecast / Google Cast (Chromecast, Android TV, Google TV)
- [ ] Cast to AirPlay devices (Apple TV, AirPlay-enabled TVs/speakers)
- [ ] Auto device discovery — scan, remember devices, instant reconnect
- [ ] M3U/IPTV playlist support — load local/remote M3U files, browse channels, cast
- [ ] Video queue — queue multiple videos to play back-to-back on TV
- [ ] External subtitle support — load SRT/VTT/ASS files, cast with video stream
- [ ] Auto subtitle detection from web pages
- [ ] Gesture remote — swipe phone screen to control volume/seek/brightness on TV
- [ ] Cast history + resume — remember where user stopped, resume on any device
- [ ] Background casting — keep casting when phone screen is off or app is closed
- [ ] Spotify integration — connect Spotify account, cast music to TV/speakers
- [ ] Apple Music integration — cast Apple Music to TV/speakers
- [ ] Cast local files from phone storage (video + audio)
- [ ] Google Sign-In for account/preferences sync
- [ ] Subscription system (tiers TBD)
- [ ] Dark glassmorphism UI with 4 switchable theme variants (Cyan, Violet, Amber, Mint)
- [ ] Premium feel — every button works, intuitive flow, no dead UI elements
- [ ] Sleep timer — auto-stop casting after user-set duration
- [ ] Picture-in-Picture browser — browse while casting
- [ ] Bookmarks for frequently visited sites
- [ ] Play Store compliant — no bundled piracy sources, user provides their own URLs

### Out of Scope

- Screen mirroring / Miracast — different tech, different app
- Built-in piracy sources — Play Store policy violation
- DRM bypass — illegal and would get app removed
- iOS version — Android first, iOS later when revenue allows
- Transcoding/encoding on device — TV plays the stream directly

## Context

- Developer has experience with OmniStream (streaming app with casting) and FlipDroid (hardware tool app)
- OmniStream's WebView JS injection technique for video URL detection can be reused
- Build config: Kotlin, AGP 8.7.3, KSP, Hilt (same stack as FlipDroid/OmniStream)
- Target: Google Play Store publication
- Monetization: Google Sign-In + subscriptions (pricing TBD)
- Competitor: Web Video Caster (50M+ downloads, outdated UI, missing features — queue, M3U, subtitles, gesture remote)
- Differentiators: JS injection video detection (catches what WVC misses), M3U/IPTV, queue, gesture remote, premium dark UI, Spotify casting, background persistence

## Constraints

- **Platform**: Android only (Kotlin native) — iOS deferred
- **Play Store**: Must comply with Google Play policies — no piracy, no DRM bypass
- **Spotify**: Needs Spotify Developer API approval — may limit initial Spotify features
- **Casting protocols**: DLNA/Chromecast well-supported in Android SDK. AirPlay needs third-party library.
- **Hardware**: Must work on devices with 4GB+ RAM, Android 8.0+
- **Budget**: Zero budget — open-source libraries only, no paid SDKs

## Key Decisions

| Decision | Rationale | Outcome |
|----------|-----------|---------|
| Kotlin native over Flutter | Better casting API access, developer knows the stack, iOS deferred | — Pending |
| WebView JS injection over HTTP intercept | Catches dynamically loaded videos that HTTP intercept misses | — Pending |
| Dark glassmorphism UI | Premium feel, stands out from competitor's dated UIs | — Pending |
| 4 theme variants | User choice, can A/B test which becomes default | — Pending |
| No bundled sources | Play Store compliance, user provides URLs | — Pending |

---
*Last updated: 2026-03-16 after initialization*
