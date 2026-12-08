package com.nikhil.sonora.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SongTest {

    @Test
    fun formatDuration_showsMinutesAndSeconds() {
        assertEquals("0:00", formatDuration(0))
        assertEquals("0:59", formatDuration(59_999))
        assertEquals("3:05", formatDuration(185_000))
    }

    @Test
    fun formatDuration_showsHoursWhenNeeded() {
        assertEquals("1:02:05", formatDuration(3_725_000))
    }

    @Test
    fun formatDuration_treatsNegativeAsZero() {
        assertEquals("0:00", formatDuration(-5_000))
    }

    @Test
    fun cleanMetadata_hidesMissingValues() {
        assertNull(null.cleanMetadata())
        assertNull("<unknown>".cleanMetadata())
        assertNull("   ".cleanMetadata())
    }

    @Test
    fun cleanMetadata_trimsRealValues() {
        assertEquals("Artist", "  Artist ".cleanMetadata())
    }
}
