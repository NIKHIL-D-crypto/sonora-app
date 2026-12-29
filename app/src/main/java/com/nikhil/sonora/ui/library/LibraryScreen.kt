package com.nikhil.sonora.ui.library

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.Alignment
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.nikhil.sonora.R
import com.nikhil.sonora.domain.Song
import com.nikhil.sonora.domain.SortOrder
import com.nikhil.sonora.domain.filterAndSort
import com.nikhil.sonora.ui.components.CenteredMessage
import com.nikhil.sonora.ui.components.ScreenTitle
import com.nikhil.sonora.ui.components.SongRow
import com.nikhil.sonora.ui.components.songCountText

private fun SortOrder.labelRes(): Int = when (this) {
    SortOrder.TITLE -> R.string.sort_title
    SortOrder.ARTIST -> R.string.sort_artist
    SortOrder.ALBUM -> R.string.sort_album
    SortOrder.RECENTLY_ADDED -> R.string.sort_recent
    SortOrder.DURATION -> R.string.sort_duration
}

/**
 * A searchable, sortable list of [songs]. Used by the Songs and Favorites tabs.
 * Tapping a song calls [onSongClick] with the list as currently shown and the tapped index.
 */
@Composable
fun LibraryScreen(
    title: String,
    songs: List<Song>,
    controls: SongListControls,
    favoriteIds: Set<Long>,
    emptyTitle: String,
    emptyBody: String,
    onSongClick: (queue: List<Song>, index: Int) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
) {
    val resources = LocalContext.current.resources
    val focusManager = LocalFocusManager.current
    val unknownArtist = stringResource(R.string.unknown_artist)
    var menuOpen by remember { mutableStateOf(false) }

    val query = controls.query
    val sortOrder = controls.sortOrder
    val shown = remember(songs, query, sortOrder) { filterAndSort(songs, query, sortOrder) }

    val countText = if (query.isBlank()) {
        songCountText(songs.size)
    } else {
        resources.getString(R.string.search_result_count, shown.size, songs.size)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTitle(
            text = title,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp),
        )
        Text(
            text = countText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )

        if (songs.isEmpty()) {
            CenteredMessage(title = emptyTitle, body = emptyBody)
        } else {
            TextField(
                value = query,
                onValueChange = { controls.query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                ),
                placeholder = { Text(stringResource(R.string.search_hint)) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { controls.query = "" }) {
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

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
            Button(
                onClick = { onSongClick(shown.shuffled(), 0) },
                enabled = shown.isNotEmpty(),
                shape = MaterialTheme.shapes.small,
            ) {
                Icon(painterResource(R.drawable.ic_shuffle), null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.shuffle))
            }
            Box {
                TextButton(onClick = { menuOpen = true }) {
                    Text(
                        text = stringResource(
                            R.string.sort_by,
                            stringResource(sortOrder.labelRes()),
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
                                controls.sortOrder = order
                                menuOpen = false
                            },
                        )
                    }
                }
            }

            }
            if (shown.isEmpty()) {
                CenteredMessage(
                    title = stringResource(R.string.no_matches_title),
                    body = stringResource(R.string.no_matches_body),
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(shown, key = { _, song -> song.id }) { index, song ->
                        SongRow(
                            song = song,
                            unknownArtist = unknownArtist,
                            isFavorite = song.id in favoriteIds,
                            onToggleFavorite = { onToggleFavorite(song.id) },
                            onClick = {
                                focusManager.clearFocus()
                                onSongClick(shown, index)
                            },
                            onPlayNext = { onPlayNext(song) },
                            onAddToQueue = { onAddToQueue(song) },
                            onAddToPlaylist = { onAddToPlaylist(song) },
                        )
                    }
                }
            }
        }
    }
}
