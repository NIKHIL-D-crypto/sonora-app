package com.nikhil.sonora.domain

/** The choices shown in the sleep timer dialog, in minutes. */
val SLEEP_TIMER_MINUTES = listOf(15, 30, 45, 60)

/** The music fades out over this long before the timer stops it. */
const val SLEEP_FADE_MS = 10_000L

/** What the sleep timer is doing right now. */
sealed interface SleepTimerState {
    data object Off : SleepTimerState

    /** Stops playback when the clock reaches [endAtMs] (SystemClock.elapsedRealtime time). */
    data class Countdown(val endAtMs: Long) : SleepTimerState

    /** Stops playback when the current song ends. */
    data object EndOfSong : SleepTimerState
}

/** Time left until [endAtMs], never below zero. */
fun sleepRemainingMs(endAtMs: Long, nowMs: Long): Long = (endAtMs - nowMs).coerceAtLeast(0L)

/** Volume while the timer runs out: full until the last [fadeMs], then falling to silence. */
fun sleepFadeVolume(remainingMs: Long, fadeMs: Long = SLEEP_FADE_MS): Float =
    when {
        remainingMs <= 0L -> 0f
        remainingMs >= fadeMs -> 1f
        else -> remainingMs.toFloat() / fadeMs.toFloat()
    }
