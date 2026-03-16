---
phase: 07-m3u-iptv-local-media
plan: 02
subsystem: ui-iptv
tags: [iptv, m3u, epg, compose, library-screen, tabs, cast]
dependency_graph:
  requires: [07-01]
  provides: [IptvScreen, LibraryScreen-3tabs]
  affects: [AppNavGraph, LibraryScreen, IptvViewModel]
tech_stack:
  added: []
  patterns:
    - Two-level internal navigation via selectedPlaylistId state (no new nav route)
    - SAF file launcher declared at composable scope (hard constraint)
    - Per-channel EPG via getEpg() fun returning Flow<List<EpgProgramEntity>> from ViewModel
    - TabRow expansion pattern for sub-tabs within a bottom nav destination
key_files:
  created:
    - app/src/main/java/com/aircast/ui/iptv/IptvScreen.kt
  modified:
    - app/src/main/java/com/aircast/iptv/IptvViewModel.kt
    - app/src/main/java/com/aircast/ui/library/LibraryScreen.kt
    - app/src/main/java/com/aircast/ui/navigation/AppNavGraph.kt
decisions:
  - id: clearPlaylistSelection
    choice: Added clearPlaylistSelection() to IptvViewModel instead of selectPlaylist(-1L)
    why: selectPlaylist(Long) cannot set _selectedPlaylistId to null; dedicated method needed for back navigation
  - id: local-files-tab-uses-localmediascreen
    choice: Local Files tab wires LocalMediaScreen (from 07-03) directly instead of placeholder stub
    why: 07-03 was already complete — using the real implementation is strictly better than a placeholder
metrics:
  duration: 3m 15s
  completed: 2026-03-16
  tasks_completed: 2
  tasks_total: 2
---

# Phase 7 Plan 02: IPTV Channel Browser UI Summary

**One-liner:** Full IPTV channel browser (playlist manager → channel list with search/filter/EPG/cast) embedded in a 3-tab LibraryScreen via IptvViewModel + Coil 3.x AsyncImage.

## What Was Built

### IptvScreen.kt (495 lines)
Stateful composable with two internal navigation levels driven by `selectedPlaylistId`:

**Playlist list view** (when no playlist selected):
- `LazyColumn` of `PlaylistCard` composables — name, channel count, last-refreshed date
- Each card has Refresh and Delete `IconButton`s
- FAB opens `AddPlaylistDialog`: name field, M3U URL field, "Pick local file" button
- SAF launcher (`rememberLauncherForActivityResult(OpenDocument())`) declared at `IptvScreen` composable scope — hard SAF constraint
- URL submit → `viewModel.loadFromUrl(name, url)`; file selected → `viewModel.loadFromUri(uri)`

**Channel browser view** (when playlist selected):
- `TopAppBar` with back arrow (calls `clearPlaylistSelection()`) + playlist name
- `OutlinedTextField` search bar bound to `viewModel.searchQuery`
- `LazyRow` of `FilterChip` group filters — "All" chip + one per group from `viewModel.groups`
- `LazyColumn` of `ChannelCard` composables
- `LinearProgressIndicator` when loading; empty state text when no results

**ChannelCard:**
- `AsyncImage` (Coil 3.x `coil3.compose`) for channel logo (48dp, `ContentScale.Fit`), fallback `Icons.Default.Tv`
- Channel name (`bodyMedium`), group title (`bodySmall`, primary color), EPG now/next (`bodySmall`/`labelSmall`)
- Cast `IconButton` → `onCastUrl(channel.streamUrl, channel.name)`
- EPG via `viewModel.getEpg(channel.epgId).collectAsStateWithLifecycle(emptyList())`
- Error displayed via `SnackbarHostState` + `LaunchedEffect(error)`

### IptvViewModel.kt (updated)
- Added `EpgProgramDao` injection parameter
- Added `fun getEpg(channelId: String): Flow<List<EpgProgramEntity>>` backed by `epgDao.getUpcoming(channelId, System.currentTimeMillis())`
- Added `fun clearPlaylistSelection()` — sets `_selectedPlaylistId.value = null` and resets search/group filters
- `selectPlaylist()` now also clears search and group filter on selection

### LibraryScreen.kt (expanded)
- Replaced single-content layout with `TabRow` (3 tabs: History / IPTV / Local Files)
- History content extracted into `HistoryTabContent(history, onCastUrl, onDelete)` — identical behavior, pure refactor
- Tab 1: `IptvScreen(onCastUrl = onCastUrl)`
- Tab 2: `LocalMediaScreen(onCastUrl = onCastUrl)` (implemented in 07-03)
- `HistoryCard` and `formatMs` private functions unchanged

### AppNavGraph.kt (updated)
- `composable<LibraryRoute>`: injects `CastViewModel = hiltViewModel()`, passes `onCastUrl = { url, title -> castViewModel.castUrl(url, title); navController.navigate(CastControlRoute) }`
- Matches BrowserScreen cast wiring pattern from Phase 5
- Bottom nav bar: 5 items unchanged

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 2 - Missing Critical Functionality] Added `getEpg()` + `clearPlaylistSelection()` to IptvViewModel**
- **Found during:** Task 1 — IptvScreen calls `viewModel.getEpg()` which didn't exist in the plan's 07-01 IptvViewModel
- **Issue:** IptvViewModel lacked `getEpg(channelId)` method and had no way to null-out `selectedPlaylistId` (only `selectPlaylist(Long)` existed)
- **Fix:** Added `EpgProgramDao` injection, `getEpg()` returning `epgDao.getUpcoming()` flow, `clearPlaylistSelection()` for proper null reset; `selectPlaylist()` now also clears filters
- **Files modified:** `IptvViewModel.kt`
- **Commit:** 38922ce

**2. [Rule 2 - Missing Critical Functionality] Local Files tab wires LocalMediaScreen instead of placeholder stub**
- **Found during:** Task 2 — 07-03 was already complete with a full `LocalMediaScreen` implementation
- **Issue:** Plan called for a `LocalFilesTabPlaceholder()` stub, but 07-03 was committed before 07-02; the real implementation was available
- **Fix:** Used `LocalMediaScreen(onCastUrl = onCastUrl)` directly at tab index 2 — no placeholder needed
- **Files modified:** `LibraryScreen.kt`
- **Commit:** a30a467

## Commits

| Hash | Message |
|------|---------|
| 38922ce | feat(07-02): IptvScreen — playlist manager, channel browser, EPG + cast |
| a30a467 | feat(07-02): LibraryScreen 3-tab expansion + AppNavGraph cast wiring |

## Self-Check: PASSED

| Item | Status |
|------|--------|
| IptvScreen.kt | FOUND |
| LibraryScreen.kt | FOUND |
| AppNavGraph.kt | FOUND |
| IptvViewModel.kt | FOUND |
| commit 38922ce | FOUND |
| commit a30a467 | FOUND |
