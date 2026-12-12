package com.wavedroid.app.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.wavedroid.app.domain.model.AudioFormat
import com.wavedroid.app.domain.model.DownloadStatus
import com.wavedroid.app.domain.model.DownloadTask
import com.wavedroid.app.domain.model.Track

@Entity(
    tableName = "tracks",
    indices = [
        Index(value = ["sourceId"]),
        Index(value = ["contentUri"], unique = true)
    ]
)
data class TrackEntity(
    @PrimaryKey val id: String,
    val sourceId: String? = null,
    val title: String,
    val artist: String,
    val album: String = "WaveDroid",
    val durationMs: Long = 0L,
    val contentUri: String,
    val filePath: String = "",
    val formatLabel: String = "M4A",
    val bitrateKbps: Int = 0,
    val fileSizeBytes: Long = 0L,
    val thumbnailUri: String? = null,
    val lyrics: String? = null,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedAt: Long? = null,
    val addedAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): Track = Track(
        id = id,
        sourceId = sourceId,
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        contentUri = contentUri,
        filePath = filePath,
        formatLabel = formatLabel,
        bitrateKbps = bitrateKbps,
        fileSizeBytes = fileSizeBytes,
        thumbnailUri = thumbnailUri,
        lyrics = lyrics,
        isFavorite = isFavorite,
        playCount = playCount,
        lastPlayedAt = lastPlayedAt,
        addedAt = addedAt
    )
}

fun Track.toEntity(): TrackEntity = TrackEntity(
    id = id,
    sourceId = sourceId,
    title = title,
    artist = artist,
    album = album,
    durationMs = durationMs,
    contentUri = contentUri,
    filePath = filePath,
    formatLabel = formatLabel,
    bitrateKbps = bitrateKbps,
    fileSizeBytes = fileSizeBytes,
    thumbnailUri = thumbnailUri,
    lyrics = lyrics,
    isFavorite = isFavorite,
    playCount = playCount,
    lastPlayedAt = lastPlayedAt,
    addedAt = addedAt
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val coverUri: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_track_cross_ref",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["playlistId"]),
        Index(value = ["trackId"])
    ]
)
data class PlaylistTrackCrossRef(
    val playlistId: String,
    val trackId: String,
    val position: Int,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "download_tasks",
    indices = [Index(value = ["statusName"]), Index(value = ["createdAt"])]
)
data class DownloadTaskEntity(
    @PrimaryKey val id: String,
    val sourceId: String,
    val url: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String? = null,
    val durationSeconds: Long = 0L,
    val formatName: String = AudioFormat.M4A.name,
    val bitrateKbps: Int = 192,
    val formatSelector: String = "bestaudio[ext=m4a]/bestaudio",
    val requiresTranscode: Boolean = false,
    val expectedBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val progress: Float = 0f,
    val speedText: String = "",
    val etaSeconds: Long = 0L,
    val statusName: String = DownloadStatus.QUEUED.name,
    val errorMessage: String? = null,
    val targetPlaylistId: String? = null,
    val savedTrackId: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): DownloadTask = DownloadTask(
        id = id,
        sourceId = sourceId,
        url = url,
        title = title,
        artist = artist,
        thumbnailUrl = thumbnailUrl,
        durationSeconds = durationSeconds,
        format = AudioFormat.fromString(formatName),
        bitrateKbps = bitrateKbps,
        formatSelector = formatSelector,
        requiresTranscode = requiresTranscode,
        expectedBytes = expectedBytes,
        downloadedBytes = downloadedBytes,
        progress = progress,
        speedText = speedText,
        etaSeconds = etaSeconds,
        status = runCatching { DownloadStatus.valueOf(statusName) }.getOrDefault(DownloadStatus.QUEUED),
        errorMessage = errorMessage,
        targetPlaylistId = targetPlaylistId,
        savedTrackId = savedTrackId,
        createdAt = createdAt
    )
}

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "play_events",
    indices = [Index(value = ["timestamp"]), Index(value = ["trackId"])]
)
data class PlayEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val trackId: String,
    val artist: String,
    val durationMs: Long,
    val timestamp: Long = System.currentTimeMillis()
)
