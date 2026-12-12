package com.wavedroid.app.domain.model

/**
 * Represents a local or online audio track playable by Media3.
 */
data class Track(
    val id: String,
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
    val isOnline: Boolean
        get() = contentUri.startsWith("http://", ignoreCase = true) ||
            contentUri.startsWith("https://", ignoreCase = true)
}

fun RemoteSearchResult.toOnlineTrack(): Track {
    val safeUrl = url.ifBlank { "https://www.youtube.com/watch?v=$id" }
    return Track(
        id = "online_$id",
        sourceId = id,
        title = title,
        artist = artist,
        album = "Online",
        durationMs = durationSeconds * 1000L,
        contentUri = safeUrl,
        formatLabel = "ONLİNE",
        thumbnailUri = thumbnailUrl
    )
}

fun Track.toRemoteSearchResult(): RemoteSearchResult? {
    if (!isOnline) return null
    val resolvedId = sourceId?.takeIf { it.isNotBlank() } ?: id.removePrefix("online_")
    return RemoteSearchResult(
        id = resolvedId,
        url = contentUri,
        title = title,
        artist = artist,
        durationSeconds = (durationMs / 1000L).coerceAtLeast(0L),
        thumbnailUrl = thumbnailUri
    )
}
