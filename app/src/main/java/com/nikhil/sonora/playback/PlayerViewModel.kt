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
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.nikhil.sonora.data.ListeningRepository
import com.nikhil.sonora.data.art.ArtProvider
import com.nikhil.sonora.data.db.AppDatabase
import com.nikhil.sonora.domain.AudioEffectsState
import com.nikhil.sonora.domain.AudioSettings
import com.nikhil.sonora.domain.SleepTimerState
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

/** One song in the queue, as shown on the Queue screen. */
data class QueueItem(
    val songId: Long,
    val albumId: Long,
    val title: String,
    val artist: String?,
)

data class QueueState(
    val items: List<QueueItem> = emptyList(),
    /** Position of the song that is playing, or -1 if the queue is empty. */
    val currentIndex: Int = -1,
)

/** Talks to [PlaybackService] and exposes what is playing to the UI. */
class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val _queue = MutableStateFlow(QueueState())
    val queue: StateFlow<QueueState> = _queue.asStateFlow()

    private val _sleepTimer = MutableStateFlow<SleepTimerState>(SleepTimerState.Off)
    val sleepTimer: StateFlow<SleepTimerState> = _sleepTimer.asStateFlow()

    private val _audioEffects = MutableStateFlow<AudioEffectsState?>(null)

    /** Equalizer, bass, loudness and fade settings. Null until the service has answered. */
    val audioEffects: StateFlow<AudioEffectsState?> = _audioEffects.asStateFlow()

    // Counts changes made on screen, so an older answer from the service never undoes a newer change.
    private var audioSettingsVersion = 0

    private val listening = ListeningRepository(AppDatabase.get(application).listeningDao())

    // The service tells us whenever the sleep timer starts, changes or ends.
    private val controllerListener = object : MediaController.Listener {
        override fun onExtrasChanged(controller: MediaController, extras: Bundle) {
            _sleepTimer.value = SleepTimerProtocol.fromBundle(extras)
        }
    }

    private val controllerFuture: ListenableFuture<MediaController> = MediaController.Builder(
        application,
        SessionToken(application, ComponentName(application, PlaybackService::class.java)),
    )
        .setListener(controllerListener)
        .buildAsync()

    private var controller: MediaController? = null

    /** Completes once the connection to the playback service is ready. */
    private val controllerReady = CompletableDeferred<MediaController>()

    private var restoreStarted = false

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            publish(player)
            publishQueue(player, rebuild = events.contains(Player.EVENT_TIMELINE_CHANGED))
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
                    publishQueue(connected, rebuild = true)
                    controllerReady.complete(connected)
                    // Learn about a sleep timer that is already running.
                    sendSleepCommand(connected, SleepTimerProtocol.MODE_QUERY)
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

    // ---- queue ----

    /** Puts [song] right after the song that is playing. Starts it if nothing is queued. */
    fun playNext(song: Song) {
        val player = controller ?: return
        if (player.mediaItemCount == 0) {
            playSongs(listOf(song), 0)
        } else {
            player.addMediaItem(player.currentMediaItemIndex + 1, song.toMediaItem())
        }
    }

    /** Puts [song] at the end of the queue. Starts it if nothing is queued. */
    fun addToQueue(song: Song) {
        val player = controller ?: return
        if (player.mediaItemCount == 0) {
            playSongs(listOf(song), 0)
        } else {
            player.addMediaItem(song.toMediaItem())
        }
    }

    /** Jumps to the song at [index] in the queue and plays it. */
    fun playQueueIndex(index: Int) {
        val player = controller ?: return
        if (index !in 0 until player.mediaItemCount) return
        player.seekToDefaultPosition(index)
        player.play()
    }

    fun removeFromQueue(index: Int) {
        val player = controller ?: return
        if (index !in 0 until player.mediaItemCount) return
        player.removeMediaItem(index)
    }

    fun moveInQueue(from: Int, to: Int) {
        val player = controller ?: return
        val last = player.mediaItemCount - 1
        if (from !in 0..last || to !in 0..last || from == to) return
        player.moveMediaItem(from, to)
    }

    // ---- sleep timer ----

    fun startSleepTimer(minutes: Int) {
        val player = controller ?: return
        sendSleepCommand(player, SleepTimerProtocol.MODE_MINUTES, minutes)
    }

    fun sleepAtEndOfSong() {
        val player = controller ?: return
        sendSleepCommand(player, SleepTimerProtocol.MODE_END_OF_SONG)
    }

    fun cancelSleepTimer() {
        val player = controller ?: return
        sendSleepCommand(player, SleepTimerProtocol.MODE_OFF)
    }

    private fun sendSleepCommand(player: MediaController, mode: Int, minutes: Int = 0) {
        val result: ListenableFuture<SessionResult> = player.sendCustomCommand(
            SleepTimerProtocol.command,
            SleepTimerProtocol.request(mode, minutes),
        )
        result.addListener(
            {
                try {
                    _sleepTimer.value = SleepTimerProtocol.fromBundle(result.get().extras)
                } catch (e: Exception) {
                    // The service did not answer: keep showing the last known state.
                }
            },
            MoreExecutors.directExecutor(),
        )
    }

    // ---- equalizer and other audio effects ----

    /** Asks the service what this phone's equalizer can do and what is set right now. */
    fun loadAudioEffects() {
        viewModelScope.launch {
            val player = controllerReady.await()
            sendEffectsCommand(player, AudioEffectsProtocol.queryRequest())
        }
    }

    /** Shows new settings on screen right away (for example while a slider is dragged). */
    fun previewAudioSettings(settings: AudioSettings) {
        val current = _audioEffects.value ?: return
        audioSettingsVersion++
        _audioEffects.value = current.copy(settings = settings)
    }

    /** Sends the settings that are on screen to the service, which applies and saves them. */
    fun commitAudioSettings() {
        val current = _audioEffects.value ?: return
        val player = controller ?: return
        sendEffectsCommand(player, AudioEffectsProtocol.applyRequest(current.settings))
    }

    private fun sendEffectsCommand(player: MediaController, request: Bundle) {
        val version = audioSettingsVersion
        val result: ListenableFuture<SessionResult> =
            player.sendCustomCommand(AudioEffectsProtocol.command, request)
        result.addListener(
            {
                try {
                    val answer = AudioEffectsProtocol.stateFromBundle(result.get().extras)
                    if (_audioEffects.value == null || audioSettingsVersion == version) {
                        _audioEffects.value = answer
                    }
                } catch (e: Exception) {
                    // The service did not answer: keep showing what we have.
                }
            },
            MoreExecutors.directExecutor(),
        )
    }

    // ---- basic controls ----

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

    /** Jumps back 10 seconds (the step is set in the playback service). */
    fun skipBack() {
        controller?.seekBack()
    }

    /** Jumps forward 10 seconds. */
    fun skipForward() {
        controller?.seekForward()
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

    /** Rebuilds the queue list only when the queue itself changed, otherwise just moves the marker. */
    private fun publishQueue(player: Player, rebuild: Boolean) {
        val current = _queue.value
        val count = player.mediaItemCount
        if (!rebuild && current.items.size == count) {
            if (current.currentIndex != player.currentMediaItemIndex) {
                _queue.value = current.copy(currentIndex = player.currentMediaItemIndex)
            }
            return
        }
        _queue.value = QueueState(
            items = List(count) { index ->
                val item = player.getMediaItemAt(index)
                QueueItem(
                    songId = item.mediaId.toLongOrNull() ?: 0L,
                    albumId = item.mediaMetadata.extras?.getLong(EXTRA_ALBUM_ID) ?: 0L,
                    title = item.mediaMetadata.title?.toString().orEmpty(),
                    artist = item.mediaMetadata.artist?.toString(),
                )
            },
            currentIndex = if (count == 0) -1 else player.currentMediaItemIndex,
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
