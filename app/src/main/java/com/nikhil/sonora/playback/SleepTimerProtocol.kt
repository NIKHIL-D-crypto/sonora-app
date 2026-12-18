package com.nikhil.sonora.playback

import android.os.Bundle
import androidx.media3.session.SessionCommand
import com.nikhil.sonora.domain.SleepTimerState

/**
 * How the app and the playback service talk about the sleep timer.
 * The app sends [command] with a [KEY_MODE] (and [KEY_MINUTES]). The service answers with,
 * and also publishes as session extras, the current state written by [toBundle].
 */
object SleepTimerProtocol {
    const val ACTION = "com.nikhil.sonora.SLEEP_TIMER"

    const val KEY_MODE = "mode"
    const val KEY_MINUTES = "minutes"
    const val KEY_END_AT = "endAt"

    /** Only asks for the current state. */
    const val MODE_QUERY = 0
    const val MODE_OFF = 1
    const val MODE_MINUTES = 2
    const val MODE_END_OF_SONG = 3

    val command = SessionCommand(ACTION, Bundle.EMPTY)

    fun request(mode: Int, minutes: Int = 0): Bundle = Bundle().apply {
        putInt(KEY_MODE, mode)
        putInt(KEY_MINUTES, minutes)
    }

    fun toBundle(state: SleepTimerState): Bundle = Bundle().apply {
        when (state) {
            SleepTimerState.Off -> putInt(KEY_MODE, MODE_OFF)
            is SleepTimerState.Countdown -> {
                putInt(KEY_MODE, MODE_MINUTES)
                putLong(KEY_END_AT, state.endAtMs)
            }
            SleepTimerState.EndOfSong -> putInt(KEY_MODE, MODE_END_OF_SONG)
        }
    }

    fun fromBundle(bundle: Bundle?): SleepTimerState {
        if (bundle == null) return SleepTimerState.Off
        return when (bundle.getInt(KEY_MODE, MODE_OFF)) {
            MODE_MINUTES -> {
                val endAt = bundle.getLong(KEY_END_AT, 0L)
                if (endAt > 0L) SleepTimerState.Countdown(endAt) else SleepTimerState.Off
            }
            MODE_END_OF_SONG -> SleepTimerState.EndOfSong
            else -> SleepTimerState.Off
        }
    }
}
