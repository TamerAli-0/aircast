# Requirements: AirCast

**Defined:** 2026-03-16
**Core Value:** User finds any video or audio on the internet and casts it to their TV in under 3 taps — with the smoothest, most premium-feeling casting experience on Android.

## v1 Requirements

### Casting Protocols

- [ ] **CAST-01**: User can discover Chromecast/Android TV/Google TV devices on local network
- [ ] **CAST-02**: User can cast video URL to Chromecast with play/pause/seek controls
- [ ] **CAST-03**: User can discover DLNA/UPnP smart TVs (LG, Sony, Xiaomi, etc.)
- [ ] **CAST-04**: User can cast video URL to DLNA device with play/pause/seek controls
- [ ] **CAST-05**: Device discovery auto-scans on app open, remembers last-used device, instant reconnect
- [ ] **CAST-06**: User can manually enter device IP if auto-discovery fails (mesh WiFi fallback)
- [ ] **CAST-07**: Cast session persists when app is backgrounded or phone screen is off
- [ ] **CAST-08**: Foreground service with media notification (play/pause/seek/stop from notification)

### Browser & Video Detection

- [ ] **BROW-01**: Built-in WebView browser with URL bar and navigation (back/forward/refresh)
- [ ] **BROW-02**: JS injection detects video URLs on any webpage (XHR/fetch/blob/MutationObserver)
- [ ] **BROW-03**: Floating "Cast" button appears when video is detected on current page
- [ ] **BROW-04**: User can bookmark websites for quick access
- [ ] **BROW-05**: Browser history shows real URLs and page titles
- [ ] **BROW-06**: Picture-in-Picture mode — browse for next video while current one is casting

### Subtitles

- [ ] **SUBT-01**: User can load external subtitle files (SRT, VTT, ASS)
- [ ] **SUBT-02**: Auto-detect and load subtitles from web page when available
- [ ] **SUBT-03**: Search and download subtitles from OpenSubtitles
- [ ] **SUBT-04**: Real-time subtitle sync adjustment (+/- milliseconds slider while watching)
- [ ] **SUBT-05**: Subtitle position on screen is user-configurable (top/middle/bottom, or drag to place)
- [ ] **SUBT-06**: Subtitle font size, color, background color, opacity all editable
- [ ] **SUBT-07**: Subtitle style preferences persist across sessions
- [ ] **SUBT-08**: Changes to subtitle style/position reflect on TV instantly without restart
- [ ] **SUBT-09**: Custom Cast receiver WebApp for rendering styled subtitles on TV

### Video Queue & Playback

- [ ] **QUEUE-01**: User can queue multiple videos to play back-to-back
- [ ] **QUEUE-02**: User can reorder, add, remove items in queue
- [ ] **QUEUE-03**: Auto-advance to next video in queue when current finishes
- [ ] **QUEUE-04**: Next episode detection on web pages (detects "next episode" links)
- [ ] **QUEUE-05**: Video history with progress — resume from where user left off
- [ ] **QUEUE-06**: Sleep timer — auto-stop casting after user-set duration

### M3U / IPTV

- [ ] **IPTV-01**: User can load local or remote M3U/M3U8 playlist files
- [ ] **IPTV-02**: Channel browser — browse, search, filter channels from loaded playlist
- [ ] **IPTV-03**: Cast any IPTV channel to TV
- [ ] **IPTV-04**: EPG (Electronic Program Guide) support if playlist includes it

### Local Media

- [ ] **LOCAL-01**: User can browse and cast video/audio files from phone storage
- [ ] **LOCAL-02**: Supported formats: MP4, MKV, AVI, WebM, MOV, MP3, FLAC

### Gesture Remote

- [ ] **GEST-01**: Swipe left/right to seek forward/backward on TV
- [ ] **GEST-02**: Swipe up/down to control volume on TV
- [ ] **GEST-03**: Tap to play/pause
- [ ] **GEST-04**: Double-tap to skip forward/backward
- [ ] **GEST-05**: Remote control screen with traditional buttons as alternative to gestures

### UI / Theme

- [ ] **UI-01**: Dark glassmorphism design — frosted glass cards, glow accents, premium feel
- [ ] **UI-02**: 4 switchable theme variants: Electric Cyan, Violet Pulse, Amber Fire, Neon Mint
- [ ] **UI-03**: Every button and UI element is functional — no dead/placeholder elements
- [ ] **UI-04**: Ambient "Now Playing" screen with glassmorphism effects while casting
- [ ] **UI-05**: Smooth animations and transitions throughout
- [ ] **UI-06**: Intuitive navigation — user understands where to go without instructions

### Auth & Monetization

- [ ] **AUTH-01**: Google Sign-In for account creation and login
- [ ] **AUTH-02**: Subscription system via Google Play Billing (tiers TBD)
- [ ] **AUTH-03**: Free tier with ads (non-intrusive, no interrupting video)
- [ ] **AUTH-04**: Premium tier removes ads + unlocks premium features (TBD)

## v2 Requirements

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
| Cloud sync / user accounts beyond auth | Overengineering for v1 — local storage sufficient |
| Built-in piracy sources | Play Store policy violation |

## Traceability

| Requirement | Phase | Status |
|-------------|-------|--------|
| UI-01 | Phase 1 — Foundation | Pending |
| UI-02 | Phase 1 — Foundation | Pending |
| UI-03 | Phase 1 — Foundation | Pending |
| UI-05 | Phase 1 — Foundation | Pending |
| UI-06 | Phase 1 — Foundation | Pending |
| AUTH-01 | Phase 1 — Foundation | Pending |
| AUTH-02 | Phase 1 — Foundation | Pending |
| AUTH-03 | Phase 1 — Foundation | Pending |
| AUTH-04 | Phase 1 — Foundation | Pending |
| CAST-01 | Phase 2 — Device Discovery | Pending |
| CAST-03 | Phase 2 — Device Discovery | Pending |
| CAST-05 | Phase 2 — Device Discovery | Pending |
| CAST-06 | Phase 2 — Device Discovery | Pending |
| CAST-02 | Phase 3 — Chromecast + Foreground Service | Pending |
| CAST-07 | Phase 3 — Chromecast + Foreground Service | Pending |
| CAST-08 | Phase 3 — Chromecast + Foreground Service | Pending |
| CAST-04 | Phase 4 — DLNA Protocol | Pending |
| BROW-01 | Phase 5 — Browser + Video Detection | Pending |
| BROW-02 | Phase 5 — Browser + Video Detection | Pending |
| BROW-03 | Phase 5 — Browser + Video Detection | Pending |
| BROW-04 | Phase 5 — Browser + Video Detection | Pending |
| BROW-05 | Phase 5 — Browser + Video Detection | Pending |
| BROW-06 | Phase 5 — Browser + Video Detection | Pending |
| SUBT-01 | Phase 6 — Subtitles + Queue | Pending |
| SUBT-02 | Phase 6 — Subtitles + Queue | Pending |
| SUBT-03 | Phase 6 — Subtitles + Queue | Pending |
| SUBT-04 | Phase 6 — Subtitles + Queue | Pending |
| SUBT-05 | Phase 6 — Subtitles + Queue | Pending |
| SUBT-06 | Phase 6 — Subtitles + Queue | Pending |
| SUBT-07 | Phase 6 — Subtitles + Queue | Pending |
| SUBT-08 | Phase 6 — Subtitles + Queue | Pending |
| SUBT-09 | Phase 6 — Subtitles + Queue | Pending |
| QUEUE-01 | Phase 6 — Subtitles + Queue | Pending |
| QUEUE-02 | Phase 6 — Subtitles + Queue | Pending |
| QUEUE-03 | Phase 6 — Subtitles + Queue | Pending |
| QUEUE-04 | Phase 6 — Subtitles + Queue | Pending |
| QUEUE-05 | Phase 6 — Subtitles + Queue | Pending |
| QUEUE-06 | Phase 6 — Subtitles + Queue | Pending |
| IPTV-01 | Phase 7 — M3U/IPTV + Local Media | Pending |
| IPTV-02 | Phase 7 — M3U/IPTV + Local Media | Pending |
| IPTV-03 | Phase 7 — M3U/IPTV + Local Media | Pending |
| IPTV-04 | Phase 7 — M3U/IPTV + Local Media | Pending |
| LOCAL-01 | Phase 7 — M3U/IPTV + Local Media | Pending |
| LOCAL-02 | Phase 7 — M3U/IPTV + Local Media | Pending |
| GEST-01 | Phase 8 — Gesture Remote + Polish | Pending |
| GEST-02 | Phase 8 — Gesture Remote + Polish | Pending |
| GEST-03 | Phase 8 — Gesture Remote + Polish | Pending |
| GEST-04 | Phase 8 — Gesture Remote + Polish | Pending |
| GEST-05 | Phase 8 — Gesture Remote + Polish | Pending |
| UI-04 | Phase 8 — Gesture Remote + Polish | Pending |

**Coverage:**
- v1 requirements: 50 total
- Mapped to phases: 50/50
- Unmapped: 0

---
*Requirements defined: 2026-03-16*
*Last updated: 2026-03-16 after roadmap creation*
