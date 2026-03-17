---
phase: 17-per-site-settings
plan: 01
subsystem: database
tags: [room, dao, entity, migration, hilt, repository, per-site-settings]

# Dependency graph
requires:
  - phase: 14-download-engine
    provides: AutoMigration pattern (additive schema changes, no MigrationSpec)
provides:
  - SiteSettingsEntity Room entity (domain PK, nullable userAgent, nullable maxThreads)
  - SiteSettingsDao with upsert/getByDomain/deleteByDomain/getAll
  - AirCastDatabase v5 with AutoMigration(4->5)
  - SiteSettingsRepository injectable via Hilt
affects: [17-02, 17-03]

# Tech tracking
tech-stack:
  added: []
  patterns: [Room AutoMigration for additive table addition, @Singleton repository with @Inject constructor, @Upsert DAO operation]

key-files:
  created:
    - app/src/main/java/com/aircast/domain/model/SiteSettingsEntity.kt
    - app/src/main/java/com/aircast/data/db/SiteSettingsDao.kt
    - app/src/main/java/com/aircast/data/repository/SiteSettingsRepository.kt
  modified:
    - app/src/main/java/com/aircast/data/db/AirCastDatabase.kt
    - app/src/main/java/com/aircast/di/AppModule.kt

key-decisions:
  - "AutoMigration(4->5) requires no MigrationSpec — adding a new table is additive-only, Room handles it automatically"
  - "SiteSettingsRepository uses @Inject constructor @Singleton — no manual @Provides factory needed, AppModule provides it via explicit @Provides for clarity"

patterns-established:
  - "Per-site data modeled with domain as PK (no scheme, no www) — consistent bare domain key for URL-based lookups"
  - "Nullable fields mean 'use global default' — null userAgent = WebView default, null maxThreads = 8"

requirements-completed: [SITE-03, SITE-04, SITE-05]

# Metrics
duration: 2min
completed: 2026-03-17
---

# Phase 17 Plan 01: Per-Site Settings Data Layer Summary

**Room v5 data layer for per-site overrides: SiteSettingsEntity, SiteSettingsDao, AutoMigration(4->5), and injectable SiteSettingsRepository**

## Performance

- **Duration:** ~2 min
- **Started:** 2026-03-17T04:43:03Z
- **Completed:** 2026-03-17T04:44:29Z
- **Tasks:** 2
- **Files modified:** 5

## Accomplishments

- SiteSettingsEntity with domain as @PrimaryKey and nullable userAgent/maxThreads fields
- SiteSettingsDao with @Upsert, getByDomain, deleteByDomain, getAll(Flow)
- AirCastDatabase bumped to v5 with AutoMigration(4->5) — existing DB upgrades without crash
- SiteSettingsRepository with coroutine-friendly getSettings/upsert/deleteSettings/getAll
- AppModule wires SiteSettingsDao and SiteSettingsRepository as @Singleton

## Task Commits

Each task was committed atomically:

1. **Task 1: SiteSettingsEntity + SiteSettingsDao** - `9c533df` (feat)
2. **Task 2: Room v5 migration + SiteSettingsRepository + DI wiring** - `39f4c4b` (feat)

**Plan metadata:** (docs commit below)

## Files Created/Modified

- `app/src/main/java/com/aircast/domain/model/SiteSettingsEntity.kt` - Room entity, domain PK, nullable userAgent/maxThreads
- `app/src/main/java/com/aircast/data/db/SiteSettingsDao.kt` - DAO: upsert, getByDomain, deleteByDomain, getAll
- `app/src/main/java/com/aircast/data/repository/SiteSettingsRepository.kt` - Coroutine-friendly repository wrapping DAO
- `app/src/main/java/com/aircast/data/db/AirCastDatabase.kt` - Bumped version=5, added SiteSettingsEntity to entities, added siteSettingsDao()
- `app/src/main/java/com/aircast/di/AppModule.kt` - Added provideSiteSettingsDao and provideSiteSettingsRepository

## Decisions Made

- AutoMigration(4->5) without MigrationSpec: adding a new table is purely additive — Room generates the CREATE TABLE SQL automatically, same pattern as AutoMigration(3->4) in Phase 14.
- AppModule provides SiteSettingsRepository via explicit @Provides (not relying solely on @Inject constructor @Singleton auto-provision) — maintains consistency with all other repository provisions in this module.

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Plans 02 and 03 can now inject SiteSettingsRepository directly — no further setup needed.
- Domain key convention is bare domain (no scheme, no www) — callers must strip these before calling getSettings/upsert.

---
*Phase: 17-per-site-settings*
*Completed: 2026-03-17*

## Self-Check: PASSED
