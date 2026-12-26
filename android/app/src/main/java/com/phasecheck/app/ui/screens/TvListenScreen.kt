package com.phasecheck.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.phasecheck.app.PhaseCheckUiState
import com.phasecheck.app.audio.ChannelConfirm
import com.phasecheck.app.audio.FileExporter
import com.phasecheck.app.audio.TestStage
import com.phasecheck.app.ui.components.FriendlySoundMeter
import com.phasecheck.app.ui.components.SpeakerStageVisualizer
import com.phasecheck.app.ui.theme.AppColors
import com.phasecheck.app.ui.theme.AppRadii

@Composable
fun TvListenScreen(
    state: PhaseCheckUiState,
    onStartListening: () -> Unit,
    onStop: () -> Unit,
    onShareWav: (FileExporter.ExportTrack) -> Unit,
    onConfirmChannels: (ChannelConfirm) -> Unit,
    onShareSummary: (String) -> Unit
) {
    var showAdvanced by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("TV sync", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Play the test file on your TV while this phone listens",
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.TextSecondary
            )
        }

        // Step 1: Share test audio
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(AppRadii.Panel))
                .background(AppColors.Surface)
                .border(1.dp, AppColors.Hairline, RoundedCornerShape(AppRadii.Panel))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Step 1 · Send test audio", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Export a lossless 48 kHz WAV for USB, Plex, or Cast",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.TextMuted
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TvShareButton(
                    label = "Full WAV",
                    onClick = { onShareWav(FileExporter.ExportTrack.FULL) },
                    modifier = Modifier.weight(1f)
                )
                TvShareButton(
                    label = "Pulses WAV",
                    onClick = { onShareWav(FileExporter.ExportTrack.CLOSE_MIC) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        val leftActive = state.stage == TestStage.CAPTURING_LEFT || state.stage == TestStage.CAPTURING_PHASE
        val rightActive = state.stage == TestStage.CAPTURING_RIGHT || state.stage == TestStage.CAPTURING_PHASE
        val stageHint = when (state.stage) {
            TestStage.WAITING_FOR_LEFT_MARKER -> "Waiting for playback to begin"
            TestStage.CAPTURING_LEFT -> "Listening to left speaker"
            TestStage.WAITING_FOR_RIGHT_MARKER -> "Waiting for right speaker"
            TestStage.CAPTURING_RIGHT -> "Listening to right speaker"
            TestStage.WAITING_FOR_PHASE_MARKER -> "Waiting for phase check"
            TestStage.CAPTURING_PHASE -> "Comparing bass sum across both speakers"
            TestStage.ANALYZING -> "Analyzing recording"
            else -> "Step 2 — start listening, then press play on your TV"
        }

        SpeakerStageVisualizer(
            leftActive = leftActive,
            rightActive = rightActive,
            statusHint = stageHint,
            isListening = state.isRunning
        )

        if (state.isRunning) {
            FriendlySoundMeter(metrics = state.liveMetrics, isActive = true)
            LinearProgressIndicator(
                progress = { state.progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = AppColors.Accent,
                trackColor = AppColors.SurfaceRaised
            )
        }

        state.errorMessage?.let { err ->
            Text(err, color = AppColors.Negative, style = MaterialTheme.typography.bodySmall)
        }

        if (state.isRunning) {
            OutlinedButton(
                onClick = onStop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(AppRadii.Control),
                border = BorderStroke(1.dp, AppColors.HairlineStrong),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = AppColors.SurfaceRaised,
                    contentColor = AppColors.TextPrimary
                )
            ) {
                Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Stop listening", style = MaterialTheme.typography.labelLarge)
            }
        } else {
            Button(
                onClick = onStartListening,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(AppRadii.Control),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AppColors.TextPrimary,
                    contentColor = AppColors.Deepest
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp)
            ) {
                Icon(Icons.Rounded.Hearing, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (state.tvReport == null) "Start listening" else "Listen again",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        state.tvReport?.let { report ->
            FriendlyFullResultSection(
                report = report,
                showAdvanced = showAdvanced,
                onToggleAdvanced = { showAdvanced = !showAdvanced },
                onConfirmChannels = onConfirmChannels,
                onShareSummary = onShareSummary
            )
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun TvShareButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(40.dp),
        shape = RoundedCornerShape(AppRadii.Control),
        border = BorderStroke(1.dp, AppColors.HairlineStrong),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = AppColors.SurfaceRaised,
            contentColor = AppColors.TextPrimary
        )
    ) {
        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp), tint = AppColors.TextSecondary)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}
