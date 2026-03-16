---
phase: 07-m3u-iptv-local-media
plan: 01
subsystem: database
tags: [room, iptv, m3u, xmltv, epg, kotlin-flow, hilt, sax]

# Dependency graph
requires:
  - phase: 06-subtitles-queue
    provides: AirCastDatabase at version 1 with HistoryEntry and Bookmark entities

provides:
  - Room DB version 2 with autoMigration 1→2 and 3 new IPTV tables
  - IptvChannelEntity, EpgProgramEntity, IptvPlaylistEntity Room entities + DAOs
  - M3UParser: streaming EXTINF parser returning Sequence<IptvChannelEntity>
  - XmltvParser: SAX-based XMLTV parser returning List<EpgProgramEntity>
  - M3UFetcher: OkHttp URL fetcher + SAF URI bridge
  - IptvRepository: single-pass M3U load, EPG batch insert, delete/refresh
  - IptvViewModel: channels/groups/playlists StateFlow + search + group filter
  - 11 passing unit tests (M3UParserTest + XmltvParserTest) + 3 androidTests (IptvChannelDaoTest)

affects: [07-02-iptv-channel-browser, any plan adding IPTV UI]

# Tech tracking
tech-stack:
  added: [javax.xml.parsers.SAXParserFactory (JVM-native, no new dependency)]
  patterns: [single-pass M3U streaming parse, SAX XMLTV parsing, batch 500 Room inserts]

key-files:
  created:
    - app/src/main/java/com/aircast/domain/model/IptvChannelEntity.kt
    - app/src/main/java/com/aircast/domain/model/EpgProgramEntity.kt
    - app/src/main/java/com/aircast/domain/model/IptvPlaylistEntity.kt
    - app/src/main/java/com/aircast/data/db/IptvChannelDao.kt
    - app/src/main/java/com/aircast/data/db/EpgProgramDao.kt
    - app/src/main/java/com/aircast/data/db/IptvPlaylistDao.kt
    - app/src/main/java/com/aircast/iptv/M3UFetcher.kt
    - app/src/main/java/com/aircast/iptv/M3UParser.kt
    - app/src/main/java/com/aircast/iptv/XmltvParser.kt
    - app/src/main/java/com/aircast/iptv/IptvRepository.kt
    - app/src/main/java/com/aircast/iptv/IptvViewModel.kt
    - app/src/test/java/com/aircast/iptv/M3UParserTest.kt
    - app/src/test/java/com/aircast/iptv/XmltvParserTest.kt
    - app/src/androidTest/java/com/aircast/iptv/IptvChannelDaoTest.kt
    - app/src/test/resources/sample.m3u
    - app/src/test/resources/sample_epg.xml
    - app/schemas/com.aircast.data.db.AirCastDatabase/2.json
  modified:
    - app/src/main/java/com/aircast/data/db/AirCastDatabase.kt
    - app/src/main/java/com/aircast/di/AppModule.kt

key-decisions:
  - "XmlPullParserFactory replaced with javax.xml SAXParserFactory — XmlPullParserFactory.newInstance() is mocked in Android JVM tests (not-mocked exception), SAXParserFactory is JDK-native and works on both JVM tests and Android device"
  - "IptvRepository.loadPlaylist() uses single OkHttp pass with inline EXTINF parsing instead of M3UParser.parseM3U() to correctly assign real playlistId — avoids double-fetch the plan warned about"
  - "XmltvParser uses SAX ContentHandler pattern — event-driven, streams large EPG files without loading into memory"
  - "M3UParser.parseM3U() is a pure Sequence for testability; IptvRepository handles playlistId assignment and batching"

patterns-established:
  - "Single-pass streaming: M3U reader scans #EXTM3U header and EXTINF blocks in one lineSequence pass"
  - "Batch Room insert: channels and EPG programs inserted in chunks of 500 to bound memory"
  - "EPG load is separate suspend fun (loadEpg) — called by ViewModel after loadPlaylist, never blocks channel display"

requirements-completed: []

# Metrics
duration: 15min
completed: 2026-03-16
---

# Phase 7 Plan 01: M3U/IPTV Data Layer Summary

**Room DB v2 with autoMigration, streaming EXTINF/XMLTV parsers, IptvRepository + IptvViewModel StateFlows — full IPTV data layer ready for channel browser UI**

## Performance

- **Duration:** ~15 min
- **Started:** 2026-03-16T10:00:00Z
- **Completed:** 2026-03-16T10:15:00Z
- **Tasks:** 2
- **Files modified:** 19

## Accomplishments

- Room DB bumped from v1 to v2 with autoMigration 1→2; both schema JSONs present
- Streaming M3U parser (lineSequence, no full-file load) + XMLTV SAX parser with batch insert
- IptvViewModel exposes 7 StateFlows (channels, groups, playlists, selectedPlaylistId, searchQuery, selectedGroup, isLoading, error) driven by combine + flatMapLatest
- 11 JVM unit tests pass (6 M3UParserTest + 5 XmltvParserTest); 3 androidTest DAO tests written

## Task Commits

Each task was committed atomically:

1. **Task 1: Room v2 migration + entity + DAO layer** - `590aed3` (feat)
2. **Task 2: M3U parser, XMLTV parser, IptvRepository, IptvViewModel + unit tests** - `d84f61b` (feat)

**Plan metadata:** (docs commit follows)

## Files Created/Modified

- `IptvChannelEntity.kt` — Room @Entity for iptv_channels table with playlist/group/name indexes
- `EpgProgramEntity.kt` — Room @Entity for epg_programs table with channel_id/start_time indexes
- `IptvPlaylistEntity.kt` — Room @Entity for iptv_playlists table
- `IptvChannelDao.kt` — Flow queries: getByPlaylist, search, getGroups, getByGroup; suspend insertAll/delete/setFavorite
- `EpgProgramDao.kt` — Flow getUpcoming; suspend insertAll/deleteByPlaylist
- `IptvPlaylistDao.kt` — Flow getAll; suspend insert/delete/updateStats
- `AirCastDatabase.kt` — Bumped to version=2, added autoMigration 1→2, 5 new DAOs
- `AppModule.kt` — Added 3 DAO @Provides methods
- `M3UFetcher.kt` — OkHttp URL fetch + SAF URI open, returns BufferedReader
- `M3UParser.kt` — Streaming EXTINF parser (Sequence), extractEpgUrl from #EXTM3U header
- `XmltvParser.kt` — SAX-based XMLTV parser, parseXmltvTime("yyyyMMddHHmmss Z") → UTC Long
- `IptvRepository.kt` — Single-pass M3U load, loadEpg(playlistId, epgUrl), refreshPlaylist, deletePlaylist
- `IptvViewModel.kt` — HiltViewModel with combine+flatMapLatest channel flow, loadFromUrl/loadFromUri/deletePlaylist
- `M3UParserTest.kt` — 6 JVM tests for name, logo, group, blank tvg-name fallback, epgUrl
- `XmltvParserTest.kt` — 5 JVM tests for count, title, channelId, description, null desc
- `IptvChannelDaoTest.kt` — 3 androidTests: search, getByPlaylist filter, getGroups distinct
- `sample.m3u` / `sample_epg.xml` — Test fixtures (3-channel M3U + 2-program EPG)
- `2.json` — Room schema v2 diff (generated by KSP)

## Decisions Made

- **SAXParserFactory over XmlPullParserFactory:** XmlPullParserFactory.newInstance() is mocked in Android's JVM test stub (throws RuntimeException "not mocked"). SAXParserFactory is JDK-native and works identically on JVM tests and Android device. No new dependency needed.
- **Single-pass IptvRepository.loadPlaylist():** The plan's sample code had a double-fetch (first pass for epgUrl, second for channels). Implemented correctly as a single OkHttp stream with inline EXTINF parsing that also captures the #EXTM3U header on the first line.
- **M3UParser as pure object:** Keeps channelId assignment and batch-insert concerns in the repository; parser stays unit-testable with no Android dependencies.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Replaced XmlPullParserFactory with SAXParserFactory**
- **Found during:** Task 2 (XmltvParserTest execution)
- **Issue:** `XmlPullParserFactory.newInstance()` throws `RuntimeException: Method newInstance in org.xmlpull.v1.XmlPullParserFactory not mocked` in JVM unit tests — all 5 XmltvParserTest cases fail
- **Fix:** Rewrote XmltvParser to use `javax.xml.parsers.SAXParserFactory` with a `DefaultHandler` subclass. SAX events (startElement, characters, endElement) replace the XmlPullParser event loop. Functionally identical; no behavior change.
- **Files modified:** `app/src/main/java/com/aircast/iptv/XmltvParser.kt`
- **Verification:** All 5 XmltvParserTest cases pass on JVM; assembleDebug succeeds (Android runtime also supports SAX)
- **Committed in:** `d84f61b` (Task 2 commit)

---

**Total deviations:** 1 auto-fixed (Rule 1 - bug)
**Impact on plan:** Fix was required for tests to pass. SAX and XmlPullParser produce identical output; no scope creep.

## Issues Encountered

None beyond the XmlPullParserFactory mocking issue documented above.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Full IPTV data layer ready: Room v2 DB, DAOs, parsers, repository, ViewModel all in place
- IptvViewModel is `@HiltViewModel` and injectable — Plan 07-02 (IptvScreen channel browser) can use it immediately
- EPG `loadEpg(playlistId, epgUrl)` is a public suspend fun callable from ViewModel after playlist load
- IptvChannelDaoTest is in androidTest/ — requires connected device/emulator to run (same pattern as HistoryDaoTest)

---
*Phase: 07-m3u-iptv-local-media*
*Completed: 2026-03-16*

## Self-Check: PASSED

- FOUND: app/src/main/java/com/aircast/iptv/M3UParser.kt
- FOUND: app/src/main/java/com/aircast/iptv/XmltvParser.kt
- FOUND: app/src/main/java/com/aircast/iptv/IptvRepository.kt
- FOUND: app/src/main/java/com/aircast/iptv/IptvViewModel.kt
- FOUND: app/src/main/java/com/aircast/data/db/AirCastDatabase.kt (version=2)
- FOUND: app/schemas/com.aircast.data.db.AirCastDatabase/1.json
- FOUND: app/schemas/com.aircast.data.db.AirCastDatabase/2.json
- FOUND: commits 590aed3 and d84f61b
