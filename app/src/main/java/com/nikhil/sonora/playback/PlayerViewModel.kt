package com.nikhil.sonora.playback

import android.app.Application
import android.content.ComponentName
import android.content.ContentUris
import android.os.Bundle
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.nikhil.sonora.data.ListeningRepository
import com.nikhil.sonora.data.art.ArtProvider
import com.nikhil.sonora.data.db.AppDatabase
import com.nikhil.sonora.domain.Song
import com.nikhil.sonora.domain.restoreQueue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Key of the album id stored inside each queue item's metadata. */
private const val EXTRA_ALBUM_ID = "sonora.albumId"

data class PlayerUiState(
    val hasMedia: Boolean = false,
    val mediaId: String = "",
    val albumId: Long = 0L,
    val title: String = "",
    val artist: String? = null,
    val album: String? = null,
    val durationMs: Long = 0L,
    val isPlaying: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
)

/** Talks to [PlaybackService] and exposes what is playing to the UI. */
class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val listening = ListeningRepository(AppDatabase.get(application).listeningDao())

    private val controllerFuture: ListenableFuture<MediaController> = MediaController.Builder(
        application,
        SessionToken(application, ComponentName(application, PlaybackService::class.java)),
    ).buildAsync()

    private var controller: MediaController? = null

    /** Completes once the connection to the playback service is ready. */
    private val controllerReady = CompletableDeferred<MediaController>()

    private var restoreStarted = false

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            publish(player)
        }
    }

    init {
        controllerFuture.addListener(
            {
                try {
                    val connected = controllerFuture.get()
                    controller = connected
                    connected.addListener(playerListener)
                    publish(connected)
                    controllerReady.complete(connected)
                } catch (e: Exception) {
                    // Could not connect to the playback service: playback stays unavailable.
                }
            },
            MoreExecutors.directExecutor(),
        )
    }

    /**
     * Puts the queue from the last session back, paused at the saved position.
     * Runs once. Does nothing if something is already queued (for example the
     * service kept playing while the screen was closed).
     */
    fun restoreSession(songs: List<Song>) {
        if (restoreStarted) return
        restoreStarted = true
        viewModelScope.launch {
            val saved = listening.loadSession() ?: return@launch
            val player = controllerReady.await()
            if (player.mediaItemCount > 0) return@launch
            val restored = restoreQueue(saved, songs.associateBy { it.id }) ?: return@launch

            player.shuffleModeEnabled = saved.shuffleEnabled
            player.repeatMode = saved.repeatMode
            player.setMediaItems(
                restored.songs.map { it.toMediaItem() },
                restored.startIndex,
                restored.positionMs,
            )
            player.prepare()
        }
    }

    /** Plays [songs] as the queue, starting at [startIndex]. */
    fun playSongs(songs: List<Song>, startIndex: Int) {
        val player = controller ?: return
        player.setMediaItems(songs.map { it.toMediaItem() }, startIndex, 0L)
        player.prepare()
        player.play()
    }

    fun togglePlayPause() {
        val player = controller ?: return
        if (player.playWhenReady && player.playbackState != Player.STATE_ENDED) {
            player.pause()
        } else {
            player.play()
        }
    }

    fun skipToNext() {
        controller?.seekToNext()
    }

    fun skipToPrevious() {
        controller?.seekToPrevious()
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs)
    }

    fun toggleShuffle() {
        val player = controller ?: return
        player.shuffleModeEnabled = !player.shuffleModeEnabled
    }

    /** Cycles repeat: off, then repeat all, then repeat one, then off again. */
    fun cycleRepeatMode() {
        val player = controller ?: return
        player.repeatMode = when (player.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun currentPositionMs(): Long = controller?.currentPosition ?: 0L

    private fun publish(player: Player) {
        val item = player.currentMediaItem
        val duration = player.duration
        _uiState.value = PlayerUiState(
            hasMedia = item != null,
            mediaId = item?.mediaId.orEmpty(),
            albumId = item?.mediaMetadata?.extras?.getLong(EXTRA_ALBUM_ID) ?: 0L,
            title = item?.mediaMetadata?.title?.toString().orEmpty(),
            artist = item?.mediaMetadata?.artist?.toString(),
            album = item?.mediaMetadata?.albumTitle?.toString(),
            durationMs = if (duration == C.TIME_UNSET) 0L else duration,
            isPlaying = player.playWhenReady && player.playbackState != Player.STATE_ENDED,
            shuffleEnabled = player.shuffleModeEnabled,
            repeatMode = player.repeatMode,
        )
    }

    override fun onCleared() {
        controller?.removeListener(playerListener)
        controller = null
        MediaController.releaseFuture(controllerFuture)
        super.onCleared()
    }
}

private fun Song.toMediaItem(): MediaItem {
    val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
    return MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(uri)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                // The notification and lock screen load the cover from our ArtProvider.
                .setArtworkUri(ArtProvider.uriFor(albumId, id))
                .setExtras(Bundle().apply { putLong(EXTRA_ALBUM_ID, albumId) })
                .build(),
        )
        .build()
}
