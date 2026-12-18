package com.nikhil.sonora.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SleepTimerTest {

    @Test
    fun remaining_isTheDifference() {
        assertEquals(30_000L, sleepRemainingMs(endAtMs = 100_000L, nowMs = 70_000L))
    }

    @Test
    fun remaining_neverGoesBelowZero() {
        assertEquals(0L, sleepRemainingMs(endAtMs = 100_000L, nowMs = 150_000L))
        assertEquals(0L, sleepRemainingMs(endAtMs = 100_000L, nowMs = 100_000L))
    }

    @Test
    fun fade_isFullVolumeUntilTheLastTenSeconds() {
        assertEquals(1f, sleepFadeVolume(60_000L), 0.0001f)
        assertEquals(1f, sleepFadeVolume(10_000L), 0.0001f)
    }

    @Test
    fun fade_fallsLinearlyDuringTheLastTenSeconds() {
        assertEquals(0.5f, sleepFadeVolume(5_000L), 0.0001f)
        assertEquals(0.1f, sleepFadeVolume(1_000L), 0.0001f)
    }

    @Test
    fun fade_isSilentAtTheEnd() {
        assertEquals(0f, sleepFadeVolume(0L), 0.0001f)
        assertEquals(0f, sleepFadeVolume(-500L), 0.0001f)
    }

    @Test
    fun fade_usesTheGivenFadeLength() {
        assertEquals(0.5f, sleepFadeVolume(remainingMs = 2_000L, fadeMs = 4_000L), 0.0001f)
    }

    @Test
    fun menuOptions_areTheExpectedMinutes() {
        assertEquals(listOf(15, 30, 45, 60), SLEEP_TIMER_MINUTES)
    }
}
