# Requirements: AirCast

**Defined:** 2026-03-16
**Core Value:** User finds any video or audio on the internet and casts it to their TV in under 3 taps — with the smoothest, most premium-feeling casting experience on Android.

## v1 Requirements (Shipped)

### Casting Protocols

- [x] **CAST-01**: User can discover Chromecast/Android TV/Google TV devices on local network
- [x] **CAST-02**: User can cast video URL to Chromecast with play/pause/seek controls
- [x] **CAST-03**: User can discover DLNA/UPnP smart TVs (LG, Sony, Xiaomi, etc.)
- [x] **CAST-04**: User can cast video URL to DLNA device with play/pause/seek controls
- [x] **CAST-05**: Device discovery auto-scans on app open, remembers last-used device, instant reconnect
- [x] **CAST-06**: User can manually enter device IP if auto-discovery fails (mesh WiFi fallback)
- [x] **CAST-07**: Cast session persists when app is backgrounded or phone screen is off
- [x] **CAST-08**: Foreground service with media notification (play/pause/seek/stop from notification)

### Browser & Video Detection

- [x] **BROW-01**: Built-in WebView browser with URL bar and navigation (back/forward/refresh)
- [x] **BROW-02**: JS injection detects video URLs on any webpage (XHR/fetch/blob/MutationObserver)
- [x] **BROW-03**: Floating "Cast" button appears when video is detected on current page
- [x] **BROW-04**: User can bookmark websites for quick access
- [x] **BROW-05**: Browser history shows real URLs and page titles
- [x] **BROW-06**: Picture-in-Picture mode — browse for next video while current one is casting

### Subtitles

- [x] **SUBT-01**: User can load external subtitle files (SRT, VTT, ASS)
- [x] **SUBT-02**: Auto-detect and load subtitles from web page when available
- [x] **SUBT-03**: Search and download subtitles from OpenSubtitles
- [x] **SUBT-04**: Real-time subtitle sync adjustment (+/- milliseconds slider while watching)
- [x] **SUBT-05**: Subtitle position on screen is user-configurable (top/middle/bottom, or drag to place)
- [x] **SUBT-06**: Subtitle font size, color, background color, opacity all editable
- [x] **SUBT-07**: Subtitle style preferences persist across sessions
- [x] **SUBT-08**: Changes to subtitle style/position reflect on TV instantly without restart
- [x] **SUBT-09**: Custom Cast receiver WebApp for rendering styled subtitles on TV

### Video Queue & Playback

- [x] **QUEUE-01**: User can queue multiple videos to play back-to-back
- [x] **QUEUE-02**: User can reorder, add, remove items in queue
- [x] **QUEUE-03**: Auto-advance to next video in queue when current finishes
- [x] **QUEUE-04**: Next episode detection on web pages (detects "next episode" links)
- [x] **QUEUE-05**: Video history with progress — resume from where user left off
- [x] **QUEUE-06**: Sleep timer — auto-stop casting after user-set duration

### M3U / IPTV

- [x] **IPTV-01**: User can load local or remote M3U/M3U8 playlist files
- [x] **IPTV-02**: Channel browser — browse, search, filter channels from loaded playlist
- [x] **IPTV-03**: Cast any IPTV channel to TV
- [x] **IPTV-04**: EPG (Electronic Program Guide) support if playlist includes it

### Local Media

- [x] **LOCAL-01**: User can browse and cast video/audio files from phone storage
- [x] **LOCAL-02**: Supported formats: MP4, MKV, AVI, WebM, MOV, MP3, FLAC

### Gesture Remote

- [x] **GEST-01**: Swipe left/right to seek forward/backward on TV
- [x] **GEST-02**: Swipe up/down to control volume on TV
- [x] **GEST-03**: Tap to play/pause
- [x] **GEST-04**: Double-tap to skip forward/backward
- [x] **GEST-05**: Remote control screen with traditional buttons as alternative to gestures

### UI / Theme

- [x] **UI-01**: Dark glassmorphism design — frosted glass cards, glow accents, premium feel
- [x] **UI-02**: 4 switchable theme variants: Electric Cyan, Violet Pulse, Amber Fire, Neon Mint
- [x] **UI-03**: Every button and UI element is functional — no dead/placeholder elements
- [x] **UI-04**: Ambient "Now Playing" screen with glassmorphism effects while casting
- [x] **UI-05**: Smooth animations and transitions throughout
- [x] **UI-06**: Intuitive navigation — user understands where to go without instructions

### Auth & Monetization

- [x] **AUTH-01**: Google Sign-In for account creation and login
- [x] **AUTH-02**: Subscription system via Google Play Billing (tiers TBD)
- [x] **AUTH-03**: Free tier with ads (non-intrusive, no interrupting video)
- [x] **AUTH-04**: Premium tier removes ads + unlocks premium features (TBD)

## v2 Requirements

### Proxy Server

- [ ] **PROXY-01**: Phone runs local HTTP proxy that relays media URLs to cast devices with original cookies/headers
- [ ] **PROXY-02**: Proxy handles HLS streams (relays .m3u8 manifest + .ts segments with auth)
- [ ] **PROXY-03**: Cast devices receive `http://PHONE_IP:PORT/proxy/ID/` URLs instead of raw source URLs
- [ ] **PROXY-04**: Proxy supports range requests (HTTP 206) for seek on DLNA devices

### Video Detection (Enhanced)

- [ ] **DETECT-01**: MSE disable injection — `window.MediaSource = null` forces sites to fall back to direct MP4/M3U8
- [ ] **DETECT-02**: HTTP-level Content-Type inspection catches video MIME types from all requests (not just JS bridge)
- [ ] **DETECT-03**: Combined detection: JS bridge + HTTP intercept + MSE disable work together
- [ ] **DETECT-04**: Detected video URLs are automatically routed through the proxy before casting

### Session Resilience

- [x] **SESS-01**: Cast session reconnects automatically after WiFi blip or brief disconnect
- [x] **SESS-02**: `setEnableReconnectionService(true)` enabled for Chromecast sessions
- [x] **SESS-03**: DLNA polling recovers gracefully from temporary network loss

### Local Playback

- [ ] **PLAY-01**: In-app ExoPlayer plays video on phone when no cast device is available
- [ ] **PLAY-02**: Video rotation via `setRequestedOrientation()` in local player
- [ ] **PLAY-03**: Local player supports same formats as casting (MP4, MKV, WebM, HLS)
- [ ] **PLAY-04**: User can switch between local playback and casting mid-video

### Bug Fixes & Stability

- [x] **FIX-01**: URL bar text sync fixed (no clobbering user input during navigation)
- [x] **FIX-02**: Bottom sheet controls respond correctly during buffering states
- [x] **FIX-03**: DLNA transport status displays accurate play/pause/stop state

### Download Engine

- [ ] **DL-01**: User can download any detected video/audio with a single tap from the Cast button menu
- [ ] **DL-02**: Downloads split into 1-32 segments with byte-range requests for maximum speed
- [ ] **DL-03**: Download progress shows per-segment status, speed (bytes/sec), and ETA
- [ ] **DL-04**: Interrupted downloads resume from exact byte position (per-segment state in Room DB)
- [ ] **DL-05**: User can pause, resume, cancel, and retry downloads
- [ ] **DL-06**: Download notification with progress bar and pause/cancel controls
- [ ] **DL-07**: User can choose download folder via SAF folder picker
- [ ] **DL-08**: Completed downloads appear in a download list with file size, date, and open/share actions

### HLS/DASH Downloads

- [ ] **HLSDL-01**: HLS streams download all .ts segments and merge to single MP4 file
- [ ] **HLSDL-02**: HLS AES-128 encrypted segments decrypted using key from #EXT-X-KEY
- [ ] **HLSDL-03**: DASH MPD manifests parsed to extract segment URLs and media representations
- [ ] **HLSDL-04**: User can select quality/resolution before downloading HLS/DASH streams
- [ ] **HLSDL-05**: Segment download progress visible (e.g., "segment 45/120")

### Social Media Extractors

- [ ] **SOCIAL-01**: Instagram video/reel URLs detected and downloadable from post pages
- [ ] **SOCIAL-02**: Facebook video URLs extracted from public video pages
- [ ] **SOCIAL-03**: TikTok video URLs extracted (watermark-free when possible)
- [ ] **SOCIAL-04**: Twitter/X video URLs extracted from tweet pages
- [ ] **SOCIAL-05**: Vimeo video URLs extracted with quality selection from config endpoint

### Smart Ad Blocker

- [ ] **ADBLK-01**: Domain-based ad blocking via shouldInterceptRequest filter list
- [ ] **ADBLK-02**: Cosmetic CSS filters injected to hide ad DOM elements visually
- [ ] **ADBLK-03**: Popup/redirect blocker prevents ad-triggered navigation
- [ ] **ADBLK-04**: User can toggle ad blocker on/off per site
- [ ] **ADBLK-05**: Ad blocker does not break legitimate site JS, video players, or navigation

### Per-Site Settings & Header Caching

- [ ] **SITE-01**: All request headers cached from shouldInterceptRequest per URL (ConcurrentHashMap)
- [ ] **SITE-02**: Cached headers replayed through proxy when casting or downloading
- [ ] **SITE-03**: User can set custom user agent per domain
- [ ] **SITE-04**: Per-site download thread count configurable (for rate-limited sites)
- [ ] **SITE-05**: Per-site cookie handling (auto-attach session cookies from WebView)

### ConnectSDK Migration

- [ ] **CSDK-01**: ConnectSDK replaces UPnPCast for DLNA — more robust DIDL-Lite metadata
- [ ] **CSDK-02**: Roku device discovery and casting via ConnectSDK
- [ ] **CSDK-03**: Amazon Fire TV discovery and casting via ConnectSDK
- [ ] **CSDK-04**: LG WebOS native API support via ConnectSDK (replaces generic DLNA for LG TVs)
- [ ] **CSDK-05**: Samsung Smart TV support via DIAL protocol
- [ ] **CSDK-06**: Device picker shows protocol badge per device (Chromecast/DLNA/Roku/Fire TV/WebOS)

## Future Requirements

### Music Integration

- **MUS-01**: Spotify integration — cast Spotify audio to TV/speakers via Spotify App Remote SDK
- **MUS-02**: Apple Music integration (requires Apple Developer account evaluation)
- **MUS-03**: Audio capture casting — capture system audio and cast to TV (AudioPlaybackCapture API)

### Advanced Casting

- **ADV-01**: AirPlay protocol support (HTTP v1 experimental — legal review required)
- **ADV-02**: Multi-screen casting — cast different content to 2+ TVs simultaneously
- **ADV-03**: SMB/NAS file browsing and casting

### Advanced Features

- **ASUB-01**: VobSub (image-based) subtitle support
- **ASUB-02**: Subtitle burn-in for DLNA devices (local FFmpeg transcode)
- **TORR-01**: Torrent downloads via jlibtorrent (BitTorrent protocol)
- **GRAB-01**: Website grabber — download all resources from a page

## Out of Scope

| Feature | Reason |
|---------|--------|
| Screen mirroring / Miracast | Different technology stack, misleads users, not the product |
| YouTube casting | YouTube actively blocks third-party casting — ongoing maintenance with no stable solution |
| DRM-protected content (Netflix, Disney+, etc.) | Requires Widevine licensing — not technically solvable without studio deals |
| iOS version | Android first — iOS deferred until revenue funds Mac + Apple Developer account |
| Cloud sync / user accounts beyond auth | Overengineering for v2 — local storage sufficient |
| Built-in piracy sources | Play Store policy violation |

## Traceability

Updated during roadmap creation — v2.0 milestone.

| Requirement | Phase | Status |
|-------------|-------|--------|
| FIX-01 | Phase 9 | Complete |
| FIX-02 | Phase 9 | Complete |
| FIX-03 | Phase 9 | Complete |
| SESS-01 | Phase 10 | Complete |
| SESS-02 | Phase 10 | Complete |
| SESS-03 | Phase 10 | Complete |
| PROXY-01 | Phase 11 | Pending |
| PROXY-02 | Phase 11 | Pending |
| PROXY-03 | Phase 11 | Pending |
| PROXY-04 | Phase 11 | Pending |
| DETECT-01 | Phase 12 | Pending |
| DETECT-02 | Phase 12 | Pending |
| DETECT-03 | Phase 12 | Pending |
| DETECT-04 | Phase 12 | Pending |
| PLAY-01 | Phase 13 | Pending |
| PLAY-02 | Phase 13 | Pending |
| PLAY-03 | Phase 13 | Pending |
| PLAY-04 | Phase 13 | Pending |
| DL-01 | Phase 14 | Pending |
| DL-02 | Phase 14 | Pending |
| DL-03 | Phase 14 | Pending |
| DL-04 | Phase 14 | Pending |
| DL-05 | Phase 14 | Pending |
| DL-06 | Phase 14 | Pending |
| DL-07 | Phase 14 | Pending |
| DL-08 | Phase 14 | Pending |
| HLSDL-01 | Phase 15 | Pending |
| HLSDL-02 | Phase 15 | Pending |
| HLSDL-03 | Phase 15 | Pending |
| HLSDL-04 | Phase 15 | Pending |
| HLSDL-05 | Phase 15 | Pending |
| SOCIAL-01 | Phase 16 | Pending |
| SOCIAL-02 | Phase 16 | Pending |
| SOCIAL-03 | Phase 16 | Pending |
| SOCIAL-04 | Phase 16 | Pending |
| SOCIAL-05 | Phase 16 | Pending |
| ADBLK-01 | Phase 17 | Pending |
| ADBLK-02 | Phase 17 | Pending |
| ADBLK-03 | Phase 17 | Pending |
| ADBLK-04 | Phase 17 | Pending |
| ADBLK-05 | Phase 17 | Pending |
| SITE-01 | Phase 18 | Pending |
| SITE-02 | Phase 18 | Pending |
| SITE-03 | Phase 18 | Pending |
| SITE-04 | Phase 18 | Pending |
| SITE-05 | Phase 18 | Pending |
| CSDK-01 | Phase 19 | Pending |
| CSDK-02 | Phase 19 | Pending |
| CSDK-03 | Phase 19 | Pending |
| CSDK-04 | Phase 19 | Pending |
| CSDK-05 | Phase 19 | Pending |
| CSDK-06 | Phase 19 | Pending |

**Coverage:**
- v2 requirements: 52 total
- Mapped to phases: 52
- Unmapped: 0

---
*Requirements defined: 2026-03-16*
*Last updated: 2026-03-17 after v2.0 expansion (phases 9-19, informed by WVC + 1DM RE)*
