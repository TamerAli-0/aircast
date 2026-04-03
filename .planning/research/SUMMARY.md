# Research Summary: AirCast Browser Engine Replacement

**Domain:** Android embedded browser engine for casting/download app
**Researched:** 2026-04-03
**Overall confidence:** HIGH

## Executive Summary

The Mali GPU BAD_ALLOC crash is an architectural limitation of Android WebView, not a bug. WebView runs its GPU service in-process with the host app. When Jetpack Compose (Skia) and WebView (Chromium compositor) share the same process, budget Mali GPUs cannot allocate enough GPU memory for both, causing BAD_ALLOC (0x3003). Google cannot fix this -- the WebView compositor must run synchronously with Android's widget layout system, which prevents moving it to a separate process.

GeckoView (Mozilla's embeddable Gecko engine) is the solution. It runs a multi-process architecture where the GPU process is a separate child process. This means Compose's Skia and GeckoView's WebRender never compete for GPU memory in the same process. No other embeddable browser engine exists for Android -- CEF has no Android support, Crosswalk is deprecated, and all Chromium forks (Bromite, Vanadium, Mulch) share WebView's architectural constraint.

The GeckoView approach gives AirCast a genuine competitive advantage: no other casting app (WVC, 1DM, Castify) uses GeckoView. They all use WebView. AirCast would be the only casting app that works on budget Mali devices without GPU crashes, has engine-level ad blocking, and uses WebExtension-based video detection that catches streams WebView's `shouldInterceptRequest` misses.

The trade-off is APK size (+50MB per ABI with splits, manageable via AAB) and the effort of migrating from WebView APIs to GeckoSession/GeckoView APIs. The migration is moderate complexity -- GeckoView's API is intentionally WebView-like, but video detection requires building a bundled WebExtension instead of using `shouldInterceptRequest`.

## Key Findings

**Stack:** GeckoView 149.x (stable) replaces Android WebView. Bundled WebExtension for video detection + ad blocking. ContentBlocking API for tracking protection.
**Architecture:** Multi-process GPU isolation is the key differentiator. GeckoRuntime singleton + GeckoSession-per-tab pattern. WebExtension communicates detected video URLs to Kotlin via native messaging.
**Critical pitfall:** GeckoView does not have `shouldInterceptRequest`. Video detection must be reimplemented as a WebExtension using `webRequest.onBeforeRequest` -- this is better but requires learning the WebExtensions API.

## Implications for Roadmap

Based on research, suggested phase structure:

1. **GeckoView Integration** - Replace WebView with GeckoView, Compose wrapper, basic navigation
   - Addresses: GPU crash fix, basic browsing
   - Avoids: Trying to fix WebView (unfixable architectural issue)

2. **Video Detection WebExtension** - Build bundled WebExtension for media URL sniffing
   - Addresses: Core casting workflow (detect -> cast)
   - Avoids: Premature optimization; get detection working before polishing UX

3. **Ad Blocking Migration** - Move from app-level domain list to engine-level ContentBlocking + WebExtension blocking
   - Addresses: StevenBlack 92K list, tracking protection
   - Avoids: Duplicate blocking (remove old WebView-based blocker)

4. **Browser Feature Parity** - Bookmarks, history, download interception, settings integration
   - Addresses: Feature parity with current WebView browser
   - Avoids: Shipping GeckoView before all browser features work

**Phase ordering rationale:**
- GPU crash fix must come first (it's the blocker for v3.0)
- Video detection is the core value proposition (cast any video)
- Ad blocking is expected but not blocking for basic usage
- Feature parity is polish, not core functionality

**Research flags for phases:**
- Phase 2 (Video Detection): Needs deeper research into WebExtensions `webRequest` API specifics and content script DOM sniffing patterns
- Phase 1 (Integration): Standard pattern, CartonBrowser provides a reference implementation

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Stack (GeckoView) | HIGH | Official Mozilla docs + architecture docs confirm multi-process GPU. Only viable option. |
| Features (video detection) | MEDIUM | WebExtension approach is sound but requires building custom extension. No off-the-shelf solution. |
| Architecture (multi-process) | HIGH | Confirmed via Bugzilla and architecture docs. Firefox for Android uses same architecture. |
| Pitfalls (shouldInterceptRequest gap) | HIGH | Confirmed via GitHub issues #92 and #223 on mozilla/geckoview. |
| APK size | MEDIUM | 50MB per ABI reported by community. Exact numbers depend on R8 and AAB configuration. |

## Gaps to Address

- Exact GeckoView stable build timestamp for v149 (need to check Maven repo at implementation time)
- WebExtension `webRequest` API: need to verify which filter patterns work for HLS (.m3u8) and DASH (.mpd) detection
- GeckoView m3u8 playback support: Bug 1591256 reported issues; need to verify if resolved in v149
- Performance benchmarking: GeckoView vs WebView scroll/render performance on Infinix X6833B (can only be tested on-device)
- GeckoView ProGuard/R8 rules: may need custom keep rules for GeckoView's native libraries
