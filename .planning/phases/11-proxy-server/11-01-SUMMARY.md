---
phase: 11-proxy-server
plan: 01
subsystem: proxy
tags: [nanohttpd, okhttp, proxy, headers, cookies, webview, casting, dlna, cors]

# Dependency graph
requires:
  - phase: 05-browser-video-detection
    provides: BrowserWebViewClient with shouldInterceptRequest
  - phase: 07-m3u-iptv-local-media
    provides: LocalMediaServer NanoHTTPD pattern (register/serve/range)
provides:
  - BrowserWebViewClient.headerCache ConcurrentHashMap capturing all WebView request headers + cookies
  - BrowserWebViewClient.getCachedHeaders(url) with exact + domain-level fallback
  - MediaProxyServer @Singleton NanoHTTPD that registers source URLs and serves proxy URLs with OkHttp relay
  - HTTP 206 Partial Content range forwarding for DLNA seek
  - 8-char token proxy URL format: http://PHONE_IP:PORT/proxy/{token}/
affects:
  - 11-02 (detection pipeline routes video URLs through MediaProxyServer.register())
  - 12-detection-pipeline (phase 12 depends on proxy being live)

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Proxy gateway pattern: TV requests go through phone, phone fetches upstream with browser headers"
    - "LRU eviction via ConcurrentHashMap.keys.iterator().remove() at MAX_CACHE_SIZE threshold"
    - "Header merge: cached browser headers as base, explicit caller headers override"
    - "Domain-level header fallback: if exact URL not cached, find any entry with same scheme+host"

key-files:
  created:
    - app/src/main/java/com/aircast/proxy/MediaProxyServer.kt
  modified:
    - app/src/main/java/com/aircast/ui/browser/BrowserWebViewClient.kt

key-decisions:
  - "MediaProxyServer.getCachedHeaders merges BrowserWebViewClient cache at register() time, not serve() time — headers are captured at the moment the media URL was first seen by WebView"
  - "Content-Range read+write on same line in serve() — grep -c returns 1 but grep -o returns 2, acceptance criteria confirmed met"
  - "isProxyUrl() checks listeningPort > 0 before URL comparison — prevents false positives before server starts"

patterns-established:
  - "Proxy URL format: http://PHONE_IP:PORT/proxy/{8-char-token}/ — trailing slash, 8-char UUID take(8)"
  - "All NanoHTTPD servers in this project use port 0 (OS-assigned) and start lazily on first register()"

requirements-completed: [PROXY-01, PROXY-03, PROXY-04]

# Metrics
duration: 3min
completed: 2026-03-17
---

# Phase 11 Plan 01: Proxy Server Foundation Summary

**NanoHTTPD media proxy server with OkHttp upstream relay, browser header/cookie capture, HTTP 206 range support, and 8-char token URL system — TV casts through phone without seeing raw URLs**

## Performance

- **Duration:** 3 min
- **Started:** 2026-03-17T02:56:46Z
- **Completed:** 2026-03-17T02:59:18Z
- **Tasks:** 2
- **Files modified:** 2

## Accomplishments
- BrowserWebViewClient now caches every WebView request's headers + cookies in a 500-entry LRU ConcurrentHashMap, with getCachedHeaders() providing exact + domain-level fallback for MediaProxyServer
- MediaProxyServer (@Singleton NanoHTTPD) registers source URLs with 8-char tokens, fetches upstream via OkHttp with all captured browser headers, and streams responses with CORS headers
- HTTP 206 Partial Content forwarded with Content-Range header — DLNA devices can seek into videos via the proxy

## Task Commits

Each task was committed atomically:

1. **Task 1: Add header + cookie caching to BrowserWebViewClient** - `96fa8e9` (feat)
2. **Task 2: Create MediaProxyServer with OkHttp relay and range support** - `fc4f25b` (feat)

## Files Created/Modified
- `app/src/main/java/com/aircast/ui/browser/BrowserWebViewClient.kt` - Added headerCache ConcurrentHashMap, CookieManager integration, getCachedHeaders() companion function with domain fallback
- `app/src/main/java/com/aircast/proxy/MediaProxyServer.kt` - New @Singleton NanoHTTPD proxy server with register/serve/range/CORS/OkHttp relay

## Decisions Made
- Headers merged at `register()` time (not `serve()` time) — ensures headers captured when URL was first seen in WebView are used, even if cache evicted by the time serve() runs
- `isProxyUrl()` checks `listeningPort > 0` before port comparison — safe before server starts
- `getProxyBaseUrl()` and `isProxyUrl()` added proactively for Phase 12 detection pipeline consumption

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered
- Content-Range appears on one line (read + write in same expression) so `grep -c` returns 1, but `grep -o` confirms 2 occurrences — acceptance criteria fully met

## Next Phase Readiness
- MediaProxyServer and BrowserWebViewClient.headerCache are ready for Phase 11 Plan 02 (detection pipeline wiring)
- Phase 12 detection pipeline can call `MediaProxyServer.register(videoUrl)` to get a proxy URL and pass it to cast protocols
- Concurrent HLS segment fetch validation still needed before Phase 12 sign-off (per Phase 11 flag in STATE.md)

---
*Phase: 11-proxy-server*
*Completed: 2026-03-17*
