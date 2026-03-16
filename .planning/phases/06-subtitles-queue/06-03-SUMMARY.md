---
phase: 06-subtitles-queue
plan: 03
subsystem: ui
tags: [nanohttpd, opensubtitles, subtitles, datastore, viewmodel, compose, bottomsheet]

requires:
  - phase: 06-01
    provides: SubtitleChannel NAMESPACE + buildStyleJson/buildTextJson/buildClearJson
  - phase: 06-02
    provides: SubtitleParser, SubtitleSyncEngine, SubtitleCue, SubtitleStyle, SubtitleFormat
provides:
  - SubtitleFileServer (NanoHTTPD port 0, CORS VTT endpoint at wifi IP)
  - OpenSubtitlesClient (search + download with 429 Retry-After)
  - SubtitleRepository (loadFromUri + loadOpenSubtitlesResult → LoadedSubtitles)
  - SubtitleViewModel (debounced search, style persistence via DataStore, sync engine wiring)
  - SubtitlePanel (ModalBottomSheet: file picker, OS search, offset buttons, font/position sliders)
  - CastControlScreen subtitle button (opens SubtitlePanel with DLNA warning)
affects: [phase-07, cast-pipeline, subtitle-delivery]

tech-stack:
  added: [OPENSUBTITLES_API_KEY BuildConfig field]
  patterns:
    - NanoHTTPD port=0 pattern (OS-assigned port avoids conflicts)
    - CORS header on every NanoHTTPD response (mandatory for Cast receiver fetch)
    - SubtitleViewModel collects style from DataStore + persists on updateStyle()
    - debounce(500ms) on search query flow before firing API call
    - SubtitleSyncEngine lifecycle tied to ViewModel (stop in onCleared)

key-files:
  created:
    - app/src/main/java/com/aircast/subtitle/SubtitleFileServer.kt
    - app/src/main/java/com/aircast/subtitle/OpenSubtitlesClient.kt
    - app/src/main/java/com/aircast/subtitle/SubtitleRepository.kt
    - app/src/main/java/com/aircast/ui/subtitles/SubtitleViewModel.kt
    - app/src/main/java/com/aircast/ui/subtitles/SubtitlePanel.kt
  modified:
    - app/build.gradle.kts
    - app/src/main/java/com/aircast/data/datastore/PreferencesRepository.kt
    - app/src/main/java/com/aircast/ui/cast/CastControlScreen.kt

key-decisions:
  - "HorizontalDivider used (not deprecated Divider) — matches existing codebase pattern from SettingsScreen"
  - "selectedDevice collected as StateFlow in CastControlScreen for DLNA detection (already on ViewModel)"
  - "SubtitlePanel placed outside GlassSurface Column to avoid clipping the bottom sheet overlay"

patterns-established:
  - "SubtitleFileServer: serve(vttContent) is idempotent — calling again replaces content, restarts server only if not alive"
  - "OpenSubtitlesClient: search + download are separate suspend fns; Repository orchestrates both"
  - "SubtitleViewModel: onCleared() stops both syncEngine and NanoHTTPD server"

requirements-completed: []

duration: 3min
completed: 2026-03-16
---

# Phase 6 Plan 3: Subtitle Delivery Summary

**NanoHTTPD VTT file server + OpenSubtitles API client + ModalBottomSheet subtitle panel wired to CastControlScreen with DataStore style persistence**

## Performance

- **Duration:** 3 min
- **Started:** 2026-03-16T10:58:03Z
- **Completed:** 2026-03-16T11:01:03Z
- **Tasks:** 2
- **Files modified:** 8

## Accomplishments
- SubtitleFileServer starts on IO dispatcher, serves text/vtt with CORS header at phone's wifi IP (port 0)
- OpenSubtitlesClient: 429/Retry-After handling, separate search + download, BuildConfig API key
- SubtitleRepository coordinates file loading + NanoHTTPD + OS download into LoadedSubtitles
- SubtitleViewModel: 500ms debounced search, DataStore style restore + persist, sync engine lifecycle
- SubtitlePanel: full bottom sheet with file picker, OS search results list, sync offset ±100ms/±500ms buttons, font size (16-56sp) + position (0.02-0.95) sliders
- CastControlScreen: Subtitles button opens panel; DLNA sessions show Chromecast-only banner

## Task Commits

Each task was committed atomically:

1. **Task 1: SubtitleFileServer + OpenSubtitlesClient + SubtitleRepository** - `667a1b8` (feat)
2. **Task 2: SubtitleViewModel + SubtitlePanel UI + CastControlScreen subtitle button** - `bade8f9` (feat)

**Plan metadata:** (docs commit follows)

## Files Created/Modified
- `app/src/main/java/com/aircast/subtitle/SubtitleFileServer.kt` - NanoHTTPD server, port 0, CORS VTT endpoint
- `app/src/main/java/com/aircast/subtitle/OpenSubtitlesClient.kt` - REST client: search/download with rate limit handling
- `app/src/main/java/com/aircast/subtitle/SubtitleRepository.kt` - Coordinates parser + file server + OS client
- `app/src/main/java/com/aircast/ui/subtitles/SubtitleViewModel.kt` - HiltViewModel: debounced search, sync engine, style DataStore
- `app/src/main/java/com/aircast/ui/subtitles/SubtitlePanel.kt` - ModalBottomSheet: file picker + OS search + style controls
- `app/build.gradle.kts` - Added OPENSUBTITLES_API_KEY BuildConfig field
- `app/src/main/java/com/aircast/data/datastore/PreferencesRepository.kt` - Added subtitle style keys + flow + setter
- `app/src/main/java/com/aircast/ui/cast/CastControlScreen.kt` - Subtitles icon button + SubtitlePanel integration

## Decisions Made
- Used `HorizontalDivider` (not deprecated `Divider`) to match codebase convention from SettingsScreen
- `selectedDevice` collected via StateFlow in CastControlScreen (already exposed on CastViewModel) for DLNA protocol detection
- `SubtitlePanel` placed after the `GlassSurface` block (not inside it) so ModalBottomSheet draws correctly as an overlay

## Deviations from Plan

**1. [Rule 1 - Bug] Used HorizontalDivider instead of Divider in SubtitlePanel**
- **Found during:** Task 2 (SubtitlePanel creation)
- **Issue:** Plan used deprecated `Divider` API; codebase already uses `HorizontalDivider` (confirmed in SettingsScreen)
- **Fix:** Used `HorizontalDivider` throughout SubtitlePanel
- **Files modified:** SubtitlePanel.kt
- **Verification:** BUILD SUCCESSFUL
- **Committed in:** bade8f9

---

**Total deviations:** 1 auto-fixed (1 bug/deprecation)
**Impact on plan:** Trivial API rename, no behavior change. Required to avoid deprecation warning.

## Issues Encountered
None — plan executed cleanly, both tasks compiled on first attempt.

## User Setup Required
**OpenSubtitles API key needed for subtitle search.**
- Create free account at https://www.opensubtitles.com
- Go to Settings → API Consumer → Create Consumer
- Add to `local.properties`: `OPENSUBTITLES_API_KEY=your_key`
- Free tier: 40 searches/10s, 20 downloads/day
- Without key: search returns empty list (graceful no-op), local file loading still works

## Next Phase Readiness
- Subtitle delivery pipeline complete: local SRT/VTT/ASS file → NanoHTTPD server → Cast receiver URL
- OpenSubtitles search → download → parse → serve pipeline ready
- Style (font size, color, position) persisted to DataStore and sent via custom Cast channel
- DLNA warning in place for non-Chromecast sessions
- Ready for Phase 7 (Performance)

## Self-Check: PASSED

All created files exist on disk. Both task commits (667a1b8, bade8f9) verified in git log.

---
*Phase: 06-subtitles-queue*
*Completed: 2026-03-16*
