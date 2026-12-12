package com.wavedroid.app.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wavedroid.app.data.local.UserPreferencesRepository
import com.wavedroid.app.data.remote.LyricsFetcher
import com.wavedroid.app.data.repository.LibraryRepository
import com.wavedroid.app.domain.model.EqualizerState
import com.wavedroid.app.domain.model.PlayerUiState
import com.wavedroid.app.domain.model.Playlist
import com.wavedroid.app.domain.model.RemoteSearchResult
import com.wavedroid.app.domain.model.Track
import com.wavedroid.app.player.EqualizerController
import com.wavedroid.app.player.PlayerManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val playerManager: PlayerManager,
    private val equalizerController: EqualizerController,
    private val libraryRepository: LibraryRepository,
    private val lyricsFetcher: LyricsFetcher,
    preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    val playerState: StateFlow<PlayerUiState> = playerManager.uiState

    val adaptivePlayerColors: StateFlow<Boolean> = preferencesRepository.preferencesFlow
        .map { it.adaptivePlayerColors }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val equalizerState: StateFlow<EqualizerState> = equalizerController.state

    val playlists: StateFlow<List<Playlist>> = libraryRepository.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isFetchingLyrics = MutableStateFlow(false)
    val isFetchingLyrics: StateFlow<Boolean> = _isFetchingLyrics.asStateFlow()

    fun togglePlayPause() = playerManager.togglePlayPause()

    fun pausePlayback() = playerManager.pausePlayback()

    fun skipToNext() = playerManager.skipToNext()

    fun skipToPrevious() = playerManager.skipToPrevious()

    fun seekTo(positionMs: Long) = playerManager.seekTo(positionMs)

    fun toggleShuffle() = playerManager.toggleShuffle()

    fun cycleRepeatMode() = playerManager.cycleRepeatMode()

    fun playAtQueueIndex(index: Int) = playerManager.playAtQueueIndex(index)

    fun moveQueueItem(fromIndex: Int, toIndex: Int) = playerManager.moveQueueItem(fromIndex, toIndex)

    fun removeFromQueue(index: Int) = playerManager.removeFromQueue(index)

    fun setAutoQueueEnabled(enabled: Boolean) = playerManager.setAutoQueueEnabled(enabled)

    fun setPlaybackSpeed(speed: Float) = playerManager.setPlaybackSpeed(speed)

    fun startSleepTimer(minutes: Int) = playerManager.startSleepTimer(minutes)

    fun startSleepTimerEndOfTrack() = playerManager.startSleepTimerEndOfTrack()

    fun cancelSleepTimer() = playerManager.cancelSleepTimer()

    fun setEqualizerEnabled(enabled: Boolean) = equalizerController.setEnabled(enabled)

    fun selectEqualizerPreset(index: Int) = equalizerController.selectPreset(index)

    fun setEqualizerBand(bandIndex: Int, levelMb: Int) = equalizerController.setBandLevel(bandIndex, levelMb)

    fun setBassBoostEnabled(enabled: Boolean) = equalizerController.setBassBoostEnabled(enabled)

    fun setBassBoostStrength(strength: Int) = equalizerController.setBassBoostStrength(strength)

    fun setVirtualizerEnabled(enabled: Boolean) = equalizerController.setVirtualizerEnabled(enabled)

    fun setVirtualizerStrength(strength: Int) = equalizerController.setVirtualizerStrength(strength)

    fun setLoudnessEnabled(enabled: Boolean) = equalizerController.setLoudnessEnabled(enabled)

    fun setLoudnessGain(gainMb: Int) = equalizerController.setLoudnessGain(gainMb)

    fun toggleFavoriteCurrent() {
        val current = playerState.value.currentTrack ?: return
        viewModelScope.launch {
            val newFavorite = libraryRepository.toggleFavoriteTrack(current)
            playerManager.syncFavoriteState(current.id, newFavorite)
        }
    }

    fun addCurrentTrackToPlaylist(playlistId: String) {
        val current = playerState.value.currentTrack ?: return
        viewModelScope.launch {
            libraryRepository.addTrackOrOnlineToPlaylist(playlistId, current)
        }
    }

    fun createPlaylistAndAddCurrent(name: String, description: String) {
        val current = playerState.value.currentTrack ?: return
        viewModelScope.launch {
            libraryRepository.createPlaylistWithTracks(name, description, listOf(current))
        }
    }

    fun saveLyrics(trackId: String, lyrics: String) {
        val target = playerState.value.currentTrack?.takeIf { it.id == trackId }
            ?: playerState.value.queue.firstOrNull { it.id == trackId }
        viewModelScope.launch {
            if (target != null) {
                libraryRepository.saveLyricsForTrack(target, lyrics)
            } else {
                libraryRepository.updateLyrics(trackId, lyrics)
            }
            playerManager.syncLyrics(trackId, lyrics.takeIf { it.isNotBlank() })
        }
    }

    fun fetchLyricsForTrack(track: Track, onFeedback: (String) -> Unit) {
        if (_isFetchingLyrics.value) return
        _isFetchingLyrics.value = true
        viewModelScope.launch {
            lyricsFetcher.fetchLyrics(track.title, track.artist)
                .onSuccess { text ->
                    libraryRepository.saveLyricsForTrack(track, text)
                    playerManager.syncLyrics(track.id, text)
                    onFeedback("Şarkı sözleri bulundu ve kaydedildi")
                }
                .onFailure { err ->
                    onFeedback(err.message ?: "Şarkı sözü bulunamadı")
                }
            _isFetchingLyrics.value = false
        }
    }

    fun startRadioForCurrent() {
        val current = playerState.value.currentTrack ?: return
        playerManager.startLocalRadio(current)
    }

    fun playPreview(result: RemoteSearchResult) = playerManager.playPreview(result)

    fun playTracks(tracks: List<Track>, startIndex: Int, label: String) =
        playerManager.playTracks(tracks, startIndex, label)

    fun clearError() = playerManager.clearError()
}
