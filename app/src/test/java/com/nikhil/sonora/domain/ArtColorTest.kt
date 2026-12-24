package com.nikhil.sonora.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtColorTest {

    private fun argb(red: Int, green: Int, blue: Int, alpha: Int = 255): Int =
        (alpha shl 24) or (red shl 16) or (green shl 8) or blue

    private fun red(color: Int) = (color shr 16) and 0xFF
    private fun green(color: Int) = (color shr 8) and 0xFF
    private fun blue(color: Int) = color and 0xFF

    @Test
    fun aRedPicture_givesRed() {
        val color = vibrantColorOf(IntArray(100) { argb(200, 10, 10) })!!
        assertTrue(red(color) > 150)
        assertTrue(green(color) < 50)
        assertTrue(blue(color) < 50)
    }

    @Test
    fun theResultIsOpaque() {
        val color = vibrantColorOf(IntArray(100) { argb(20, 30, 200) })!!
        assertEquals(0xFF, (color ushr 24) and 0xFF)
    }

    @Test
    fun theBrightestChannelIsBroughtToAFixedLevel() {
        val dim = vibrantColorOf(IntArray(100) { argb(60, 0, 0) })!!
        val bright = vibrantColorOf(IntArray(100) { argb(250, 0, 0) })!!
        assertEquals(red(dim), red(bright))
    }

    @Test
    fun greyPicture_givesNull() {
        assertNull(vibrantColorOf(IntArray(100) { argb(128, 128, 128) }))
    }

    @Test
    fun blackPicture_givesNull() {
        assertNull(vibrantColorOf(IntArray(100) { argb(0, 0, 0) }))
    }

    @Test
    fun transparentPixels_areIgnored() {
        assertNull(vibrantColorOf(IntArray(100) { argb(255, 0, 0, alpha = 0) }))
    }

    @Test
    fun emptyInput_givesNull() {
        assertNull(vibrantColorOf(IntArray(0)))
    }

    @Test
    fun aColourfulPatchBeatsMostlyGreyPixels() {
        val pixels = IntArray(100) { index ->
            if (index < 20) argb(30, 30, 220) else argb(120, 120, 120)
        }
        val color = vibrantColorOf(pixels)
        assertNotNull(color)
        assertTrue(blue(color!!) > red(color) + 100)
    }
}
