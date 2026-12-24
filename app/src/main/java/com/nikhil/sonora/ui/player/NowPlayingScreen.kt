package com.nikhil.sonora.ui.player

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.nikhil.sonora.R
import com.nikhil.sonora.domain.formatDuration
import com.nikhil.sonora.playback.PlayerUiState
import com.nikhil.sonora.playback.PlayerViewModel
import com.nikhil.sonora.ui.components.AlbumArt
import com.nikhil.sonora.ui.components.rememberAlbumArtBitmap
import com.nikhil.sonora.ui.components.rememberGlowColor
import com.nikhil.sonora.ui.theme.accentBrush
import com.nikhil.sonora.ui.theme.glow
import kotlinx.coroutines.delay

@Composable
fun NowPlayingScreen(
    state: PlayerUiState,
    playerViewModel: PlayerViewModel,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClose: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenEqualizer: () -> Unit,
) {
    var positionMs by remember { mutableLongStateOf(0L) }
    var isDragging by remember { mutableStateOf(false) }
    var dragPositionMs by remember { mutableLongStateOf(0L) }

    // Ask the player for its position twice a second while this screen is open.
    LaunchedEffect(Unit) {
        while (true) {
            if (!isDragging) positionMs = playerViewModel.currentPositionMs()
            delay(500)
        }
    }

    val duration = state.durationMs.coerceAtLeast(0L)
    val shownPosition = (if (isDragging) dragPositionMs else positionMs).coerceIn(0L, duration)
    val unknownArtist = stringResource(R.string.unknown_artist)
    val sleepTimer by playerViewModel.sleepTimer.collectAsStateWithLifecycle()
    val inactive = MaterialTheme.colorScheme.onSurfaceVariant
    val active = MaterialTheme.colorScheme.primary
    val background = MaterialTheme.colorScheme.background

    // The cover, and the colour that stands out most in it (used for the glow).
    val songId = state.mediaId.toLongOrNull() ?: 0L
    val cover = rememberAlbumArtBitmap(state.albumId, songId, requestPx = 1024)
    val coverImage = remember(cover) { cover?.asImageBitmap() }
    val glowColor = rememberGlowColor(cover) ?: active

    Surface(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Backdrop: the cover, blurred and dimmed (Android 12 and newer can blur).
            if (coverImage != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Image(
                    bitmap = coverImage,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(56.dp)
                        .alpha(0.45f),
                )
            }
            // A wash of the cover's colour at the top that fades into the background.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                glowColor.copy(alpha = 0.30f),
                                background.copy(alpha = 0.55f),
                                background,
                            ),
                        ),
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onClose) {
                        Icon(
                            painter = painterResource(R.drawable.ic_keyboard_arrow_down),
                            contentDescription = stringResource(R.string.close),
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    Text(
                        text = stringResource(R.string.now_playing_label).uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.sp),
                        color = inactive,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            painter = painterResource(
                                if (isFavorite) R.drawable.ic_favorite else R.drawable.ic_favorite_border,
                            ),
                            contentDescription = stringResource(
                                if (isFavorite) R.string.favorite_remove else R.string.favorite_add,
                            ),
                            tint = if (isFavorite) active else inactive,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // The cover with a soft glow of its own colour behind it.
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .aspectRatio(1f)
                        .glow(glowColor, radius = 240.dp, alpha = 0.50f),
                ) {
                    AlbumArt(
                        albumId = state.albumId,
                        songId = songId,
                        modifier = Modifier.fillMaxSize(),
                        requestPx = 1024,
                        shape = RoundedCornerShape(28.dp),
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))

                Text(
                    text = state.title,
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = listOfNotNull(state.artist ?: unknownArtist, state.album)
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = inactive,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(20.dp))

                Slider(
                    value = shownPosition.toFloat(),
                    onValueChange = { value ->
                        isDragging = true
                        dragPositionMs = value.toLong()
                    },
                    onValueChangeFinished = {
                        playerViewModel.seekTo(dragPositionMs)
                        positionMs = dragPositionMs
                        isDragging = false
                    },
                    valueRange = 0f..maxOf(duration, 1L).toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = active,
                        activeTrackColor = active,
                        inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
                    ),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = formatDuration(shownPosition),
                        style = MaterialTheme.typography.labelMedium,
                        color = inactive,
                    )
                    Row {
                        IconButton(onClick = playerViewModel::skipBack) {
                            Icon(
                                painter = painterResource(R.drawable.ic_replay_10),
                                contentDescription = stringResource(R.string.skip_back_10),
                            )
                        }
                        IconButton(onClick = playerViewModel::skipForward) {
                            Icon(
                                painter = painterResource(R.drawable.ic_forward_10),
                                contentDescription = stringResource(R.string.skip_forward_10),
                            )
                        }
                    }
                    Text(
                        text = formatDuration(duration),
                        style = MaterialTheme.typography.labelMedium,
                        color = inactive,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = playerViewModel::toggleShuffle) {
                        Icon(
                            painter = painterResource(R.drawable.ic_shuffle),
                            contentDescription = stringResource(R.string.shuffle),
                            tint = if (state.shuffleEnabled) active else inactive,
                        )
                    }
                    IconButton(onClick = playerViewModel::skipToPrevious) {
                        Icon(
                            painter = painterResource(R.drawable.ic_skip_previous),
                            contentDescription = stringResource(R.string.previous),
                            modifier = Modifier.size(32.dp),
                        )
                    }

                    // The play button: a circle in the glowing accent gradient.
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .glow(active, radius = 64.dp, alpha = 0.45f)
                            .clip(CircleShape)
                            .background(accentBrush())
                            .clickable(role = Role.Button, onClick = playerViewModel::togglePlayPause),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(
                                if (state.isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
                            ),
                            contentDescription = stringResource(
                                if (state.isPlaying) R.string.pause else R.string.play,
                            ),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(38.dp),
                        )
                    }

                    IconButton(onClick = playerViewModel::skipToNext) {
                        Icon(
                            painter = painterResource(R.drawable.ic_skip_next),
                            contentDescription = stringResource(R.string.next),
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    IconButton(onClick = playerViewModel::cycleRepeatMode) {
                        Icon(
                            painter = painterResource(
                                if (state.repeatMode == Player.REPEAT_MODE_ONE) {
                                    R.drawable.ic_repeat_one
                                } else {
                                    R.drawable.ic_repeat
                                },
                            ),
                            contentDescription = stringResource(R.string.repeat),
                            tint = if (state.repeatMode == Player.REPEAT_MODE_OFF) inactive else active,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ActionTile(
                        icon = R.drawable.ic_queue_music,
                        label = stringResource(R.string.queue_title),
                        onClick = onOpenQueue,
                        modifier = Modifier.weight(1f),
                    )
                    ActionTile(
                        icon = R.drawable.ic_equalizer,
                        label = stringResource(R.string.equalizer_title),
                        onClick = onOpenEqualizer,
                        modifier = Modifier.weight(1f),
                    )
                    SleepTimerButton(
                        modifier = Modifier.weight(1f),
                        state = sleepTimer,
                        onStartMinutes = playerViewModel::startSleepTimer,
                        onEndOfSong = playerViewModel::sleepAtEndOfSong,
                        onCancel = playerViewModel::cancelSleepTimer,
                    )
                }
            }
        }
    }
}
