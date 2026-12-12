package com.wavedroid.app.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wavedroid.app.data.repository.LibraryRepository
import com.wavedroid.app.domain.model.Track
import com.wavedroid.app.domain.stats.ListeningStats
import com.wavedroid.app.domain.stats.StatsCalculator
import com.wavedroid.app.player.PlayerManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class StatsViewModel @Inject constructor(
    libraryRepository: LibraryRepository,
    private val playerManager: PlayerManager
) : ViewModel() {

    val stats: StateFlow<ListeningStats> = combine(
        libraryRepository.observeAllTracks(),
        libraryRepository.observePlayEvents()
    ) { tracks, events ->
        StatsCalculator.compute(tracks, events)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        StatsCalculator.compute(emptyList(), emptyList())
    )

    fun playTopTrack(tracks: List<Track>, index: Int) {
        playerManager.playTracks(tracks, index, "En Çok Dinlenenler")
    }
}
