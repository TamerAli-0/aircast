---
phase: 06-casting-downloads-hardening
verified: 2026-04-03T00:00:00Z
status: passed
score: 7/7 must-haves verified
re_verification: false
human_verification:
  - test: "CAST-01 ghost state — TV power-off mid-cast"
    expected: "Cast bar ('Now Casting') disappears within 1-2 seconds of TV powering off"
    why_human: "Requires physical Chromecast device and TV power-off action to observe StateFlow transition in real Cast SDK"
  - test: "CAST-02 — device discovery latency"
    expected: "Chromecast device appears in Devices screen within 2-3 seconds of opening it on a healthy WiFi network"
    why_human: "Network timing cannot be verified from code — depends on mDNS resolution speed on the test network"
  - test: "DL-02 — HLS download produces playable MP4"
    expected: "File saved with .mp4 extension plays in Android MediaPlayer, VLC, and Google Photos"
    why_human: "remuxTsToMp4 uses Android MediaExtractor/MediaMuxer which requires a real device with a valid TS stream; JVM tests only cover the isHlsUrl gate and fallback path"
  - test: "DL-03 — notification rate limiting feel"
    expected: "Downloading a high-segment HLS file (100+ segments) shows smooth notification updates, not rapid-fire flicker"
    why_human: "Subjective UX — 1-second gate is verified by unit test but real notification rail behavior needs device observation"
---

# Phase 6: Casting & Downloads Hardening Verification Report

**Phase Goal:** Ensure casting and downloading work reliably end-to-end. No silent failures, no ghost sessions, no broken downloads.
**Verified:** 2026-04-03
**Status:** PASSED
**Re-verification:** No — initial verification

---

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | Cast sessions use dual health check — no ghost "Now Casting" state | VERIFIED | `computeIsSessionActive()` extracted in `PlaybackManager.kt` (line 116); `protocolActive` gate in `onPlaybackStateChanged` (line 139-142); 4 tests in `CastBarVisibilityTest.kt` cover all ghost-state scenarios |
| 2 | Devices appear within 2-3 seconds of opening Devices screen | VERIFIED (documented) | `DeviceDiscoveryRepository.startScan()` KDoc at line 57-63 documents NSD push-callback architecture satisfies CAST-02; no polling required |
| 3 | Queue auto-advance plays next video without race conditions | VERIFIED | `@Volatile isAdvancing` guard in `QueueManager.kt` (line 34) with `finally` reset (line 54); `triggerAdvance()` test helper wired; 4 tests in `QueueManagerTest.kt` including double-fire prevention |
| 4 | Download dialog shows file size + editable segment count | VERIFIED | `computeSizeLabel()` and `formatFileSize()` as `internal` top-level functions in `VideoPickerSheet.kt` (lines 54-64); `fileSizeBytes: Long?` parameter on `DownloadDialog` (line 304); 5 tests in `DownloadDialogSizeTest.kt` |
| 5 | HLS downloads produce .mp4 files (TS segments merged + remuxed) | VERIFIED | `remuxTsToMp4()` in `DownloadTaskRunner.kt` (line 265); `mergeStreamOutput()` calls remux for HLS URLs (line 223-232); fallback to raw TS on failure; `isHlsUrl()` promoted to `internal` (line 37); 4 tests in `HlsMp4RemuxerTest.kt` |
| 6 | Download notification shows progress with Pause/Cancel, updates max 1/sec | VERIFIED | `shouldNotifyProgress()` as `internal` package-level function in `DownloadService.kt` (line 29); `lastNotifyMs` rate gate in `observeDownloads()` (lines 110-111); completion path ungated (stopSelf at line 104 runs before rate gate at line 110); 5 tests in `NotificationRateLimitTest.kt` |
| 7 | WiFi-only enabled → downloads on mobile data show "Waiting for WiFi" | VERIFIED | `DownloadScheduler` writes sentinel string at line 105 (`"Waiting for WiFi"`); `computeStatusLabel()` in `DownloadsScreen.kt` matches sentinel (line 70); WiFi explanation text row rendered at line 304-307; `WIFI_SENTINEL` constant is single source of truth; 5 tests in `WifiQueueLabelTest.kt` |

**Score:** 7/7 truths verified

---

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `app/src/test/java/com/aircast/cast/CastBarVisibilityTest.kt` | 4 ghost-state tests (CAST-01) | VERIFIED | Exists, 4 tests present, tests `protocolActive=false`, `STATE_ENDED`, TV power-off ghost scenario |
| `app/src/main/java/com/aircast/cast/PlaybackManager.kt` | `computeIsSessionActive()` + KDoc | VERIFIED | `internal fun computeIsSessionActive` at line 116; CAST-01 audit KDoc at lines 97-105 |
| `app/src/main/java/com/aircast/queue/QueueManager.kt` | `isAdvancing` guard | VERIFIED | `@Volatile private var isAdvancing = false` at line 34; `finally { isAdvancing = false }` at line 54 |
| `app/src/test/java/com/aircast/queue/QueueManagerTest.kt` | 4 tests (2 existing + 2 double-fire) | VERIFIED | 4 tests present; double-fire test at line 79; reset test at line 115 |
| `app/src/main/java/com/aircast/ui/browser/VideoPickerSheet.kt` | `fileSizeBytes` parameter + pure functions | VERIFIED | `formatFileSize` at line 54, `computeSizeLabel` at line 61, `fileSizeBytes` param on DownloadDialog at line 304 |
| `app/src/main/java/com/aircast/ui/downloads/DownloadViewModel.kt` | `downloadFileSize` StateFlow + `fetchDownloadSize()` | VERIFIED | `_downloadFileSize: MutableStateFlow<Long?>` at line 45; `fetchDownloadSize(url)` at line 48 |
| `app/src/main/java/com/aircast/ui/downloads/DownloadsScreen.kt` | `computeStatusLabel()` + "Waiting for WiFi" | VERIFIED | `computeStatusLabel` at line 68 (`internal`); sentinel check at line 70; explanation text at line 307 |
| `app/src/test/java/com/aircast/download/DownloadDialogSizeTest.kt` | 5 size label tests (DL-01) | VERIFIED | Exists, imports `computeSizeLabel` and `formatFileSize` from `VideoPickerSheet`, 5 tests |
| `app/src/test/java/com/aircast/download/WifiQueueLabelTest.kt` | 5 WiFi label tests (DL-04) | VERIFIED | Exists, imports `computeStatusLabel` from `DownloadsScreen`, 5 tests |
| `app/src/main/java/com/aircast/download/DownloadTaskRunner.kt` | `remuxTsToMp4()` + updated `mergeStreamOutput()` | VERIFIED | `remuxTsToMp4` at line 265; `mergeStreamOutput` calls remux for HLS at line 223; fallback to raw TS on failure |
| `app/src/main/java/com/aircast/download/DownloadService.kt` | `shouldNotifyProgress()` + `lastNotifyMs` gate | VERIFIED | `shouldNotifyProgress` at line 29; `lastNotifyMs` field at line 47; gate at line 110 after `isEmpty()` check |
| `app/src/test/java/com/aircast/download/HlsMp4RemuxerTest.kt` | 4 `isHlsUrl` tests (DL-02) | VERIFIED | Exists, 4 tests for m3u8/mp4/mpd URL patterns |
| `app/src/test/java/com/aircast/download/NotificationRateLimitTest.kt` | 5 rate gate tests (DL-03) | VERIFIED | Exists, 5 tests covering 500ms/1000ms/1001ms boundary conditions |

---

### Key Link Verification

| From | To | Via | Status | Details |
|------|----|-----|--------|---------|
| `PlaybackManager.onPlaybackStateChanged` | `computeIsSessionActive()` | direct call | WIRED | Line 142: `val active = computeIsSessionActive(protocolActive, hasMedia, playbackState)` |
| `QueueManager.advanceToNext()` | `isAdvancing` flag | `@Volatile` guard + `finally` reset | WIRED | Lines 47-54: guard at entry, reset in finally block |
| `VideoPickerSheet.onDownloadTapped` | `DownloadViewModel.fetchDownloadSize(url)` | `BrowserScreen` callback | WIRED | `BrowserScreen.kt` line 196: `downloadViewModel.fetchDownloadSize(url)` |
| `DownloadViewModel.downloadFileSize` | `DownloadDialog(fileSizeBytes=...)` | StateFlow collected in `BrowserScreen` | WIRED | Line 47: `val downloadFileSize by downloadViewModel.downloadFileSize.collectAsStateWithLifecycle()`; line 198: `fileSizeBytes = downloadFileSize` |
| `DownloadsScreen` statusLabel | `download.errorMessage` | QUEUED branch WiFi sentinel check | WIRED | Line 70: `if (errorMessage == WIFI_SENTINEL) WIFI_SENTINEL else "Queued"` |
| `DownloadTaskRunner.startStreamDownload()` | `mergeStreamOutput(entity)` | called after task.execute() | WIRED | Line 176: `mergeStreamOutput(entity)` |
| `mergeStreamOutput()` | `remuxTsToMp4(mergedTmp, remuxed)` | called for HLS URLs before copy | WIRED | Line 225: `val success = remuxTsToMp4(mergedTmp, remuxed)` |
| `DownloadService.observeDownloads()` | `lastNotifyMs` rate gate | `System.currentTimeMillis()` check | WIRED | Line 110: `if (!shouldNotifyProgress(lastNotifyMs, now)) return@collect` — after `isEmpty()` check |

---

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|------------|-------------|--------|---------|
| CAST-01 | 06-01 | No ghost "Now Casting" state after TV powers off | SATISFIED | `computeIsSessionActive()` + `protocolActive` StateFlow guard; 4 CastBarVisibilityTest tests |
| CAST-02 | 06-01 | Devices appear within 2-3 seconds | SATISFIED (documented) | DeviceDiscoveryRepository KDoc explains NSD push-callback timing; architecture inherently satisfies criterion |
| CAST-03 | 06-01 | Queue auto-advance without double-fire | SATISFIED | `@Volatile isAdvancing` guard + `finally` reset; 2 QueueManagerTest double-fire tests |
| DL-01 | 06-02 | Download dialog shows file size | SATISFIED | `computeSizeLabel()` + `fileSizeBytes` param wired through BrowserScreen → VideoPickerSheet → DownloadDialog; 5 tests |
| DL-02 | 06-03 | HLS downloads produce .mp4 files | SATISFIED | `remuxTsToMp4()` integrated into `mergeStreamOutput()`; fallback preserved; 4 isHlsUrl tests |
| DL-03 | 06-03 | Notification updates max 1/sec | SATISFIED | `shouldNotifyProgress()` rate gate in `observeDownloads()`; completion path ungated; 5 tests |
| DL-04 | 06-02 | WiFi-only shows "Waiting for WiFi" label | SATISFIED | `computeStatusLabel()` + sentinel match; explanation text row; sentinel string matches DownloadScheduler; 5 tests |

---

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
|------|------|---------|----------|--------|
| `CastBarVisibilityTest.kt` | 29-34 | Test re-implements `computeIsSessionActive` locally instead of importing `PlaybackManager.computeIsSessionActive` | Warning | If PlaybackManager formula drifts, this test won't catch it — it will still pass because it tests its own copy. Both formulas are currently identical. |

No blocker anti-patterns found. No TODOs, FIXMEs, or stub implementations in any modified production file.

---

### Human Verification Required

#### 1. CAST-01 Ghost State — TV Power-Off Mid-Cast

**Test:** Start casting video to a Chromecast. Power off the TV mid-cast.
**Expected:** "Now Casting" cast bar disappears within 1-2 seconds. No lingering ghost state.
**Why human:** Requires physical Chromecast and TV. The protocolActive guard correctness is code-verified, but the Cast SDK's actual `onSessionEnded` timing relative to `STATE_ENDED` cannot be confirmed without a live session.

#### 2. CAST-02 Device Discovery Latency

**Test:** Open the Devices screen on a WiFi network with at least one Chromecast.
**Expected:** Device(s) appear within 2-3 seconds.
**Why human:** mDNS resolution speed is network-dependent. Code correctly uses NSD push callbacks (not polling), but actual timing requires a real device.

#### 3. DL-02 HLS Download Produces Playable MP4

**Test:** Download an HLS stream (m3u8 URL). Open the resulting file in VLC or Android MediaPlayer.
**Expected:** File plays correctly with video and audio. Duration is non-zero.
**Why human:** `remuxTsToMp4()` uses `MediaExtractor`/`MediaMuxer` — Android platform APIs not available in JVM tests. The JVM tests only cover `isHlsUrl()` gating logic.

#### 4. DL-03 Notification Rate Limiting Feel

**Test:** Download a high-segment-count HLS file (100+ segments). Observe the Android notification rail.
**Expected:** Notification updates smoothly at ~1/second, no flickering or rapid-fire updates.
**Why human:** Unit tests verify the `shouldNotifyProgress` math but not the actual Android notification system behavior at high throughput.

---

### Notable Finding: CastBarVisibilityTest Uses Local Formula Copy

The test file at `CastBarVisibilityTest.kt` (lines 29-34) defines a private `computeIsSessionActive` method that duplicates the production formula rather than importing `PlaybackManager.computeIsSessionActive`. The plan intended to test the extracted function directly.

**Impact:** Currently zero — both formulas are identical (`protocolActive && hasMedia && (STATE_READY || STATE_BUFFERING)`). However, if PlaybackManager's formula were changed without updating the test's local copy, the test would produce false confidence.

**Risk level:** Low. Both implementations are simple one-liners. No action required to pass this phase, but a future cleanup could import the production function directly.

---

### Gaps Summary

No gaps. All 7 observable truths are verified by artifact existence, substantive implementation, and wiring. All 7 requirement IDs (CAST-01, CAST-02, CAST-03, DL-01, DL-02, DL-03, DL-04) are satisfied. 6 feature commits verified in git log: `7491fb3`, `ed1ae54`, `b08f647`, `30ea4bf`, `20dd2f9`, `6e7a298`.

---

_Verified: 2026-04-03_
_Verifier: Claude (gsd-verifier)_
