# AirCast v3.0 — Production-Ready

## What This Is

AirCast is an Android app that combines video casting (Chromecast, DLNA, AirPlay), downloading (multi-segment, HLS/DASH), and in-app browsing into one app. It's the only app on the Play Store that does all three. Built for every Android user — budget Infinix to flagship Samsung — the app must feel fast, responsive, and complete on every device.

## Core Value

Cast or download any video from any website to any screen, on any device, with zero friction. If the user finds a video, the app handles the rest — no matter the phone, the TV, or the connection.

## Requirements

### Validated

- Browser with ad blocker, video detection, bookmark/history
- Device discovery (NSD + SSDP) with manual IP entry
- DLNA + Chromecast casting with proxy server
- Multi-segment download engine (1-32 segments, pause/resume)
- HLS/DASH stream downloads with AES-128 decryption
- Local video playback (ExoPlayer, rotation, cast handoff)
- Settings screen with theme picker, download config, player config
- Queue management with sleep timer
- Subtitle support (auto-search, file import, SRT/VTT/ASS)
- IPTV (M3U parser, EPG, channel browser)
- Gesture remote control for cast sessions

### Active

- [ ] Replace Android WebView with a browser engine that works on ALL GPUs — no Mali BAD_ALLOC, smooth on budget and flagship devices alike. Must be unique, not a knockoff of existing casting apps.
- [ ] Full UI overhaul — Library redesigned as unified vertical scroll (no tabs), video picker as clean cards, dynamic color themes, AMOLED pure black theme, animated expand/collapse, status alert cards, download filter chips, live status strip
- [ ] Settings sync — every toggle reflects instantly across the entire app. Shield icon, settings page, and feature behavior all in lockstep. No race conditions, no stale state.
- [ ] Code architecture audit — split bloated Kotlin files, proper package structure, extract shared logic, senior-level code quality
- [ ] Bug sweep — fix every known issue: cast bar showing without session, ad blocker toggle behavior, download settings not wired, WebView casting failures, incomplete download management
- [ ] Manual test matrix — every feature verified working on device with logcat evidence
- [ ] Play Store readiness — R8/ProGuard obfuscation, crash-free, proper error handling, store listing assets

### Out of Scope

- Social media video extractors (Instagram/TikTok/Facebook) — DMCA lawsuit risk
- Web receiver / WiFi Direct / multi-screen casting — post-launch feature (documented in memory)
- iOS version — Android only for now
- Subscription/payment integration testing — billing code exists but not priority for v3.0 launch

## Context

- **Test device:** Infinix X6833B (Android 14, Mali GPU, 8GB RAM) — budget chipset, worst-case scenario for GPU
- **TV:** Xiaomi Mi TV Box (Chromecast + DLNA)
- **Competitor intel:** WVC (50M+ downloads) and 1DM (66M+ downloads) fully reverse-engineered. 6 deobfuscation docs in `.planning-v2-archive/`
- **Known GPU issue:** Android WebView + Jetpack Compose both use GPU (Skia + Chromium). On Mali GPUs, this causes BAD_ALLOC crashes. HARDWARE, SOFTWARE, and NONE layer types all tested — SOFTWARE is stable but sluggish, HARDWARE and NONE crash. A different browser engine is required.
- **Code state:** 100 Kotlin files, all features built but many untested. Some files are bloated (BrowserScreen.kt 700+ lines). Settings save to DataStore but several features don't read from it. Ad blocker has 92K domains (StevenBlack list).
- **Build config:** Kotlin 2.2.21, AGP 8.7.3, KSP, Hilt, Compose, Media3, compileSdk 35, minSdk 26

## Constraints

- **GPU compatibility**: Must work on Mali (budget MediaTek), Adreno (Qualcomm), Mali-G (Samsung). No GPU-specific code paths — one solution for all.
- **APK size**: Keep under 60MB if possible. GeckoView adds ~30MB — acceptable if it solves the GPU problem.
- **minSdk 26**: Android 8.0+ (covers 95%+ of active devices)
- **No build without permission**: Never run gradle build or adb install without Tamer explicitly saying to. Gradle daemons heat up the laptop.

## Key Decisions

| Decision | Rationale | Outcome |
|----------|-----------|---------|
| Replace WebView with alternative engine | Mali BAD_ALLOC unsolvable with Android WebView + Compose | — Pending (research needed) |
| Software rendering as temporary fix | Only stable option on Mali while WebView is in use | ⚠️ Revisit after engine switch |
| StevenBlack 92K domain list for ad blocker | Previous 1,958 list was ineffective | ✓ Good |
| Global ad blocker toggle (not per-site) | User expects shield = global on/off, synced with Settings | ✓ Good |
| Unified Library (no tabs) | 6 tabs is overwhelming, modern apps use vertical sections | — Pending |

---
*Last updated: 2026-04-03 after v3.0 initialization*
