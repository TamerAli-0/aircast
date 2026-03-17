---
phase: 12-enhanced-video-detection
plan: "01"
subsystem: browser-video-detection
tags: [video-detection, mse-disable, content-type, head-check, dedup]
dependency_graph:
  requires: [phase-11-proxy-server]
  provides: [DETECT-01, DETECT-02, DETECT-03, DETECT-04]
  affects: [BrowserWebViewClient, BrowserViewModel, video_detector.js]
tech_stack:
  added: [OkHttpClient HEAD requests]
  patterns: [MSE disable injection, Content-Type sniffing, O(1) dedup set]
key_files:
  created: []
  modified:
    - app/src/main/res/raw/video_detector.js
    - app/src/main/java/com/aircast/ui/browser/BrowserWebViewClient.kt
    - app/src/main/java/com/aircast/ui/browser/BrowserViewModel.kt
decisions:
  - "MSE disabled via undefined (not null) — typeof returns 'undefined' which passes both === undefined and !window.MediaSource site checks"
  - "application/octet-stream treated as video only when URL doesn't end in known non-video extensions (.json, .wasm, etc)"
  - "HEAD check uses separate OkHttpClient (3s timeout, no redirects) — isolated from main app HTTP client"
  - "detectedUrlSet mirrors detectedVideoUrls list for O(1) dedup — list kept for ordered UI display"
  - "normalizeVideoUrl strips fragment + trailing slash only — preserves query params (token/key/sig required for playback)"
metrics:
  duration_seconds: 145
  completed_date: "2026-03-17"
  tasks_completed: 2
  files_modified: 3
---

# Phase 12 Plan 01: Enhanced Video Detection Summary

**One-liner:** MSE disable injection + OkHttp Content-Type HEAD check + O(1) dedup set to catch extensionless CDN video URLs that the existing JS bridge misses.

## Tasks Completed

| Task | Name | Commit | Files |
|------|------|--------|-------|
| 1 | MSE disable injection + Content-Type HEAD detection | fbd5f05 | video_detector.js, BrowserWebViewClient.kt |
| 2 | Detection dedup + HEAD cache reset on navigation | b9b194e | BrowserViewModel.kt |

## What Was Built

**DETECT-01 — MSE disable (video_detector.js):**
Three MSE properties set to `undefined` at the top of the IIFE, before any other code: `window.MediaSource`, `window.WebKitMediaSource`, `window.ManagedMediaSource`. A defensive `Object.defineProperty` call prevents sites from reading the original value via `typeof`. This runs before page JS via `addDocumentStartJavaScript`, forcing sites that check `if (window.MediaSource)` to fall back to direct `<video src="direct.mp4">` or direct HLS/DASH URLs that the existing MutationObserver + XHR/fetch intercepts then catch.

**DETECT-02 — Content-Type HEAD check (BrowserWebViewClient.kt):**
A lightweight OkHttpClient (3s connect/read timeout, no redirects) issues HEAD requests for URLs that don't match video extensions. Skip patterns filter out .js, .css, .png, analytics domains, /api/, /graphql — avoiding noise. `isVideoMime()` matches video/, application/x-mpegurl, application/vnd.apple.mpegurl, application/dash+xml, and application/octet-stream (with refinement to exclude known non-video file extensions). A `headCheckedUrls` ConcurrentHashMap-backed set prevents re-checking the same URL. Detection result posted to main thread via `mainHandler.post { onVideoDetected(url) }`.

**DETECT-03 — O(1) dedup (BrowserViewModel.kt):**
`detectedUrlSet` (mutableSetOf) mirrors the `detectedVideoUrls` list. `onVideoDetected` calls `normalizeVideoUrl` (strip fragment + trailing slash) then `detectedUrlSet.add()` — duplicate returns false without touching the list. All three detection sources (JS bridge, extension match, Content-Type HEAD) funnel through this single dedup gate, so no duplicate Cast buttons appear.

**DETECT-04 — Proxy routing (confirmed, no changes):**
The Phase 11 proxy pipeline is already wired: Cast FAB → `CastViewModel.castUrl()` → `proxyUrl()` → `MediaProxyServer.register()` → cast device receives `http://PHONE_IP:PORT/proxy/{token}/`. All three detection paths feed into `BrowserViewModel.onVideoDetected()` → same `detectedVideoUrls` list → same Cast FAB → same `castUrl()` path.

## Decisions Made

1. **MSE disabled via `undefined` not `null`** — WVC uses `null` then re-stubs `isTypeSupported`. Using `undefined` is cleaner: `typeof window.MediaSource` returns `"undefined"` which passes both strict equality and falsy checks that sites use.

2. **`application/octet-stream` refinement** — CDNs often serve video as octet-stream, but so do many non-video binary files. Added URL extension exclusion list (.json, .wasm, .bin, .dat, .zip, etc.) to avoid false positives.

3. **HEAD client isolated** — Separate OkHttpClient with short timeouts and no redirects. No redirects is intentional: a redirect chain for a CDN video URL could be expensive; the direct URL is enough to check Content-Type.

4. **normalizeVideoUrl is conservative** — Only strips fragment and trailing slash. Query params are preserved because CDN tokens/signatures in query params are often required for authenticated video playback.

## Deviations from Plan

None — plan executed exactly as written.

## Self-Check: PASSED

- `app/src/main/res/raw/video_detector.js` — MSE disable block present at top of IIFE
- `app/src/main/java/com/aircast/ui/browser/BrowserWebViewClient.kt` — headClient, shouldHeadCheck, isVideoMime, clearHeadCache present
- `app/src/main/java/com/aircast/ui/browser/BrowserViewModel.kt` — detectedUrlSet, normalizeVideoUrl, clearHeadCache call present
- Build: `./gradlew assembleDebug` — BUILD SUCCESSFUL (warnings are pre-existing, not introduced by this plan)
- Commits fbd5f05, b9b194e confirmed in git log
