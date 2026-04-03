# State: AirCast v3.0

## Project Reference

See: .planning/PROJECT.md (updated 2026-04-03)

**Core value:** Cast or download any video from any website to any screen, on any device, with zero friction.
**Current focus:** Phase 1 — Code Cleanup

## Current Phase

**Phase 1: Code Cleanup** — In Progress
**Current Plan:** 2 of N (plan 01-01 complete)

## Phase Status

| Phase | Name | Status | Progress |
|-------|------|--------|----------|
| 1 | Code Cleanup | In Progress | Plan 1 complete |
| 2 | Bug Sweep & Settings Sync | Pending | 0% |
| 3 | UI Overhaul | Pending | 0% |
| 4 | GeckoView Integration | Pending | 0% |
| 5 | Video Detection & Ad Blocker | Pending | 0% |
| 6 | Casting & Downloads Hardening | Pending | 0% |
| 7 | Play Store Launch | Pending | 0% |

## Decisions

| Phase | Decision |
|-------|----------|
| 1-1 | HeaderStore keyed by host (not URL) — O(sites) not O(requests), matches domain-fallback pattern |
| 1-1 | HeaderStore injected via BrowserViewModel (HiltViewModel) and exposed as val — no extra @EntryPoint needed |
| 1-1 | Preference fields use Flow.collect in init block — eliminates blocking .first() snapshots |

## Performance Metrics

| Phase | Plan | Duration (s) | Tasks | Files |
|-------|------|-------------|-------|-------|
| 1 | 01 | 321 | 5/5 | 7 |

---
*Last session: 2026-04-03 — Completed 01-01-PLAN.md (Extract HeaderStore + Fix Preference Flows)*
