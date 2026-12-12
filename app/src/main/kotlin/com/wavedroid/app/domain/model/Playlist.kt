package com.wavedroid.app.domain.model

/**
 * User-created local playlist summary.
 */
data class Playlist(
    val id: String,
    val name: String,
    val description: String = "",
    val coverUri: String? = null,
    val trackCount: Int = 0,
    val previewThumbnails: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Playlist coupled with its ordered track list.
 */
data class PlaylistWithTracks(
    val playlist: Playlist,
    val tracks: List<Track>
)
