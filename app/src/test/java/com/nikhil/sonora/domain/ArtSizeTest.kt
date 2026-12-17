package com.nikhil.sonora.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ArtSizeTest {

    @Test
    fun bucket_roundsUpToTheNextSize() {
        assertEquals(160, artBucketPx(0))
        assertEquals(160, artBucketPx(100))
        assertEquals(160, artBucketPx(160))
        assertEquals(320, artBucketPx(161))
        assertEquals(640, artBucketPx(640))
        assertEquals(1024, artBucketPx(1000))
    }

    @Test
    fun bucket_neverGoesAboveTheLargestSize() {
        assertEquals(1024, artBucketPx(5000))
    }

    @Test
    fun sampleSize_shrinksByPowersOfTwo_butKeepsEnoughPixels() {
        assertEquals(2, imageSampleSize(1000, 1000, 320))
        assertEquals(4, imageSampleSize(3000, 3000, 640))
        assertEquals(1, imageSampleSize(300, 300, 320))
    }

    @Test
    fun sampleSize_usesTheSmallerSide() {
        assertEquals(1, imageSampleSize(4000, 500, 400))
    }

    @Test
    fun sampleSize_isOneForInvalidInput() {
        assertEquals(1, imageSampleSize(0, 100, 100))
        assertEquals(1, imageSampleSize(100, 100, 0))
    }
}
