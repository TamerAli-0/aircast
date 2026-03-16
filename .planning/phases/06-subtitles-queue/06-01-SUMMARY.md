---
phase: 06-subtitles-queue
plan: 01
subsystem: cast
tags: [cast-receiver, chromecast, subtitles, github-pages, nanohttpd, cast-framework-v3]

# Dependency graph
requires:
  - phase: 03-chromecast-foreground-service
    provides: CastRepository, CastPlaybackService, CastOptionsProvider base wiring

provides:
  - receiver.html hosted on GitHub Pages at https://tamerali-0.github.io/aircast-receiver/receiver.html
  - SubtitleChannel.kt with NAMESPACE constant and JSON message builders
  - CastOptionsProvider.kt reading CAST_APP_ID from BuildConfig
  - NanoHTTPD 2.3.1 dependency for Phase 6 subtitle file serving

affects: [06-subtitles-queue, 07-queue-management]

# Tech tracking
tech-stack:
  added:
    - NanoHTTPD 2.3.1 (org.nanohttpd:nanohttpd)
    - Cast Receiver Framework v3 (gstatic.com CDN — receiver HTML only)
  patterns:
    - Custom Cast receiver on GitHub Pages (separate repo: aircast-receiver)
    - BuildConfig field with local.properties fallback for unregistered App IDs
    - Cast.MessageReceivedCallback + JSON serialization for custom channel messages

key-files:
  created:
    - receiver/receiver.html
    - app/src/main/java/com/aircast/cast/SubtitleChannel.kt
    - app/src/main/java/com/aircast/cast/CastOptionsProvider.kt
  modified:
    - app/build.gradle.kts
    - gradle/libs.versions.toml
    - app/src/main/AndroidManifest.xml

key-decisions:
  - "receiver/ directory is a separate git repo (aircast-receiver) for GitHub Pages — not a submodule in main repo"
  - "CAST_APP_ID defaults to CC1AD845 via localProps.getProperty fallback so app compiles before Cast Developer Console registration"
  - "SubtitleChannel messages use kotlinx.serialization @Serializable data classes for type-safe JSON"
  - "Checkpoint (Cast Developer Console registration) skipped per instructions — CC1AD845 fallback used"

patterns-established:
  - "Custom channel pattern: Cast.MessageReceivedCallback + companion NAMESPACE const + Json.encodeToString builders"
  - "BuildConfig secret pattern: localProps.getProperty(key, fallback) in buildConfigField"

requirements-completed: []

# Metrics
duration: 15min
completed: 2026-03-16
---

# Phase 6 Plan 01: Custom Cast Receiver + SubtitleChannel Summary

**Cast Receiver Framework v3 HTML receiver with subtitle overlay hosted on GitHub Pages, SubtitleChannel Kotlin sender, and CastOptionsProvider wired to BuildConfig CAST_APP_ID**

## Performance

- **Duration:** ~15 min
- **Started:** 2026-03-16T14:10:00Z
- **Completed:** 2026-03-16T14:25:00Z
- **Tasks:** 2 (checkpoint skipped per instructions)
- **Files modified:** 6

## Accomplishments

- Custom Cast receiver HTML with subtitle overlay div at `fixed` position, custom channel listener on `urn:x-cast:com.aircast.subtitles` namespace — live at https://tamerali-0.github.io/aircast-receiver/receiver.html (HTTP 200 confirmed)
- SubtitleChannel.kt with NAMESPACE constant + buildStyleJson/buildTextJson/buildClearJson message builders using kotlinx.serialization
- CastOptionsProvider.kt reads CAST_APP_ID from BuildConfig (defaults to CC1AD845 until Cast Developer Console registration)
- AndroidManifest OPTIONS_PROVIDER_CLASS_NAME updated from DefaultCastOptionsProvider to com.aircast.cast.CastOptionsProvider
- NanoHTTPD 2.3.1 added to dependency graph for Phase 6 subtitle file serving
- Project assembles: BUILD SUCCESSFUL (41 tasks)

## Task Commits

1. **Task 1: Custom receiver HTML + GitHub Pages repo** - receiver committed to separate aircast-receiver repo (commit b352fdf in that repo), GitHub Pages enabled via API
2. **Task 2: SubtitleChannel + CastOptionsProvider + NanoHTTPD** - `cdcdb7d` (feat)

**Plan metadata:** (to be committed with SUMMARY + STATE)

## Files Created/Modified

- `receiver/receiver.html` - Cast Receiver Framework v3 player + subtitle-overlay div + custom channel listener
- `app/src/main/java/com/aircast/cast/SubtitleChannel.kt` - Custom Cast channel with NAMESPACE const and JSON message builders
- `app/src/main/java/com/aircast/cast/CastOptionsProvider.kt` - OptionsProvider reading BuildConfig.CAST_APP_ID
- `app/build.gradle.kts` - CAST_APP_ID BuildConfig field + NanoHTTPD implementation dependency
- `gradle/libs.versions.toml` - nanohttpd = "2.3.1" version + library entry
- `app/src/main/AndroidManifest.xml` - OPTIONS_PROVIDER_CLASS_NAME updated to com.aircast.cast.CastOptionsProvider

## Decisions Made

- Checkpoint (Cast Developer Console registration, $5 fee) skipped per execution instructions — CC1AD845 fallback used until user registers
- receiver/ created as standalone git repo (not main repo submodule) since GitHub Pages requires its own repo root
- Double `id=` attribute bug in plan's HTML sample corrected — only `id="subtitle-overlay"` retained

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Removed duplicate `id=` attribute on subtitle-overlay div**
- **Found during:** Task 1 (receiver.html creation)
- **Issue:** Plan's HTML sample had `<div id="subtitle-overlay" id="subs">` — duplicate id attribute, invalid HTML, `getElementById` would behave inconsistently
- **Fix:** Used only `id="subtitle-overlay"` (matching the getElementById call in the JS)
- **Files modified:** receiver/receiver.html
- **Verification:** Single id attribute, getElementById('subtitle-overlay') matches
- **Committed in:** Task 1 receiver repo commit (b352fdf)

---

**Total deviations:** 1 auto-fixed (Rule 1 - bug in plan's HTML sample)
**Impact on plan:** Trivial correctness fix. No scope creep.

## Issues Encountered

- receiver/ directory has its own .git, so `git add receiver/receiver.html` in the main aircast repo is blocked (nested git repo). The receiver lives in its own repo (aircast-receiver) for GitHub Pages purposes — this is intentional per plan design. The receiver.html file is tracked in the aircast-receiver repo only.

## User Setup Required

Cast Developer Console registration still needed to unlock custom receiver (custom subtitle styling on TV). Until then, app uses CC1AD845 (default Cast backdrop, no subtitle overlay):

1. Visit https://cast.google.com/u/0/publish/ (one-time $5 developer fee)
2. Add New Application → Custom Receiver → URL: `https://tamerali-0.github.io/aircast-receiver/receiver.html`
3. Copy the generated App ID (e.g. `A1B2C3D4`)
4. Add to `local.properties`: `CAST_APP_ID=A1B2C3D4`
5. Register your Chromecast device serial in the console (required while app is unpublished)
6. Rebuild — the TV should now show a black screen (custom receiver) instead of blue Cast backdrop

## Next Phase Readiness

- SubtitleChannel NAMESPACE and JSON builders ready for plans 02-05 to use
- NanoHTTPD dependency in place for local subtitle HTTP server
- GitHub Pages URL live and verified (HTTP 200)
- Plans 02-03 can proceed immediately (subtitle sync + style controls)

---
## Self-Check: PASSED

- receiver/receiver.html: FOUND
- SubtitleChannel.kt: FOUND
- CastOptionsProvider.kt: FOUND
- commit cdcdb7d: FOUND
- CAST_APP_ID in BuildConfig: FOUND
- NAMESPACE in SubtitleChannel.kt: FOUND
- NAMESPACE in receiver.html: FOUND

*Phase: 06-subtitles-queue*
*Completed: 2026-03-16*
