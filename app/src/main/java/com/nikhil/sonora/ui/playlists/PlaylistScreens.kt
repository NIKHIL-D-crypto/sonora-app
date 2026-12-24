package com.nikhil.sonora.ui.playlists

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nikhil.sonora.R
import com.nikhil.sonora.domain.PlaylistSummary
import com.nikhil.sonora.domain.Song
import com.nikhil.sonora.ui.components.CenteredMessage
import com.nikhil.sonora.ui.components.ScreenTitle
import com.nikhil.sonora.ui.components.SongRow
import com.nikhil.sonora.ui.components.songCountText
import com.nikhil.sonora.ui.theme.accentBrush

/** Built-in lists made from your listening history. They cannot be edited. */
enum class SmartList(@StringRes val title: Int, @DrawableRes val icon: Int) {
    RECENT(R.string.recently_played, R.drawable.ic_history),
    MOST_PLAYED(R.string.most_played, R.drawable.ic_trending_up),
}

/**
 * The Playlists tab: the built-in lists, then your playlists, plus a button to create one.
 * [playlists] is null while the database is still loading.
 */
@Composable
fun PlaylistsScreen(
    playlists: List<PlaylistSummary>?,
    recentCount: Int,
    mostPlayedCount: Int,
    onOpen: (Long) -> Unit,
    onOpenSmart: (SmartList) -> Unit,
    onCreate: (String) -> Unit,
) {
    var showCreate by rememberSaveable { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTitle(
            text = stringResource(R.string.playlists_title),
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp),
        )
        Button(
            onClick = { showCreate = true },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(stringResource(R.string.new_playlist))
        }

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            item(key = "smart_recent") {
                SmartListRow(SmartList.RECENT, recentCount, onOpenSmart)
            }
            item(key = "smart_most_played") {
                SmartListRow(SmartList.MOST_PLAYED, mostPlayedCount, onOpenSmart)
            }

            if (playlists != null) {
                if (playlists.isEmpty()) {
                    item(key = "no_playlists") {
                        Text(
                            text = stringResource(R.string.playlists_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                } else {
                    items(playlists, key = { it.id }) { playlist ->
                        ListItem(
                            modifier = Modifier.clickable { onOpen(playlist.id) },
                            leadingContent = { IconTile(R.drawable.ic_queue_music) },
                            headlineContent = {
                                Text(
                                    text = playlist.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            supportingContent = { Text(songCountText(playlist.songCount)) },
                        )
                    }
                }
            }
        }
    }

    if (showCreate) {
        NamePlaylistDialog(
            title = stringResource(R.string.new_playlist),
            confirmLabel = stringResource(R.string.create),
            initialName = "",
            onConfirm = { name ->
                showCreate = false
                onCreate(name)
            },
            onDismiss = { showCreate = false },
        )
    }
}

/** A rounded tile in the accent gradient with an icon on it, used for playlist rows. */
@Composable
private fun IconTile(@DrawableRes icon: Int) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(accentBrush()),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

@Composable
private fun SmartListRow(
    smart: SmartList,
    count: Int,
    onOpen: (SmartList) -> Unit,
) {
    ListItem(
        modifier = Modifier.clickable { onOpen(smart) },
        leadingContent = { IconTile(smart.icon) },
        headlineContent = { Text(stringResource(smart.title)) },
        supportingContent = { Text(songCountText(count)) },
    )
}

/**
 * One list of songs: play it, shuffle it and, when [editable], also remove songs,
 * rename or delete it. Playlists use editable = true. The built-in lists, albums,
 * artists and folders use editable = false.
 *
 * Optional extras: [subtitle] (shown before the song count), [header] (for example a big
 * cover picture), [songDetail] (a short text such as "3 plays" in each row),
 * [sectionTitle] (a heading is shown whenever it changes, for example the album name)
 * and [showSongArt] (turn the small cover in each row off). [onPlayNext] and [onAddToQueue]
 * add those entries to each song's menu.
 */
@Composable
fun PlaylistDetailScreen(
    name: String,
    songs: List<Song>,
    favoriteIds: Set<Long>,
    onBack: () -> Unit,
    onPlay: (queue: List<Song>, index: Int) -> Unit,
    onShuffle: (List<Song>) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onPlayNext: ((Song) -> Unit)? = null,
    onAddToQueue: ((Song) -> Unit)? = null,
    editable: Boolean = true,
    subtitle: String? = null,
    header: (@Composable () -> Unit)? = null,
    showSongArt: Boolean = true,
    songDetail: (Song) -> String? = { null },
    sectionTitle: ((Song) -> String?)? = null,
    onRemoveSong: (Long) -> Unit = {},
    onRename: (String) -> Unit = {},
    onDelete: () -> Unit = {},
) {
    val unknownArtist = stringResource(R.string.unknown_artist)
    val countText = songCountText(songs.size)
    var menuOpen by remember { mutableStateOf(false) }
    var showRename by rememberSaveable { mutableStateOf(false) }
    var showDelete by rememberSaveable { mutableStateOf(false) }

    // Count line, optional header and the Play / Shuffle buttons.
    val controls: @Composable () -> Unit = {
        Text(
            text = listOfNotNull(subtitle, countText).joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        header?.invoke()
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { onPlay(songs, 0) },
                enabled = songs.isNotEmpty(),
            ) {
                Text(stringResource(R.string.play_all))
            }
            OutlinedButton(
                onClick = { onShuffle(songs) },
                enabled = songs.isNotEmpty(),
            ) {
                Text(stringResource(R.string.shuffle_play))
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, top = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_back),
                    contentDescription = stringResource(R.string.back),
                )
            }
            Text(
                text = name,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (editable) {
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_more_vert),
                            contentDescription = stringResource(R.string.more_options),
                        )
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.rename)) },
                            onClick = {
                                menuOpen = false
                                showRename = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete)) },
                            onClick = {
                                menuOpen = false
                                showDelete = true
                            },
                        )
                    }
                }
            }
        }

        if (songs.isEmpty()) {
            controls()
            CenteredMessage(
                title = stringResource(
                    if (editable) R.string.playlist_empty_title else R.string.smart_empty_title,
                ),
                body = stringResource(
                    if (editable) R.string.playlist_empty_body else R.string.smart_empty_body,
                ),
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                item(key = "controls") {
                    Column { controls() }
                }
                itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                    val section = sectionTitle?.invoke(song)
                    val removeAction: (() -> Unit)? = if (editable) {
                        { onRemoveSong(song.id) }
                    } else {
                        null
                    }
                    Column {
                        if (section != null &&
                            (index == 0 || sectionTitle?.invoke(songs[index - 1]) != section)
                        ) {
                            Text(
                                text = section,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 4.dp),
                            )
                        }
                        SongRow(
                            song = song,
                            unknownArtist = unknownArtist,
                            isFavorite = song.id in favoriteIds,
                            onToggleFavorite = { onToggleFavorite(song.id) },
                            onClick = { onPlay(songs, index) },
                            detail = songDetail(song),
                            showArt = showSongArt,
                            onPlayNext = onPlayNext?.let { action -> { action(song) } },
                            onAddToQueue = onAddToQueue?.let { action -> { action(song) } },
                            onAddToPlaylist = { onAddToPlaylist(song) },
                            onRemoveFromPlaylist = removeAction,
                        )
                    }
                }
            }
        }
    }

    if (showRename) {
        NamePlaylistDialog(
            title = stringResource(R.string.rename_playlist),
            confirmLabel = stringResource(R.string.rename),
            initialName = name,
            onConfirm = { newName ->
                showRename = false
                onRename(newName)
            },
            onDismiss = { showRename = false },
        )
    }
    if (showDelete) {
        DeletePlaylistDialog(
            name = name,
            onConfirm = {
                showDelete = false
                onDelete()
            },
            onDismiss = { showDelete = false },
        )
    }
}
