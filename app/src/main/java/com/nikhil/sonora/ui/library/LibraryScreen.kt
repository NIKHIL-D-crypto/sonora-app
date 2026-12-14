package com.nikhil.sonora.ui.library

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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nikhil.sonora.R
import com.nikhil.sonora.domain.Song
import com.nikhil.sonora.domain.SortOrder
import com.nikhil.sonora.domain.formatDuration
import com.nikhil.sonora.playback.PlayerUiState
import com.nikhil.sonora.playback.PlayerViewModel
import com.nikhil.sonora.ui.player.NowPlayingScreen

private val audioPermission: String
    get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

private fun hasAudioPermission(context: Context): Boolean =
    context.checkSelfPermission(audioPermission) == PackageManager.PERMISSION_GRANTED

private fun SortOrder.labelRes(): Int = when (this) {
    SortOrder.TITLE -> R.string.sort_title
    SortOrder.ARTIST -> R.string.sort_artist
    SortOrder.ALBUM -> R.string.sort_album
    SortOrder.RECENTLY_ADDED -> R.string.sort_recent
    SortOrder.DURATION -> R.string.sort_duration
}

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel = viewModel(),
    playerViewModel: PlayerViewModel = viewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val playerState by playerViewModel.uiState.collectAsStateWithLifecycle()
    var hasPermission by remember { mutableStateOf(hasAudioPermission(context)) }
    var permissionDenied by remember { mutableStateOf(false) }
    var askedForNotifications by rememberSaveable { mutableStateOf(false) }
    var showNowPlaying by rememberSaveable { mutableStateOf(false) }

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

    // The system Back button closes the Now Playing screen first.
    BackHandler(enabled = showNowPlaying) {
        showNowPlaying = false
    }

    // The permission can also be changed in system settings, and new music can
    // be added while the app is in the background, so re-check on every resume.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasPermission = hasAudioPermission(context)
        if (hasPermission) viewModel.refresh()
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission) {
            viewModel.refresh()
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

    val unknownArtist = stringResource(R.string.unknown_artist)

    if (showNowPlaying && playerState.hasMedia) {
        val playingSongId = playerState.mediaId.toLongOrNull()
        NowPlayingScreen(
            state = playerState,
            playerViewModel = playerViewModel,
            isFavorite = playingSongId != null && playingSongId in favoriteIds,
            onToggleFavorite = {
                if (playingSongId != null) viewModel.toggleFavorite(playingSongId)
            },
            onClose = { showNowPlaying = false },
        )
    } else {
        Scaffold(
            bottomBar = {
                if (playerState.hasMedia) {
                    MiniPlayer(
                        state = playerState,
                        unknownArtist = unknownArtist,
                        onToggle = playerViewModel::togglePlayPause,
                        onOpen = { showNowPlaying = true },
                    )
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding(),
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
                    when (val state = uiState) {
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
                            Button(onClick = viewModel::refresh) {
                                Text(stringResource(R.string.retry))
                            }
                        }

                        is LibraryUiState.Ready -> SongList(
                            state = state,
                            onQueryChange = viewModel::onQueryChange,
                            onSortChange = viewModel::onSortChange,
                            onFavoritesOnlyChange = viewModel::onFavoritesOnlyChange,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onSongClick = { index ->
                                playerViewModel.playSongs(state.songs, index)
                            },
                        )
                    }
                }
            }
        }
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
                .navigationBarsPadding()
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

@Composable
private fun CenteredMessage(
    title: String,
    body: String,
    actions: @Composable ColumnScope.() -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        actions()
    }
}

@Composable
private fun FilterButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    if (selected) {
        Button(onClick = onClick) { Text(label) }
    } else {
        OutlinedButton(onClick = onClick) { Text(label) }
    }
}

@Composable
private fun SongList(
    state: LibraryUiState.Ready,
    onQueryChange: (String) -> Unit,
    onSortChange: (SortOrder) -> Unit,
    onFavoritesOnlyChange: (Boolean) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onSongClick: (Int) -> Unit,
) {
    val resources = LocalContext.current.resources
    val focusManager = LocalFocusManager.current
    val unknownArtist = stringResource(R.string.unknown_artist)
    var menuOpen by remember { mutableStateOf(false) }

    val countText = if (state.query.isBlank()) {
        resources.getQuantityString(R.plurals.song_count, state.totalCount, state.totalCount)
    } else {
        resources.getString(R.string.search_result_count, state.songs.size, state.totalCount)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = stringResource(R.string.library_title),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp),
        )
        Text(
            text = countText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )

        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterButton(
                label = stringResource(R.string.filter_all),
                selected = !state.favoritesOnly,
                onClick = { onFavoritesOnlyChange(false) },
            )
            FilterButton(
                label = stringResource(R.string.filter_favorites),
                selected = state.favoritesOnly,
                onClick = { onFavoritesOnlyChange(true) },
            )
        }

        OutlinedTextField(
            value = state.query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            singleLine = true,
            placeholder = { Text(stringResource(R.string.search_hint)) },
            trailingIcon = {
                if (state.query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.clear_search),
                        )
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        )

        Box(modifier = Modifier.padding(horizontal = 8.dp)) {
            TextButton(onClick = { menuOpen = true }) {
                Text(
                    text = stringResource(
                        R.string.sort_by,
                        stringResource(state.sortOrder.labelRes()),
                    ),
                )
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
            ) {
                SortOrder.entries.forEach { order ->
                    DropdownMenuItem(
                        text = { Text(stringResource(order.labelRes())) },
                        onClick = {
                            onSortChange(order)
                            menuOpen = false
                        },
                    )
                }
            }
        }

        if (state.songs.isEmpty()) {
            if (state.favoritesOnly && state.query.isBlank()) {
                CenteredMessage(
                    title = stringResource(R.string.favorites_empty_title),
                    body = stringResource(R.string.favorites_empty_body),
                )
            } else {
                CenteredMessage(
                    title = stringResource(R.string.no_matches_title),
                    body = stringResource(R.string.no_matches_body),
                )
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                itemsIndexed(state.songs, key = { _, song -> song.id }) { index, song ->
                    SongRow(
                        song = song,
                        unknownArtist = unknownArtist,
                        isFavorite = song.id in state.favoriteIds,
                        onToggleFavorite = { onToggleFavorite(song.id) },
                        onClick = {
                            focusManager.clearFocus()
                            onSongClick(index)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SongRow(
    song: Song,
    unknownArtist: String,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit,
) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        headlineContent = {
            Text(text = song.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        supportingContent = {
            Text(
                text = listOfNotNull(song.artist ?: unknownArtist, song.album)
                    .joinToString(" · "),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = formatDuration(song.durationMs))
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        painter = painterResource(
                            if (isFavorite) R.drawable.ic_favorite else R.drawable.ic_favorite_border,
                        ),
                        contentDescription = stringResource(
                            if (isFavorite) R.string.favorite_remove else R.string.favorite_add,
                        ),
                        tint = if (isFavorite) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        },
    )
}
