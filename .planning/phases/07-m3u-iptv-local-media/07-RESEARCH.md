# Phase 7: M3U/IPTV + Local Media - Research

**Researched:** 2026-03-16
**Domain:** M3U playlist parsing, XMLTV EPG, Android Storage Access Framework, NanoHTTPD file serving, Room DB migration
**Confidence:** HIGH (core patterns verified against official Android docs and authoritative sources)

---

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| IPTV-01 | Load local or remote M3U/M3U8 playlist files | M3U line-by-line Kotlin parser, OkHttp download, SAF ACTION_OPEN_DOCUMENT for local |
| IPTV-02 | Channel browser — browse, search, filter channels | Room DAO with LIKE queries, Compose LazyColumn + SearchBar, StateFlow filtering |
| IPTV-03 | Cast any IPTV channel to TV | Direct stream URL → existing castUrl() in CastViewModel — zero new cast wiring needed |
| IPTV-04 | EPG support if playlist includes it | XMLTV XML SAX parser, url-tvg header extraction, EpgProgram Room entity |
| LOCAL-01 | Browse and cast video/audio files from phone storage | MediaStore query (API 26-32) + READ_MEDIA_VIDEO/AUDIO (API 33+), Compose file browser |
| LOCAL-02 | Supported formats: MP4, MKV, AVI, WebM, MOV, MP3, FLAC | NanoHTTPD LocalMediaServer serving content:// URI via ContentResolver, MIME map |
</phase_requirements>

---

## Summary

Phase 7 adds two independent feature pillars to AirCast: IPTV/M3U playlist management and local media casting. Both pillars share a common pattern — acquiring a stream URL (either from a parsed M3U entry or from phone storage), then handing it to the existing `CastViewModel.castUrl()`. No changes to the cast layer are needed; all new work is in data acquisition and UI.

The M3U pillar requires a streaming line-by-line parser (hand-rolled in ~80 lines of Kotlin — the ecosystem libraries either load everything into memory or are unmaintained), a Room migration to version 2 (two new entities: `IptvChannelEntity` and `EpgProgramEntity`), and an optional XMLTV SAX parser for EPG. The local media pillar requires MediaStore permission handling that differs between API 26-32 and API 33+, a Compose file browser screen, and a critical NanoHTTPD extension that serves `content://` URIs with proper `Content-Range` support so DLNA TVs can seek.

The single sharpest technical risk is NanoHTTPD range requests. DLNA devices require partial content (HTTP 206) responses with `Content-Range` headers when seeking. The existing `SubtitleFileServer` serves a static string and does not implement range handling — the new `LocalMediaServer` must implement this. Chromecast (via Media3) handles `content://` URIs natively so range support matters only for the DLNA path.

**Primary recommendation:** Hand-roll the M3U parser (simple state machine, ~80 lines), use SAX for XMLTV EPG, use MediaStore for local media scanning, and extend `SubtitleFileServer` into a unified `LocalMediaServer` with HTTP 206 range support.

---

## Standard Stack

### Core — all already in the project, no new dependencies needed

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| OkHttp | 5.0.0 | Download remote M3U playlist URL | Already in project; coroutine-friendly |
| Room 2.7.1 | 2.7.1 | Store channels + EPG programs | Already in project; autoMigration support |
| NanoHTTPD | 2.3.1 | HTTP server to expose local files | Already in project (SubtitleFileServer) |
| Coil 3.1.0 | 3.1.0 | Channel logo async image loading | Already in project |
| kotlinx.serialization | 1.7.3 | Persist playlist metadata to DataStore | Already in project |
| Android MediaStore | system | Enumerate local video/audio | Official Android API — no lib needed |
| Android SAF | system | File picker for local M3U + media | Official Android API — no lib needed |

### No new Gradle dependencies required for Phase 7

All required libraries are already declared. Phase 7 is a pure Kotlin + existing-infrastructure phase.

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Hand-rolled M3U parser | `com.github.bjoernpetersen:m3u-parser:1.4.0` | Library last released Oct 2023, loads entire file into memory as a List. Hand-rolled parser uses `BufferedReader.lineSequence()` so RAM usage stays flat on 50k-channel playlists. |
| Android SAX (XmlPullParser) for XMLTV | DOM parser (org.w3c.dom) | DOM loads entire EPG XML into memory — EPG files can be 50+ MB. XmlPullParser / SAX streams. |
| MediaStore scan | `ACTION_GET_CONTENT` intent | MediaStore gives full library view with metadata (duration, MIME type, size). ACTION_GET_CONTENT is for one-off picks only. |

---

## Architecture Patterns

### Recommended Project Structure (new files only)

```
app/src/main/java/com/aircast/
├── iptv/
│   ├── M3UFetcher.kt            # OkHttp download + SAF InputStream → raw text stream
│   ├── M3UParser.kt             # Line-by-line EXTINF parser → IptvChannelEntity flow
│   ├── XmltvParser.kt           # SAX/XmlPullParser → EpgProgramEntity list
│   ├── IptvRepository.kt        # Orchestrates fetch + parse + Room insert
│   └── IptvViewModel.kt         # StateFlow<List<IptvChannelEntity>>, search, filter
├── localmedia/
│   ├── LocalMediaRepository.kt  # MediaStore query → List<LocalMediaItem>
│   ├── LocalMediaServer.kt      # NanoHTTPD extension with HTTP 206 range support
│   └── LocalMediaViewModel.kt   # StateFlow<List<LocalMediaItem>>, search, filter
├── data/db/
│   ├── IptvChannelDao.kt        # Room DAO for channels
│   ├── EpgProgramDao.kt         # Room DAO for EPG programs
│   └── AirCastDatabase.kt       # UPDATED: version 2, two new entities, autoMigration
├── domain/model/
│   ├── IptvChannelEntity.kt     # Room @Entity (replaces stub IptvChannel.kt)
│   ├── EpgProgramEntity.kt      # Room @Entity
│   └── LocalMediaItem.kt        # Plain data class (not a Room entity)
└── ui/
    ├── iptv/
    │   ├── IptvScreen.kt        # Channel browser: playlist list + channel list
    │   └── IptvRoute.kt         # Navigation route (added to AppNavGraph)
    └── localmedia/
        ├── LocalMediaScreen.kt  # File browser: video + audio tabs
        └── LocalMediaRoute.kt   # Navigation route (added to AppNavGraph)
```

### Pattern 1: Streaming M3U Parser

**What:** Read the M3U file line-by-line so RAM usage is O(1) regardless of playlist size.
**When to use:** Always — a real-world IPTV list can have 50k+ channels.

```kotlin
// Hand-rolled — no external library
// Source: M3U EXTINF spec (https://en.f-player.ru/extm3u-iptv-format)

fun parseM3U(reader: BufferedReader): Sequence<IptvChannelEntity> = sequence {
    var currentExtinf: String? = null
    for (line in reader.lineSequence()) {
        val trimmed = line.trim()
        when {
            trimmed.startsWith("#EXTM3U") -> {
                // Optional: parse url-tvg= from this header line for EPG URL
            }
            trimmed.startsWith("#EXTINF:") -> {
                currentExtinf = trimmed
            }
            trimmed.isNotBlank() && !trimmed.startsWith("#") && currentExtinf != null -> {
                yield(parseChannel(currentExtinf!!, streamUrl = trimmed))
                currentExtinf = null
            }
        }
    }
}

// Parse EXTINF attributes: tvg-id, tvg-name, tvg-logo, group-title
// Format: #EXTINF:-1 tvg-id="..." tvg-name="..." tvg-logo="..." group-title="...",Channel Name
private val ATTR_RE = Regex("""([\w-]+)="([^"]*)" """)
private fun parseChannel(extinf: String, streamUrl: String): IptvChannelEntity {
    val attrs = ATTR_RE.findAll(extinf).associate { it.groupValues[1] to it.groupValues[2] }
    val name = extinf.substringAfterLast(",").trim()
    return IptvChannelEntity(
        id = 0,
        channelId = attrs["tvg-id"] ?: streamUrl.hashCode().toString(),
        name = attrs["tvg-name"] ?: name,
        logoUrl = attrs["tvg-logo"],
        streamUrl = streamUrl,
        groupTitle = attrs["group-title"],
        epgId = attrs["tvg-id"],
        playlistId = 0L  // set by caller
    )
}
```

### Pattern 2: XMLTV EPG SAX Parsing

**What:** Parse XMLTV XML files using Android's `XmlPullParser` (streaming, no DOM memory load).
**When to use:** When `url-tvg` attribute exists in the `#EXTM3U` header line.

```kotlin
// Source: Android docs — https://developer.android.com/training/basics/network-ops/xml
// XmlPullParser is built into Android — no dependency needed

fun parseXmltv(inputStream: InputStream): List<EpgProgramEntity> {
    val parser = Xml.newPullParser()
    parser.setInput(inputStream, null)
    val programs = mutableListOf<EpgProgramEntity>()
    var eventType = parser.eventType
    while (eventType != XmlPullParser.END_DOCUMENT) {
        if (eventType == XmlPullParser.START_TAG && parser.name == "programme") {
            val channelId = parser.getAttributeValue(null, "channel") ?: ""
            val start = parser.getAttributeValue(null, "start") ?: ""
            val stop = parser.getAttributeValue(null, "stop") ?: ""
            var title = ""
            while (!(parser.next() == XmlPullParser.END_TAG && parser.name == "programme")) {
                if (parser.eventType == XmlPullParser.START_TAG && parser.name == "title") {
                    title = parser.nextText()
                }
            }
            programs += EpgProgramEntity(
                channelId = channelId,
                title = title,
                startTime = parseXmltvTime(start),
                endTime = parseXmltvTime(stop)
            )
        }
        eventType = parser.next()
    }
    return programs
}
// XMLTV time format: "20240315143000 +0000"
```

### Pattern 3: LocalMediaServer with HTTP 206 Range Support

**What:** Extend NanoHTTPD to serve local `content://` files with Range support so DLNA TVs can seek.
**When to use:** Casting local files to DLNA devices (Chromecast handles content:// natively via Media3).

```kotlin
// Source: NanoHTTPD docs + Android ContentResolver
// Critical: DLNA devices send "Range: bytes=X-Y" on seek — must return HTTP 206

class LocalMediaServer @Inject constructor(
    @ApplicationContext private val context: Context
) : NanoHTTPD(0) {

    // Map: token → content:// URI  (avoids exposing real URI in HTTP path)
    private val registry = mutableMapOf<String, Uri>()

    fun register(contentUri: Uri): String {
        val token = UUID.randomUUID().toString()
        registry[token] = contentUri
        if (!isAlive) start(SOCKET_READ_TIMEOUT, false)
        return "http://${getWifiIp()}:$listeningPort/media/$token"
    }

    override fun serve(session: IHTTPSession): Response {
        val token = session.uri.removePrefix("/media/")
        val uri = registry[token]
            ?: return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Not found")

        val mimeType = context.contentResolver.getType(uri) ?: "video/mp4"
        val fileSize = getContentSize(uri)

        val rangeHeader = session.headers["range"]
        return if (rangeHeader != null && fileSize != null) {
            // Parse "bytes=start-end" — end may be absent
            val rangeMatch = Regex("bytes=(\\d+)-(\\d*)").find(rangeHeader)
            val start = rangeMatch?.groupValues?.get(1)?.toLongOrNull() ?: 0L
            val end = rangeMatch?.groupValues?.get(2)?.toLongOrNull()?.takeIf { it > 0L }
                ?: (fileSize - 1)
            val length = end - start + 1

            val inputStream = context.contentResolver.openInputStream(uri) ?: run {
                return newFixedLengthResponse(Response.Status.INTERNAL_ERROR, MIME_PLAINTEXT, "Cannot open")
            }
            inputStream.skip(start)

            val response = newFixedLengthResponse(
                Response.Status.PARTIAL_CONTENT, mimeType,
                inputStream, length
            )
            response.addHeader("Content-Range", "bytes $start-$end/$fileSize")
            response.addHeader("Accept-Ranges", "bytes")
            response.addHeader("Access-Control-Allow-Origin", "*")
            response
        } else {
            val inputStream = context.contentResolver.openInputStream(uri)
                ?: return newFixedLengthResponse(Response.Status.INTERNAL_ERROR, MIME_PLAINTEXT, "Cannot open")
            val response = if (fileSize != null) {
                newFixedLengthResponse(Response.Status.OK, mimeType, inputStream, fileSize)
            } else {
                newChunkedResponse(Response.Status.OK, mimeType, inputStream)
            }
            response.addHeader("Accept-Ranges", "bytes")
            response.addHeader("Access-Control-Allow-Origin", "*")
            response
        }
    }

    private fun getContentSize(uri: Uri): Long? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0).takeIf { it > 0 } else null
            }

    private fun getWifiIp(): String { /* same as SubtitleFileServer */ }
}
```

### Pattern 4: MediaStore Query for Local Media

**What:** Query MediaStore for video and audio files across API levels.
**When to use:** Building the local media browser in `LocalMediaScreen`.

```kotlin
// Source: https://developer.android.com/training/data-storage/shared/media
// Permission model: READ_EXTERNAL_STORAGE (API 26-32), READ_MEDIA_VIDEO + READ_MEDIA_AUDIO (API 33+)

suspend fun queryVideos(context: Context): List<LocalMediaItem> = withContext(Dispatchers.IO) {
    val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
    } else {
        MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    }
    val projection = arrayOf(
        MediaStore.Video.Media._ID,
        MediaStore.Video.Media.DISPLAY_NAME,
        MediaStore.Video.Media.DURATION,
        MediaStore.Video.Media.SIZE,
        MediaStore.Video.Media.MIME_TYPE
    )
    context.contentResolver.query(collection, projection, null, null,
        "${MediaStore.Video.Media.DATE_ADDED} DESC")?.use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
        val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
        val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
        val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
        buildList {
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                add(LocalMediaItem(
                    contentUri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id),
                    displayName = cursor.getString(nameCol),
                    durationMs = cursor.getLong(durationCol),
                    mimeType = cursor.getString(mimeCol) ?: "video/*"
                ))
            }
        }
    } ?: emptyList()
}
```

### Pattern 5: SAF File Picker in Compose

**What:** `rememberLauncherForActivityResult` with `ActivityResultContracts.OpenDocument` — must live in Composable, NOT in ViewModel.

```kotlin
// Source: https://developer.android.com/training/basics/intents/result
// rememberLauncherForActivityResult must be called at composable scope

@Composable
fun IptvScreen(viewModel: IptvViewModel = hiltViewModel()) {
    // Launcher for picking local M3U file
    val m3uFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { viewModel.loadFromUri(it) }
    }

    // Launcher for picking local media file (LOCAL-01)
    val mediaFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { viewModel.castLocalFile(it) }
    }

    // Trigger: m3uFileLauncher.launch(arrayOf("audio/x-mpegurl", "application/x-mpegurl", "*/*"))
}
```

### Pattern 6: Room Migration — Version 1 → 2

**What:** Add `IptvChannelEntity` and `EpgProgramEntity` tables using Room autoMigration.

```kotlin
// Source: https://developer.android.com/training/data-storage/room/migrating-db-versions
// Room 2.4+ supports autoMigration for simple additions

@Database(
    entities = [HistoryEntry::class, Bookmark::class,
                IptvChannelEntity::class, EpgProgramEntity::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2)
    ]
)
abstract class AirCastDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun iptvChannelDao(): IptvChannelDao
    abstract fun epgProgramDao(): EpgProgramDao
}
```

### Anti-Patterns to Avoid

- **Loading entire M3U into a String before parsing:** A real-world IPTV M3U can be 5-20 MB. Use `BufferedReader.lineSequence()` from `contentResolver.openInputStream()` or OkHttp's `ResponseBody.byteStream()`.
- **Using `MediaStore.MediaColumns.DATA` (file path) to create cast URLs:** This column is deprecated on Android 10+. Use content URIs from `_ID` + `ContentUris.withAppendedId()`. Pass the content URI to `LocalMediaServer.register()`.
- **Registering `ActivityResultLauncher` inside a ViewModel:** It must be registered at composable scope with `rememberLauncherForActivityResult`. Pass the launcher callback result (URI) to the ViewModel.
- **Not implementing HTTP 206 in LocalMediaServer:** Without range support, DLNA TVs will fail to seek or refuse to play entirely. The `SubtitleFileServer` pattern (single string response) is NOT sufficient for media.
- **Forgetting Room schema export:** The project already has `ksp { arg("room.schemaLocation", ...) }` in build.gradle.kts. AutoMigration requires schema files to exist. After bumping to version 2 you MUST run a build once so Room generates the schema JSON diff.
- **Querying MediaStore on the main thread:** Use `withContext(Dispatchers.IO)` — the cursor query can be slow on large libraries.

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Remote M3U download | Custom HTTP client | OkHttp (already in project) | Redirect handling, gzip, timeout, connection pooling already done |
| Channel logo loading | Custom image cache | Coil 3.1.0 (already in project) | Disk cache, memory cache, Compose integration |
| Channel/EPG data persistence | Custom file storage | Room (already in project) | Query, index, flow-based reactivity |
| Casting to Chromecast | Custom media source | Existing `castUrl()` in CastViewModel | Full pipeline already wired in Phase 3 |
| Casting to DLNA | Custom SOAP | Existing `DlnaProtocol` in CastViewModel | Already wired in Phase 4 |
| XMLTV XML parsing | regex string matching | Android `XmlPullParser` (built-in) | XMLTV has deeply nested structure with character data; regex breaks on whitespace variants |

**Key insight:** The cast layer is complete — Phase 7 is entirely a data acquisition problem. Every new component feeds into `castUrl(url, title)` which already handles both Chromecast and DLNA routing.

---

## Common Pitfalls

### Pitfall 1: NanoHTTPD Range Request Omission
**What goes wrong:** DLNA TV plays the file from the start but cannot seek — scrubbing jumps back to 0:00. Some DLNA devices refuse to start playback entirely if the server does not declare `Accept-Ranges: bytes`.
**Why it happens:** `SubtitleFileServer` is the existing template and it doesn't implement ranges (subtitles are served as static strings, no seeking needed). Copying that pattern for media fails.
**How to avoid:** In `LocalMediaServer.serve()`, always add `Accept-Ranges: bytes` header. When the `Range:` header is present in the request, return HTTP 206 with `Content-Range` header.
**Warning signs:** DLNA cast starts, video plays 1-2 seconds then stops; or scrubbing jumps back to start.

### Pitfall 2: M3U MIME Type for File Picker
**What goes wrong:** `ActivityResultContracts.OpenDocument` with `type = "audio/x-mpegurl"` rejects .m3u files on some devices where the file manager reports them as `application/octet-stream`.
**Why it happens:** M3U files have no universally agreed MIME type.
**How to avoid:** Pass multiple MIME types: `arrayOf("audio/x-mpegurl", "application/x-mpegurl", "audio/mpegurl", "*/*")`. The `*/*` fallback ensures the picker always opens even if the MIME filtering is restrictive.
**Warning signs:** File picker appears empty or disallows selecting .m3u/.m3u8 files.

### Pitfall 3: Permission Handling Split at API 33
**What goes wrong:** App crashes on API 33+ with `SecurityException` when querying MediaStore for video/audio because `READ_EXTERNAL_STORAGE` is no longer sufficient.
**Why it happens:** Android 13 (API 33) replaced `READ_EXTERNAL_STORAGE` with granular `READ_MEDIA_VIDEO` and `READ_MEDIA_AUDIO` permissions.
**How to avoid:** Declare both old and new permissions in manifest. At runtime: request `READ_MEDIA_VIDEO` + `READ_MEDIA_AUDIO` on API 33+, request `READ_EXTERNAL_STORAGE` on API 26-32. The project's `minSdk = 26` means both code paths are needed.
```xml
<!-- In AndroidManifest.xml -->
<uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE"
    android:maxSdkVersion="32" />
<uses-permission android:name="android.permission.READ_MEDIA_VIDEO" />
<uses-permission android:name="android.permission.READ_MEDIA_AUDIO" />
```
**Warning signs:** `SecurityException` in logcat mentioning `READ_MEDIA_VIDEO` or `READ_EXTERNAL_STORAGE`.

### Pitfall 4: Room autoMigration Requires Schema JSON
**What goes wrong:** Build fails with "Cannot find migration from 1 to 2" even though `autoMigrations = [AutoMigration(from=1, to=2)]` is set.
**Why it happens:** Room autoMigration works by diffing the schema JSON files between versions. If version 1's `1.json` does not exist in `app/schemas/`, Room cannot compute the diff.
**How to avoid:** The project already sets `ksp { arg("room.schemaLocation", ...) }`. Run `./gradlew assembleDebug` once with version still at 1 to generate `1.json`. Then bump to version 2 and add autoMigration.
**Warning signs:** Build-time KSP error: `Room cannot verify the data integrity`.

### Pitfall 5: Large EPG XML Memory Spike
**What goes wrong:** App gets OOM-killed while parsing EPG. EPG XMLTV files from popular IPTV providers are routinely 20-100 MB.
**Why it happens:** Using DOM (Document/DocumentBuilder) loads the entire XML tree into heap before any iteration.
**How to avoid:** Use `android.util.Xml.newPullParser()` (XmlPullParser) which streams. Parse and insert into Room in batches of 500 within the same coroutine on `Dispatchers.IO`.
**Warning signs:** Logcat shows GC pressure or `OutOfMemoryError` during EPG load.

### Pitfall 6: EPG is Optional, Not Always Present
**What goes wrong:** App crashes or shows loading spinner indefinitely waiting for EPG when the M3U has no `url-tvg` header.
**Why it happens:** Treating EPG as a required part of the M3U load flow.
**How to avoid:** EPG loading is fire-and-forget. Parse the `#EXTM3U` header for `url-tvg="..."`. If absent, skip EPG entirely. The channel browser UI must work with or without EPG data.

### Pitfall 7: IptvScreen Navigation — LibraryScreen Expansion vs New Route
**What goes wrong:** Uncertainty about where to put the IPTV channel browser. The existing nav has 5 tabs: Browser, Devices, Queue, Library, Settings.
**Why it happens:** LibraryScreen currently shows history. IPTV is a "Library" concept but the tab is already used.
**How to avoid:** Expand `LibraryScreen` to a two-section screen (tabs or segments): "History" (existing) + "IPTV" (new). Local media browser can be a third section or a route from Library. This avoids adding a 6th nav tab which would crowd the bottom bar. The planner decides the exact UI structure.

---

## Code Examples

### EXTINF Attribute Regex

```kotlin
// Source: M3U EXTINF spec analysis — https://en.f-player.ru/extm3u-iptv-format
// Handles both quoted values and the comma-separated channel name at end

private val ATTR_RE = Regex("""([\w-]+)="([^"]*)"""")
// Usage: ATTR_RE.findAll(extinf).associate { it.groupValues[1] to it.groupValues[2] }
```

### url-tvg Extraction from #EXTM3U header

```kotlin
// The EPG URL lives in the first line of the file
// #EXTM3U url-tvg="http://example.com/epg.xml" tvg-shift=0
private val URL_TVG_RE = Regex("""url-tvg="([^"]+)" """)
fun extractEpgUrl(extm3uLine: String): String? =
    URL_TVG_RE.find(extm3uLine)?.groupValues?.get(1)
```

### Runtime Permission Request — Compose

```kotlin
// Source: https://developer.android.com/training/permissions/requesting
// Use rememberLauncherForActivityResult in Composable

val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    arrayOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_AUDIO)
} else {
    arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

val permLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestMultiplePermissions()
) { granted ->
    if (granted.values.all { it }) viewModel.loadLocalMedia()
}
```

### Room Entity for IptvChannelEntity

```kotlin
@Entity(tableName = "iptv_channels",
    indices = [Index("playlist_id"), Index("group_title"), Index("name")])
data class IptvChannelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "channel_id") val channelId: String,
    val name: String,
    @ColumnInfo(name = "logo_url") val logoUrl: String?,
    @ColumnInfo(name = "stream_url") val streamUrl: String,
    @ColumnInfo(name = "group_title") val groupTitle: String?,
    @ColumnInfo(name = "epg_id") val epgId: String?,
    @ColumnInfo(name = "playlist_id") val playlistId: Long,
    @ColumnInfo(name = "is_favorite") val isFavorite: Boolean = false
)
```

### Room DAO for Channel Search

```kotlin
@Dao
interface IptvChannelDao {
    @Query("SELECT * FROM iptv_channels WHERE playlist_id = :pid ORDER BY name")
    fun getByPlaylist(pid: Long): Flow<List<IptvChannelEntity>>

    @Query("SELECT * FROM iptv_channels WHERE playlist_id = :pid AND name LIKE '%' || :q || '%' ORDER BY name")
    fun search(pid: Long, q: String): Flow<List<IptvChannelEntity>>

    @Query("SELECT DISTINCT group_title FROM iptv_channels WHERE playlist_id = :pid AND group_title IS NOT NULL ORDER BY group_title")
    fun getGroups(pid: Long): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(channels: List<IptvChannelEntity>)

    @Query("DELETE FROM iptv_channels WHERE playlist_id = :pid")
    suspend fun deleteByPlaylist(pid: Long)
}
```

### MIME Type Map for Local Media

```kotlin
// Source: Android MimeTypeMap + known gaps (MKV, AVI not always in system map)
// Use this fallback map before ContentResolver.getType()

val EXTENSION_MIME_MAP = mapOf(
    "mp4" to "video/mp4",
    "mkv" to "video/x-matroska",
    "avi" to "video/x-msvideo",
    "webm" to "video/webm",
    "mov" to "video/quicktime",
    "mp3" to "audio/mpeg",
    "flac" to "audio/flac",
    "m3u8" to "application/x-mpegURL"
)

fun mimeTypeForUri(context: Context, uri: Uri, fileName: String): String {
    // 1. Try ContentResolver (most accurate for content:// URIs)
    context.contentResolver.getType(uri)?.let { return it }
    // 2. Fall back to extension map
    val ext = fileName.substringAfterLast('.', "").lowercase()
    return EXTENSION_MIME_MAP[ext] ?: MimeTypeMap.getSingleton()
        .getMimeTypeFromExtension(ext) ?: "application/octet-stream"
}
```

---

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| `READ_EXTERNAL_STORAGE` for all media | `READ_MEDIA_VIDEO` + `READ_MEDIA_AUDIO` separate permissions | Android 13 / API 33 (2022) | Must handle both in a minSdk 26 app |
| `onActivityResult` for file picking | `rememberLauncherForActivityResult` / `ActivityResultContracts` | AndroidX Activity 1.2+ (2021), now mandatory in Compose | `onActivityResult` is deprecated — do not use |
| DOM XML parsing | `XmlPullParser` (SAX-style) | Best practice since Android early days, more critical with large EPG files | Required for large EPG XML to avoid OOM |
| File path (`DATA` column) for media access | Content URI via `_ID` + `ContentUris.withAppendedId()` | Android 10 scoped storage | `DATA` column deprecated; content URIs work across all API levels |

**Deprecated/outdated:**
- `MediaStore.MediaColumns.DATA`: Avoid using as a file path. Use content URIs exclusively.
- `startActivityForResult()` / `onActivityResult()`: Deprecated — use `ActivityResultContracts`.

---

## Open Questions

1. **Navigation: Where does IPTV live in the bottom nav?**
   - What we know: 5 tabs exist (Browser, Devices, Queue, Library, Settings). LibraryScreen currently shows history. IPTV is logically "Library" content.
   - What's unclear: Whether to expand LibraryScreen with tabs, add a 6th nav tab, or put IPTV inside a modal/sheet from Library.
   - Recommendation: Expand LibraryScreen to show "History" + "IPTV" + "Local Files" as three segments using a `TabRow` or `PrimaryTabRow`. No new nav item needed. This is the planner's decision — research supports either approach.

2. **IptvPlaylist model — DataStore vs Room?**
   - What we know: `IptvPlaylist` data class already exists as a stub (no Room annotation). It stores playlist metadata (name, sourceUrl, channelCount, lastRefreshed).
   - What's unclear: Whether playlist metadata should be in Room (alongside channels) or DataStore (simpler).
   - Recommendation: Put it in Room as a `IptvPlaylistEntity` (parent of `IptvChannelEntity` via `playlist_id` FK). This enables querying channel count directly and cascade-deleting channels when a playlist is removed.

3. **EPG time zone handling in XMLTV**
   - What we know: XMLTV timestamps include timezone offset (`"20240315143000 +0000"`). Parsing requires `SimpleDateFormat` with `zzz` or manual offset parsing.
   - What's unclear: Whether to store as UTC epoch (Long) or as raw string.
   - Recommendation: Parse to UTC epoch Long for Room storage. Use `SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US)` to parse. Store as `Long` in `EpgProgramEntity.startTime` and `endTime`.

---

## Validation Architecture

The project has no test infrastructure for this phase yet (no existing tests cover IPTV/local media). `nyquist_validation` is not explicitly set to false in `config.json`, so it is treated as enabled.

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 4 (already in project: `testImplementation(libs.junit)`) |
| Config file | None — standard Android JUnit runner |
| Quick run command | `./gradlew :app:testDebugUnitTest --tests "com.aircast.iptv.*"` |
| Full suite command | `./gradlew :app:testDebugUnitTest` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| IPTV-01 | M3U parser produces correct channel list from sample input | unit | `./gradlew :app:testDebugUnitTest --tests "*.M3UParserTest"` | Wave 0 |
| IPTV-01 | url-tvg EPG URL extracted from #EXTM3U header | unit | `./gradlew :app:testDebugUnitTest --tests "*.M3UParserTest"` | Wave 0 |
| IPTV-02 | Channel search query returns matching channels | unit (Room in-memory) | `./gradlew :app:testDebugUnitTest --tests "*.IptvChannelDaoTest"` | Wave 0 |
| IPTV-04 | XMLTV parser produces correct EpgProgramEntity list | unit | `./gradlew :app:testDebugUnitTest --tests "*.XmltvParserTest"` | Wave 0 |
| LOCAL-01 | mimeTypeForUri returns correct type for .mkv, .flac, .avi | unit | `./gradlew :app:testDebugUnitTest --tests "*.MimeTypeTest"` | Wave 0 |
| IPTV-03 | Cast IPTV channel to TV | manual-only | n/a — requires live IPTV stream + cast device | manual |
| LOCAL-02 | Local file plays on TV with seeking | manual-only | n/a — requires physical device + NanoHTTPD + DLNA TV | manual |

### Wave 0 Gaps

- [ ] `app/src/test/java/com/aircast/iptv/M3UParserTest.kt` — covers IPTV-01 (valid EXTINF, malformed lines, url-tvg extraction)
- [ ] `app/src/test/java/com/aircast/iptv/IptvChannelDaoTest.kt` — covers IPTV-02 (Room in-memory DB, search/filter queries)
- [ ] `app/src/test/java/com/aircast/iptv/XmltvParserTest.kt` — covers IPTV-04 (sample XMLTV snippet → EpgProgramEntity)
- [ ] `app/src/test/java/com/aircast/localmedia/MimeTypeTest.kt` — covers LOCAL-01 (extension fallback map)
- [ ] `app/src/test/resources/sample.m3u` — test fixture for M3UParserTest
- [ ] `app/src/test/resources/sample_epg.xml` — test fixture for XmltvParserTest

---

## Sources

### Primary (HIGH confidence)
- Android Developers — MediaStore media access: https://developer.android.com/training/data-storage/shared/media
- Android Developers — Storage Access Framework (OpenDocument): https://developer.android.com/guide/topics/providers/document-provider
- Android Developers — Activity Result API: https://developer.android.com/training/basics/intents/result
- Android Developers — Room migrations: https://developer.android.com/training/data-storage/room/migrating-db-versions
- Android Developers — XmlPullParser: https://developer.android.com/training/basics/network-ops/xml
- Android Developers — Android 13 media permissions: https://developer.android.com/about/versions/13/behavior-changes-13

### Secondary (MEDIUM confidence)
- M3U EXTINF format specification (IPTV community): https://en.f-player.ru/extm3u-iptv-format
- XMLTV wiki: https://wiki.xmltv.org/index.php/Main_Page
- NanoHTTPD Android-MediaStreamingServer (Range support reference): https://github.com/TakuCoder/Android-MediaStreamingServer
- BjoernPetersen m3u-parser (reviewed, not used — memory limitation): https://github.com/BjoernPetersen/m3u-parser
- Android storage 2025 overview: https://medium.com/@mahesh31.ambekar/android-storage-in-2025-everything-developers-must-know-photo-picker-to-all-files-access-efeacd152b1e

### Tertiary (LOW confidence — training data cross-verified with above)
- NanoHTTPD range request handling pattern (derived from NanoHTTPD issue #232 + Android-MediaStreamingServer)
- XMLTV timestamp format `"yyyyMMddHHmmss Z"` (derived from XMLTV wiki + community forum examples)

---

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — all libraries are already in the project; no new dependencies to evaluate
- M3U parsing: HIGH — EXTINF format is stable and well-documented; hand-rolled parser pattern verified
- XMLTV parsing: HIGH — XmlPullParser is official Android API; XMLTV format is stable
- MediaStore permissions: HIGH — verified against official Android 13 behavior changes docs
- NanoHTTPD range requests: MEDIUM — pattern is well-known but exact implementation derives from community examples, not official NanoHTTPD docs
- Room migration: HIGH — autoMigration for new table is well-documented; schema JSON prerequisite is a known gotcha

**Research date:** 2026-03-16
**Valid until:** 2026-04-16 (stable APIs — Android storage APIs and M3U format do not change rapidly)
