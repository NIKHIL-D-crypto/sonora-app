package com.nikhil.sonora.ui.equalizer

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nikhil.sonora.R
import com.nikhil.sonora.domain.AudioEffectsState
import com.nikhil.sonora.domain.AudioSettings
import com.nikhil.sonora.domain.EqualizerCaps
import com.nikhil.sonora.domain.FADE_OPTIONS_MS
import com.nikhil.sonora.domain.MAX_BASS_STRENGTH
import com.nikhil.sonora.domain.MAX_LOUDNESS_GAIN_MB
import com.nikhil.sonora.domain.formatBandFrequency
import com.nikhil.sonora.domain.formatGainDb
import com.nikhil.sonora.domain.normalizeBandLevels
import kotlin.math.roundToInt

/**
 * Equalizer, bass boost, loudness boost and the fade between songs.
 * [state] is null while the playback service has not answered yet. Sliders call [onPreview]
 * while they move and [onCommit] when they are let go, which is when the change is applied.
 */
@Composable
fun EqualizerScreen(
    state: AudioEffectsState?,
    onBack: () -> Unit,
    onPreview: (AudioSettings) -> Unit,
    onCommit: () -> Unit,
) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, top = 8.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_back),
                        contentDescription = stringResource(R.string.back),
                    )
                }
                Text(
                    text = stringResource(R.string.equalizer_title),
                    style = MaterialTheme.typography.headlineSmall,
                )
            }

            if (state == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            } else {
                val settings = state.settings
                val caps = state.capabilities

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                ) {
                    EqualizerSection(
                        caps = caps.equalizer,
                        settings = settings,
                        onPreview = onPreview,
                        onCommit = onCommit,
                    )

                    if (caps.bassBoost) {
                        SectionTitle(stringResource(R.string.bass_boost))
                        EffectSlider(
                            label = stringResource(R.string.bass_boost),
                            valueText = "${settings.bassStrength / 10}%",
                            value = settings.bassStrength.toFloat(),
                            valueRange = 0f..MAX_BASS_STRENGTH.toFloat(),
                            enabled = true,
                            onValueChange = { onPreview(settings.copy(bassStrength = it.roundToInt())) },
                            onValueChangeFinished = onCommit,
                        )
                    }

                    if (caps.loudness) {
                        SectionTitle(stringResource(R.string.loudness_boost))
                        EffectSlider(
                            label = stringResource(R.string.loudness_boost),
                            valueText = formatGainDb(settings.loudnessGainMb),
                            value = settings.loudnessGainMb.toFloat(),
                            valueRange = 0f..MAX_LOUDNESS_GAIN_MB.toFloat(),
                            enabled = true,
                            onValueChange = { onPreview(settings.copy(loudnessGainMb = it.roundToInt())) },
                            onValueChangeFinished = onCommit,
                        )
                    }

                    SectionTitle(stringResource(R.string.fade_title))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FADE_OPTIONS_MS.forEach { fadeMs ->
                            FilterChip(
                                selected = settings.fadeMs == fadeMs,
                                onClick = {
                                    onPreview(settings.copy(fadeMs = fadeMs))
                                    onCommit()
                                },
                                label = {
                                    Text(
                                        if (fadeMs == 0) {
                                            stringResource(R.string.fade_off)
                                        } else {
                                            stringResource(R.string.fade_seconds, fadeMs / 1000)
                                        },
                                    )
                                },
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.fade_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )

                    Text(
                        text = stringResource(R.string.effects_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 24.dp, bottom = 24.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EqualizerSection(
    caps: EqualizerCaps?,
    settings: AudioSettings,
    onPreview: (AudioSettings) -> Unit,
    onCommit: () -> Unit,
) {
    if (caps == null) {
        SectionTitle(stringResource(R.string.equalizer_title))
        Text(
            text = stringResource(R.string.equalizer_not_supported),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.equalizer_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = settings.equalizerEnabled,
            onCheckedChange = { enabled ->
                onPreview(settings.copy(equalizerEnabled = enabled))
                onCommit()
            },
        )
    }

    if (caps.presetNames.isNotEmpty()) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            caps.presetNames.forEachIndexed { index, name ->
                FilterChip(
                    selected = settings.equalizerEnabled && settings.presetIndex == index,
                    onClick = {
                        // Picking a preset also turns the equalizer on.
                        onPreview(settings.copy(equalizerEnabled = true, presetIndex = index))
                        onCommit()
                    },
                    label = { Text(name) },
                )
            }
        }
    }

    if (caps.maxLevelMb > caps.minLevelMb && caps.bandCount > 0) {
        val levels = normalizeBandLevels(
            settings.bandLevelsMb,
            caps.bandCount,
            caps.minLevelMb,
            caps.maxLevelMb,
        )
        Spacer(modifier = Modifier.height(8.dp))
        caps.centerFreqsMilliHz.forEachIndexed { band, freq ->
            EffectSlider(
                label = formatBandFrequency(freq),
                valueText = formatGainDb(levels[band]),
                value = levels[band].toFloat(),
                valueRange = caps.minLevelMb.toFloat()..caps.maxLevelMb.toFloat(),
                enabled = settings.equalizerEnabled,
                onValueChange = { newValue ->
                    val changed = levels.toMutableList()
                    changed[band] = newValue.roundToInt()
                    // Moving a band by hand means the levels no longer match a preset.
                    onPreview(settings.copy(presetIndex = -1, bandLevelsMb = changed))
                },
                onValueChangeFinished = onCommit,
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 24.dp, bottom = 4.dp),
    )
}

@Composable
private fun EffectSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            valueRange = valueRange,
            onValueChangeFinished = onValueChangeFinished,
        )
    }
}
