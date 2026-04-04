package com.aircast.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.aircast.data.db.DownloadDao
import com.aircast.domain.model.DownloadStatus
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Returns true if enough time has elapsed since the last notification update.
 * Rate limit: at most 1 notification per second during active downloads.
 *
 * Completion notifications are NOT gated — callers must skip this check
 * when all downloads are complete.
 */
internal fun shouldNotifyProgress(lastNotifyMs: Long, now: Long): Boolean =
    now - lastNotifyMs >= 1_000L

/**
 * Foreground service that hosts the download engine lifecycle and shows a
 * persistent notification with filename, progress %, and speed.
 *
 * Notification actions: PAUSE and CANCEL routed back via onStartCommand.
 *
 * Android 14+ requires foregroundServiceType="dataSync" for file downloads.
 */
@AndroidEntryPoint
class DownloadService : Service() {

    @Inject lateinit var repository: DownloadRepository
    @Inject lateinit var dao: DownloadDao

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var lastNotifyMs = 0L

    companion object {
        private const val NOTIFICATION_CHANNEL_ID = "downloads"
        private const val NOTIFICATION_ID = 2001
        const val ACTION_PAUSE = "PAUSE"
        const val ACTION_CANCEL = "CANCEL"
        const val EXTRA_DOWNLOAD_ID = "id"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        // Start foreground immediately with an initial "waiting" notification
        startForeground(NOTIFICATION_ID, buildNotification("Preparing download…", 0, 0L, null))
        observeDownloads()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> {
                val id = intent.getStringExtra(EXTRA_DOWNLOAD_ID) ?: return START_NOT_STICKY
                serviceScope.launch { repository.pause(id) }
            }
            ACTION_CANCEL -> {
                val id = intent.getStringExtra(EXTRA_DOWNLOAD_ID) ?: return START_NOT_STICKY
                serviceScope.launch { repository.cancel(id) }
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Download observation
    // ──────────────────────────────────────────────────────────────────────────

    private fun observeDownloads() {
        serviceScope.launch {
            dao.getAllDownloads().collect { downloads ->
                val activeDownloads = downloads.filter {
                    it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED
                }

                if (activeDownloads.isEmpty()) {
                    val completedCount = downloads.count { it.status == DownloadStatus.COMPLETED }
                    if (completedCount > 0) {
                        val notif = buildCompletionNotification(completedCount)
                        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
                        nm.notify(NOTIFICATION_ID, notif)
                    }
                    stopSelf()
                    return@collect
                }

                // Progress path — rate-limited to 1 update/second
                val now = System.currentTimeMillis()
                if (!shouldNotifyProgress(lastNotifyMs, now)) return@collect
                lastNotifyMs = now

                // Show the first active download in the notification
                val primary = activeDownloads.first()
                val progressPercent = if (primary.totalBytes > 0) {
                    ((primary.downloadedBytes.toDouble() / primary.totalBytes) * 100).toInt()
                        .coerceIn(0, 100)
                } else 0
                val speedKb = primary.speedBytesPerSec / 1024

                val notification = buildNotification(
                    filename = primary.filename,
                    progressPercent = progressPercent,
                    speedKb = speedKb,
                    currentDownloadId = primary.id
                )
                val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIFICATION_ID, notification)
            }
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Notification helpers
    // ──────────────────────────────────────────────────────────────────────────

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "Downloads",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "File download progress"
                setShowBadge(false)
            }
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(
        filename: String,
        progressPercent: Int,
        speedKb: Long,
        currentDownloadId: String?
    ): Notification {
        val pauseIntent = currentDownloadId?.let {
            PendingIntent.getService(
                this, 1,
                Intent(this, DownloadService::class.java).apply {
                    action = ACTION_PAUSE
                    putExtra(EXTRA_DOWNLOAD_ID, it)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val cancelIntent = currentDownloadId?.let {
            PendingIntent.getService(
                this, 2,
                Intent(this, DownloadService::class.java).apply {
                    action = ACTION_CANCEL
                    putExtra(EXTRA_DOWNLOAD_ID, it)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val builder = NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle(filename)
            .setContentText("$progressPercent% · ${speedKb}KB/s")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setProgress(100, progressPercent, progressPercent == 0)
            .setOnlyAlertOnce(true)
            .setOngoing(progressPercent < 100)

        if (pauseIntent != null) {
            builder.addAction(android.R.drawable.ic_media_pause, "Pause", pauseIntent)
        }
        if (cancelIntent != null) {
            builder.addAction(android.R.drawable.ic_delete, "Cancel", cancelIntent)
        }

        return builder.build()
    }

    private fun buildCompletionNotification(completedCount: Int): Notification {
        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle("Downloads complete")
            .setContentText("$completedCount file${if (completedCount != 1) "s" else ""} downloaded")
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setAutoCancel(true)
            .build()
    }
}
