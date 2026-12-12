package com.wavedroid.app.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.wavedroid.app.data.local.UserPreferencesRepository
import com.wavedroid.app.data.repository.LibraryRepository
import com.wavedroid.app.domain.model.AppLanguage
import com.wavedroid.app.domain.model.PlayerUiState
import com.wavedroid.app.domain.model.RemoteSearchResult
import com.wavedroid.app.domain.model.RepeatMode
import com.wavedroid.app.domain.model.Track
import com.wavedroid.app.domain.model.toOnlineTrack
import com.wavedroid.app.domain.model.toRemoteSearchResult
import com.wavedroid.app.domain.recommendation.RecommendationEngine
import com.wavedroid.app.downloader.FastStreamResolver
import com.wavedroid.app.downloader.NewPipeYouTubeEngine
import com.wavedroid.app.downloader.YouTubeCookieStore
import com.wavedroid.app.downloader.YtDlpErrorMapper
import com.wavedroid.app.ui.i18n.AppLocalization
import com.wavedroid.app.widget.WaveDroidWidgetProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlayerManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val libraryRepository: LibraryRepository,
    private val newPipeEngine: NewPipeYouTubeEngine,
    private val fastStreamResolver: FastStreamResolver,
    private val cookieStore: YouTubeCookieStore,
    private val preferencesRepository: UserPreferencesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controller: MediaController? = null
    private var positionJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var onlineLoadJob: Job? = null
    private var prefetchJob: Job? = null
    private var crossfadeSeconds: Int = 0
    private var queueTracks: MutableList<Track> = mutableListOf()
    private var isHybridQueue: Boolean = false
    private var hybridIndex: Int = -1
    private var retriedOnlineTrackId: String? = null
    private var onlineLoadGeneration: Long = 0L
    private var lastOnlineSwitchMs: Long = 0L
    @Volatile private var currentLanguage: AppLanguage = AppLanguage.SYSTEM

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    init {
        scope.launch {
            val prefs = preferencesRepository.preferencesFlow.first()
            crossfadeSeconds = prefs.crossfadeSeconds
            currentLanguage = prefs.appLanguage
            _uiState.update {
                it.copy(
                    playbackSpeed = prefs.playbackSpeed,
                    autoQueueEnabled = prefs.autoQueueEnabled
                )
            }
            preferencesRepository.preferencesFlow.collect { latest ->
                crossfadeSeconds = latest.crossfadeSeconds
                currentLanguage = latest.appLanguage
                _uiState.update { it.copy(autoQueueEnabled = latest.autoQueueEnabled) }
            }
        }
        scope.launch {
            connectController()
        }
    }

    private suspend fun ensureController(): MediaController? {
        controller?.let { return it }
        return connectController()
    }

    private suspend fun connectController(): MediaController? = runCatching {
        val token = SessionToken(context, ComponentName(context, WaveDroidPlaybackService::class.java))
        val built = MediaController.Builder(context, token).buildAsync().await()
        controller = built
        attachPlayerListener(built)
        val savedSpeed = _uiState.value.playbackSpeed
        if (savedSpeed != 1.0f) {
            built.playbackParameters = PlaybackParameters(savedSpeed)
        }
        built
    }.getOrNull()

    private fun attachPlayerListener(player: Player) {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _uiState.update { it.copy(isPlaying = isPlaying) }
                if (isPlaying) startPositionLoop() else stopPositionLoop()
                _uiState.value.currentTrack?.let { current ->
                    WaveDroidWidgetProvider.updateAllWidgets(context, current.title, current.artist, isPlaying)
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val buffering = playbackState == Player.STATE_BUFFERING
                _uiState.update {
                    it.copy(
                        isBuffering = buffering || it.previewLoadingId != null,
                        durationMs = player.duration.coerceAtLeast(it.currentTrack?.durationMs ?: 0L)
                    )
                }
                if (playbackState == Player.STATE_ENDED) {
                    if (_uiState.value.sleepTimerEndOfTrack) {
                        _uiState.update { it.copy(sleepTimerEndOfTrack = false, sleepTimerRemainingMs = null) }
                        return
                    }
                    if (isHybridQueue && queueTracks.isNotEmpty()) {
                        handleHybridTrackEnded()
                    }
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (_uiState.value.sleepTimerEndOfTrack && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    player.pause()
                    _uiState.update { it.copy(sleepTimerEndOfTrack = false, sleepTimerRemainingMs = null) }
                }
                player.volume = 1.0f
                val idx = player.currentMediaItemIndex
                val matched = queueTracks.getOrNull(idx)
                if (matched != null && !isHybridQueue) {
                    _uiState.update {
                        it.copy(
                            currentTrack = matched,
                            currentQueueIndex = idx,
                            durationMs = player.duration.coerceAtLeast(matched.durationMs),
                            positionMs = 0L,
                            errorMessage = null
                        )
                    }
                    scope.launch {
                        libraryRepository.recordTrackPlay(matched)
                        appendAutoQueueIfNeeded(idx, matched)
                    }
                    WaveDroidWidgetProvider.updateAllWidgets(
                        context,
                        matched.title,
                        matched.artist,
                        player.isPlaying
                    )
                }
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                if (!isHybridQueue) {
                    _uiState.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
                }
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                if (!isHybridQueue) {
                    val mapped = when (repeatMode) {
                        Player.REPEAT_MODE_ALL -> RepeatMode.ALL
                        Player.REPEAT_MODE_ONE -> RepeatMode.ONE
                        else -> RepeatMode.OFF
                    }
                    _uiState.update { it.copy(repeatMode = mapped) }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (isHybridQueue) {
                    val current = queueTracks.getOrNull(hybridIndex)
                    if (current != null && current.isOnline && retriedOnlineTrackId != current.id) {
                        retriedOnlineTrackId = current.id
                        val resumePos = player.currentPosition.coerceAtLeast(0L)
                        fastStreamResolver.invalidate(current.contentUri)
                        playHybridAtIndex(
                            index = hybridIndex,
                            startPositionMs = resumePos,
                            isRetry = true
                        )
                        return
                    }
                }
                _uiState.update {
                    it.copy(
                        isBuffering = false,
                        isPlaying = false,
                        errorMessage = error.localizedMessage ?: "Oynatma hatası oluştu"
                    )
                }
            }
        })
    }

    fun playTracks(tracks: List<Track>, startIndex: Int = 0, contextLabel: String = "Kütüphane") {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        onlineLoadGeneration += 1L
        onlineLoadJob?.cancel()
        prefetchJob?.cancel()

        if (tracks.any { it.isOnline }) {
            isHybridQueue = true
            queueTracks = tracks.toMutableList()
            playHybridAtIndex(safeIndex, contextLabel)
            return
        }

        isHybridQueue = false
        hybridIndex = -1

        scope.launch {
            val player = ensureController() ?: return@launch
            queueTracks = tracks.toMutableList()
            val mediaItems = queueTracks.map { it.toMediaItem() }

            _uiState.update {
                it.copy(
                    currentTrack = queueTracks[safeIndex],
                    queue = queueTracks.toList(),
                    currentQueueIndex = safeIndex,
                    contextLabel = contextLabel,
                    isPreviewMode = false,
                    previewRemoteTrack = null,
                    previewLoadingId = null,
                    errorMessage = null
                )
            }

            player.volume = 1.0f
            player.setMediaItems(mediaItems, safeIndex, 0L)
            player.prepare()
            player.play()
            libraryRepository.recordTrackPlay(queueTracks[safeIndex])
            appendAutoQueueIfNeeded(safeIndex, queueTracks[safeIndex])
            WaveDroidWidgetProvider.updateAllWidgets(
                context,
                queueTracks[safeIndex].title,
                queueTracks[safeIndex].artist,
                true
            )
        }
    }

    fun startOnlineRadio(seed: RemoteSearchResult) {
        startLocalRadio(seed.toOnlineTrack())
    }

    fun startLocalRadio(seedTrack: Track) {
        if (seedTrack.isOnline) {
            val radioLabel = "${seedTrack.artist} Radyosu"
            playTracks(
                tracks = listOf(seedTrack),
                startIndex = 0,
                contextLabel = radioLabel
            )
            val radioGeneration = onlineLoadGeneration
            scope.launch {
                val query = if (
                    seedTrack.artist.isNotBlank() &&
                    !seedTrack.artist.equals("Bilinmeyen Sanatçı", ignoreCase = true)
                ) {
                    "${seedTrack.artist} mix official audio"
                } else {
                    "${seedTrack.title} similar songs official audio"
                }
                val items = newPipeEngine.search(query, limit = 12).getOrNull()
                if (radioGeneration != onlineLoadGeneration) return@launch
                val existingIds = queueTracks.mapNotNull { it.sourceId ?: it.id.removePrefix("online_") }.toSet()
                val followUp = items.orEmpty()
                    .filter { it.id !in existingIds }
                    .take(10)
                    .map { it.toOnlineTrack() }
                if (followUp.isNotEmpty() && isHybridQueue) {
                    queueTracks.addAll(followUp)
                    _uiState.update { it.copy(queue = queueTracks.toList()) }
                    scheduleNextHybridPrefetch(radioGeneration)
                }
            }
            return
        }

        scope.launch {
            val library = libraryRepository.getAllTracksOnce()
            val radioFollowUp = RecommendationEngine.pickAutoQueueTracks(
                seedTrack = seedTrack,
                library = library,
                excludeTrackIds = setOf(seedTrack.id),
                limit = 10
            )
            playTracks(
                tracks = listOf(seedTrack) + radioFollowUp,
                startIndex = 0,
                contextLabel = "${seedTrack.artist} Radyosu"
            )
        }
    }

    fun setAutoQueueEnabled(enabled: Boolean) {
        _uiState.update { it.copy(autoQueueEnabled = enabled) }
        scope.launch { preferencesRepository.setAutoQueueEnabled(enabled) }
    }

    private suspend fun appendAutoQueueIfNeeded(currentIndex: Int, seedTrack: Track) {
        val state = _uiState.value
        if (!state.autoQueueEnabled || state.repeatMode != RepeatMode.OFF || isHybridQueue) return
        if (currentIndex < queueTracks.lastIndex) return

        val library = libraryRepository.getAllTracksOnce()
        val excludeIds = queueTracks.map { it.id }.toSet()
        val extra = RecommendationEngine.pickAutoQueueTracks(
            seedTrack = seedTrack,
            library = library,
            excludeTrackIds = excludeIds,
            limit = 5
        )
        if (extra.isEmpty()) return
        val player = controller ?: return
        queueTracks.addAll(extra)
        player.addMediaItems(extra.map { it.toMediaItem() })
        _uiState.update { it.copy(queue = queueTracks.toList()) }
    }

    fun playPreview(result: RemoteSearchResult) {
        playOnlineTracks(listOf(result), 0, "Online Dinleme")
    }

    fun playOnlineTracks(
        items: List<RemoteSearchResult>,
        startIndex: Int = 0,
        contextLabel: String = "Online Dinleme"
    ) {
        if (items.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, items.lastIndex)
        val target = items[safeIndex]
        val current = _uiState.value.currentTrack
        if (current != null && (current.sourceId == target.id || current.id == "online_${target.id}")) {
            togglePlayPause()
            return
        }

        playTracks(
            tracks = items.map { it.toOnlineTrack() },
            startIndex = safeIndex,
            contextLabel = contextLabel
        )
    }

    private fun playHybridAtIndex(
        index: Int,
        contextLabelOverride: String? = null,
        startPositionMs: Long = 0L,
        isRetry: Boolean = false
    ) {
        if (index !in queueTracks.indices) return
        val generation = ++onlineLoadGeneration
        onlineLoadJob?.cancel()
        prefetchJob?.cancel()
        if (!isRetry) {
            retriedOnlineTrackId = null
            controller?.pause()
        }
        isHybridQueue = true
        hybridIndex = index
        val rawTrack = queueTracks[index]
        val remoteMeta = rawTrack.toRemoteSearchResult()
        val label = contextLabelOverride ?: _uiState.value.contextLabel.ifBlank { "Online Dinleme" }

        _uiState.update {
            it.copy(
                currentTrack = rawTrack,
                queue = queueTracks.toList(),
                currentQueueIndex = index,
                contextLabel = label,
                isPreviewMode = rawTrack.isOnline,
                previewRemoteTrack = remoteMeta,
                previewLoadingId = if (rawTrack.isOnline) (remoteMeta?.id ?: rawTrack.id) else null,
                isBuffering = rawTrack.isOnline,
                isPlaying = false,
                positionMs = startPositionMs.coerceAtLeast(0L),
                durationMs = rawTrack.durationMs,
                errorMessage = null
            )
        }
        WaveDroidWidgetProvider.updateAllWidgets(context, rawTrack.title, rawTrack.artist, true)

        val now = System.currentTimeMillis()
        val isRapidSkip = !isRetry && (now - lastOnlineSwitchMs) < 450L
        lastOnlineSwitchMs = now

        onlineLoadJob = scope.launch {
            val persisted = libraryRepository.getTrackById(rawTrack.id)
                ?: rawTrack.sourceId?.takeIf { it.isNotBlank() }?.let { libraryRepository.getTrackBySourceId(it) }
            val effectiveTrack = persisted ?: rawTrack
            queueTracks[index] = effectiveTrack
            if (generation != onlineLoadGeneration) return@launch

            if (!effectiveTrack.isOnline) {
                val player = ensureController() ?: run {
                    if (generation == onlineLoadGeneration) {
                        _uiState.update { it.copy(previewLoadingId = null, isBuffering = false) }
                    }
                    return@launch
                }
                if (generation != onlineLoadGeneration) return@launch

                _uiState.update {
                    it.copy(
                        currentTrack = effectiveTrack,
                        queue = queueTracks.toList(),
                        currentQueueIndex = index,
                        isPreviewMode = false,
                        previewRemoteTrack = null,
                        previewLoadingId = null,
                        isBuffering = false,
                        durationMs = effectiveTrack.durationMs,
                        errorMessage = null
                    )
                }

                val mediaItem = effectiveTrack.toMediaItem()
                player.volume = 1.0f
                if (startPositionMs > 0L) {
                    player.setMediaItem(mediaItem, startPositionMs)
                } else {
                    player.setMediaItem(mediaItem)
                }
                player.prepare()
                player.play()

                libraryRepository.recordTrackPlay(effectiveTrack)
                WaveDroidWidgetProvider.updateAllWidgets(context, effectiveTrack.title, effectiveTrack.artist, true)
                scheduleNextHybridPrefetch(generation)
                return@launch
            }

            if (isRapidSkip) {
                delay(220L)
            }
            val urlResult = fastStreamResolver.resolveStreamUrl(effectiveTrack.contentUri)
            if (generation != onlineLoadGeneration) return@launch

            urlResult.onSuccess { streamUrl ->
                val player = ensureController() ?: run {
                    if (generation == onlineLoadGeneration) {
                        _uiState.update { it.copy(previewLoadingId = null, isBuffering = false) }
                    }
                    return@launch
                }
                if (generation != onlineLoadGeneration) return@launch

                val effectiveRemote = effectiveTrack.toRemoteSearchResult()
                val mediaItem = MediaItem.Builder()
                    .setMediaId(effectiveTrack.id)
                    .setUri(streamUrl)
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(effectiveTrack.title)
                            .setArtist(effectiveTrack.artist)
                            .setAlbumTitle(label)
                            .apply {
                                effectiveTrack.thumbnailUri?.let { setArtworkUri(Uri.parse(it)) }
                            }
                            .build()
                    )
                    .build()

                _uiState.update {
                    it.copy(
                        currentTrack = effectiveTrack,
                        queue = queueTracks.toList(),
                        currentQueueIndex = index,
                        isPreviewMode = true,
                        previewRemoteTrack = effectiveRemote,
                        previewLoadingId = null,
                        durationMs = effectiveTrack.durationMs,
                        errorMessage = null
                    )
                }

                player.volume = 1.0f
                if (startPositionMs > 0L) {
                    player.setMediaItem(mediaItem, startPositionMs)
                } else {
                    player.setMediaItem(mediaItem)
                }
                player.prepare()
                player.play()

                libraryRepository.recordTrackPlay(effectiveTrack)
                WaveDroidWidgetProvider.updateAllWidgets(context, effectiveTrack.title, effectiveTrack.artist, true)
                scheduleNextHybridPrefetch(generation)
            }.onFailure { err ->
                if (generation != onlineLoadGeneration) return@onFailure
                _uiState.update {
                    it.copy(
                        previewLoadingId = null,
                        isBuffering = false,
                        isPlaying = false,
                        errorMessage = YtDlpErrorMapper.toUserFriendlyMessage(
                            err.message,
                            cookieStore.isSignedIn.value,
                            isEnglish = AppLocalization.resolveIsEnglish(currentLanguage)
                        )
                    )
                }
            }
        }
    }

    private fun scheduleNextHybridPrefetch(generation: Long) {
        prefetchJob?.cancel()
        prefetchJob = scope.launch {
            delay(2_500L)
            if (generation == onlineLoadGeneration) {
                prefetchUpcomingHybridTrack()
            }
        }
    }

    private fun prefetchUpcomingHybridTrack() {
        val nextIdx = nextHybridIndex() ?: return
        val nextTrack = queueTracks.getOrNull(nextIdx) ?: return
        if (nextTrack.isOnline) {
            fastStreamResolver.prefetch(nextTrack.contentUri)
        }
    }

    private fun nextHybridIndex(): Int? {
        if (queueTracks.isEmpty()) return null
        if (_uiState.value.shuffleEnabled && queueTracks.size > 1) {
            val candidates = queueTracks.indices.filter { it != hybridIndex }
            return candidates.randomOrNull()
        }
        return if (hybridIndex + 1 < queueTracks.size) {
            hybridIndex + 1
        } else if (_uiState.value.repeatMode == RepeatMode.ALL) {
            0
        } else {
            null
        }
    }

    private fun handleHybridTrackEnded() {
        val state = _uiState.value
        if (state.repeatMode == RepeatMode.ONE) {
            controller?.seekTo(0L)
            controller?.play()
            return
        }
        val next = nextHybridIndex()
        if (next != null) {
            playHybridAtIndex(next)
            return
        }
        val current = queueTracks.getOrNull(hybridIndex)
        if (state.autoQueueEnabled && current != null) {
            if (current.isOnline) {
                appendOnlineAutoRadioAndPlayNext(current)
            } else {
                appendLocalHybridAutoQueueAndPlayNext(current)
            }
        }
    }

    private fun appendLocalHybridAutoQueueAndPlayNext(seed: Track) {
        scope.launch {
            val library = libraryRepository.getAllTracksOnce()
            val excludeIds = queueTracks.map { it.id }.toSet()
            val extra = RecommendationEngine.pickAutoQueueTracks(
                seedTrack = seed,
                library = library,
                excludeTrackIds = excludeIds,
                limit = 5
            )
            if (extra.isNotEmpty()) {
                val startNextIndex = queueTracks.size
                queueTracks.addAll(extra)
                _uiState.update { it.copy(queue = queueTracks.toList()) }
                playHybridAtIndex(startNextIndex)
            }
        }
    }

    private fun appendOnlineAutoRadioAndPlayNext(seed: Track) {
        scope.launch {
            val artistQuery = if (seed.artist.isNotBlank() && !seed.artist.equals("Bilinmeyen Sanatçı", ignoreCase = true)) {
                "${seed.artist} mix official audio"
            } else {
                "${seed.title} similar songs official audio"
            }
            val existingIds = queueTracks.mapNotNull { it.sourceId ?: it.id }.toSet()
            val items = newPipeEngine.search(artistQuery, limit = 10).getOrNull()
            val extra = items
                ?.filter { it.id !in existingIds }
                ?.take(6)
                .orEmpty()
            if (extra.isNotEmpty()) {
                val startNextIndex = queueTracks.size
                queueTracks.addAll(extra.map { it.toOnlineTrack() })
                _uiState.update { it.copy(queue = queueTracks.toList()) }
                playHybridAtIndex(startNextIndex)
            }
        }
    }

    fun togglePlayPause() {
        val player = controller ?: return
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(0L)
            }
            player.play()
        }
    }

    fun pausePlayback() {
        val player = controller ?: return
        if (player.isPlaying) {
            player.pause()
        }
    }

    fun skipToNext() {
        if (isHybridQueue && queueTracks.isNotEmpty()) {
            val next = nextHybridIndex()
            val current = queueTracks.getOrNull(hybridIndex)
            if (next != null) {
                playHybridAtIndex(next)
            } else if (_uiState.value.autoQueueEnabled && current != null && current.isOnline) {
                appendOnlineAutoRadioAndPlayNext(current)
            } else {
                playHybridAtIndex(0)
            }
            return
        }
        val player = controller ?: return
        if (player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
        } else if (queueTracks.isNotEmpty()) {
            player.seekTo(0, 0L)
        }
    }

    fun skipToPrevious() {
        val player = controller
        if (player != null && player.currentPosition > 3500L) {
            player.seekTo(0L)
            return
        }
        if (isHybridQueue && queueTracks.isNotEmpty()) {
            val prev = if (hybridIndex > 0) hybridIndex - 1 else queueTracks.lastIndex
            playHybridAtIndex(prev)
            return
        }
        player ?: return
        if (player.hasPreviousMediaItem()) {
            player.seekToPreviousMediaItem()
        } else {
            player.seekTo(0L)
        }
    }

    fun seekTo(positionMs: Long) {
        val player = controller ?: return
        player.seekTo(positionMs.coerceAtLeast(0L))
        _uiState.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }

    fun toggleShuffle() {
        if (isHybridQueue) {
            _uiState.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
            prefetchUpcomingHybridTrack()
            return
        }
        val player = controller ?: return
        player.shuffleModeEnabled = !player.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        if (isHybridQueue) {
            _uiState.update { state ->
                val next = when (state.repeatMode) {
                    RepeatMode.OFF -> RepeatMode.ALL
                    RepeatMode.ALL -> RepeatMode.ONE
                    RepeatMode.ONE -> RepeatMode.OFF
                }
                state.copy(repeatMode = next)
            }
            return
        }
        val player = controller ?: return
        player.repeatMode = when (player.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun addOnlineTrackNext(item: RemoteSearchResult) {
        addToQueueNext(item.toOnlineTrack())
    }

    fun addOnlineTrackEnd(item: RemoteSearchResult) {
        addToQueueEnd(item.toOnlineTrack())
    }

    fun addToQueueNext(track: Track) {
        scope.launch {
            val player = ensureController() ?: return@launch
            if (queueTracks.isEmpty()) {
                playTracks(listOf(track), 0, "Sıradaki")
                return@launch
            }
            if (isHybridQueue) {
                val insertIdx = (hybridIndex + 1).coerceIn(0, queueTracks.size)
                queueTracks.add(insertIdx, track)
                _uiState.update { it.copy(queue = queueTracks.toList()) }
                prefetchUpcomingHybridTrack()
                return@launch
            }
            if (track.isOnline) {
                promoteLocalQueueToHybrid(player)
                val insertIdx = (hybridIndex + 1).coerceIn(0, queueTracks.size)
                queueTracks.add(insertIdx, track)
                _uiState.update { it.copy(queue = queueTracks.toList()) }
                prefetchUpcomingHybridTrack()
                return@launch
            }
            val insertIndex = (player.currentMediaItemIndex + 1).coerceIn(0, queueTracks.size)
            queueTracks.add(insertIndex, track)
            player.addMediaItem(insertIndex, track.toMediaItem())
            _uiState.update { it.copy(queue = queueTracks.toList()) }
        }
    }

    fun addToQueueEnd(track: Track) {
        scope.launch {
            val player = ensureController() ?: return@launch
            if (queueTracks.isEmpty()) {
                playTracks(listOf(track), 0, "Çalma Sırası")
                return@launch
            }
            if (isHybridQueue) {
                queueTracks.add(track)
                _uiState.update { it.copy(queue = queueTracks.toList()) }
                return@launch
            }
            if (track.isOnline) {
                promoteLocalQueueToHybrid(player)
                queueTracks.add(track)
                _uiState.update { it.copy(queue = queueTracks.toList()) }
                return@launch
            }
            queueTracks.add(track)
            player.addMediaItem(track.toMediaItem())
            _uiState.update { it.copy(queue = queueTracks.toList()) }
        }
    }

    private fun promoteLocalQueueToHybrid(player: MediaController) {
        val currentIdx = player.currentMediaItemIndex.coerceIn(0, queueTracks.lastIndex)
        if (player.mediaItemCount > currentIdx + 1) {
            player.removeMediaItems(currentIdx + 1, player.mediaItemCount)
        }
        isHybridQueue = true
        hybridIndex = currentIdx
        _uiState.update { it.copy(currentQueueIndex = hybridIndex) }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        if (fromIndex !in queueTracks.indices || toIndex !in queueTracks.indices || fromIndex == toIndex) return
        if (isHybridQueue) {
            val movedTrack = queueTracks.removeAt(fromIndex)
            queueTracks.add(toIndex, movedTrack)
            hybridIndex = when (hybridIndex) {
                fromIndex -> toIndex
                in (minOf(fromIndex, toIndex)..maxOf(fromIndex, toIndex)) ->
                    if (fromIndex < toIndex) hybridIndex - 1 else hybridIndex + 1
                else -> hybridIndex
            }
            _uiState.update { it.copy(queue = queueTracks.toList(), currentQueueIndex = hybridIndex) }
            return
        }
        val player = controller ?: return
        val moved = queueTracks.removeAt(fromIndex)
        queueTracks.add(toIndex, moved)
        player.moveMediaItem(fromIndex, toIndex)
        _uiState.update {
            it.copy(
                queue = queueTracks.toList(),
                currentQueueIndex = player.currentMediaItemIndex
            )
        }
    }

    fun removeFromQueue(index: Int) {
        if (index !in queueTracks.indices || queueTracks.size <= 1) return
        if (isHybridQueue) {
            val wasCurrent = index == hybridIndex
            queueTracks.removeAt(index)
            if (index < hybridIndex) hybridIndex -= 1
            if (hybridIndex >= queueTracks.size) hybridIndex = queueTracks.lastIndex
            if (wasCurrent) {
                playHybridAtIndex(hybridIndex.coerceAtLeast(0))
            } else {
                _uiState.update { it.copy(queue = queueTracks.toList(), currentQueueIndex = hybridIndex) }
            }
            return
        }
        val player = controller ?: return
        queueTracks.removeAt(index)
        player.removeMediaItem(index)
        _uiState.update {
            it.copy(
                queue = queueTracks.toList(),
                currentQueueIndex = player.currentMediaItemIndex,
                currentTrack = queueTracks.getOrNull(player.currentMediaItemIndex)
            )
        }
    }

    fun playAtQueueIndex(index: Int) {
        if (index !in queueTracks.indices) return
        if (isHybridQueue) {
            playHybridAtIndex(index)
            return
        }
        val player = controller ?: return
        player.seekTo(index, 0L)
        player.play()
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        controller?.playbackParameters = PlaybackParameters(clamped)
        _uiState.update { it.copy(playbackSpeed = clamped) }
        scope.launch { preferencesRepository.setPlaybackSpeed(clamped) }
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        val totalMs = minutes * 60_000L
        _uiState.update {
            it.copy(sleepTimerRemainingMs = totalMs, sleepTimerEndOfTrack = false)
        }
        sleepTimerJob = scope.launch {
            var remaining = totalMs
            while (remaining > 0L && isActive) {
                delay(1000L)
                remaining = (remaining - 1000L).coerceAtLeast(0L)
                _uiState.update { it.copy(sleepTimerRemainingMs = remaining) }
                if (remaining in 1..2000L) {
                    controller?.volume = (remaining / 2000f).coerceIn(0.05f, 1.0f)
                }
            }
            if (isActive) {
                controller?.pause()
                controller?.volume = 1.0f
                _uiState.update { it.copy(sleepTimerRemainingMs = null, sleepTimerEndOfTrack = false) }
            }
        }
    }

    fun startSleepTimerEndOfTrack() {
        sleepTimerJob?.cancel()
        _uiState.update {
            it.copy(sleepTimerRemainingMs = null, sleepTimerEndOfTrack = true)
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        controller?.volume = 1.0f
        _uiState.update { it.copy(sleepTimerRemainingMs = null, sleepTimerEndOfTrack = false) }
    }

    private fun Track.matchesIdOrSource(targetId: String): Boolean =
        id == targetId || (sourceId != null && sourceId == targetId.removePrefix("online_"))

    fun syncFavoriteState(trackId: String, isFavorite: Boolean) {
        queueTracks = queueTracks.map {
            if (it.matchesIdOrSource(trackId)) it.copy(isFavorite = isFavorite) else it
        }.toMutableList()
        _uiState.update { state ->
            state.copy(
                currentTrack = state.currentTrack?.let { cur ->
                    if (cur.matchesIdOrSource(trackId)) cur.copy(isFavorite = isFavorite) else cur
                },
                queue = queueTracks.toList()
            )
        }
    }

    fun syncLyrics(trackId: String, lyrics: String?) {
        queueTracks = queueTracks.map {
            if (it.matchesIdOrSource(trackId)) it.copy(lyrics = lyrics) else it
        }.toMutableList()
        _uiState.update { state ->
            state.copy(
                currentTrack = state.currentTrack?.let { cur ->
                    if (cur.matchesIdOrSource(trackId)) cur.copy(lyrics = lyrics) else cur
                },
                queue = queueTracks.toList()
            )
        }
    }

    fun syncThumbnail(trackId: String, thumbnailUri: String?) {
        queueTracks = queueTracks.map {
            if (it.matchesIdOrSource(trackId)) it.copy(thumbnailUri = thumbnailUri) else it
        }.toMutableList()
        _uiState.update { state ->
            state.copy(
                currentTrack = state.currentTrack?.let { cur ->
                    if (cur.matchesIdOrSource(trackId)) cur.copy(thumbnailUri = thumbnailUri) else cur
                },
                queue = queueTracks.toList()
            )
        }
    }

    fun syncMetadata(trackId: String, title: String, artist: String, album: String) {
        queueTracks = queueTracks.map {
            if (it.matchesIdOrSource(trackId)) it.copy(title = title, artist = artist, album = album) else it
        }.toMutableList()
        _uiState.update { state ->
            val updatedCur = state.currentTrack?.let { cur ->
                if (cur.matchesIdOrSource(trackId)) cur.copy(title = title, artist = artist, album = album) else cur
            }
            state.copy(
                currentTrack = updatedCur,
                previewRemoteTrack = updatedCur?.toRemoteSearchResult() ?: state.previewRemoteTrack,
                queue = queueTracks.toList()
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun startPositionLoop() {
        if (positionJob?.isActive == true) return
        positionJob = scope.launch {
            while (isActive) {
                val player = controller
                if (player != null && player.isPlaying) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val dur = player.duration.coerceAtLeast(0L)
                    _uiState.update { it.copy(positionMs = pos, durationMs = dur) }

                    // Smooth crossfade volume dip at end of track when enabled
                    if (crossfadeSeconds > 0 && dur > 0L && player.hasNextMediaItem()) {
                        val fadeWindowMs = crossfadeSeconds * 1000L
                        val remainingMs = dur - pos
                        if (remainingMs in 1..fadeWindowMs) {
                            player.volume = (remainingMs.toFloat() / fadeWindowMs.toFloat()).coerceIn(0.15f, 1f)
                        } else if (pos < 1200L && player.volume < 1.0f) {
                            player.volume = ((pos + 200L).toFloat() / 1200f).coerceIn(0.2f, 1.0f)
                        } else if (_uiState.value.sleepTimerRemainingMs == null || _uiState.value.sleepTimerRemainingMs!! > 2500L) {
                            player.volume = 1.0f
                        }
                    }
                }
                delay(250L)
            }
        }
    }

    private fun stopPositionLoop() {
        positionJob?.cancel()
        positionJob = null
    }

    private fun Track.toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .apply {
                thumbnailUri?.let { setArtworkUri(Uri.parse(it)) }
            }
            .build()

        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(Uri.parse(contentUri))
            .setMediaMetadata(metadata)
            .build()
    }
}
