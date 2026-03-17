---
phase: 15-hls-dash-downloads
plan: 01
subsystem: download
tags: [hls, m3u8, aes-128, segments, merge, okhttp]

# Dependency graph
requires:
  - phase: 14-download-engine
    provides: HttpDownloadTask pattern, DownloadRepository, SegmentEntity, OkHttpClient

provides:
  - HlsDownloadTask: parses HLS manifests, downloads .ts segments, AES-128 decrypts inline, merges to _merged.tmp
  - HlsSegment data class: url + keyUrl + iv per segment
  - parseManifest(): master→variant redirect, EXT-X-KEY, EXT-X-MAP, relative URL resolution
  - decryptAes128(): AES/CBC/NoPadding per RFC 8216 §5.2
  - buildDefaultIv(): sequence number as big-endian 128-bit int

affects: [DownloadRepository wiring for .m3u8 URLs, 15-02-PLAN.md DASH download task]

# Tech tracking
tech-stack:
  added: [javax.crypto.Cipher (AES/CBC/NoPadding), java.net.URI (URL resolution)]
  patterns: [inline-decrypt-in-download-loop, key-cache-per-manifest, tmp-file-resume-skip, ensureActive-per-segment]

key-files:
  created:
    - app/src/main/java/com/aircast/download/HlsDownloadTask.kt
  modified: []

key-decisions:
  - "NoPadding used for AES-128-CBC — HLS segments padded to AES block boundary by encoder (RFC 8216 §5.2), PKCS7 would corrupt last block"
  - "Key cache (mutableMapOf) scoped to execute() call — same key URI reused for entire playlist, avoids N HTTP round-trips for N segments"
  - "ensureActive() at top of segment loop, not inside OkHttp callback — coroutine cancellation from DownloadRepository pause() takes effect cleanly between segments"
  - "Resume via file existence check (_hls{i}.tmp exists → skip) — simpler than DB segment tracking for HLS; segment .tmp files are ephemeral"
  - "Master playlist redirect: recurse exactly once on first non-comment line after EXT-X-STREAM-INF — avoids infinite recursion guard complexity"
  - "buildDefaultIv(): sequence number in bytes 12-15 of 16-byte array — per RFC 8216 §5.2 big-endian 128-bit integer"

patterns-established:
  - "HlsSegment internal data class with ByteArray equals/hashCode override — avoids identity equality bug on byte arrays"
  - "fetchText() and fetchKey() are synchronous OkHttp calls inside withContext(Dispatchers.IO) — consistent with HttpDownloadTask pattern"

requirements-completed: [HLSDL-01, HLSDL-02, HLSDL-05]

# Metrics
duration: 8min
completed: 2026-03-17
---

# Phase 15 Plan 01: HLS Download Task Summary

**HlsDownloadTask with inline AES-128-CBC decryption, manifest parser (master+media), key cache, segment resume, and merge — drop-in companion to HttpDownloadTask for .m3u8 URLs**

## Performance

- **Duration:** ~8 min
- **Started:** 2026-03-17T04:00:25Z
- **Completed:** 2026-03-17T04:08:00Z
- **Tasks:** 2 (implemented together in one file pass)
- **Files modified:** 1

## Accomplishments
- HlsSegment data class with proper ByteArray-aware equals/hashCode
- parseManifest(): handles master playlists (one-level redirect), EXT-X-KEY AES-128 with optional IV, EXT-X-MAP init segments, relative URL resolution via java.net.URI
- execute(): segment download loop with ensureActive() cancellation, existing-tmp-file resume skip, AES-128 key cache, and final merge to {downloadId}_merged.tmp
- decryptAes128() / fetchKey() / buildDefaultIv() — all crypto helpers per RFC 8216
- Compiles cleanly: `./gradlew :app:compileDebugKotlin` exits 0

## Task Commits

Each task was committed atomically:

1. **Task 1+2: HlsDownloadTask (data class + parser + download loop + decrypt + merge)** - `ee142bf` (feat)

**Plan metadata:** _(docs commit follows)_

## Files Created/Modified
- `app/src/main/java/com/aircast/download/HlsDownloadTask.kt` - Full HLS download engine: HlsSegment, parseManifest, execute, decryptAes128, fetchKey, buildDefaultIv

## Decisions Made
- NoPadding for AES-128-CBC: RFC 8216 §5.2 mandates encoder pads to block boundary; PKCS7 unpadding would corrupt last block
- Key cache scoped to execute() call: same key URI used for entire playlist in typical HLS streams
- Resume via .tmp file existence rather than DB: HLS segments are whole files, no partial-byte resume needed
- Master playlist: recurse exactly once on first variant — no infinite-recursion guard needed beyond that single call

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- HlsDownloadTask is ready for DownloadRepository to route .m3u8 URLs to it instead of HttpDownloadTask
- Phase 15-02 (DASH download task) can proceed independently
- Key API matches HttpDownloadTask pattern: same OkHttpClient, tmpDir, headers, progress callback shape

## Self-Check: PASSED

- HlsDownloadTask.kt: FOUND
- 15-01-SUMMARY.md: FOUND
- Commit ee142bf: FOUND

---
*Phase: 15-hls-dash-downloads*
*Completed: 2026-03-17*
