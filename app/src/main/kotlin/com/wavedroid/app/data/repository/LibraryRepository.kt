package com.wavedroid.app.data.repository

import android.net.Uri
import com.wavedroid.app.data.local.PlayEventDao
import com.wavedroid.app.data.local.PlayEventEntity
import com.wavedroid.app.data.local.PlaylistDao
import com.wavedroid.app.data.local.PlaylistEntity
import com.wavedroid.app.data.local.SearchHistoryDao
import com.wavedroid.app.data.local.SearchHistoryEntity
import com.wavedroid.app.data.local.TrackDao
import com.wavedroid.app.data.local.TrackEntity
import com.wavedroid.app.data.local.toEntity
import com.wavedroid.app.data.mediastore.AudioFolderInfo
import com.wavedroid.app.data.mediastore.MusicStorageManager
import com.wavedroid.app.domain.model.Playlist
import com.wavedroid.app.domain.model.PlaylistWithTracks
import com.wavedroid.app.domain.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LibraryRepository @Inject constructor(
    private val trackDao: TrackDao,
    private val playlistDao: PlaylistDao,
    private val searchHistoryDao: SearchHistoryDao,
    private val playEventDao: PlayEventDao,
    private val storageManager: MusicStorageManager
) {
    fun observeAllTracks(): Flow<List<Track>> =
        trackDao.observeAllTracks().map { list -> list.map { it.toDomain() } }

    fun observeFavorites(): Flow<List<Track>> =
        trackDao.observeFavorites().map { list -> list.map { it.toDomain() } }

    fun observeRecentlyPlayed(): Flow<List<Track>> =
        trackDao.observeRecentlyPlayed().map { list -> list.map { it.toDomain() } }

    fun observeMostPlayed(): Flow<List<Track>> =
        trackDao.observeMostPlayed().map { list -> list.map { it.toDomain() } }

    fun observeRecentlyAdded(): Flow<List<Track>> =
        trackDao.observeRecentlyAdded().map { list -> list.map { it.toDomain() } }

    fun searchLocalTracks(query: String): Flow<List<Track>> =
        trackDao.searchTracks(query).map { list -> list.map { it.toDomain() } }

    fun observeTrackById(trackId: String): Flow<Track?> =
        trackDao.observeById(trackId).map { it?.toDomain() }

    suspend fun getTrackById(trackId: String): Track? = trackDao.getById(trackId)?.toDomain()

    suspend fun getTrackBySourceId(sourceId: String): Track? =
        trackDao.getBySourceId(sourceId)?.toDomain()

    suspend fun ensureTrackSaved(track: Track): Track {
        val existing = trackDao.getById(track.id)
            ?: track.sourceId?.takeIf { it.isNotBlank() }?.let { trackDao.getBySourceId(it) }
            ?: trackDao.getByContentUri(track.contentUri)
        if (existing != null) {
            return existing.toDomain()
        }
        val entity = track.toEntity()
        trackDao.upsert(entity)
        return entity.toDomain()
    }

    suspend fun toggleFavorite(trackId: String) {
        val current = trackDao.getById(trackId) ?: return
        trackDao.updateFavorite(trackId, !current.isFavorite)
    }

    suspend fun toggleFavoriteTrack(track: Track): Boolean {
        val saved = ensureTrackSaved(track)
        val newFavorite = !saved.isFavorite
        trackDao.updateFavorite(saved.id, newFavorite)
        return newFavorite
    }

    suspend fun addTrackOrOnlineToPlaylist(playlistId: String, track: Track): Track {
        val saved = ensureTrackSaved(track)
        playlistDao.addTrackToPlaylist(playlistId, saved.id)
        return saved
    }

    suspend fun createPlaylistWithTracks(name: String, description: String, tracks: List<Track>): String {
        val playlistId = createPlaylist(name, description)
        tracks.forEach { addTrackOrOnlineToPlaylist(playlistId, it) }
        return playlistId
    }

    suspend fun saveLyricsForTrack(track: Track, lyrics: String?): Track {
        val saved = ensureTrackSaved(track)
        trackDao.updateLyrics(saved.id, lyrics?.takeIf { it.isNotBlank() })
        return saved.copy(lyrics = lyrics?.takeIf { it.isNotBlank() })
    }

    suspend fun recordPlay(trackId: String) {
        val now = System.currentTimeMillis()
        trackDao.recordPlay(trackId, now)
        trackDao.getById(trackId)?.let { track ->
            playEventDao.insert(
                PlayEventEntity(
                    trackId = track.id,
                    artist = track.artist,
                    durationMs = track.durationMs,
                    timestamp = now
                )
            )
        }
    }

    suspend fun recordTrackPlay(track: Track) {
        val existing = trackDao.getById(track.id)
            ?: track.sourceId?.takeIf { it.isNotBlank() }?.let { trackDao.getBySourceId(it) }
        val now = System.currentTimeMillis()
        if (existing != null) {
            trackDao.recordPlay(existing.id, now)
            playEventDao.insert(
                PlayEventEntity(
                    trackId = existing.id,
                    artist = existing.artist,
                    durationMs = existing.durationMs,
                    timestamp = now
                )
            )
        } else {
            playEventDao.insert(
                PlayEventEntity(
                    trackId = track.id,
                    artist = track.artist,
                    durationMs = track.durationMs,
                    timestamp = now
                )
            )
        }
    }

    fun observePlayEvents(): Flow<List<PlayEventEntity>> = playEventDao.observeAllEvents()

    suspend fun getAllTracksOnce(): List<Track> = trackDao.getAllOnce().map { it.toDomain() }

    suspend fun upsertTrack(track: TrackEntity) {
        trackDao.upsert(track)
    }

    suspend fun updateLyrics(trackId: String, lyrics: String?) {
        trackDao.updateLyrics(trackId, lyrics?.takeIf { it.isNotBlank() })
    }

    suspend fun updateTrackMetadata(trackId: String, title: String, artist: String, album: String) {
        trackDao.updateMetadata(trackId, title.trim(), artist.trim(), album.trim())
    }

    suspend fun updateTrackThumbnail(trackId: String, sourceImageUri: Uri): String? {
        val saved = storageManager.saveCustomCoverImage(sourceImageUri, "track_$trackId") ?: return null
        trackDao.updateThumbnail(trackId, saved)
        return saved
    }

    suspend fun deleteTrack(track: Track, deleteFile: Boolean = true) {
        if (deleteFile && !track.isOnline) {
            storageManager.deleteMediaFile(track.contentUri)
        }
        trackDao.deleteById(track.id)
    }

    suspend fun deleteTracks(tracks: List<Track>, deleteFiles: Boolean = true) {
        tracks.forEach { deleteTrack(it, deleteFiles) }
    }

    suspend fun listDeviceAudioFolders(): List<AudioFolderInfo> =
        storageManager.listDeviceAudioFolders()

    suspend fun scanAndImportDeviceAudio(excludedFolders: Set<String> = emptySet()): Int {
        val deviceTracks = storageManager.scanDeviceAudioFiles(excludedFolders)
        val existingUris = trackDao.getAllOnce().map { it.contentUri }.toHashSet()
        val newOnes = deviceTracks.filter { it.contentUri !in existingUris }
        if (newOnes.isNotEmpty()) {
            trackDao.insertAllIgnore(newOnes)
        }
        return newOnes.size
    }

    fun observePlaylists(): Flow<List<Playlist>> =
        playlistDao.observePlaylistSummaries().map { rows ->
            rows.map { row ->
                val thumbs = playlistDao.getPreviewThumbnails(row.id)
                Playlist(
                    id = row.id,
                    name = row.name,
                    description = row.description,
                    coverUri = row.coverUri ?: thumbs.firstOrNull(),
                    trackCount = row.trackCount,
                    previewThumbnails = thumbs,
                    createdAt = row.createdAt,
                    updatedAt = row.updatedAt
                )
            }
        }

    fun observePlaylistWithTracks(playlistId: String): Flow<PlaylistWithTracks?> =
        combine(
            playlistDao.observePlaylist(playlistId),
            playlistDao.observeTracksForPlaylist(playlistId)
        ) { entity, tracks ->
            entity?.let {
                val domainTracks = tracks.map { t -> t.toDomain() }
                PlaylistWithTracks(
                    playlist = Playlist(
                        id = it.id,
                        name = it.name,
                        description = it.description,
                        coverUri = it.coverUri ?: domainTracks.firstOrNull { tr -> tr.thumbnailUri != null }?.thumbnailUri,
                        trackCount = domainTracks.size,
                        previewThumbnails = domainTracks.mapNotNull { tr -> tr.thumbnailUri }.take(4),
                        createdAt = it.createdAt,
                        updatedAt = it.updatedAt
                    ),
                    tracks = domainTracks
                )
            }
        }

    suspend fun createPlaylist(name: String, description: String = ""): String {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        playlistDao.upsertPlaylist(
            PlaylistEntity(
                id = id,
                name = name.trim(),
                description = description.trim(),
                createdAt = now,
                updatedAt = now
            )
        )
        return id
    }

    suspend fun renamePlaylist(playlistId: String, name: String, description: String = "") {
        playlistDao.renamePlaylist(playlistId, name.trim(), description.trim())
    }

    suspend fun deletePlaylist(playlistId: String) {
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun addTrackToPlaylist(playlistId: String, trackId: String) {
        playlistDao.addTrackToPlaylist(playlistId, trackId)
    }

    suspend fun addTracksToPlaylist(playlistId: String, trackIds: List<String>) {
        trackIds.forEach { playlistDao.addTrackToPlaylist(playlistId, it) }
    }

    suspend fun updatePlaylistCover(playlistId: String, sourceImageUri: Uri): String? {
        val saved = storageManager.saveCustomCoverImage(sourceImageUri, "playlist_$playlistId") ?: return null
        playlistDao.updateCover(playlistId, saved)
        return saved
    }

    suspend fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        playlistDao.removeTrackFromPlaylist(playlistId, trackId)
    }

    suspend fun moveTrackInPlaylist(playlistId: String, fromIndex: Int, toIndex: Int) {
        val current = playlistDao.getTracksForPlaylistOnce(playlistId).map { it.id }.toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices) return
        val item = current.removeAt(fromIndex)
        current.add(toIndex, item)
        playlistDao.reorderTracks(playlistId, current)
    }

    suspend fun exportPlaylistM3u(playlistId: String): Result<String> {
        val entity = playlistDao.getPlaylistOnce(playlistId)
            ?: return Result.failure(IllegalArgumentException("Çalma listesi bulunamadı"))
        val tracks = playlistDao.getTracksForPlaylistOnce(playlistId).map { it.toDomain() }
        return storageManager.exportPlaylistToM3u(
            PlaylistWithTracks(
                playlist = Playlist(id = entity.id, name = entity.name, description = entity.description),
                tracks = tracks
            )
        )
    }

    suspend fun exportAllPlaylistsBackup(): Result<String> {
        val entities = playlistDao.getAllPlaylistsOnce()
        val full = entities.map { entity ->
            val tracks = playlistDao.getTracksForPlaylistOnce(entity.id).map { it.toDomain() }
            PlaylistWithTracks(
                playlist = Playlist(id = entity.id, name = entity.name, description = entity.description),
                tracks = tracks
            )
        }
        return storageManager.exportBackupJson(full)
    }

    fun observeSearchHistory(): Flow<List<String>> =
        searchHistoryDao.observeRecentSearches().map { list -> list.map { it.query } }

    suspend fun saveSearchQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.isNotBlank()) {
            searchHistoryDao.upsert(SearchHistoryEntity(query = trimmed))
        }
    }

    suspend fun removeSearchQuery(query: String) {
        searchHistoryDao.delete(query)
    }

    suspend fun clearSearchHistory() {
        searchHistoryDao.clearAll()
    }
}
