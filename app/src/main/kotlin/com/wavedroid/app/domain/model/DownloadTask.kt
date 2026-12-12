package com.wavedroid.app.domain.model

/**
 * Lifecycle states for a queued yt-dlp download item.
 */
enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    CONVERTING,
    SAVING,
    COMPLETED,
    FAILED,
    CANCELLED
}

/**
 * Domain representation of a download queue item.
 */
data class DownloadTask(
    val id: String,
    val sourceId: String,
    val url: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String? = null,
    val durationSeconds: Long = 0L,
    val format: AudioFormat = AudioFormat.M4A,
    val bitrateKbps: Int = 192,
    val formatSelector: String = "bestaudio[ext=m4a]/bestaudio",
    val requiresTranscode: Boolean = false,
    val expectedBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val progress: Float = 0f,
    val speedText: String = "",
    val etaSeconds: Long = 0L,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val errorMessage: String? = null,
    val targetPlaylistId: String? = null,
    val savedTrackId: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
