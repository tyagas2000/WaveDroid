package com.wavedroid.app.downloader

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.wavedroid.app.MainActivity
import com.wavedroid.app.R
import com.wavedroid.app.data.local.DownloadTaskDao
import com.wavedroid.app.data.local.DownloadTaskEntity
import com.wavedroid.app.data.local.PlaylistDao
import com.wavedroid.app.data.local.TrackDao
import com.wavedroid.app.data.local.TrackEntity
import com.wavedroid.app.data.mediastore.MusicStorageManager
import com.wavedroid.app.domain.model.AudioFormat
import com.wavedroid.app.domain.model.DownloadStatus
import com.wavedroid.app.util.FormatUtils
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import kotlin.math.roundToInt

@AndroidEntryPoint
class DownloadService : Service() {

    companion object {
        const val ACTION_START_QUEUE = "com.wavedroid.app.action.START_QUEUE"
        const val ACTION_CANCEL_TASK = "com.wavedroid.app.action.CANCEL_TASK"
        const val EXTRA_TASK_ID = "extra_task_id"

        private const val CHANNEL_ID = "wavedroid_downloads"
        private const val NOTIFICATION_ID = 4101
    }

    @Inject lateinit var downloadTaskDao: DownloadTaskDao
    @Inject lateinit var trackDao: TrackDao
    @Inject lateinit var playlistDao: PlaylistDao
    @Inject lateinit var directAudioDownloader: DirectAudioDownloader
    @Inject lateinit var storageManager: MusicStorageManager

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var workerJob: Job? = null

    @Volatile
    private var activeTaskId: String? = null

    @Volatile
    private var cancelledTaskId: String? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL_TASK -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID)
                if (!taskId.isNullOrBlank()) {
                    handleCancelTask(taskId)
                }
            }
            else -> {
                startForegroundWithNotification(
                    title = "İndirme kuyruğu hazırlanıyor...",
                    content = "WaveDroid",
                    progress = 0,
                    indeterminate = true,
                    activeTaskId = null
                )
                ensureWorkerRunning()
            }
        }
        return START_NOT_STICKY
    }

    private fun handleCancelTask(taskId: String) {
        serviceScope.launch {
            if (activeTaskId == taskId) {
                cancelledTaskId = taskId
                directAudioDownloader.cancelDownload(taskId)
            }
            downloadTaskDao.updateStatus(taskId, DownloadStatus.CANCELLED.name, "Kullanıcı tarafından iptal edildi")
        }
    }

    private fun ensureWorkerRunning() {
        if (workerJob?.isActive == true) return
        workerJob = serviceScope.launch {
            downloadTaskDao.resetStaleRunningTasks()
            while (true) {
                val nextTask = downloadTaskDao.getNextQueuedTask() ?: break
                processTask(nextTask)
            }
            ServiceCompat.stopForeground(this@DownloadService, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private suspend fun processTask(task: DownloadTaskEntity) {
        activeTaskId = task.id
        cancelledTaskId = null
        val tempDir = File(cacheDir, "ytdlp_tmp")

        try {
            downloadTaskDao.updateProgress(
                taskId = task.id,
                statusName = DownloadStatus.DOWNLOADING.name,
                progress = 0f,
                downloadedBytes = 0L,
                expectedBytes = task.expectedBytes,
                speedText = "Başlatılıyor...",
                etaSeconds = 0L
            )

            updateNotification(
                title = task.title,
                content = "İndiriliyor...",
                progress = 0,
                indeterminate = true,
                activeTaskId = task.id
            )

            var lastUiUpdateMs = 0L
            val outputFile = directAudioDownloader.downloadAudio(task, tempDir) { percent, eta, speed, downloaded, total, isConverting ->
                val now = System.currentTimeMillis()
                if (now - lastUiUpdateMs >= 350L || isConverting || percent >= 99f) {
                    lastUiUpdateMs = now
                    val status = if (isConverting) DownloadStatus.CONVERTING else DownloadStatus.DOWNLOADING
                    val normalizedProgress = (percent / 100f).coerceIn(0f, 1f)
                    serviceScope.launch {
                        downloadTaskDao.updateProgress(
                            taskId = task.id,
                            statusName = status.name,
                            progress = normalizedProgress,
                            downloadedBytes = downloaded,
                            expectedBytes = total,
                            speedText = speed,
                            etaSeconds = eta
                        )
                    }
                    val sizeInfo = buildString {
                        if (total > 0L) {
                            append(FormatUtils.formatFileSize(downloaded))
                            append(" / ")
                            append(FormatUtils.formatFileSize(total))
                        } else {
                            append("${percent.roundToInt()}%")
                        }
                        if (speed.isNotBlank()) {
                            append(" • ")
                            append(speed)
                        }
                    }
                    updateNotification(
                        title = task.title,
                        content = if (isConverting) "Ses formatına dönüştürülüyor..." else sizeInfo,
                        progress = percent.roundToInt().coerceIn(0, 100),
                        indeterminate = isConverting,
                        activeTaskId = task.id
                    )
                }
            }

            if (cancelledTaskId == task.id) {
                downloadTaskDao.updateStatus(task.id, DownloadStatus.CANCELLED.name, "İptal edildi")
                return
            }

            downloadTaskDao.updateStatus(task.id, DownloadStatus.SAVING.name)
            updateNotification(
                title = task.title,
                content = "Music/WaveDroid klasörüne kaydediliyor...",
                progress = 100,
                indeterminate = true,
                activeTaskId = null
            )

            val format = AudioFormat.fromString(task.formatName)
            val actualExt = outputFile.extension.lowercase().ifBlank { format.extension }
            val mimeType = when (actualExt) {
                "mp3" -> "audio/mpeg"
                "opus", "ogg" -> "audio/ogg"
                "webm" -> "audio/webm"
                else -> "audio/mp4"
            }

            val baseFileName = FormatUtils.sanitizeFileName("${task.artist} - ${task.title}")
            val savedMedia = storageManager.saveAudioToPublicMusic(
                sourceFile = outputFile,
                displayName = "$baseFileName.$actualExt",
                mimeType = mimeType,
                title = task.title,
                artist = task.artist,
                album = "WaveDroid"
            )

            val existingOnline = trackDao.getBySourceId(task.sourceId)?.takeIf { it.toDomain().isOnline }
            val trackId = existingOnline?.id ?: storageManager.newTrackId()
            val localCoverUri = directAudioDownloader.downloadThumbnailToLocal(task.thumbnailUrl, trackId)

            val durationMs = if (savedMedia.durationMs > 0L) {
                savedMedia.durationMs
            } else {
                task.durationSeconds * 1000L
            }

            val trackEntity = TrackEntity(
                id = trackId,
                sourceId = task.sourceId,
                title = task.title,
                artist = task.artist,
                album = "WaveDroid",
                durationMs = durationMs,
                contentUri = savedMedia.contentUri,
                filePath = savedMedia.filePath,
                formatLabel = actualExt.uppercase(),
                bitrateKbps = task.bitrateKbps,
                fileSizeBytes = savedMedia.fileSizeBytes,
                thumbnailUri = localCoverUri ?: existingOnline?.thumbnailUri ?: task.thumbnailUrl,
                lyrics = existingOnline?.lyrics,
                isFavorite = existingOnline?.isFavorite ?: false,
                playCount = existingOnline?.playCount ?: 0,
                lastPlayedAt = existingOnline?.lastPlayedAt,
                addedAt = existingOnline?.addedAt ?: System.currentTimeMillis()
            )
            trackDao.upsert(trackEntity)

            task.targetPlaylistId?.let { playlistId ->
                playlistDao.addTrackToPlaylist(playlistId, trackId)
            }

            downloadTaskDao.markCompleted(task.id, trackId)
        } catch (e: Throwable) {
            if (cancelledTaskId == task.id) {
                downloadTaskDao.updateStatus(task.id, DownloadStatus.CANCELLED.name, "İptal edildi")
            } else {
                downloadTaskDao.updateStatus(
                    task.id,
                    DownloadStatus.FAILED.name,
                    e.message ?: "İndirme sırasında bir hata oluştu"
                )
            }
        } finally {
            activeTaskId = null
            tempDir.listFiles()?.filter { it.name.startsWith(task.id) }?.forEach { it.delete() }
        }
    }

    private fun startForegroundWithNotification(
        title: String,
        content: String,
        progress: Int,
        indeterminate: Boolean,
        activeTaskId: String?
    ) {
        val notification = buildNotification(title, content, progress, indeterminate, activeTaskId)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(
        title: String,
        content: String,
        progress: Int,
        indeterminate: Boolean,
        activeTaskId: String?
    ) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification(title, content, progress, indeterminate, activeTaskId))
    }

    private fun buildNotification(
        title: String,
        content: String,
        progress: Int,
        indeterminate: Boolean,
        activeTaskId: String?
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(content)
            .setContentIntent(openIntent)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setProgress(100, progress, indeterminate)

        if (!activeTaskId.isNullOrBlank()) {
            val cancelIntent = Intent(this, DownloadService::class.java).apply {
                action = ACTION_CANCEL_TASK
                putExtra(EXTRA_TASK_ID, activeTaskId)
            }
            val cancelPendingIntent = PendingIntent.getService(
                this,
                activeTaskId.hashCode(),
                cancelIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "İptal", cancelPendingIntent)
        }

        return builder.build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Müzik İndirmeleri",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "WaveDroid müzik indirme kuyruğu ilerleme bildirimleri"
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
