package com.wavedroid.app.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wavedroid.app.data.remote.LyricsFetcher
import com.wavedroid.app.data.repository.LibraryRepository
import com.wavedroid.app.domain.model.PlayerUiState
import com.wavedroid.app.domain.model.Playlist
import com.wavedroid.app.domain.model.PlaylistWithTracks
import com.wavedroid.app.domain.model.Track
import com.wavedroid.app.player.AudioTrimmer
import com.wavedroid.app.player.MissingWriteSettingsPermissionException
import com.wavedroid.app.player.PlayerManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class LibraryFilter(val label: String) {
    ALL("Tümü"),
    PLAYLISTS("Çalma Listeleri"),
    FAVORITES("Beğenilenler"),
    SONGS("Şarkılar"),
    ARTISTS("Sanatçılar");

    fun localizedLabel(isEnglish: Boolean): String = if (!isEnglish) label else when (this) {
        ALL -> "All"
        PLAYLISTS -> "Playlists"
        FAVORITES -> "Favorites"
        SONGS -> "Songs"
        ARTISTS -> "Artists"
    }
}

enum class LibrarySort(val label: String) {
    RECENT("Yeni Eklenen"),
    TITLE_ASC("A-Z"),
    MOST_PLAYED("En Çok Dinlenen");

    fun localizedLabel(isEnglish: Boolean): String = if (!isEnglish) label else when (this) {
        RECENT -> "Recently Added"
        TITLE_ASC -> "A-Z"
        MOST_PLAYED -> "Most Played"
    }
}

data class LibraryUiState(
    val filter: LibraryFilter = LibraryFilter.ALL,
    val sort: LibrarySort = LibrarySort.RECENT,
    val searchQuery: String = "",
    val tracks: List<Track> = emptyList(),
    val favoriteTracks: List<Track> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val currentPlayingTrackId: String? = null
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val playerManager: PlayerManager,
    private val audioTrimmer: AudioTrimmer,
    private val lyricsFetcher: LyricsFetcher
) : ViewModel() {

    private val filterFlow = MutableStateFlow(LibraryFilter.ALL)
    private val sortFlow = MutableStateFlow(LibrarySort.RECENT)
    private val queryFlow = MutableStateFlow("")

    private val _isTrimBusy = MutableStateFlow(false)
    val isTrimBusy: StateFlow<Boolean> = _isTrimBusy.asStateFlow()

    private val _isFetchingLyrics = MutableStateFlow(false)
    val isFetchingLyrics: StateFlow<Boolean> = _isFetchingLyrics.asStateFlow()

    val uiState: StateFlow<LibraryUiState> = combine(
        filterFlow,
        sortFlow,
        queryFlow,
        libraryRepository.observeAllTracks(),
        libraryRepository.observeFavorites(),
        libraryRepository.observePlaylists(),
        playerManager.uiState
    ) { values ->
        val filter = values[0] as LibraryFilter
        val sort = values[1] as LibrarySort
        val query = values[2] as String
        @Suppress("UNCHECKED_CAST")
        val allTracks = values[3] as List<Track>
        @Suppress("UNCHECKED_CAST")
        val favs = values[4] as List<Track>
        @Suppress("UNCHECKED_CAST")
        val playlists = values[5] as List<Playlist>
        val playerState = values[6] as PlayerUiState

        val q = query.trim().lowercase()
        val filteredTracks = allTracks.filter {
            q.isBlank() ||
                it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q)
        }.let { list ->
            when (sort) {
                LibrarySort.RECENT -> list.sortedByDescending { it.addedAt }
                LibrarySort.TITLE_ASC -> list.sortedBy { it.title.lowercase() }
                LibrarySort.MOST_PLAYED -> list.sortedByDescending { it.playCount }
            }
        }

        val filteredFavs = favs.filter {
            q.isBlank() || it.title.lowercase().contains(q) || it.artist.lowercase().contains(q)
        }

        val filteredPlaylists = playlists.filter {
            q.isBlank() || it.name.lowercase().contains(q)
        }

        LibraryUiState(
            filter = filter,
            sort = sort,
            searchQuery = query,
            tracks = filteredTracks,
            favoriteTracks = filteredFavs,
            playlists = filteredPlaylists,
            currentPlayingTrackId = playerState.currentTrack?.id
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LibraryUiState())

    fun setFilter(filter: LibraryFilter) {
        filterFlow.value = filter
    }

    fun setSort(sort: LibrarySort) {
        sortFlow.value = sort
    }

    fun setSearchQuery(query: String) {
        queryFlow.value = query
    }

    fun playTracks(tracks: List<Track>, index: Int, label: String) {
        playerManager.playTracks(tracks, index, label)
    }

    fun playNext(track: Track) = playerManager.addToQueueNext(track)

    fun addToQueue(track: Track) = playerManager.addToQueueEnd(track)

    fun addTracksToQueue(tracks: List<Track>) {
        tracks.forEach { playerManager.addToQueueEnd(it) }
    }

    fun startLocalRadio(track: Track) = playerManager.startLocalRadio(track)

    fun toggleFavorite(track: Track) {
        viewModelScope.launch {
            val newFavorite = libraryRepository.toggleFavoriteTrack(track)
            playerManager.syncFavoriteState(track.id, newFavorite)
        }
    }

    fun updateMetadata(trackId: String, title: String, artist: String, album: String) {
        viewModelScope.launch {
            libraryRepository.updateTrackMetadata(trackId, title, artist, album)
            playerManager.syncMetadata(trackId, title, artist, album)
        }
    }

    fun updateTrackCover(trackId: String, imageUri: Uri, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val saved = libraryRepository.updateTrackThumbnail(trackId, imageUri)
            if (saved != null) {
                playerManager.syncThumbnail(trackId, saved)
                onResult(true)
            } else {
                onResult(false)
            }
        }
    }

    fun updatePlaylistCover(playlistId: String, imageUri: Uri, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val saved = libraryRepository.updatePlaylistCover(playlistId, imageUri)
            onResult(saved != null)
        }
    }

    fun updateLyrics(trackId: String, lyrics: String) {
        viewModelScope.launch {
            libraryRepository.updateLyrics(trackId, lyrics)
            playerManager.syncLyrics(trackId, lyrics.takeIf { it.isNotBlank() })
        }
    }

    fun fetchLyricsForTrack(track: Track, onFeedback: (String) -> Unit) {
        if (_isFetchingLyrics.value) return
        _isFetchingLyrics.value = true
        viewModelScope.launch {
            lyricsFetcher.fetchLyrics(track.title, track.artist)
                .onSuccess { text ->
                    libraryRepository.updateLyrics(track.id, text)
                    playerManager.syncLyrics(track.id, text)
                    onFeedback("Şarkı sözleri bulundu")
                }
                .onFailure { err ->
                    onFeedback(err.message ?: "Şarkı sözü bulunamadı")
                }
            _isFetchingLyrics.value = false
        }
    }

    fun saveTrimmedClip(track: Track, startMs: Long, endMs: Long, onResult: (String) -> Unit) {
        if (_isTrimBusy.value) return
        _isTrimBusy.value = true
        viewModelScope.launch {
            audioTrimmer.saveTrimmedClipToLibrary(track, startMs, endMs)
                .onSuccess { newTrack ->
                    onResult("Klip kütüphaneye kaydedildi: ${newTrack.title}")
                }
                .onFailure { err ->
                    onResult(err.message ?: "Ses kırpma başarısız")
                }
            _isTrimBusy.value = false
        }
    }

    fun setAsRingtone(
        track: Track,
        startMs: Long,
        endMs: Long,
        onNeedPermission: () -> Unit,
        onResult: (String) -> Unit
    ) {
        if (_isTrimBusy.value) return
        _isTrimBusy.value = true
        viewModelScope.launch {
            audioTrimmer.setAsRingtone(track, startMs, endMs)
                .onSuccess { msg -> onResult(msg) }
                .onFailure { err ->
                    if (err is MissingWriteSettingsPermissionException) {
                        onNeedPermission()
                    } else {
                        onResult(err.message ?: "Zil sesi ayarlanamadı")
                    }
                }
            _isTrimBusy.value = false
        }
    }

    fun deleteTrack(track: Track) {
        viewModelScope.launch {
            libraryRepository.deleteTrack(track, deleteFile = true)
        }
    }

    fun deleteTracks(tracks: List<Track>) {
        viewModelScope.launch {
            libraryRepository.deleteTracks(tracks, deleteFiles = true)
        }
    }

    fun createPlaylist(name: String, description: String) {
        viewModelScope.launch {
            libraryRepository.createPlaylist(name, description)
        }
    }

    fun addTrackToPlaylist(playlistId: String, trackId: String) {
        viewModelScope.launch {
            libraryRepository.addTrackToPlaylist(playlistId, trackId)
        }
    }

    fun addTracksToPlaylist(playlistId: String, trackIds: List<String>) {
        viewModelScope.launch {
            libraryRepository.addTracksToPlaylist(playlistId, trackIds)
        }
    }

    fun createPlaylistAndAddTrack(name: String, description: String, trackId: String) {
        viewModelScope.launch {
            val id = libraryRepository.createPlaylist(name, description)
            libraryRepository.addTrackToPlaylist(id, trackId)
        }
    }

    fun createPlaylistAndAddTracks(name: String, description: String, trackIds: List<String>) {
        viewModelScope.launch {
            val id = libraryRepository.createPlaylist(name, description)
            libraryRepository.addTracksToPlaylist(id, trackIds)
        }
    }

    fun observePlaylistDetail(playlistId: String): Flow<PlaylistWithTracks?> =
        libraryRepository.observePlaylistWithTracks(playlistId)

    fun renamePlaylist(playlistId: String, name: String, description: String) {
        viewModelScope.launch {
            libraryRepository.renamePlaylist(playlistId, name, description)
        }
    }

    fun deletePlaylist(playlistId: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            libraryRepository.deletePlaylist(playlistId)
            onDeleted()
        }
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        viewModelScope.launch {
            libraryRepository.removeTrackFromPlaylist(playlistId, trackId)
        }
    }

    fun moveTrackInPlaylist(playlistId: String, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            libraryRepository.moveTrackInPlaylist(playlistId, fromIndex, toIndex)
        }
    }

    fun exportPlaylistM3u(playlistId: String, onResult: (Result<String>) -> Unit) {
        viewModelScope.launch {
            onResult(libraryRepository.exportPlaylistM3u(playlistId))
        }
    }
}
