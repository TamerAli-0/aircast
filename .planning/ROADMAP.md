# Roadmap: AirCast

## Overview

AirCast goes from a blank project to a Play Store-ready casting app across 8 phases. The build follows a strict dependency order: foundation and design system first, then device discovery, then casting protocols (Chromecast before DLNA), then the WebView browser that feeds the cast pipeline, then subtitles and queue that complete the playback experience, then M3U/IPTV and local media for the cord-cutting segment, and finally gesture remote and ambient UI polish that elevate AirCast above every competitor.

## Phases

**Phase Numbering:**
- Integer phases (1, 2, 3): Planned milestone work
- Decimal phases (2.1, 2.2): Urgent insertions (marked with INSERTED)

Decimal phases appear between their surrounding integers in numeric order.

- [ ] **Phase 1: Foundation** — Project skeleton, domain models, DI graph, Room DB, theme system, auth + billing wiring
- [ ] **Phase 2: Device Discovery** — SSDP + NSD merged device scan, manual IP fallback, device picker UI
- [ ] **Phase 3: Chromecast + Foreground Service** — Cast session, background casting, media notification
- [ ] **Phase 4: DLNA Protocol** — DLNA cast behind ICastProtocol, MIME types, LG/Sony/Xiaomi compatibility
- [ ] **Phase 5: Browser + Video Detection** — WebView browser, JS injection video detection, PiP, bookmarks
- [ ] **Phase 6: Subtitles + Queue** — Subtitle engine, custom Cast receiver, queue manager, sleep timer, history
- [ ] **Phase 7: M3U/IPTV + Local Media** — M3U playlist import, channel browser, EPG, local file casting
- [ ] **Phase 8: Gesture Remote + Polish** — Gesture touchpad, ambient Now Playing screen, full UI polish

## Phase Details

### Phase 1: Foundation
**Goal**: The project compiles with a working design system, domain models, DI graph, Room DB, and auth/billing wiring — every subsequent phase builds on this without refactoring
**Depends on**: Nothing (first phase)
**Requirements**: UI-01, UI-02, UI-03, UI-05, UI-06, AUTH-01, AUTH-02, AUTH-03, AUTH-04
**Success Criteria** (what must be TRUE):
  1. App launches to a home screen with the glassmorphism dark theme applied and all 4 theme variants switchable from a settings entry
  2. Google Sign-In completes and the account persists across app restarts
  3. Google Play Billing subscription purchase flow completes end-to-end (sandbox) with free/premium tier distinction visible in the UI
  4. All domain models (CastDevice, CastState, MediaItem, SubtitleTrack) exist and are injectable via Hilt with no compile errors
  5. Navigation between all top-level screens (Browser, Devices, Queue, Library, Settings) works with no dead buttons or placeholder screens
**Plans:** 3 plans

Plans:
- [ ] 01-01-PLAN.md — Project scaffold: Gradle modules, Hilt DI, Room DB, Navigation, domain models, 5-screen scaffold
- [ ] 01-02-PLAN.md — Theme engine: 4 glassmorphism variants, Haze blur, frosted glass nav bar, theme picker
- [ ] 01-03-PLAN.md — Auth + billing: Google Sign-In (Credential Manager), Play Billing 8.3.0, tier gating scaffold

### Phase 2: Device Discovery
**Goal**: Users can find every TV and speaker on their network automatically, see a persistent device list, and still cast if auto-discovery fails on their mesh WiFi
**Depends on**: Phase 1
**Requirements**: CAST-01, CAST-03, CAST-05, CAST-06
**Success Criteria** (what must be TRUE):
  1. App auto-scans on open and shows Chromecast and DLNA devices within 5 seconds on a standard home network
  2. Tapping a device selects it and the selection persists across app restarts (last-used device remembered)
  3. User can manually enter a device IP address and the device appears in the list as if discovered
  4. Device list updates when a new device is powered on without requiring a manual refresh
**Plans:** 5 plans

Plans:
- [ ] 02-01-PLAN.md — Foundation: CastDevice model update, PreferencesRepository selectedDevice keys, UPnPCast dependency, multicast permissions
- [ ] 02-02-PLAN.md — Discovery sources: NsdDiscoverySource (callbackFlow + NsdManager) and SsdpDiscoverySource (UPnPCast)
- [ ] 02-03-PLAN.md — DeviceDiscoveryRepository: merged scan, MulticastLock lifecycle, 30s DLNA repeat, keep-alive pings, auto-reconnect
- [ ] 02-04-PLAN.md — ViewModel + UI: DevicesViewModel, DevicesScreen with type filter and manual IP sheet, AirCastApp DLNACast.init
- [ ] 02-05-PLAN.md — Human verify: install APK, confirm scan, selection, persistence, manual IP, type filter

### Phase 3: Chromecast + Foreground Service
**Goal**: Users can cast a video URL to a Chromecast device and the cast session keeps playing when the phone screen turns off, the app is backgrounded, or the user switches apps
**Depends on**: Phase 2
**Requirements**: CAST-02, CAST-07, CAST-08
**Success Criteria** (what must be TRUE):
  1. User can enter a direct video URL, select a Chromecast device, and the video starts playing on the TV with play/pause/seek controls on the phone
  2. Cast session continues playing after the user locks their phone screen
  3. A media notification appears showing the current video with play/pause/stop controls that work from the notification shade
  4. Cast session survives the user switching to another app and returning
  5. App handles gracefully when launched on a device without Google Play Services (no crash, Chromecast UI hidden)
**Plans:** 3 plans

Plans:
- [ ] 03-01-PLAN.md — Cast backend: media3-cast dep, manifest plumbing, ICastProtocol, CastPlaybackService, CastRepository, CastModule
- [ ] 03-02-PLAN.md — Cast wiring: ChromecastProtocol, CastViewModel, BrowserScreen URL-to-cast integration + MediaRouteButton
- [ ] 03-03-PLAN.md — Cast control screen: CastControlScreen UI, CastControlRoute navigation, play/pause/seek/stop, human verify

### Phase 4: DLNA Protocol
**Goal**: Users with LG, Sony, Xiaomi, or other DLNA-capable smart TVs can cast video URLs the same way they cast to Chromecast
**Depends on**: Phase 3
**Requirements**: CAST-04
**Success Criteria** (what must be TRUE):
  1. User can cast a video URL to a DLNA smart TV (LG WebOS, Sony Bravia, or Xiaomi TV) with the same play/pause/seek controls as Chromecast
  2. DLNA device responds correctly to MIME type headers for MP4, MKV, WebM, and HLS streams
  3. Device picker correctly distinguishes Chromecast devices from DLNA devices and routes to the correct protocol automatically
  4. Compatibility note for Samsung 2019+ TVs is visible in the UI (use Chromecast instead)
**Plans:** 1 plan

Plans:
- [ ] 04-01-PLAN.md — DlnaProtocol + device cache + CastViewModel dispatch + Samsung warning

### Phase 5: Browser + Video Detection
**Goal**: Users can browse any website in the built-in browser and cast detected videos to their TV without leaving the app — including videos loaded by JavaScript
**Depends on**: Phase 3 (cast pipeline must exist to cast detected URLs)
**Requirements**: BROW-01, BROW-02, BROW-03, BROW-04, BROW-05, BROW-06
**Success Criteria** (what must be TRUE):
  1. User can navigate to any website using the URL bar and browser controls (back/forward/refresh)
  2. A "Cast" button appears on screen when a video URL is detected on the current page — including videos loaded via XHR/fetch or JavaScript
  3. Tapping the Cast button immediately starts casting the detected video to the selected device
  4. User can bookmark a site and access it from a bookmarks list in under 2 taps
  5. Browser history shows previously visited pages with real titles and URLs
  6. User can enter Picture-in-Picture mode while casting so they can browse for the next video while the current one plays
**Plans:** 3 plans

Plans:
- [ ] 05-01-PLAN.md — webkit dep, BrowserViewModel (URL state, history, bookmarks, detection bridge), full WebView BrowserScreen
- [ ] 05-02-PLAN.md — video_detector.js raw asset, BrowserWebViewClient (shouldInterceptRequest), two-layer detection wired into AndroidView
- [ ] 05-03-PLAN.md — FloatingCastBar FAB (AnimatedVisibility + badge), PiP manifest flags, MainActivity PiP lifecycle, human verify

### Phase 6: Subtitles + Queue
**Goal**: Users can watch any video with subtitles rendered on the TV screen and queue multiple videos to play back-to-back — with progress saved so they can resume from where they stopped
**Depends on**: Phase 3 (Chromecast MediaTrack path), Phase 5 (source pages for next-episode detection)
**Requirements**: SUBT-01, SUBT-02, SUBT-03, SUBT-04, SUBT-05, SUBT-06, SUBT-07, SUBT-08, SUBT-09, QUEUE-01, QUEUE-02, QUEUE-03, QUEUE-04, QUEUE-05, QUEUE-06
**Success Criteria** (what must be TRUE):
  1. User can load an SRT, VTT, or ASS subtitle file and see subtitles rendered on the TV screen while casting to Chromecast
  2. User can search OpenSubtitles from within the app and load a result directly without leaving the cast session
  3. User can adjust subtitle timing offset with a slider and see the change reflected on TV in under 1 second
  4. User can change subtitle font size, color, and position and the changes appear on the TV immediately without restarting
  5. User can add multiple videos to a queue and they play back-to-back automatically without interaction
  6. Cast history shows previously watched videos and tapping one resumes from the position where the user stopped
  7. Sleep timer stops casting after the user-set duration and shows a countdown
**Plans:** 5 plans

Plans:
- [ ] 06-01-PLAN.md — Custom Cast receiver WebApp: receiver.html on GitHub Pages, SubtitleChannel, CastOptionsProvider with CAST_APP_ID, NanoHTTPD dep
- [ ] 06-02-PLAN.md — Subtitle engine: SubtitleParser (SRT/VTT/ASS), SubtitleSyncEngine, SubtitleCue + SubtitleStyle models, unit tests
- [ ] 06-03-PLAN.md — Subtitle delivery: SubtitleFileServer (NanoHTTPD), OpenSubtitlesClient, SubtitleRepository, SubtitleViewModel, SubtitlePanel bottom sheet
- [ ] 06-04-PLAN.md — Queue manager: QueueRepository (StateFlow), QueueManager (auto-advance), QueueViewModel, QueueScreen (full LazyColumn with swipe-delete)
- [ ] 06-05-PLAN.md — History + sleep timer: HistoryDao resume queries, SleepTimerManager, LibraryScreen history, sleep timer UI in CastControlScreen

### Phase 7: M3U/IPTV + Local Media
**Goal**: Users can load an IPTV playlist and browse/cast live channels, and cast video or audio files directly from their phone storage
**Depends on**: Phase 3 (cast pipeline)
**Requirements**: IPTV-01, IPTV-02, IPTV-03, IPTV-04, LOCAL-01, LOCAL-02
**Success Criteria** (what must be TRUE):
  1. User can load a remote M3U8 playlist URL or a local M3U file and see all channels in a browsable list
  2. User can search and filter channels by name and cast any channel to the TV in under 2 taps
  3. If the M3U playlist includes EPG data (XMLTV), the current and next program is shown alongside each channel
  4. User can browse their phone's video and audio files and cast any of them to the TV
  5. Supported local formats (MP4, MKV, AVI, WebM, MOV, MP3, FLAC) all play correctly on the TV
**Plans:** 3 plans

Plans:
- [ ] 07-01-PLAN.md — Room v2 migration, streaming M3U parser, XMLTV EPG parser, IptvRepository + IptvViewModel, unit tests
- [ ] 07-02-PLAN.md — Channel browser UI: IptvScreen (playlist list + channel browser + search/filter/EPG), LibraryScreen 3-tab expansion
- [ ] 07-03-PLAN.md — Local media: LocalMediaServer (HTTP 206), MediaStore browser, permission handling, LocalMediaScreen, MimeTypeTest

### Phase 8: Gesture Remote + Polish
**Goal**: Users can control their TV using phone gestures as a touchpad and experience the full glassmorphism ambient Now Playing screen — making AirCast feel premium from every angle
**Depends on**: Phase 3 (active cast session required for gesture control)
**Requirements**: GEST-01, GEST-02, GEST-03, GEST-04, GEST-05, UI-04
**Success Criteria** (what must be TRUE):
  1. Swiping left/right on the gesture touchpad seeks the video on TV in that direction
  2. Swiping up/down controls TV volume
  3. Tapping the touchpad plays/pauses and double-tapping skips forward/backward
  4. A traditional D-pad remote control screen is available as an alternative to gestures
  5. The ambient Now Playing screen shows the current video with glassmorphism effects and all controls while casting
**Plans:** 3 plans

Plans:
- [ ] 08-01-PLAN.md — Protocol + ViewModel layer: ICastProtocol setVolume/getVolume, ChromecastProtocol + DlnaProtocol implementations, CastViewModel seekRelative/setVolume/position tick, palette dep
- [ ] 08-02-PLAN.md — Gesture touchpad + D-pad remote: GestureTouchpad (3 pointerInput blocks), RemoteScreen, RemoteRoute navigation wiring
- [ ] 08-03-PLAN.md — Ambient Now Playing: CastControlScreen full rewrite with blurred artwork, Palette dominant color, GestureTouchpad center, glass controls panel, human verify

## Progress

**Execution Order:**
Phases execute in numeric order: 1 → 2 → 3 → 4 → 5 → 6 → 7 → 8

| Phase | Plans Complete | Status | Completed |
|-------|----------------|--------|-----------|
| 1. Foundation | 3/3 | COMPLETE | 2026-03-16 |
| 2. Device Discovery | 0/5 | Not started | - |
| 3. Chromecast + Foreground Service | 0/3 | Not started | - |
| 4. DLNA Protocol | 0/1 | Not started | - |
| 5. Browser + Video Detection | 0/3 | Not started | - |
| 6. Subtitles + Queue | 0/5 | Not started | - |
| 7. M3U/IPTV + Local Media | 0/3 | Not started | - |
| 8. Gesture Remote + Polish | 0/3 | Not started | - |

### Phase 9: Smart Library + Site Folders
**Goal**: Users can organize their streaming sites into folders with movie/show cards showing episode progress, tap to resume watching, and auto-save progress intelligently
**Depends on**: Phase 5, Phase 6
**Requirements**: LIB-01, LIB-02, LIB-03, LIB-04, LIB-05
**Success Criteria** (what must be TRUE):
  1. User can create folders and save sites as cards with poster images
  2. Each card shows episodes with individual progress bars
  3. Tapping an episode opens it in WebView, auto-extracts video URL, and starts casting
  4. Progress auto-saves on pause/stop/exit (not on every frame)
  5. User can see "Continue Watching" section on home screen with most recent shows
**Plans**: TBD

Plans:
- [ ] 09-01: Site folder data model — Room entities, folder/site/episode schema, progress tracking
- [ ] 09-02: Smart progress auto-save — save on pause/stop/backgrounding, debounced (not every tick)
- [ ] 09-03: Folder UI — FolderScreen, SiteCard with poster, EpisodeList with progress bars, "Continue Watching"

### Phase 10: WebView Ad Blocker
**Goal**: Users can browse sites without being redirected by ads or hit with popups, while all legitimate site functionality continues to work
**Depends on**: Phase 5
**Requirements**: ADBK-01, ADBK-02
**Success Criteria** (what must be TRUE):
  1. Known ad domains are blocked (no redirects, no popups)
  2. Legitimate site JS, buttons, navigation, and video players continue to work
  3. User can toggle the blocker on/off per site if needed
**Plans**: TBD

Plans:
- [ ] 10-01: Ad blocker engine — domain blocklist, WebViewClient shouldInterceptRequest filtering, popup blocker, per-site toggle

### Phase 11: Notification Controls + Subtitle Storage
**Goal**: Users get full media controls in the notification (including seek) and a clean subtitle download folder on their device
**Depends on**: Phase 3, Phase 6
**Requirements**: NOTIF-01, STOR-01, STOR-02
**Success Criteria** (what must be TRUE):
  1. Media notification has seek forward/backward buttons (not just play/pause/stop)
  2. First launch asks user where to save subtitles and creates organized folder structure
  3. Downloaded subtitles are saved organized by show/movie name
**Plans**: TBD

Plans:
- [ ] 11-01: Notification seek buttons — MediaSession CommandButtons for skip forward/backward
- [ ] 11-02: Subtitle storage setup — first-launch folder picker, organized download structure
