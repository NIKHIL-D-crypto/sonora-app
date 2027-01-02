package com.nikhil.sonora.ui

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.selection.selectable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.graphics.Color
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nikhil.sonora.R
import com.nikhil.sonora.domain.Song
import com.nikhil.sonora.domain.albumSongs
import com.nikhil.sonora.domain.artistSongs
import com.nikhil.sonora.domain.buildAlbums
import com.nikhil.sonora.domain.buildArtists
import com.nikhil.sonora.domain.buildFolders
import com.nikhil.sonora.domain.cleanPlaylistName
import com.nikhil.sonora.domain.folderSongs
import com.nikhil.sonora.domain.mostPlayed
import com.nikhil.sonora.domain.recentlyPlayed
import com.nikhil.sonora.domain.songsInPlaylist
import com.nikhil.sonora.domain.withFolderVisibility
import com.nikhil.sonora.playback.PlayerUiState
import com.nikhil.sonora.playback.PlayerViewModel
import com.nikhil.sonora.ui.browse.AlbumsScreen
import com.nikhil.sonora.ui.browse.ArtistsScreen
import com.nikhil.sonora.ui.browse.FoldersScreen
import com.nikhil.sonora.ui.browse.LibraryMode
import com.nikhil.sonora.ui.browse.LibraryModeTabs
import com.nikhil.sonora.ui.components.AlbumArt
import com.nikhil.sonora.ui.components.CenteredMessage
import com.nikhil.sonora.ui.components.LocalNowPlaying
import com.nikhil.sonora.ui.components.NowPlayingInfo
import com.nikhil.sonora.ui.components.albumCountText
import com.nikhil.sonora.ui.equalizer.EqualizerScreen
import com.nikhil.sonora.ui.library.LibraryScreen
import com.nikhil.sonora.ui.library.LibraryUiState
import com.nikhil.sonora.ui.library.LibraryViewModel
import com.nikhil.sonora.ui.player.NowPlayingScreen
import com.nikhil.sonora.ui.playlists.AddToPlaylistDialog
import com.nikhil.sonora.ui.playlists.NamePlaylistDialog
import com.nikhil.sonora.ui.playlists.PlaylistDetailScreen
import com.nikhil.sonora.ui.playlists.PlaylistsScreen
import com.nikhil.sonora.ui.playlists.SmartList
import com.nikhil.sonora.ui.settings.FolderSettingsScreen
import com.nikhil.sonora.ui.settings.SettingsScreen
import com.nikhil.sonora.ui.queue.QueueScreen
import com.nikhil.sonora.ui.theme.accentBrush
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Tab(
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
    @DrawableRes val selectedIcon: Int,
) {
    LIBRARY(R.string.tab_library, R.drawable.ic_nav_home, R.drawable.ic_nav_home_filled),
    SEARCH(R.string.tab_search, R.drawable.ic_search, R.drawable.ic_search_filled),
    PLAYLISTS(R.string.tab_playlists, R.drawable.ic_nav_playlists, R.drawable.ic_nav_playlists_filled),
    FAVORITES(R.string.tab_favorites, R.drawable.ic_nav_heart, R.drawable.ic_nav_heart_filled),
    SETTINGS(R.string.tab_settings, R.drawable.ic_nav_settings, R.drawable.ic_nav_settings_filled),
}

private val audioPermission: String
    get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

private fun hasAudioPermission(context: Context): Boolean =
    context.checkSelfPermission(audioPermission) == PackageManager.PERMISSION_GRANTED

/** The whole app: permission, bottom navigation, mini player and the full Now Playing screen. */
@Composable
fun SonoraApp(
    libraryViewModel: LibraryViewModel = viewModel(),
    playerViewModel: PlayerViewModel = viewModel(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val libraryState by libraryViewModel.uiState.collectAsStateWithLifecycle()
    val favoriteIds by libraryViewModel.favoriteIds.collectAsStateWithLifecycle()
    val playlists by libraryViewModel.playlists.collectAsStateWithLifecycle()
    val playlistEntries by libraryViewModel.playlistEntries.collectAsStateWithLifecycle()
    val playStats by libraryViewModel.playStats.collectAsStateWithLifecycle()
    val settings by libraryViewModel.settings.collectAsStateWithLifecycle()
    val scannedSongs by libraryViewModel.scannedSongs.collectAsStateWithLifecycle()
    val playerState by playerViewModel.uiState.collectAsStateWithLifecycle()
    val queue by playerViewModel.queue.collectAsStateWithLifecycle()
    val audioEffects by playerViewModel.audioEffects.collectAsStateWithLifecycle()

    var hasPermission by remember { mutableStateOf(hasAudioPermission(context)) }
    var permissionDenied by remember { mutableStateOf(false) }
    var askedForNotifications by rememberSaveable { mutableStateOf(false) }
    var showNowPlaying by rememberSaveable { mutableStateOf(false) }
    var showQueue by rememberSaveable { mutableStateOf(false) }
    var showEqualizer by rememberSaveable { mutableStateOf(false) }
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    var libraryModeIndex by rememberSaveable { mutableIntStateOf(0) }

    // Key of the album, artist or folder that is open in the Library tab (null = none).
    var openBrowseKey by rememberSaveable { mutableStateOf<String?>(null) }
    var openPlaylistId by rememberSaveable { mutableStateOf<Long?>(null) }
    var openSmartIndex by rememberSaveable { mutableIntStateOf(-1) }
    var showFolderSettings by rememberSaveable { mutableStateOf(false) }
    var songToAdd by remember { mutableStateOf<Song?>(null) }
    var songForNewPlaylist by remember { mutableStateOf<Song?>(null) }

    val tab = Tab.entries[tabIndex.coerceIn(0, Tab.entries.size - 1)]
    val openPlaylist = openPlaylistId?.let { id -> playlists?.firstOrNull { it.id == id } }

    fun showMessage(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    val playNext: (Song) -> Unit = { song ->
        playerViewModel.playNext(song)
        showMessage(context.getString(R.string.playing_next, song.title))
    }
    val addToQueue: (Song) -> Unit = { song ->
        playerViewModel.addToQueue(song)
        showMessage(context.getString(R.string.added_to_queue, song.title))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted
        permissionDenied = !granted
    }

    // Needed on Android 13+ to show the "now playing" notification.
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    // The system Back button closes Now Playing first, then whatever list is open.
    BackHandler(enabled = showNowPlaying) {
        showNowPlaying = false
    }
    BackHandler(enabled = showNowPlaying && showQueue) {
        showQueue = false
    }
    BackHandler(enabled = showNowPlaying && showEqualizer) {
        showEqualizer = false
    }
    BackHandler(enabled = !showNowPlaying && (tab == Tab.SEARCH || tab == Tab.SETTINGS && !showFolderSettings)) {
        tabIndex = Tab.LIBRARY.ordinal
    }
    BackHandler(enabled = !showNowPlaying && tab == Tab.SETTINGS && showFolderSettings) {
        showFolderSettings = false
    }
    BackHandler(enabled = !showNowPlaying && tab == Tab.LIBRARY && openBrowseKey != null) {
        openBrowseKey = null
    }
    BackHandler(
        enabled = !showNowPlaying && tab == Tab.PLAYLISTS &&
            (openPlaylist != null || openSmartIndex >= 0),
    ) {
        if (openSmartIndex >= 0) openSmartIndex = -1 else openPlaylistId = null
    }

    // The permission can also be changed in system settings, and new music can
    // be added while the app is in the background, so re-check on every resume.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasPermission = hasAudioPermission(context)
        if (hasPermission) libraryViewModel.refresh()
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission) {
            libraryViewModel.refresh()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !askedForNotifications &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                askedForNotifications = true
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Once the library is known, put the last session's queue back (paused). Runs only once.
    LaunchedEffect(libraryState) {
        val ready = libraryState as? LibraryUiState.Ready ?: return@LaunchedEffect
        playerViewModel.restoreSession(ready.songs)
    }

    val nowPlayingInfo = NowPlayingInfo(
        songId = if (playerState.hasMedia) playerState.mediaId.toLongOrNull() else null,
        isPlaying = playerState.isPlaying,
    )
    val unknownArtist = stringResource(R.string.unknown_artist)
    val unknownAlbum = stringResource(R.string.unknown_album)
    val variousArtists = stringResource(R.string.various_artists)

    if (showNowPlaying && showQueue && playerState.hasMedia) {
        QueueScreen(
            queue = queue,
            shuffleEnabled = playerState.shuffleEnabled,
            onBack = { showQueue = false },
            onPlayIndex = playerViewModel::playQueueIndex,
            onMove = playerViewModel::moveInQueue,
            onRemove = playerViewModel::removeFromQueue,
        )
    } else if (showNowPlaying && showEqualizer && playerState.hasMedia) {
        EqualizerScreen(
            state = audioEffects,
            onBack = { showEqualizer = false },
            onPreview = playerViewModel::previewAudioSettings,
            onCommit = playerViewModel::commitAudioSettings,
        )
    } else if (showNowPlaying && playerState.hasMedia) {
        val playingSongId = playerState.mediaId.toLongOrNull()
        NowPlayingScreen(
            state = playerState,
            playerViewModel = playerViewModel,
            isFavorite = playingSongId != null && playingSongId in favoriteIds,
            onToggleFavorite = {
                if (playingSongId != null) libraryViewModel.toggleFavorite(playingSongId)
            },
            onClose = {
                showNowPlaying = false
                showQueue = false
                showEqualizer = false
            },
            onOpenQueue = { showQueue = true },
            onOpenEqualizer = {
                showEqualizer = true
                playerViewModel.loadAudioEffects()
            },
        )
    } else {
        CompositionLocalProvider(LocalNowPlaying provides nowPlayingInfo) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (hasPermission) {
                    Column {
                        FloatingNavBar(
                            selected = if (tab == Tab.SETTINGS || tab == Tab.SEARCH) Tab.LIBRARY else tab,
                            player = playerState,
                            positionProvider = playerViewModel::currentPositionMs,
                            onOpenPlayer = { showNowPlaying = true },
                            onToggle = playerViewModel::togglePlayPause,
                        ) { entry ->
                            // Tapping the current tab again leaves an open list.
                            if (entry == tab) {
                                openBrowseKey = null
                                openPlaylistId = null
                                openSmartIndex = -1
                                showFolderSettings = false
                            }
                            tabIndex = entry.ordinal
                        }
                    }
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (!hasPermission) {
                    PermissionContent(
                        denied = permissionDenied,
                        onRequest = { permissionLauncher.launch(audioPermission) },
                        onOpenSettings = {
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null),
                            )
                            context.startActivity(intent)
                        },
                    )
                } else {
                    Crossfade(targetState = tab, label = "tab") { currentTab ->
                    when (currentTab) {
                        Tab.LIBRARY -> LibraryStateContent(
                            state = libraryState,
                            onRetry = libraryViewModel::refresh,
                            onSettings = { tabIndex = Tab.SETTINGS.ordinal },
                        ) { songs ->
                            val mode = LibraryMode.entries[
                                libraryModeIndex.coerceIn(0, LibraryMode.entries.size - 1),
                            ]
                            val albums = remember(songs) { buildAlbums(songs) }
                            val artists = remember(songs) { buildArtists(songs) }
                            val folders = remember(songs) { buildFolders(songs) }

                            val key = openBrowseKey
                            val openAlbum = if (mode == LibraryMode.ALBUMS && key != null) {
                                albums.firstOrNull { it.key == key }
                            } else {
                                null
                            }
                            val openArtist = if (mode == LibraryMode.ARTISTS && key != null) {
                                artists.firstOrNull { it.key == key }
                            } else {
                                null
                            }
                            val openFolder = if (mode == LibraryMode.FOLDERS && key != null) {
                                folders.firstOrNull { it.path == key }
                            } else {
                                null
                            }
                            val inDetail = openAlbum != null || openArtist != null || openFolder != null

                            // If the open album, artist or folder disappears (songs deleted), go back to the list.
                            LaunchedEffect(key, inDetail) {
                                if (key != null && !inDetail) openBrowseKey = null
                            }

                            Column(modifier = Modifier.fillMaxSize()) {
                                if (!inDetail) {
                                    LibraryModeTabs(
                                        selected = mode,
                                        trailing = {
                                            IconButton(onClick = { tabIndex = Tab.SEARCH.ordinal }) {
                                                Icon(painterResource(R.drawable.ic_search), stringResource(R.string.tab_search))
                                            }
                                            SettingsButton { tabIndex = Tab.SETTINGS.ordinal }
                                        },
                                        onSelect = {
                                            libraryModeIndex = it.ordinal
                                            openBrowseKey = null
                                        },
                                    )
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    when {
                                        openAlbum != null -> {
                                            val albumSongList = remember(songs, openAlbum.key) {
                                                albumSongs(songs, openAlbum.key)
                                            }
                                            PlaylistDetailScreen(
                                                name = openAlbum.title ?: unknownAlbum,
                                                subtitle = openAlbum.artist
                                                    ?: if (openAlbum.variousArtists) variousArtists else null,
                                                songs = albumSongList,
                                                favoriteIds = favoriteIds,
                                                onBack = { openBrowseKey = null },
                                                onPlay = playerViewModel::playSongs,
                                                onShuffle = { queue ->
                                                    playerViewModel.playSongs(queue.shuffled(), 0)
                                                },
                                                onToggleFavorite = libraryViewModel::toggleFavorite,
                                                onPlayNext = playNext,
                                                onAddToQueue = addToQueue,
                                                onAddToPlaylist = { songToAdd = it },
                                                editable = false,
                                                showSongArt = false,
                                                header = {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(vertical = 8.dp),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        AlbumArt(
                                                            albumId = openAlbum.albumId,
                                                            songId = openAlbum.artSongId,
                                                            modifier = Modifier.size(180.dp),
                                                            requestPx = 640,
                                                            shape = RoundedCornerShape(12.dp),
                                                        )
                                                    }
                                                },
                                            )
                                        }

                                        openArtist != null -> {
                                            val artistSongList = remember(songs, openArtist.key) {
                                                artistSongs(songs, openArtist.key)
                                            }
                                            PlaylistDetailScreen(
                                                name = openArtist.name ?: unknownArtist,
                                                subtitle = albumCountText(openArtist.albumCount),
                                                songs = artistSongList,
                                                favoriteIds = favoriteIds,
                                                onBack = { openBrowseKey = null },
                                                onPlay = playerViewModel::playSongs,
                                                onShuffle = { queue ->
                                                    playerViewModel.playSongs(queue.shuffled(), 0)
                                                },
                                                onToggleFavorite = libraryViewModel::toggleFavorite,
                                                onPlayNext = playNext,
                                                onAddToQueue = addToQueue,
                                                onAddToPlaylist = { songToAdd = it },
                                                editable = false,
                                                sectionTitle = { song -> song.album ?: unknownAlbum },
                                            )
                                        }

                                        openFolder != null -> {
                                            val folderSongList = remember(songs, openFolder.path) {
                                                folderSongs(songs, openFolder.path)
                                            }
                                            PlaylistDetailScreen(
                                                name = openFolder.name,
                                                subtitle = openFolder.path,
                                                songs = folderSongList,
                                                favoriteIds = favoriteIds,
                                                onBack = { openBrowseKey = null },
                                                onPlay = playerViewModel::playSongs,
                                                onShuffle = { queue ->
                                                    playerViewModel.playSongs(queue.shuffled(), 0)
                                                },
                                                onToggleFavorite = libraryViewModel::toggleFavorite,
                                                onPlayNext = playNext,
                                                onAddToQueue = addToQueue,
                                                onAddToPlaylist = { songToAdd = it },
                                                editable = false,
                                            )
                                        }

                                        else -> when (mode) {
                                            LibraryMode.SONGS -> LibraryScreen(
                                                title = null,
                                                showSearch = false,
                                                songs = songs,
                                                controls = libraryViewModel.songControls,
                                                favoriteIds = favoriteIds,
                                                emptyTitle = stringResource(R.string.empty_title),
                                                emptyBody = stringResource(R.string.empty_body),
                                                onSongClick = playerViewModel::playSongs,
                                                onToggleFavorite = libraryViewModel::toggleFavorite,
                                                onPlayNext = playNext,
                                                onAddToQueue = addToQueue,
                                                onAddToPlaylist = { songToAdd = it },
                                            )

                                            LibraryMode.ALBUMS -> AlbumsScreen(
                                                albums = albums,
                                                onOpen = { openBrowseKey = it.key },
                                            )

                                            LibraryMode.ARTISTS -> ArtistsScreen(
                                                artists = artists,
                                                onOpen = { openBrowseKey = it.key },
                                            )

                                            LibraryMode.FOLDERS -> FoldersScreen(
                                                folders = folders,
                                                onOpen = { openBrowseKey = it.path },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Tab.SEARCH -> LibraryStateContent(
                            state = libraryState,
                            onRetry = libraryViewModel::refresh,
                        ) { songs ->
                            LibraryScreen(
                                title = null,
                                searchPage = true,
                                onBack = { tabIndex = Tab.LIBRARY.ordinal },
                                songs = songs,
                                controls = libraryViewModel.searchControls,
                                favoriteIds = favoriteIds,
                                emptyTitle = stringResource(R.string.empty_title),
                                emptyBody = stringResource(R.string.empty_body),
                                onSongClick = playerViewModel::playSongs,
                                onToggleFavorite = libraryViewModel::toggleFavorite,
                                onPlayNext = playNext,
                                onAddToQueue = addToQueue,
                                onAddToPlaylist = { songToAdd = it },
                            )
                        }

                        Tab.FAVORITES -> LibraryStateContent(
                            state = libraryState,
                            onRetry = libraryViewModel::refresh,
                        ) { songs ->
                            val favoriteSongs = remember(songs, favoriteIds) {
                                songs.filter { it.id in favoriteIds }
                            }
                            LibraryScreen(
                                title = stringResource(R.string.favorites_title),
                                songs = favoriteSongs,
                                controls = libraryViewModel.favoriteControls,
                                favoriteIds = favoriteIds,
                                emptyTitle = stringResource(R.string.favorites_empty_title),
                                emptyBody = stringResource(R.string.favorites_empty_body),
                                onSongClick = playerViewModel::playSongs,
                                onToggleFavorite = libraryViewModel::toggleFavorite,
                                onPlayNext = playNext,
                                onAddToQueue = addToQueue,
                                onAddToPlaylist = { songToAdd = it },
                            )
                        }

                        Tab.PLAYLISTS -> {
                            val allSongs = (libraryState as? LibraryUiState.Ready)?.songs.orEmpty()
                            val songsById = remember(allSongs) { allSongs.associateBy { it.id } }
                            val recentSongs = remember(playStats, songsById) {
                                recentlyPlayed(playStats, songsById)
                            }
                            val mostPlayedSongs = remember(playStats, songsById) {
                                mostPlayed(playStats, songsById)
                            }
                            val playCounts = remember(playStats) {
                                playStats.associate { it.songId to it.playCount }
                            }
                            val smart = SmartList.entries.getOrNull(openSmartIndex)
                            val open = openPlaylist

                            when {
                                smart != null -> PlaylistDetailScreen(
                                    name = stringResource(smart.title),
                                    songs = if (smart == SmartList.RECENT) recentSongs else mostPlayedSongs,
                                    favoriteIds = favoriteIds,
                                    onBack = { openSmartIndex = -1 },
                                    onPlay = playerViewModel::playSongs,
                                    onShuffle = { queue -> playerViewModel.playSongs(queue.shuffled(), 0) },
                                    onToggleFavorite = libraryViewModel::toggleFavorite,
                                    onPlayNext = playNext,
                                    onAddToQueue = addToQueue,
                                    onAddToPlaylist = { songToAdd = it },
                                    editable = false,
                                    songDetail = { song ->
                                        playCounts[song.id]?.let { count ->
                                            context.resources.getQuantityString(
                                                R.plurals.play_count,
                                                count,
                                                count,
                                            )
                                        }
                                    },
                                )

                                open != null -> {
                                    val playlistSongs = remember(playlistEntries, open.id, songsById) {
                                        songsInPlaylist(playlistEntries, open.id, songsById)
                                    }
                                    PlaylistDetailScreen(
                                        name = open.name,
                                        songs = playlistSongs,
                                        favoriteIds = favoriteIds,
                                        onBack = { openPlaylistId = null },
                                        onPlay = playerViewModel::playSongs,
                                        onShuffle = { queue -> playerViewModel.playSongs(queue.shuffled(), 0) },
                                        onToggleFavorite = libraryViewModel::toggleFavorite,
                                        onPlayNext = playNext,
                                        onAddToQueue = addToQueue,
                                        onAddToPlaylist = { songToAdd = it },
                                        onRemoveSong = { songId ->
                                            libraryViewModel.removeFromPlaylist(open.id, songId)
                                        },
                                        onRename = { newName ->
                                            libraryViewModel.renamePlaylist(open.id, newName)
                                        },
                                        onDelete = {
                                            openPlaylistId = null
                                            libraryViewModel.deletePlaylist(open.id)
                                        },
                                    )
                                }

                                else -> PlaylistsScreen(
                                    playlists = playlists,
                                    recentCount = recentSongs.size,
                                    mostPlayedCount = mostPlayedSongs.size,
                                    onOpen = { openPlaylistId = it },
                                    onOpenSmart = { openSmartIndex = it.ordinal },
                                    onCreate = libraryViewModel::createPlaylist,
                                )
                            }
                        }

                        Tab.SETTINGS -> {
                            val folders = remember(scannedSongs) { buildFolders(scannedSongs) }
                            if (showFolderSettings) {
                                FolderSettingsScreen(
                                    folders = folders,
                                    settings = settings,
                                    onBack = { showFolderSettings = false },
                                    onSetVisible = { path, visible ->
                                        libraryViewModel.updateSettings { withFolderVisibility(it, path, visible) }
                                    },
                                    onReset = {
                                        libraryViewModel.updateSettings {
                                            it.copy(shownFolders = emptySet(), hiddenFolders = emptySet())
                                        }
                                    },
                                )
                            } else {
                                Column {
                                    IconButton(onClick = { tabIndex = Tab.LIBRARY.ordinal }) {
                                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                                    }
                                    SettingsScreen(
                                    settings = settings,
                                    folderCount = folders.size,
                                    onThemeMode = { mode ->
                                        libraryViewModel.updateSettings { it.copy(themeMode = mode) }
                                    },
                                    onDynamicColor = { enabled ->
                                        libraryViewModel.updateSettings { it.copy(dynamicColor = enabled) }
                                    },
                                    onMinSongSeconds = { seconds ->
                                        libraryViewModel.updateSettings { it.copy(minSongSeconds = seconds) }
                                    },
                                    onHideRecordings = { hide ->
                                        libraryViewModel.updateSettings { it.copy(hideRecordings = hide) }
                                    },
                                    onOpenFolders = { showFolderSettings = true },
                                )
                                }
                            }
                        }
                    }
                    }
                }
            }
        }
        }
    }

    songToAdd?.let { song ->
        AddToPlaylistDialog(
            playlists = playlists.orEmpty(),
            onPick = { playlist ->
                songToAdd = null
                libraryViewModel.addSongToPlaylist(playlist.id, song.id) { added ->
                    showMessage(
                        context.getString(
                            if (added) R.string.added_to_playlist else R.string.already_in_playlist,
                            playlist.name,
                        ),
                    )
                }
            },
            onCreateNew = {
                songToAdd = null
                songForNewPlaylist = song
            },
            onDismiss = { songToAdd = null },
        )
    }

    songForNewPlaylist?.let { song ->
        NamePlaylistDialog(
            title = stringResource(R.string.new_playlist),
            confirmLabel = stringResource(R.string.create),
            initialName = "",
            onConfirm = { name ->
                songForNewPlaylist = null
                libraryViewModel.createPlaylist(name, listOf(song.id))
                showMessage(
                    context.getString(R.string.added_to_playlist, cleanPlaylistName(name) ?: name),
                )
            },
            onDismiss = { songForNewPlaylist = null },
        )
    }
}

/** Shows loading, empty and error screens, or [content] once the songs are ready. */
@Composable
private fun LibraryStateContent(
    state: LibraryUiState,
    onRetry: () -> Unit,
    onSettings: (() -> Unit)? = null,
    content: @Composable (List<Song>) -> Unit,
) {
    when (state) {
        LibraryUiState.Loading -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }

        LibraryUiState.Empty -> CenteredMessage(
            title = stringResource(R.string.empty_title),
            body = stringResource(R.string.empty_body),
        )

        LibraryUiState.Error -> CenteredMessage(
            title = stringResource(R.string.error_title),
            body = stringResource(R.string.error_body),
        ) {
            Button(onClick = onRetry) {
                Text(stringResource(R.string.retry))
            }
        }

        is LibraryUiState.Ready -> content(state.songs)
    }
    // Settings must stay reachable when there is no list to put the gear above.
    if (onSettings != null && state !is LibraryUiState.Ready) {
        Box(Modifier.fillMaxWidth().padding(4.dp), contentAlignment = Alignment.TopEnd) {
            SettingsButton(onSettings)
        }
    }
}

/** The current song's cover, ringed by how far it has played. Tapping it opens Now Playing. */
@Composable
private fun NowPlayingArt(
    state: PlayerUiState,
    positionProvider: () -> Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var positionMs by remember { mutableLongStateOf(0L) }
    val playing = state.isPlaying
    LaunchedEffect(state.mediaId, playing) {
        positionMs = positionProvider()
        while (playing) {
            delay(500)
            positionMs = positionProvider()
        }
    }
    val fraction = if (state.durationMs > 0L) {
        (positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f)
    } else {
        0f
    }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = state.title },
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            progress = { fraction },
            modifier = Modifier.size(42.dp),
            color = Color(0xFFF2AD42),
            strokeWidth = 2.dp,
            trackColor = Color.White.copy(alpha = 0.15f),
        )
        AlbumArt(
            albumId = state.albumId,
            songId = state.mediaId.toLongOrNull() ?: 0L,
            modifier = Modifier.size(34.dp),
            requestPx = 160,
            shape = CircleShape,
        )
    }
}

/** A floating, icon-only bar like Instagram's. Dark in both themes. */
@Composable
private fun FloatingNavBar(
    selected: Tab,
    player: PlayerUiState,
    positionProvider: () -> Long,
    onOpenPlayer: () -> Unit,
    onToggle: () -> Unit,
    onSelect: (Tab) -> Unit,
) {
    Surface(
        modifier = Modifier
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth(),
        shape = CircleShape,
        color = Color(0xFF1C2022),
        contentColor = Color.White,
    ) {
        BoxWithConstraints(Modifier.padding(6.dp).height(52.dp)) {
            val items = listOf(Tab.LIBRARY, Tab.PLAYLISTS, Tab.FAVORITES)
            // The player takes two more slots once a song is loaded.
            val itemWidth = maxWidth / (items.size + (if (player.hasMedia) 2 else 0))
            val indicatorX by animateDpAsState(itemWidth * items.indexOf(selected), tween(250), label = "tab")
            // The highlight slides to the selected tab.
            Box(
                Modifier
                    .offset(x = indicatorX)
                    .width(itemWidth)
                    .fillMaxHeight()
                    .background(Color.White.copy(alpha = 0.10f), CircleShape),
            )
            Row(Modifier.fillMaxSize()) {
                items.forEach { tab ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .selectable(selected = tab == selected, role = Role.Tab) { onSelect(tab) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painterResource(if (tab == selected) tab.selectedIcon else tab.icon),
                            contentDescription = stringResource(tab.label),
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
                if (player.hasMedia) {
                    NowPlayingArt(player, positionProvider, onOpenPlayer, Modifier.weight(1f).fillMaxHeight())
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = onToggle),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painterResource(if (player.isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                            stringResource(if (player.isPlaying) R.string.pause else R.string.play),
                            Modifier.size(28.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(painterResource(R.drawable.ic_nav_settings), stringResource(R.string.tab_settings))
    }
}

@Composable
private fun PermissionContent(
    denied: Boolean,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    CenteredMessage(
        title = stringResource(R.string.permission_title),
        body = stringResource(
            if (denied) R.string.permission_denied_body else R.string.permission_body,
        ),
    ) {
        Button(onClick = onRequest) {
            Text(stringResource(R.string.permission_allow))
        }
        if (denied) {
            OutlinedButton(onClick = onOpenSettings) {
                Text(stringResource(R.string.permission_open_settings))
            }
        }
    }
}
