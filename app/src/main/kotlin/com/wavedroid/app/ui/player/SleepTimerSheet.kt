package com.wavedroid.app.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.wavedroid.app.ui.i18n.LocalStrings
import com.wavedroid.app.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SleepTimerSheet(
    remainingMs: Long?,
    endOfTrack: Boolean,
    playbackSpeed: Float,
    onDismiss: () -> Unit,
    onSelectMinutes: (Int) -> Unit,
    onSelectEndOfTrack: () -> Unit,
    onCancelTimer: () -> Unit,
    onSpeedChange: (Float) -> Unit
) {
    val strings = LocalStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = strings.sleepTimerTitle,
                style = MaterialTheme.typography.titleLarge
            )

            Spacer(modifier = Modifier.height(6.dp))

            val statusText = when {
                endOfTrack -> strings.timerEndOfTrackStatus
                remainingMs != null && remainingMs > 0L -> strings.timerRemainingFn(FormatUtils.formatDurationMs(remainingMs))
                else -> strings.timerOffStatus
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = if (remainingMs != null || endOfTrack) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(5, 10, 15, 30, 45, 60).forEach { mins ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            onSelectMinutes(mins)
                            onDismiss()
                        },
                        label = { Text(strings.minutesShortFn(mins)) }
                    )
                }
                FilterChip(
                    selected = endOfTrack,
                    onClick = {
                        onSelectEndOfTrack()
                        onDismiss()
                    },
                    label = { Text(strings.endOfTrackChip) }
                )
            }

            if (remainingMs != null || endOfTrack) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onCancelTimer,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(strings.cancelTimer)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = strings.playbackSpeedFn(playbackSpeed),
                style = MaterialTheme.typography.titleMedium
            )
            Slider(
                value = playbackSpeed,
                onValueChange = onSpeedChange,
                valueRange = 0.5f..2.0f,
                steps = 5
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { speed ->
                    FilterChip(
                        selected = kotlin.math.abs(playbackSpeed - speed) < 0.05f,
                        onClick = { onSpeedChange(speed) },
                        label = { Text("${speed}x") }
                    )
                }
            }
        }
    }
}
