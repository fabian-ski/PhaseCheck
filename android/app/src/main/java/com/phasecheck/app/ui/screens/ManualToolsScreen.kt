package com.phasecheck.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.phasecheck.app.PhaseCheckUiState
import com.phasecheck.app.audio.ManualSignalKind
import com.phasecheck.app.ui.theme.AppColors
import com.phasecheck.app.ui.theme.AppType
import kotlin.math.roundToInt

@Composable
fun ManualToolsScreen(
    state: PhaseCheckUiState,
    onToggleTone: (ManualSignalKind) -> Unit,
    onVolumeChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Manual tones", style = MaterialTheme.typography.headlineLarge)
            Text(
                "Loop a single signal to check left and right by ear or watch a woofer cone move outward",
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.InkSecondary
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Output level", style = MaterialTheme.typography.titleSmall, color = AppColors.InkMuted)
                Text("${(state.manualVolume * 100).roundToInt()}%", style = AppType.MonoMeta, color = AppColors.Ink)
            }
            Slider(
                value = state.manualVolume,
                onValueChange = onVolumeChange,
                valueRange = 0.05f..0.85f,
                colors = SliderDefaults.colors(
                    thumbColor = AppColors.Ink,
                    activeTrackColor = AppColors.TerminalRed,
                    inactiveTrackColor = AppColors.PaperRecessed
                )
            )
        }

        ToneGroup("Channel check", listOf(ManualSignalKind.LEFT_TONE, ManualSignalKind.RIGHT_TONE), state.activeManualSignal, onToggleTone)
        ToneGroup("Bass phase", listOf(ManualSignalKind.BOTH_IN_PHASE, ManualSignalKind.BOTH_OUT_OF_PHASE), state.activeManualSignal, onToggleTone)
        ToneGroup("Center speaker", listOf(ManualSignalKind.CENTER_TONE, ManualSignalKind.CENTER_PULSE), state.activeManualSignal, onToggleTone)
        ToneGroup(
            "Driver checks",
            listOf(ManualSignalKind.LEFT_PINK, ManualSignalKind.RIGHT_PINK, ManualSignalKind.LEFT_PULSE, ManualSignalKind.RIGHT_PULSE),
            state.activeManualSignal,
            onToggleTone
        )

        state.errorMessage?.let { err ->
            Text(err, color = AppColors.TerminalRed, style = MaterialTheme.typography.bodySmall)
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ToneGroup(
    title: String,
    items: List<ManualSignalKind>,
    active: ManualSignalKind?,
    onToggle: (ManualSignalKind) -> Unit
) {
    Column {
        Text(title, style = MaterialTheme.typography.titleSmall, color = AppColors.InkMuted)
        Spacer(Modifier.height(6.dp))
        HorizontalDivider(color = AppColors.Hairline, thickness = 1.dp)
        items.forEach { kind ->
            val isPlaying = active == kind
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isPlaying) AppColors.PaperRecessed else AppColors.Paper)
                    .clickable { onToggle(kind) }
                    .padding(vertical = 12.dp, horizontal = if (isPlaying) 8.dp else 0.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isPlaying) AppColors.TerminalRed else AppColors.HairlineStrong)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(kind.label, style = MaterialTheme.typography.titleMedium)
                    Text(kind.subtitle, style = MaterialTheme.typography.bodySmall, color = AppColors.InkMuted)
                }
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Stop" else "Play",
                    tint = if (isPlaying) AppColors.TerminalRed else AppColors.InkSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            HorizontalDivider(color = AppColors.Hairline, thickness = 1.dp)
        }
    }
}
