package com.nikhil.sonora.domain

private val ART_BUCKETS = intArrayOf(160, 320, 640, 1024)

/** Rounds a wanted picture size up to one we load, so similar requests share one cached bitmap. */
fun artBucketPx(requestedPx: Int): Int =
    ART_BUCKETS.firstOrNull { it >= requestedPx } ?: ART_BUCKETS.last()

/** Largest power-of-two shrink factor that still leaves the picture at least [targetPx] wide and high. */
fun imageSampleSize(width: Int, height: Int, targetPx: Int): Int {
    if (width <= 0 || height <= 0 || targetPx <= 0) return 1
    var sample = 1
    while (width / (sample * 2) >= targetPx && height / (sample * 2) >= targetPx) {
        sample *= 2
    }
    return sample
}
