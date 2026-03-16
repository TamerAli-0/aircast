# Phase 6: Subtitles + Queue - Research

**Researched:** 2026-03-16
**Domain:** Google Cast custom receiver, subtitle engines (SRT/VTT/ASS), OpenSubtitles API, queue management, sleep timer
**Confidence:** MEDIUM — Cast custom receiver architecture is well-documented; Media3/CastPlayer subtitle limitations are confirmed by open GitHub issues; OpenSubtitles rate limits are from multiple corroborated sources

---

## Summary

Phase 6 is the most architecturally significant phase in the project. The user's #1 priority — subtitle position/font/color/size editing with real-time reflection on the TV — is **impossible** with the default Cast receiver (CC1AD845). Achieving full subtitle style control requires building and hosting a custom Cast receiver WebApp (an HTML/JS page served over HTTPS). This is the core architectural decision that unlocks everything else.

The cast infrastructure (CastPlayer + CastPlaybackService + ChromecastProtocol) built in Phase 3 uses Media3's Player abstraction. For subtitle track control, Media3's CastPlayer does NOT yet expose `setActiveMediaTracks` natively (GitHub issue #509, still open as of 2024). The workaround is accessing `RemoteMediaClient` directly via `CastContext.getSharedInstance()?.sessionManager?.currentCastSession?.remoteMediaClient`. This is the path to call `setActiveMediaTracks(longArrayOf(trackId))` and `setTextTrackStyle(style)`.

The custom receiver pattern uses a Cast custom channel (`urn:x-cast:com.aircast.subtitles`) to let the Android sender push subtitle style updates (font, color, position, sync offset) to the receiver in real time. The receiver renders subtitles in a custom HTML `<div>` overlay rather than relying on the native `<video>` text track renderer — this is what gives full CSS positioning freedom.

**Primary recommendation:** Build a custom Cast receiver as a single static HTML file hosted on GitHub Pages (free HTTPS, zero server cost). Use a custom channel namespace for real-time style commands. For subtitle parsing on Android, write minimal hand-rolled SRT and VTT parsers (they are trivially simple), and skip ASS for v1 — ASS parsing requires a full renderer and none of the main video hosts use it. Use `RemoteMediaClient` directly (bypassing Media3 abstraction) for subtitle track operations.

---

## Standard Stack

### Core
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| Google Cast SDK (play-services-cast-framework) | via gms (bundled) | CastSession, RemoteMediaClient, MediaTrack, TextTrackStyle, custom channel | Only official Android Cast sender API |
| Media3 CastPlayer | 1.9.2 (already in project) | Player interface for cast playback | Already integrated in Phase 3 |
| OkHttp | 5.0.0 (already in project) | Download subtitle files from URL, OpenSubtitles API calls | Already in project |
| Kotlin Coroutines | stdlib (already in project) | Async subtitle download, timer, queue ops | Standard in project |
| Room | 2.7.1 (already in project) | Persist queue items, history with resume | Already integrated |
| DataStore Preferences | 1.1.1 (already in project) | Persist subtitle style preferences | Already integrated |
| NanoHTTPD | 2.3.1 | Serve local subtitle files over HTTP so Cast receiver can fetch them | Lightweight embedded HTTP server, used in FlipDroid already on this team |

### Supporting
| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| Ktor CIO (server) | 2.3.x | Alternative to NanoHTTPD for local subtitle serving | Use if Ktor is preferred over NanoHTTPD; NanoHTTPD is simpler for this single use |
| kotlinx.serialization | 1.7.3 (already in project) | Serialize/deserialize subtitle style messages to JSON for custom channel | Already in project |

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Custom receiver on GitHub Pages | Firebase Hosting | Same cost (free), GitHub Pages easier to manage for a static file with no backend |
| Hand-rolled SRT parser | subtitle_app_utils library | Library adds AAR overhead; SRT is 20 lines of Kotlin regex, hand-roll is better |
| NanoHTTPD | Android asset server trick | NanoHTTPD gives real HTTP with CORS headers, which Cast receiver requires for VTT loading |
| RemoteMediaClient direct access | Media3 TrackSelection API | Media3 issue #509 means Track selection is not wired to Cast — direct RMC is the only working path |

**Installation (new dependencies only):**
```
// NanoHTTPD — local subtitle HTTP server
implementation("org.nanohttpd:nanohttpd:2.3.1")
```

---

## Architecture Patterns

### Recommended Project Structure
```
app/src/main/java/com/aircast/
├── subtitle/
│   ├── SubtitleParser.kt          # SRT + VTT parsers (hand-rolled)
│   ├── SubtitleSyncEngine.kt      # Applies offset to cue list
│   ├── SubtitleFileServer.kt      # NanoHTTPD server on random port
│   ├── OpenSubtitlesClient.kt     # REST API client (OkHttp)
│   └── SubtitleRepository.kt     # Coordinates parser + API + file server
├── queue/
│   ├── QueueRepository.kt         # In-memory queue (StateFlow<List<QueueItem>>)
│   ├── QueueManager.kt            # Add/remove/reorder/auto-advance logic
│   └── QueueViewModel.kt          # UI state for QueueScreen
├── cast/
│   ├── CastCustomChannel.kt       # urn:x-cast:com.aircast.subtitles custom channel
│   └── (existing ChromecastProtocol.kt, CastViewModel.kt)
├── data/db/
│   └── (existing HistoryDao.kt — add updateProgress + findByVideoUrl methods)
├── domain/model/
│   ├── SubtitleCue.kt             # Parsed cue: startMs, endMs, text
│   ├── SubtitleStyle.kt           # fontSizeSp, colorHex, bgColorHex, positionY (0.0-1.0)
│   └── (existing SubtitleTrack.kt, SubtitleFormat.kt, QueueItem.kt)
├── ui/
│   ├── queue/
│   │   └── QueueScreen.kt         # Replace stub with full LazyColumn + DragDrop
│   ├── subtitles/
│   │   ├── SubtitlePanel.kt       # Bottom sheet: search, load file, style controls
│   │   └── SubtitleViewModel.kt   # Subtitle state, sync offset, style
│   └── cast/
│       └── CastViewModel.kt       # Extend: subtitle track sending, history recording
└── receiver/
    └── (hosted separately — see Custom Receiver section)
```

### Pattern 1: Custom Cast Receiver WebApp

**What:** A single static `receiver.html` file hosted at a public HTTPS URL (e.g., `https://TamerAli-0.github.io/aircast-receiver/receiver.html`). The Cast SDK loads this URL instead of the default receiver.

**When to use:** Required for any subtitle style control on Chromecast.

**Registration:** One-time $5 fee at `cast.google.com/u/0/publish/`. After registration, you receive an App ID (e.g., `A1B2C3D4`) that replaces `CC1AD845` in the Android sender's `CastOptionsProvider`.

**Receiver HTML skeleton:**
```html
<!-- Source: https://developers.google.com/cast/docs/web_receiver/basic -->
<!DOCTYPE html>
<html>
<head>
  <script src="//www.gstatic.com/cast/sdk/libs/caf_receiver/v3/cast_receiver_framework.js"></script>
  <style>
    #subtitle-overlay {
      position: absolute;
      bottom: 10%;   /* default; overridden by style messages */
      left: 50%;
      transform: translateX(-50%);
      text-align: center;
      pointer-events: none;
      z-index: 100;
      font-size: 32px;    /* overridden by style messages */
      color: #FFFFFF;     /* overridden by style messages */
      text-shadow: 2px 2px 4px #000000;
    }
  </style>
</head>
<body>
  <cast-media-player></cast-media-player>
  <div id="subtitle-overlay"></div>

  <script>
    const context = cast.framework.CastReceiverContext.getInstance();
    const playerManager = context.getPlayerManager();

    // Custom channel for style + sync messages from Android sender
    const NAMESPACE = 'urn:x-cast:com.aircast.subtitles';
    context.addCustomMessageListener(NAMESPACE, (event) => {
      const msg = JSON.parse(event.data);
      if (msg.type === 'STYLE') {
        const el = document.getElementById('subtitle-overlay');
        if (msg.fontSize) el.style.fontSize = msg.fontSize + 'px';
        if (msg.color) el.style.color = msg.color;
        if (msg.bgColor) el.style.backgroundColor = msg.bgColor;
        if (msg.positionY !== undefined) {
          el.style.bottom = (msg.positionY * 100) + '%';
          el.style.top = 'auto';
        }
      }
      if (msg.type === 'SUBTITLE_TEXT') {
        document.getElementById('subtitle-overlay').innerText = msg.text;
      }
      if (msg.type === 'SUBTITLE_CLEAR') {
        document.getElementById('subtitle-overlay').innerText = '';
      }
    });

    context.start();
  </script>
</body>
</html>
```

**Key insight:** The `cast-media-player` handles video playback. The separate `#subtitle-overlay` div is entirely controlled by the Android sender via custom channel messages — this is how position, font, and color changes happen instantly with no receiver rebuild.

### Pattern 2: Custom Channel (Android Sender Side)

**What:** Sender sends JSON messages on namespace `urn:x-cast:com.aircast.subtitles` to control subtitle rendering on the receiver.

**Source:** https://developers.google.com/cast/docs/android_sender/advanced

```kotlin
// Source: https://developers.google.com/cast/docs/android_sender/advanced
class SubtitleChannel : Cast.MessageReceivedCallback {
    val namespace = "urn:x-cast:com.aircast.subtitles"

    override fun onMessageReceived(castDevice: CastDevice, namespace: String, message: String) {
        // Receiver sends acknowledgements if needed — handle here
    }
}

// Register on session start:
castSession.setMessageReceivedCallbacks(subtitleChannel.namespace, subtitleChannel)

// Send a style update:
val styleMsg = Json.encodeToString(SubtitleStyleMessage(
    type = "STYLE",
    fontSize = 32,
    color = "#FFFFFF",
    bgColor = "#80000000",
    positionY = 0.1f  // 10% from bottom
))
castSession.sendMessage(subtitleChannel.namespace, styleMsg)
```

### Pattern 3: Accessing RemoteMediaClient for Subtitle Tracks

**What:** CastPlayer does not expose setActiveMediaTracks (Media3 issue #509). Access RemoteMediaClient directly from Cast Framework.

**Source:** Confirmed via https://github.com/androidx/media/issues/509

```kotlin
// Get RemoteMediaClient bypassing Media3 abstraction
fun getRemoteMediaClient(): RemoteMediaClient? =
    CastContext.getSharedInstance()
        ?.sessionManager
        ?.currentCastSession
        ?.remoteMediaClient

// Build MediaInfo with subtitle tracks for initial load
fun buildMediaInfoWithSubtitles(url: String, title: String, subtitles: List<SubtitleTrack>): MediaInfo {
    val tracks = subtitles.mapIndexed { index, track ->
        MediaTrack.Builder(index.toLong() + 1, MediaTrack.TYPE_TEXT)
            .setName(track.language)
            .setSubtype(MediaTrack.SUBTYPE_SUBTITLES)
            .setContentId(track.url)  // must be a publicly reachable HTTPS URL
            .setLanguage(track.language)
            .build()
    }
    return MediaInfo.Builder(url)
        .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
        .setContentType("video/mp4")
        .setMetadata(MediaMetadata(MediaMetadata.MEDIA_TYPE_MOVIE).apply {
            putString(MediaMetadata.KEY_TITLE, title)
        })
        .setMediaTracks(tracks)
        .build()
}

// Activate a subtitle track after load:
remoteMediaClient.setActiveMediaTracks(longArrayOf(trackId))

// Apply TextTrackStyle (color, font scale):
val style = TextTrackStyle().apply {
    foregroundColor = Color.WHITE
    backgroundColor = Color.parseColor("#80000000")
    fontScale = 1.2f
}
remoteMediaClient.setTextTrackStyle(style)
```

**IMPORTANT:** When using RemoteMediaClient to load media (instead of CastPlayer), `CastPlaybackService` / `MediaSession` will lose sync. The cleanest approach: continue using CastPlayer for play/pause/seek/stop, but intercept the LOAD call to build a MediaInfo with subtitle tracks using RemoteMediaClient, then trigger the normal CastPlayer flow. Alternatively, cast the `mediaSession.player` down to `CastPlayer` and access `castPlayer.getCastSession()`.

### Pattern 4: Local Subtitle File Serving (NanoHTTPD)

**What:** When the user loads a subtitle file from local storage (SAF file picker), the file is not at a public URL. The Cast receiver needs to fetch it over HTTP. NanoHTTPD runs on a random port and serves the file temporarily.

```kotlin
// Source: https://github.com/NanoHttpd/nanohttpd
class SubtitleFileServer : NanoHTTPD(0) { // port 0 = OS assigns random port
    private var subtitleContent: String = ""
    private var subtitleMime: String = "text/vtt"

    fun serveSubtitle(content: String, format: SubtitleFormat): String {
        subtitleContent = if (format == SubtitleFormat.SRT) srtToVtt(content) else content
        subtitleMime = "text/vtt"
        start(SOCKET_READ_TIMEOUT, false)
        // Return the URL the receiver can reach (phone's WiFi IP)
        val ip = getWifiIp() // from WifiManager
        return "http://$ip:${listeningPort}/subtitle.vtt"
    }

    override fun serve(session: IHTTPSession): Response {
        val response = newFixedLengthResponse(subtitleContent)
        response.mimeType = subtitleMime
        response.addHeader("Access-Control-Allow-Origin", "*") // CORS required for Cast
        return response
    }
}
```

**CORS header is mandatory.** Cast receiver fetching a URL that doesn't return `Access-Control-Allow-Origin: *` will fail silently.

### Pattern 5: SRT Parser (Hand-Rolled)

**What:** SRT is a trivially simple format. No library needed.

```kotlin
// SRT block format:
// 1
// 00:01:02,500 --> 00:01:05,000
// Subtitle text here
// (blank line)
data class SubtitleCue(val startMs: Long, val endMs: Long, val text: String)

fun parseSrt(content: String): List<SubtitleCue> {
    val timeRegex = Regex("""(\d{2}):(\d{2}):(\d{2}),(\d{3}) --> (\d{2}):(\d{2}):(\d{2}),(\d{3})""")
    val cues = mutableListOf<SubtitleCue>()
    val blocks = content.trim().split(Regex("""\r?\n\r?\n"""))
    for (block in blocks) {
        val lines = block.trim().lines()
        val timeLine = lines.firstOrNull { timeRegex.containsMatchIn(it) } ?: continue
        val match = timeRegex.find(timeLine) ?: continue
        val (h1, m1, s1, ms1, h2, m2, s2, ms2) = match.destructured
        val startMs = h1.toLong()*3600000 + m1.toLong()*60000 + s1.toLong()*1000 + ms1.toLong()
        val endMs   = h2.toLong()*3600000 + m2.toLong()*60000 + s2.toLong()*1000 + ms2.toLong()
        val textLines = lines.dropWhile { !timeRegex.containsMatchIn(it) }.drop(1)
        val text = textLines.joinToString("\n").trim()
        if (text.isNotEmpty()) cues.add(SubtitleCue(startMs, endMs, text))
    }
    return cues
}
```

### Pattern 6: VTT Parser (Hand-Rolled)

**What:** WebVTT is similar to SRT but uses `.` as millisecond separator and may have metadata headers.

```kotlin
fun parseVtt(content: String): List<SubtitleCue> {
    // VTT uses HH:MM:SS.mmm --> HH:MM:SS.mmm format
    val timeRegex = Regex("""(\d{2}):(\d{2}):(\d{2})\.(\d{3}) --> (\d{2}):(\d{2}):(\d{2})\.(\d{3})""")
    // Strip WEBVTT header and NOTE/REGION blocks, then parse same as SRT
    val bodyStart = content.indexOf('\n').let { if (it == -1) 0 else it + 1 }
    val body = content.substring(bodyStart)
    val blocks = body.trim().split(Regex("""\r?\n\r?\n"""))
        .filter { !it.startsWith("NOTE") && !it.startsWith("REGION") }
    val cues = mutableListOf<SubtitleCue>()
    for (block in blocks) {
        val lines = block.trim().lines()
        val timeLine = lines.firstOrNull { timeRegex.containsMatchIn(it) } ?: continue
        val match = timeRegex.find(timeLine) ?: continue
        val (h1, m1, s1, ms1, h2, m2, s2, ms2) = match.destructured
        val startMs = h1.toLong()*3600000 + m1.toLong()*60000 + s1.toLong()*1000 + ms1.toLong()
        val endMs   = h2.toLong()*3600000 + m2.toLong()*60000 + s2.toLong()*1000 + ms2.toLong()
        val text = lines.dropWhile { !timeRegex.containsMatchIn(it) }.drop(1)
            .joinToString("\n").trim()
            .replace(Regex("<[^>]+>"), "") // strip VTT inline tags
        if (text.isNotEmpty()) cues.add(SubtitleCue(startMs, endMs, text))
    }
    return cues
}
```

### Pattern 7: Subtitle Sync Engine

**What:** The user adjusts offset in +/- ms increments. The sync engine shifts all cues and a timer fires messages to the receiver.

```kotlin
class SubtitleSyncEngine(
    private val cues: List<SubtitleCue>,
    private val onCueChange: (String) -> Unit,  // sends to Cast receiver
    private val scope: CoroutineScope
) {
    var offsetMs: Long = 0L
    private var job: Job? = null

    fun start(getPositionMs: () -> Long) {
        job = scope.launch {
            var lastCueText = ""
            while (isActive) {
                val pos = getPositionMs() + offsetMs
                val current = cues.firstOrNull { pos in it.startMs..it.endMs }
                val text = current?.text ?: ""
                if (text != lastCueText) {
                    lastCueText = text
                    onCueChange(text)  // empty string clears subtitle
                }
                delay(100) // 100ms polling interval
            }
        }
    }

    fun stop() { job?.cancel() }
    fun adjustOffset(deltaMs: Long) { offsetMs += deltaMs }
}
```

### Pattern 8: OpenSubtitles API Client

**What:** Search by filename or movie hash. Requires API key (free) from opensubtitles.com.

```kotlin
// Source: https://apidog.com/blog/opensubtitles-api/
// Base URL: https://api.opensubtitles.com/api/v1

// Search endpoint: GET /subtitles?query=<title>&languages=en
// Headers: Api-Key: YOUR_KEY, Content-Type: application/json, User-Agent: AirCast v1.0

// Download flow:
// 1. GET /subtitles → response contains files[].file_id
// 2. POST /download { "file_id": <id> } → response contains link (temp URL)
// 3. GET <link> → subtitle file content

data class OpenSubtitlesSearchResult(
    val id: String,
    val attributes: SubtitleAttributes
)
data class SubtitleAttributes(
    val language: String,
    val downloadCount: Int,
    val files: List<SubtitleFile>
)
data class SubtitleFile(val fileId: Int, val fileName: String)
```

**Rate limits (FREE tier, verified via multiple sources):**
- Search: 40 requests / 10 seconds
- Downloads: 20 per day with free account; 5 per day anonymous
- Response headers: `X-RateLimit-Remaining`, `X-RateLimit-Reset`, `Retry-After`

**Registration:** Free account at opensubtitles.com → Settings → API Consumer → create API key.

### Pattern 9: MovieHash Calculation (OpenSubtitles)

**What:** Calculate the OpenSubtitles movie hash from a video file to find exact subtitle matches.

```kotlin
// Algorithm: (file_size) + checksum of first 64KB + checksum of last 64KB
// Each checksum = sum of 8-byte long values read from file
// Source: https://github.com/opensubtitlescli/moviehash

fun calculateMovieHash(file: File): String {
    val CHUNK_SIZE = 65536L  // 64KB
    val fileSize = file.length()
    if (fileSize < CHUNK_SIZE) return "0000000000000000"

    var checksum = fileSize
    val raf = RandomAccessFile(file, "r")

    // First 64KB
    repeat((CHUNK_SIZE / 8).toInt()) {
        checksum += raf.readLong()
    }
    // Last 64KB
    raf.seek(fileSize - CHUNK_SIZE)
    repeat((CHUNK_SIZE / 8).toInt()) {
        checksum += raf.readLong()
    }
    raf.close()

    return String.format("%016x", checksum)
}
```

**Note:** MovieHash only works if the user has the actual video file locally. For streamed URLs, fall back to filename/title search.

### Pattern 10: Sleep Timer

**What:** Countdown that calls `castViewModel.stop()` after N minutes. Uses coroutine delay, not AlarmManager (foreground use only, no background wake needed).

```kotlin
class SleepTimerManager(private val scope: CoroutineScope) {
    private var timerJob: Job? = null
    val remainingMs = MutableStateFlow<Long?>(null)

    fun start(durationMs: Long, onExpired: () -> Unit) {
        timerJob?.cancel()
        val end = System.currentTimeMillis() + durationMs
        timerJob = scope.launch {
            while (isActive) {
                val rem = end - System.currentTimeMillis()
                if (rem <= 0) {
                    remainingMs.value = null
                    onExpired()
                    return@launch
                }
                remainingMs.value = rem
                delay(1000)
            }
        }
    }

    fun cancel() {
        timerJob?.cancel()
        remainingMs.value = null
    }
}
```

### Pattern 11: History with Resume

**What:** When the user casts a video, record progress. When they cast the same URL again, offer to resume.

**Existing infrastructure:** `HistoryEntry` (has `progressMs`, `videoUrl`), `HistoryDao` (has `insert` with `REPLACE` conflict strategy — upsert by primary key).

**Gap:** HistoryDao lacks `findByVideoUrl(url)` for resume lookup. Add:
```kotlin
@Query("SELECT * FROM history WHERE videoUrl = :url LIMIT 1")
suspend fun findByVideoUrl(url: String): HistoryEntry?

@Query("UPDATE history SET progressMs = :progressMs, lastWatchedAt = :ts WHERE videoUrl = :url")
suspend fun updateProgress(url: String, progressMs: Long, ts: Long = System.currentTimeMillis())
```

**Auto-advance:** When `Player.STATE_ENDED` fires on the Media3 Player listener (already set up in `CastViewModel.observePlayerState`), call `queueManager.advanceToNext()` which calls `castViewModel.castUrl(nextItem.url, nextItem.title)`.

### Anti-Patterns to Avoid

- **Rendering subtitles via MediaTrack native Cast API and expecting CSS position control:** `TextTrackStyle` does NOT control position (top vs. bottom). The Cast SDK omits position from `TextTrackStyle`. Position control requires the custom overlay div approach.
- **Hosting the receiver on a non-HTTPS URL:** Cast rejects non-HTTPS receiver URLs. GitHub Pages, Firebase Hosting, Netlify, Vercel all provide free HTTPS.
- **Self-hosting the cast_receiver_framework.js:** Official Google Cast docs explicitly say never self-host — always use the gstatic.com CDN reference.
- **Calling NanoHTTPD.start() on the main thread:** NanoHTTPD is blocking on start. Call from a coroutine or background thread.
- **Not adding CORS header to local subtitle server:** Cast receiver fetch will fail silently without `Access-Control-Allow-Origin: *` on the local NanoHTTPD server.
- **Using Media3 TrackSelector for Cast subtitle selection:** TrackSelector is not supported by CastPlayer (confirmed in Android docs). Use `RemoteMediaClient` directly.
- **Storing queue in Room:** The queue is session-scoped (cleared when app closes). Use `StateFlow<List<QueueItem>>` in memory only. Queue persistence across sessions is not requested and adds complexity.
- **Loading subtitles in CastPlayer MediaItem.SubtitleConfiguration:** This tells the default receiver to render subtitles natively — it bypasses the custom receiver's overlay. In the custom receiver pattern, subtitle tracks are sent via custom channel messages, not MediaItem metadata.
- **Conflating subtitle sync polling with Compose recomposition:** The sync engine runs in a coroutine and sends messages to the Cast receiver. It must NOT update StateFlow on every 100ms tick if nothing changed — check for cue change first (Pattern 7 does this correctly).

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Serving local files over HTTP | Custom ServerSocket loop | NanoHTTPD 2.3.1 | CORS headers, MIME types, partial content for large files |
| Cast SDK access | Custom Cast implementation | `com.google.android.gms:play-services-cast-framework` (already in project via media3-cast) | Official SDK, required for Chromecast |
| JSON serialize style messages | Manual string building | kotlinx.serialization (already in project) | Already in project, type-safe |
| CountDownTimer pause/resume | Custom handler-based timer | Coroutine `delay` loop (Pattern 10) | Clean cancellation, lifecycle-aware via ViewModel scope |

**Key insight:** SRT and VTT parsers (Patterns 5 and 6) ARE hand-rolled deliberately — they are 20-30 lines each and no available library justifies an AAR dependency for this trivial task. ASS/SSA is NOT hand-rolled — it is excluded from v1 because ASS requires a full renderer (not just a parser) to handle overrides tags, and no Android Kotlin library for this exists without bringing in a full native renderer.

---

## Common Pitfalls

### Pitfall 1: Custom Receiver App ID Registration Delay
**What goes wrong:** Developer registers the receiver app but Chromecast devices don't pick it up immediately.
**Why it happens:** Cast SDK Developer Console registration has a 15-minute propagation delay for new registrations. During testing phase, the specific Chromecast device must also be registered as a test device.
**How to avoid:** Register the test Chromecast device in the Cast SDK Developer Console immediately after registering the app. Development mode (unpublished app + registered test devices) works in ~15 minutes.
**Warning signs:** Casting attempt launches the old default receiver (blue Cast backdrop) instead of your custom HTML page.

### Pitfall 2: VTT Files Must Be Publicly Accessible
**What goes wrong:** Subtitle tracks passed in MediaTrack.contentId fail to load.
**Why it happens:** Cast receiver downloads subtitle files itself. The URL must be reachable from the Chromecast device (same network, accessible IP).
**How to avoid:** For local files: use NanoHTTPD on phone's WiFi IP (from WifiManager). For files from the web: pass URL directly. For OpenSubtitles: download the file to app's cache dir, then serve from NanoHTTPD.
**Warning signs:** Subtitles silently don't appear, no error shown.

### Pitfall 3: RemoteMediaClient vs CastPlayer Load Conflict
**What goes wrong:** Using RemoteMediaClient.load() while CastPlayer is also managing the session causes desync. Media3 MediaSession state diverges from actual Cast state.
**Why it happens:** CastPlayer wraps RemoteMediaClient. If you call both, they compete.
**How to avoid:** Use CastPlayer for ALL playback control (play/pause/seek/stop). For subtitle track setup, call `remoteMediaClient.setActiveMediaTracks()` and `setTextTrackStyle()` AFTER CastPlayer has loaded the item (listen for `Player.STATE_READY`). Do NOT call `remoteMediaClient.load()` directly.
**Warning signs:** CastUiState shows Playing but CastPlayer.isPlaying returns false; position jumps.

### Pitfall 4: Subtitle Sync Off by Constant Amount
**What goes wrong:** Subtitles are consistently N seconds early or late.
**Why it happens:** The sync engine polls `player.currentPosition` — but CastPlayer's `currentPosition` lags by ~100-300ms compared to actual receiver position (network round-trip for state updates from Chromecast).
**How to avoid:** Add a fixed 200ms "Cast latency bias" to the offset calculation in SubtitleSyncEngine. Expose this in the sync adjustment UI so users can fine-tune per-device.
**Warning signs:** User reports subtitles are always slightly off even after manual sync correction.

### Pitfall 5: NanoHTTPD Port Conflicts
**What goes wrong:** NanoHTTPD fails to start on a fixed port (e.g., 8080) if another service is already using it.
**Why it happens:** FlipDroid (team's other app) also uses NanoHTTPD on port 8080. If both apps are running, port conflict.
**How to avoid:** Use port 0 in NanoHTTPD constructor — the OS assigns a random available port. Read `listeningPort` after `start()` to get the actual port for URL construction.
**Warning signs:** `SocketException: Address already in use` on start.

### Pitfall 6: OpenSubtitles 429 Errors Without Backoff
**What goes wrong:** Multiple rapid searches (user types in search box) hit rate limit (40 req/10s).
**Why it happens:** No debounce on the search input, no backoff on retry.
**How to avoid:** Debounce search input with 500ms delay. On 429 response, read `Retry-After` header and delay that many seconds before retrying.
**Warning signs:** Search returns no results erratically; logcat shows 429 HTTP errors.

### Pitfall 7: Queue Room Persistence Anti-Pattern
**What goes wrong:** Developer stores queue items in Room, causing complex DB migrations and staleness on app restart.
**Why it happens:** Reflex to persist everything to Room.
**How to avoid:** Keep queue in memory only (`StateFlow<List<QueueItem>>` in a singleton `QueueRepository`). Queue is session state, not user data.
**Warning signs:** Queue shows stale items from previous session; auto-advance plays already-watched items.

### Pitfall 8: ASS Subtitle Format Scope Creep
**What goes wrong:** Developer implements ASS parser expecting a few overrides, discovers overrides are a complex rendering specification (positioning, karaoke, animations, layers).
**Why it happens:** ASS looks like VTT with extra `{}` tags. It is actually a full typesetting language.
**How to avoid:** For v1, strip ASS override tags with regex `\{[^}]*\}` to get plain text, warn user that styling will be lost. Full ASS rendering requires libass (C library via NDK) — out of scope.
**Warning signs:** User reports ASS subtitles show garbled text with `\N` characters — that's the line-break override tag, must be replaced with `\n`.

---

## Code Examples

### Registering Custom Channel in CastViewModel

```kotlin
// Source: https://developers.google.com/cast/docs/android_sender/advanced
// In CastViewModel — extend observePlayerState or add a new method
private val subtitleChannel = SubtitleChannel()

private fun registerSubtitleChannel(session: CastSession) {
    try {
        session.setMessageReceivedCallbacks(
            subtitleChannel.namespace,
            subtitleChannel
        )
    } catch (e: IOException) {
        Log.e(TAG, "Failed to register subtitle channel", e)
    }
}

fun sendSubtitleStyle(style: SubtitleStyle) {
    val session = CastContext.getSharedInstance()
        ?.sessionManager?.currentCastSession ?: return
    val msg = Json.encodeToString(SubtitleStyleMessage.fromStyle(style))
    session.sendMessage(subtitleChannel.namespace, msg)
}
```

### HistoryDao — Upsert Progress

```kotlin
// Upsert pattern — existing insert uses REPLACE conflict strategy
// Add these two methods to existing HistoryDao:
@Query("SELECT * FROM history WHERE videoUrl = :url LIMIT 1")
suspend fun findByVideoUrl(url: String): HistoryEntry?

@Query("UPDATE history SET progressMs = :progressMs, lastWatchedAt = :ts WHERE videoUrl = :url")
suspend fun updateProgress(url: String, progressMs: Long, ts: Long = System.currentTimeMillis())
```

### CastOptionsProvider — Switch to Custom Receiver

```kotlin
// Source: https://developers.google.com/cast/docs/web_receiver/basic
// Replace CC1AD845 with registered App ID after registration
class CastOptionsProvider : OptionsProvider {
    override fun getCastOptions(context: Context): CastOptions {
        return CastOptions.Builder()
            .setReceiverApplicationId("YOUR_APP_ID_HERE") // replace CC1AD845
            .build()
    }
    override fun getAdditionalSessionProviders(context: Context) = emptyList<SessionProvider>()
}
```

### SRT to VTT Conversion (for NanoHTTPD serving)

```kotlin
// Cast receiver can natively handle VTT but NOT SRT.
// When user loads SRT from file picker, convert before serving.
fun srtToVtt(srt: String): String {
    val header = "WEBVTT\n\n"
    // Replace SRT time separator comma with VTT dot: 00:00:00,000 -> 00:00:00.000
    val converted = srt
        .replace(Regex("""(\d{2}:\d{2}:\d{2}),(\d{3})"""), "$1.$2")
        // Remove cue number lines (lines that are just digits)
        .replace(Regex("""(?m)^\d+$"""), "")
        .trim()
    return header + converted
}
```

---

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Cast SDK v2 (standalone) | Cast Application Framework (CAF) v3 via Media3 | 2019 | CastPlayer wraps RemoteMediaClient; use Media3 Player interface |
| CastContext.getSharedInstance(context) | CastContext.getSharedInstance(context, executor) | 2023 | Old form deprecated; returns Task<CastContext> |
| CastPlayer constructors | CastPlayer.Builder / RemoteCastPlayer.Builder | 2024 (Media3 1.3+) | Old constructors deprecated |
| RemoteMediaClient.Listener | RemoteMediaClient.Callback | 2023 | Listener deprecated |
| Fixed NanoHTTPD port | NanoHTTPD(0) — OS-assigned port | Best practice | Avoids port conflicts |

**Deprecated/outdated:**
- `CastPlayer(castContext)` constructor: deprecated, use `CastPlayer.Builder(context).build()`
- `CC1AD845` default receiver App ID for subtitle control: does not support style/position; replace with custom receiver after registration
- `RemoteMediaClient.Listener`: use `RemoteMediaClient.Callback`

---

## Open Questions

1. **Custom Receiver HTTPS hosting — GitHub Pages or Firebase?**
   - What we know: Both work. GitHub Pages is free, Tamer already has github.com/TamerAli-0. Firebase Hosting is also free tier.
   - What's unclear: Does GitHub Pages update propagate fast enough for iteration (subtitles are the #1 feature, the receiver HTML will be edited often)?
   - Recommendation: Use GitHub Pages under a separate repo `aircast-receiver`. GitHub Pages updates in ~2 minutes for simple HTML changes. Good enough.

2. **CastPlayer.Builder vs legacy constructor — is the project already using deprecated constructor?**
   - What we know: Current code uses `CastPlayer.Builder(this).setLocalPlayer(exo).build()` in CastPlaybackService — this IS the new Builder pattern. No issue here.
   - What's unclear: Nothing — confirmed correct.

3. **How does auto-advance interact with the custom receiver channel?**
   - What we know: When Player.STATE_ENDED fires, QueueManager loads next item via `castUrl()`. The subtitle channel for the new item needs to resend the subtitle URL and style.
   - What's unclear: Does CastSession persist between consecutive cast calls, or does it drop and reconnect? If session persists, the channel subscription is still active and just needs new subtitle messages.
   - Recommendation: Assume session persists (this is the normal Chromecast behavior). Re-send style + subtitle on every new `castUrl()` call.

4. **DLNA subtitle support for v1**
   - What we know: DLNA has no subtitle API. The `DlnaProtocol` uses `DLNACast.castToDevice()` which sends only the video URL.
   - Decision: Subtitles are Chromecast-only for v1. Confirmed in additional context.
   - Recommendation: When user tries to load subtitles while a DLNA device is selected, show a banner: "Subtitles are only supported on Chromecast in this version."

5. **OpenSubtitles API key — per-user or per-app?**
   - What we know: API key is tied to an account. For a published app, this must be an app-level API key (not per-user account).
   - What's unclear: Whether OpenSubtitles has a "public app" API key registration flow vs requiring each user to provide their own key.
   - Recommendation: Register one API key for the AirCast app. Store in BuildConfig (not hardcoded in source). For production, move to a server-side proxy if key exposure becomes an issue — but for MVP, BuildConfig is fine.

---

## Validation Architecture

No test framework is set up in the project (no `test/` directory, no test files found). The config.json has no `nyquist_validation: false`, meaning validation is nominally enabled.

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 4 + Mockito (standard Android) |
| Config file | None — Wave 0 must create |
| Quick run command | `./gradlew :app:testDebugUnitTest` |
| Full suite command | `./gradlew :app:testDebugUnitTest :app:connectedDebugAndroidTest` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| SUBT-01 | SRT parsing: correct cue count, start/end ms, text | unit | `./gradlew :app:testDebugUnitTest --tests "*.SubtitleParserTest"` | Wave 0 |
| SUBT-02 | VTT parsing: correct cue count, strips inline tags | unit | `./gradlew :app:testDebugUnitTest --tests "*.SubtitleParserTest"` | Wave 0 |
| SUBT-03 | ASS tag stripping: `{\\an8}` removed, `\\N` to newline | unit | `./gradlew :app:testDebugUnitTest --tests "*.SubtitleParserTest"` | Wave 0 |
| SUBT-04 | OpenSubtitles search returns results | manual-only | N/A — requires API key + network | manual |
| SUBT-05 | Sync offset ±100ms shifts cue timing | unit | `./gradlew :app:testDebugUnitTest --tests "*.SubtitleSyncEngineTest"` | Wave 0 |
| SUBT-06 | Style message serialization roundtrip | unit | `./gradlew :app:testDebugUnitTest --tests "*.SubtitleStyleTest"` | Wave 0 |
| SUBT-07 | NanoHTTPD serves VTT with CORS header | integration | manual — requires running server on device | manual |
| SUBT-08 | Custom receiver renders subtitle on TV | manual-only | N/A — requires physical Chromecast | manual |
| SUBT-09 | SRT→VTT conversion: time format correct | unit | `./gradlew :app:testDebugUnitTest --tests "*.SubtitleParserTest"` | Wave 0 |
| QUEUE-01 | Add/remove/reorder queue items | unit | `./gradlew :app:testDebugUnitTest --tests "*.QueueRepositoryTest"` | Wave 0 |
| QUEUE-02 | Auto-advance: next item loaded on STATE_ENDED | unit (mock Player) | `./gradlew :app:testDebugUnitTest --tests "*.QueueManagerTest"` | Wave 0 |
| QUEUE-03 | History upsert: same videoUrl updates progressMs | unit | `./gradlew :app:testDebugUnitTest --tests "*.HistoryDaoTest"` | Wave 0 |
| QUEUE-04 | History resume: findByVideoUrl returns correct entry | unit | `./gradlew :app:testDebugUnitTest --tests "*.HistoryDaoTest"` | Wave 0 |
| QUEUE-05 | Sleep timer fires onExpired after duration | unit | `./gradlew :app:testDebugUnitTest --tests "*.SleepTimerTest"` | Wave 0 |
| QUEUE-06 | Sleep timer cancel stops countdown | unit | `./gradlew :app:testDebugUnitTest --tests "*.SleepTimerTest"` | Wave 0 |

### Sampling Rate
- **Per task commit:** `./gradlew :app:testDebugUnitTest`
- **Per wave merge:** `./gradlew :app:testDebugUnitTest`
- **Phase gate:** Full unit suite green + manual Chromecast subtitle test pass before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] `app/src/test/java/com/aircast/subtitle/SubtitleParserTest.kt` — covers SUBT-01, 02, 03, 09
- [ ] `app/src/test/java/com/aircast/subtitle/SubtitleSyncEngineTest.kt` — covers SUBT-05
- [ ] `app/src/test/java/com/aircast/subtitle/SubtitleStyleTest.kt` — covers SUBT-06
- [ ] `app/src/test/java/com/aircast/queue/QueueRepositoryTest.kt` — covers QUEUE-01
- [ ] `app/src/test/java/com/aircast/queue/QueueManagerTest.kt` — covers QUEUE-02
- [ ] `app/src/test/java/com/aircast/data/db/HistoryDaoTest.kt` — covers QUEUE-03, 04 (uses in-memory Room)
- [ ] `app/src/test/java/com/aircast/queue/SleepTimerTest.kt` — covers QUEUE-05, 06
- [ ] JUnit 4 + Mockito already present via `testImplementation("junit:junit:4.13.2")` in Android standard setup; verify in `build.gradle.kts`

---

## Sources

### Primary (HIGH confidence)
- https://developers.google.com/cast/docs/web_receiver/basic — Custom receiver HTML boilerplate, registration requirement, must not self-host SDK
- https://developers.google.com/cast/docs/android_sender/advanced — Custom channel implementation (CastChannel, sendMessage)
- https://developers.google.com/cast/docs/android_sender/media_tracks — MediaTrack, TextTrackStyle API, setActiveMediaTracks, setTextTrackStyle
- https://developers.google.com/cast/docs/registration — $5 registration fee, 15-minute device registration propagation
- https://github.com/androidx/media/issues/509 — Confirmed: Media3 CastPlayer does not support setActiveMediaTracks; RemoteMediaClient workaround documented

### Secondary (MEDIUM confidence)
- https://apidog.com/blog/opensubtitles-api/ — OpenSubtitles endpoints, auth headers, rate limits, download flow
- https://developer.android.com/media/media3/cast — CastPlayer overview, builder pattern current
- https://developer.android.com/reference/androidx/media3/cast/CastPlayer — API reference (content partially loaded)
- https://github.com/NanoHttpd/nanohttpd — NanoHTTPD usage, port 0 pattern

### Tertiary (LOW confidence)
- Multiple forum/community sources for OpenSubtitles rate limits (20 downloads/day free) — consistent across sources, treat as MEDIUM
- GitHub issues and community reports for Cast subtitle CSS positioning limitation — corroborated by TextTrackStyle API documentation omitting position property

---

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — Media3 1.9.2 confirmed in project, Cast SDK via gms bundled, NanoHTTPD 2.3.1 stable
- Architecture: HIGH for Cast receiver pattern; MEDIUM for subtitle sync engine (100ms polling interval is an estimate, not benchmarked)
- Pitfalls: HIGH for Media3/CastPlayer subtitle limitation (GitHub issue confirmed); MEDIUM for NanoHTTPD port/CORS pitfalls (community pattern); LOW for Cast session persistence across consecutive castUrl() calls (not verified in official docs)
- OpenSubtitles API: MEDIUM — rate limits from secondary sources, not official docs page (stoplight page failed to load actual content)

**Research date:** 2026-03-16
**Valid until:** 2026-04-16 (Cast SDK and Media3 stable, 30-day horizon reasonable)
