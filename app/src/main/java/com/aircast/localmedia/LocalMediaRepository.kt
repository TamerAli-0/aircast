package com.aircast.localmedia

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

// ── MIME type map ─────────────────────────────────────────────────────────────
// File-level so MimeTypeTest can import it without an Android context.
val EXTENSION_MIME_MAP: Map<String, String> = mapOf(
    "mp4"  to "video/mp4",
    "mkv"  to "video/x-matroska",
    "avi"  to "video/x-msvideo",
    "webm" to "video/webm",
    "mov"  to "video/quicktime",
    "mp3"  to "audio/mpeg",
    "flac" to "audio/flac"
)

/**
 * A single local media item returned from MediaStore.
 */
data class LocalMediaItem(
    val contentUri: Uri,
    val displayName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val mimeType: String,
    val albumArtUri: Uri? = null // Audio only — album art from MediaStore
)

/**
 * Resolve the MIME type for a local file, falling back to [EXTENSION_MIME_MAP]
 * then Android's MimeTypeMap if ContentResolver returns null.
 */
fun mimeTypeForFile(context: Context, uri: Uri, displayName: String): String {
    context.contentResolver.getType(uri)?.let { return it }
    val ext = displayName.substringAfterLast('.', "").lowercase()
    return EXTENSION_MIME_MAP[ext]
        ?: android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        ?: "application/octet-stream"
}

// ── Repository ────────────────────────────────────────────────────────────────

@Singleton
class LocalMediaRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {

    /** Query all video files from MediaStore, sorted newest first. */
    suspend fun queryVideos(): List<LocalMediaItem> = withContext(Dispatchers.IO) {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        else
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI

        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.MIME_TYPE
        )

        context.contentResolver.query(
            collection, projection, null, null,
            "${MediaStore.Video.Media.DATE_ADDED} DESC"
        )?.use { cursor ->
            val idCol   = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val durCol  = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)

            buildList {
                while (cursor.moveToNext()) {
                    val id  = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id
                    )
                    add(
                        LocalMediaItem(
                            contentUri  = uri,
                            displayName = cursor.getString(nameCol) ?: "",
                            durationMs  = cursor.getLong(durCol),
                            sizeBytes   = cursor.getLong(sizeCol),
                            mimeType    = cursor.getString(mimeCol) ?: "video/*"
                        )
                    )
                }
            }
        } ?: emptyList()
    }

    /** Query all audio files from MediaStore, sorted newest first. */
    suspend fun queryAudio(): List<LocalMediaItem> = withContext(Dispatchers.IO) {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        else
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.ALBUM_ID
        )

        context.contentResolver.query(
            collection, projection, null, null,
            "${MediaStore.Audio.Media.DATE_ADDED} DESC"
        )?.use { cursor ->
            val idCol      = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val nameCol    = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val durCol     = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val sizeCol    = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val mimeCol    = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)

            val albumArtBase = Uri.parse("content://media/external/audio/albumart")

            buildList {
                while (cursor.moveToNext()) {
                    val id      = cursor.getLong(idCol)
                    val albumId = cursor.getLong(albumIdCol)
                    val uri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id
                    )
                    val artUri = ContentUris.withAppendedId(albumArtBase, albumId)
                    add(
                        LocalMediaItem(
                            contentUri  = uri,
                            displayName = cursor.getString(nameCol) ?: "",
                            durationMs  = cursor.getLong(durCol),
                            sizeBytes   = cursor.getLong(sizeCol),
                            mimeType    = cursor.getString(mimeCol) ?: "audio/*",
                            albumArtUri = artUri
                        )
                    )
                }
            }
        } ?: emptyList()
    }
}
