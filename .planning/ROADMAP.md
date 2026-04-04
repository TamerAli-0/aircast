# Roadmap: AirCast v3.0

**Created:** 2026-04-03
**Phases:** 7
**Requirements:** 37 mapped

## Phase Overview

| # | Phase | Goal | Requirements | Success Criteria |
|---|-------|------|--------------|------------------|
| 1 | 3/3 | Complete   | 2026-04-03 | 5 | 2/2 | Complete   | 2026-04-04 | Complete   | 2026-04-04 | 10 |
| 3 | 3/3 | Complete   | 2026-04-04 | 8 |
| 4 | 3/3 | Complete   | 2026-04-04 | 4 |
| 5 | Video Detection & Ad Blocker | WebExtension-based detection + engine-level ad blocking | BROW-02, BROW-03 | 2 |
| 6 | 3/3 | Complete   | 2026-04-04 | 7 | 2/3 | In Progress|  | R8, foreground service types, release testing, manual test matrix | STORE-01..05, TEST-01..05 | 10 |

## Phase Details

### Phase 1: Code Cleanup
**Goal:** Restructure the codebase to senior-level quality so all subsequent phases work with clean, maintainable code.

**Requirements:** CODE-01, CODE-02, CODE-03, CODE-04, CODE-05

**Why first:** Every other phase touches these files. Cleaning them first means less merge pain and fewer bugs introduced by working in bloated god-objects.

**Success Criteria:**
1. BrowserScreen.kt split into 4+ composable files (toolbar, webview, sheets, fab) — no file over 250 lines
2. CastViewModel decomposed: thin ViewModel + CastSessionCoordinator + PlaybackManager — no class over 200 lines
3. HeaderStore singleton exists in `data/` package — no UI-layer imports in DownloadRepository or MediaProxyServer
4. Every preference read uses `.stateIn()` Flow collection, zero `.first()` calls on preferences
5. DownloadRepository split into DownloadScheduler + DownloadTaskRunner

---

### Phase 2: Bug Sweep & Settings Sync
**Goal:** Fix every known bug and wire every settings toggle end-to-end. App should feel "complete" — nothing broken, nothing disconnected.

**Requirements:** FIX-01, FIX-02, FIX-03, FIX-04, FIX-05, FIX-06, SYNC-01, SYNC-02, SYNC-03, SYNC-04

**Why second:** Bugs are easier to fix in clean code. After Phase 1, the split files make each fix isolated and testable.

**Success Criteria:**
1. Cast bar only shows during active cast (PlaybackPositionTracker + CastViewModel verified)
2. Shield icon reflects global ad blocker state, synced with Settings toggle
3. WebView casting sends correct Referer + cookies via proxy — test on 3 streaming sites
4. Downloads: delete from list, delete file, cancel active, clear completed — all work
5. Video picker shows one card per video with Cast/Play/Save buttons
6. Every Settings toggle change reflects immediately in the corresponding feature and UI icon
7. Download folder, segments, max concurrent, WiFi-only all read from preferences
8. Auto-connect, auto-resume, skip interval verified working
9. MSE disable, proxy toggle, subtitle language verified working
10. No stale state anywhere — toggling back and forth 5 times produces correct state every time

**Plans:** 4/4 plans complete

Plans:
- [ ] 02-01-PLAN.md — Fix cast bar (FIX-01), shield icon description (FIX-02), video dedup (FIX-06) + 3 test files
- [ ] 02-02-PLAN.md — Wire download prefs into DownloadViewModel (SYNC-02), fix enqueueStream concurrency + folderUri (FIX-04, FIX-05)
- [ ] 02-03-PLAN.md — Wire skip interval + auto-resume + auto-connect + desktop mode icon (SYNC-01, SYNC-03)
- [ ] 02-04-PLAN.md — Fix subtitle language reactive Flow (SYNC-04), audit MSE/proxy chains (FIX-03 manual test)

---

### Phase 3: UI Overhaul
**Goal:** Transform the app from "functional prototype" to "Play Store premium." Dynamic themes, AMOLED black, unified Library, animations, status strip.

**Requirements:** UI-01, UI-02, UI-03, UI-04, UI-05, UI-06, UI-07, UI-08

**Why third:** UI changes are high-risk for regressions. Doing them after bugs are fixed means we start from a stable baseline.

**Success Criteria:**
1. Library is one vertical scroll with sections: Continue Watching, Downloads (with progress), Local Media, IPTV, NAS — each with horizontal carousel and "See All"
2. 6 theme options work: System Dynamic, Electric Cyan, Violet Pulse, Amber Fire, Neon Mint, Pure Black
3. Pure Black theme shows true #000000 backgrounds on AMOLED
4. All expandable sections animate with expandIn/shrinkOut (settings, video picker, device details)
5. Status alert cards show in browser when ad blocker is off or desktop mode is on
6. Download filter chips (All/Active/Done/Failed) filter the list with animated checkmark
7. Live Status Strip shows above nav bar when downloads are active — tapping navigates to downloads
8. Nav bar is semi-transparent with content visible underneath

**Plans:** 3/3 plans complete

Plans:
- [ ] 03-01-PLAN.md — Inter typography upgrade + ThemePicker extraction (UI-02, UI-03)
- [ ] 03-02-PLAN.md — Library redesign: LazyColumn sections + MediaCard composables (UI-01)
- [ ] 03-03-PLAN.md — Settings expandIn/shrinkOut animations + status alert copy fix + test scaffolds (UI-04, UI-05, UI-06, UI-07, UI-08)

---

### Phase 4: GeckoView Integration
**Goal:** Replace Android WebView with GeckoView. App browses the web using Mozilla's engine with GPU isolation — no crashes on any device.

**Requirements:** BROW-01, BROW-04, BROW-05, BROW-06

**Why fourth:** This is the highest-risk change. By this point, code is clean (Phase 1), bugs are fixed (Phase 2), and UI is polished (Phase 3). We're swapping the engine in a stable app, not a broken one.

**Success Criteria:**
1. GeckoView renders web pages — URL navigation, back/forward, refresh all work
2. No Mali BAD_ALLOC errors on Infinix X6833B (budget Mali GPU)
3. Scrolling is smooth — no software rendering sluggishness
4. Bookmarks and history work with GeckoView (may need adapter)

**Plans:** 3/3 plans complete

Plans:
- [ ] 04-01-PLAN.md — Mozilla Maven + GeckoView dep + GeckoRuntimeHolder + GeckoModule (BROW-01, BROW-06)
- [ ] 04-02-PLAN.md — GeckoSessionAdapter + GeckoWebView composable + desktop mode (BROW-01, BROW-04, BROW-05, BROW-06)
- [ ] 04-03-PLAN.md — BrowserScreen cutover to GeckoWebView, delete CastWebView + BrowserWebViewClient, build verify (BROW-01, BROW-04, BROW-05, BROW-06)

---

### Phase 5: Video Detection & Ad Blocker
**Goal:** Build the bundled WebExtension that detects video URLs and blocks ads at the engine level. This restores the core value prop after the engine swap.

**Requirements:** BROW-02, BROW-03

**Why fifth:** Depends on GeckoView being integrated (Phase 4). Can't build a WebExtension without the engine running.

**Success Criteria:**
1. WebExtension detects HLS (.m3u8), DASH (.mpd), MP4, WebM URLs via webRequest.onBeforeRequest
2. Detected URLs appear in the FAB with badge count — tapping opens the video picker
3. Ad blocker uses GeckoView ContentBlocking API + WebExtension blocking — 92K domain list active
4. Ad blocker toggle in toolbar and Settings are synced

**Plans:** 2/2 plans complete

Plans:
- [ ] 05-01-PLAN.md — Extension assets (manifest.json, background.js, blocked_domains.json) + AdBlockEngineTest + ExtensionManifestTest (BROW-02, BROW-03)
- [ ] 05-02-PLAN.md — GeckoRuntimeHolder: ensureBuiltIn + ContentBlocking + message delegate; BrowserViewModel: videoDetectedCallback + toggleAdBlock wiring (BROW-02, BROW-03)

---

### Phase 6: Casting & Downloads Hardening
**Goal:** Ensure casting and downloading work reliably end-to-end. No silent failures, no ghost sessions, no broken downloads.

**Requirements:** CAST-01, CAST-02, CAST-03, DL-01, DL-02, DL-03, DL-04

**Why sixth:** With the new browser engine (Phases 4-5) providing video URLs, we now harden the pipeline from detection → cast/download → completion.

**Success Criteria:**
1. Cast sessions use dual health check — no ghost "Now Casting" state
2. Devices appear within 2-3 seconds of opening Devices screen
3. Queue auto-advance plays next video without race conditions
4. Download dialog shows file size + editable segment count (from Settings default)
5. HLS downloads produce .mp4 files (TS segments merged + remuxed)
6. Download notification shows progress with Pause/Cancel actions, updates max 1/sec
7. WiFi-only enabled → downloads on mobile data show "Waiting for WiFi"

**Plans:** 3/3 plans complete

Plans:
- [ ] 06-01-PLAN.md — CAST-01 audit + CastBarVisibilityTest + CAST-03 isAdvancing guard + QueueManagerTest update (CAST-01, CAST-02, CAST-03)
- [ ] 06-02-PLAN.md — DL-01 file size in DownloadDialog + DL-04 Waiting for WiFi label (DL-01, DL-04)
- [ ] 06-03-PLAN.md — DL-02 TS-to-MP4 remux in DownloadTaskRunner + DL-03 notification rate gate (DL-02, DL-03)

---

### Phase 7: Play Store Launch
**Goal:** R8 obfuscation, release build testing, foreground service compliance, manual test matrix on physical devices. Ready to submit.

**Requirements:** STORE-01, STORE-02, STORE-03, STORE-04, STORE-05, TEST-01, TEST-02, TEST-03, TEST-04, TEST-05

**Why last:** Everything must work before we test. R8 can break things that work in debug. This phase catches the final issues.

**Success Criteria:**
1. R8-minified release APK runs all features without crashes (Media3 keep rules applied)
2. AndroidManifest declares foreground service types: dataSync, mediaPlayback, connectedDevice
3. No crashes on budget device (Infinix) through full test matrix
4. No hardcoded streaming site URLs anywhere in code
5. Store listing ready: title, description, screenshots, privacy policy — emphasizes "casting"
6. Every casting path tested (Chromecast + DLNA, proxy on/off)
7. Every download path tested (HTTP segments, HLS, DASH — pause, resume, cancel, retry)
8. Every settings toggle verified in release build
9. Release APK tested on budget device (Infinix X6833B)
10. Zero known P0 bugs remaining

**Plans:** 2/3 plans executed

Plans:
- [ ] 07-01-PLAN.md — Enable R8 + complete proguard keep rules + connectedDevice foreground service type + STORE-04 URL audit (STORE-01, STORE-02, STORE-04)
- [ ] 07-02-PLAN.md — Store listing copy (title, descriptions, screenshot spec) + privacy policy text (STORE-05)
- [ ] 07-03-PLAN.md — Build release APK + install on device + full manual test matrix checkpoint (STORE-03, TEST-01, TEST-02, TEST-03, TEST-04, TEST-05)

## Requirement Traceability

| Requirement | Phase | Status |
|-------------|-------|--------|
| CODE-01 | 1 | Pending |
| CODE-02 | 1 | Pending |
| CODE-03 | 1 | Pending |
| CODE-04 | 1 | Pending |
| CODE-05 | 1 | Pending |
| FIX-01 | 2 | Pending |
| FIX-02 | 2 | Pending |
| FIX-03 | 2 | Pending |
| FIX-04 | 2 | Pending |
| FIX-05 | 2 | Pending |
| FIX-06 | 2 | Pending |
| SYNC-01 | 2 | Pending |
| SYNC-02 | 2 | Pending |
| SYNC-03 | 2 | Pending |
| SYNC-04 | 2 | Pending |
| UI-01 | 3 | Pending |
| UI-02 | 3 | Pending |
| UI-03 | 3 | Pending |
| UI-04 | 3 | Pending |
| UI-05 | 3 | Pending |
| UI-06 | 3 | Pending |
| UI-07 | 3 | Pending |
| UI-08 | 3 | Pending |
| BROW-01 | 4 | Pending |
| BROW-04 | 4 | Pending |
| BROW-05 | 4 | Pending |
| BROW-06 | 4 | Pending |
| BROW-02 | 5 | Pending |
| BROW-03 | 5 | Pending |
| CAST-01 | 6 | Pending |
| CAST-02 | 6 | Pending |
| CAST-03 | 6 | Pending |
| DL-01 | 6 | Pending |
| DL-02 | 6 | Pending |
| DL-03 | 6 | Pending |
| DL-04 | 6 | Pending |
| STORE-01 | 7 | Pending |
| STORE-02 | 7 | Pending |
| STORE-03 | 7 | Pending |
| STORE-04 | 7 | Pending |
| STORE-05 | 7 | Pending |
| TEST-01 | 7 | Pending |
| TEST-02 | 7 | Pending |
| TEST-03 | 7 | Pending |
| TEST-04 | 7 | Pending |
| TEST-05 | 7 | Pending |

**Coverage:**
- v1 requirements: 37 total
- Mapped to phases: 37
- Unmapped: 0 ✓

---
*Roadmap created: 2026-04-03*
