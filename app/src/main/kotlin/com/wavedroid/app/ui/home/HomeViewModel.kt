package com.wavedroid.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wavedroid.app.data.local.UserPreferences
import com.wavedroid.app.data.local.UserPreferencesRepository
import com.wavedroid.app.data.repository.LibraryRepository
import com.wavedroid.app.domain.model.AppLanguage
import com.wavedroid.app.domain.model.AudioFormat
import com.wavedroid.app.domain.model.Playlist
import com.wavedroid.app.domain.model.RemoteSearchResult
import com.wavedroid.app.domain.model.Track
import com.wavedroid.app.domain.model.toOnlineTrack
import com.wavedroid.app.domain.recommendation.DiscoveryCategory
import com.wavedroid.app.domain.recommendation.ExploreVibeCard
import com.wavedroid.app.domain.recommendation.RecommendationEngine
import com.wavedroid.app.downloader.DownloadQueueManager
import com.wavedroid.app.downloader.NewPipeYouTubeEngine
import com.wavedroid.app.downloader.YtDlpParser
import com.wavedroid.app.player.PlayerManager
import com.wavedroid.app.ui.i18n.AppLocalization
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

data class HomeUiState(
    val greetingTitle: String = "",
    val greetingSubtitle: String = "",
    val allTracks: List<Track> = emptyList(),
    val favoriteTracks: List<Track> = emptyList(),
    val recentlyPlayed: List<Track> = emptyList(),
    val recentlyAdded: List<Track> = emptyList(),
    val mostPlayed: List<Track> = emptyList(),
    val rediscoveryTracks: List<Track> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val activeDownloadsCount: Int = 0,
    val currentPlayingTrackId: String? = null,
    val isRefreshing: Boolean = false,
    val selectedCategory: DiscoveryCategory = DiscoveryCategory.FOR_YOU,
    val recommendationTitle: String = "Sana Özel Keşfet",
    val recommendedTracks: List<RemoteSearchResult> = emptyList(),
    val isLoadingRecommendations: Boolean = false,
    val recommendationError: String? = null,
    val timeShelfTitle: String = "",
    val timeShelfSubtitle: String = "",
    val timeShelfTracks: List<RemoteSearchResult> = emptyList(),
    val exploreNewTitle: String = "",
    val exploreNewSubtitle: String = "",
    val exploreNewTracks: List<RemoteSearchResult> = emptyList(),
    val artistMixTitle: String? = null,
    val artistMixTracks: List<RemoteSearchResult> = emptyList(),
    val vibeCards: List<ExploreVibeCard> = RecommendationEngine.exploreVibeCards,
    val previewLoadingId: String? = null,
    val previewActiveId: String? = null,
    val isPreviewPlaying: Boolean = false
)

private data class RecommendationSlice(
    val greetingTitle: String = "",
    val greetingSubtitle: String = "",
    val isRefreshing: Boolean = false,
    val selectedCategory: DiscoveryCategory = DiscoveryCategory.FOR_YOU,
    val recommendationTitle: String = "Sana Özel Keşfet",
    val recommendedTracks: List<RemoteSearchResult> = emptyList(),
    val isLoadingRecommendations: Boolean = false,
    val recommendationError: String? = null,
    val timeShelfTitle: String = "",
    val timeShelfSubtitle: String = "",
    val timeShelfTracks: List<RemoteSearchResult> = emptyList(),
    val exploreNewTitle: String = "",
    val exploreNewSubtitle: String = "",
    val exploreNewTracks: List<RemoteSearchResult> = emptyList(),
    val artistMixTitle: String? = null,
    val artistMixTracks: List<RemoteSearchResult> = emptyList()
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val playerManager: PlayerManager,
    private val newPipeEngine: NewPipeYouTubeEngine,
    private val downloadQueueManager: DownloadQueueManager,
    private val preferencesRepository: UserPreferencesRepository,
    downloadQueueCounter: DownloadQueueManager
) : ViewModel() {

    private val initialGreeting = RecommendationEngine.greetingForHour(currentPhoneHour())
    private val recommendationState = MutableStateFlow(
        RecommendationSlice(
            greetingTitle = initialGreeting.title,
            greetingSubtitle = initialGreeting.subtitle
        )
    )
    private val categoryCache = mutableMapOf<DiscoveryCategory, Pair<String, List<RemoteSearchResult>>>()
    private var initialLoaded = false
    private var refreshSeed = 0
    @Volatile private var currentLanguage: AppLanguage = AppLanguage.SYSTEM

    private fun isEnglish(): Boolean = AppLocalization.resolveIsEnglish(currentLanguage)

    private val librarySnapshotFlow = combine(
        libraryRepository.observeAllTracks(),
        libraryRepository.observeFavorites(),
        libraryRepository.observeRecentlyPlayed(),
        libraryRepository.observeRecentlyAdded(),
        libraryRepository.observeMostPlayed()
    ) { allTracks, favorites, recent, added, most ->
        listOf(allTracks, favorites, recent, added, most)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        librarySnapshotFlow,
        libraryRepository.observePlaylists(),
        downloadQueueCounter.observeActiveCount(),
        playerManager.uiState,
        recommendationState
    ) { libLists, playlists, activeDownloads, player, rec ->
        @Suppress("UNCHECKED_CAST")
        val allTracks = libLists[0] as List<Track>
        @Suppress("UNCHECKED_CAST")
        val favorites = libLists[1] as List<Track>
        @Suppress("UNCHECKED_CAST")
        val recentlyPlayed = libLists[2] as List<Track>
        @Suppress("UNCHECKED_CAST")
        val recentlyAdded = libLists[3] as List<Track>
        @Suppress("UNCHECKED_CAST")
        val mostPlayed = libLists[4] as List<Track>

        HomeUiState(
            greetingTitle = rec.greetingTitle,
            greetingSubtitle = rec.greetingSubtitle,
            allTracks = allTracks,
            favoriteTracks = favorites,
            recentlyPlayed = recentlyPlayed,
            recentlyAdded = recentlyAdded,
            mostPlayed = mostPlayed,
            rediscoveryTracks = RecommendationEngine.rankLocalRediscovery(allTracks),
            playlists = playlists,
            activeDownloadsCount = activeDownloads,
            currentPlayingTrackId = player.currentTrack?.id,
            isRefreshing = rec.isRefreshing,
            selectedCategory = rec.selectedCategory,
            recommendationTitle = rec.recommendationTitle,
            recommendedTracks = rec.recommendedTracks,
            isLoadingRecommendations = rec.isLoadingRecommendations,
            recommendationError = rec.recommendationError,
            timeShelfTitle = rec.timeShelfTitle,
            timeShelfSubtitle = rec.timeShelfSubtitle,
            timeShelfTracks = rec.timeShelfTracks,
            exploreNewTitle = rec.exploreNewTitle,
            exploreNewSubtitle = rec.exploreNewSubtitle,
            exploreNewTracks = rec.exploreNewTracks,
            artistMixTitle = rec.artistMixTitle,
            artistMixTracks = rec.artistMixTracks,
            vibeCards = RecommendationEngine.exploreVibeCards(isEnglish()),
            previewLoadingId = player.previewLoadingId,
            previewActiveId = if (player.isPreviewMode) player.previewRemoteTrack?.id else null,
            isPreviewPlaying = player.isPreviewMode && player.isPlaying
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    init {
        refreshGreeting()
        initialLoaded = true
        refreshAll(fromPullToRefresh = false)
        viewModelScope.launch {
            preferencesRepository.preferencesFlow
                .map { it.appLanguage }
                .distinctUntilChanged()
                .collect { lang ->
                    val changed = lang != currentLanguage
                    currentLanguage = lang
                    if (changed) {
                        categoryCache.clear()
                        refreshGreeting()
                        refreshAll(fromPullToRefresh = false)
                    }
                }
        }
    }

    private suspend fun searchRemote(query: String, limit: Int): Result<List<RemoteSearchResult>> =
        newPipeEngine.search(query, limit)

    fun refreshGreeting() {
        val info = RecommendationEngine.greetingForHour(currentPhoneHour(), isEnglish = isEnglish())
        recommendationState.update {
            it.copy(greetingTitle = info.title, greetingSubtitle = info.subtitle)
        }
    }

    fun selectCategory(category: DiscoveryCategory) {
        recommendationState.update { it.copy(selectedCategory = category) }
        loadPrimaryCategory(category, forceRefresh = false)
    }

    fun refreshRecommendations() {
        refreshAll(fromPullToRefresh = false)
    }

    fun refreshAll(fromPullToRefresh: Boolean = false) {
        refreshGreeting()
        refreshSeed += 1
        categoryCache.clear()
        val currentCategory = recommendationState.value.selectedCategory

        viewModelScope.launch {
            val localTracks = libraryRepository.observeAllTracks().first()
            val downloadedIds = localTracks.mapNotNull { it.sourceId }.toMutableSet()
            val hour = currentPhoneHour()

            val eng = isEnglish()
            val (primaryTitle, primaryQuery) = RecommendationEngine.buildDiscoveryQuery(
                category = currentCategory,
                tracks = localTracks,
                refreshSeed = refreshSeed,
                isEnglish = eng
            )
            val timeShelf = RecommendationEngine.buildTimeOfDayShelf(hour, refreshSeed, isEnglish = eng)
            val exploreShelf = RecommendationEngine.buildExploreNewSoundsShelf(
                selectedCategory = currentCategory,
                tracks = localTracks,
                refreshSeed = refreshSeed,
                isEnglish = eng
            )
            val artistMix = RecommendationEngine.buildArtistMixQuery(localTracks, refreshSeed, isEnglish = eng)
                ?: (
                    (if (eng) "Global & Regional Picks" else "Dünyadan & Türkiye'den Seçkiler") to listOf(
                        "world indie pop hits official audio",
                        "türkçe rock ve pop popüler şarkılar",
                        "modern electronic acoustic chill mix"
                    )[refreshSeed % 3]
                    )

            recommendationState.update {
                it.copy(
                    isRefreshing = fromPullToRefresh,
                    isLoadingRecommendations = true,
                    recommendationTitle = primaryTitle,
                    recommendationError = null,
                    timeShelfTitle = timeShelf.title,
                    timeShelfSubtitle = timeShelf.subtitle,
                    exploreNewTitle = exploreShelf.title,
                    exploreNewSubtitle = exploreShelf.subtitle,
                    artistMixTitle = artistMix.first
                )
            }

            try {
                coroutineScope {
                    val primaryDef = async { searchRemote(primaryQuery, limit = 16) }
                    val timeDef = async { searchRemote(timeShelf.query, limit = 14) }
                    val exploreDef = async { searchRemote(exploreShelf.query, limit = 14) }
                    val mixDef = async { searchRemote(artistMix.second, limit = 14) }

                    val (primaryRes, timeRes, exploreRes, mixRes) = awaitAll(
                        primaryDef,
                        timeDef,
                        exploreDef,
                        mixDef
                    )

                    val primaryItems = primaryRes.getOrNull()?.let { raw ->
                        RecommendationEngine.diversifyResults(raw, excludeIds = downloadedIds, limit = 12)
                    }
                    primaryItems?.forEach { downloadedIds.add(it.id) }

                    val timeItems = timeRes.getOrNull()?.let { raw ->
                        RecommendationEngine.diversifyResults(raw, excludeIds = downloadedIds, limit = 10)
                    }.orEmpty()
                    timeItems.forEach { downloadedIds.add(it.id) }

                    val exploreItems = exploreRes.getOrNull()?.let { raw ->
                        RecommendationEngine.diversifyResults(raw, excludeIds = downloadedIds, limit = 10)
                    }.orEmpty()
                    exploreItems.forEach { downloadedIds.add(it.id) }

                    val mixItems = mixRes.getOrNull()?.let { raw ->
                        RecommendationEngine.diversifyResults(raw, excludeIds = downloadedIds, limit = 10)
                    }.orEmpty()

                    if (primaryItems != null) {
                        categoryCache[currentCategory] = primaryTitle to primaryItems
                    }

                    recommendationState.update { state ->
                        state.copy(
                            isRefreshing = false,
                            isLoadingRecommendations = false,
                            recommendedTracks = primaryItems ?: state.recommendedTracks,
                            recommendationError = primaryRes.exceptionOrNull()?.message
                                ?.takeIf { primaryItems == null },
                            timeShelfTracks = timeItems.ifEmpty { state.timeShelfTracks },
                            exploreNewTracks = exploreItems.ifEmpty { state.exploreNewTracks },
                            artistMixTracks = mixItems.ifEmpty { state.artistMixTracks }
                        )
                    }
                }
            } finally {
                recommendationState.update { it.copy(isRefreshing = false, isLoadingRecommendations = false) }
            }
        }
    }

    fun selectExploreVibeCard(card: ExploreVibeCard) {
        viewModelScope.launch {
            val localTracks = libraryRepository.observeAllTracks().first()
            val downloadedIds = localTracks.mapNotNull { it.sourceId }.toSet()

            recommendationState.update {
                it.copy(
                    recommendationTitle = card.title,
                    isLoadingRecommendations = true,
                    recommendationError = null
                )
            }

            searchRemote(card.query, limit = 16)
                .onSuccess { raw ->
                    val diversified = RecommendationEngine.diversifyResults(
                        raw,
                        excludeIds = downloadedIds,
                        limit = 12
                    )
                    recommendationState.update {
                        it.copy(
                            recommendationTitle = card.title,
                            recommendedTracks = diversified,
                            isLoadingRecommendations = false,
                            recommendationError = null
                        )
                    }
                }
                .onFailure { err ->
                    recommendationState.update {
                        it.copy(
                            isLoadingRecommendations = false,
                            recommendationError = err.message ?: "Öneriler yüklenemedi"
                        )
                    }
                }
        }
    }

    private fun loadPrimaryCategory(category: DiscoveryCategory, forceRefresh: Boolean) {
        if (!forceRefresh) {
            categoryCache[category]?.let { (cachedTitle, cachedItems) ->
                recommendationState.update {
                    it.copy(
                        selectedCategory = category,
                        recommendationTitle = cachedTitle,
                        recommendedTracks = cachedItems,
                        isLoadingRecommendations = false,
                        recommendationError = null
                    )
                }
                return
            }
        }

        viewModelScope.launch {
            val localTracks = libraryRepository.observeAllTracks().first()
            val downloadedIds = localTracks.mapNotNull { it.sourceId }.toSet()
            val (title, query) = RecommendationEngine.buildDiscoveryQuery(
                category = category,
                tracks = localTracks,
                refreshSeed = refreshSeed,
                isEnglish = isEnglish()
            )

            recommendationState.update {
                it.copy(
                    selectedCategory = category,
                    recommendationTitle = title,
                    isLoadingRecommendations = true,
                    recommendationError = null
                )
            }

            searchRemote(query, limit = 16)
                .onSuccess { raw ->
                    val diversified = RecommendationEngine.diversifyResults(
                        raw,
                        excludeIds = downloadedIds,
                        limit = 12
                    )
                    categoryCache[category] = title to diversified
                    if (recommendationState.value.selectedCategory == category) {
                        recommendationState.update {
                            it.copy(
                                recommendationTitle = title,
                                recommendedTracks = diversified,
                                isLoadingRecommendations = false,
                                recommendationError = null
                            )
                        }
                    }
                }
                .onFailure { err ->
                    if (recommendationState.value.selectedCategory == category) {
                        recommendationState.update {
                            it.copy(
                                isLoadingRecommendations = false,
                                recommendationError = err.message ?: "Öneriler yüklenemedi"
                            )
                        }
                    }
                }
        }
    }

    fun playTracks(tracks: List<Track>, index: Int, label: String) {
        playerManager.playTracks(tracks, index, label)
    }

    fun previewRecommendation(item: RemoteSearchResult) {
        playerManager.playPreview(item)
    }

    fun playOnlineShelf(
        items: List<RemoteSearchResult>,
        index: Int,
        shelfTitle: String
    ) {
        playerManager.playOnlineTracks(items, index, shelfTitle)
    }

    fun quickEnqueueRecommendation(item: RemoteSearchResult, onQueued: (String) -> Unit) {
        viewModelScope.launch {
            val prefs: UserPreferences = preferencesRepository.preferencesFlow.first()
            val options = YtDlpParser.defaultFallbackOptions(item.durationSeconds)
            val chosen = options.firstOrNull { it.format == prefs.defaultFormat }
                ?: options.first()

            downloadQueueManager.enqueueTrack(item, chosen)
            val msg = if (isEnglish()) {
                "Queued \"${item.title}\" (${chosen.label})"
            } else {
                "\"${item.title}\" kuyruğa eklendi (${chosen.label})"
            }
            onQueued(msg)
        }
    }

    fun toggleFavoriteOnline(item: RemoteSearchResult, onResult: (String) -> Unit) {
        val track = item.toOnlineTrack()
        viewModelScope.launch {
            val isFav = libraryRepository.toggleFavoriteTrack(track)
            playerManager.syncFavoriteState(track.id, isFav)
            onResult(
                if (isEnglish()) {
                    if (isFav) "Added \"${item.title}\" to favorites" else "Removed \"${item.title}\" from favorites"
                } else {
                    if (isFav) "\"${item.title}\" beğenilenlere eklendi" else "\"${item.title}\" beğenilenlerden çıkarıldı"
                }
            )
        }
    }

    fun playNextOnline(item: RemoteSearchResult, onResult: (String) -> Unit) {
        playerManager.addOnlineTrackNext(item)
        onResult(if (isEnglish()) "\"${item.title}\" will play next" else "\"${item.title}\" sıradaki olarak eklendi")
    }

    fun addToQueueOnline(item: RemoteSearchResult, onResult: (String) -> Unit) {
        playerManager.addOnlineTrackEnd(item)
        onResult("\"${item.title}\" sıraya eklendi")
    }

    fun startOnlineRadio(item: RemoteSearchResult, onResult: (String) -> Unit) {
        playerManager.startOnlineRadio(item)
        onResult("${item.artist} radyosu başlatıldı")
    }

    fun addOnlineToPlaylist(
        item: RemoteSearchResult,
        playlistId: String,
        playlistName: String,
        onResult: (String) -> Unit
    ) {
        val track = item.toOnlineTrack()
        viewModelScope.launch {
            libraryRepository.addTrackOrOnlineToPlaylist(playlistId, track)
            onResult("\"${item.title}\" • \"$playlistName\" listesine eklendi")
        }
    }

    fun createPlaylistAndAddOnline(
        name: String,
        description: String,
        item: RemoteSearchResult,
        onResult: (String) -> Unit
    ) {
        val track = item.toOnlineTrack()
        viewModelScope.launch {
            libraryRepository.createPlaylistWithTracks(name, description, listOf(track))
            onResult("\"$name\" oluşturuldu ve şarkı eklendi")
        }
    }

    private fun currentPhoneHour(): Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
}
