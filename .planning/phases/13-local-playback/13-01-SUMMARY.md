---
phase: 13-local-playback
plan: "01"
subsystem: local-player
tags: [exoplayer, compose, navigation, rotation, player-ui]
dependency_graph:
  requires: []
  provides: [LocalPlayerViewModel, LocalPlayerScreen, LocalPlayerRoute]
  affects: [AppNavGraph, Destinations]
tech_stack:
  added: []
  patterns: [HiltViewModel with @ApplicationContext, AndroidView(PlayerView), Player.Listener, DisposableEffect for system bar lifecycle]
key_files:
  created:
    - app/src/main/java/com/aircast/ui/player/LocalPlayerViewModel.kt
    - app/src/main/java/com/aircast/ui/player/LocalPlayerScreen.kt
  modified:
    - app/src/main/java/com/aircast/ui/navigation/Destinations.kt
    - app/src/main/java/com/aircast/ui/navigation/AppNavGraph.kt
decisions:
  - System bar hiding uses legacy SYSTEM_UI_FLAG_ flags (not WindowInsetsController) — compatible with minSdk 24 without API version guards
  - Controls auto-hide uses LaunchedEffect(controlsVisible) with delay(3000L) — clean coroutine pattern, no Handler leak
  - Seek bar position decoupled from polling via isDragging flag — prevents thumb jitter during drag (same pattern as CastControlScreen)
metrics:
  duration: "~2 min"
  completed_date: "2026-03-17"
  tasks_completed: 2
  files_changed: 4
---

# Phase 13 Plan 01: Local Player (ExoPlayer) Summary

**One-liner:** Full-screen ExoPlayer local player with custom controls overlay, rotation cycle, and system bar hiding via SYSTEM_UI_FLAG_IMMERSIVE_STICKY.

## What Was Built

### Task 1: LocalPlayerViewModel
- `LocalPlayerViewModel` (@HiltViewModel, @ApplicationContext) builds ExoPlayer in `init`
- `LocalPlayerUiState` tracks isPlaying, isBuffering, positionMs, durationMs, error, rotationMode
- `RotationMode` enum: SENSOR -> LANDSCAPE -> PORTRAIT -> SENSOR cycle
- `load(url, startPositionMs)` sets MediaItem with MIME type for .m3u8 (APPLICATION_M3U8) and .mkv (VIDEO_MATROSKA)
- 500ms position tick coroutine updates state while playing
- `cycleRotation()` updates state and returns new mode (caller applies setRequestedOrientation)
- `onCleared()` releases ExoPlayer

### Task 2: LocalPlayerScreen + Navigation
- `LocalPlayerRoute(url, title, startPositionMs)` data class added to Destinations.kt
- `LocalPlayerScreen` composable with AndroidView(PlayerView) fills screen, `useController = false`
- System bars hidden via legacy SYSTEM_UI_FLAG flags + FLAG_KEEP_SCREEN_ON; restored on disposal
- Controls overlay: top row (back, title, rotation button), bottom (seek bar, time labels, -10s/play-pause/+10s, "Cast to TV" placeholder stub for plan 13-02)
- Controls auto-hide after 3s via LaunchedEffect with delay
- Seek bar uses isDragging flag to decouple UI from position polling
- `composable<LocalPlayerRoute>` wired in AppNavGraph NavHost with `toRoute<LocalPlayerRoute>()`

## Deviations from Plan

None — plan executed exactly as written.

## Self-Check: PASSED

- LocalPlayerViewModel.kt: FOUND
- LocalPlayerScreen.kt: FOUND
- a8ec82f: FOUND (Task 1 commit)
- 52b7335: FOUND (Task 2 commit)
