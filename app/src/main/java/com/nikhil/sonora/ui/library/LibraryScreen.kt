package com.nikhil.sonora.ui.library

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.text.BasicTextField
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
    title: String?,
    showSearch: Boolean = true,
    searchPage: Boolean = false,
    onBack: (() -> Unit)? = null,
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
    val searchFocus = remember { FocusRequester() }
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
        // On the Library tab the mode tabs above are the title.
        if (title != null) {
            ScreenTitle(title, Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp))
        }
        if (songs.isEmpty()) {
            CenteredMessage(title = emptyTitle, body = emptyBody)
        } else {
            val muted = MaterialTheme.colorScheme.onSurfaceVariant
            if (searchPage) {
                LaunchedEffect(Unit) { if (controls.query.isEmpty()) searchFocus.requestFocus() }
            }
            if (showSearch) BasicTextField(
                value = query,
                onValueChange = { controls.query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .focusRequester(searchFocus),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                decorationBox = { field ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
                            .padding(start = if (onBack != null) 4.dp else 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (onBack != null) {
                            IconButton(onClick = onBack) {
                                Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                            }
                        } else {
                            Icon(painterResource(R.drawable.ic_search), null, Modifier.size(20.dp), muted)
                        }
                        Spacer(Modifier.width(12.dp))
                        Box(Modifier.weight(1f)) {
                            if (query.isEmpty()) {
                                Text(
                                    stringResource(R.string.search_count_hint, songCountText(songs.size)),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = muted,
                                    maxLines = 1,
                                )
                            }
                            field()
                        }
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { controls.query = "" }) {
                                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.clear_search))
                            }
                        }
                    }
                },
            )
            if (!searchPage) Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    TextButton(
                        onClick = { menuOpen = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = muted),
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_sort),
                            stringResource(R.string.sort_by, ""),
                            Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(sortOrder.labelRes()))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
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
                Text(
                    text = if (query.isBlank()) "" else countText,
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                )
                TextButton(
                    onClick = { onSongClick(shown.shuffled(), 0) },
                    enabled = shown.isNotEmpty(),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                ) {
                    Icon(painterResource(R.drawable.ic_shuffle), null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.shuffle))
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
