package com.wavedroid.app.ui.library

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wavedroid.app.domain.model.Playlist
import com.wavedroid.app.domain.model.RemoteSearchResult
import com.wavedroid.app.domain.model.Track
import com.wavedroid.app.domain.model.toRemoteSearchResult
import com.wavedroid.app.ui.components.AddToPlaylistSheet
import com.wavedroid.app.ui.components.ArtworkImage
import com.wavedroid.app.ui.components.AudioTrimSheet
import com.wavedroid.app.ui.components.CreatePlaylistDialog
import com.wavedroid.app.ui.components.EditTrackMetadataDialog
import com.wavedroid.app.ui.components.TrackRow
import com.wavedroid.app.ui.i18n.LocalStrings
import com.wavedroid.app.ui.player.LyricsSheet

@Composable
fun LibraryScreen(
    initialFilter: LibraryFilter? = null,
    onOpenPlaylist: (String) -> Unit,
    onDownloadTrack: (RemoteSearchResult) -> Unit = {},
    onShowMessage: (String) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val strings = LocalStrings.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isTrimBusy by viewModel.isTrimBusy.collectAsStateWithLifecycle()
    val isFetchingLyrics by viewModel.isFetchingLyrics.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(initialFilter) {
        initialFilter?.let { viewModel.setFilter(it) }
    }

    var showCreatePlaylist by remember { mutableStateOf(false) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var trackForPlaylist by remember { mutableStateOf<Track?>(null) }
    var tracksForBatchPlaylist by remember { mutableStateOf<List<Track>?>(null) }
    var trackForMetadata by remember { mutableStateOf<Track?>(null) }
    var trackForLyrics by remember { mutableStateOf<Track?>(null) }
    var trackForTrim by remember { mutableStateOf<Track?>(null) }
    var trackToDelete by remember { mutableStateOf<Track?>(null) }
    var tracksToDeleteBatch by remember { mutableStateOf<List<Track>?>(null) }
    var trackForCoverPick by remember { mutableStateOf<Track?>(null) }

    var isSelectionMode by remember { mutableStateOf(false) }
    val selectedIds = remember { mutableStateListOf<String>() }

    fun toggleSelect(trackId: String) {
        if (selectedIds.contains(trackId)) {
            selectedIds.remove(trackId)
            if (selectedIds.isEmpty()) isSelectionMode = false
        } else {
            selectedIds.add(trackId)
        }
    }

    fun exitSelectionMode() {
        isSelectionMode = false
        selectedIds.clear()
    }

    BackHandler(enabled = isSelectionMode) {
        exitSelectionMode()
    }

    val coverPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val target = trackForCoverPick
        trackForCoverPick = null
        if (uri != null && target != null) {
            viewModel.updateTrackCover(target.id, uri) { success ->
                onShowMessage(if (success) strings.coverUpdatedMsg else strings.coverUpdateFailedMsg)
            }
        }
    }

    val visibleSelectionPool = when (state.filter) {
        LibraryFilter.FAVORITES -> state.favoriteTracks
        else -> state.tracks
    }

    Scaffold(
        floatingActionButton = {
            if (!isSelectionMode) {
                FloatingActionButton(
                    onClick = { showCreatePlaylist = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = strings.newPlaylistTitle)
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (isSelectionMode) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { exitSelectionMode() }) {
                                Icon(Icons.Rounded.Close, contentDescription = strings.cancel)
                            }
                            Text(
                                text = strings.selectedCountFn(selectedIds.size),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Row {
                            IconButton(onClick = {
                                val allIds = visibleSelectionPool.map { it.id }
                                if (selectedIds.size == allIds.size) {
                                    selectedIds.clear()
                                } else {
                                    selectedIds.clear()
                                    selectedIds.addAll(allIds)
                                }
                            }) {
                                Icon(Icons.Rounded.SelectAll, contentDescription = strings.selectAll)
                            }
                            IconButton(
                                onClick = {
                                    val chosen = visibleSelectionPool.filter { it.id in selectedIds }
                                    viewModel.addTracksToQueue(chosen)
                                    onShowMessage(strings.addedToQueueMsgFn(strings.songsCountFn(chosen.size)))
                                    exitSelectionMode()
                                },
                                enabled = selectedIds.isNotEmpty()
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = strings.addToQueueOption)
                            }
                            IconButton(
                                onClick = {
                                    tracksForBatchPlaylist = visibleSelectionPool.filter { it.id in selectedIds }
                                },
                                enabled = selectedIds.isNotEmpty()
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = strings.addToPlaylistOption)
                            }
                            IconButton(
                                onClick = {
                                    tracksToDeleteBatch = visibleSelectionPool.filter { it.id in selectedIds }
                                },
                                enabled = selectedIds.isNotEmpty()
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = strings.delete,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.libraryTitle,
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (visibleSelectionPool.isNotEmpty()) {
                            IconButton(onClick = { isSelectionMode = true }) {
                                Icon(Icons.Rounded.Checklist, contentDescription = strings.multiSelect)
                            }
                        }
                        Box {
                            IconButton(onClick = { sortMenuExpanded = true }) {
                                Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = strings.sortAction)
                            }
                            DropdownMenu(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false }
                            ) {
                                LibrarySort.entries.forEach { sortOption ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = sortOption.localizedLabel(strings.isEnglish),
                                                color = if (state.sort == sortOption) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        },
                                        onClick = {
                                            sortMenuExpanded = false
                                            viewModel.setSort(sortOption)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::setSearchQuery,
                placeholder = { Text(strings.searchLibraryHint) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = strings.clear)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(LibraryFilter.entries) { filter ->
                    FilterChip(
                        selected = state.filter == filter,
                        onClick = {
                            exitSelectionMode()
                            viewModel.setFilter(filter)
                        },
                        label = { Text(filter.localizedLabel(strings.isEnglish)) }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 84.dp)
            ) {
                if (state.filter == LibraryFilter.ALL || state.filter == LibraryFilter.PLAYLISTS) {
                    item {
                        FavoriteSummaryRow(
                            title = strings.favoritesTitle,
                            subtitle = strings.songsCountFn(state.favoriteTracks.size),
                            onClick = { viewModel.setFilter(LibraryFilter.FAVORITES) }
                        )
                    }

                    if (state.playlists.isNotEmpty()) {
                        item {
                            Text(
                                text = strings.yourPlaylistsCountFn(state.playlists.size),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                        items(state.playlists, key = { "pl_${it.id}" }) { playlist ->
                            PlaylistRow(
                                playlist = playlist,
                                subtitle = strings.songsCountFn(playlist.trackCount),
                                onClick = { onOpenPlaylist(playlist.id) }
                            )
                        }
                    }
                }

                if (state.filter == LibraryFilter.FAVORITES) {
                    if (state.favoriteTracks.isEmpty()) {
                        item {
                            EmptyLibraryHint(strings.noFavoritesYet)
                        }
                    } else {
                        itemsIndexed(state.favoriteTracks, key = { _, t -> "fav_${t.id}" }) { index, track ->
                            TrackRow(
                                track = track,
                                isPlayingNow = state.currentPlayingTrackId == track.id,
                                isSelectionMode = isSelectionMode,
                                isSelected = track.id in selectedIds,
                                onClick = {
                                    if (isSelectionMode) {
                                        toggleSelect(track.id)
                                    } else {
                                        viewModel.playTracks(state.favoriteTracks, index, strings.favoritesTitle)
                                    }
                                },
                                onLongClick = {
                                    isSelectionMode = true
                                    if (!selectedIds.contains(track.id)) selectedIds.add(track.id)
                                },
                                onToggleFavorite = { viewModel.toggleFavorite(track) },
                                onPlayNext = {
                                    viewModel.playNext(track)
                                    onShowMessage(strings.addedNextMsgFn(track.title))
                                },
                                onAddToQueue = {
                                    viewModel.addToQueue(track)
                                    onShowMessage(strings.addedToQueueMsgFn(track.title))
                                },
                                onStartRadio = {
                                    viewModel.startLocalRadio(track)
                                    onShowMessage(strings.radioStartedMsgFn(track.artist))
                                },
                                onAddToPlaylist = { trackForPlaylist = track },
                                onEditMetadata = { trackForMetadata = track },
                                onChangeCover = {
                                    trackForCoverPick = track
                                    coverPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onEditLyrics = { trackForLyrics = track },
                                onTrimOrRingtone = if (!track.isOnline) {
                                    { trackForTrim = track }
                                } else null,
                                onDownloadOffline = if (track.isOnline) {
                                    { track.toRemoteSearchResult()?.let(onDownloadTrack) }
                                } else null,
                                onDelete = { trackToDelete = track },
                                deleteLabel = if (track.isOnline) strings.removeFromLibrary else strings.delete
                            )
                        }
                    }
                }

                if (state.filter == LibraryFilter.ARTISTS) {
                    val artistGroups = state.tracks.groupBy { it.artist }.toList().sortedBy { it.first.lowercase() }
                    if (artistGroups.isEmpty()) {
                        item { EmptyLibraryHint(strings.noTracksForArtist) }
                    } else {
                        items(artistGroups, key = { it.first }) { (artist, artistTracks) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.playTracks(artistTracks, 0, artist) }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Person, contentDescription = null)
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = artist,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = strings.songsCountFn(artistTracks.size),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.filter == LibraryFilter.ALL || state.filter == LibraryFilter.SONGS) {
                    if (state.tracks.isEmpty()) {
                        item {
                            EmptyLibraryHint(strings.emptyLibraryHint)
                        }
                    } else {
                        item {
                            Text(
                                text = strings.songsCountHeaderFn(state.tracks.size),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                        itemsIndexed(state.tracks, key = { _, t -> "song_${t.id}" }) { index, track ->
                            TrackRow(
                                track = track,
                                isPlayingNow = state.currentPlayingTrackId == track.id,
                                isSelectionMode = isSelectionMode,
                                isSelected = track.id in selectedIds,
                                onClick = {
                                    if (isSelectionMode) {
                                        toggleSelect(track.id)
                                    } else {
                                        viewModel.playTracks(state.tracks, index, strings.songsQuick)
                                    }
                                },
                                onLongClick = {
                                    isSelectionMode = true
                                    if (!selectedIds.contains(track.id)) selectedIds.add(track.id)
                                },
                                onToggleFavorite = { viewModel.toggleFavorite(track) },
                                onPlayNext = {
                                    viewModel.playNext(track)
                                    onShowMessage(strings.addedNextMsgFn(track.title))
                                },
                                onAddToQueue = {
                                    viewModel.addToQueue(track)
                                    onShowMessage(strings.addedToQueueMsgFn(track.title))
                                },
                                onStartRadio = {
                                    viewModel.startLocalRadio(track)
                                    onShowMessage(strings.radioStartedMsgFn(track.artist))
                                },
                                onAddToPlaylist = { trackForPlaylist = track },
                                onEditMetadata = { trackForMetadata = track },
                                onChangeCover = {
                                    trackForCoverPick = track
                                    coverPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onEditLyrics = { trackForLyrics = track },
                                onTrimOrRingtone = if (!track.isOnline) {
                                    { trackForTrim = track }
                                } else null,
                                onDownloadOffline = if (track.isOnline) {
                                    { track.toRemoteSearchResult()?.let(onDownloadTrack) }
                                } else null,
                                onDelete = { trackToDelete = track },
                                deleteLabel = if (track.isOnline) strings.removeFromLibrary else strings.delete
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylist) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylist = false },
            onConfirm = { name, desc ->
                showCreatePlaylist = false
                viewModel.createPlaylist(name, desc)
                onShowMessage("\"$name\" oluşturuldu")
            }
        )
    }

    trackForPlaylist?.let { track ->
        AddToPlaylistSheet(
            playlists = state.playlists,
            trackTitle = track.title,
            onDismiss = { trackForPlaylist = null },
            onSelectPlaylist = { playlist ->
                viewModel.addTrackToPlaylist(playlist.id, track.id)
                trackForPlaylist = null
                onShowMessage(strings.addedToPlaylistMsgFn(playlist.name))
            },
            onCreatePlaylistAndAdd = { name, desc ->
                viewModel.createPlaylistAndAddTrack(name, desc, track.id)
                trackForPlaylist = null
                onShowMessage(strings.createdPlaylistWithTrackMsgFn(name))
            }
        )
    }

    tracksForBatchPlaylist?.let { batch ->
        AddToPlaylistSheet(
            playlists = state.playlists,
            trackTitle = strings.selectedCountFn(batch.size),
            onDismiss = { tracksForBatchPlaylist = null },
            onSelectPlaylist = { playlist ->
                viewModel.addTracksToPlaylist(playlist.id, batch.map { it.id })
                tracksForBatchPlaylist = null
                exitSelectionMode()
                onShowMessage(strings.addedToPlaylistMsgFn(playlist.name))
            },
            onCreatePlaylistAndAdd = { name, desc ->
                viewModel.createPlaylistAndAddTracks(name, desc, batch.map { it.id })
                tracksForBatchPlaylist = null
                exitSelectionMode()
                onShowMessage(strings.createdPlaylistWithTrackMsgFn(name))
            }
        )
    }

    trackForMetadata?.let { track ->
        EditTrackMetadataDialog(
            initialTitle = track.title,
            initialArtist = track.artist,
            initialAlbum = track.album,
            onDismiss = { trackForMetadata = null },
            onConfirm = { title, artist, album ->
                viewModel.updateMetadata(track.id, title, artist, album)
                trackForMetadata = null
                onShowMessage(strings.save)
            }
        )
    }

    trackForLyrics?.let { track ->
        val freshTrack = state.tracks.firstOrNull { it.id == track.id } ?: track
        LyricsSheet(
            track = freshTrack,
            isFetching = isFetchingLyrics,
            onDismiss = { trackForLyrics = null },
            onSaveLyrics = { lyrics ->
                viewModel.updateLyrics(freshTrack.id, lyrics)
                onShowMessage(strings.lyricsSavedMsg)
            },
            onFetchLyrics = {
                viewModel.fetchLyricsForTrack(freshTrack, onShowMessage)
            }
        )
    }

    trackForTrim?.let { track ->
        AudioTrimSheet(
            track = track,
            isBusy = isTrimBusy,
            onDismiss = { if (!isTrimBusy) trackForTrim = null },
            onSaveClip = { startMs, endMs ->
                viewModel.saveTrimmedClip(track, startMs, endMs) { msg ->
                    trackForTrim = null
                    onShowMessage(msg)
                }
            },
            onSetRingtone = { startMs, endMs ->
                viewModel.setAsRingtone(
                    track = track,
                    startMs = startMs,
                    endMs = endMs,
                    onNeedPermission = {
                        onShowMessage("Zil sesi için Sistem Ayarları izni verin ve tekrar deneyin")
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                            )
                        }
                    },
                    onResult = { msg ->
                        trackForTrim = null
                        onShowMessage(msg)
                    }
                )
            }
        )
    }

    trackToDelete?.let { track ->
        AlertDialog(
            onDismissRequest = { trackToDelete = null },
            title = { Text(if (track.isOnline) strings.removeFromLibrary else strings.deleteTrackTitle) },
            text = {
                Text(
                    if (track.isOnline) strings.deleteConfirmOnlineTrack
                    else strings.deleteConfirmTrack
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteTrack(track)
                        trackToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (track.isOnline) strings.remove else strings.delete)
                }
            },
            dismissButton = {
                TextButton(onClick = { trackToDelete = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    tracksToDeleteBatch?.let { batch ->
        AlertDialog(
            onDismissRequest = { tracksToDeleteBatch = null },
            title = { Text(strings.deleteTracksBatchTitleFn(batch.size)) },
            text = { Text(strings.deleteConfirmTrack) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteTracks(batch)
                        tracksToDeleteBatch = null
                        exitSelectionMode()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(strings.delete)
                }
            },
            dismissButton = {
                TextButton(onClick = { tracksToDeleteBatch = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
private fun FavoriteSummaryRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.linearGradient(listOf(Color(0xFF8B0F1A), Color(0xFFC62828)))
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PlaylistRow(
    playlist: Playlist,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtworkImage(
            uri = playlist.coverUri,
            contentDescription = playlist.name,
            modifier = Modifier.size(54.dp),
            shape = RoundedCornerShape(12.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EmptyLibraryHint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp)
    )
}
