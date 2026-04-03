# Feature Landscape

**Domain:** Android casting + downloading + browsing super-app
**Researched:** 2026-04-03
**Competitors analyzed:** Web Video Caster (50M+), LocalCast (50M+), BubbleUPnP, 1DM (66M+), Seal, Stremio, Plex

## Table Stakes

Features users expect. Missing = product feels incomplete or users leave 1-star reviews.

### Browser

| Feature | Why Expected | Complexity | Notes |
|---------|--------------|------------|-------|
| Ad blocker with toggle | Every competing browser has one; users cite it as #1 reason to use in-app browser over Chrome | Low | AirCast already has 92K StevenBlack list. Ship as global toggle (on/off). Per-site controls are a differentiator, not table stakes. |
| Tabs (multiple) | 1DM, WVC, every browser has tabs. Single-tab browsing is a dealbreaker. | Med | Even 3-5 tabs is fine. Not a full browser. |
| Bookmarks + History | WVC premium gates bookmarks; 1DM includes both free. Users need to return to video sites. | Low | Already built. Ensure history is searchable. |
| Incognito / private mode | 1DM has it. Users expect it for "adult content" streaming — the unspoken use case of casting apps. | Low | Clear data on exit, no history written. |
| Video detection overlay | WVC's core UX: banner appears when video detected on page. Tap to cast or download. | Med | AirCast's key interaction. Must be non-intrusive but unmissable. |
| Desktop mode toggle | Many video sites serve different content to mobile vs desktop user agents. Users expect the toggle. | Low | Single toggle in toolbar or page menu. |

### Casting

| Feature | Why Expected | Complexity | Notes |
|---------|--------------|------------|-------|
| Auto device discovery (SSDP + mDNS) | Every casting app does this. Manual-only = broken app. | Med | Already built (NSD + SSDP). Must be fast — users expect devices within 2-3 seconds. |
| Chromecast + DLNA support | The two dominant protocols. Supporting only one loses half the market. | High | Already built. |
| Transport controls (play/pause/seek/volume) | Basic remote control. Every casting app has it. | Low | Already built. |
| Subtitle support during cast | WVC and BubbleUPnP both support SRT/VTT during cast. Users with non-English content expect it. | Med | Already built (auto-search + import). Verify it works on both DLNA and Chromecast. |
| Queue / playlist | BubbleUPnP has editable playlists. WVC has queue. Users casting multiple episodes expect sequential playback. | Med | Already built. |
| Manual IP entry | For devices that don't broadcast (corporate networks, VPNs, misconfigured routers). BubbleUPnP and LocalCast both have it. | Low | Already built. |

### Downloads

| Feature | Why Expected | Complexity | Notes |
|---------|--------------|------------|-------|
| Multi-segment accelerated download | 1DM's signature: 8-32 segments. Users perceive faster downloads. Competitive standard. | High | Already built (1-32 segments). |
| Pause / resume | Every download manager. Network drops happen constantly on mobile. | Med | Already built. |
| HLS/DASH stream capture | 1DM and Seal both grab m3u8/mpd streams. This is the core value prop for video downloaders. | High | Already built with AES-128 decryption. |
| Progress notification | Android convention: persistent notification showing download progress with pause/cancel actions. | Low | Must follow Android notification best practices — don't spam updates (rate-limit to ~1/sec). |
| File type organization | Downloaded videos should be browsable by type/date. Dumping everything in one folder is 1-star territory. | Low | Organize in Downloads/AirCast/ with sensible naming. |
| TS-to-MP4 conversion | 1DM auto-converts. Users don't know what .ts files are and can't play them in gallery. | Med | Post-download mux. Essential for HLS downloads. |

### Local Playback

| Feature | Why Expected | Complexity | Notes |
|---------|--------------|------------|-------|
| Basic video player | Play downloaded files without leaving the app. ExoPlayer handles this. | Low | Already built. |
| Rotation lock / auto-rotate | Standard video player feature. | Low | Already built. |
| Cast handoff ("send to TV") | User watches locally, wants to continue on TV. WVC and LocalCast both do this. | Med | Already built. |
| Subtitle loading (local files) | SRT/VTT/ASS import for local playback. | Low | Already built. |

### UI / UX (2026 Android Standards)

| Feature | Why Expected | Complexity | Notes |
|---------|--------------|------------|-------|
| Material 3 / Material You theming | Every modern Android app uses M3. Apps without it look dated and get lower ratings. | Med | Compose + M3 already in stack. Must use proper color roles (primary, secondary, surface). |
| Dynamic color (wallpaper-based) | Android 12+ feature. Users on Pixel/Samsung expect it. Apps that ignore it look "off" on their home screen. | Low | `DynamicColorTheme` in Compose. Falls back to brand colors on Android <12. |
| Dark mode + AMOLED black | Non-negotiable in 2026. Media apps especially — users watch in dark rooms. AMOLED black saves battery on OLED screens. | Low | Two dark modes: Material dark (#1C1B1F surface) and true black (#000000). |
| Bottom navigation | Plex, Stremio, Netflix all moved to bottom tabs. Hamburger menus are dead for primary navigation in media apps. | Med | 3-4 tabs max: Browse, Library, Downloads, Settings. |
| Smooth animations | Shared element transitions, expand/collapse animations, sheet transitions. Janky = cheap. | Med | Compose animation APIs. Don't overdo — 200-300ms transitions. |
| Pull-to-refresh | Standard Android pattern for any list/grid content. | Low | On Library, Downloads, device list. |

## Differentiators

Features that set AirCast apart. Not expected, but users notice and rate higher for them.

| Feature | Value Proposition | Complexity | Notes |
|---------|-------------------|------------|-------|
| All-in-one (cast + download + browse) | No other Play Store app does all three well. WVC casts but doesn't download. 1DM downloads but doesn't cast. This IS the product. | N/A | Already the core. Marketing should emphasize "one app replaces three." |
| IPTV (M3U + EPG) | LocalCast has it, but most casting apps don't. Cord-cutters love this. Free IPTV lists are hugely popular. | High | Already built. Channel browser + EPG guide is the differentiator. |
| Gesture remote control | Trackpad-style gesture control for cast sessions (swipe to seek, pinch volume). WVC has basic version. | Med | Already built. Polish matters — haptic feedback, visual indicators. |
| Sleep timer | BubbleUPnP has it. Users fall asleep watching. Casting apps without it waste TV power all night. | Low | Already built. |
| Smart video detection | Instead of just catching video URLs, detect video type (HLS/DASH/MP4), estimated quality, and file size before user commits. | Med | Show "720p / ~450MB / HLS" in the detection banner. No other casting app does this well. |
| Speed dial / most visited | WVC gates this behind premium. AirCast should give it free — shows user's top video sites on new tab page. | Low | Grid of favicons. First-launch pre-populated with popular video sites. |
| Batch download | 1DM has batch/pattern downloader. For playlist pages or galleries, detect all videos and offer "download all." | High | Defer to post-launch. Complex UX. |
| Background audio from cast | When user locks phone during cast, audio continues on TV. Some apps kill the session. | Low | Keep MediaSession alive. Already should work with ExoPlayer + Cast SDK. Verify. |
| Download scheduler | 1DM+ premium feature: schedule downloads for off-peak hours / WiFi-only. | Med | Post-launch differentiator. |
| Unified library (Netflix-style) | Single scrollable screen with sections: "Continue Watching," "Recent Downloads," "Cast History," "IPTV Favorites." Not tabs — sections. | Med | Key UX differentiator vs competitors' tab-heavy libraries. Plex and Netflix validate this pattern. |
| Custom user agent per site | Power user feature: some sites block mobile or specific browsers. Let users set UA per bookmark. | Low | Settings page. Power users will love it. |

## Anti-Features

Features to explicitly NOT build. Each would waste time, create legal risk, or degrade the product.

| Anti-Feature | Why Avoid | What to Do Instead |
|--------------|-----------|-------------------|
| Social media extractors (Instagram/TikTok/YouTube) | DMCA takedown risk. Google will remove the app from Play Store. YouTube specifically litigates. 1DM and Seal do this but they live on APK mirrors, not Play Store. | Detect videos on ANY webpage via the browser. If a user navigates to a site, the video detection works. Don't build extractors that target specific platforms by name. |
| Screen mirroring | The Play Store "cast to TV" category is plagued with scam apps doing screen mirroring. Google is actively cracking down. Screen mirroring is also GPU-intensive and drains battery. | Cast the video URL directly to the device (proxy pattern). This is what WVC does and why it works. |
| VPN / proxy service | Scope creep. VPN apps have their own Play Store policies. Users who need VPN already have one. | Respect system proxy settings. Don't bundle one. |
| Built-in torrent client | 1DM has it. But torrent + Play Store = policy violation waiting to happen. Google periodically purges torrent apps. | Stick to HTTP/HLS/DASH. Let users use dedicated torrent apps. |
| Subscription paywall for basic features | The scam cast apps charge $25.99/week. Users are burned and suspicious. Paywalling basic features (bookmarks, ad blocker) destroys trust. | Freemium: core features free, premium for cosmetic/convenience (themes, scheduled downloads, higher segment count). One-time purchase or low monthly. |
| AI-powered anything | "AI video finder" or "AI recommendations" — buzzword features that don't deliver. Users want reliability, not gimmicks. | Focus on fast, reliable video detection. That's the "AI" users actually want. |
| Aggressive push notifications | "Come back and cast!" engagement notifications. Users will uninstall. | Only notify for: download complete, download failed, cast session ended. That's it. |
| Per-site ad blocker rules | Massive UX complexity for marginal benefit. Users want on/off, not a filter configuration panel. | Global toggle. Power users can whitelist specific sites (simple list in settings). |
| Cloud sync / account system | Requires backend infrastructure, auth flows, privacy policy complexity. Overkill for v3.0. | Local-only bookmarks/history. Export/import for backup. Cloud sync is post-launch if users demand it. |

## Feature Dependencies

```
Ad Blocker → Browser (blocker only works in-app browser)
Video Detection → Browser (detection happens on page load)
Cast Session → Device Discovery (must find device first)
Cast Session → Video Detection OR Local Playback (need a video source)
Queue → Cast Session (queue feeds into active session)
Sleep Timer → Cast Session OR Local Playback (timer stops playback)
Gesture Remote → Cast Session (gestures control the cast)
Subtitle (cast) → Cast Session + Subtitle Search/Import
Download → Video Detection (user picks detected video to download)
TS→MP4 Conversion → Download (post-download step for HLS)
Library → Downloads + Cast History + IPTV Favorites (unified view)
IPTV → M3U Parser + EPG Parser + Cast Session OR Local Playback
Dynamic Color → Material 3 Theme System
AMOLED Theme → Material 3 Theme System (variant)
```

## MVP Recommendation

For Play Store launch (v3.0), prioritize in this order:

**Must ship (table stakes — users leave without these):**
1. Working browser with ad blocker, tabs, bookmarks, history
2. Video detection with cast/download action
3. Chromecast + DLNA casting with transport controls
4. Multi-segment downloads with pause/resume and progress notification
5. HLS/DASH capture with TS-to-MP4 conversion
6. Local playback with cast handoff
7. Material 3 + dynamic color + dark mode + AMOLED black
8. Bottom navigation (Browse / Library / Downloads / Settings)
9. Subtitle support (cast + local)

**Should ship (differentiators that justify the "all-in-one" pitch):**
1. Unified Netflix-style library screen
2. IPTV with channel browser
3. Gesture remote control (polished)
4. Sleep timer
5. Speed dial / most visited (free, not paywalled)
6. Smart video detection (show quality/size)

**Defer to post-launch:**
- Batch download (complex UX, low initial demand)
- Download scheduler (premium feature for later)
- Custom user agent per site (power user, low demand)
- Export/import bookmarks (nice-to-have)

## Sources

- [Web Video Caster official site](https://www.webvideocaster.com/)
- [Web Video Caster on Google Play](https://play.google.com/store/apps/details?id=com.instantbits.cast.webvideo)
- [LocalCast vs BubbleUPnP comparison](https://localcast.app/localcast-vs-bubbleupnp)
- [1DM on Google Play](https://play.google.com/store/apps/details?id=idm.internet.download.manager)
- [Seal on GitHub](https://github.com/JunkFood02/Seal)
- [Stremio library features request](https://github.com/Stremio/stremio-features/issues/1037)
- [Material 3 in Compose - Android Developers](https://developer.android.com/develop/ui/compose/designsystems/material3)
- [Material 3 colorScheme explained](https://medium.com/softaai-blogs/material-3-colorscheme-explained-how-dynamic-color-really-works-b73a24d73955)
- [Plex mobile redesign](https://www.androidpolice.com/plex-app-major-redesign-mobile/)
- [Streaming app UX best practices](https://forasoft.medium.com/user-experience-ux-design-for-streaming-apps-best-practices-for-seamless-viewing-458e995decf5)
- [Shady cast-to-TV apps on Play Store](https://www.androidauthority.com/google-play-shady-cast-to-tv-apps-3653542/)
- [Android download notification best practices](https://developer.android.com/guide/playcore/feature-delivery/ux-guidelines)
