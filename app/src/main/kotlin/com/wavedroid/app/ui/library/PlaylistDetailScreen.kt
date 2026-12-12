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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    playlistId: String,
    onBack: () -> Unit,
    onDownloadTrack: (RemoteSearchResult) -> Unit = {},
    onShowMessage: (String) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel()
) {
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
                onShowMessage(if (ok) "Liste kapağı güncellendi" else "Kapak güncellenemedi")
            }
        }
    }

    val data = detail

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(data?.playlist?.name ?: "Çalma Listesi") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Geri")
                    }
                },
                actions = {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Menü")
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Listeyi Düzenle") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                            onClick = {
                                menuExpanded = false
                                showRenameDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Kapak Fotoğrafını Değiştir") },
                            leadingIcon = { Icon(Icons.Rounded.Image, null) },
                            onClick = {
                                menuExpanded = false
                                coverPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("M3U Olarak Dışa Aktar") },
                            leadingIcon = { Icon(Icons.Rounded.FileUpload, null) },
                            onClick = {
                                menuExpanded = false
                                viewModel.exportPlaylistM3u(playlistId) { result ->
                                    result.onSuccess { path ->
                                        onShowMessage("Dışa aktarıldı: $path")
                                    }.onFailure { err ->
                                        onShowMessage(err.message ?: "Dışa aktarılamadı")
                                    }
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Listeyi Sil", color = MaterialTheme.colorScheme.error) },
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
                Text("Çalma listesi yükleniyor...")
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
                            text = "${data.tracks.size} şarkı",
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
                                Text("Çal")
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
                                Text("Karıştır")
                            }
                        }

                        if (data.tracks.size > 3) {
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = filterQuery,
                                onValueChange = { filterQuery = it },
                                placeholder = { Text("Bu listede ara...") },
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
                            text = "Bu listede henüz şarkı yok. Kitaplık'taki şarkı menüsünden (⋮) veya indirme sırasında format seçme ekranından ekleyebilirsiniz.",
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
                                onShowMessage("${track.artist} radyosu başlatıldı")
                            },
                            onDownloadOffline = if (track.isOnline) {
                                { track.toRemoteSearchResult()?.let(onDownloadTrack) }
                            } else null,
                            onDelete = {
                                viewModel.removeTrackFromPlaylist(playlistId, track.id)
                                onShowMessage("Listeden çıkarıldı")
                            },
                            deleteLabel = "Listeden Çıkar",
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
                                                    contentDescription = "Yukarı",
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
                                                    contentDescription = "Aşağı",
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
            title = "Çalma Listesini Düzenle",
            initialName = data.playlist.name,
            initialDescription = data.playlist.description,
            confirmLabel = "Kaydet",
            onDismiss = { showRenameDialog = false },
            onConfirm = { name, desc ->
                viewModel.renamePlaylist(playlistId, name, desc)
                showRenameDialog = false
                onShowMessage("Liste güncellendi")
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Çalma Listesini Sil") },
            text = { Text("\"${data?.playlist?.name.orEmpty()}\" silinecek. Şarkı dosyaları cihazınızda kalmaya devam edecek.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deletePlaylist(playlistId) {
                            onShowMessage("Çalma listesi silindi")
                            onBack()
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Sil")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("İptal")
                }
            }
        )
    }
}
