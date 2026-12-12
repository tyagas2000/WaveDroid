package com.wavedroid.app.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wavedroid.app.data.local.UserPreferences
import com.wavedroid.app.data.local.UserPreferencesRepository
import com.wavedroid.app.data.repository.LibraryRepository
import com.wavedroid.app.domain.model.AudioFormat
import com.wavedroid.app.domain.model.AudioFormatOption
import com.wavedroid.app.domain.model.Playlist
import com.wavedroid.app.domain.model.RemotePlaylistInfo
import com.wavedroid.app.domain.model.RemoteSearchResult
import com.wavedroid.app.domain.model.toOnlineTrack
import com.wavedroid.app.downloader.DownloadQueueManager
import com.wavedroid.app.downloader.NewPipeYouTubeEngine
import com.wavedroid.app.downloader.SearchContentFilter
import com.wavedroid.app.downloader.SearchDurationFilter
import com.wavedroid.app.downloader.SearchFilterEngine
import com.wavedroid.app.downloader.SearchSortOrder
import com.wavedroid.app.downloader.YtDlpParser
import com.wavedroid.app.player.PlayerManager
import com.wavedroid.app.recognizer.RecognitionUiState
import com.wavedroid.app.recognizer.SongRecognitionManager
import com.wavedroid.app.ui.i18n.AppLocalization
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val rawResults: List<RemoteSearchResult> = emptyList(),
    val results: List<RemoteSearchResult> = emptyList(),
    val contentFilter: SearchContentFilter = SearchContentFilter.ALL,
    val durationFilter: SearchDurationFilter = SearchDurationFilter.ANY,
    val sortOrder: SearchSortOrder = SearchSortOrder.RELEVANCE,
    val errorMessage: String? = null,
    val selectedTrackForFormat: RemoteSearchResult? = null,
    val isLoadingFormats: Boolean = false,
    val formatOptions: List<AudioFormatOption> = emptyList(),
    val playlistImportInfo: RemotePlaylistInfo? = null,
    val statusFeedback: String? = null
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val newPipeEngine: NewPipeYouTubeEngine,
    private val downloadQueueManager: DownloadQueueManager,
    private val libraryRepository: LibraryRepository,
    private val playerManager: PlayerManager,
    private val recognitionManager: SongRecognitionManager,
    preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    val recognitionState: StateFlow<RecognitionUiState> = recognitionManager.uiState

    val recentSearches: StateFlow<List<String>> = libraryRepository.observeSearchHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<Playlist>> = libraryRepository.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeDownloadsCount: StateFlow<Int> = downloadQueueManager.observeActiveCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val playerState = playerManager.uiState

    val userPrefs: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    fun onQueryChange(newQuery: String) {
        _uiState.update { it.copy(query = newQuery) }
    }

    fun setContentFilter(filter: SearchContentFilter) {
        val prev = _uiState.value.contentFilter
        if (prev == filter) return
        _uiState.update { it.copy(contentFilter = filter) }
        val currentQuery = _uiState.value.query.trim()
        if (currentQuery.isNotBlank() && !YtDlpParser.isYouTubeUrl(currentQuery)) {
            executeSearch(currentQuery)
        }
    }

    fun setDurationFilter(filter: SearchDurationFilter) {
        _uiState.update { state ->
            val filtered = SearchFilterEngine.applyFilters(state.rawResults, filter, state.sortOrder)
            state.copy(durationFilter = filter, results = filtered)
        }
    }

    fun setSortOrder(order: SearchSortOrder) {
        _uiState.update { state ->
            val filtered = SearchFilterEngine.applyFilters(state.rawResults, state.durationFilter, order)
            state.copy(sortOrder = order, results = filtered)
        }
    }

    fun resetFilters() {
        val hadContentFilter = _uiState.value.contentFilter != SearchContentFilter.ALL
        _uiState.update { state ->
            val filtered = SearchFilterEngine.applyFilters(
                state.rawResults,
                SearchDurationFilter.ANY,
                SearchSortOrder.RELEVANCE
            )
            state.copy(
                contentFilter = SearchContentFilter.ALL,
                durationFilter = SearchDurationFilter.ANY,
                sortOrder = SearchSortOrder.RELEVANCE,
                results = filtered
            )
        }
        val currentQuery = _uiState.value.query.trim()
        if (hadContentFilter && currentQuery.isNotBlank() && !YtDlpParser.isYouTubeUrl(currentQuery)) {
            executeSearch(currentQuery)
        }
    }

    fun executeSearch(explicitQuery: String? = null) {
        val q = (explicitQuery ?: _uiState.value.query).trim()
        if (q.isBlank()) return

        val effectiveQuery = SearchFilterEngine.buildEffectiveQuery(q, _uiState.value.contentFilter)

        _uiState.update {
            it.copy(
                query = q,
                isSearching = true,
                errorMessage = null,
                playlistImportInfo = null
            )
        }

        viewModelScope.launch {
            if (!YtDlpParser.isYouTubeUrl(q)) {
                libraryRepository.saveSearchQuery(q)
            }

            if (YtDlpParser.isPlaylistUrl(q)) {
                val playlistRes = newPipeEngine.inspectPlaylist(q)
                playlistRes.onSuccess { playlistInfo ->
                    _uiState.update { state ->
                        val updatedFiltered = SearchFilterEngine.applyFilters(
                            playlistInfo.items,
                            state.durationFilter,
                            state.sortOrder
                        )
                        state.copy(
                            isSearching = false,
                            playlistImportInfo = playlistInfo,
                            rawResults = playlistInfo.items,
                            results = updatedFiltered
                        )
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            errorMessage = err.message ?: "Çalma listesi okunamadı."
                        )
                    }
                }
            } else {
                val searchRes = newPipeEngine.search(effectiveQuery, limit = 20)
                searchRes.onSuccess { items ->
                    _uiState.update { state ->
                        val filtered = SearchFilterEngine.applyFilters(
                            items,
                            state.durationFilter,
                            state.sortOrder
                        )
                        state.copy(
                            isSearching = false,
                            rawResults = items,
                            results = filtered,
                            errorMessage = if (items.isEmpty()) "Sonuç bulunamadı." else null
                        )
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            errorMessage = err.message ?: "Arama sırasında hata oluştu."
                        )
                    }
                }
            }
        }
    }

    fun removeSearchHistory(query: String) {
        viewModelScope.launch { libraryRepository.removeSearchQuery(query) }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { libraryRepository.clearSearchHistory() }
    }

    fun previewTrack(result: RemoteSearchResult) {
        val currentList = _uiState.value.results
        val index = currentList.indexOfFirst { it.id == result.id }
        if (index >= 0) {
            val label = _uiState.value.query.trim().takeIf { it.isNotBlank() }?.let { "Arama: $it" }
                ?: "Online Dinleme"
            playerManager.playOnlineTracks(currentList, index, label)
        } else {
            playerManager.playPreview(result)
        }
    }

    fun playOnlinePlaylist(items: List<RemoteSearchResult>, title: String) {
        if (items.isEmpty()) return
        playerManager.playOnlineTracks(items, 0, title)
        _uiState.update { it.copy(playlistImportInfo = null) }
    }

    fun playNextOnline(result: RemoteSearchResult) {
        playerManager.addOnlineTrackNext(result)
        _uiState.update {
            it.copy(statusFeedback = "\"${result.title}\" sıradaki olarak eklendi")
        }
    }

    fun addToQueueOnline(result: RemoteSearchResult) {
        playerManager.addOnlineTrackEnd(result)
        _uiState.update {
            it.copy(statusFeedback = "\"${result.title}\" sıraya eklendi")
        }
    }

    fun startOnlineRadio(result: RemoteSearchResult) {
        playerManager.startOnlineRadio(result)
        _uiState.update {
            it.copy(statusFeedback = "${result.artist} radyosu başlatıldı")
        }
    }

    fun toggleFavoriteOnline(result: RemoteSearchResult) {
        val track = result.toOnlineTrack()
        viewModelScope.launch {
            val isFav = libraryRepository.toggleFavoriteTrack(track)
            playerManager.syncFavoriteState(track.id, isFav)
            _uiState.update {
                it.copy(
                    statusFeedback = if (isFav) "\"${result.title}\" beğenilenlere eklendi"
                    else "\"${result.title}\" beğenilenlerden çıkarıldı"
                )
            }
        }
    }

    fun addOnlineToPlaylist(result: RemoteSearchResult, playlistId: String, playlistName: String) {
        val track = result.toOnlineTrack()
        viewModelScope.launch {
            libraryRepository.addTrackOrOnlineToPlaylist(playlistId, track)
            _uiState.update {
                it.copy(statusFeedback = "\"${result.title}\" • \"$playlistName\" listesine eklendi")
            }
        }
    }

    fun createPlaylistAndAddOnline(name: String, description: String, result: RemoteSearchResult) {
        val track = result.toOnlineTrack()
        viewModelScope.launch {
            libraryRepository.createPlaylistWithTracks(name, description, listOf(track))
            _uiState.update {
                it.copy(statusFeedback = "\"$name\" oluşturuldu ve şarkı eklendi")
            }
        }
    }

    fun saveOnlinePlaylist(items: List<RemoteSearchResult>, name: String) {
        if (items.isEmpty()) return
        val safeName = name.trim().ifBlank { "Online Çalma Listesi" }
        viewModelScope.launch {
            libraryRepository.createPlaylistWithTracks(
                name = safeName,
                description = "",
                tracks = items.map { it.toOnlineTrack() }
            )
            _uiState.update {
                it.copy(
                    playlistImportInfo = null,
                    statusFeedback = "\"$safeName\" online çalma listesi oluşturuldu (${items.size} şarkı)"
                )
            }
        }
    }

    fun quickEnqueue(result: RemoteSearchResult) {
        val prefs = userPrefs.value
        val fallbackOptions = YtDlpParser.defaultFallbackOptions(result.durationSeconds)
        val chosen = fallbackOptions.firstOrNull { it.format == prefs.defaultFormat }
            ?: fallbackOptions.first()

        viewModelScope.launch {
            downloadQueueManager.enqueueTrack(result, chosen)
            _uiState.update {
                it.copy(statusFeedback = "\"${result.title}\" kuyruğa eklendi (${chosen.label})")
            }
        }
    }

    fun openFormatSheet(result: RemoteSearchResult) {
        _uiState.update {
            it.copy(
                selectedTrackForFormat = result,
                isLoadingFormats = true,
                formatOptions = YtDlpParser.defaultFallbackOptions(result.durationSeconds)
            )
        }
        viewModelScope.launch {
            val formatRes = newPipeEngine.fetchFormatOptions(result.url)
            formatRes.onSuccess { (detailedTrack, options) ->
                _uiState.update { state ->
                    if (state.selectedTrackForFormat?.id == result.id) {
                        state.copy(
                            selectedTrackForFormat = detailedTrack ?: result,
                            isLoadingFormats = false,
                            formatOptions = options
                        )
                    } else {
                        state
                    }
                }
            }.onFailure {
                _uiState.update { it.copy(isLoadingFormats = false) }
            }
        }
    }

    fun dismissFormatSheet() {
        _uiState.update {
            it.copy(
                selectedTrackForFormat = null,
                isLoadingFormats = false,
                formatOptions = emptyList()
            )
        }
    }

    fun enqueueWithFormat(
        result: RemoteSearchResult,
        option: AudioFormatOption,
        targetPlaylistId: String?
    ) {
        viewModelScope.launch {
            downloadQueueManager.enqueueTrack(result, option, targetPlaylistId)
            _uiState.update {
                it.copy(
                    selectedTrackForFormat = null,
                    isLoadingFormats = false,
                    statusFeedback = "\"${result.title}\" kuyruğa eklendi (${option.label})"
                )
            }
        }
    }

    fun dismissPlaylistImport() {
        _uiState.update { it.copy(playlistImportInfo = null) }
    }

    fun enqueuePlaylistItems(
        items: List<RemoteSearchResult>,
        format: AudioFormat,
        bitrateKbps: Int,
        createPlaylistName: String?
    ) {
        viewModelScope.launch {
            val count = downloadQueueManager.enqueuePlaylist(
                items = items,
                format = format,
                bitrateKbps = bitrateKbps,
                createPlaylistName = createPlaylistName
            )
            _uiState.update {
                it.copy(
                    playlistImportInfo = null,
                    statusFeedback = "$count şarkı indirme kuyruğuna eklendi."
                )
            }
        }
    }

    fun consumeFeedback() {
        _uiState.update { it.copy(statusFeedback = null) }
    }

    fun startRecognition() {
        playerManager.pausePlayback()
        val langCode = if (AppLocalization.resolveIsEnglish(userPrefs.value.appLanguage)) "en" else "tr"
        recognitionManager.startListening(langCode)
    }

    fun stopRecognition() = recognitionManager.stopListening()

    fun resetRecognition() = recognitionManager.reset()

    fun removeRecognitionHistory(id: String) = recognitionManager.removeHistoryItem(id)

    fun clearRecognitionHistory() = recognitionManager.clearHistory()
}
