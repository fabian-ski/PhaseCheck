package com.phasecheck.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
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
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Manual test sounds", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Tap any sound to loop it and check your speakers by ear or by watching the cone.",
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.TextSecondary
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(AppColors.Surface)
                .border(1.dp, AppColors.Border, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Test volume", style = MaterialTheme.typography.titleMedium)
                Text("${(state.manualVolume * 100).roundToInt()}%", style = MaterialTheme.typography.bodySmall, color = AppColors.AccentBlue)
            }
            Slider(
                value = state.manualVolume,
                onValueChange = onVolumeChange,
                valueRange = 0.05f..0.85f,
                colors = SliderDefaults.colors(
                    thumbColor = AppColors.AccentBlue,
                    activeTrackColor = AppColors.AccentBlue
                )
            )
        }

        SectionGroup(
            title = "Which side is which?",
            subtitle = "Confirm Left plays from the left and Right from the right.",
            items = listOf(ManualSignalKind.LEFT_TONE, ManualSignalKind.RIGHT_TONE),
            active = state.activeManualSignal,
            onToggle = onToggleTone
        )

        SectionGroup(
            title = "Does the bass sound full?",
            subtitle = "Switch between these two — 'In-Phase' should sound much fuller & centered.",
            items = listOf(ManualSignalKind.BOTH_IN_PHASE, ManualSignalKind.BOTH_OUT_OF_PHASE),
            active = state.activeManualSignal,
            onToggle = onToggleTone
        )

        SectionGroup(
            title = "Center speaker (optional)",
            subtitle = "Switch receiver to Dolby Surround or Multi-Ch Stereo first, then pop the grille off to watch the cone move OUTWARD.",
            items = listOf(
                ManualSignalKind.CENTER_TONE,
                ManualSignalKind.CENTER_PULSE
            ),
            active = state.activeManualSignal,
            onToggle = onToggleTone
        )

        SectionGroup(
            title = "Extra checks",
            subtitle = "Full-range hiss for tweeters, or gentle pops to see the woofer push OUTWARD first.",
            items = listOf(
                ManualSignalKind.LEFT_PINK,
                ManualSignalKind.RIGHT_PINK,
                ManualSignalKind.LEFT_PULSE,
                ManualSignalKind.RIGHT_PULSE
            ),
            active = state.activeManualSignal,
            onToggle = onToggleTone
        )

        state.errorMessage?.let { err ->
            Text(err, color = AppColors.AccentRed, style = MaterialTheme.typography.bodySmall)
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun SectionGroup(
    title: String,
    subtitle: String,
    items: List<ManualSignalKind>,
    active: ManualSignalKind?,
    onToggle: (ManualSignalKind) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
        items.forEach { kind ->
            val isPlaying = active == kind
            val accent = when {
                isPlaying -> AppColors.AccentGreen
                kind == ManualSignalKind.BOTH_OUT_OF_PHASE -> AppColors.AccentAmber
                else -> AppColors.AccentBlue
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isPlaying) accent.copy(alpha = 0.14f) else AppColors.Surface)
                    .border(
                        width = if (isPlaying) 1.5.dp else 1.dp,
                        color = if (isPlaying) accent else AppColors.Border,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable { onToggle(kind) }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(kind.label, style = MaterialTheme.typography.titleMedium)
                    Text(kind.subtitle, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.width(12.dp))
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Stop" else "Play",
                    tint = accent
                )
            }
        }
    }
}
