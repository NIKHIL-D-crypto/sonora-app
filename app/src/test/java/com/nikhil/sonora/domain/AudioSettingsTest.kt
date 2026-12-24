package com.nikhil.sonora.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AudioSettingsTest {

    // ---- band levels ----

    @Test
    fun normalize_fillsMissingBandsWithZero() {
        assertEquals(listOf(100, 0, 0), normalizeBandLevels(listOf(100), 3, -1500, 1500))
    }

    @Test
    fun normalize_dropsExtraBands() {
        assertEquals(listOf(1, 2), normalizeBandLevels(listOf(1, 2, 3, 4), 2, -1500, 1500))
    }

    @Test
    fun normalize_keepsLevelsInsideTheRange() {
        assertEquals(listOf(-1500, 1500, 300), normalizeBandLevels(listOf(-9000, 9000, 300), 3, -1500, 1500))
    }

    @Test
    fun intList_roundTrips() {
        val values = listOf(-300, 0, 1200)
        assertEquals(values, decodeIntList(encodeIntList(values)))
    }

    @Test
    fun decodeIntList_ignoresGarbageAndEmptyText() {
        assertEquals(emptyList<Int>(), decodeIntList(null))
        assertEquals(emptyList<Int>(), decodeIntList(""))
        assertEquals(listOf(1, 3), decodeIntList("1,x, ,3"))
    }

    // ---- text ----

    @Test
    fun frequency_isShownInHzOrKhz() {
        assertEquals("60 Hz", formatBandFrequency(60_000))
        assertEquals("910 Hz", formatBandFrequency(910_000))
        assertEquals("1 kHz", formatBandFrequency(1_000_000))
        assertEquals("3.6 kHz", formatBandFrequency(3_600_000))
        assertEquals("14 kHz", formatBandFrequency(14_000_000))
    }

    @Test
    fun gain_isShownInDecibels() {
        assertEquals("0 dB", formatGainDb(0))
        assertEquals("+3 dB", formatGainDb(300))
        assertEquals("-2 dB", formatGainDb(-200))
        assertEquals("+1.5 dB", formatGainDb(150))
        assertEquals("-0.5 dB", formatGainDb(-50))
    }

    @Test
    fun fadeOptions_areOffTwoAndFourSeconds() {
        assertEquals(listOf(0, 2_000, 4_000), FADE_OPTIONS_MS)
    }

    // ---- fade at song changes ----

    @Test
    fun songFade_startsSilentAndRisesOverTheFadeTime() {
        assertEquals(0f, songFadeVolume(0L, 200_000L, 2_000L), 0.0001f)
        assertEquals(0.5f, songFadeVolume(1_000L, 200_000L, 2_000L), 0.0001f)
        assertEquals(1f, songFadeVolume(2_000L, 200_000L, 2_000L), 0.0001f)
    }

    @Test
    fun songFade_isFullVolumeInTheMiddle() {
        assertEquals(1f, songFadeVolume(100_000L, 200_000L, 4_000L), 0.0001f)
    }

    @Test
    fun songFade_fallsToSilenceAtTheEnd() {
        assertEquals(0.5f, songFadeVolume(199_000L, 200_000L, 2_000L), 0.0001f)
        assertEquals(0f, songFadeVolume(200_000L, 200_000L, 2_000L), 0.0001f)
        assertEquals(0f, songFadeVolume(250_000L, 200_000L, 2_000L), 0.0001f)
    }

    @Test
    fun songFade_isOffWithoutFadeTimeOrDuration() {
        assertEquals(1f, songFadeVolume(0L, 200_000L, 0L), 0.0001f)
        assertEquals(1f, songFadeVolume(0L, 0L, 2_000L), 0.0001f)
    }

    @Test
    fun songFade_usesAShorterFadeForVeryShortSongs() {
        // A 3 second song with a 4 second fade fades over 1 second at each end.
        assertEquals(0.5f, songFadeVolume(500L, 3_000L, 4_000L), 0.0001f)
        assertEquals(1f, songFadeVolume(1_500L, 3_000L, 4_000L), 0.0001f)
    }
}
