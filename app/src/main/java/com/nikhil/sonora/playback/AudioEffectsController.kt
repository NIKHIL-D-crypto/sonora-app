package com.nikhil.sonora.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import com.nikhil.sonora.domain.AudioCapabilities
import com.nikhil.sonora.domain.AudioSettings
import com.nikhil.sonora.domain.EqualizerCaps
import com.nikhil.sonora.domain.MAX_BASS_STRENGTH
import com.nikhil.sonora.domain.MAX_LOUDNESS_GAIN_MB
import com.nikhil.sonora.domain.normalizeBandLevels

/**
 * Android's built-in equalizer, bass boost and loudness boost, attached to the player's
 * audio session. Phones differ a lot, so anything the phone does not support is simply
 * left out of [capabilities], and no call here is allowed to crash the app.
 */
class AudioEffectsController(audioSessionId: Int) {

    private var equalizer: Equalizer? = create { Equalizer(0, audioSessionId) }

    private var bassBoost: BassBoost? = create { BassBoost(0, audioSessionId) }.let { effect ->
        if (effect != null && !effect.strengthSupported) {
            effect.release()
            null
        } else {
            effect
        }
    }

    private var loudness: LoudnessEnhancer? = create { LoudnessEnhancer(audioSessionId) }

    val capabilities: AudioCapabilities = AudioCapabilities(
        equalizer = equalizer?.let { eq ->
            try {
                val range = eq.bandLevelRange
                EqualizerCaps(
                    minLevelMb = range[0].toInt(),
                    maxLevelMb = range[1].toInt(),
                    centerFreqsMilliHz = List(eq.numberOfBands.toInt()) { band ->
                        eq.getCenterFreq(band.toShort())
                    },
                    presetNames = List(eq.numberOfPresets.toInt()) { preset ->
                        eq.getPresetName(preset.toShort())
                    },
                )
            } catch (e: Exception) {
                null
            }
        },
        bassBoost = bassBoost != null,
        loudness = loudness != null,
    )

    /**
     * Applies [settings] and returns what is really set now. If a preset is chosen, the
     * returned band levels are the preset's levels, so the sliders can show them.
     */
    fun applySettings(settings: AudioSettings): AudioSettings {
        var effective = settings

        val eq = equalizer
        val caps = capabilities.equalizer
        if (eq != null && caps != null) {
            try {
                eq.setEnabled(settings.equalizerEnabled)
                val usePreset = settings.presetIndex in caps.presetNames.indices
                if (usePreset) {
                    eq.usePreset(settings.presetIndex.toShort())
                } else {
                    normalizeBandLevels(
                        settings.bandLevelsMb,
                        caps.bandCount,
                        caps.minLevelMb,
                        caps.maxLevelMb,
                    ).forEachIndexed { band, level ->
                        eq.setBandLevel(band.toShort(), level.toShort())
                    }
                }
                effective = effective.copy(
                    presetIndex = if (usePreset) settings.presetIndex else -1,
                    bandLevelsMb = List(caps.bandCount) { band -> eq.getBandLevel(band.toShort()).toInt() },
                )
            } catch (e: Exception) {
                // This phone refused the setting: keep going without the equalizer change.
            }
        }

        bassBoost?.let { effect ->
            try {
                val strength = settings.bassStrength.coerceIn(0, MAX_BASS_STRENGTH)
                effect.setStrength(strength.toShort())
                effect.setEnabled(strength > 0)
            } catch (e: Exception) {
                // Not supported right now.
            }
        }

        loudness?.let { effect ->
            try {
                val gain = settings.loudnessGainMb.coerceIn(0, MAX_LOUDNESS_GAIN_MB)
                effect.setTargetGain(gain)
                effect.setEnabled(gain > 0)
            } catch (e: Exception) {
                // Not supported right now.
            }
        }

        return effective
    }

    fun release() {
        equalizer?.release()
        bassBoost?.release()
        loudness?.release()
        equalizer = null
        bassBoost = null
        loudness = null
    }

    private companion object {
        /** Builds an effect, or returns null if this phone cannot provide it. */
        fun <T> create(block: () -> T): T? =
            try {
                block()
            } catch (e: Exception) {
                null
            }
    }
}
