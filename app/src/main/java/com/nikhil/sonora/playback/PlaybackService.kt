package com.nikhil.sonora.playback

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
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
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.nikhil.sonora.MainActivity
import com.nikhil.sonora.data.ListeningRepository
import com.nikhil.sonora.data.db.AppDatabase
import com.nikhil.sonora.domain.PlayTracker
import com.nikhil.sonora.domain.SLEEP_FADE_MS
import com.nikhil.sonora.domain.SavedSession
import com.nikhil.sonora.domain.SleepTimerState
import com.nikhil.sonora.domain.sleepFadeVolume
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
 * remembers the queue for the next launch, counts plays and runs the sleep timer.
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

    private var sleepState: SleepTimerState = SleepTimerState.Off
    private var sleepJob: Job? = null

    private val sessionCallback = object : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            // Only our own app (and its notification) may use the sleep timer command.
            if (controller.packageName != packageName) {
                return super.onConnect(session, controller)
            }
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(SleepTimerProtocol.command)
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands)
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            if (customCommand.customAction == SleepTimerProtocol.ACTION) {
                handleSleepCommand(args)
                return Futures.immediateFuture(
                    SessionResult(SessionResult.RESULT_SUCCESS, SleepTimerProtocol.toBundle(sleepState)),
                )
            }
            return super.onCustomCommand(session, controller, customCommand, args)
        }
    }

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

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            // "End of this song" timer: the player has just paused at the end of the song.
            if (!playWhenReady &&
                reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM &&
                sleepState == SleepTimerState.EndOfSong
            ) {
                player?.setPauseAtEndOfMediaItems(false)
                setSleepState(SleepTimerState.Off)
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
            .setCallback(sessionCallback)
            .setSessionActivity(sessionActivity)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    // ---- sleep timer ----

    private fun handleSleepCommand(args: Bundle) {
        when (args.getInt(SleepTimerProtocol.KEY_MODE, SleepTimerProtocol.MODE_QUERY)) {
            SleepTimerProtocol.MODE_OFF -> cancelSleepTimer()
            SleepTimerProtocol.MODE_MINUTES ->
                startSleepCountdown(args.getInt(SleepTimerProtocol.KEY_MINUTES, 0))
            SleepTimerProtocol.MODE_END_OF_SONG -> startSleepAtEndOfSong()
            else -> Unit // MODE_QUERY: the caller only wants the current state.
        }
    }

    private fun setSleepState(state: SleepTimerState) {
        sleepState = state
        mediaSession?.setSessionExtras(SleepTimerProtocol.toBundle(state))
    }

    /** Stops whatever sleep timer is running and puts the volume back to normal. */
    private fun resetSleepTimer() {
        sleepJob?.cancel()
        sleepJob = null
        player?.let {
            it.volume = 1f
            it.setPauseAtEndOfMediaItems(false)
        }
    }

    private fun cancelSleepTimer() {
        resetSleepTimer()
        setSleepState(SleepTimerState.Off)
    }

    private fun startSleepCountdown(minutes: Int) {
        if (minutes <= 0) return
        resetSleepTimer()
        val endAt = SystemClock.elapsedRealtime() + minutes * 60_000L
        setSleepState(SleepTimerState.Countdown(endAt))

        sleepJob = mainScope.launch {
            // Nothing to do until the fade-out starts.
            delay((endAt - SLEEP_FADE_MS - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
            while (isActive) {
                val remaining = endAt - SystemClock.elapsedRealtime()
                if (remaining <= 0L) break
                player?.volume = sleepFadeVolume(remaining)
                delay(FADE_STEP_MS)
            }
            // Time is up: pause, then restore the volume for the next time you press play.
            player?.pause()
            player?.volume = 1f
            sleepJob = null
            setSleepState(SleepTimerState.Off)
        }
    }

    private fun startSleepAtEndOfSong() {
        resetSleepTimer()
        player?.setPauseAtEndOfMediaItems(true)
        setSleepState(SleepTimerState.EndOfSong)
    }

    // ---- listening statistics and saved queue ----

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
        sleepJob?.cancel()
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
        const val FADE_STEP_MS = 100L
    }
}
