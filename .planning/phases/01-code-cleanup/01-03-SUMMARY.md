---
phase: 1
plan: 3
subsystem: architecture
tags: [decomposition, viewmodel, download, hilt, singleton]
dependency_graph:
  requires: [01-01, 01-02]
  provides: [CastSessionCoordinator, PlaybackManager, DownloadScheduler, DownloadTaskRunner]
  affects: [CastViewModel, DownloadRepository, AppModule]
tech_stack:
  added: []
  patterns: [singleton-coordinator, thin-facade, callback-lambdas, scheduler-taskrunner]
key_files:
  created:
    - app/src/main/java/com/aircast/cast/CastSessionCoordinator.kt
    - app/src/main/java/com/aircast/cast/PlaybackManager.kt
    - app/src/main/java/com/aircast/download/DownloadScheduler.kt
    - app/src/main/java/com/aircast/download/DownloadTaskRunner.kt
  modified:
    - app/src/main/java/com/aircast/ui/cast/CastViewModel.kt
    - app/src/main/java/com/aircast/download/DownloadRepository.kt
    - app/src/main/java/com/aircast/di/AppModule.kt
decisions:
  - CastSessionCoordinator uses internal CoroutineScope (SupervisorJob + Main) not ViewModelScope — outlives ViewModel, cast state persists across navigations
  - PlaybackManager exposes lambda callbacks (onIsPlayingChanged, onPlaybackStateChanged, onPlayerError, onVolumeChanged) — decouples player state from ViewModel state update logic
  - DownloadRepository kept as 28-line thin facade for backward compatibility — ViewModels injecting it need zero changes
  - AppModule provideDownloadRepository removed — all new classes use @Singleton @Inject constructor, Hilt auto-provides
metrics:
  duration_s: 484
  tasks_completed: 4
  files_created: 4
  files_modified: 3
  completed_date: "2026-04-03"
---

# Phase 1 Plan 3: Decompose CastViewModel + Split DownloadRepository Summary

**One-liner:** Extracted CastSessionCoordinator (device/session/URL singleton) and PlaybackManager (playback controls singleton) from CastViewModel (556→154 lines), and split DownloadRepository into DownloadScheduler (public API) + DownloadTaskRunner (execution engine).

## Tasks Completed

| Task | Description | Commit |
|------|-------------|--------|
| 1.3.1 | Create CastSessionCoordinator | c031b12 |
| 1.3.2 | Create PlaybackManager + slim CastViewModel to 154 lines | 6b016f1 |
| 1.3.3 | Split DownloadRepository into Scheduler + TaskRunner | 9748b0e |
| 1.3.4 | Update DI modules + compilation fix | e7411bc |

## Verification Results

- CastViewModel: **154 lines** (requirement: under 200) ✓
- DownloadRepository: **28 lines** (thin facade) ✓
- DownloadScheduler: **225 lines** (requirement: under 300) ✓
- DownloadTaskRunner: **277 lines** (requirement: under 300) ✓
- All new classes injectable via @Singleton @Inject constructor ✓
- `./gradlew compileDebugKotlin` passes with zero errors ✓

## Decisions Made

1. **CastSessionCoordinator scope:** Uses its own `CoroutineScope(SupervisorJob() + Dispatchers.Main)` rather than ViewModelScope — this ensures cast state (selected device, session) survives screen navigations and ViewModel recreation.

2. **PlaybackManager callback pattern:** Exposes player state changes as nullable lambda properties (`onIsPlayingChanged`, etc.) rather than flows or a shared state object — keeps PlaybackManager generic and avoids coupling it to CastUiState.

3. **DownloadRepository as thin facade:** Kept the 28-line facade delegating to DownloadScheduler rather than removing DownloadRepository. This means all existing callers (DownloadViewModel, etc.) needed zero changes — backward compatible refactor.

4. **AppModule cleanup:** Removed the explicit `provideDownloadRepository` provider since DownloadRepository now uses `@Inject constructor`. Hilt auto-provides all four new classes without any explicit `@Provides` entries in AppModule or CastModule.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] DownloadTaskRunner missing `launch` import**
- **Found during:** Task 1.3.4 (compilation check)
- **Issue:** Redundant private extension function shadowed `kotlinx.coroutines.launch`, causing "Unresolved reference 'launch'" at the recursive call site
- **Fix:** Removed the private extension; added `import kotlinx.coroutines.launch` at the top of the file
- **Files modified:** `DownloadTaskRunner.kt`
- **Commit:** e7411bc

## Architecture Impact

```
Before:
  CastViewModel (556 lines) — device selection + session + URL proxying + playback + position tracking

After:
  CastSessionCoordinator @Singleton — device selection, session observation, castUrl dispatch, MediaController binding
  PlaybackManager @Singleton        — pause/resume/stop/seekTo, Player.Listener, position tick delegation
  CastViewModel @HiltViewModel      — thin coordinator: 154 lines, delegates everything, owns UI state

Before:
  DownloadRepository (567 lines) — public API + scheduling + byte-range download + HLS/DASH + merging + speed calc

After:
  DownloadScheduler @Singleton   — public API, concurrency limits, WiFi-only, slot waiting: 225 lines
  DownloadTaskRunner @Singleton  — byte-range execution, HLS/DASH dispatch, merge, speed calc: 277 lines
  DownloadRepository @Singleton  — 28-line facade delegating to DownloadScheduler
```

## Self-Check: PASSED

All created files verified on disk. All task commits verified in git history.
