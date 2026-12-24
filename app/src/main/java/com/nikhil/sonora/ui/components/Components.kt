package com.nikhil.sonora.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nikhil.sonora.R
import com.nikhil.sonora.domain.Song
import com.nikhil.sonora.domain.formatDuration
import com.nikhil.sonora.ui.theme.accentBrush

/** What is playing right now, so song lists can highlight the current song. */
data class NowPlayingInfo(val songId: Long?, val isPlaying: Boolean)

val LocalNowPlaying = compositionLocalOf { NowPlayingInfo(songId = null, isPlaying = false) }

/** The big title at the top of a screen, in the glowing accent gradient. */
@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineLarge.copy(brush = accentBrush()),
        modifier = modifier,
    )
}

/** Three little bars that dance while music plays. Shown next to the current song. */
@Composable
fun PlayingBars(playing: Boolean, color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "playing bars")
    val first by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "first bar",
    )
    val second by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(560, easing = LinearEasing), RepeatMode.Reverse),
        label = "second bar",
    )
    val third by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(340, easing = LinearEasing), RepeatMode.Reverse),
        label = "third bar",
    )

    Canvas(modifier = modifier.size(18.dp)) {
        val barWidth = size.width / 5f
        val heights = if (playing) listOf(first, second, third) else listOf(0.45f, 0.8f, 0.6f)
        heights.forEachIndexed { index, fraction ->
            val barHeight = size.height * fraction
            drawRoundRect(
                color = color,
                topLeft = Offset(x = index * 2f * barWidth, y = size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
    }
}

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
 * One song in a list, with its cover picture unless [showArt] is false. The song that is
 * playing is highlighted. [detail], if given (for example "3 plays"), is shown first in the
 * second line. The three-dot menu shows only the actions that are given: [onPlayNext],
 * [onAddToQueue], [onAddToPlaylist] and/or [onRemoveFromPlaylist].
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
    val nowPlaying = LocalNowPlaying.current
    val isCurrent = nowPlaying.songId == song.id
    val accent = MaterialTheme.colorScheme.primary

    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = if (showArt) {
            {
                Box(modifier = Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                    AlbumArt(
                        albumId = song.albumId,
                        songId = song.id,
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    if (isCurrent) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            PlayingBars(playing = nowPlaying.isPlaying, color = accent)
                        }
                    }
                }
            }
        } else if (isCurrent) {
            { PlayingBars(playing = nowPlaying.isPlaying, color = accent) }
        } else {
            null
        },
        headlineContent = {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (isCurrent) accent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Text(
                text = listOfNotNull(
                    detail,
                    song.artist ?: unknownArtist,
                    formatDuration(song.durationMs),
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        painter = painterResource(
                            if (isFavorite) R.drawable.ic_favorite else R.drawable.ic_favorite_border,
                        ),
                        contentDescription = stringResource(
                            if (isFavorite) R.string.favorite_remove else R.string.favorite_add,
                        ),
                        tint = if (isFavorite) accent else MaterialTheme.colorScheme.onSurfaceVariant,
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
