package com.aircast.audiocapture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.PipedInputStream
import java.io.PipedOutputStream

/**
 * Foreground service that captures system audio via AudioPlaybackCapture (Android 10+)
 * and streams it as a WAV/PCM HTTP stream that DLNA/Chromecast/AirPlay devices can play.
 *
 * Flow:
 * 1. Activity starts MediaProjection consent dialog
 * 2. Result intent is passed to this service
 * 3. Service creates MediaProjection → AudioPlaybackCaptureConfiguration → AudioRecord
 * 4. NanoHTTPD serves the raw PCM stream as audio/wav on a local port
 * 5. CastViewModel casts the http://phone-ip:port/audio URL to the selected device
 */
@RequiresApi(Build.VERSION_CODES.Q)
class AudioCaptureService : Service() {

    companion object {
        private const val TAG = "AudioCapture"
        const val CHANNEL_ID = "audio_capture_channel"
        const val NOTIFICATION_ID = 2001
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"

        private const val SAMPLE_RATE = 44100
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_STEREO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT

        var streamPort: Int = 0
            private set
        var isCapturing: Boolean = false
            private set
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var mediaProjection: MediaProjection? = null
    private var audioRecord: AudioRecord? = null
    private var httpServer: AudioStreamServer? = null
    private var captureJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, -1) ?: -1
        val resultData = intent?.getParcelableExtra<Intent>(EXTRA_RESULT_DATA)

        if (resultCode == -1 || resultData == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, buildNotification())

        val projectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        mediaProjection = projectionManager.getMediaProjection(resultCode, resultData)

        startCapture()
        return START_NOT_STICKY
    }

    private fun startCapture() {
        val projection = mediaProjection ?: return

        val config = AudioPlaybackCaptureConfiguration.Builder(projection)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .build()

        val bufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT)

        audioRecord = AudioRecord.Builder()
            .setAudioPlaybackCaptureConfig(config)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(CHANNEL_CONFIG)
                    .setEncoding(AUDIO_FORMAT)
                    .build()
            )
            .setBufferSizeInBytes(bufferSize * 2)
            .build()

        // Start HTTP stream server
        val pipedOut = PipedOutputStream()
        val pipedIn = PipedInputStream(pipedOut, bufferSize * 4)

        httpServer = AudioStreamServer(pipedIn).also {
            it.start()
            streamPort = it.listeningPort
        }

        audioRecord?.startRecording()
        isCapturing = true

        captureJob = scope.launch {
            val buffer = ByteArray(bufferSize)
            while (isActive && isCapturing) {
                val read = audioRecord?.read(buffer, 0, buffer.size) ?: -1
                if (read > 0) {
                    try {
                        pipedOut.write(buffer, 0, read)
                    } catch (_: Exception) {
                        break
                    }
                }
            }
        }

        Log.d(TAG, "Audio capture started, streaming on port $streamPort")
    }

    override fun onDestroy() {
        isCapturing = false
        captureJob?.cancel()
        audioRecord?.stop()
        audioRecord?.release()
        audioRecord = null
        httpServer?.stop()
        httpServer = null
        mediaProjection?.stop()
        mediaProjection = null
        streamPort = 0
        scope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Audio Capture",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Active while capturing system audio"
        }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("AirCast Audio Capture")
            .setContentText("Streaming system audio to your TV")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(true)
            .build()

    /**
     * Minimal NanoHTTPD that serves the PipedInputStream as an infinite audio/wav stream.
     * DLNA and Chromecast can play chunked PCM streams.
     */
    private class AudioStreamServer(
        private val audioStream: PipedInputStream
    ) : NanoHTTPD(0) {

        override fun serve(session: IHTTPSession): Response {
            // Serve raw PCM as WAV with a chunked transfer — infinite stream
            return newChunkedResponse(
                Response.Status.OK,
                "audio/wav",
                audioStream
            ).also {
                it.addHeader("Transfer-Encoding", "chunked")
                it.addHeader("Access-Control-Allow-Origin", "*")
                it.addHeader("Cache-Control", "no-cache")
            }
        }
    }
}
