package com.aircast.cast

import android.content.Context
import android.util.Log
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.MediaTrack
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import androidx.mediarouter.media.MediaControlIntent
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.MediaError
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "CastSession"

@Singleton
class CastSessionManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val castRepository: CastRepository
) {
    private var castContext: CastContext? = null

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected

    private val _isSuspended = MutableStateFlow(false)
    val isSuspended: StateFlow<Boolean> = _isSuspended

    private val _connectedDeviceName = MutableStateFlow<String?>(null)
    val connectedDeviceName: StateFlow<String?> = _connectedDeviceName

    val remoteMediaClient: RemoteMediaClient?
        get() = castContext?.sessionManager?.currentCastSession?.remoteMediaClient

    private val sessionListener = object : SessionManagerListener<CastSession> {
        override fun onSessionStarted(session: CastSession, sessionId: String) {
            Log.wtf(TAG, "Session STARTED: ${session.castDevice?.friendlyName} id=$sessionId")
            _isConnected.value = true
            _connectedDeviceName.value = session.castDevice?.friendlyName
        }

        override fun onSessionEnded(session: CastSession, error: Int) {
            Log.wtf(TAG, "Session ENDED: error=$error")
            _isConnected.value = false
            _isSuspended.value = false
            _connectedDeviceName.value = null
        }

        override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) {
            Log.wtf(TAG, "Session RESUMED: ${session.castDevice?.friendlyName} wasSuspended=$wasSuspended")
            _isConnected.value = true
            _isSuspended.value = false
            _connectedDeviceName.value = session.castDevice?.friendlyName
        }

        override fun onSessionStarting(session: CastSession) {
            Log.wtf(TAG, "Session STARTING...")
        }

        override fun onSessionStartFailed(session: CastSession, error: Int) {
            Log.wtf(TAG, "Session START FAILED: error=$error")
            _isConnected.value = false
        }

        override fun onSessionEnding(session: CastSession) {}
        override fun onSessionResuming(session: CastSession, sessionId: String) {}
        override fun onSessionResumeFailed(session: CastSession, error: Int) {}
        override fun onSessionSuspended(session: CastSession, reason: Int) {
            Log.wtf(TAG, "Session SUSPENDED: reason=$reason")
            _isSuspended.value = true
            // Do NOT set _isConnected = false — session may recover
        }
    }

    private var mediaRouter: MediaRouter? = null
    private var routeSelector: MediaRouteSelector? = null

    fun initialize() {
        if (!castRepository.castAvailable) {
            Log.wtf(TAG, "initialize: Cast SDK not available, skipping")
            return
        }
        try {
            castContext = CastContext.getSharedInstance(context)
            castContext?.sessionManager?.addSessionManagerListener(sessionListener, CastSession::class.java)

            // Set up MediaRouter for route selection
            mediaRouter = MediaRouter.getInstance(context)
            routeSelector = MediaRouteSelector.Builder()
                .addControlCategory(
                    CastMediaControlIntent.categoryForCast(
                        CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID
                    )
                )
                .addControlCategory(MediaControlIntent.CATEGORY_REMOTE_PLAYBACK)
                .build()

            val current = castContext?.sessionManager?.currentCastSession
            _isConnected.value = current?.isConnected == true
            _connectedDeviceName.value = current?.castDevice?.friendlyName
            Log.wtf(TAG, "initialize: OK, currently connected=${_isConnected.value} device=${_connectedDeviceName.value}")
        } catch (e: Exception) {
            Log.wtf(TAG, "initialize: FAILED — ${e.message}")
        }
    }

    /**
     * Connect to a Chromecast device by selecting its MediaRouter route.
     * This triggers the Cast SDK to establish a session automatically.
     */
    fun connectToDevice(deviceIp: String, deviceName: String): Boolean {
        val router = mediaRouter ?: run {
            Log.wtf(TAG, "connectToDevice: MediaRouter not initialized")
            return false
        }
        val selector = routeSelector ?: return false

        // Find the route matching this device's IP/name
        val route = router.routes.firstOrNull { route ->
            !route.isDefault && !route.isBluetooth &&
            route.matchesSelector(selector) &&
            (route.name.contains(deviceName.split("-").firstOrNull() ?: "", ignoreCase = true) ||
             route.description?.contains(deviceIp) == true)
        }

        if (route != null) {
            Log.wtf(TAG, "connectToDevice: selecting route '${route.name}' for $deviceName")
            route.select()
            return true
        } else {
            // Try matching by listing all available routes
            val allRoutes = router.routes.filter { !it.isDefault && !it.isBluetooth && it.matchesSelector(selector) }
            Log.wtf(TAG, "connectToDevice: no route matched for $deviceName ($deviceIp). Available: ${allRoutes.map { it.name }}")
            // If only one Chromecast route, select it
            if (allRoutes.size == 1) {
                Log.wtf(TAG, "connectToDevice: only one route available, selecting '${allRoutes[0].name}'")
                allRoutes[0].select()
                return true
            }
            return false
        }
    }

    fun disconnect() {
        Log.wtf(TAG, "disconnect")
        castContext?.sessionManager?.endCurrentSession(true)
        _isConnected.value = false
        _connectedDeviceName.value = null
    }

    /**
     * Cast a video URL to the connected Chromecast.
     * The TV fetches the URL itself — phone is just the controller.
     */
    fun castVideo(
        videoUrl: String,
        title: String,
        subtitleUrl: String? = null,
        isLive: Boolean = false,
        contentType: String? = null
    ): Boolean {
        val client = remoteMediaClient
        if (client == null) {
            Log.wtf(TAG, "castVideo: No RemoteMediaClient — not connected to Chromecast")
            return false
        }

        val tracks = mutableListOf<MediaTrack>()
        subtitleUrl?.let { subUrl ->
            val mimeType = if (subUrl.endsWith(".vtt", ignoreCase = true)) "text/vtt" else "application/x-subrip"
            tracks.add(
                MediaTrack.Builder(1L, MediaTrack.TYPE_TEXT)
                    .setName("Subtitle")
                    .setContentId(subUrl)
                    .setContentType(mimeType)
                    .setSubtype(MediaTrack.SUBTYPE_SUBTITLES)
                    .setLanguage("en")
                    .build()
            )
        }

        val streamType = if (isLive) MediaInfo.STREAM_TYPE_LIVE else MediaInfo.STREAM_TYPE_BUFFERED

        val resolvedContentType = contentType ?: when {
            videoUrl.contains(".m3u8", ignoreCase = true) -> "application/x-mpegURL"
            videoUrl.contains(".mpd", ignoreCase = true) -> "application/dash+xml"
            videoUrl.contains(".mp3", ignoreCase = true) -> "audio/mpeg"
            videoUrl.contains(".flac", ignoreCase = true) -> "audio/flac"
            videoUrl.contains(".wav", ignoreCase = true) -> "audio/wav"
            videoUrl.contains(".aac", ignoreCase = true) -> "audio/aac"
            videoUrl.contains(".ogg", ignoreCase = true) -> "audio/ogg"
            videoUrl.contains(".webm", ignoreCase = true) -> "video/webm"
            videoUrl.contains(".mkv", ignoreCase = true) -> "video/x-matroska"
            else -> "video/mp4"
        }

        val isAudio = resolvedContentType.startsWith("audio/")
        val metadata = MediaMetadata(
            if (isAudio) MediaMetadata.MEDIA_TYPE_MUSIC_TRACK else MediaMetadata.MEDIA_TYPE_MOVIE
        ).apply {
            putString(MediaMetadata.KEY_TITLE, title)
        }

        val mediaInfo = MediaInfo.Builder(videoUrl)
            .setStreamType(streamType)
            .setContentType(resolvedContentType)
            .setMetadata(metadata)
            .setMediaTracks(tracks)
            .build()

        val loadRequest = MediaLoadRequestData.Builder()
            .setMediaInfo(mediaInfo)
            .setAutoplay(true)
            .apply { if (tracks.isNotEmpty()) setActiveTrackIds(longArrayOf(1L)) }
            .build()

        Log.wtf(TAG, "castVideo: loading $resolvedContentType to ${_connectedDeviceName.value}: ${videoUrl.take(80)}")

        // Register callback for real-time status updates
        registerMediaCallback()

        client.load(loadRequest).addStatusListener { /* fire and forget */ }
        return true
    }

    fun pause() {
        val c = remoteMediaClient
        Log.wtf(TAG, "pause: client=${if (c != null) "OK" else "NULL"}")
        c?.pause()
    }
    fun play() {
        val c = remoteMediaClient
        Log.wtf(TAG, "play: client=${if (c != null) "OK" else "NULL"}")
        c?.play()
    }
    fun seekTo(positionMs: Long) {
        val c = remoteMediaClient
        Log.wtf(TAG, "seekTo: $positionMs client=${if (c != null) "OK" else "NULL"}")
        c?.seek(positionMs)
    }
    fun stop() {
        val c = remoteMediaClient
        Log.wtf(TAG, "stop: client=${if (c != null) "OK" else "NULL"}")
        c?.stop()
    }

    // Real-time playback state — updated via callback, no polling needed
    private val _isPlaying = MutableStateFlow(false)
    val isPlayingFlow: StateFlow<Boolean> = _isPlaying

    private val _positionMs = MutableStateFlow(0L)
    val positionMsFlow: StateFlow<Long> = _positionMs

    private val _durationMs = MutableStateFlow(0L)
    val durationMsFlow: StateFlow<Long> = _durationMs

    private val mediaCallback = object : RemoteMediaClient.Callback() {
        override fun onStatusUpdated() {
            val client = remoteMediaClient ?: return
            _isPlaying.value = client.isPlaying
            _positionMs.value = client.approximateStreamPosition
            _durationMs.value = client.mediaStatus?.mediaInfo?.streamDuration ?: 0L
        }

        override fun onMediaError(error: MediaError) {
            Log.wtf(TAG, "Media error: ${error.reason} ${error.detailedErrorCode}")
        }
    }

    fun registerMediaCallback() {
        remoteMediaClient?.registerCallback(mediaCallback)
    }

    fun unregisterMediaCallback() {
        remoteMediaClient?.unregisterCallback(mediaCallback)
    }

    fun getPositionMs(): Long = remoteMediaClient?.approximateStreamPosition ?: _positionMs.value
    fun getDurationMs(): Long = remoteMediaClient?.mediaStatus?.mediaInfo?.streamDuration ?: _durationMs.value
    fun isPlaying(): Boolean = remoteMediaClient?.isPlaying ?: _isPlaying.value
}
