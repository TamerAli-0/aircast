---
phase: 14-download-engine
plan: 01
subsystem: database
tags: [room, kotlin, hilt, migration, download-engine]

# Dependency graph
requires:
  - phase: 01-foundation
    provides: Room + Hilt DI infrastructure, AirCastDatabase v3 pattern
provides:
  - DownloadEntity: downloads table with status enum and segmented byte tracking
  - SegmentEntity: segments table with foreign key cascade and per-segment byte tracking
  - DownloadDao: 9-method DAO for all download + segment CRUD
  - AirCastDatabase v4 with AutoMigration(3->4)
  - provideDownloadDao Hilt singleton
affects:
  - 14-02-download-engine
  - 14-03-download-ui

# Tech tracking
tech-stack:
  added: []
  patterns:
    - Room AutoMigration for additive schema changes (no manual MigrationSpec needed)
    - Enum stored as String in Room queries (status IN ('QUEUED','DOWNLOADING','PAUSED'))
    - ForeignKey.CASCADE on segments.downloadId for parent-child cleanup

key-files:
  created:
    - app/src/main/java/com/aircast/domain/model/DownloadEntity.kt
    - app/src/main/java/com/aircast/domain/model/SegmentEntity.kt
    - app/src/main/java/com/aircast/data/db/DownloadDao.kt
  modified:
    - app/src/main/java/com/aircast/data/db/AirCastDatabase.kt
    - app/src/main/java/com/aircast/di/AppModule.kt

key-decisions:
  - "AutoMigration(3->4) used with no MigrationSpec — additive-only migration (two new tables), Room handles automatically"
  - "SegmentEntity uses ForeignKey.CASCADE on downloadId — deleting a download automatically removes all its segments"
  - "DownloadStatus and SegmentStatus enums defined in same file as their entity — not split into separate files"

patterns-established:
  - "Enum columns: Room stores Kotlin enums as String by default — DAO queries use string literals matching enum name()"

requirements-completed: [DL-04]

# Metrics
duration: 1min
completed: 2026-03-17
---

# Phase 14 Plan 01: Download Engine Schema Summary

**Room DB schema for segmented downloads: DownloadEntity + SegmentEntity entities, DownloadDao with 9 CRUD methods, AirCastDatabase bumped to v4 with AutoMigration(3->4), Hilt-injected DownloadDao singleton**

## Performance

- **Duration:** 1 min
- **Started:** 2026-03-17T03:40:13Z
- **Completed:** 2026-03-17T03:41:47Z
- **Tasks:** 2
- **Files modified:** 5

## Accomplishments
- DownloadEntity with DownloadStatus (5 values: QUEUED/DOWNLOADING/PAUSED/COMPLETED/FAILED), full segmented-download tracking fields
- SegmentEntity with SegmentStatus (4 values: PENDING/DOWNLOADING/COMPLETED/FAILED), ForeignKey cascade from downloadId
- DownloadDao with 9 methods covering insert, progress update, queries (active/all/by-id), status update, delete
- AirCastDatabase upgraded to v4 via additive AutoMigration(3->4) — no manual spec needed
- Hilt wiring via provideDownloadDao in AppModule

## Task Commits

Each task was committed atomically:

1. **Task 1: DownloadEntity + SegmentEntity domain models** - `fd99397` (feat)
2. **Task 2: DownloadDao + AirCastDatabase migration + AppModule wiring** - `8dddd48` (feat)

**Plan metadata:** TBD (docs: complete plan)

## Files Created/Modified
- `app/src/main/java/com/aircast/domain/model/DownloadEntity.kt` - downloads table entity with DownloadStatus enum
- `app/src/main/java/com/aircast/domain/model/SegmentEntity.kt` - segments table entity with ForeignKey cascade and SegmentStatus enum
- `app/src/main/java/com/aircast/data/db/DownloadDao.kt` - Room DAO with 9 CRUD methods
- `app/src/main/java/com/aircast/data/db/AirCastDatabase.kt` - bumped to version=4, added AutoMigration(3->4), registered new entities
- `app/src/main/java/com/aircast/di/AppModule.kt` - added provideDownloadDao @Singleton provider

## Decisions Made
- AutoMigration(3->4) used without MigrationSpec — both new tables are additive, Room handles this automatically
- SegmentEntity uses ForeignKey.CASCADE — deleting a DownloadEntity automatically removes all associated SegmentEntity rows
- Enums co-located with their entity files (not separated) — matches existing codebase simplicity

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered
None

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Schema contract is complete and injectable — Plan 02 (download engine service) and Plan 03 (download UI) can build against these types
- All exported types: DownloadEntity, DownloadStatus, SegmentEntity, SegmentStatus, DownloadDao

---
*Phase: 14-download-engine*
*Completed: 2026-03-17*
