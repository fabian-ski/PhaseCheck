package com.phasecheck.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.phasecheck.app.ui.theme.AppRadii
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
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Manual tones", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Loop individual test signals to check by ear or watch woofer movement",
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.TextSecondary
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(AppRadii.Card))
                .background(AppColors.Surface)
                .border(1.dp, AppColors.Hairline, RoundedCornerShape(AppRadii.Card))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Output level", style = MaterialTheme.typography.titleMedium)
                Text(
                    "${(state.manualVolume * 100).roundToInt()}%",
                    style = AppType.MonoMeta,
                    color = AppColors.TextPrimary
                )
            }
            Slider(
                value = state.manualVolume,
                onValueChange = onVolumeChange,
                valueRange = 0.05f..0.85f,
                colors = SliderDefaults.colors(
                    thumbColor = AppColors.TextPrimary,
                    activeTrackColor = AppColors.Accent,
                    inactiveTrackColor = AppColors.SurfaceRaised
                )
            )
        }

        SignalSection(
            title = "Channel check",
            items = listOf(ManualSignalKind.LEFT_TONE, ManualSignalKind.RIGHT_TONE),
            active = state.activeManualSignal,
            onToggle = onToggleTone
        )

        SignalSection(
            title = "Bass phase",
            items = listOf(ManualSignalKind.BOTH_IN_PHASE, ManualSignalKind.BOTH_OUT_OF_PHASE),
            active = state.activeManualSignal,
            onToggle = onToggleTone
        )

        SignalSection(
            title = "Center speaker",
            items = listOf(ManualSignalKind.CENTER_TONE, ManualSignalKind.CENTER_PULSE),
            active = state.activeManualSignal,
            onToggle = onToggleTone
        )

        SignalSection(
            title = "Driver checks",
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
            Text(err, color = AppColors.Negative, style = MaterialTheme.typography.bodySmall)
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SignalSection(
    title: String,
    items: List<ManualSignalKind>,
    active: ManualSignalKind?,
    onToggle: (ManualSignalKind) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = AppColors.TextMuted)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(AppRadii.Card))
                .background(AppColors.Surface)
                .border(1.dp, AppColors.Hairline, RoundedCornerShape(AppRadii.Card))
        ) {
            items.forEachIndexed { idx, kind ->
                val isPlaying = active == kind
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isPlaying) AppColors.SurfaceRaised else AppColors.Surface)
                        .clickable { onToggle(kind) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (isPlaying) AppColors.Accent else AppColors.HairlineStrong)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(kind.label, style = MaterialTheme.typography.titleMedium)
                        Text(kind.subtitle, style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted)
                    }
                    Spacer(Modifier.width(12.dp))
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Stop" else "Play",
                        tint = if (isPlaying) AppColors.Accent else AppColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (idx < items.lastIndex) {
                    HorizontalDivider(color = AppColors.Hairline, thickness = 1.dp)
                }
            }
        }
    }
}
