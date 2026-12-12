package com.wavedroid.app.ui.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wavedroid.app.domain.model.RemoteSearchResult
import com.wavedroid.app.downloader.SearchContentFilter
import com.wavedroid.app.downloader.SearchDurationFilter
import com.wavedroid.app.downloader.SearchSortOrder
import com.wavedroid.app.ui.components.AddToPlaylistSheet
import com.wavedroid.app.ui.components.ArtworkImage
import com.wavedroid.app.ui.i18n.LocalStrings
import com.wavedroid.app.util.FormatUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    onOpenDownloads: () -> Unit,
    onOpenRecognizer: () -> Unit = {},
    viewModel: SearchViewModel = hiltViewModel()
) {
    val strings = LocalStrings.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val activeDownloads by viewModel.activeDownloadsCount.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val prefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val keyboardController = LocalSoftwareKeyboardController.current

    var showAdvancedFilters by remember { mutableStateOf(false) }
    var trackForPlaylist by remember { mutableStateOf<RemoteSearchResult?>(null) }

    val hasActiveExtraFilter =
        state.durationFilter != SearchDurationFilter.ANY ||
            state.sortOrder != SearchSortOrder.RELEVANCE ||
            state.contentFilter != SearchContentFilter.ALL

    Column(modifier = Modifier.fillMaxSize()) {
        // Header + Queue Shortcut
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.searchTitle,
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = strings.searchSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onOpenRecognizer) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = strings.songRecognitionShortcut,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onOpenDownloads) {
                    BadgedBox(
                        badge = {
                            if (activeDownloads > 0) {
                                Badge { Text("$activeDownloads") }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = strings.downloadQueueTitle
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::onQueryChange,
            placeholder = { Text(strings.searchFieldHint) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = strings.clear)
                        }
                    }
                    IconButton(onClick = {
                        keyboardController?.hide()
                        viewModel.executeSearch()
                    }) {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = strings.searchTab,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    keyboardController?.hide()
                    viewModel.executeSearch()
                }
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )

        // Filter & Sort Chip Row
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = showAdvancedFilters || state.durationFilter != SearchDurationFilter.ANY || state.sortOrder != SearchSortOrder.RELEVANCE,
                    onClick = { showAdvancedFilters = !showAdvancedFilters },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.FilterList,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(strings.filterAndSort) }
                )
            }
            items(SearchContentFilter.entries) { filter ->
                FilterChip(
                    selected = state.contentFilter == filter,
                    onClick = { viewModel.setContentFilter(filter) },
                    label = { Text(filter.localizedLabel(strings.isEnglish)) }
                )
            }
        }

        AnimatedVisibility(visible = showAdvancedFilters) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.durationFilterLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (hasActiveExtraFilter) {
                            TextButton(onClick = viewModel::resetFilters) {
                                Text(strings.reset)
                            }
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SearchDurationFilter.entries.forEach { dur ->
                            FilterChip(
                                selected = state.durationFilter == dur,
                                onClick = { viewModel.setDurationFilter(dur) },
                                label = { Text(dur.localizedLabel(strings.isEnglish)) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.sortOrderLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SearchSortOrder.entries.forEach { sort ->
                            FilterChip(
                                selected = state.sortOrder == sort,
                                onClick = { viewModel.setSortOrder(sort) },
                                label = { Text(sort.localizedLabel(strings.isEnglish)) }
                            )
                        }
                    }
                }
            }
        }

        if (state.isSearching) {
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )
        }

        state.errorMessage?.let { err ->
            Text(
                text = err,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (state.rawResults.isNotEmpty() && state.results.isEmpty() && !state.isSearching) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = strings.noFilterMatches,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            OutlinedButton(onClick = viewModel::resetFilters) {
                                Text(strings.resetFilters)
                            }
                        }
                    }
                }
            } else if (state.rawResults.isEmpty() && !state.isSearching) {
                if (recentSearches.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.recentSearchesTitle,
                                style = MaterialTheme.typography.titleMedium
                            )
                            TextButton(onClick = viewModel::clearSearchHistory) {
                                Text(strings.clear)
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            recentSearches.forEach { pastQuery ->
                                InputChip(
                                    selected = false,
                                    onClick = { viewModel.executeSearch(pastQuery) },
                                    label = { Text(pastQuery, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { viewModel.removeSearchHistory(pastQuery) },
                                            modifier = Modifier.size(16.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Close,
                                                contentDescription = strings.remove,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = strings.tipsTitle,
                                style = MaterialTheme.typography.titleMedium
                            )
                            SearchTipRow(
                                icon = Icons.Rounded.PlayArrow,
                                title = strings.tipPlayTitle,
                                description = strings.tipPlayDesc
                            )
                            SearchTipRow(
                                icon = Icons.Rounded.MoreVert,
                                title = strings.tipMenuTitle,
                                description = strings.tipMenuDesc
                            )
                            SearchTipRow(
                                icon = Icons.Rounded.Download,
                                title = strings.tipDownloadTitle,
                                description = strings.tipDownloadDesc
                            )
                            SearchTipRow(
                                icon = Icons.Rounded.FilterList,
                                title = strings.tipFilterTitle,
                                description = strings.tipFilterDesc
                            )
                            SearchTipRow(
                                icon = Icons.Rounded.Link,
                                title = strings.tipLinkTitle,
                                description = strings.tipLinkDesc
                            )
                        }
                    }
                }
            }

            items(state.results, key = { it.id }) { item ->
                val isPreviewActive = playerState.isPreviewMode && playerState.previewRemoteTrack?.id == item.id
                val isPreviewLoading = playerState.previewLoadingId == item.id
                val isPreviewPlaying = isPreviewActive && playerState.isPlaying

                SearchResultCard(
                    item = item,
                    isPreviewActive = isPreviewActive,
                    isPreviewPlaying = isPreviewPlaying,
                    isPreviewLoading = isPreviewLoading,
                    onPreviewClick = { viewModel.previewTrack(item) },
                    onDownloadClick = { viewModel.openFormatSheet(item) },
                    onQuickDownloadClick = { viewModel.quickEnqueue(item) },
                    onAddToPlaylistClick = { trackForPlaylist = item },
                    onToggleFavoriteClick = { viewModel.toggleFavoriteOnline(item) },
                    onPlayNextClick = { viewModel.playNextOnline(item) },
                    onAddToQueueClick = { viewModel.addToQueueOnline(item) },
                    onStartRadioClick = { viewModel.startOnlineRadio(item) }
                )
            }
        }
    }

    trackForPlaylist?.let { item ->
        AddToPlaylistSheet(
            playlists = playlists,
            trackTitle = item.title,
            onDismiss = { trackForPlaylist = null },
            onSelectPlaylist = { playlist ->
                viewModel.addOnlineToPlaylist(item, playlist.id, playlist.name)
                trackForPlaylist = null
            },
            onCreatePlaylistAndAdd = { name, desc ->
                viewModel.createPlaylistAndAddOnline(name, desc, item)
                trackForPlaylist = null
            }
        )
    }

    state.playlistImportInfo?.let { playlistInfo ->
        PlaylistImportSheet(
            playlistInfo = playlistInfo,
            defaultFormat = prefs.defaultFormat,
            defaultBitrate = prefs.defaultBitrate,
            onDismiss = viewModel::dismissPlaylistImport,
            onPlayOnline = { items ->
                viewModel.playOnlinePlaylist(items, playlistInfo.title)
            },
            onSaveOnlinePlaylist = { items, name ->
                viewModel.saveOnlinePlaylist(items, name)
            },
            onEnqueuePlaylist = { items, format, bitrate, localName ->
                viewModel.enqueuePlaylistItems(items, format, bitrate, localName)
            }
        )
    }
}

@Composable
private fun SearchTipRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            Text(
                text = description,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SearchResultCard(
    item: RemoteSearchResult,
    isPreviewActive: Boolean,
    isPreviewPlaying: Boolean,
    isPreviewLoading: Boolean,
    onPreviewClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onQuickDownloadClick: () -> Unit,
    onAddToPlaylistClick: () -> Unit,
    onToggleFavoriteClick: () -> Unit,
    onPlayNextClick: () -> Unit,
    onAddToQueueClick: () -> Unit,
    onStartRadioClick: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isPreviewActive) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPreviewClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.Center) {
                ArtworkImage(
                    uri = item.thumbnailUrl,
                    contentDescription = item.title,
                    modifier = Modifier.size(64.dp),
                    shape = RoundedCornerShape(10.dp)
                )
                if (isPreviewLoading) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = 0.52f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    }
                } else if (isPreviewActive) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = 0.48f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPreviewPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Önizle",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                if (item.durationSeconds > 0L) {
                    Text(
                        text = FormatUtils.formatDurationSec(item.durationSeconds),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isPreviewActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = buildString {
                    append(item.artist)
                    val views = FormatUtils.formatViewCount(item.viewCount)
                    if (views.isNotBlank()) {
                        append(" • ")
                        append(views)
                    }
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            val strings = LocalStrings.current
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onDownloadClick,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = strings.downloadOfflineOption,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = strings.optionsMenu,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(strings.addToPlaylistOption) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null) },
                            onClick = {
                                menuExpanded = false
                                onAddToPlaylistClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.favoriteAction) },
                            leadingIcon = { Icon(Icons.Rounded.FavoriteBorder, null) },
                            onClick = {
                                menuExpanded = false
                                onToggleFavoriteClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.playNextOption) },
                            leadingIcon = { Icon(Icons.Rounded.QueuePlayNext, null) },
                            onClick = {
                                menuExpanded = false
                                onPlayNextClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.addToQueueOption) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, null) },
                            onClick = {
                                menuExpanded = false
                                onAddToQueueClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.startRadioOption) },
                            leadingIcon = { Icon(Icons.Rounded.Radio, null) },
                            onClick = {
                                menuExpanded = false
                                onStartRadioClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.downloadOfflineOption) },
                            leadingIcon = { Icon(Icons.Rounded.Download, null) },
                            onClick = {
                                menuExpanded = false
                                onQuickDownloadClick()
                            }
                        )
                    }
                }
            }
        }
    }
}
