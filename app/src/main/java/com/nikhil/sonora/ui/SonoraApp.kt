package com.nikhil.sonora.ui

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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nikhil.sonora.R
import com.nikhil.sonora.domain.Song
import com.nikhil.sonora.domain.cleanPlaylistName
import com.nikhil.sonora.domain.mostPlayed
import com.nikhil.sonora.domain.recentlyPlayed
import com.nikhil.sonora.domain.songsInPlaylist
import com.nikhil.sonora.playback.PlayerUiState
import com.nikhil.sonora.playback.PlayerViewModel
import com.nikhil.sonora.ui.components.CenteredMessage
import com.nikhil.sonora.ui.library.LibraryScreen
import com.nikhil.sonora.ui.library.LibraryUiState
import com.nikhil.sonora.ui.library.LibraryViewModel
import com.nikhil.sonora.ui.player.NowPlayingScreen
import com.nikhil.sonora.ui.playlists.AddToPlaylistDialog
import com.nikhil.sonora.ui.playlists.NamePlaylistDialog
import com.nikhil.sonora.ui.playlists.PlaylistDetailScreen
import com.nikhil.sonora.ui.playlists.PlaylistsScreen
import com.nikhil.sonora.ui.playlists.SmartList
import kotlinx.coroutines.launch

private enum class Tab(@StringRes val label: Int, @DrawableRes val icon: Int) {
    SONGS(R.string.tab_songs, R.drawable.ic_music_note),
    PLAYLISTS(R.string.tab_playlists, R.drawable.ic_queue_music),
    FAVORITES(R.string.tab_favorites, R.drawable.ic_favorite),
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
    val playerState by playerViewModel.uiState.collectAsStateWithLifecycle()

    var hasPermission by remember { mutableStateOf(hasAudioPermission(context)) }
    var permissionDenied by remember { mutableStateOf(false) }
    var askedForNotifications by rememberSaveable { mutableStateOf(false) }
    var showNowPlaying by rememberSaveable { mutableStateOf(false) }
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    var openPlaylistId by rememberSaveable { mutableStateOf<Long?>(null) }
    var openSmartIndex by rememberSaveable { mutableIntStateOf(-1) }
    var songToAdd by remember { mutableStateOf<Song?>(null) }
    var songForNewPlaylist by remember { mutableStateOf<Song?>(null) }

    val tab = Tab.entries[tabIndex.coerceIn(0, Tab.entries.size - 1)]
    val openPlaylist = openPlaylistId?.let { id -> playlists?.firstOrNull { it.id == id } }

    fun showMessage(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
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

    // The system Back button closes Now Playing first, then an open playlist or built-in list.
    BackHandler(enabled = showNowPlaying) {
        showNowPlaying = false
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

    val unknownArtist = stringResource(R.string.unknown_artist)

    if (showNowPlaying && playerState.hasMedia) {
        val playingSongId = playerState.mediaId.toLongOrNull()
        NowPlayingScreen(
            state = playerState,
            playerViewModel = playerViewModel,
            isFavorite = playingSongId != null && playingSongId in favoriteIds,
            onToggleFavorite = {
                if (playingSongId != null) libraryViewModel.toggleFavorite(playingSongId)
            },
            onClose = { showNowPlaying = false },
        )
    } else {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (hasPermission) {
                    Column {
                        if (playerState.hasMedia) {
                            MiniPlayer(
                                state = playerState,
                                unknownArtist = unknownArtist,
                                onToggle = playerViewModel::togglePlayPause,
                                onOpen = { showNowPlaying = true },
                            )
                        }
                        NavigationBar {
                            Tab.entries.forEach { entry ->
                                NavigationBarItem(
                                    selected = entry == tab,
                                    onClick = {
                                        // Tapping the current tab again leaves an open list.
                                        if (entry == tab) {
                                            openPlaylistId = null
                                            openSmartIndex = -1
                                        }
                                        tabIndex = entry.ordinal
                                    },
                                    icon = {
                                        Icon(
                                            painter = painterResource(entry.icon),
                                            contentDescription = null,
                                        )
                                    },
                                    label = { Text(stringResource(entry.label)) },
                                )
                            }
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
                    when (tab) {
                        Tab.SONGS -> LibraryStateContent(
                            state = libraryState,
                            onRetry = libraryViewModel::refresh,
                        ) { songs ->
                            LibraryScreen(
                                title = stringResource(R.string.library_title),
                                songs = songs,
                                controls = libraryViewModel.songControls,
                                favoriteIds = favoriteIds,
                                emptyTitle = stringResource(R.string.empty_title),
                                emptyBody = stringResource(R.string.empty_body),
                                onSongClick = playerViewModel::playSongs,
                                onToggleFavorite = libraryViewModel::toggleFavorite,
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
}

@Composable
private fun MiniPlayer(
    state: PlayerUiState,
    unknownArtist: String,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        tonalElevation = 3.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpen)
                .padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = state.artist ?: unknownArtist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onToggle) {
                Icon(
                    painter = painterResource(
                        if (state.isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
                    ),
                    contentDescription = stringResource(
                        if (state.isPlaying) R.string.pause else R.string.play,
                    ),
                )
            }
        }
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
