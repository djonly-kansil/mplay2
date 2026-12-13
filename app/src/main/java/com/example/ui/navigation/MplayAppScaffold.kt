package com.example.ui.navigation

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.annotation.DrawableRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.R
import com.example.data.library.EditableSongTags
import com.example.data.model.Song
import com.example.ui.components.EditMetadataDialog
import com.example.ui.components.MiniPlayer
import com.example.ui.components.QueueBottomSheet
import com.example.ui.components.SongOptionsSheet
import com.example.ui.screens.AlbumsScreen
import com.example.ui.screens.ArtistsScreen
import com.example.ui.screens.CollectionSongsDetailScreen
import com.example.ui.screens.EqualiserScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.FolderDetailScreen
import com.example.ui.screens.FoldersScreen
import com.example.ui.screens.FullscreenLyricsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.PlaylistDetailScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SongsScreen
import com.example.ui.theme.MplayGold
import com.example.ui.viewmodel.LibraryViewModel
import com.example.ui.viewmodel.MarkScope
import com.example.ui.viewmodel.PlayerViewModel
import com.example.ui.viewmodel.SettingsViewModel
import kotlinx.coroutines.launch

private sealed interface TabIcon {
    data class Vector(val imageVector: ImageVector) : TabIcon
    data class Drawable(@DrawableRes val resId: Int) : TabIcon
}

private data class BottomTabItem(
    val route: Any,
    val labelRes: Int,
    val icon: TabIcon
)

@Composable
fun MplayAppScaffold(
    libraryViewModel: LibraryViewModel,
    playerViewModel: PlayerViewModel,
    settingsViewModel: SettingsViewModel
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination

    val libraryState by libraryViewModel.uiState.collectAsStateWithLifecycle()
    val playerState by playerViewModel.uiState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var songOptionsTarget by remember { mutableStateOf<Pair<Song, Long?>?>(null) }
    var editMetadataTarget by remember { mutableStateOf<Pair<Song, EditableSongTags>?>(null) }
    var showQueueSheet by remember { mutableStateOf(false) }

    val deniedMsg = stringResource(R.string.tag_write_denied_toast)
    val writePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        playerViewModel.onWritePermissionResult(
            granted = result.resultCode == Activity.RESULT_OK,
            deniedMsg = deniedMsg
        )
    }

    LaunchedEffect(playerState.pendingTagWrite) {
        val pending = playerState.pendingTagWrite ?: return@LaunchedEffect
        writePermissionLauncher.launch(
            IntentSenderRequest.Builder(pending.intentSender).build()
        )
    }

    LaunchedEffect(playerState.statusMessage) {
        val msg = playerState.statusMessage
        if (!msg.isNullOrBlank() && destination?.hasRoute<RouteFullscreenLyrics>() != true) {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            playerViewModel.clearStatusMessage()
        }
    }

    val isFullPlayerRoute = destination?.hasRoute<RouteNowPlaying>() == true ||
        destination?.hasRoute<RouteFullscreenLyrics>() == true

    LaunchedEffect(isFullPlayerRoute) {
        playerViewModel.setHighPrecisionProgress(isFullPlayerRoute)
    }

    var lastBrowsingTab by remember { mutableStateOf<Any>(RouteHome) }

    LaunchedEffect(destination) {
        when {
            destination?.hasRoute<RouteSongs>() == true -> lastBrowsingTab = RouteSongs
            destination?.hasRoute<RouteAlbums>() == true ||
                destination?.hasRoute<RouteAlbumDetail>() == true -> lastBrowsingTab = RouteAlbums
            destination?.hasRoute<RouteEqualiser>() == true -> lastBrowsingTab = RouteEqualiser
            destination?.hasRoute<RouteHome>() == true ||
                destination?.hasRoute<RouteFolders>() == true ||
                destination?.hasRoute<RouteFolderDetail>() == true ||
                destination?.hasRoute<RouteArtists>() == true ||
                destination?.hasRoute<RouteArtistDetail>() == true ||
                destination?.hasRoute<RoutePlaylists>() == true ||
                destination?.hasRoute<RoutePlaylistDetail>() == true ||
                destination?.hasRoute<RouteFavorites>() == true -> lastBrowsingTab = RouteHome
        }
    }

    fun navigateToTopLevelTab(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val bottomTabs = remember {
        listOf(
            BottomTabItem(RouteHome, R.string.nav_home, TabIcon.Vector(Icons.Rounded.Home)),
            BottomTabItem(RouteSongs, R.string.nav_songs, TabIcon.Drawable(R.drawable.ic_music_note)),
            BottomTabItem(RouteNowPlaying, R.string.nav_main, TabIcon.Drawable(R.drawable.ic_play_circle)),
            BottomTabItem(RouteAlbums, R.string.nav_albums, TabIcon.Drawable(R.drawable.ic_album)),
            BottomTabItem(RouteEqualiser, R.string.nav_equaliser, TabIcon.Drawable(R.drawable.ic_graphic_eq))
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            Column {
                if (!isFullPlayerRoute) {
                    val markedSongs = libraryState.markedSongsToPlay
                    AnimatedVisibility(
                        visible = libraryState.markedItemsCount > 0 && markedSongs.isNotEmpty(),
                        enter = fadeIn() + slideInVertically { it / 2 },
                        exit = fadeOut() + slideOutVertically { it / 2 }
                    ) {
                        MarkedPlayNotificationBar(
                            markedCount = markedSongs.size,
                            onPlayMarked = {
                                playerViewModel.playSongs(markedSongs, 0)
                                libraryViewModel.clearMarks()
                            },
                            onClearMarks = libraryViewModel::clearMarks
                        )
                    }

                    if (playerState.playback.currentSong != null) {
                        MiniPlayer(
                            playbackState = playerState.playback,
                            progressFlow = playerViewModel.progressState,
                            onOpenNowPlaying = { navigateToTopLevelTab(RouteNowPlaying) },
                            onTogglePlayPause = playerViewModel::togglePlayPause,
                            onSkipNext = playerViewModel::skipNext
                        )
                    }
                }

                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    bottomTabs.forEach { tab ->
                        val selected = when (tab.route) {
                            RouteHome -> destination?.hasRoute<RouteHome>() == true ||
                                destination?.hasRoute<RouteFolders>() == true ||
                                destination?.hasRoute<RouteFolderDetail>() == true ||
                                destination?.hasRoute<RouteArtists>() == true ||
                                destination?.hasRoute<RouteArtistDetail>() == true ||
                                destination?.hasRoute<RoutePlaylists>() == true ||
                                destination?.hasRoute<RoutePlaylistDetail>() == true ||
                                destination?.hasRoute<RouteFavorites>() == true
                            RouteSongs -> destination?.hasRoute<RouteSongs>() == true
                            RouteNowPlaying -> destination?.hasRoute<RouteNowPlaying>() == true ||
                                destination?.hasRoute<RouteFullscreenLyrics>() == true
                            RouteAlbums -> destination?.hasRoute<RouteAlbums>() == true ||
                                destination?.hasRoute<RouteAlbumDetail>() == true
                            RouteEqualiser -> destination?.hasRoute<RouteEqualiser>() == true
                            else -> false
                        }
                        val accent = MaterialTheme.colorScheme.primary
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateToTopLevelTab(tab.route) },
                            icon = {
                                val label = stringResource(tab.labelRes)
                                when (val tabIcon = tab.icon) {
                                    is TabIcon.Vector -> Icon(
                                        imageVector = tabIcon.imageVector,
                                        contentDescription = label
                                    )
                                    is TabIcon.Drawable -> Icon(
                                        painter = painterResource(tabIcon.resId),
                                        contentDescription = label
                                    )
                                }
                            },
                            label = {
                                Text(
                                    text = stringResource(tab.labelRes),
                                    maxLines = 1
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = accent,
                                selectedTextColor = accent,
                                indicatorColor = accent.copy(alpha = 0.16f),
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag("nav_tab_${tab.route::class.simpleName}")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = RouteHome,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable<RouteHome> {
                HomeScreen(
                    libraryState = libraryState,
                    currentSongId = playerState.playback.currentSong?.id,
                    onSongClick = { song, list -> playerViewModel.playSingleSong(song, list) },
                    onToggleFavorite = libraryViewModel::toggleFavorite,
                    onSongMoreClick = { song -> songOptionsTarget = song to null },
                    onShuffleAll = {
                        if (libraryState.songs.isNotEmpty()) {
                            val shuffled = libraryState.songs.shuffled()
                            playerViewModel.playSongs(shuffled, 0)
                        }
                    },
                    onRefreshLibrary = libraryViewModel::rescanLibrary,
                    onNavigateFolders = { navController.navigate(RouteFolders) { launchSingleTop = true } },
                    onNavigateArtists = { navController.navigate(RouteArtists) { launchSingleTop = true } },
                    onNavigateFavorites = { navController.navigate(RouteFavorites) { launchSingleTop = true } },
                    onNavigatePlaylists = { navController.navigate(RoutePlaylists) { launchSingleTop = true } },
                    onNavigateSettings = { navController.navigate(RouteSettings) { launchSingleTop = true } },
                    onOpenAlbum = { albumId -> navController.navigate(RouteAlbumDetail(albumId)) }
                )
            }

            composable<RouteSongs> {
                SongsScreen(
                    libraryState = libraryState,
                    currentSongId = playerState.playback.currentSong?.id,
                    onSearchChange = libraryViewModel::onSearchQueryChange,
                    onSortChange = libraryViewModel::onSortOptionChange,
                    onRefreshLibrary = libraryViewModel::rescanLibrary,
                    onToggleMarkMode = { libraryViewModel.toggleMarkMode(MarkScope.SONGS) },
                    onToggleSongMark = libraryViewModel::toggleSongMark,
                    onSongClick = { song, list -> playerViewModel.playSingleSong(song, list) },
                    onToggleFavorite = libraryViewModel::toggleFavorite,
                    onSongMoreClick = { song -> songOptionsTarget = song to null }
                )
            }

            composable<RouteAlbums> {
                AlbumsScreen(
                    libraryState = libraryState,
                    onSearchChange = libraryViewModel::onSearchQueryChange,
                    onRefreshLibrary = libraryViewModel::rescanLibrary,
                    onToggleMarkMode = { libraryViewModel.toggleMarkMode(MarkScope.ALBUMS) },
                    onToggleAlbumMark = libraryViewModel::toggleAlbumMark,
                    onAlbumClick = { album -> navController.navigate(RouteAlbumDetail(album.id)) }
                )
            }

            composable<RouteAlbumDetail> { entry ->
                val route = entry.toRoute<RouteAlbumDetail>()
                val album by remember(route.albumId) {
                    libraryViewModel.observeAlbum(route.albumId)
                }.collectAsStateWithLifecycle(initialValue = null)

                CollectionSongsDetailScreen(
                    title = album?.title ?: stringResource(R.string.nav_albums),
                    subtitle = album?.let { "${it.artist} • ${it.songCount} songs" }.orEmpty(),
                    artUri = album?.artUri,
                    songs = album?.songs.orEmpty(),
                    currentSongId = playerState.playback.currentSong?.id,
                    favoriteIds = libraryState.favoriteIds,
                    onBack = { navController.popBackStack() },
                    onPlayAll = { songs -> playerViewModel.playSongs(songs, 0) },
                    onShuffleAll = { songs -> playerViewModel.playSongs(songs.shuffled(), 0) },
                    onSongClick = { song, list -> playerViewModel.playSingleSong(song, list) },
                    onToggleFavorite = libraryViewModel::toggleFavorite,
                    onSongMoreClick = { song -> songOptionsTarget = song to null }
                )
            }

            composable<RouteFolders> {
                FoldersScreen(
                    libraryState = libraryState,
                    onSearchChange = libraryViewModel::onSearchQueryChange,
                    onRefreshLibrary = libraryViewModel::rescanLibrary,
                    onBack = { navController.popBackStack() },
                    onToggleMarkMode = { libraryViewModel.toggleMarkMode(MarkScope.FOLDERS) },
                    onToggleFolderMark = libraryViewModel::toggleFolderMark,
                    onFolderClick = { folder -> navController.navigate(RouteFolderDetail(folder.path)) }
                )
            }

            composable<RouteFolderDetail> { entry ->
                val route = entry.toRoute<RouteFolderDetail>()
                val folder by remember(route.folderPath) {
                    libraryViewModel.observeFolder(route.folderPath)
                }.collectAsStateWithLifecycle(initialValue = null)
                val isMarkActive = libraryState.markState.isMarkMode &&
                    libraryState.markState.scope == MarkScope.FOLDER_SONGS

                FolderDetailScreen(
                    folder = folder,
                    folderPathFallback = route.folderPath,
                    searchQuery = libraryState.searchQuery,
                    onSearchChange = libraryViewModel::onSearchQueryChange,
                    currentSongId = playerState.playback.currentSong?.id,
                    favoriteIds = libraryState.favoriteIds,
                    isMarkMode = isMarkActive,
                    markedSongIds = libraryState.markState.markedSongIds,
                    onBack = { navController.popBackStack() },
                    onToggleMarkMode = { libraryViewModel.toggleMarkMode(MarkScope.FOLDER_SONGS) },
                    onToggleSongMark = libraryViewModel::toggleSongMark,
                    onPlayAll = { songs -> playerViewModel.playSongs(songs, 0) },
                    onShuffleAll = { songs -> playerViewModel.playSongs(songs.shuffled(), 0) },
                    onSongClick = { song, list -> playerViewModel.playSingleSong(song, list) },
                    onToggleFavorite = libraryViewModel::toggleFavorite,
                    onSongMoreClick = { song -> songOptionsTarget = song to null }
                )
            }

            composable<RouteArtists> {
                ArtistsScreen(
                    libraryState = libraryState,
                    onSearchChange = libraryViewModel::onSearchQueryChange,
                    onRefreshLibrary = libraryViewModel::rescanLibrary,
                    onArtistClick = { artist -> navController.navigate(RouteArtistDetail(artist.name)) }
                )
            }

            composable<RouteArtistDetail> { entry ->
                val route = entry.toRoute<RouteArtistDetail>()
                val artist by remember(route.artistName) {
                    libraryViewModel.observeArtist(route.artistName)
                }.collectAsStateWithLifecycle(initialValue = null)

                CollectionSongsDetailScreen(
                    title = artist?.name ?: route.artistName,
                    subtitle = artist?.let { "${it.albumCount} albums • ${it.songCount} songs" }.orEmpty(),
                    artUri = artist?.songs?.firstOrNull()?.albumArtUri,
                    songs = artist?.songs.orEmpty(),
                    currentSongId = playerState.playback.currentSong?.id,
                    favoriteIds = libraryState.favoriteIds,
                    onBack = { navController.popBackStack() },
                    onPlayAll = { songs -> playerViewModel.playSongs(songs, 0) },
                    onShuffleAll = { songs -> playerViewModel.playSongs(songs.shuffled(), 0) },
                    onSongClick = { song, list -> playerViewModel.playSingleSong(song, list) },
                    onToggleFavorite = libraryViewModel::toggleFavorite,
                    onSongMoreClick = { song -> songOptionsTarget = song to null }
                )
            }

            composable<RoutePlaylists> {
                PlaylistsScreen(
                    playlists = libraryState.playlists,
                    onCreatePlaylist = libraryViewModel::createPlaylist,
                    onRenamePlaylist = libraryViewModel::renamePlaylist,
                    onDeletePlaylist = libraryViewModel::deletePlaylist,
                    onOpenPlaylist = { playlistId -> navController.navigate(RoutePlaylistDetail(playlistId)) }
                )
            }

            composable<RoutePlaylistDetail> { entry ->
                val route = entry.toRoute<RoutePlaylistDetail>()
                val playlistName by remember(route.playlistId) {
                    libraryViewModel.observePlaylistName(route.playlistId)
                }.collectAsStateWithLifecycle(initialValue = "")
                val playlistSongs by remember(route.playlistId) {
                    libraryViewModel.observePlaylistSongs(route.playlistId)
                }.collectAsStateWithLifecycle(initialValue = emptyList())

                PlaylistDetailScreen(
                    playlistName = playlistName,
                    songs = playlistSongs,
                    currentSongId = playerState.playback.currentSong?.id,
                    favoriteIds = libraryState.favoriteIds,
                    onBack = { navController.popBackStack() },
                    onPlayAll = { songs -> playerViewModel.playSongs(songs, 0) },
                    onAddAllToQueue = { songs ->
                        playerViewModel.addAllToQueue(songs)
                        Toast.makeText(context, context.getString(R.string.added_to_queue), Toast.LENGTH_SHORT).show()
                    },
                    onSongClick = { song, list -> playerViewModel.playSingleSong(song, list) },
                    onToggleFavorite = libraryViewModel::toggleFavorite,
                    onSongMoreClick = { song -> songOptionsTarget = song to route.playlistId }
                )
            }

            composable<RouteFavorites> {
                FavoritesScreen(
                    favoriteSongs = libraryState.favoriteSongs,
                    currentSongId = playerState.playback.currentSong?.id,
                    onPlayAll = { songs -> playerViewModel.playSongs(songs, 0) },
                    onShuffleAll = { songs -> playerViewModel.playSongs(songs.shuffled(), 0) },
                    onSongClick = { song, list -> playerViewModel.playSingleSong(song, list) },
                    onToggleFavorite = libraryViewModel::toggleFavorite,
                    onSongMoreClick = { song -> songOptionsTarget = song to null }
                )
            }

            composable<RouteEqualiser> {
                val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
                EqualiserScreen(
                    equalizer = settingsState.equalizer,
                    onSetEnabled = settingsViewModel::setEqualizerEnabled,
                    onSelectMode = settingsViewModel::setEqualizerMode,
                    onBandGainChange = settingsViewModel::setEqualizerBandGain,
                    onStepBandGain = settingsViewModel::stepEqualizerBandGain,
                    onSetAdjustStep = settingsViewModel::setEqualizerAdjustStep,
                    onApplyPreset = settingsViewModel::applyEqualizerPreset,
                    onSetVolume = settingsViewModel::setEqualizerVolume,
                    onSetSubwoofer = settingsViewModel::setEqualizerSubwoofer,
                    onResetMode = settingsViewModel::resetEqualizerMode
                )
            }

            composable<RouteSettings> {
                val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
                SettingsScreen(
                    uiState = settingsState,
                    onBack = { navController.popBackStack() },
                    onSetDefaultLyricsMode = settingsViewModel::setDefaultLyricsMode,
                    onSetLyricsFontSize = settingsViewModel::setLyricsFontSize,
                    onSetLyricsLineSpacing = settingsViewModel::setLyricsLineSpacing,
                    onSetAutoScroll = settingsViewModel::setAutoScrollLyrics,
                    onSetKeepScreenOn = settingsViewModel::setKeepScreenOnFullscreen,
                    onSetDarkThemeStyle = settingsViewModel::setDarkThemeStyle,
                    onSetDefaultSort = settingsViewModel::setDefaultSortOption,
                    onRefreshLibrary = settingsViewModel::refreshLibrary
                )
            }

            composable<RouteNowPlaying> {
                NowPlayingScreen(
                    uiState = playerState,
                    progressFlow = playerViewModel.progressState,
                    onBack = { navigateToTopLevelTab(lastBrowsingTab) },
                    onOpenFullscreenLyrics = {
                        navController.navigate(RouteFullscreenLyrics) { launchSingleTop = true }
                    },
                    onOpenQueue = { showQueueSheet = true },
                    onOpenSongOptions = {
                        playerState.playback.currentSong?.let { song ->
                            songOptionsTarget = song to null
                        }
                    },
                    onToggleFavorite = playerViewModel::toggleFavoriteCurrent,
                    onTogglePlayPause = playerViewModel::togglePlayPause,
                    onSeek = playerViewModel::seekTo,
                    onSkipNext = playerViewModel::skipNext,
                    onSkipPrevious = playerViewModel::skipPrevious,
                    onToggleShuffle = playerViewModel::toggleShuffle,
                    onCycleRepeat = playerViewModel::cycleRepeatMode
                )
            }

            composable<RouteFullscreenLyrics> {
                val successMsg = stringResource(R.string.lyrics_loaded_toast)
                val failMsg = stringResource(R.string.lyrics_load_failed_toast)
                val lyricsSavedMsg = stringResource(R.string.lyrics_saved_toast)
                val tagWriteFailedMsg = stringResource(R.string.tag_write_failed_toast)
                FullscreenLyricsScreen(
                    uiState = playerState,
                    progressFlow = playerViewModel.progressState,
                    activeLyricIndexFlow = playerViewModel.activeLyricIndex,
                    onClose = { navController.popBackStack() },
                    onTogglePlayPause = playerViewModel::togglePlayPause,
                    onSeek = playerViewModel::seekTo,
                    onSkipNext = playerViewModel::skipNext,
                    onSkipPrevious = playerViewModel::skipPrevious,
                    onToggleLyricsMode = playerViewModel::toggleLyricsMode,
                    onToggleSecondaryLine = playerViewModel::toggleSecondaryLine,
                    onPickLrcFile = { uri ->
                        playerViewModel.linkManualLrc(uri, successMsg, failMsg)
                    },
                    onLoadEditableLyrics = { targetSong ->
                        playerViewModel.loadEditableTags(targetSong).lyrics
                    },
                    onSaveEditedLyrics = { targetSong, updatedLyrics ->
                        playerViewModel.saveSongLyrics(
                            song = targetSong,
                            lyricsText = updatedLyrics,
                            successMsg = lyricsSavedMsg,
                            failMsg = tagWriteFailedMsg
                        )
                    },
                    onUnlinkManualLrc = playerViewModel::unlinkManualLrc,
                    onSetFontSize = playerViewModel::setLyricsFontSize,
                    onSetLineSpacing = playerViewModel::setLyricsLineSpacing,
                    onSetKeepScreenOn = playerViewModel::setKeepScreenOnFullscreen,
                    onClearStatusMessage = playerViewModel::clearStatusMessage
                )
            }
        }
    }

    val deletedToast = stringResource(R.string.song_deleted_toast)
    val deleteFailedToast = stringResource(R.string.song_delete_failed_toast)

    songOptionsTarget?.let { (song, playlistId) ->
        SongOptionsSheet(
            song = song,
            isFavorite = song.id in libraryState.favoriteIds,
            playlists = libraryState.playlists,
            extraRemovePlaylistLabel = if (playlistId != null) {
                stringResource(R.string.action_remove_from_playlist)
            } else null,
            onRemoveFromPlaylist = if (playlistId != null) {
                { libraryViewModel.removeSongFromPlaylist(playlistId, song.id) }
            } else null,
            onToggleFavorite = { libraryViewModel.toggleFavorite(song.id) },
            onAddToQueue = {
                playerViewModel.addToQueue(song)
                Toast.makeText(context, context.getString(R.string.added_to_queue), Toast.LENGTH_SHORT).show()
            },
            onEditMetadata = {
                scope.launch {
                    val tags = playerViewModel.loadEditableTags(song)
                    editMetadataTarget = song to tags
                }
            },
            onDeleteFromSystem = {
                playerViewModel.requestDeleteSong(
                    song = song,
                    successMsg = deletedToast,
                    failMsg = deleteFailedToast
                )
            },
            onAddToPlaylist = { targetPlaylistId ->
                libraryViewModel.addSongToPlaylist(targetPlaylistId, song.id)
            },
            onCreatePlaylistAndAdd = { newName ->
                scope.launch {
                    val newId = (context.applicationContext as com.example.MplayApplication)
                        .musicLibraryRepository.createPlaylist(newName)
                    if (newId > 0L) {
                        libraryViewModel.addSongToPlaylist(newId, song.id)
                    }
                }
            },
            onDismiss = { songOptionsTarget = null }
        )
    }

    editMetadataTarget?.let { (song, initialTags) ->
        val metaSavedMsg = stringResource(R.string.metadata_saved_toast)
        val metaFailMsg = stringResource(R.string.tag_write_failed_toast)
        EditMetadataDialog(
            song = song,
            initialTags = initialTags,
            onDismiss = { editMetadataTarget = null },
            onSave = { edit ->
                playerViewModel.saveSongMetadata(
                    song = song,
                    edit = edit,
                    successMsg = metaSavedMsg,
                    failMsg = metaFailMsg
                )
            }
        )
    }

    if (showQueueSheet) {
        QueueBottomSheet(
            playbackState = playerState.playback,
            onSelectIndex = playerViewModel::playQueueIndex,
            onMoveItem = playerViewModel::moveQueueItem,
            onRemoveItem = playerViewModel::removeFromQueue,
            onDismiss = { showQueueSheet = false }
        )
    }
}

@Composable
private fun MarkedPlayNotificationBar(
    markedCount: Int,
    onPlayMarked: () -> Unit,
    onClearMarks: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MplayGold.copy(alpha = 0.6f)),
        tonalElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("marked_play_notification")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.marked_songs_count, markedCount),
                style = MaterialTheme.typography.titleSmall,
                color = MplayGold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onPlayMarked,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MplayGold,
                    contentColor = Color(0xFF141106)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("play_marked_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.action_play_marked),
                    maxLines = 1
                )
            }
            IconButton(
                onClick = onClearMarks,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.action_cancel_mark),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
