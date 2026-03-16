---
status: awaiting_human_verify
trigger: "AirCast casting app has multiple bugs found during user testing"
created: 2026-03-16T00:00:00Z
updated: 2026-03-16T00:00:00Z
---

## Current Focus

hypothesis: Three distinct issues remain after v2 build: (1) DeviceCard uses Color.Transparent with no backing surface, (2) SpotifyScreen still imports and uses haze (hazeSource + HazeState), (3) CastControlScreen still imports haze (hazeSource + hazeEffect), (4) No pull-to-refresh on Devices screen
test: Read all affected files and confirm exact lines
expecting: Fix all three groups in one pass
next_action: Apply fixes to DevicesScreen, SpotifyScreen, CastControlScreen

## Symptoms

expected: App should discover TV devices, let user connect, browse sites fast, cast videos, and have a polished UI
actual: Multiple issues found during first real-device testing session
errors:
  - FATAL EXCEPTION: Key "MiTV-AFKR0-..." was already used (LazyColumn duplicate key) — FIXED by distinctBy in ViewModel
  - MALI DEBUG BAD ALLOC from gles_texture_egl_image_get_2d_template (GPU OOM) — Haze removal in progress
  - lowmemorykiller killing processes — AdMob disabled, LeakCanary disabled
  - AdMob "Unable to obtain a JavascriptEngine" — AdMob disabled
reproduction: Open app, browse to devices screen, observe transparent card backgrounds. Check SpotifyScreen/CastControlScreen for stale haze imports.
started: First real-device test 2026-03-16

## Eliminated

- hypothesis: LazyColumn duplicate key crash
  evidence: distinctBy { it.id } added in DevicesViewModel.devices combine block
  timestamp: 2026-03-16

- hypothesis: AdMob JS engine OOM
  evidence: AdMob disabled in build
  timestamp: 2026-03-16

- hypothesis: History saving every page navigation
  evidence: Auto-save removed, only saves on cast now
  timestamp: 2026-03-16

- hypothesis: Haze GPU OOM in most screens
  evidence: GlassComponents.kt replaced with solid translucent backgrounds. DevicesScreen and most screens updated.
  timestamp: 2026-03-16

## Evidence

- timestamp: 2026-03-16T00:01:00Z
  checked: DevicesScreen.kt DeviceCard
  found: containerColor = Color.Transparent (line 284), still imports LocalHazeState and hazeEffect/HazeTint (lines 54-56) but LocalHazeState is only assigned to val hazeState (line 275) and never used — no .hazeEffect modifier applied. Card is transparent with no background.
  implication: Card background needs to be surfaceColor.copy(alpha=0.85f). Stale haze imports can be removed.

- timestamp: 2026-03-16T00:02:00Z
  checked: SpotifyScreen.kt
  found: Imports HazeState, HazeTint, hazeEffect, hazeSource (lines 55-58). Uses hazeSource(screenHaze) on album art Box (line 253). HazeState screenHaze is remembered (line 175). No hazeEffect consumer found — the source is applied but effect is never consumed, so no actual blur runs. Still triggers haze library initialization.
  implication: Remove all haze imports and the hazeSource modifier — no functional loss since effect was never consumed.

- timestamp: 2026-03-16T00:03:00Z
  checked: CastControlScreen.kt
  found: Imports HazeState, HazeTint, hazeEffect, hazeSource (lines 67-70). Uses hazeSource(screenHazeState) on AsyncImage (line 153). screenHazeState is remembered (line 115). The bottom panel Box uses surfaceColor.copy(alpha=0.85f) — solid, not hazeEffect. hazeEffect is imported but NOT used as a modifier anywhere in the file. hazeSource IS used and will trigger GPU texture allocation.
  implication: Remove haze imports + hazeSource modifier from AsyncImage. No visible change since effect was never consumed.

- timestamp: 2026-03-16T00:04:00Z
  checked: DevicesScreen.kt pull-to-refresh
  found: No SwipeRefresh or PullToRefreshBox anywhere. Only a Refresh icon button in the header.
  implication: Need to add pull-to-refresh. Material3 ExperimentalMaterial3Api PullToRefreshBox is available (already OptIn in file).

## Resolution

root_cause: |
  1. DeviceCard containerColor = Color.Transparent with no haze blur behind it — cards are invisible
  2. SpotifyScreen uses hazeSource on album art (triggers GPU texture alloc) with no hazeEffect consumer — wasted GPU work + stale imports
  3. CastControlScreen uses hazeSource on AsyncImage (triggers GPU texture alloc) with no hazeEffect consumer — same issue
  4. No pull-to-refresh gesture on Devices screen
fix: |
  1. DeviceCard: Change containerColor to surfaceColor.copy(alpha=0.85f), remove stale LocalHazeState/hazeEffect/HazeTint imports
  2. SpotifyScreen: Remove HazeState/hazeEffect/hazeSource/HazeTint imports, remove hazeSource modifier, remove screenHaze remember
  3. CastControlScreen: Remove HazeState/hazeEffect/hazeSource/HazeTint imports, remove hazeSource modifier, remove screenHazeState remember
  4. DevicesScreen: Wrap LazyColumn area in PullToRefreshBox
verification: Build succeeds with zero errors (only deprecation warnings). Device not connected for live test.
files_changed:
  - app/src/main/java/com/aircast/ui/devices/DevicesScreen.kt
  - app/src/main/java/com/aircast/ui/spotify/SpotifyScreen.kt
  - app/src/main/java/com/aircast/ui/cast/CastControlScreen.kt
