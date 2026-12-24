package com.nikhil.sonora.domain

/**
 * Picks the colour that stands out most in a picture, for the glow behind a cover.
 * [pixels] are ARGB values (a small copy of the picture is enough). Saturated, bright pixels
 * count the most, so a mostly grey or black picture gives null and the app uses its own accent.
 * The result is an opaque ARGB value whose brightest channel is brought to a fixed level.
 */
fun vibrantColorOf(pixels: IntArray): Int? {
    var weightSum = 0.0
    var redSum = 0.0
    var greenSum = 0.0
    var blueSum = 0.0

    for (pixel in pixels) {
        val alpha = (pixel ushr 24) and 0xFF
        if (alpha < 128) continue
        val red = (pixel shr 16) and 0xFF
        val green = (pixel shr 8) and 0xFF
        val blue = pixel and 0xFF
        val high = maxOf(red, green, blue)
        val low = minOf(red, green, blue)
        if (high == 0) continue
        val value = high / 255.0
        val saturation = (high - low).toDouble() / high
        if (value < 0.2) continue // Too dark to be a colour you can see.

        val weight = saturation * saturation * value
        weightSum += weight
        redSum += red * weight
        greenSum += green * weight
        blueSum += blue * weight
    }

    if (weightSum < MIN_WEIGHT) return null

    val red = redSum / weightSum
    val green = greenSum / weightSum
    val blue = blueSum / weightSum
    val brightest = maxOf(red, green, blue)
    if (brightest <= 0.0) return null

    // Make the glow bright enough to be seen on black, whatever the cover looked like.
    val scale = GLOW_BRIGHTNESS * 255.0 / brightest
    fun channel(value: Double): Int = (value * scale).toInt().coerceIn(0, 255)
    return (0xFF shl 24) or (channel(red) shl 16) or (channel(green) shl 8) or channel(blue)
}

private const val MIN_WEIGHT = 0.5
private const val GLOW_BRIGHTNESS = 0.9
