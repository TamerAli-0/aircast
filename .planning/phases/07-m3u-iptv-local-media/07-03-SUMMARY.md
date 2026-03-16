---
phase: 07-m3u-iptv-local-media
plan: 03
subsystem: local-media
tags: [localmedia, nanohttpd, http206, mediastore, permissions, compose]
dependency_graph:
  requires: []
  provides: [local-media-server, local-media-browser, local-media-cast-flow]
  affects: [LibraryScreen (07-02 wires Local Files tab)]
tech_stack:
  added: []
  patterns:
    - "NanoHTTPD HTTP 206 range-aware serving of content:// URIs"
    - "MediaStore video/audio queries with API 33 permission split"
    - "SharedFlow pendingCast: ViewModel emits URL, composable routes to onCastUrl lambda"
    - "@Inject constructor @Singleton — Hilt auto-provides without AppModule @Provides"
key_files:
  created:
    - app/src/main/java/com/aircast/localmedia/LocalMediaServer.kt
    - app/src/main/java/com/aircast/localmedia/LocalMediaRepository.kt
    - app/src/main/java/com/aircast/localmedia/LocalMediaViewModel.kt
    - app/src/main/java/com/aircast/ui/localmedia/LocalMediaScreen.kt
    - app/src/test/java/com/aircast/localmedia/MimeTypeTest.kt
  modified:
    - app/src/main/AndroidManifest.xml
decisions:
  - "LocalMediaViewModel does not inject CastViewModel — cross-ViewModel Hilt dependency avoided via pendingCast SharedFlow + onCastUrl lambda callback at composable level"
  - "AppModule.kt unchanged — LocalMediaServer and LocalMediaRepository use @Inject constructor @Singleton (same Hilt auto-provision pattern as SubtitleFileServer)"
  - "LibraryScreen wiring skipped — Plan 07-02 (Local Files tab) has not run yet; wiring happens in 07-02 Task 2"
metrics:
  duration: "4 min"
  completed: "2026-03-16"
  tasks_completed: 2
  tasks_total: 2
---

# Phase 7 Plan 3: Local Media Casting Summary

**One-liner:** NanoHTTPD LocalMediaServer with HTTP 206 range support + MediaStore browser + permission-aware LocalMediaScreen, all wired via SharedFlow cast delegation.

## What Was Built

### Task 1 — Core layer (commit `29d86db`)

**LocalMediaServer.kt** (`com.aircast.localmedia`)
- `@Singleton @Inject constructor` NanoHTTPD on port 0 (OS-assigned)
- `register(uri)` stores URI under UUID token, starts server on first call, returns `http://wifiip:port/media/{token}`
- `serve()` reads `Range:` header: if present and size known → HTTP 206 PARTIAL_CONTENT with `Content-Range` + `Accept-Ranges` headers
- Full response path: HTTP 200 with `Accept-Ranges: bytes` so clients know range requests are supported
- `getContentSize()` uses `OpenableColumns.SIZE` via ContentResolver query
- `getWifiIp()` matches SubtitleFileServer pattern (deprecated connectionInfo — same as rest of codebase)

**LocalMediaRepository.kt** (`com.aircast.localmedia`)
- File-level `EXTENSION_MIME_MAP` val (importable by JVM tests without Android context)
- `LocalMediaItem` data class: `contentUri, displayName, durationMs, sizeBytes, mimeType`
- `queryVideos()` / `queryAudio()` — `withContext(Dispatchers.IO)`, MediaStore column projection, API 33+ `getContentUri(VOLUME_EXTERNAL)` split, sorted by `DATE_ADDED DESC`
- Uses `ContentUris.withAppendedId` — no deprecated `MediaStore.MediaColumns.DATA`

**LocalMediaViewModel.kt** (`com.aircast.localmedia`)
- `videos`, `audio`, `isLoading`, `permissionDenied` StateFlows
- `pendingCast: SharedFlow<Pair<String, String>>` — emits (httpUrl, title) after `mediaServer.register(uri)`
- `castLocalFile(contentUri, displayName)` — registers URI, emits to pendingCast

**MimeTypeTest.kt** — 8 passing JVM unit tests for all 7 extensions + unknown

**AndroidManifest.xml** — 3 new permissions:
- `READ_EXTERNAL_STORAGE` with `maxSdkVersion="32"` (API 26-32)
- `READ_MEDIA_VIDEO` (API 33+)
- `READ_MEDIA_AUDIO` (API 33+)

### Task 2 — UI layer (commit `d66cb86`)

**LocalMediaScreen.kt** (`com.aircast.ui.localmedia`)
- `storagePermissions` computed property: API 33+ → READ_MEDIA_VIDEO + READ_MEDIA_AUDIO; else READ_EXTERNAL_STORAGE
- `rememberLauncherForActivityResult(RequestMultiplePermissions())` at composable scope
- `LaunchedEffect(Unit)` checks grants on first composition — loads immediately or launches launcher
- Permission-denied state: centered message + "Open Settings" button (`ACTION_APPLICATION_DETAILS_SETTINGS`)
- `LaunchedEffect(Unit)` collects `pendingCast` → calls `onCastUrl(url, title)`
- `TabRow` with "Videos" / "Audio" tabs; `mutableIntStateOf` for tab state
- `LinearProgressIndicator` while `isLoading`
- `LazyColumn` of `MediaFileCard` — keyed by `contentUri.toString()`
- `MediaFileCard`: Movie/MusicNote icon, displayName (ellipsis), `formatMs + formatBytes` subtitle, Cast IconButton
- `formatBytes`: GB/MB/KB/B formatting
- Self-contained: no CastViewModel dependency

**LibraryScreen.kt** — NOT modified (Plan 07-02 not yet executed; Local Files tab is created in 07-02 Task 2, which wires `LocalMediaScreen(onCastUrl = onCastUrl)` at tab index 2)

## Verification Results

| Check | Result |
|-------|--------|
| `./gradlew :app:assembleDebug` | PASS |
| MimeTypeTest (8 tests) | PASS |
| `PARTIAL_CONTENT` in LocalMediaServer | FOUND (line 68) |
| `READ_MEDIA_VIDEO` in manifest | FOUND (line 14) |
| `READ_EXTERNAL_STORAGE` + maxSdkVersion 32 | FOUND (lines 11-12, split across two lines per XML style) |
| `rememberLauncherForActivityResult` in LocalMediaScreen | FOUND (line 66) |
| `pendingCast` / `castLocalFile` in LocalMediaScreen | FOUND |

## Deviations from Plan

None — plan executed exactly as written.

(LibraryScreen modification not applicable — 07-02 has not run, which is the expected Wave 1 parallel scenario described in the plan: "If Plan 07-02 has NOT been executed yet, skip the LibraryScreen modification — it will be updated in Plan 07-02 Task 2.")

## Self-Check: PASSED

All files exist and both commits are verified in git log.
