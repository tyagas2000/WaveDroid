package com.wavedroid.app.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.wavedroid.app.domain.model.EqualizerState
import com.wavedroid.app.ui.i18n.LocalStrings

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EqualizerSheet(
    state: EqualizerState,
    onDismiss: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectPreset: (Int) -> Unit,
    onBandLevelChange: (bandIndex: Int, levelMb: Int) -> Unit,
    onToggleBassBoost: (Boolean) -> Unit = {},
    onBassBoostStrength: (Int) -> Unit = {},
    onToggleVirtualizer: (Boolean) -> Unit = {},
    onVirtualizerStrength: (Int) -> Unit = {},
    onToggleLoudness: (Boolean) -> Unit = {},
    onLoudnessGain: (Int) -> Unit = {}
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.equalizerSheetTitle,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = if (state.isSupported) strings.equalizerSupportedDesc else strings.equalizerUnsupportedDesc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = state.enabled,
                    onCheckedChange = onToggleEnabled,
                    enabled = state.isSupported
                )
            }

            if (state.isSupported) {
                Spacer(modifier = Modifier.height(14.dp))

                if (state.presets.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.presets.forEachIndexed { index, name ->
                            FilterChip(
                                selected = state.currentPreset == index,
                                onClick = { onSelectPreset(index) },
                                enabled = state.enabled,
                                label = { Text(name) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }

                state.bands.forEach { band ->
                    val freqLabel = if (band.centerFreqHz >= 1000) {
                        "${band.centerFreqHz / 1000} kHz"
                    } else {
                        "${band.centerFreqHz} Hz"
                    }
                    val dbValue = band.currentLevelMb / 100
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = freqLabel,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "${if (dbValue > 0) "+" else ""}$dbValue dB",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = band.currentLevelMb.toFloat(),
                            onValueChange = { onBandLevelChange(band.bandIndex, it.toInt()) },
                            valueRange = band.minLevelMb.toFloat()..band.maxLevelMb.toFloat(),
                            enabled = state.enabled
                        )
                    }
                }
            }

            if (state.bassBoostSupported || state.virtualizerSupported || state.loudnessSupported) {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = strings.audioEffectsTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(10.dp))

                if (state.bassBoostSupported) {
                    EffectSliderRow(
                        title = strings.bassBoostTitle,
                        enabled = state.bassBoostEnabled,
                        value = state.bassBoostStrength,
                        valueText = "${state.bassBoostStrength / 10}%",
                        offText = strings.off,
                        onToggle = onToggleBassBoost,
                        onValueChange = onBassBoostStrength
                    )
                }

                if (state.virtualizerSupported) {
                    EffectSliderRow(
                        title = strings.virtualizerTitle,
                        enabled = state.virtualizerEnabled,
                        value = state.virtualizerStrength,
                        valueText = "${state.virtualizerStrength / 10}%",
                        offText = strings.off,
                        onToggle = onToggleVirtualizer,
                        onValueChange = onVirtualizerStrength
                    )
                }

                if (state.loudnessSupported) {
                    EffectSliderRow(
                        title = strings.loudnessTitle,
                        enabled = state.loudnessEnabled,
                        value = state.loudnessGainMb,
                        valueText = "+${state.loudnessGainMb / 100} dB",
                        offText = strings.off,
                        onToggle = onToggleLoudness,
                        onValueChange = onLoudnessGain
                    )
                }
            }
        }
    }
}

@Composable
private fun EffectSliderRow(
    title: String,
    enabled: Boolean,
    value: Int,
    valueText: String,
    offText: String,
    onToggle: (Boolean) -> Unit,
    onValueChange: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = if (enabled) valueText else offText,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = enabled, onCheckedChange = onToggle)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.toInt()) },
            valueRange = 0f..1000f,
            enabled = enabled
        )
    }
}
