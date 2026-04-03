# Requirements: AirCast v3.0

**Defined:** 2026-04-03
**Core Value:** Cast or download any video from any website to any screen, on any device, with zero friction.

## v1 Requirements

### Browser Engine

- [ ] **BROW-01**: Replace Android WebView with GeckoView — no GPU crashes on any device (Mali, Adreno, PowerVR)
- [ ] **BROW-02**: Video detection via bundled WebExtension (webRequest.onBeforeRequest) — detect HLS/DASH/MP4/WebM
- [ ] **BROW-03**: Ad blocker at engine level (GeckoView ContentBlocking + WebExtension) — global toggle synced with Settings
- [ ] **BROW-04**: Basic browser features: URL bar, back/forward, refresh, bookmarks, history
- [ ] **BROW-05**: Desktop mode toggle in toolbar
- [ ] **BROW-06**: Browser feels fast and responsive on budget devices (Infinix X6833B baseline)

### Code Quality

- [x] **CODE-01**: Split BrowserScreen.kt (700+ lines) into composable sub-files
- [ ] **CODE-02**: Decompose CastViewModel (556 lines, 14 deps) into thin ViewModel + injected managers
- [x] **CODE-03**: Extract HeaderStore singleton from BrowserWebViewClient — break UI→data layer coupling
- [x] **CODE-04**: Convert all preferences `.first()` calls to `.stateIn()` flows — settings sync instantly everywhere
- [ ] **CODE-05**: Split DownloadRepository into scheduler + task runner

### Settings Sync

- [ ] **SYNC-01**: Every Settings toggle reflects in UI icons instantly (shield, desktop mode, etc.)
- [ ] **SYNC-02**: Download folder, segment count, max concurrent, WiFi-only all read by DownloadRepository
- [ ] **SYNC-03**: Auto-connect, auto-resume, skip interval all verified working end-to-end
- [ ] **SYNC-04**: MSE disable, proxy toggle, subtitle language all verified working

### Bug Fixes

- [ ] **FIX-01**: Cast bar never shows without an active cast session
- [ ] **FIX-02**: Ad blocker shield is global toggle — on/off for all sites, synced with Settings
- [ ] **FIX-03**: WebView casting works (proxy sends correct Referer + cookies)
- [ ] **FIX-04**: Downloads: delete from list, delete file, cancel, clear completed all work
- [ ] **FIX-05**: Completed downloads don't show progress bars
- [ ] **FIX-06**: Video picker shows clean cards (one per video) not 3 rows per video

### UI Overhaul

- [ ] **UI-01**: Unified Library screen — vertical scroll with sections (Continue Watching, Downloads, Local Media, IPTV, NAS), no tabs
- [ ] **UI-02**: Dynamic color theme (Android 12+ wallpaper-based) with fallback
- [ ] **UI-03**: Pure Black AMOLED theme option
- [ ] **UI-04**: Animated expand/collapse on all expandable UI elements
- [ ] **UI-05**: Status alert cards in browser (ad blocker off, desktop mode on)
- [ ] **UI-06**: Download filter chips (All / Active / Done / Failed) with animated checkmark
- [ ] **UI-07**: Live Status Strip above nav bar — shows download progress/speed across all screens
- [ ] **UI-08**: Transparent nav bar (edge-to-edge feel)

### Casting

- [ ] **CAST-01**: Dual health check for cast sessions (CastSession.isConnected + RemoteMediaClient.getMediaStatus != null)
- [ ] **CAST-02**: Device discovery fast — devices appear within 2-3 seconds
- [ ] **CAST-03**: Queue auto-advance works without race conditions

### Downloads

- [ ] **DL-01**: Download dialog shows file size estimate + editable segments (defaults from Settings)
- [ ] **DL-02**: TS-to-MP4 conversion after HLS downloads (users can't play .ts files)
- [ ] **DL-03**: Progress notification with pause/cancel actions (rate-limited, not spammy)
- [ ] **DL-04**: WiFi-only mode queues downloads with "Waiting for WiFi" message

### Play Store Readiness

- [ ] **STORE-01**: R8/ProGuard obfuscation with tested release APK (Media3 keep rules verified)
- [ ] **STORE-02**: Android 14+ foreground service type declarations (dataSync, mediaPlayback, connectedDevice)
- [ ] **STORE-03**: Crash-free on budget + flagship devices
- [ ] **STORE-04**: No hardcoded streaming site URLs — user navigates to their own sites
- [ ] **STORE-05**: Privacy policy + store listing emphasizes "casting" not "downloading"

### Manual Test Matrix

- [ ] **TEST-01**: Every casting path tested (Chromecast, DLNA) with proxy on/off
- [ ] **TEST-02**: Every download path tested (HTTP multi-segment, HLS, DASH) — pause, resume, cancel
- [ ] **TEST-03**: Every settings toggle verified working end-to-end
- [ ] **TEST-04**: R8 release build tested with all features
- [ ] **TEST-05**: Budget device (Infinix) + flagship (if available) tested

## v2 Requirements

### Post-Launch Features

- **POST-01**: Web receiver (phone as localhost server, any browser as receiver)
- **POST-02**: WiFi Direct fallback (no router needed)
- **POST-03**: Multi-screen casting (serve to multiple receivers)
- **POST-04**: 4-digit code pairing via aircast.app/go domain
- **POST-05**: Batch download (detect all videos on a playlist page)
- **POST-06**: Download scheduler (off-peak/WiFi-only scheduling)
- **POST-07**: Tabs (multiple browser tabs)
- **POST-08**: Incognito mode
- **POST-09**: Speed dial / most visited on new tab

## Out of Scope

| Feature | Reason |
|---------|--------|
| Social media extractors | DMCA lawsuit risk — Google removes apps targeting YouTube/Instagram by name |
| Screen mirroring | Play Store cracking down on scam cast apps. GPU-intensive, drains battery. |
| VPN / proxy service | Scope creep, separate Play Store policies |
| Torrent client | Google periodically purges torrent apps from Play Store |
| AI-powered features | Buzzword, no real value. Fast reliable detection IS what users want. |
| Cloud sync / accounts | Requires backend infrastructure, overkill for v3.0 |
| Per-site ad blocker rules | UX complexity for marginal benefit. Global toggle is enough. |

## Traceability

| Requirement | Phase | Status |
|-------------|-------|--------|
| (To be filled by roadmap) | | |

**Coverage:**
- v1 requirements: 37 total
- Mapped to phases: 0
- Unmapped: 37

---
*Requirements defined: 2026-04-03*
*Last updated: 2026-04-03 after research synthesis*
