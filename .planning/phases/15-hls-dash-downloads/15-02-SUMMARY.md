---
phase: 15-hls-dash-downloads
plan: 02
subsystem: download
tags: [dash, mpd, xmlpullparser, okhttp, coroutines, kotlin]

requires:
  - phase: 14-download-engine
    provides: HlsDownloadTask pattern — onSegmentProgress callback shape and segment tmp file naming conventions

provides:
  - DashRepresentation data class for quality picker UI
  - parseMpd() top-level suspend function — fetches and parses DASH MPD manifests
  - DashDownloadTask — downloads DASH segments sequentially and merges to _merged.tmp

affects:
  - 15-03-hls-dash-downloads (quality picker UI + DownloadRepository routing)

tech-stack:
  added: []
  patterns:
    - "SegmentTemplate priority: representation-level overrides adaptation-level (both inherit from same timeline)"
    - "BaseURL fallback for SegmentBase representations (single-segment MP4)"
    - "DashDownloadTask.execute() uses same onSegmentProgress(completed, total) shape as HlsDownloadTask"
    - "parseMpd() takes OkHttpClient as first parameter (same instance as DownloadRepository holds)"

key-files:
  created:
    - app/src/main/java/com/aircast/download/DashDownloadTask.kt
  modified: []

key-decisions:
  - "parseMpd() takes OkHttpClient as explicit parameter — avoids singleton holder, caller (DownloadRepository) already owns the client"
  - "awaitDash() private extension avoids conflict with HttpDownloadTask's await() — both in same package but different files"
  - "Local data class TimelineEntry inside withContext block — avoids polluting file namespace with single-use type"
  - "SegmentTemplate $Number%0Nd$ regex uses ${'$'} escaping (raw string) to avoid Kotlin string interpolation conflict with Number built-in type"

patterns-established:
  - "DASH segment addressing: check SegmentTemplate first, then SegmentList, then BaseURL — matches real-world MPD prevalence order"
  - "Init segment prepended at index 0 so fMP4 init box precedes all media segments in merged output"

requirements-completed: [HLSDL-03, HLSDL-05]

duration: 8min
completed: 2026-03-17
---

# Phase 15 Plan 02: DashDownloadTask Summary

**DASH MPD parser (SegmentTemplate/SegmentList/BaseURL) + sequential segment downloader with fMP4 init segment support, merging to {downloadId}_merged.tmp**

## Performance

- **Duration:** 8 min
- **Started:** 2026-03-17T04:00:33Z
- **Completed:** 2026-03-17T04:08:00Z
- **Tasks:** 2
- **Files modified:** 1 (created)

## Accomplishments
- DashRepresentation data class exposes id, width, height, bandwidth, mimeType, segmentUrls, initUrl for quality picker UI
- parseMpd() parses all three DASH segment addressing strategies using Android's built-in XmlPullParser (no extra deps)
- DashDownloadTask.execute() downloads init + media segments sequentially, respects coroutine cancellation via ensureActive(), supports resume via tmp file existence check

## Task Commits

Each task was committed atomically:

1. **Task 1+2: DashRepresentation + parseMpd() + DashDownloadTask.execute()** - `90b5030` (feat)

**Plan metadata:** pending (docs commit below)

## Files Created/Modified
- `app/src/main/java/com/aircast/download/DashDownloadTask.kt` — DashRepresentation data class, parseMpd() top-level function, DashDownloadTask class with execute()

## Decisions Made
- parseMpd() takes OkHttpClient as first explicit parameter rather than using a singleton holder — the caller (DownloadRepository) already owns the singleton client, so passing it is cleaner
- Private `awaitDash()` extension named differently from HttpDownloadTask's private `await()` to avoid ambiguity in the same package
- `$Number%0Nd$` template expansion handled with `${'$'}` escaping inside a raw triple-quoted regex string — Kotlin's string interpolation would otherwise try to resolve `Number` as a variable

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Fixed $Number%0Nd$ regex compile error**
- **Found during:** Task 1 (compilation verification)
- **Issue:** `Regex("""\$Number%\d+d\$""")` — Kotlin treats `$Number` in raw strings as string interpolation, and `Number` is a Kotlin built-in classifier that cannot be used as an expression — caused compile error: "Classifier 'class Number' does not have a companion object"
- **Fix:** Used `${'$'}` escaping in the regex pattern string: `Regex("""\${'$'}Number%(\d+)d\${'$'}""")`
- **Files modified:** DashDownloadTask.kt
- **Verification:** BUILD SUCCESSFUL after fix
- **Committed in:** `90b5030`

---

**Total deviations:** 1 auto-fixed (Rule 1 - bug)
**Impact on plan:** Compile fix required for correctness; no scope creep.

## Issues Encountered
- Kotlin raw string interpolation conflict with `$Number` in regex for SegmentTemplate pattern expansion — resolved by using `${'$'}` literal dollar sign escape

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- DashRepresentation and DashDownloadTask ready for Plan 03 quality picker UI and DownloadRepository routing
- parseMpd() API: `parseMpd(okHttpClient, mpdUrl, headers)` — returns `List<DashRepresentation>` sorted highest bandwidth first

---
*Phase: 15-hls-dash-downloads*
*Completed: 2026-03-17*
