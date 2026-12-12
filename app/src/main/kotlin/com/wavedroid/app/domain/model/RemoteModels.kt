package com.wavedroid.app.domain.model

/**
 * A remote search or playlist entry returned by yt-dlp.
 */
data class RemoteSearchResult(
    val id: String,
    val url: String,
    val title: String,
    val artist: String,
    val durationSeconds: Long = 0L,
    val thumbnailUrl: String? = null,
    val viewCount: Long? = null
)

/**
 * Parsed YouTube playlist info containing its title and entries.
 */
data class RemotePlaylistInfo(
    val title: String,
    val url: String,
    val items: List<RemoteSearchResult>
)

/**
 * Selectable audio format option shown before queueing a download.
 */
data class AudioFormatOption(
    val format: AudioFormat,
    val bitrateKbps: Int,
    val label: String,
    val subtitle: String,
    val estimatedBytes: Long,
    val formatSelector: String,
    val requiresTranscode: Boolean
)
