# Roadmap: AirCast

## Overview

**v1.0 (Phases 1-8): COMPLETE.** Foundation, device discovery, Chromecast, DLNA, browser/video detection, subtitles/queue, M3U/IPTV/local media, gesture remote + polish. All 8 phases shipped.

**v2.0 (Phases 9-13): Stability & Casting Pipeline.** Close the gap with WVC's reliability. Make casting work on real streaming sites through a local proxy server, aggressive video detection (MSE disable + HTTP intercept on top of the existing JS bridge), session resilience for WiFi blips, and an in-app local player. Bug fixes ship first to stabilize what exists before adding infrastructure.

Phases execute in strict dependency order: 9 (fixes) → 10 (session resilience) → 11 (proxy server) → 12 (enhanced detection, needs proxy) → 13 (local playback, independent but last priority per WVC analysis).

## Phases

**Phase Numbering:**
- Integer phases (1, 2, 3): Planned milestone work
- Decimal phases (2.1, 2.2): Urgent insertions (marked with INSERTED)

Decimal phases appear between their surrounding integers in numeric order.

### v1.0 Phases (Complete)

- [x] **Phase 1: Foundation** — Project skeleton, domain models, DI graph, Room DB, theme system, auth + billing wiring
- [x] **Phase 2: Device Discovery** — SSDP + NSD merged device scan, manual IP fallback, device picker UI
- [x] **Phase 3: Chromecast + Foreground Service** — Cast session, background casting, media notification
- [x] **Phase 4: DLNA Protocol** — DLNA cast behind ICastProtocol, MIME types, LG/Sony/Xiaomi compatibility
- [x] **Phase 5: Browser + Video Detection** — WebView browser, JS injection video detection, PiP, bookmarks
- [x] **Phase 6: Subtitles + Queue** — Subtitle engine, custom Cast receiver, queue manager, sleep timer, history
- [x] **Phase 7: M3U/IPTV + Local Media** — M3U playlist import, channel browser, EPG, local file casting
- [x] **Phase 8: Gesture Remote + Polish** — Gesture touchpad, ambient Now Playing screen, full UI polish

### v2.0 Phases (Current Milestone)

- [x] **Phase 9: Bug Fixes** — URL bar sync, bottom sheet controls, DLNA status display (completed 2016-03-17)
- [x] **Phase 10: Session Resilience** — Auto-reconnect after WiFi blip, Chromecast reconnection service, DLNA recovery (completed 2016-03-17)
- [x] **Phase 11: Proxy Server** — Local HTTP proxy relays media with cookies/headers, HLS manifest relay, range request support (completed 2026-03-17)
- [x] **Phase 12: Enhanced Video Detection** — MSE disable injection, HTTP-level Content-Type intercept, combined detection pipeline routed through proxy (completed 2026-03-17)
- [x] **Phase 13: Local Playback** — In-app ExoPlayer for phone playback, rotation, format support, mid-video switch to cast (completed 2026-03-17)

## Phase Details

### Phase 1: Foundation
**Goal**: The project compiles with a working design system, domain models, DI graph, Room DB, and auth/billing wiring — every subsequent phase builds on this without refactoring
**Depends on**: Nothing (first phase)
**Requirements**: UI-01, UI-02, UI-03, UI-05, UI-06, AUTH-01, AUTH-02, AUTH-03, AUTH-04
**Status**: COMPLETE (2016-03-16)
**Success Criteria** (what must be TRUE):
  1. App launches to a home screen with the glassmorphism dark theme applied and all 4 theme variants switchable from a settings entry
  2. Google Sign-In completes and the account persists across app restarts
  3. Google Play Billing subscription purchase flow completes end-to-end (sandbox) with free/premium tier distinction visible in the UI
  4. All domain models (CastDevice, CastState, MediaItem, SubtitleTrack) exist and are injectable via Hilt with no compile errors
  5. Navigation between all top-level screens (Browser, Devices, Queue, Library, Settings) works with no dead buttons or placeholder screens
**Plans:** 3/3 complete

### Phase 2: Device Discovery
**Goal**: Users can find every TV and speaker on their network automatically, see a persistent device list, and still cast if auto-discovery fails on their mesh WiFi
**Depends on**: Phase 1
**Requirements**: CAST-01, CAST-03, CAST-05, CAST-06
**Status**: COMPLETE (2016-03-16)
**Success Criteria** (what must be TRUE):
  1. App auto-scans on open and shows Chromecast and DLNA devices within 5 seconds on a standard home network
  2. Tapping a device selects it and the selection persists across app restarts (last-used device remembered)
  3. User can manually enter a device IP address and the device appears in the list as if discovered
  4. Device list updates when a new device is powered on without requiring a manual refresh
**Plans:** 5/5 complete

### Phase 3: Chromecast + Foreground Service
**Goal**: Users can cast a video URL to a Chromecast device and the cast session keeps playing when the phone screen turns off, the app is backgrounded, or the user switches apps
**Depends on**: Phase 2
**Requirements**: CAST-02, CAST-07, CAST-08
**Status**: COMPLETE (2016-03-16)
**Success Criteria** (what must be TRUE):
  1. User can enter a direct video URL, select a Chromecast device, and the video starts playing on the TV with play/pause/seek controls on the phone
  2. Cast session continues playing after the user locks their phone screen
  3. A media notification appears showing the current video with play/pause/stop controls that work from the notification shade
  4. Cast session survives the user switching to another app and returning
  5. App handles gracefully when launched on a device without Google Play Services (no crash, Chromecast UI hidden)
**Plans:** 3/3 complete

### Phase 4: DLNA Protocol
**Goal**: Users with LG, Sony, Xiaomi, or other DLNA-capable smart TVs can cast video URLs the same way they cast to Chromecast
**Depends on**: Phase 3
**Requirements**: CAST-04
**Status**: COMPLETE (2016-03-16)
**Success Criteria** (what must be TRUE):
  1. User can cast a video URL to a DLNA smart TV (LG WebOS, Sony Bravia, or Xiaomi TV) with the same play/pause/seek controls as Chromecast
  2. DLNA device responds correctly to MIME type headers for MP4, MKV, WebM, and HLS streams
  3. Device picker correctly distinguishes Chromecast devices from DLNA devices and routes to the correct protocol automatically
  4. Compatibility note for Samsung 2019+ TVs is visible in the UI (use Chromecast instead)
**Plans:** 1/1 complete

### Phase 5: Browser + Video Detection
**Goal**: Users can browse any website in the built-in browser and cast detected videos to their TV without leaving the app — including videos loaded by JavaScript
**Depends on**: Phase 3
**Requirements**: BROW-01, BROW-02, BROW-03, BROW-04, BROW-05, BROW-06
**Status**: COMPLETE (2016-03-16)
**Success Criteria** (what must be TRUE):
  1. User can navigate to any website using the URL bar and browser controls (back/forward/refresh)
  2. A "Cast" button appears on screen when a video URL is detected on the current page — including videos loaded via XHR/fetch or JavaScript
  3. Tapping the Cast button immediately starts casting the detected video to the selected device
  4. User can bookmark a site and access it from a bookmarks list in under 2 taps
  5. Browser history shows previously visited pages with real titles and URLs
  6. User can enter Picture-in-Picture mode while casting so they can browse for the next video while the current one plays
**Plans:** 3/3 complete

### Phase 6: Subtitles + Queue
**Goal**: Users can watch any video with subtitles rendered on the TV screen and queue multiple videos to play back-to-back — with progress saved so they can resume from where they stopped
**Depends on**: Phase 3, Phase 5
**Requirements**: SUBT-01, SUBT-02, SUBT-03, SUBT-04, SUBT-05, SUBT-06, SUBT-07, SUBT-08, SUBT-09, QUEUE-01, QUEUE-02, QUEUE-03, QUEUE-04, QUEUE-05, QUEUE-06
**Status**: COMPLETE (2016-03-16)
**Success Criteria** (what must be TRUE):
  1. User can load an SRT, VTT, or ASS subtitle file and see subtitles rendered on the TV screen while casting to Chromecast
  2. User can search OpenSubtitles from within the app and load a result directly without leaving the cast session
  3. User can adjust subtitle timing offset with a slider and see the change reflected on TV in under 1 second
  4. User can change subtitle font size, color, and position and the changes appear on the TV immediately without restarting
  5. User can add multiple videos to a queue and they play back-to-back automatically without interaction
  6. Cast history shows previously watched videos and tapping one resumes from the position where the user stopped
  7. Sleep timer stops casting after the user-set duration and shows a countdown
**Plans:** 5/5 complete

### Phase 7: M3U/IPTV + Local Media
**Goal**: Users can load an IPTV playlist and browse/cast live channels, and cast video or audio files directly from their phone storage
**Depends on**: Phase 3
**Requirements**: IPTV-01, IPTV-02, IPTV-03, IPTV-04, LOCAL-01, LOCAL-02
**Status**: COMPLETE (2016-03-16)
**Success Criteria** (what must be TRUE):
  1. User can load a remote M3U8 playlist URL or a local M3U file and see all channels in a browsable list
  2. User can search and filter channels by name and cast any channel to the TV in under 2 taps
  3. If the M3U playlist includes EPG data (XMLTV), the current and next program is shown alongside each channel
  4. User can browse their phone's video and audio files and cast any of them to the TV
  5. Supported local formats (MP4, MKV, AVI, WebM, MOV, MP3, FLAC) all play correctly on the TV
**Plans:** 3/3 complete

### Phase 8: Gesture Remote + Polish
**Goal**: Users can control their TV using phone gestures as a touchpad and experience the full glassmorphism ambient Now Playing screen — making AirCast feel premium from every angle
**Depends on**: Phase 3
**Requirements**: GEST-01, GEST-02, GEST-03, GEST-04, GEST-05, UI-04
**Status**: COMPLETE (2016-03-16)
**Success Criteria** (what must be TRUE):
  1. Swiping left/right on the gesture touchpad seeks the video on TV in that direction
  2. Swiping up/down controls TV volume
  3. Tapping the touchpad plays/pauses and double-tapping skips forward/backward
  4. A traditional D-pad remote control screen is available as an alternative to gestures
  5. The ambient Now Playing screen shows the current video with glassmorphism effects and all controls while casting
**Plans:** 3/3 complete

---

## v2.0 Phase Details

### Phase 9: Bug Fixes
**Goal**: Known bugs in the existing cast pipeline are eliminated so the v2 infrastructure lands on a stable base
**Depends on**: Nothing (stabilization, no new infrastructure required)
**Requirements**: FIX-01, FIX-02, FIX-03
**Success Criteria** (what must be TRUE):
  1. Typing a URL in the browser bar while a page is loading does not lose or overwrite the user's text mid-input
  2. Tapping play/pause/seek in the bottom sheet control bar responds correctly when the cast session is in a buffering state — no frozen controls or stale state
  3. The DLNA transport status chip (Playing / Paused / Stopped) reflects the actual TV state in real time, not a stale or incorrect value
**Plans:** 2/2 plans complete
Plans:
- [ ] 09-01-PLAN.md — Fix URL bar text sync (select-all on focus, re-sync on unfocus)
- [ ] 09-02-PLAN.md — Fix buffering controls + DLNA transport status display

### Phase 10: Session Resilience
**Goal**: Cast sessions survive temporary WiFi blips and network interruptions without requiring the user to manually reconnect
**Depends on**: Phase 9 (stable cast pipeline)
**Requirements**: SESS-01, SESS-02, SESS-03
**Success Criteria** (what must be TRUE):
  1. A Chromecast session that drops due to a brief WiFi interruption reconnects automatically and resumes playback without user interaction
  2. Chromecast reconnection service is enabled so the cast session can be rejoined from the notification even after the app process is killed
  3. DLNA polling continues gracefully through a temporary network loss — the session recovers and polling resumes when connectivity returns, with no crash or permanent disconnect
**Plans:** 1/1 plans complete
Plans:
- [ ] 10-01-PLAN.md — Chromecast reconnection service + suspended state tracking, DLNA polling retry with exponential backoff

### Phase 11: Proxy Server
**Goal**: The phone acts as a transparent media gateway — cast devices receive phone-proxied URLs so cookies, headers, and HLS segment auth travel with every request
**Depends on**: Phase 9 (stable cast pipeline to integrate with)
**Requirements**: PROXY-01, PROXY-02, PROXY-03, PROXY-04
**Success Criteria** (what must be TRUE):
  1. A video URL from a site that requires session cookies plays correctly on the TV (cookies travel through the proxy, not stripped by the cast device's HTTP client)
  2. HLS streams (.m3u8 + .ts segments) play on the TV via proxy — the phone rewrites manifest URLs to go through itself and relays each segment with the original auth headers
  3. Cast devices (both Chromecast and DLNA) receive `http://PHONE_IP:PORT/proxy/ID/` URLs and never see the raw source URL
  4. Seek on DLNA devices works for MP4 files served through the proxy — the proxy correctly handles HTTP Range requests and returns 206 Partial Content
**Plans:** 2/2 plans complete
Plans:
- [ ] 11-01-PLAN.md — Header caching in BrowserWebViewClient + MediaProxyServer core (OkHttp relay, range support)
- [ ] 11-02-PLAN.md — HLS manifest rewriting + CastViewModel proxy integration

### Phase 12: Enhanced Video Detection
**Goal**: Video detection on streaming sites is aggressive enough to catch what the JS bridge alone misses — MSE-disabled sites fall back to direct URLs, and every HTTP request is inspected for video MIME types
**Depends on**: Phase 11 (DETECT-04 routes detected URLs through proxy — proxy must exist first)
**Requirements**: DETECT-01, DETECT-02, DETECT-03, DETECT-04
**Success Criteria** (what must be TRUE):
  1. On sites that use Media Source Extensions (MSE), disabling `window.MediaSource` causes the site to fall back to a direct MP4 or M3U8 URL that the JS bridge then detects and surfaces as a Cast button
  2. A video MIME type (`video/mp4`, `video/webm`, `application/x-mpegurl`, etc.) appearing in any HTTP response Content-Type triggers detection — even if the JS bridge did not fire
  3. All three detection layers (JS bridge, HTTP intercept, MSE disable) operate simultaneously without duplicate detections or conflicts — a single Cast button appears per video
  4. The URL handed to CastViewModel when the user taps Cast is already a proxied `http://PHONE_IP:PORT/proxy/ID/` URL, not the raw source URL
**Plans:** 1/1 plans complete
Plans:
- [ ] 12-01-PLAN.md — MSE disable + Content-Type HEAD detection + dedup pipeline

### Phase 13: Local Playback
**Goal**: Users without a cast device can watch detected videos directly on their phone using ExoPlayer, and can switch between phone playback and casting mid-video
**Depends on**: Phase 9 (stable existing pipeline)
**Requirements**: PLAY-01, PLAY-02, PLAY-03, PLAY-04
**Success Criteria** (what must be TRUE):
  1. When no cast device is selected, tapping the Cast/Play button opens an in-app ExoPlayer screen and plays the video on the phone
  2. While in the local player, the user can rotate the phone and the video rotates to landscape without restarting or interrupting playback
  3. MP4, MKV, WebM, and HLS streams all play in the local player without a separate format configuration step
  4. A "Cast to TV" button in the local player screen stops local playback and hands the current video position off to the cast pipeline so playback continues on the TV from where the user left off
**Plans:** 2/2 plans complete
Plans:
- [ ] 13-01-PLAN.md — LocalPlayerViewModel + LocalPlayerScreen (ExoPlayer, rotation, format support)
- [ ] 13-02-PLAN.md — Cast handoff wiring (Play on Phone, Cast to TV, position handoff)

### Phase 14: Download Engine
**Goal**: Users can download any detected video or audio file with multi-threaded segmented downloads, pause/resume, and a full download manager UI
**Depends on**: Phase 11 (proxy server provides header relay), Phase 12 (detection feeds download URLs)
**Requirements**: DL-01, DL-02, DL-03, DL-04, DL-05, DL-06, DL-07, DL-08
**Success Criteria** (what must be TRUE):
  1. User can tap "Download" on any detected video and it downloads with visible progress, speed, and ETA
  2. Downloads split into multiple segments that download in parallel — visibly faster than single-threaded
  3. Interrupted download resumes from exact byte position after app restart (no re-download)
  4. Download notification shows progress with pause/cancel controls
  5. Completed downloads appear in a list with open/share actions
**Plans:** 3/3 plans complete
Plans:
- [ ] 14-01-PLAN.md — DownloadEntity + SegmentEntity Room DB schema + migration 3→4 + DI wiring
- [ ] 14-02-PLAN.md — HttpDownloadTask (segmented OkHttp Range downloader) + DownloadRepository + DownloadService foreground service
- [ ] 14-03-PLAN.md — VideoPickerSheet Download option + DownloadDialog + DownloadsScreen + LibraryScreen Downloads tab

### Phase 15: HLS/DASH Downloads
**Goal**: Users can download HLS and DASH streams as single MP4 files with quality selection and encrypted stream support
**Depends on**: Phase 14 (download engine infrastructure)
**Requirements**: HLSDL-01, HLSDL-02, HLSDL-03, HLSDL-04, HLSDL-05
**Success Criteria** (what must be TRUE):
  1. HLS .m3u8 stream downloads all .ts segments and produces a single playable MP4 file
  2. AES-128 encrypted HLS streams decrypt and merge correctly
  3. DASH MPD manifests parse to show available qualities — user picks before download
  4. Segment-level progress visible during HLS/DASH download
**Plans**: 3 plans
Plans:
- [ ] 15-01-PLAN.md — HlsDownloadTask (segment download, AES-128 decrypt, merge)
- [ ] 15-02-PLAN.md — DashDownloadTask (MPD parse, segment download, merge)
- [ ] 15-03-PLAN.md — DownloadRepository routing + quality picker UI + segment progress display

### Phase 16: Smart Ad Blocker
**Goal**: Users can browse streaming sites without ad redirects, popups, or visual ad clutter — while all legitimate site functionality continues to work
**Depends on**: Phase 5 (existing browser)
**Requirements**: ADBLK-01, ADBLK-02, ADBLK-03, ADBLK-04, ADBLK-05
**Success Criteria** (what must be TRUE):
  1. Known ad domains blocked — no redirects or popups on common streaming sites
  2. Cosmetic CSS filters hide ad DOM elements (banners, overlays) visually
  3. Popup/redirect blocker prevents ad-triggered navigation without breaking real links
  4. User can toggle ad blocker per site from browser toolbar
  5. Video players, navigation, and JS functionality work normally with blocker enabled
**Plans**: 3 plans
Plans:
- [ ] 16-01-PLAN.md — AdBlockEngine singleton + domain block list asset + cosmetic filter asset
- [ ] 16-02-PLAN.md — Wire AdBlockEngine into BrowserWebViewClient (domain block + CSS injection + popup block)
- [ ] 16-03-PLAN.md — Per-site toggle: DataStore persistence + ViewModel state + shield icon in toolbar

### Phase 17: Per-Site Settings & Header Caching
**Goal**: The app intelligently adapts to each site — caching headers for proxy relay, allowing custom user agents, and respecting per-site rate limits
**Depends on**: Phase 11 (proxy server uses cached headers)
**Requirements**: SITE-01, SITE-02, SITE-03, SITE-04, SITE-05
**Note**: SITE-01 (header caching) and SITE-02 (proxy replay) shipped in Phase 11. Plans cover SITE-03, SITE-04, SITE-05.
**Success Criteria** (what must be TRUE):
  1. All HTTP request headers from browser are cached per URL and available to proxy/download engine
  2. Casting through proxy replays original browser cookies/referer/auth headers automatically
  3. User can set a custom user agent for specific domains in settings
  4. Per-site download thread count configurable (default + overrides)
  5. Session cookies from WebView auto-attach to proxy and download requests
**Plans**: 3 plans
Plans:
- [ ] 17-01-PLAN.md — SiteSettingsEntity + SiteSettingsDao + Room v4→v5 migration + SiteSettingsRepository + DI wiring
- [ ] 17-02-PLAN.md — Custom UA: bookmark long-press → Site Settings sheet + BrowserWebViewClient UA application (SITE-03)
- [ ] 17-03-PLAN.md — Per-site thread count in DownloadDialog + cookie auto-attach in DownloadRepository (SITE-04, SITE-05)

### Phase 18: ConnectSDK Migration
**Goal**: AirCast discovers and casts to every major smart TV and streaming device — Chromecast, DLNA, Roku, Fire TV, LG WebOS, Samsung — all through one unified protocol layer
**Depends on**: Phase 9 (stable cast pipeline)
**Requirements**: CSDK-01, CSDK-02, CSDK-03, CSDK-04, CSDK-05, CSDK-06
**Success Criteria** (what must be TRUE):
  1. DLNA casting works with ConnectSDK (more robust than UPnPCast) with proper DIDL-Lite metadata
  2. Roku devices discovered and castable via ConnectSDK
  3. Amazon Fire TV devices discovered and castable via ConnectSDK
  4. LG WebOS TVs use native WebOS API instead of generic DLNA
  5. Samsung TVs discoverable via DIAL protocol
  6. Device picker shows protocol badge per device
**Plans**: 4 plans
Plans:
- [ ] 18-01-PLAN.md — ConnectSDK dependency + CastProtocol enum extension + AirCastApp init
- [ ] 18-02-PLAN.md — ConnectSDKProtocol (ICastProtocol wrapper) + CastViewModel dispatch
- [ ] 18-03-PLAN.md — ConnectSDKDiscoverySource + DeviceDiscoveryRepository migration + UPnPCast removal
- [ ] 18-04-PLAN.md — Protocol badge UI in device picker

## Progress

**Execution Order:**
v1.0 complete (phases 1-8). v2.0 phases execute in order:
9 (done) → 10 → 11 → 12 → 13 → 14 → 15 → 16 → 17 → 18

| Phase | Plans Complete | Status | Completed |
|-------|----------------|--------|-----------|
| 1. Foundation | 3/3 | COMPLETE | 2026-03-16 |
| 2. Device Discovery | 5/5 | COMPLETE | 2026-03-16 |
| 3. Chromecast + Foreground Service | 3/3 | COMPLETE | 2026-03-16 |
| 4. DLNA Protocol | 1/1 | COMPLETE | 2026-03-16 |
| 5. Browser + Video Detection | 3/3 | COMPLETE | 2026-03-16 |
| 6. Subtitles + Queue | 5/5 | COMPLETE | 2026-03-16 |
| 7. M3U/IPTV + Local Media | 3/3 | COMPLETE | 2026-03-16 |
| 8. Gesture Remote + Polish | 3/3 | COMPLETE | 2026-03-16 |
| 9. Bug Fixes | 2/2 | COMPLETE | 2026-03-17 |
| 10. Session Resilience | 1/1 | COMPLETE | 2026-03-17 |
| 11. Proxy Server | 2/2 | COMPLETE | 2026-03-17 |
| 12. Enhanced Video Detection | 1/1 | COMPLETE | 2026-03-17 |
| 13. Local Playback | 2/2 | COMPLETE | 2026-03-17 |
| 14. Download Engine | 3/3 | COMPLETE | 2026-03-17 |
| 15. HLS/DASH Downloads | 3/3 | COMPLETE | 2026-03-17 |
| 16. Smart Ad Blocker | 3/3 | COMPLETE | 2026-03-17 |
| 17. Per-Site Settings | 3/3 | Complete    | 2026-03-17 |
| 18. ConnectSDK Migration | 4/4 | Complete   | 2026-03-17 |
