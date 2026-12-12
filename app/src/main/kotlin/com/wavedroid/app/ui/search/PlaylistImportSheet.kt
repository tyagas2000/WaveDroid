package com.wavedroid.app.ui.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wavedroid.app.domain.model.AudioFormat
import com.wavedroid.app.domain.model.RemotePlaylistInfo
import com.wavedroid.app.domain.model.RemoteSearchResult
import com.wavedroid.app.ui.components.ArtworkImage
import com.wavedroid.app.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlaylistImportSheet(
    playlistInfo: RemotePlaylistInfo,
    defaultFormat: AudioFormat,
    defaultBitrate: Int,
    onDismiss: () -> Unit,
    onPlayOnline: (selectedItems: List<RemoteSearchResult>) -> Unit = {},
    onSaveOnlinePlaylist: (selectedItems: List<RemoteSearchResult>, playlistName: String) -> Unit = { _, _ -> },
    onEnqueuePlaylist: (
        selectedItems: List<RemoteSearchResult>,
        format: AudioFormat,
        bitrateKbps: Int,
        createPlaylistName: String?
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selectedMap = remember(playlistInfo) {
        mutableStateMapOf<String, Boolean>().apply {
            playlistInfo.items.forEach { put(it.id, true) }
        }
    }
    var selectedFormat by remember { mutableStateOf(defaultFormat) }
    var selectedBitrate by remember { mutableIntStateOf(defaultBitrate) }
    var localPlaylistName by remember(playlistInfo) { mutableStateOf(playlistInfo.title) }
    var showOfflineOptions by remember { mutableStateOf(false) }

    val selectedItems = playlistInfo.items.filter { selectedMap[it.id] == true }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Çalma Listesi İçe Aktar",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "${playlistInfo.title} • ${playlistInfo.items.size} şarkı",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FilledTonalIconButton(
                    onClick = { showOfflineOptions = !showOfflineOptions },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = "Çevrimdışı İndirme Seçenekleri",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = localPlaylistName,
                onValueChange = { localPlaylistName = it },
                label = { Text("Çalma listesi adı") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            AnimatedVisibility(visible = showOfflineOptions) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Çevrimdışı İndirme Formatı",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AudioFormat.entries.forEach { fmt ->
                                FilterChip(
                                    selected = selectedFormat == fmt,
                                    onClick = { selectedFormat = fmt },
                                    label = { Text(fmt.displayName) }
                                )
                            }
                        }

                        if (selectedFormat == AudioFormat.MP3) {
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(128, 192, 320).forEach { kbps ->
                                    FilterChip(
                                        selected = selectedBitrate == kbps,
                                        onClick = { selectedBitrate = kbps },
                                        label = { Text("$kbps kbps") }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                onEnqueuePlaylist(
                                    selectedItems,
                                    selectedFormat,
                                    selectedBitrate,
                                    localPlaylistName
                                )
                            },
                            enabled = selectedItems.isNotEmpty(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Çevrimdışı İndir (${selectedItems.size})")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${selectedItems.size} / ${playlistInfo.items.size} seçili",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Row {
                    TextButton(onClick = {
                        playlistInfo.items.forEach { selectedMap[it.id] = true }
                    }) {
                        Text("Tümünü Seç")
                    }
                    TextButton(onClick = {
                        playlistInfo.items.forEach { selectedMap[it.id] = false }
                    }) {
                        Text("Temizle")
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(playlistInfo.items, key = { it.id }) { item ->
                    val checked = selectedMap[item.id] == true
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedMap[item.id] = !checked }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { selectedMap[item.id] = it }
                        )
                        ArtworkImage(
                            uri = item.thumbnailUrl,
                            contentDescription = item.title,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.artist} • ${FormatUtils.formatDurationSec(item.durationSeconds)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onPlayOnline(selectedItems) },
                    enabled = selectedItems.isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Hemen Dinle")
                }

                Button(
                    onClick = { onSaveOnlinePlaylist(selectedItems, localPlaylistName) },
                    enabled = selectedItems.isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Listeye Kaydet (${selectedItems.size})")
                }
            }
        }
    }
}
