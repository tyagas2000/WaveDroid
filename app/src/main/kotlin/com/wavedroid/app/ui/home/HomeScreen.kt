package com.wavedroid.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wavedroid.app.domain.model.RemoteSearchResult
import com.wavedroid.app.domain.model.Track
import com.wavedroid.app.domain.recommendation.DiscoveryCategory
import com.wavedroid.app.domain.recommendation.ExploreVibeCard
import com.wavedroid.app.ui.components.AddToPlaylistSheet
import com.wavedroid.app.ui.components.ArtworkImage
import com.wavedroid.app.ui.components.TrackRow
import com.wavedroid.app.ui.i18n.LocalStrings
import com.wavedroid.app.util.FormatUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenSearch: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenStats: () -> Unit = {},
    onOpenPlaylist: (String) -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenAllSongs: () -> Unit,
    onOpenFormatForRemote: (RemoteSearchResult) -> Unit,
    onOpenRecognizer: () -> Unit = {},
    onShowMessage: (String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val strings = LocalStrings.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var remoteTrackForPlaylist by remember { mutableStateOf<RemoteSearchResult?>(null) }

    LifecycleResumeEffect(Unit) {
        viewModel.refreshGreeting()
        onPauseOrDispose { }
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            delay(60_000L)
            viewModel.refreshGreeting()
        }
    }

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = { viewModel.refreshAll(fromPullToRefresh = true) },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            // Live Clock Greeting + Queue & Settings
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.greetingTitle,
                            style = MaterialTheme.typography.headlineMedium
                        )
                        if (state.greetingSubtitle.isNotBlank()) {
                            Text(
                                text = state.greetingSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onOpenRecognizer) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = strings.songRecognitionShortcut,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = onOpenStats) {
                            Icon(
                                imageVector = Icons.Rounded.BarChart,
                                contentDescription = strings.statsShortcut
                            )
                        }
                        IconButton(onClick = onOpenDownloads) {
                            BadgedBox(
                                badge = {
                                    if (state.activeDownloadsCount > 0) {
                                        Badge { Text("${state.activeDownloadsCount}") }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = strings.downloadsShortcut
                                )
                            }
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = strings.settingsShortcut
                            )
                        }
                    }
                }
            }

            // Spotify-style Mood / Genre Discovery Chip Bar
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 12.dp)
                ) {
                    items(DiscoveryCategory.entries) { category ->
                        FilterChip(
                            selected = state.selectedCategory == category,
                            onClick = { viewModel.selectCategory(category) },
                            label = { Text(category.localizedLabel(strings.isEnglish)) }
                        )
                    }
                }
            }

            // Quick 2-column Spotify-style shortcuts
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickShortcutCard(
                            title = strings.favoritesQuick,
                            subtitle = strings.songsCountFn(state.favoriteTracks.size),
                            icon = Icons.Rounded.Favorite,
                            accent = Color(0xFF9B111E),
                            onClick = onOpenFavorites,
                            modifier = Modifier.weight(1f)
                        )
                        QuickShortcutCard(
                            title = strings.songsQuick,
                            subtitle = strings.songsCountFn(state.allTracks.size),
                            icon = Icons.Rounded.LibraryMusic,
                            accent = Color(0xFF6B0C16),
                            onClick = onOpenAllSongs,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    val topPlaylists = state.playlists.take(4)
                    topPlaylists.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { playlist ->
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(58.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onOpenPlaylist(playlist.id) },
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        ArtworkImage(
                                            uri = playlist.coverUri,
                                            contentDescription = playlist.name,
                                            modifier = Modifier.size(58.dp),
                                            shape = RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = playlist.name,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(end = 8.dp)
                                        )
                                    }
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Minimal onboarding bar when local library is empty
            if (state.allTracks.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "WaveDroid",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = strings.searchEmptyPrompt,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            FilledTonalButton(
                                onClick = onOpenSearch,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.searchTab)
                            }
                        }
                    }
                }
            }

            // Shelf 1: Personalized / Mood Recommendation Carousel
            item {
                Column(modifier = Modifier.padding(top = 18.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.recommendationTitle,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = viewModel::refreshRecommendations) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = strings.retry
                            )
                        }
                    }

                    if (state.isLoadingRecommendations && !state.isRefreshing) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }

                    state.recommendationError?.let { err ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = viewModel::refreshRecommendations) {
                                Text(strings.retry)
                            }
                        }
                    }

                    if (state.recommendedTracks.isNotEmpty()) {
                        RemoteRecommendationCarousel(
                            items = state.recommendedTracks,
                            keyPrefix = "rec",
                            previewActiveId = state.previewActiveId,
                            previewLoadingId = state.previewLoadingId,
                            isPreviewPlaying = state.isPreviewPlaying,
                            onPreviewClick = { item ->
                                val idx = state.recommendedTracks.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                                viewModel.playOnlineShelf(state.recommendedTracks, idx, state.recommendationTitle)
                            },
                            onQuickEnqueue = { item ->
                                viewModel.quickEnqueueRecommendation(item, onShowMessage)
                            },
                            onFormatClick = onOpenFormatForRemote,
                            onAddToPlaylist = { remoteTrackForPlaylist = it },
                            onToggleFavorite = { viewModel.toggleFavoriteOnline(it, onShowMessage) },
                            onPlayNext = { viewModel.playNextOnline(it, onShowMessage) },
                            onAddToQueue = { viewModel.addToQueueOnline(it, onShowMessage) },
                            onStartRadio = { viewModel.startOnlineRadio(it, onShowMessage) }
                        )
                    }
                }
            }

            // Shelf 2: Time-of-day Discovery Carousel
            if (state.timeShelfTracks.isNotEmpty()) {
                item {
                    RemoteShelfBlock(
                        title = state.timeShelfTitle,
                        subtitle = state.timeShelfSubtitle,
                        items = state.timeShelfTracks,
                        keyPrefix = "time",
                        previewActiveId = state.previewActiveId,
                        previewLoadingId = state.previewLoadingId,
                        isPreviewPlaying = state.isPreviewPlaying,
                        onPreviewClick = { item ->
                            val idx = state.timeShelfTracks.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                            viewModel.playOnlineShelf(state.timeShelfTracks, idx, state.timeShelfTitle)
                        },
                        onQuickEnqueue = { item ->
                            viewModel.quickEnqueueRecommendation(item, onShowMessage)
                        },
                        onFormatClick = onOpenFormatForRemote,
                        onAddToPlaylist = { remoteTrackForPlaylist = it },
                        onToggleFavorite = { viewModel.toggleFavoriteOnline(it, onShowMessage) },
                        onPlayNext = { viewModel.playNextOnline(it, onShowMessage) },
                        onAddToQueue = { viewModel.addToQueueOnline(it, onShowMessage) },
                        onStartRadio = { viewModel.startOnlineRadio(it, onShowMessage) }
                    )
                }
            }

            // Shelf 3: Contrast / "Explore New Sounds" Discovery Carousel
            if (state.exploreNewTracks.isNotEmpty()) {
                item {
                    RemoteShelfBlock(
                        title = state.exploreNewTitle,
                        subtitle = state.exploreNewSubtitle,
                        items = state.exploreNewTracks,
                        keyPrefix = "new",
                        previewActiveId = state.previewActiveId,
                        previewLoadingId = state.previewLoadingId,
                        isPreviewPlaying = state.isPreviewPlaying,
                        onPreviewClick = { item ->
                            val idx = state.exploreNewTracks.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                            viewModel.playOnlineShelf(state.exploreNewTracks, idx, state.exploreNewTitle)
                        },
                        onQuickEnqueue = { item ->
                            viewModel.quickEnqueueRecommendation(item, onShowMessage)
                        },
                        onFormatClick = onOpenFormatForRemote,
                        onAddToPlaylist = { remoteTrackForPlaylist = it },
                        onToggleFavorite = { viewModel.toggleFavoriteOnline(it, onShowMessage) },
                        onPlayNext = { viewModel.playNextOnline(it, onShowMessage) },
                        onAddToQueue = { viewModel.addToQueueOnline(it, onShowMessage) },
                        onStartRadio = { viewModel.startOnlineRadio(it, onShowMessage) }
                    )
                }
            }

            // Shelf 4: Secondary Artist Mix / Global-Turkish Mix Carousel
            if (!state.artistMixTitle.isNullOrBlank() && state.artistMixTracks.isNotEmpty()) {
                item {
                    RemoteShelfBlock(
                        title = state.artistMixTitle!!,
                        subtitle = null,
                        items = state.artistMixTracks,
                        keyPrefix = "mix",
                        previewActiveId = state.previewActiveId,
                        previewLoadingId = state.previewLoadingId,
                        isPreviewPlaying = state.isPreviewPlaying,
                        onPreviewClick = { item ->
                            val idx = state.artistMixTracks.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                            viewModel.playOnlineShelf(state.artistMixTracks, idx, state.artistMixTitle!!)
                        },
                        onQuickEnqueue = { item ->
                            viewModel.quickEnqueueRecommendation(item, onShowMessage)
                        },
                        onFormatClick = onOpenFormatForRemote,
                        onAddToPlaylist = { remoteTrackForPlaylist = it },
                        onToggleFavorite = { viewModel.toggleFavoriteOnline(it, onShowMessage) },
                        onPlayNext = { viewModel.playNextOnline(it, onShowMessage) },
                        onAddToQueue = { viewModel.addToQueueOnline(it, onShowMessage) },
                        onStartRadio = { viewModel.startOnlineRadio(it, onShowMessage) }
                    )
                }
            }

            // Local listening shelves
            if (state.recentlyPlayed.isNotEmpty()) {
                item {
                    HorizontalTrackSection(
                        title = strings.recentlyPlayedTitle,
                        tracks = state.recentlyPlayed,
                        onTrackClick = { idx ->
                            viewModel.playTracks(state.recentlyPlayed, idx, strings.recentlyPlayedTitle)
                        }
                    )
                }
            }

            if (state.rediscoveryTracks.isNotEmpty() && state.allTracks.size >= 4) {
                item {
                    HorizontalTrackSection(
                        title = strings.rediscoverTitle,
                        tracks = state.rediscoveryTracks,
                        onTrackClick = { idx ->
                            viewModel.playTracks(state.rediscoveryTracks, idx, strings.rediscoverTitle)
                        }
                    )
                }
            }

            if (state.recentlyAdded.isNotEmpty()) {
                item {
                    HorizontalTrackSection(
                        title = strings.recentlyAddedTitle,
                        tracks = state.recentlyAdded,
                        onTrackClick = { idx ->
                            viewModel.playTracks(state.recentlyAdded, idx, strings.recentlyAddedTitle)
                        }
                    )
                }
            }

            if (state.mostPlayed.isNotEmpty()) {
                item {
                    Text(
                        text = strings.mostPlayedTitle,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp)
                    )
                }
                itemsIndexed(state.mostPlayed.take(10), key = { _, t -> "most_${t.id}" }) { index, track ->
                    TrackRow(
                        track = track,
                        isPlayingNow = state.currentPlayingTrackId == track.id,
                        onClick = { viewModel.playTracks(state.mostPlayed, index, strings.mostPlayedTitle) }
                    )
                }
            }

            // Bottom Discovery Grid: Explore Different Vibes
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Explore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.exploreVibesTitle,
                            style = MaterialTheme.typography.titleLarge
                        )
                    }

                    state.vibeCards.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { card ->
                                ExploreVibeTile(
                                    card = card,
                                    onClick = {
                                        viewModel.selectExploreVibeCard(card)
                                        coroutineScope.launch {
                                            listState.animateScrollToItem(3)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }

    remoteTrackForPlaylist?.let { item ->
        AddToPlaylistSheet(
            playlists = state.playlists,
            trackTitle = item.title,
            onDismiss = { remoteTrackForPlaylist = null },
            onSelectPlaylist = { playlist ->
                viewModel.addOnlineToPlaylist(item, playlist.id, playlist.name, onShowMessage)
                remoteTrackForPlaylist = null
            },
            onCreatePlaylistAndAdd = { name, desc ->
                viewModel.createPlaylistAndAddOnline(name, desc, item, onShowMessage)
                remoteTrackForPlaylist = null
            }
        )
    }
}

@Composable
private fun RemoteShelfBlock(
    title: String,
    subtitle: String?,
    items: List<RemoteSearchResult>,
    keyPrefix: String,
    previewActiveId: String?,
    previewLoadingId: String?,
    isPreviewPlaying: Boolean,
    onPreviewClick: (RemoteSearchResult) -> Unit,
    onQuickEnqueue: (RemoteSearchResult) -> Unit,
    onFormatClick: (RemoteSearchResult) -> Unit,
    onAddToPlaylist: (RemoteSearchResult) -> Unit,
    onToggleFavorite: (RemoteSearchResult) -> Unit,
    onPlayNext: (RemoteSearchResult) -> Unit,
    onAddToQueue: (RemoteSearchResult) -> Unit,
    onStartRadio: (RemoteSearchResult) -> Unit
) {
    Column(modifier = Modifier.padding(top = 18.dp)) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        RemoteRecommendationCarousel(
            items = items,
            keyPrefix = keyPrefix,
            previewActiveId = previewActiveId,
            previewLoadingId = previewLoadingId,
            isPreviewPlaying = isPreviewPlaying,
            onPreviewClick = onPreviewClick,
            onQuickEnqueue = onQuickEnqueue,
            onFormatClick = onFormatClick,
            onAddToPlaylist = onAddToPlaylist,
            onToggleFavorite = onToggleFavorite,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onStartRadio = onStartRadio
        )
    }
}

@Composable
private fun RemoteRecommendationCarousel(
    items: List<RemoteSearchResult>,
    keyPrefix: String,
    previewActiveId: String?,
    previewLoadingId: String?,
    isPreviewPlaying: Boolean,
    onPreviewClick: (RemoteSearchResult) -> Unit,
    onQuickEnqueue: (RemoteSearchResult) -> Unit,
    onFormatClick: (RemoteSearchResult) -> Unit,
    onAddToPlaylist: (RemoteSearchResult) -> Unit,
    onToggleFavorite: (RemoteSearchResult) -> Unit,
    onPlayNext: (RemoteSearchResult) -> Unit,
    onAddToQueue: (RemoteSearchResult) -> Unit,
    onStartRadio: (RemoteSearchResult) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items, key = { "${keyPrefix}_${it.id}" }) { item ->
            RecommendationCard(
                item = item,
                isPreviewPlaying = previewActiveId == item.id && isPreviewPlaying,
                isPreviewLoading = previewLoadingId == item.id,
                onPreviewClick = { onPreviewClick(item) },
                onQuickEnqueue = { onQuickEnqueue(item) },
                onFormatClick = { onFormatClick(item) },
                onAddToPlaylist = { onAddToPlaylist(item) },
                onToggleFavorite = { onToggleFavorite(item) },
                onPlayNext = { onPlayNext(item) },
                onAddToQueue = { onAddToQueue(item) },
                onStartRadio = { onStartRadio(item) }
            )
        }
    }
}

@Composable
private fun ExploreVibeTile(
    card: ExploreVibeCard,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val base = Color(card.colorHex)
    Surface(
        modifier = modifier
            .height(82.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(base, base.copy(alpha = 0.68f))
                    )
                )
                .padding(12.dp),
            contentAlignment = Alignment.BottomStart
        ) {
            Column {
                Text(
                    text = card.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = card.subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RecommendationCard(
    item: RemoteSearchResult,
    isPreviewPlaying: Boolean,
    isPreviewLoading: Boolean,
    onPreviewClick: () -> Unit,
    onQuickEnqueue: () -> Unit,
    onFormatClick: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onStartRadio: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier
            .width(164.dp)
            .clickable(onClick = onPreviewClick)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(modifier = Modifier.size(144.dp)) {
                ArtworkImage(
                    uri = item.thumbnailUrl,
                    contentDescription = item.title,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(10.dp),
                    iconSize = 34.dp
                )

                if (item.durationSeconds > 0L) {
                    Text(
                        text = FormatUtils.formatDurationSec(item.durationSeconds),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Surface(
                    onClick = onPreviewClick,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isPreviewLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(
                                imageVector = if (isPreviewPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = LocalStrings.current.play,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.artist,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            val strings = LocalStrings.current
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onAddToPlaylist,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = strings.addToPlaylistOption,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onFormatClick,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = strings.downloadOfflineOption,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = strings.optionsMenu,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(strings.favoriteAction) },
                            leadingIcon = { Icon(Icons.Rounded.FavoriteBorder, null) },
                            onClick = {
                                menuExpanded = false
                                onToggleFavorite()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.playNextOption) },
                            leadingIcon = { Icon(Icons.Rounded.QueuePlayNext, null) },
                            onClick = {
                                menuExpanded = false
                                onPlayNext()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.addToQueueOption) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, null) },
                            onClick = {
                                menuExpanded = false
                                onAddToQueue()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.startRadioOption) },
                            leadingIcon = { Icon(Icons.Rounded.Radio, null) },
                            onClick = {
                                menuExpanded = false
                                onStartRadio()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.downloadOfflineOption) },
                            leadingIcon = { Icon(Icons.Rounded.Download, null) },
                            onClick = {
                                menuExpanded = false
                                onQuickEnqueue()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickShortcutCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(58.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .background(
                        Brush.linearGradient(
                            listOf(accent, accent.copy(alpha = 0.6f))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Color.White)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.padding(end = 8.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun HorizontalTrackSection(
    title: String,
    tracks: List<Track>,
    onTrackClick: (Int) -> Unit
) {
    Column(modifier = Modifier.padding(top = 18.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(tracks, key = { _, t -> "${title}_${t.id}" }) { index, track ->
                Column(
                    modifier = Modifier
                        .width(142.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onTrackClick(index) }
                ) {
                    ArtworkImage(
                        uri = track.thumbnailUri,
                        contentDescription = track.title,
                        modifier = Modifier.size(142.dp),
                        shape = RoundedCornerShape(12.dp),
                        iconSize = 36.dp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
