package com.wavedroid.app.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wavedroid.app.domain.model.RemoteSearchResult
import com.wavedroid.app.domain.model.toRemoteSearchResult
import com.wavedroid.app.ui.components.ArtworkImage
import com.wavedroid.app.ui.components.CreatePlaylistDialog
import com.wavedroid.app.ui.components.TrackRow
import com.wavedroid.app.ui.i18n.LocalStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    playlistId: String,
    onBack: () -> Unit,
    onDownloadTrack: (RemoteSearchResult) -> Unit = {},
    onShowMessage: (String) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val strings = LocalStrings.current
    val detail by remember(playlistId) { viewModel.observePlaylistDetail(playlistId) }
        .collectAsStateWithLifecycle(initialValue = null)
    val libState by viewModel.uiState.collectAsStateWithLifecycle()

    var filterQuery by remember { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val coverPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.updatePlaylistCover(playlistId, uri) { ok ->
                onShowMessage(if (ok) strings.coverUpdatedMsg else strings.coverUpdateFailedMsg)
            }
        }
    }

    val data = detail

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(data?.playlist?.name ?: strings.playlistDefaultTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.back)
                    }
                },
                actions = {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = strings.optionsMenu)
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(strings.editPlaylistAction) },
                            leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                            onClick = {
                                menuExpanded = false
                                showRenameDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.changeCoverOption) },
                            leadingIcon = { Icon(Icons.Rounded.Image, null) },
                            onClick = {
                                menuExpanded = false
                                coverPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.exportM3uAction) },
                            leadingIcon = { Icon(Icons.Rounded.FileUpload, null) },
                            onClick = {
                                menuExpanded = false
                                viewModel.exportPlaylistM3u(playlistId) { result ->
                                    result.onSuccess { path ->
                                        onShowMessage(path)
                                    }.onFailure { err ->
                                        onShowMessage(err.message ?: strings.coverUpdateFailedMsg)
                                    }
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.deletePlaylistAction, color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error)
                            },
                            onClick = {
                                menuExpanded = false
                                showDeleteConfirm = true
                            }
                        )
                    }
                }
            )
        }
    ) { padding ->
        if (data == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(strings.loadingPlaylist)
            }
        } else {
            val filteredTracks = data.tracks.filter {
                filterQuery.isBlank() ||
                    it.title.contains(filterQuery, ignoreCase = true) ||
                    it.artist.contains(filterQuery, ignoreCase = true)
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        ArtworkImage(
                            uri = data.playlist.coverUri,
                            contentDescription = data.playlist.name,
                            modifier = Modifier.size(168.dp),
                            shape = RoundedCornerShape(18.dp),
                            iconSize = 56.dp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = data.playlist.name,
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        if (data.playlist.description.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = data.playlist.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = strings.songsCountFn(data.tracks.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    viewModel.playTracks(data.tracks, 0, data.playlist.name)
                                },
                                enabled = data.tracks.isNotEmpty(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.play)
                            }

                            OutlinedButton(
                                onClick = {
                                    val shuffled = data.tracks.shuffled()
                                    viewModel.playTracks(shuffled, 0, data.playlist.name)
                                },
                                enabled = data.tracks.isNotEmpty(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.shuffle)
                            }
                        }

                        if (data.tracks.size > 3) {
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = filterQuery,
                                onValueChange = { filterQuery = it },
                                placeholder = { Text(strings.filterInPlaylistHint) },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                if (filteredTracks.isEmpty()) {
                    item {
                        Text(
                            text = strings.emptyPlaylistHint,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                } else {
                    itemsIndexed(filteredTracks, key = { _, t -> "${playlistId}_${t.id}" }) { index, track ->
                        TrackRow(
                            track = track,
                            isPlayingNow = libState.currentPlayingTrackId == track.id,
                            onClick = { viewModel.playTracks(filteredTracks, index, data.playlist.name) },
                            onToggleFavorite = { viewModel.toggleFavorite(track) },
                            onPlayNext = { viewModel.playNext(track) },
                            onAddToQueue = { viewModel.addToQueue(track) },
                            onStartRadio = {
                                viewModel.startLocalRadio(track)
                                onShowMessage(strings.radioStartedMsgFn(track.artist))
                            },
                            onDownloadOffline = if (track.isOnline) {
                                { track.toRemoteSearchResult()?.let(onDownloadTrack) }
                            } else null,
                            onDelete = {
                                viewModel.removeTrackFromPlaylist(playlistId, track.id)
                            },
                            deleteLabel = strings.removeFromPlaylist,
                            trailingExtraContent = if (filterQuery.isBlank() && data.tracks.size > 1) {
                                {
                                    Row {
                                        if (index > 0) {
                                            IconButton(
                                                onClick = { viewModel.moveTrackInPlaylist(playlistId, index, index - 1) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.ArrowUpward,
                                                    contentDescription = strings.moveUp,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        if (index < data.tracks.lastIndex) {
                                            IconButton(
                                                onClick = { viewModel.moveTrackInPlaylist(playlistId, index, index + 1) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.ArrowDownward,
                                                    contentDescription = strings.moveDown,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            } else null
                        )
                    }
                }
            }
        }
    }

    if (showRenameDialog && data != null) {
        CreatePlaylistDialog(
            title = strings.editPlaylistAction,
            initialName = data.playlist.name,
            initialDescription = data.playlist.description,
            confirmLabel = strings.save,
            onDismiss = { showRenameDialog = false },
            onConfirm = { name, desc ->
                viewModel.renamePlaylist(playlistId, name, desc)
                showRenameDialog = false
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(strings.deletePlaylistConfirmTitle) },
            text = { Text(strings.deletePlaylistConfirmBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deletePlaylist(playlistId) {
                            onBack()
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(strings.delete)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}
