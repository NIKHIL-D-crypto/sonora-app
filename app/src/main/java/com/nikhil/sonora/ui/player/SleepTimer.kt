package com.nikhil.sonora.ui.player

import android.os.SystemClock
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nikhil.sonora.R
import com.nikhil.sonora.domain.SLEEP_TIMER_MINUTES
import com.nikhil.sonora.domain.SleepTimerState
import com.nikhil.sonora.domain.formatDuration
import com.nikhil.sonora.domain.sleepRemainingMs
import kotlinx.coroutines.delay

private fun remainingFor(state: SleepTimerState): Long =
    if (state is SleepTimerState.Countdown) {
        sleepRemainingMs(state.endAtMs, SystemClock.elapsedRealtime())
    } else {
        0L
    }

/** The sleep timer button on Now Playing. Shows the time left while the timer runs. */
@Composable
fun SleepTimerButton(
    state: SleepTimerState,
    onStartMinutes: (Int) -> Unit,
    onEndOfSong: () -> Unit,
    onCancel: () -> Unit,
) {
    var showDialog by rememberSaveable { mutableStateOf(false) }

    // Counts down on screen once a second while a timer is running.
    val remainingMs by produceState(initialValue = remainingFor(state), state) {
        value = remainingFor(state)
        while (state is SleepTimerState.Countdown) {
            value = sleepRemainingMs(state.endAtMs, SystemClock.elapsedRealtime())
            delay(500)
        }
    }
    val countdownText = formatDuration(remainingMs + 999L)

    val label = when (state) {
        SleepTimerState.Off -> stringResource(R.string.sleep_timer)
        is SleepTimerState.Countdown -> countdownText
        SleepTimerState.EndOfSong -> stringResource(R.string.sleep_label_end_of_song)
    }

    TextButton(onClick = { showDialog = true }) {
        Icon(
            painter = painterResource(R.drawable.ic_bedtime),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(label)
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(stringResource(R.string.sleep_timer)) },
            text = {
                Column {
                    val status = when (state) {
                        SleepTimerState.Off -> null
                        is SleepTimerState.Countdown ->
                            stringResource(R.string.sleep_status_countdown, countdownText)
                        SleepTimerState.EndOfSong -> stringResource(R.string.sleep_status_end_of_song)
                    }
                    if (status != null) {
                        Text(
                            text = status,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    SleepOption(
                        text = stringResource(R.string.sleep_off),
                        selected = state is SleepTimerState.Off,
                        onClick = {
                            showDialog = false
                            onCancel()
                        },
                    )
                    SLEEP_TIMER_MINUTES.forEach { minutes ->
                        SleepOption(
                            text = stringResource(R.string.sleep_minutes, minutes),
                            selected = false,
                            onClick = {
                                showDialog = false
                                onStartMinutes(minutes)
                            },
                        )
                    }
                    SleepOption(
                        text = stringResource(R.string.sleep_end_of_song),
                        selected = state is SleepTimerState.EndOfSong,
                        onClick = {
                            showDialog = false
                            onEndOfSong()
                        },
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text(stringResource(R.string.close))
                }
            },
        )
    }
}

@Composable
private fun SleepOption(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(modifier = Modifier.width(12.dp))
        Text(text)
    }
}
