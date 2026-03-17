---
phase: 11-proxy-server
plan: 02
subsystem: proxy
tags: [nanohttpd, hls, m3u8, proxy, okhttp, castviewmodel]

# Dependency graph
requires:
  - phase: 11-proxy-server
    provides: MediaProxyServer with token registry, OkHttp proxying, CORS headers, isProxyUrl guard

provides:
  - HLS manifest rewriting — all .ts segment URLs and EXT-X-KEY/EXT-X-MAP URIs rewritten to proxy URLs
  - CastViewModel auto-proxying — every video URL registered in MediaProxyServer before reaching any cast protocol
  - DLNA HTTPS limitation transparently solved — proxy URL is always http://

affects: [12-video-detection, cast-pipeline, dlna-protocol]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "HLS manifest buffering — manifests are small (<100KB) so isHlsContent() branches to full buffer; segments stream through"
    - "URI.resolve() for relative segment URL resolution — handles ./seg.ts, ../path/seg.ts, absolute URIs all correctly"
    - "rewriteTagUri() helper — URI= extraction pattern shared by EXT-X-KEY and EXT-X-MAP"
    - "proxyUrl() single point — all raw URLs become proxy URLs via one function with double-proxy guard"

key-files:
  created: []
  modified:
    - app/src/main/java/com/aircast/proxy/MediaProxyServer.kt
    - app/src/main/java/com/aircast/ui/cast/CastViewModel.kt

key-decisions:
  - "HLS manifest body buffered entirely (manifests <100KB) — separate code path from segment streaming"
  - "rewriteHlsManifest uses appendLine/trimEnd to avoid trailing newline mismatch in manifest output"
  - "CastViewModel.proxyUrl() returns early on isProxyUrl() — prevents double-proxying QueueManager advances"
  - "DLNA HTTPS warning removed — proxy URL is always http://, problem solved transparently"
  - "recordHistory() and currentUrl display use original URL — proxy URLs stay internal to cast pipeline"

patterns-established:
  - "proxyUrl() single entry point in CastViewModel — all three cast protocols receive only proxy URLs, never raw URLs"
  - "isHlsContent() checks both Content-Type and URL suffix — handles servers that omit correct Content-Type headers"
  - "rewriteTagUri() pattern: find URI=, resolve, register, splice back — reusable for any HLS tag with URI attribute"

requirements-completed: [PROXY-02, PROXY-03]

# Metrics
duration: 3min
completed: 2026-03-17
---

# Phase 11 Plan 02: HLS Manifest Rewriting + CastViewModel Proxy Integration Summary

**HLS-aware proxy pipeline complete — manifests rewritten so all .ts segments and AES keys route through the phone proxy with auth headers; CastViewModel auto-proxies every URL before any cast protocol receives it**

## Performance

- **Duration:** 3 min
- **Started:** 2026-03-17T03:01:40Z
- **Completed:** 2026-03-17T03:04:18Z
- **Tasks:** 2
- **Files modified:** 2

## Accomplishments
- `isHlsContent()` detects HLS manifests by Content-Type ("mpegurl") or URL suffix (.m3u8), so both well-behaved and poorly-configured servers work
- `rewriteHlsManifest()` rewrites every line: segment URLs, EXT-X-KEY key URIs, EXT-X-MAP init segment URIs — all resolved against the manifest source URL and registered as proxy entries with the same auth headers
- `rewriteTagUri()` helper shared by EXT-X-KEY and EXT-X-MAP — URI= extraction, resolution, and registration in one place
- `serve()` branches to manifest buffering path for HLS, non-HLS responses continue to stream through unchanged
- `CastViewModel.proxyUrl()` is the single point where raw URLs become proxy URLs — double-proxy guard prevents re-registering already-proxied URLs
- `castUrl()` proxies every URL and passes `proxiedUrl` to all three cast methods (AirPlay/DLNA/Chromecast)
- DLNA HTTPS warning block removed — proxy URL is always `http://`, the limitation is solved transparently

## Task Commits

Each task was committed atomically:

1. **Task 1: Add HLS manifest rewriting to MediaProxyServer** - `7e7936f` (feat)
2. **Task 2: Wire MediaProxyServer into CastViewModel** - `af0ff63` (feat)

**Plan metadata:** (see final docs commit)

## Files Created/Modified
- `app/src/main/java/com/aircast/proxy/MediaProxyServer.kt` - Added isHlsContent(), rewriteHlsManifest(), rewriteTagUri(); serve() now branches on HLS detection
- `app/src/main/java/com/aircast/ui/cast/CastViewModel.kt` - Added MediaProxyServer injection, proxyUrl() helper, proxiedUrl in castUrl(); removed DLNA HTTPS warning

## Decisions Made
- HLS manifest buffering justified because manifests are small (<100KB typical); segments remain streaming
- `URI(sourceUrl).resolve(line.trim())` handles all relative URL forms — relative paths, absolute paths, and full URLs
- `appendLine` + `trimEnd('\n')` ensures manifest output doesn't have a trailing newline that could confuse cast device parsers
- `proxyUrl()` placed as private helper in CastViewModel, not a ViewModel-level concern — keeps proxy logic at the cast dispatch layer
- `recordHistory(url, title)` called before `proxyUrl()` in `castUrl()` — history always shows real URLs, not proxy tokens

## Deviations from Plan

None — plan executed exactly as written.

## Issues Encountered
None.

## User Setup Required
None — no external service configuration required.

## Next Phase Readiness
- Proxy pipeline is complete end-to-end: URL detected → registered → HLS manifest rewritten → segments proxied with auth headers → cast device sees only http:// URLs
- Phase 12 (video detection pipeline) can now call `mediaProxyServer.register()` for any detected URL before passing to CastViewModel
- Phase 12 should detect the already-proxied state via `isProxyUrl()` to avoid double-registration
- [Phase 11 flag]: Concurrent HLS segment requests handled by OkHttp ConnectionPool(10) + NanoHTTPD thread pool — real-world validation still needed before Phase 12 sign-off

---
*Phase: 11-proxy-server*
*Completed: 2026-03-17*
