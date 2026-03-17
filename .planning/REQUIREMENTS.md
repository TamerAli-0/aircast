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

- [ ] **SESS-01**: Cast session reconnects automatically after WiFi blip or brief disconnect
- [ ] **SESS-02**: `setEnableReconnectionService(true)` enabled for Chromecast sessions
- [ ] **SESS-03**: DLNA polling recovers gracefully from temporary network loss

### Local Playback

- [ ] **PLAY-01**: In-app ExoPlayer plays video on phone when no cast device is available
- [ ] **PLAY-02**: Video rotation via `setRequestedOrientation()` in local player
- [ ] **PLAY-03**: Local player supports same formats as casting (MP4, MKV, WebM, HLS)
- [ ] **PLAY-04**: User can switch between local playback and casting mid-video

### Bug Fixes & Stability

- [x] **FIX-01**: URL bar text sync fixed (no clobbering user input during navigation)
- [x] **FIX-02**: Bottom sheet controls respond correctly during buffering states
- [x] **FIX-03**: DLNA transport status displays accurate play/pause/stop state

## Future Requirements

### Music Integration

- **MUS-01**: Spotify integration — cast Spotify audio to TV/speakers via Spotify App Remote SDK
- **MUS-02**: Apple Music integration (requires Apple Developer account evaluation)
- **MUS-03**: Audio capture casting — capture system audio and cast to TV (AudioPlaybackCapture API)

### Advanced Casting

- **ADV-01**: AirPlay protocol support (HTTP v1 experimental — legal review required)
- **ADV-02**: Multi-screen casting — cast different content to 2+ TVs simultaneously
- **ADV-03**: SMB/NAS file browsing and casting

### Advanced Subtitles

- **ASUB-01**: VobSub (image-based) subtitle support
- **ASUB-02**: Subtitle burn-in for DLNA devices (local FFmpeg transcode)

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
| SESS-01 | Phase 10 | Pending |
| SESS-02 | Phase 10 | Pending |
| SESS-03 | Phase 10 | Pending |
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

**Coverage:**
- v2 requirements: 18 total
- Mapped to phases: 18
- Unmapped: 0

---
*Requirements defined: 2026-03-16*
*Last updated: 2026-03-17 after v2.0 roadmap creation (phases 9-13)*
