package com.wavedroid.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.wavedroid.app.domain.model.RemoteSearchResult
import com.wavedroid.app.downloader.YtDlpParser
import com.wavedroid.app.ui.components.MiniPlayer
import com.wavedroid.app.ui.downloads.DownloadsScreen
import com.wavedroid.app.ui.home.HomeScreen
import com.wavedroid.app.ui.i18n.LocalStrings
import com.wavedroid.app.ui.library.LibraryFilter
import com.wavedroid.app.ui.library.LibraryScreen
import com.wavedroid.app.ui.library.PlaylistDetailScreen
import com.wavedroid.app.ui.player.FullPlayerSheet
import com.wavedroid.app.ui.player.PlayerViewModel
import com.wavedroid.app.ui.search.FormatSelectionSheet
import com.wavedroid.app.ui.search.SearchScreen
import com.wavedroid.app.ui.search.SearchViewModel
import com.wavedroid.app.ui.search.SongRecognizerSheet
import com.wavedroid.app.ui.settings.SettingsScreen
import com.wavedroid.app.ui.stats.StatsScreen
import kotlinx.coroutines.launch

private object Routes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val LIBRARY = "library"
    const val DOWNLOADS = "downloads"
    const val SETTINGS = "settings"
    const val STATS = "stats"
    const val PLAYLIST_DETAIL = "playlist/{playlistId}"
}

@Composable
fun WaveDroidApp(
    sharedUrl: String? = null,
    onConsumeSharedUrl: () -> Unit = {},
    playerViewModel: PlayerViewModel = hiltViewModel(),
    searchViewModel: SearchViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val strings = LocalStrings.current
    val playerState by playerViewModel.playerState.collectAsStateWithLifecycle()
    val adaptivePlayerColors by playerViewModel.adaptivePlayerColors.collectAsStateWithLifecycle()
    val eqState by playerViewModel.equalizerState.collectAsStateWithLifecycle()
    val playlists by playerViewModel.playlists.collectAsStateWithLifecycle()
    val isFetchingLyrics by playerViewModel.isFetchingLyrics.collectAsStateWithLifecycle()
    val searchState by searchViewModel.uiState.collectAsStateWithLifecycle()
    val recognitionState by searchViewModel.recognitionState.collectAsStateWithLifecycle()

    var showFullPlayer by remember { mutableStateOf(false) }
    var showSongRecognizer by remember { mutableStateOf(false) }
    var libraryInitialFilter by remember { mutableStateOf<LibraryFilter?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val showMessage: (String) -> Unit = { msg ->
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(playerState.errorMessage) {
        val msg = playerState.errorMessage ?: return@LaunchedEffect
        if (msg.contains("YouTube Hesabı") || msg.contains("YouTube Account")) {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = strings.goToSettings,
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                showFullPlayer = false
                navController.navigate(Routes.SETTINGS) {
                    launchSingleTop = true
                }
            }
        } else {
            showMessage(msg)
        }
        playerViewModel.clearError()
    }

    LaunchedEffect(searchState.statusFeedback) {
        searchState.statusFeedback?.let { msg ->
            showMessage(msg)
            searchViewModel.consumeFeedback()
        }
    }

    LaunchedEffect(sharedUrl) {
        val incoming = sharedUrl ?: return@LaunchedEffect
        if (YtDlpParser.isPlaylistUrl(incoming)) {
            navController.navigate(Routes.SEARCH) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
            searchViewModel.executeSearch(incoming)
        } else {
            searchViewModel.openFormatSheet(
                RemoteSearchResult(
                    id = incoming,
                    url = incoming,
                    title = strings.sharedLinkTitle,
                    artist = strings.sharedLinkLoading
                )
            )
        }
        onConsumeSharedUrl()
    }

    val topLevelRoutes = setOf(Routes.HOME, Routes.SEARCH, Routes.LIBRARY)
    val showBottomBar = currentRoute in topLevelRoutes

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (playerState.currentTrack != null && !showFullPlayer) {
                        val miniModifier = if (showBottomBar) {
                            Modifier
                        } else {
                            Modifier
                                .navigationBarsPadding()
                                .padding(bottom = 8.dp)
                        }
                        MiniPlayer(
                            state = playerState,
                            onOpenFullPlayer = { showFullPlayer = true },
                            onTogglePlayPause = playerViewModel::togglePlayPause,
                            onSkipNext = playerViewModel::skipToNext,
                            onSkipPrevious = playerViewModel::skipToPrevious,
                            onToggleFavorite = playerViewModel::toggleFavoriteCurrent,
                            onDownloadPreview = {
                                playerState.previewRemoteTrack?.let { remote ->
                                    searchViewModel.openFormatSheet(remote)
                                }
                            },
                            modifier = miniModifier
                        )
                    }

                    if (showBottomBar) {
                        val navItemColors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 3.dp
                        ) {
                            NavigationBarItem(
                                selected = currentRoute == Routes.HOME,
                                onClick = {
                                    navController.navigate(Routes.HOME) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                colors = navItemColors,
                                icon = { Icon(Icons.Rounded.Home, contentDescription = null) },
                                label = { Text(strings.homeTab) }
                            )
                            NavigationBarItem(
                                selected = currentRoute == Routes.SEARCH,
                                onClick = {
                                    navController.navigate(Routes.SEARCH) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                colors = navItemColors,
                                icon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                label = { Text(strings.searchTab) }
                            )
                            NavigationBarItem(
                                selected = currentRoute == Routes.LIBRARY,
                                onClick = {
                                    libraryInitialFilter = null
                                    navController.navigate(Routes.LIBRARY) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                colors = navItemColors,
                                icon = { Icon(Icons.Rounded.LibraryMusic, contentDescription = null) },
                                label = { Text(strings.libraryTab) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        onOpenSearch = {
                            navController.navigate(Routes.SEARCH) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onOpenDownloads = { navController.navigate(Routes.DOWNLOADS) },
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                        onOpenStats = { navController.navigate(Routes.STATS) },
                        onOpenPlaylist = { playlistId ->
                            navController.navigate("playlist/$playlistId")
                        },
                        onOpenFavorites = {
                            libraryInitialFilter = LibraryFilter.FAVORITES
                            navController.navigate(Routes.LIBRARY) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                            }
                        },
                        onOpenAllSongs = {
                            libraryInitialFilter = LibraryFilter.SONGS
                            navController.navigate(Routes.LIBRARY) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                            }
                        },
                        onOpenFormatForRemote = { remote ->
                            searchViewModel.openFormatSheet(remote)
                        },
                        onOpenRecognizer = {
                            playerViewModel.pausePlayback()
                            searchViewModel.resetRecognition()
                            showSongRecognizer = true
                        },
                        onShowMessage = showMessage
                    )
                }

                composable(Routes.SEARCH) {
                    SearchScreen(
                        onOpenDownloads = { navController.navigate(Routes.DOWNLOADS) },
                        onOpenRecognizer = {
                            playerViewModel.pausePlayback()
                            searchViewModel.resetRecognition()
                            showSongRecognizer = true
                        },
                        viewModel = searchViewModel
                    )
                }

                composable(Routes.LIBRARY) {
                    LibraryScreen(
                        initialFilter = libraryInitialFilter,
                        onOpenPlaylist = { playlistId ->
                            navController.navigate("playlist/$playlistId")
                        },
                        onDownloadTrack = { remote ->
                            searchViewModel.openFormatSheet(remote)
                        },
                        onShowMessage = showMessage
                    )
                }

                composable(Routes.DOWNLOADS) {
                    DownloadsScreen(
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenStats = { navController.navigate(Routes.STATS) },
                        onShowMessage = showMessage
                    )
                }

                composable(Routes.STATS) {
                    StatsScreen(
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.PLAYLIST_DETAIL,
                    arguments = listOf(navArgument("playlistId") { type = NavType.StringType })
                ) { backStackEntry ->
                    val playlistId = backStackEntry.arguments?.getString("playlistId").orEmpty()
                    PlaylistDetailScreen(
                        playlistId = playlistId,
                        onBack = { navController.popBackStack() },
                        onDownloadTrack = { remote ->
                            searchViewModel.openFormatSheet(remote)
                        },
                        onShowMessage = showMessage
                    )
                }
            }
        }

        BackHandler(enabled = showFullPlayer && playerState.currentTrack != null) {
            showFullPlayer = false
        }

        AnimatedVisibility(
            visible = showFullPlayer && playerState.currentTrack != null,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it })
        ) {
            FullPlayerSheet(
                state = playerState,
                equalizerState = eqState,
                playlists = playlists,
                adaptivePlayerColors = adaptivePlayerColors,
                isFetchingLyrics = isFetchingLyrics,
                onClose = { showFullPlayer = false },
                onTogglePlayPause = playerViewModel::togglePlayPause,
                onSkipNext = playerViewModel::skipToNext,
                onSkipPrevious = playerViewModel::skipToPrevious,
                onSeekTo = playerViewModel::seekTo,
                onToggleShuffle = playerViewModel::toggleShuffle,
                onCycleRepeat = playerViewModel::cycleRepeatMode,
                onToggleFavorite = playerViewModel::toggleFavoriteCurrent,
                onAddToPlaylist = { playlist ->
                    playerViewModel.addCurrentTrackToPlaylist(playlist.id)
                    showMessage(strings.addedToPlaylistMsgFn(playlist.name))
                },
                onCreatePlaylistAndAdd = { name, desc ->
                    playerViewModel.createPlaylistAndAddCurrent(name, desc)
                    showMessage(strings.createdPlaylistWithTrackMsgFn(name))
                },
                onMoveQueueItem = playerViewModel::moveQueueItem,
                onRemoveQueueItem = playerViewModel::removeFromQueue,
                onPlayAtQueueIndex = playerViewModel::playAtQueueIndex,
                onToggleAutoQueue = playerViewModel::setAutoQueueEnabled,
                onToggleEqualizer = playerViewModel::setEqualizerEnabled,
                onSelectEqualizerPreset = playerViewModel::selectEqualizerPreset,
                onSetEqualizerBand = playerViewModel::setEqualizerBand,
                onToggleBassBoost = playerViewModel::setBassBoostEnabled,
                onBassBoostStrength = playerViewModel::setBassBoostStrength,
                onToggleVirtualizer = playerViewModel::setVirtualizerEnabled,
                onVirtualizerStrength = playerViewModel::setVirtualizerStrength,
                onToggleLoudness = playerViewModel::setLoudnessEnabled,
                onLoudnessGain = playerViewModel::setLoudnessGain,
                onSelectSleepMinutes = playerViewModel::startSleepTimer,
                onSelectSleepEndOfTrack = playerViewModel::startSleepTimerEndOfTrack,
                onCancelSleepTimer = playerViewModel::cancelSleepTimer,
                onSpeedChange = playerViewModel::setPlaybackSpeed,
                onSaveLyrics = { trackId, lyrics ->
                    playerViewModel.saveLyrics(trackId, lyrics)
                    showMessage(strings.lyricsSavedMsg)
                },
                onFetchLyrics = { track ->
                    playerViewModel.fetchLyricsForTrack(track, showMessage)
                },
                onDownloadPreview = { remote ->
                    showFullPlayer = false
                    searchViewModel.openFormatSheet(remote)
                }
            )
        }

        if (showSongRecognizer) {
            SongRecognizerSheet(
                state = recognitionState,
                onDismiss = {
                    searchViewModel.stopRecognition()
                    showSongRecognizer = false
                },
                onStartListening = {
                    playerViewModel.pausePlayback()
                    searchViewModel.startRecognition()
                },
                onStopListening = searchViewModel::stopRecognition,
                onPlayRemote = { remote ->
                    searchViewModel.stopRecognition()
                    showSongRecognizer = false
                    playerViewModel.playPreview(remote)
                },
                onDownloadRemote = { remote ->
                    searchViewModel.stopRecognition()
                    showSongRecognizer = false
                    searchViewModel.openFormatSheet(remote)
                },
                onSearchQuery = { query ->
                    navController.navigate(Routes.SEARCH) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                    searchViewModel.executeSearch(query)
                },
                onRemoveHistory = searchViewModel::removeRecognitionHistory,
                onClearHistory = searchViewModel::clearRecognitionHistory
            )
        }

        searchState.selectedTrackForFormat?.let { selected ->
            FormatSelectionSheet(
                track = selected,
                isLoadingFormats = searchState.isLoadingFormats,
                options = searchState.formatOptions,
                playlists = playlists,
                onDismiss = searchViewModel::dismissFormatSheet,
                onSelectOption = { option, playlistId ->
                    searchViewModel.enqueueWithFormat(selected, option, playlistId)
                }
            )
        }
    }
}
