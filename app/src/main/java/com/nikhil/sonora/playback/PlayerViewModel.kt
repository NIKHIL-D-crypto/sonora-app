package com.nikhil.sonora.playback

import android.app.Application
import android.content.ComponentName
import android.content.ContentUris
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.nikhil.sonora.domain.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlayerUiState(
    val hasMedia: Boolean = false,
    val title: String = "",
    val artist: String? = null,
    val isPlaying: Boolean = false,
)

/** Talks to [PlaybackService] and exposes what is playing to the UI. */
class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val controllerFuture: ListenableFuture<MediaController> = MediaController.Builder(
        application,
        SessionToken(application, ComponentName(application, PlaybackService::class.java)),
    ).buildAsync()

    private var controller: MediaController? = null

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
                } catch (e: Exception) {
                    // Could not connect to the playback service: playback stays unavailable.
                }
            },
            MoreExecutors.directExecutor(),
        )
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

    private fun publish(player: Player) {
        val item = player.currentMediaItem
        _uiState.value = PlayerUiState(
            hasMedia = item != null,
            title = item?.mediaMetadata?.title?.toString().orEmpty(),
            artist = item?.mediaMetadata?.artist?.toString(),
            isPlaying = player.playWhenReady && player.playbackState != Player.STATE_ENDED,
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
                .build(),
        )
        .build()
}
