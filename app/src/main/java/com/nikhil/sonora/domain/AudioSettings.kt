package com.nikhil.sonora.domain

import java.util.Locale

/** Fade lengths offered for song changes, in milliseconds. 0 means no fade. */
val FADE_OPTIONS_MS = listOf(0, 2_000, 4_000)

const val MAX_BASS_STRENGTH = 1000

/** The loudness boost goes up to 10 dB. Android counts gain in millibels (1 dB = 100 mB). */
const val MAX_LOUDNESS_GAIN_MB = 1000

/** Everything the user can set on the Equalizer screen. */
data class AudioSettings(
    val equalizerEnabled: Boolean = false,
    /** Index of the chosen preset, or -1 when the band levels were set by hand. */
    val presetIndex: Int = -1,
    /** One level per band in millibels. */
    val bandLevelsMb: List<Int> = emptyList(),
    val bassStrength: Int = 0,
    val loudnessGainMb: Int = 0,
    val fadeMs: Int = 0,
)

/** What this phone's equalizer can do. */
data class EqualizerCaps(
    val minLevelMb: Int,
    val maxLevelMb: Int,
    val centerFreqsMilliHz: List<Int>,
    val presetNames: List<String>,
) {
    val bandCount: Int get() = centerFreqsMilliHz.size
}

/** Which audio effects this phone offers. A null equalizer means it has none. */
data class AudioCapabilities(
    val equalizer: EqualizerCaps? = null,
    val bassBoost: Boolean = false,
    val loudness: Boolean = false,
)

data class AudioEffectsState(
    val capabilities: AudioCapabilities,
    val settings: AudioSettings,
)

/** Exactly [bandCount] levels, missing ones set to 0 and all kept inside the allowed range. */
fun normalizeBandLevels(levels: List<Int>, bandCount: Int, minMb: Int, maxMb: Int): List<Int> =
    List(bandCount) { index -> (levels.getOrNull(index) ?: 0).coerceIn(minMb, maxMb) }

fun encodeIntList(values: List<Int>): String = values.joinToString(",")

fun decodeIntList(text: String?): List<Int> =
    text?.split(",")?.mapNotNull { it.trim().toIntOrNull() }.orEmpty()

/** A band's centre frequency (Android gives milliHertz) as text: "60 Hz", "3.6 kHz", "14 kHz". */
fun formatBandFrequency(milliHz: Int): String {
    val hz = milliHz / 1000
    return when {
        hz < 1000 -> "$hz Hz"
        hz % 1000 == 0 -> "${hz / 1000} kHz"
        else -> String.format(Locale.ROOT, "%.1f kHz", hz / 1000.0)
    }
}

/** A level in millibels as text: "+3 dB", "-2 dB", "+1.5 dB", "0 dB". */
fun formatGainDb(levelMb: Int): String =
    when {
        levelMb == 0 -> "0 dB"
        levelMb % 100 == 0 -> String.format(Locale.ROOT, "%+d dB", levelMb / 100)
        else -> String.format(Locale.ROOT, "%+.1f dB", levelMb / 100.0)
    }

/**
 * Volume for the fade at song changes: rises from silence over the first [fadeMs] of a song
 * and falls to silence over the last [fadeMs]. Very short songs use a shorter fade.
 */
fun songFadeVolume(positionMs: Long, durationMs: Long, fadeMs: Long): Float {
    if (fadeMs <= 0L || durationMs <= 0L) return 1f
    val fade = minOf(fadeMs, durationMs / 3).coerceAtLeast(1L)
    val remainingMs = durationMs - positionMs
    val fadeIn = (positionMs.toFloat() / fade).coerceIn(0f, 1f)
    val fadeOut = (remainingMs.toFloat() / fade).coerceIn(0f, 1f)
    return minOf(fadeIn, fadeOut)
}
