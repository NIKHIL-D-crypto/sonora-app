package com.nikhil.sonora.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.nikhil.sonora.MainActivity
import com.nikhil.sonora.data.ListeningRepository
import com.nikhil.sonora.data.db.AppDatabase
import com.nikhil.sonora.domain.PlayTracker
import com.nikhil.sonora.domain.SavedSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Owns the player so music keeps playing in the background. It also provides the
 * "now playing" notification, lock-screen controls and headset button support,
 * remembers the queue for the next launch and counts plays.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var player: ExoPlayer? = null
    private lateinit var listening: ListeningRepository

    private val tracker = PlayTracker()

    // Ticking runs on the main thread because the player must be used there.
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // Database writes. Never cancelled on purpose, so the last save can still finish
    // while the service is shutting down.
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var tickJob: Job? = null

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            tracker.startSong(mediaItem?.mediaId?.toLongOrNull())
            player?.let { saveSession(it) }
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) {
                player?.let { saveSession(it) }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                startTicking()
            } else {
                tickJob?.cancel()
                player?.let { saveSession(it) }
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            player?.let { saveSession(it) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            player?.let { saveSession(it) }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                player?.let { saveSession(it) }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        listening = ListeningRepository(AppDatabase.get(this).listeningDao())

        val exoPlayer = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        exoPlayer.addListener(playerListener)
        player = exoPlayer

        // Tapping the notification or lock-screen player opens the app.
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(sessionActivity)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    /** While music is playing: counts listening time and saves the position every few seconds. */
    private fun startTicking() {
        tickJob?.cancel()
        tickJob = mainScope.launch {
            var ticks = 0
            while (isActive) {
                delay(TICK_MS)
                val current = player ?: break
                if (!current.isPlaying) continue

                val duration = current.duration.takeIf { it != C.TIME_UNSET } ?: 0L
                tracker.addListening(TICK_MS, duration)?.let { songId ->
                    ioScope.launch { listening.recordPlay(songId) }
                }

                ticks++
                if (ticks % SAVE_EVERY_TICKS == 0) saveSession(current)
            }
        }
    }

    /** Saves queue, current song, position, shuffle and repeat. Must run on the main thread. */
    private fun saveSession(source: Player) {
        val count = source.mediaItemCount
        if (count == 0) return
        val session = SavedSession(
            songIds = (0 until count).map { source.getMediaItemAt(it).mediaId.toLongOrNull() ?: 0L },
            currentIndex = source.currentMediaItemIndex,
            positionMs = source.currentPosition.coerceAtLeast(0L),
            shuffleEnabled = source.shuffleModeEnabled,
            repeatMode = source.repeatMode,
        )
        ioScope.launch { listening.saveSession(session) }
    }

    override fun onDestroy() {
        tickJob?.cancel()
        player?.let { current ->
            saveSession(current)
            current.removeListener(playerListener)
        }
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        player = null
        mainScope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val TICK_MS = 1_000L
        const val SAVE_EVERY_TICKS = 10
    }
}
