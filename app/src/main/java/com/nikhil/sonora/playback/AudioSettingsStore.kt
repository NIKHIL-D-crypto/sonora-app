package com.nikhil.sonora.playback

import android.content.Context
import com.nikhil.sonora.domain.AudioSettings
import com.nikhil.sonora.domain.MAX_BASS_STRENGTH
import com.nikhil.sonora.domain.MAX_LOUDNESS_GAIN_MB
import com.nikhil.sonora.domain.decodeIntList
import com.nikhil.sonora.domain.encodeIntList

/** Keeps the equalizer, bass, loudness and fade settings between app starts. */
class AudioSettingsStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("sonora_audio", Context.MODE_PRIVATE)

    fun load(): AudioSettings = AudioSettings(
        equalizerEnabled = prefs.getBoolean(KEY_EQ_ENABLED, false),
        presetIndex = prefs.getInt(KEY_PRESET, -1),
        bandLevelsMb = decodeIntList(prefs.getString(KEY_BANDS, null)),
        bassStrength = prefs.getInt(KEY_BASS, 0).coerceIn(0, MAX_BASS_STRENGTH),
        loudnessGainMb = prefs.getInt(KEY_LOUDNESS, 0).coerceIn(0, MAX_LOUDNESS_GAIN_MB),
        fadeMs = prefs.getInt(KEY_FADE, 0).coerceAtLeast(0),
    )

    fun save(settings: AudioSettings) {
        prefs.edit()
            .putBoolean(KEY_EQ_ENABLED, settings.equalizerEnabled)
            .putInt(KEY_PRESET, settings.presetIndex)
            .putString(KEY_BANDS, encodeIntList(settings.bandLevelsMb))
            .putInt(KEY_BASS, settings.bassStrength)
            .putInt(KEY_LOUDNESS, settings.loudnessGainMb)
            .putInt(KEY_FADE, settings.fadeMs)
            .apply()
    }

    private companion object {
        const val KEY_EQ_ENABLED = "eq_enabled"
        const val KEY_PRESET = "eq_preset"
        const val KEY_BANDS = "eq_bands"
        const val KEY_BASS = "bass_strength"
        const val KEY_LOUDNESS = "loudness_gain"
        const val KEY_FADE = "fade_ms"
    }
}
