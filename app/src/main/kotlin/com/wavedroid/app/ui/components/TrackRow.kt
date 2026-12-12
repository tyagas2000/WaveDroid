package com.wavedroid.app.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wavedroid.app.domain.model.Track
import com.wavedroid.app.ui.i18n.LocalStrings
import com.wavedroid.app.util.FormatUtils

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRow(
    track: Track,
    isPlayingNow: Boolean = false,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onToggleFavorite: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onStartRadio: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onEditMetadata: (() -> Unit)? = null,
    onChangeCover: (() -> Unit)? = null,
    onEditLyrics: (() -> Unit)? = null,
    onTrimOrRingtone: (() -> Unit)? = null,
    onDownloadOffline: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    deleteLabel: String? = null,
    trailingExtraContent: (@Composable () -> Unit)? = null
) {
    val strings = LocalStrings.current
    val resolvedDeleteLabel = deleteLabel ?: strings.delete
    var menuExpanded by remember { mutableStateOf(false) }

    val rowBackground = when {
        isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
        isPlayingNow -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        else -> Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(rowBackground)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSelectionMode) {
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onClick() },
                modifier = Modifier.padding(end = 6.dp)
            )
        }

        Box(contentAlignment = Alignment.Center) {
            ArtworkImage(
                uri = track.thumbnailUri,
                contentDescription = track.title,
                modifier = Modifier.size(52.dp)
            )
            if (isPlayingNow) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = strings.playingNow,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (isPlayingNow) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (isPlayingNow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val details = buildList {
                add(track.artist)
                if (track.durationMs > 0L) add(FormatUtils.formatDurationMs(track.durationMs))
                if (track.formatLabel.isNotBlank()) add(track.formatLabel)
                if (track.fileSizeBytes > 0L) add(FormatUtils.formatFileSize(track.fileSizeBytes))
            }.joinToString(" • ")

            Text(
                text = details,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!isSelectionMode) {
            if (trailingExtraContent != null) {
                trailingExtraContent()
            }

            if (track.isOnline && onDownloadOffline != null) {
                IconButton(
                    onClick = onDownloadOffline,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = strings.downloadOfflineOption,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (onToggleFavorite != null) {
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = strings.favoriteAction,
                        tint = if (track.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            val hasMenu = onPlayNext != null || onAddToQueue != null || onStartRadio != null ||
                onAddToPlaylist != null || onEditMetadata != null || onChangeCover != null ||
                onEditLyrics != null || onTrimOrRingtone != null || onDelete != null

            if (hasMenu) {
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = strings.optionsMenu,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        onPlayNext?.let {
                            DropdownMenuItem(
                                text = { Text(strings.playNextOption) },
                                leadingIcon = { Icon(Icons.Rounded.QueuePlayNext, null) },
                                onClick = {
                                    menuExpanded = false
                                    it()
                                }
                            )
                        }
                        onAddToQueue?.let {
                            DropdownMenuItem(
                                text = { Text(strings.addToQueueOption) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, null) },
                                onClick = {
                                    menuExpanded = false
                                    it()
                                }
                            )
                        }
                        onStartRadio?.let {
                            DropdownMenuItem(
                                text = { Text(strings.startRadioOption) },
                                leadingIcon = { Icon(Icons.Rounded.Radio, null) },
                                onClick = {
                                    menuExpanded = false
                                    it()
                                }
                            )
                        }
                        onAddToPlaylist?.let {
                            DropdownMenuItem(
                                text = { Text(strings.addToPlaylistOption) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null) },
                                onClick = {
                                    menuExpanded = false
                                    it()
                                }
                            )
                        }
                        onEditMetadata?.let {
                            DropdownMenuItem(
                                text = { Text(strings.editMetadataOption) },
                                leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                onClick = {
                                    menuExpanded = false
                                    it()
                                }
                            )
                        }
                        onChangeCover?.let {
                            DropdownMenuItem(
                                text = { Text(strings.changeCoverOption) },
                                leadingIcon = { Icon(Icons.Rounded.Image, null) },
                                onClick = {
                                    menuExpanded = false
                                    it()
                                }
                            )
                        }
                        onEditLyrics?.let {
                            DropdownMenuItem(
                                text = { Text(strings.lyricsOption) },
                                leadingIcon = { Icon(Icons.Rounded.Lyrics, null) },
                                onClick = {
                                    menuExpanded = false
                                    it()
                                }
                            )
                        }
                        onTrimOrRingtone?.let {
                            DropdownMenuItem(
                                text = { Text(strings.trimRingtoneOption) },
                                leadingIcon = { Icon(Icons.Rounded.ContentCut, null) },
                                onClick = {
                                    menuExpanded = false
                                    it()
                                }
                            )
                        }
                        onDelete?.let {
                            DropdownMenuItem(
                                text = { Text(resolvedDeleteLabel, color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    it()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
