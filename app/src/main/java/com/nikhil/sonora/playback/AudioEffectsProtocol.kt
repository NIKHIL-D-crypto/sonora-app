package com.nikhil.sonora.playback

import android.os.Bundle
import androidx.media3.session.SessionCommand
import com.nikhil.sonora.domain.AudioCapabilities
import com.nikhil.sonora.domain.AudioEffectsState
import com.nikhil.sonora.domain.AudioSettings
import com.nikhil.sonora.domain.EqualizerCaps

/**
 * How the app and the playback service talk about audio effects.
 * The app sends [command] either to ask for the current state or, with [KEY_APPLY] set,
 * together with new settings. The service always answers with the state written by
 * [stateToBundle].
 */
object AudioEffectsProtocol {
    const val ACTION = "com.nikhil.sonora.AUDIO_EFFECTS"

    private const val KEY_APPLY = "apply"

    private const val KEY_EQ_ENABLED = "eqEnabled"
    private const val KEY_PRESET = "preset"
    private const val KEY_BANDS = "bands"
    private const val KEY_BASS = "bass"
    private const val KEY_LOUDNESS = "loudness"
    private const val KEY_FADE = "fade"

    private const val KEY_HAS_EQ = "hasEq"
    private const val KEY_MIN_LEVEL = "minLevel"
    private const val KEY_MAX_LEVEL = "maxLevel"
    private const val KEY_CENTER_FREQS = "centerFreqs"
    private const val KEY_PRESET_NAMES = "presetNames"
    private const val KEY_HAS_BASS = "hasBass"
    private const val KEY_HAS_LOUDNESS = "hasLoudness"

    val command = SessionCommand(ACTION, Bundle.EMPTY)

    /** A request that only asks for the current state. */
    fun queryRequest(): Bundle = Bundle()

    /** A request that sets [settings]. */
    fun applyRequest(settings: AudioSettings): Bundle =
        settingsToBundle(settings).apply { putBoolean(KEY_APPLY, true) }

    fun isApplyRequest(args: Bundle): Boolean = args.getBoolean(KEY_APPLY, false)

    fun settingsToBundle(settings: AudioSettings): Bundle = Bundle().apply {
        putBoolean(KEY_EQ_ENABLED, settings.equalizerEnabled)
        putInt(KEY_PRESET, settings.presetIndex)
        putIntArray(KEY_BANDS, settings.bandLevelsMb.toIntArray())
        putInt(KEY_BASS, settings.bassStrength)
        putInt(KEY_LOUDNESS, settings.loudnessGainMb)
        putInt(KEY_FADE, settings.fadeMs)
    }

    fun settingsFromBundle(bundle: Bundle): AudioSettings = AudioSettings(
        equalizerEnabled = bundle.getBoolean(KEY_EQ_ENABLED, false),
        presetIndex = bundle.getInt(KEY_PRESET, -1),
        bandLevelsMb = bundle.getIntArray(KEY_BANDS)?.toList().orEmpty(),
        bassStrength = bundle.getInt(KEY_BASS, 0),
        loudnessGainMb = bundle.getInt(KEY_LOUDNESS, 0),
        fadeMs = bundle.getInt(KEY_FADE, 0),
    )

    fun stateToBundle(state: AudioEffectsState): Bundle =
        settingsToBundle(state.settings).apply {
            val caps = state.capabilities
            val equalizer = caps.equalizer
            putBoolean(KEY_HAS_EQ, equalizer != null)
            if (equalizer != null) {
                putInt(KEY_MIN_LEVEL, equalizer.minLevelMb)
                putInt(KEY_MAX_LEVEL, equalizer.maxLevelMb)
                putIntArray(KEY_CENTER_FREQS, equalizer.centerFreqsMilliHz.toIntArray())
                putStringArray(KEY_PRESET_NAMES, equalizer.presetNames.toTypedArray())
            }
            putBoolean(KEY_HAS_BASS, caps.bassBoost)
            putBoolean(KEY_HAS_LOUDNESS, caps.loudness)
        }

    fun stateFromBundle(bundle: Bundle): AudioEffectsState {
        val equalizer = if (bundle.getBoolean(KEY_HAS_EQ, false)) {
            EqualizerCaps(
                minLevelMb = bundle.getInt(KEY_MIN_LEVEL, 0),
                maxLevelMb = bundle.getInt(KEY_MAX_LEVEL, 0),
                centerFreqsMilliHz = bundle.getIntArray(KEY_CENTER_FREQS)?.toList().orEmpty(),
                presetNames = bundle.getStringArray(KEY_PRESET_NAMES)?.toList().orEmpty(),
            )
        } else {
            null
        }
        return AudioEffectsState(
            capabilities = AudioCapabilities(
                equalizer = equalizer,
                bassBoost = bundle.getBoolean(KEY_HAS_BASS, false),
                loudness = bundle.getBoolean(KEY_HAS_LOUDNESS, false),
            ),
            settings = settingsFromBundle(bundle),
        )
    }
}
