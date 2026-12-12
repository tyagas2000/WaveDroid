package com.wavedroid.app.ui.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wavedroid.app.data.repository.LibraryRepository
import com.wavedroid.app.domain.model.DownloadTask
import com.wavedroid.app.downloader.DownloadQueueManager
import com.wavedroid.app.player.PlayerManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    private val downloadQueueManager: DownloadQueueManager,
    private val libraryRepository: LibraryRepository,
    private val playerManager: PlayerManager
) : ViewModel() {

    val tasks: StateFlow<List<DownloadTask>> = downloadQueueManager.observeAllTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun cancelTask(taskId: String) = downloadQueueManager.cancelTask(taskId)

    fun retryTask(taskId: String) {
        viewModelScope.launch {
            downloadQueueManager.retryTask(taskId)
        }
    }

    fun removeTask(taskId: String) {
        viewModelScope.launch {
            downloadQueueManager.removeTask(taskId)
        }
    }

    fun clearFinished() {
        viewModelScope.launch {
            downloadQueueManager.clearFinished()
        }
    }

    fun playCompletedTask(task: DownloadTask) {
        val trackId = task.savedTrackId ?: return
        viewModelScope.launch {
            val track = libraryRepository.getTrackById(trackId) ?: return@launch
            playerManager.playTracks(listOf(track), 0, "İndirilenler")
        }
    }
}
