# Phase 6: Casting & Downloads Hardening - Research

**Researched:** 2026-04-03
**Domain:** Android Kotlin / Cast SDK / HLS Downloads / Foreground Service Notifications
**Confidence:** HIGH — all findings sourced directly from live codebase

## Summary

Phase 6 is precision work on seven specific requirements across two subsystems (casting and downloads). The codebase is already well-structured from Phases 1-5; there is no architecture debt to pay. Each requirement maps to a targeted, isolated change: some are 10-line fixes, some are new Composable parameters, one (DL-02) requires adding a TS-to-MP4 remux step. None require new architectural layers.

**Critical pre-work check:** CAST-01 (dual health check) was partially addressed in Phase 2 (Plan 01), which added the `protocolActive` guard in `PlaybackManager.onPlaybackStateChanged`. However, the REQUIREMENTS.md spec for CAST-01 says "CastSession.isConnected + RemoteMediaClient.getMediaStatus != null" — the second condition (mediaStatus null check) was not implemented. The `CastSessionManager.isConnected` StateFlow fires when the Cast session is established, but the session can be connected while the receiver has no loaded media (mediaStatus == null). Phase 6 must audit whether the current guard satisfies the "no ghost state" requirement or whether the mediaStatus check still needs to be added.

**For downloads:** DL-02 (TS-to-MP4) is the heaviest lift. `HlsDownloadTask` currently produces a raw concatenated TS byte stream (not a valid MP4). The HLS spec uses MPEG-TS containers; Android's `MediaExtractor` + `MediaMuxer` stack can remux TS to MP4 in pure Java — no FFmpeg, no NDK. DL-03 (notification rate-limit) requires adding a `System.currentTimeMillis()` guard in `DownloadService.observeDownloads()` since Room Flow emits on every DB write. DL-04 (WiFi-only queue message) is already implemented at the scheduler level but the UI shows "Queued" not "Waiting for WiFi" for these downloads.

**Primary recommendation:** Execute in requirement order — CAST-01 audit first (cheapest, risk if wrong), then CAST-02/03, then DL-01 through DL-04. DL-02 is the only task requiring design work.

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| CAST-01 | Dual health check for cast sessions (CastSession.isConnected + RemoteMediaClient.getMediaStatus != null) | PlaybackManager already has protocolActive guard; need to verify if RemoteMediaClient.mediaStatus null check is still needed or if existing guard suffices |
| CAST-02 | Device discovery fast — devices appear within 2-3 seconds | NsdDiscoverySource uses NsdManager.DiscoveryListener (push, immediate); ConnectSDK devices land after 5s DONE timeout; Chromecast should be fast, ConnectSDK may be slower |
| CAST-03 | Queue auto-advance works without race conditions | QueueManager.advanceToNext() fires on STATE_ENDED; calls onAdvance lambda which calls castUrl — risk is STATE_ENDED firing before Chromecast session is fully ready for next load |
| DL-01 | Download dialog shows file size estimate + editable segments (defaults from Settings) | DownloadDialog composable exists in VideoPickerSheet.kt; it shows segment slider with default from prefs, but has no file size estimate row; need HEAD request before dialog shows |
| DL-02 | TS-to-MP4 conversion after HLS downloads | HlsDownloadTask produces raw TS bytes merged into _merged.tmp; mergeStreamOutput copies that file as-is; need MediaExtractor+MediaMuxer remux step after merge |
| DL-03 | Progress notification with pause/cancel actions (rate-limited, not spammy) | DownloadService.observeDownloads() fires nm.notify() on every Room Flow emission; SPEED_UPDATE_INTERVAL_MS=2000ms in DownloadTaskRunner but Room Flow may emit more frequently; need 1-second gate on notification update |
| DL-04 | WiFi-only mode queues downloads with "Waiting for WiFi" message | DownloadScheduler.enqueue() sets errorMessage="Waiting for WiFi" when wifiOnly && !isOnWifi(); but DownloadsScreen shows "Queued" chip and ignores errorMessage for QUEUED status items |
</phase_requirements>

## Standard Stack

### Core (already in project — no new dependencies needed)
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| Android MediaExtractor | built-in | Parse TS container tracks for remux | Platform API, no dependency |
| Android MediaMuxer | built-in | Write MP4 container from remuxed tracks | Platform API, produces valid .mp4 |
| Room Flow (DAO) | already in gradle | Download state observation in DownloadService | Project-wide DB layer |
| Cast SDK (gms.cast) | already in gradle | RemoteMediaClient.getMediaStatus() | Existing cast infrastructure |
| Kotlin Coroutines | already in gradle | Rate-limiting notification updates | Project-wide concurrency |

### No new libraries needed for this phase.
All work is modifications to existing classes, plus platform MediaExtractor/MediaMuxer APIs.

## Architecture Patterns

### What Already Exists

```
CastSessionCoordinator            — device selection + session lifecycle
  CastSessionManager              — Cast SDK session listener, isConnected StateFlow
  PlaybackManager                 — Player.Listener + protocol activity guard
  CastUrlDispatcher               — protocol routing + proxy

QueueManager                      — STATE_ENDED → advanceToNext() → onAdvance lambda
  QueueRepository                 — in-memory queue (dequeue returns next item)

DownloadScheduler                 — public API, WiFi-only gate, concurrency gate
  DownloadTaskRunner              — byte-range + HLS + DASH execution
    HlsDownloadTask               — segment fetch + AES-128 decrypt + concatenate
  DownloadService                 — foreground service + notification

VideoPickerSheet / DownloadDialog — UI for initiating downloads
```

### CAST-01: What Phase 2 Did vs What's Still Needed

Phase 2 added the `protocolActive` guard in `PlaybackManager.onPlaybackStateChanged`:
```kotlin
// Already implemented — PlaybackManager.kt line 113-117
val protocolActive = castSessionManager.isConnected.value ||
    airPlayProtocol.isSessionActive.value ||
    connectSdkProtocol.isSessionActive.value
val active = protocolActive && hasMedia &&
    (playbackState == Player.STATE_READY || playbackState == Player.STATE_BUFFERING)
```

CAST-01 spec: "CastSession.isConnected + RemoteMediaClient.getMediaStatus != null". The current check uses `castSessionManager.isConnected.value` as the Chromecast gate (a Phase 2 decision documented in STATE.md: "used isConnected.value from CastSessionManager as the Chromecast gate instead of remoteMediaClient.mediaStatus — simpler, directly reflects session health"). The Phase 2 decision was intentional. **CAST-01 audit action:** verify whether a ghost state is still reproducible — if a cast bar appears after the TV is turned off mid-cast, the mediaStatus null check is still needed.

### CAST-02: Discovery Speed

NsdDiscoverySource fires the `onServiceResolved` callback as soon as the mDNS resolve completes — typically under 1 second on a healthy network. The 5-second `delay(5_000)` in DeviceDiscoveryRepository is only for setting `ScanState.DONE` (the fallback if no ConnectSDK device arrives). Chromecast devices should appear well within 2-3 seconds. If they do not:

- Root cause is usually mDNS multicast being blocked or the `MulticastLock` not being held
- The lock is acquired at `startScan()` entry — verify it covers the full NSD callback period
- CAST-02 may already be satisfied; verification is the action here

### CAST-03: Queue Auto-Advance Race Condition

```kotlin
// QueueManager — current pattern
fun attach(player: Player) {
    player.addListener(object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                advanceToNext()
            }
        }
    })
}

private fun advanceToNext() {
    val next = queueRepository.dequeue() ?: return
    scope.launch {
        onAdvance?.invoke(next.mediaItem.url, next.mediaItem.title)  // calls castUrl
    }
}
```

Race condition risk: STATE_ENDED fires → advanceToNext() → castUrl dispatches to Chromecast → `castSessionManager.castVideo()` calls `remoteMediaClient?.load()` — but if `remoteMediaClient` is null at this instant (briefly after session transitions), the load silently fails. Fix: add null guard / retry logic in castUrl dispatch. LOW risk if the session stays healthy, but worth a defensive check.

### DL-01: File Size in Download Dialog

**What exists:** `DownloadDialog` in `VideoPickerSheet.kt` takes `url`, `suggestedFilename`, `defaultSegmentCount`. It shows filename + segment slider + folder picker. No file size row.

**What's needed:** Before showing the dialog, do a HEAD request to get `Content-Length`. This is already possible via `DownloadTaskRunner.fetchContentLength()` which exists and is tested. The result should be passed into `DownloadDialog` and shown as a formatted string ("~142 MB").

**Implementation pattern:**
- `VideoPickerSheet` needs to trigger a coroutine HEAD request when download is tapped (via `onDownloadTapped` callback that already exists)
- Result flows back to the dialog — use a `StateFlow<Long?>` in the parent ViewModel
- `DownloadDialog` gains a new `fileSizeBytes: Long?` parameter — shows "~X MB" when non-null, "Unknown size" when null

### DL-02: TS-to-MP4 Remux

**Current behavior:** `HlsDownloadTask.execute()` concatenates all `.ts` segment bytes into `{id}_merged.tmp`. `DownloadTaskRunner.mergeStreamOutput()` copies this file to the output path with `.mp4` extension. The file has `.mp4` extension but is raw MPEG-TS — Android's `MediaPlayer` may play it (MPEG-TS is partially supported) but most file managers, VLC-based players, and the `LocalMediaRepository` scanner expect real MP4.

**Remux approach — Android MediaExtractor + MediaMuxer:**
```kotlin
// Platform API — no external dependencies
// Source: Android developer docs / MediaMuxer since API 18
fun remuxTsToMp4(tsFile: File, mp4File: File) {
    val extractor = MediaExtractor()
    extractor.setDataSource(tsFile.absolutePath)

    val muxer = MediaMuxer(mp4File.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    val trackMap = mutableMapOf<Int, Int>()

    for (i in 0 until extractor.trackCount) {
        val format = extractor.getTrackFormat(i)
        val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
        if (mime.startsWith("video/") || mime.startsWith("audio/")) {
            trackMap[i] = muxer.addTrack(format)
        }
    }

    muxer.start()
    val buffer = ByteBuffer.allocate(1024 * 1024)
    val info = MediaCodec.BufferInfo()

    for ((srcTrack, dstTrack) in trackMap) {
        extractor.selectTrack(srcTrack)
        extractor.seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
        while (true) {
            info.offset = 0
            info.size = extractor.readSampleData(buffer, 0)
            if (info.size < 0) break
            info.presentationTimeUs = extractor.sampleTime
            info.flags = extractor.sampleFlags
            muxer.writeSampleData(dstTrack, buffer, info)
            extractor.advance()
        }
        extractor.unselectTrack(srcTrack)
    }

    muxer.stop()
    muxer.release()
    extractor.release()
}
```

**Limitation:** MediaExtractor+MediaMuxer with multi-track iteration has a known fragility: for files with both video and audio tracks, iterating tracks sequentially (unselectTrack/selectTrack) is the correct approach. The simpler single-pass approach (read from whichever track has data) requires interleaving logic. The multi-pass approach above is correct but reads the file twice (once per track). For a typical 500MB download, this is acceptable.

**Where to add:** A new `HlsMp4Remuxer` class (or function) called from `DownloadTaskRunner.mergeStreamOutput()` after the tmp file is in place. The tmp `.ts` file is deleted after remux. If remux fails, fall back to copying the raw TS (download is usable, just with wrong container label).

### DL-03: Notification Rate Limiting

**Current behavior:** `DownloadService.observeDownloads()` collects `dao.getAllDownloads()` (Room Flow). Room emits a new list on every `DAO.updateDownloadProgress()` call. `DownloadTaskRunner.updateSpeed()` has a 2-second gate (`SPEED_UPDATE_INTERVAL_MS = 2000`), but `updateStreamProgress()` (for HLS) has no gate — it calls `dao.updateDownloadProgress()` for every segment completion. A 1000-segment HLS download triggers 1000 emissions, each causing a notification update.

**Fix:** Add a 1-second rate-limit gate in `DownloadService.observeDownloads()`:
```kotlin
private var lastNotifyMs = 0L

private fun observeDownloads() {
    serviceScope.launch {
        dao.getAllDownloads().collect { downloads ->
            val now = System.currentTimeMillis()
            if (now - lastNotifyMs < 1000L && activeDownloads.isNotEmpty()) return@collect
            lastNotifyMs = now
            // ... existing notification logic
        }
    }
}
```

Note: `activeDownloads` must be computed before the gate check so we can still call `stopSelf()` when all downloads complete.

### DL-04: "Waiting for WiFi" UI

**Current behavior:** `DownloadScheduler.enqueue()` sets `errorMessage = "Waiting for WiFi"` and `status = QUEUED`. In `DownloadsScreen.kt`:
- `statusLabel` for `QUEUED` is hardcoded to `"Queued"` (line 194)
- The `errorMessage` row only renders for `FAILED` status (line 290)
- So a WiFi-queued download shows "Queued" chip with no explanation

**Fix:** In `DownloadsScreen` `statusLabel` computation, add:
```kotlin
DownloadStatus.QUEUED -> if (download.errorMessage == "Waiting for WiFi") "Waiting for WiFi" else "Queued"
```
And show the errorMessage text for QUEUED status when it matches the WiFi sentinel:
```kotlin
} else if (download.status == DownloadStatus.QUEUED && download.errorMessage == "Waiting for WiFi") {
    Text("WiFi required", ...)
}
```

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| TS-to-MP4 conversion | Custom TS parser / FFmpeg JNI | Android MediaExtractor + MediaMuxer | Platform API since API 18, no NDK, no Play Store policy risk |
| File size estimation | Background worker + DB polling | OkHttp HEAD request via existing DownloadTaskRunner.fetchContentLength() | Already exists, used in DownloadScheduler.enqueue() |
| Notification throttling | Custom EventBus / handler | Simple timestamp gate in collect lambda | Room Flow + timestamp is sufficient, no additional infrastructure |

**Key insight:** All the building blocks for every DL requirement already exist in the codebase. This phase is wiring + completion work, not architecture work.

## Common Pitfalls

### Pitfall 1: MediaMuxer with Multi-Track TS Files
**What goes wrong:** `MediaMuxer` writes tracks in the order they are added. If you add video track first, then audio, but write samples interleaved, the output MP4 may have A/V sync issues.
**Why it happens:** MPEG-TS interleaves samples by PTS; MP4 needs tracks written in any order but seeked correctly.
**How to avoid:** Use the multi-pass approach (process each track separately via `extractor.unselectTrack / selectTrack`). Less efficient but always correct.
**Warning signs:** Remuxed file plays but audio/video are out of sync on some players.

### Pitfall 2: MediaExtractor Failing on Concatenated TS
**What goes wrong:** `MediaExtractor.setDataSource(tsFile)` throws if the concatenated TS has a corrupt header at a segment boundary (some encoders don't produce byte-aligned PAT/PMT at every segment start).
**Why it happens:** HLS segment concatenation produces a valid stream if segments are MPEG-TS aligned, but some HLS streams use discontinuities.
**How to avoid:** Wrap remux in try-catch; fall back to copying the raw merged.tmp as-is. Log the failure so it can be investigated per-site.
**Warning signs:** DL-02 works on test videos but fails on some real-world HLS streams.

### Pitfall 3: Notification Rate Gate Swallowing Completion
**What goes wrong:** Rate gate prevents the "Downloads complete" notification from firing if it arrives within 1 second of the last progress update.
**Why it happens:** The `stopSelf()` branch and completion notification share the same collect block; a naive early-return skips both.
**How to avoid:** Compute `activeDownloads` before the rate gate, only gate the progress notification — always let the completion path through.

### Pitfall 4: DownloadDialog File Size Fetch Blocking UI
**What goes wrong:** HEAD request launched synchronously when download tapped — UI freezes until response.
**Why it happens:** `fetchContentLength()` is a suspend function that runs on `Dispatchers.IO`.
**How to avoid:** Launch via `viewModelScope.launch` in ViewModel, expose result as `StateFlow<Long?>` initialized to null. Dialog shows "Fetching size..." or "Unknown" until the flow emits.

### Pitfall 5: QueueManager Double-Dequeue
**What goes wrong:** `STATE_ENDED` fires twice (race between MediaController callback and remote state update), causing two dequeues and skipping a queue item.
**Why it happens:** MediaController STATE_ENDED can be delivered more than once in edge cases (buffering → ended transition).
**How to avoid:** Add an `isAdvancing: Boolean` flag or debounce (100ms) in `QueueManager.advanceToNext()` to prevent double-fire.

## Code Examples

### Pattern: DownloadDialog with File Size Parameter
```kotlin
// VideoPickerSheet.kt — extended DownloadDialog signature
@Composable
internal fun DownloadDialog(
    url: String,
    suggestedFilename: String,
    defaultSegmentCount: Int = 8,
    fileSizeBytes: Long? = null,          // NEW: null = loading or unknown
    onConfirm: (filename: String, segmentCount: Int, folderUri: String) -> Unit,
    onDismiss: () -> Unit
) {
    // Existing state vars...

    // File size display — add after filename field
    val sizeLabel = when {
        fileSizeBytes == null -> "Fetching size..."
        fileSizeBytes < 0L   -> "Unknown size"
        else                 -> "~${formatFileSize(fileSizeBytes)}"
    }
    Text(sizeLabel, style = MaterialTheme.typography.bodySmall,
         color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
}
```

### Pattern: HLS Remux in DownloadTaskRunner
```kotlin
// DownloadTaskRunner.kt — add after mergeStreamOutput
private suspend fun remuxTsToMp4(tsFile: File, mp4File: File): Boolean =
    withContext(Dispatchers.IO) {
        try {
            val extractor = MediaExtractor()
            extractor.setDataSource(tsFile.absolutePath)
            val muxer = MediaMuxer(mp4File.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            // ... full implementation from Architecture Patterns section above
            true
        } catch (e: Exception) {
            Log.e("HlsRemux", "Remux failed: ${e.message}")
            false
        }
    }
```

### Pattern: DL-04 "Waiting for WiFi" in DownloadsScreen
```kotlin
// statusLabel mapping — existing code + WiFi sentinel
val statusLabel = when (download.status) {
    DownloadStatus.QUEUED -> if (download.errorMessage == "Waiting for WiFi") "Waiting for WiFi" else "Queued"
    // ... rest unchanged
}
```

### Pattern: Notification Rate Gate in DownloadService
```kotlin
private var lastNotifyMs = 0L

private fun observeDownloads() {
    serviceScope.launch {
        dao.getAllDownloads().collect { downloads ->
            val activeDownloads = downloads.filter {
                it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED
            }
            // Always process completion — gate only progress updates
            val now = System.currentTimeMillis()
            if (activeDownloads.isEmpty()) {
                // completion path — not gated
                val completedCount = downloads.count { it.status == DownloadStatus.COMPLETED }
                if (completedCount > 0) { /* show completion notification */ }
                stopSelf(); return@collect
            }
            if (now - lastNotifyMs < 1_000L) return@collect
            lastNotifyMs = now
            // ... build and post progress notification
        }
    }
}
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| CastViewModel monolith (556 lines) | CastSessionCoordinator + PlaybackManager + CastUrlDispatcher | Phase 1 | Cast logic is now surgical to modify |
| Cast bar from MediaController state only | protocolActive guard + MediaController state | Phase 2 | Prevents ghost "Now Casting" in most cases |
| DownloadRepository as fat class | Thin DownloadRepository facade → DownloadScheduler + DownloadTaskRunner | Phase 1 | Download logic is isolated and testable |
| Hardcoded segment count in ViewModel | StateFlow combine(prefs, override) | Phase 2 | Segment count from Settings flows into dialog |
| WiFi-only guard missing | WiFi-only gate in DownloadScheduler.enqueue() with errorMessage sentinel | Phase 2 | Logic exists but UI doesn't surface it yet |

**Still missing (Phase 6 scope):**
- TS-to-MP4 remux step (DL-02)
- File size in dialog (DL-01)
- Notification rate limit (DL-03)
- "Waiting for WiFi" UI surface (DL-04)
- mediaStatus null check audit (CAST-01)
- Queue advance race condition guard (CAST-03)

## Open Questions

1. **CAST-01: Is mediaStatus null check still needed?**
   - What we know: Phase 2 implemented `protocolActive` guard instead of `remoteMediaClient.mediaStatus != null`; STATE.md documents this as intentional
   - What's unclear: whether a ghost cast bar is still reproducible after a TV is powered off
   - Recommendation: Audit test (turn on cast, power off TV, verify cast bar disappears). If ghost state still occurs, add the mediaStatus check to CastSessionManager; if not, CAST-01 is already satisfied

2. **CAST-02: Is discovery already fast enough?**
   - What we know: NsdDiscoverySource uses NSD push callbacks (fast); 5-second DONE timeout is for scan-state UI only
   - What's unclear: whether real-world Chromecast devices appear within 2-3 seconds on the Infinix baseline device
   - Recommendation: Verify on device. If slow, the bottleneck is likely the mDNS resolve step; adding a resolveService timeout would help

3. **DL-02: Multi-track interleaving correctness**
   - What we know: Multi-pass approach (one pass per track) is correct but reads the file twice
   - What's unclear: whether real-world HLS streams from news/video sites have consistent TS segment boundaries that MediaExtractor can parse
   - Recommendation: Test with at least 2 real HLS streams before shipping. Add graceful fallback to raw TS copy if remux fails.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 4 + kotlinx-coroutines-test |
| Config file | none — standard Gradle test runner |
| Quick run command | `./gradlew :app:test --tests "com.aircast.*" -x lint` |
| Full suite command | `./gradlew :app:test -x lint` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| CAST-01 | Ghost cast bar prevented: protocolActive=false → isSessionActive=false | unit | `./gradlew :app:test --tests "com.aircast.cast.CastBarVisibilityTest"` | ✅ exists |
| CAST-02 | Device appears within 2-3 seconds | manual | device test only | ❌ Wave 0 |
| CAST-03 | Queue advances once on STATE_ENDED (no double-fire) | unit | `./gradlew :app:test --tests "com.aircast.queue.QueueManagerTest"` | ✅ exists — verify covers double-fire |
| DL-01 | DownloadDialog renders fileSizeBytes as formatted string | unit | `./gradlew :app:test --tests "com.aircast.download.DownloadDialogSizeTest"` | ❌ Wave 0 |
| DL-02 | remuxTsToMp4 produces valid MP4 with video + audio tracks | unit | `./gradlew :app:test --tests "com.aircast.download.HlsMp4RemuxerTest"` | ❌ Wave 0 |
| DL-03 | Notification not posted twice within 1 second | unit | `./gradlew :app:test --tests "com.aircast.download.NotificationRateLimitTest"` | ❌ Wave 0 |
| DL-04 | QUEUED + "Waiting for WiFi" errorMessage → statusLabel = "Waiting for WiFi" | unit | `./gradlew :app:test --tests "com.aircast.download.WifiQueueLabelTest"` | ❌ Wave 0 |

### Sampling Rate
- **Per task commit:** `./gradlew :app:test --tests "com.aircast.cast.*" --tests "com.aircast.queue.*" --tests "com.aircast.download.*" -x lint`
- **Per wave merge:** `./gradlew :app:test -x lint`
- **Phase gate:** Full suite green before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] `app/src/test/java/com/aircast/download/DownloadDialogSizeTest.kt` — covers DL-01
- [ ] `app/src/test/java/com/aircast/download/HlsMp4RemuxerTest.kt` — covers DL-02 (requires test TS fixture)
- [ ] `app/src/test/java/com/aircast/download/NotificationRateLimitTest.kt` — covers DL-03
- [ ] `app/src/test/java/com/aircast/download/WifiQueueLabelTest.kt` — covers DL-04 (pure Kotlin label logic, no Android deps)
- CAST-02 has no automated test — manual only (device + stopwatch)

## Sources

### Primary (HIGH confidence)
- Live codebase direct read: `PlaybackManager.kt`, `CastSessionManager.kt`, `CastSessionCoordinator.kt`, `CastUrlDispatcher.kt` — cast session health logic
- Live codebase direct read: `HlsDownloadTask.kt`, `DownloadTaskRunner.kt`, `DownloadScheduler.kt`, `DownloadService.kt` — download pipeline
- Live codebase direct read: `VideoPickerSheet.kt`, `DownloadsScreen.kt`, `DownloadViewModel.kt` — UI layer
- Live codebase direct read: `NsdDiscoverySource.kt`, `DeviceDiscoveryRepository.kt` — discovery timing
- Live codebase direct read: Phase 2 SUMMARYs — what was already done vs what remains
- Android platform docs (training data HIGH confidence): MediaExtractor/MediaMuxer APIs stable since API 18, widely documented

### Secondary (MEDIUM confidence)
- STATE.md Phase 2-1 decision: "used isConnected.value from CastSessionManager as the Chromecast gate instead of remoteMediaClient.mediaStatus — simpler, directly reflects session health" — documents intentional departure from CAST-01 full spec

### Tertiary (LOW confidence)
- TS segment boundary concatenation compatibility with MediaExtractor — based on general HLS knowledge; actual behavior on real-world streams needs device testing (DL-02 open question)

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — all existing, no new dependencies
- Architecture (what changed / what remains): HIGH — sourced directly from code
- DL-02 remux correctness: MEDIUM — platform API well-known, real-world TS compatibility LOW until device-tested
- CAST-01 remaining gap: MEDIUM — Phase 2 decision was documented, actual ghost-state repro needs verification
- Pitfalls: HIGH — sourced from code structure and known Android patterns

**Research date:** 2026-04-03
**Valid until:** Stable — no fast-moving dependencies; valid indefinitely for this codebase
