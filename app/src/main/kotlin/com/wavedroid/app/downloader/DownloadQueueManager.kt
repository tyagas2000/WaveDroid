package com.wavedroid.app.downloader

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.wavedroid.app.data.local.DownloadTaskDao
import com.wavedroid.app.data.local.DownloadTaskEntity
import com.wavedroid.app.data.repository.LibraryRepository
import com.wavedroid.app.domain.model.AudioFormat
import com.wavedroid.app.domain.model.AudioFormatOption
import com.wavedroid.app.domain.model.DownloadStatus
import com.wavedroid.app.domain.model.DownloadTask
import com.wavedroid.app.domain.model.RemoteSearchResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DownloadQueueManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val downloadTaskDao: DownloadTaskDao,
    private val libraryRepository: LibraryRepository
) {
    fun observeAllTasks(): Flow<List<DownloadTask>> =
        downloadTaskDao.observeAllTasks().map { list -> list.map { it.toDomain() } }

    fun observeActiveCount(): Flow<Int> =
        downloadTaskDao.observeActiveCount()

    suspend fun enqueueTrack(
        result: RemoteSearchResult,
        formatOption: AudioFormatOption,
        targetPlaylistId: String? = null
    ): String {
        val id = UUID.randomUUID().toString()
        val entity = DownloadTaskEntity(
            id = id,
            sourceId = result.id,
            url = result.url,
            title = result.title,
            artist = result.artist,
            thumbnailUrl = result.thumbnailUrl,
            durationSeconds = result.durationSeconds,
            formatName = formatOption.format.name,
            bitrateKbps = formatOption.bitrateKbps,
            formatSelector = formatOption.formatSelector,
            requiresTranscode = formatOption.requiresTranscode,
            expectedBytes = formatOption.estimatedBytes,
            statusName = DownloadStatus.QUEUED.name,
            targetPlaylistId = targetPlaylistId,
            createdAt = System.currentTimeMillis()
        )
        downloadTaskDao.upsert(entity)
        startQueueService()
        return id
    }

    suspend fun enqueuePlaylist(
        items: List<RemoteSearchResult>,
        format: AudioFormat,
        bitrateKbps: Int,
        createPlaylistName: String? = null
    ): Int {
        if (items.isEmpty()) return 0

        val targetPlaylistId = createPlaylistName
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.let { libraryRepository.createPlaylist(it, "YouTube çalma listesinden indirildi") }

        val baseTime = System.currentTimeMillis()
        items.forEachIndexed { index, item ->
            val options = YtDlpParser.defaultFallbackOptions(item.durationSeconds)
            val chosen = options.firstOrNull {
                it.format == format && (format != AudioFormat.MP3 || it.bitrateKbps == bitrateKbps)
            } ?: options.first()

            val entity = DownloadTaskEntity(
                id = UUID.randomUUID().toString(),
                sourceId = item.id,
                url = item.url,
                title = item.title,
                artist = item.artist,
                thumbnailUrl = item.thumbnailUrl,
                durationSeconds = item.durationSeconds,
                formatName = chosen.format.name,
                bitrateKbps = chosen.bitrateKbps,
                formatSelector = chosen.formatSelector,
                requiresTranscode = chosen.requiresTranscode,
                expectedBytes = chosen.estimatedBytes,
                statusName = DownloadStatus.QUEUED.name,
                targetPlaylistId = targetPlaylistId,
                createdAt = baseTime + index
            )
            downloadTaskDao.upsert(entity)
        }
        startQueueService()
        return items.size
    }

    fun cancelTask(taskId: String) {
        val intent = Intent(context, DownloadService::class.java).apply {
            action = DownloadService.ACTION_CANCEL_TASK
            putExtra(DownloadService.EXTRA_TASK_ID, taskId)
        }
        context.startService(intent)
    }

    suspend fun retryTask(taskId: String) {
        val existing = downloadTaskDao.getById(taskId) ?: return
        downloadTaskDao.upsert(
            existing.copy(
                statusName = DownloadStatus.QUEUED.name,
                progress = 0f,
                downloadedBytes = 0L,
                speedText = "",
                etaSeconds = 0L,
                errorMessage = null
            )
        )
        startQueueService()
    }

    suspend fun removeTask(taskId: String) {
        downloadTaskDao.deleteById(taskId)
    }

    suspend fun clearFinished() {
        downloadTaskDao.clearFinished()
    }

    private fun startQueueService() {
        val intent = Intent(context, DownloadService::class.java).apply {
            action = DownloadService.ACTION_START_QUEUE
        }
        ContextCompat.startForegroundService(context, intent)
    }
}
