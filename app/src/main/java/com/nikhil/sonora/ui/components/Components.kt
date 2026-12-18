package com.nikhil.sonora.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nikhil.sonora.R
import com.nikhil.sonora.domain.Song
import com.nikhil.sonora.domain.formatDuration

/** "1 song" or "12 songs". */
@Composable
fun songCountText(count: Int): String =
    LocalContext.current.resources.getQuantityString(R.plurals.song_count, count, count)

/** "1 album" or "3 albums". */
@Composable
fun albumCountText(count: Int): String =
    LocalContext.current.resources.getQuantityString(R.plurals.album_count, count, count)

@Composable
fun CenteredMessage(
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

/**
 * One song in a list, with its cover picture unless [showArt] is false. [detail], if given
 * (for example "3 plays"), is shown first in the second line. The three-dot menu shows only
 * the actions that are given: [onPlayNext], [onAddToQueue], [onAddToPlaylist] and/or
 * [onRemoveFromPlaylist].
 */
@Composable
fun SongRow(
    song: Song,
    unknownArtist: String,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit,
    detail: String? = null,
    showArt: Boolean = true,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null,
) {
    var menuOpen by remember { mutableStateOf(false) }

    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        leadingContent = if (showArt) {
            { AlbumArt(albumId = song.albumId, songId = song.id, modifier = Modifier.size(48.dp)) }
        } else {
            null
        },
        headlineContent = {
            Text(text = song.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        supportingContent = {
            Text(
                text = listOfNotNull(detail, song.artist ?: unknownArtist, song.album)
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
                if (onPlayNext != null || onAddToQueue != null ||
                    onAddToPlaylist != null || onRemoveFromPlaylist != null
                ) {
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_more_vert),
                                contentDescription = stringResource(R.string.more_options),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                        ) {
                            if (onPlayNext != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.play_next)) },
                                    onClick = {
                                        menuOpen = false
                                        onPlayNext()
                                    },
                                )
                            }
                            if (onAddToQueue != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.add_to_queue)) },
                                    onClick = {
                                        menuOpen = false
                                        onAddToQueue()
                                    },
                                )
                            }
                            if (onAddToPlaylist != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.add_to_playlist)) },
                                    onClick = {
                                        menuOpen = false
                                        onAddToPlaylist()
                                    },
                                )
                            }
                            if (onRemoveFromPlaylist != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.remove_from_playlist)) },
                                    onClick = {
                                        menuOpen = false
                                        onRemoveFromPlaylist()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        },
    )
}
