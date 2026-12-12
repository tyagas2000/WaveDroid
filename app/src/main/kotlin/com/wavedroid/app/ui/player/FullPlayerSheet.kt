package com.wavedroid.app.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.wavedroid.app.domain.model.EqualizerState
import com.wavedroid.app.domain.model.PlayerUiState
import com.wavedroid.app.domain.model.Playlist
import com.wavedroid.app.domain.model.RemoteSearchResult
import com.wavedroid.app.domain.model.RepeatMode
import com.wavedroid.app.ui.components.AddToPlaylistSheet
import com.wavedroid.app.ui.components.ArtworkImage
import com.wavedroid.app.ui.i18n.LocalStrings
import com.wavedroid.app.ui.theme.rememberDominantAlbumColors
import com.wavedroid.app.util.FormatUtils
import kotlin.math.roundToInt

@Composable
fun FullPlayerSheet(
    state: PlayerUiState,
    equalizerState: EqualizerState,
    playlists: List<Playlist>,
    adaptivePlayerColors: Boolean = true,
    isFetchingLyrics: Boolean = false,
    onClose: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: (Playlist) -> Unit,
    onCreatePlaylistAndAdd: (String, String) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onPlayAtQueueIndex: (Int) -> Unit,
    onToggleAutoQueue: (Boolean) -> Unit = {},
    onToggleEqualizer: (Boolean) -> Unit,
    onSelectEqualizerPreset: (Int) -> Unit,
    onSetEqualizerBand: (Int, Int) -> Unit,
    onToggleBassBoost: (Boolean) -> Unit = {},
    onBassBoostStrength: (Int) -> Unit = {},
    onToggleVirtualizer: (Boolean) -> Unit = {},
    onVirtualizerStrength: (Int) -> Unit = {},
    onToggleLoudness: (Boolean) -> Unit = {},
    onLoudnessGain: (Int) -> Unit = {},
    onSelectSleepMinutes: (Int) -> Unit,
    onSelectSleepEndOfTrack: () -> Unit,
    onCancelSleepTimer: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onSaveLyrics: (trackId: String, lyrics: String) -> Unit,
    onFetchLyrics: (com.wavedroid.app.domain.model.Track) -> Unit = {},
    onDownloadPreview: (RemoteSearchResult) -> Unit
) {
    val strings = LocalStrings.current
    val track = state.currentTrack ?: return
    val fallbackTop = MaterialTheme.colorScheme.primaryContainer
    val fallbackMid = MaterialTheme.colorScheme.surface
    val albumColors = rememberDominantAlbumColors(
        artworkUri = track.thumbnailUri,
        enabled = adaptivePlayerColors,
        fallbackTop = fallbackTop,
        fallbackMid = fallbackMid
    )
    val animatedTopColor by animateColorAsState(
        targetValue = albumColors.topColor,
        animationSpec = tween(durationMillis = 650),
        label = "player_bg_top"
    )
    val animatedMidColor by animateColorAsState(
        targetValue = albumColors.midColor,
        animationSpec = tween(durationMillis = 650),
        label = "player_bg_mid"
    )

    var showQueue by remember { mutableStateOf(false) }
    var showEqualizer by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }
    var showAddToPlaylist by remember { mutableStateOf(false) }

    var isSeeking by remember { mutableStateOf(false) }
    var seekSliderValue by remember { mutableFloatStateOf(0f) }
    var coverDragX by remember { mutableFloatStateOf(0f) }

    val durationMs = state.durationMs.coerceAtLeast(1L)
    val currentPosMs = if (isSeeking) seekSliderValue.toLong() else state.positionMs.coerceIn(0L, durationMs)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.Transparent
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            animatedTopColor.copy(alpha = 0.95f),
                            animatedMidColor.copy(alpha = 0.85f),
                            Color(0xFF0A090D)
                        )
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = strings.minimizePlayer,
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (state.isPreviewMode) strings.onlineBadge else strings.playingNow.uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                    Text(
                        text = state.contextLabel,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(onClick = { showQueue = true }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = strings.queueLabel,
                        tint = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.weight(0.6f))

            // Swipeable Artwork
            ArtworkImage(
                uri = track.thumbnailUri,
                contentDescription = track.title,
                shape = RoundedCornerShape(22.dp),
                iconSize = 72.dp,
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .aspectRatio(1f)
                    .offset { IntOffset(coverDragX.roundToInt(), 0) }
                    .shadow(20.dp, RoundedCornerShape(22.dp))
                    .pointerInput(track.id) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                when {
                                    coverDragX <= -100f -> onSkipNext()
                                    coverDragX >= 100f -> onSkipPrevious()
                                }
                                coverDragX = 0f
                            },
                            onDragCancel = { coverDragX = 0f },
                            onHorizontalDrag = { _, delta ->
                                coverDragX = (coverDragX + delta).coerceIn(-180f, 180f)
                            }
                        )
                    }
            )

            Spacer(modifier = Modifier.weight(0.7f))

            // Title, artist, favorite / playlist / download
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee()
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = buildString {
                            append(track.artist)
                            if (track.formatLabel.isNotBlank()) {
                                append(" • ")
                                append(track.formatLabel)
                            }
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (state.isPreviewMode && state.previewRemoteTrack != null) {
                    IconButton(onClick = { onDownloadPreview(state.previewRemoteTrack) }) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = strings.downloadOfflineOption,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                IconButton(onClick = { showAddToPlaylist = true }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = strings.addToPlaylistOption,
                        tint = Color.White
                    )
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = strings.favoriteAction,
                        tint = if (track.isFavorite) MaterialTheme.colorScheme.primary else Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Seekbar
            Slider(
                value = currentPosMs.toFloat(),
                onValueChange = {
                    isSeeking = true
                    seekSliderValue = it
                },
                onValueChangeFinished = {
                    onSeekTo(seekSliderValue.toLong())
                    isSeeking = false
                },
                valueRange = 0f..durationMs.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = FormatUtils.formatDurationMs(currentPosMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.72f)
                )
                Text(
                    text = FormatUtils.formatDurationMs(durationMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.72f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Primary playback controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = strings.shuffle,
                        tint = if (state.shuffleEnabled) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(24.dp)
                    )
                }

                IconButton(onClick = onSkipPrevious, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = strings.previous,
                        tint = Color.White,
                        modifier = Modifier.size(38.dp)
                    )
                }

                Surface(
                    onClick = onTogglePlayPause,
                    shape = CircleShape,
                    color = Color.White,
                    modifier = Modifier.size(68.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (state.isBuffering) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                strokeWidth = 3.dp,
                                color = Color.Black
                            )
                        } else {
                            Icon(
                                imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (state.isPlaying) strings.pause else strings.play,
                                tint = Color.Black,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                }

                IconButton(onClick = onSkipNext, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = strings.next,
                        tint = Color.White,
                        modifier = Modifier.size(38.dp)
                    )
                }

                IconButton(onClick = onCycleRepeat) {
                    val repeatIcon = when (state.repeatMode) {
                        RepeatMode.ONE -> Icons.Rounded.RepeatOne
                        else -> Icons.Rounded.Repeat
                    }
                    val repeatTint = if (state.repeatMode != RepeatMode.OFF) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color.White.copy(alpha = 0.78f)
                    }
                    Icon(
                        imageVector = repeatIcon,
                        contentDescription = null,
                        tint = repeatTint,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Secondary tool bar: Lyrics, Equalizer, Sleep Timer / Speed, Queue
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(vertical = 6.dp, horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlayerToolButton(
                    icon = Icons.Rounded.Lyrics,
                    label = strings.lyricsLabel,
                    tint = if (!track.lyrics.isNullOrBlank()) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.85f),
                    enabled = true,
                    onClick = { showLyrics = true }
                )
                PlayerToolButton(
                    icon = Icons.Rounded.Equalizer,
                    label = strings.equalizerLabel,
                    tint = if (equalizerState.enabled) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.85f),
                    enabled = true,
                    onClick = { showEqualizer = true }
                )
                PlayerToolButton(
                    icon = Icons.Rounded.Timer,
                    label = strings.sleepLabel,
                    tint = if (state.sleepTimerRemainingMs != null || state.sleepTimerEndOfTrack || state.playbackSpeed != 1.0f) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color.White.copy(alpha = 0.85f)
                    },
                    enabled = true,
                    onClick = { showSleepTimer = true }
                )
                PlayerToolButton(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    label = strings.queueLabel,
                    tint = Color.White.copy(alpha = 0.85f),
                    enabled = true,
                    onClick = { showQueue = true }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showQueue) {
        QueueSheet(
            queue = state.queue,
            currentIndex = state.currentQueueIndex,
            contextLabel = state.contextLabel,
            autoQueueEnabled = state.autoQueueEnabled,
            onToggleAutoQueue = onToggleAutoQueue,
            onDismiss = { showQueue = false },
            onPlayAt = onPlayAtQueueIndex,
            onMoveItem = onMoveQueueItem,
            onRemoveItem = onRemoveQueueItem
        )
    }

    if (showEqualizer) {
        EqualizerSheet(
            state = equalizerState,
            onDismiss = { showEqualizer = false },
            onToggleEnabled = onToggleEqualizer,
            onSelectPreset = onSelectEqualizerPreset,
            onBandLevelChange = onSetEqualizerBand,
            onToggleBassBoost = onToggleBassBoost,
            onBassBoostStrength = onBassBoostStrength,
            onToggleVirtualizer = onToggleVirtualizer,
            onVirtualizerStrength = onVirtualizerStrength,
            onToggleLoudness = onToggleLoudness,
            onLoudnessGain = onLoudnessGain
        )
    }

    if (showSleepTimer) {
        SleepTimerSheet(
            remainingMs = state.sleepTimerRemainingMs,
            endOfTrack = state.sleepTimerEndOfTrack,
            playbackSpeed = state.playbackSpeed,
            onDismiss = { showSleepTimer = false },
            onSelectMinutes = onSelectSleepMinutes,
            onSelectEndOfTrack = onSelectSleepEndOfTrack,
            onCancelTimer = onCancelSleepTimer,
            onSpeedChange = onSpeedChange
        )
    }

    if (showLyrics) {
        LyricsSheet(
            track = track,
            currentPositionMs = state.positionMs,
            isFetching = isFetchingLyrics,
            onDismiss = { showLyrics = false },
            onSaveLyrics = { text -> onSaveLyrics(track.id, text) },
            onFetchLyrics = { onFetchLyrics(track) },
            onSeekTo = onSeekTo
        )
    }

    if (showAddToPlaylist) {
        AddToPlaylistSheet(
            playlists = playlists,
            trackTitle = track.title,
            onDismiss = { showAddToPlaylist = false },
            onSelectPlaylist = { playlist ->
                onAddToPlaylist(playlist)
                showAddToPlaylist = false
            },
            onCreatePlaylistAndAdd = { name, desc ->
                onCreatePlaylistAndAdd(name, desc)
                showAddToPlaylist = false
            }
        )
    }
}

@Composable
private fun PlayerToolButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val effectiveTint = if (enabled) tint else tint.copy(alpha = 0.35f)
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = effectiveTint,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = effectiveTint
        )
    }
}
