package com.mochyy.mochymusic.ui.player

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerBottomSheet(onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val bass by AudioEffectsController.currentBass.collectAsState()
    val surround by AudioEffectsController.currentSurround.collectAsState()
    val bands by AudioEffectsController.currentBands.collectAsState()
    val activePreset by AudioEffectsController.activePresetName.collectAsState()
    val range = remember { AudioEffectsController.getBandLevelRange() }
    val minLvl = range[0].toFloat()
    val maxLvl = range[1].toFloat()
    val labels = listOf("60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz")
    val attached = AudioEffectsController.isAttached()

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Equalizer, Bass & Surround",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = if (attached) "Active on current playback · Preset: $activePreset"
                        else "Start playing a song to hear live changes",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (attached) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = {
                        AudioEffectsController.presets.firstOrNull()?.let { AudioEffectsController.applyPresetProfile(it) }
                    },
                ) {
                    Text("Reset")
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AudioEffectsController.presets.forEach { preset ->
                    FilterChip(
                        selected = activePreset == preset.label,
                        onClick = { AudioEffectsController.applyPresetProfile(preset) },
                        label = { Text(preset.label) },
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = "Bass Boost: ${(bass / 10)}%",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            )
            Slider(
                value = bass.toFloat(),
                onValueChange = { AudioEffectsController.setBassStrength(it.toInt().toShort()) },
                valueRange = 0f..1000f,
            )

            Text(
                text = "3D Surround: ${(surround / 10)}%" +
                    if (!AudioEffectsController.isSurroundSupported() && attached) " (not supported on device)" else "",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            )
            Slider(
                value = surround.toFloat(),
                onValueChange = { AudioEffectsController.setSurroundStrength(it.toInt().toShort()) },
                valueRange = 0f..1000f,
            )

            labels.forEachIndexed { idx, label ->
                val level = bands.getOrElse(idx) { 0 }.toFloat()
                Text(
                    text = "$label  (${if (level >= 0) "+" else ""}${(level / 100).toInt()} dB)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Slider(
                    value = level,
                    onValueChange = { AudioEffectsController.setBandLevel(idx.toShort(), it.toInt().toShort()) },
                    valueRange = minLvl..maxLvl,
                )
            }
        }
    }
}
