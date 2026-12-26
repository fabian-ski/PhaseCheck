package com.phasecheck.app.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.unit.dp
import com.phasecheck.app.PhaseCheckUiState
import com.phasecheck.app.audio.ChannelConfirm
import com.phasecheck.app.audio.FileExporter
import com.phasecheck.app.audio.TestStage
import com.phasecheck.app.ui.components.FriendlySoundMeter
import com.phasecheck.app.ui.components.SpeakerStageHero
import com.phasecheck.app.ui.theme.AppColors
import com.phasecheck.app.ui.theme.AppRadii
import com.phasecheck.app.ui.theme.AppType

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
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Play from your TV", style = MaterialTheme.typography.headlineLarge)
            Text(
                "No Bluetooth needed — play the test WAV on your TV while this phone listens for sync chirps",
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.InkSecondary
            )
        }

        val leftActive = state.stage == TestStage.CAPTURING_LEFT || state.stage == TestStage.CAPTURING_PHASE
        val rightActive = state.stage == TestStage.CAPTURING_RIGHT || state.stage == TestStage.CAPTURING_PHASE
        val stageHint = when (state.stage) {
            TestStage.WAITING_FOR_LEFT_MARKER -> "Waiting for playback to begin"
            TestStage.CAPTURING_LEFT -> "Listening to left speaker"
            TestStage.WAITING_FOR_RIGHT_MARKER -> "Waiting for right speaker"
            TestStage.CAPTURING_RIGHT -> "Listening to right speaker"
            TestStage.WAITING_FOR_PHASE_MARKER -> "Waiting for phase check"
            TestStage.CAPTURING_PHASE -> "Comparing bass fullness across both speakers"
            TestStage.ANALYZING -> "Analyzing recording"
            else -> null
        }

        SpeakerStageHero(
            leftActive = leftActive,
            rightActive = rightActive,
            statusHint = stageHint,
            isListening = state.isRunning
        )

        if (state.isRunning) {
            FriendlySoundMeter(metrics = state.liveMetrics, isActive = true)
            LinearProgressIndicator(
                progress = { state.progress },
                modifier = Modifier.fillMaxWidth().height(3.dp),
                color = AppColors.TerminalRed,
                trackColor = AppColors.PaperRecessed
            )
        }

        state.errorMessage?.let { err ->
            Text(err, color = AppColors.TerminalRed, style = MaterialTheme.typography.bodySmall)
        }

        if (state.isRunning) {
            OutlinedButton(
                onClick = onStop,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(AppRadii.Control),
                border = BorderStroke(1.dp, AppColors.HairlineStrong),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = AppColors.PaperElevated, contentColor = AppColors.Ink)
            ) {
                Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Stop listening", style = MaterialTheme.typography.labelLarge)
            }
        } else {
            Button(
                onClick = onStartListening,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(AppRadii.Control),
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Ink, contentColor = AppColors.Paper),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp)
            ) {
                Icon(Icons.Rounded.Hearing, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (state.tvReport == null) "Start listening" else "Listen again", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Plain hairline numbered steps
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            HorizontalDivider(color = AppColors.Hairline, thickness = 1.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("01", style = AppType.MonoMeta, color = AppColors.TerminalRed)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    Text("Send a lossless 48 kHz WAV to USB, Plex, or Cast", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ShareOutlineButton("Full WAV", Modifier.weight(1f)) { onShareWav(FileExporter.ExportTrack.FULL) }
                        ShareOutlineButton("Pulses WAV", Modifier.weight(1f)) { onShareWav(FileExporter.ExportTrack.CLOSE_MIC) }
                    }
                }
            }
            HorizontalDivider(color = AppColors.Hairline, thickness = 1.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("02", style = AppType.MonoMeta, color = AppColors.TerminalRed)
                Text("Set receiver to Stereo or Direct, tap Start listening, then press play on your TV", style = MaterialTheme.typography.bodyMedium)
            }
            HorizontalDivider(color = AppColors.Hairline, thickness = 1.dp)
        }

        state.tvReport?.let { report ->
            FriendlyFullResultSection(report, showAdvanced, { showAdvanced = !showAdvanced }, onConfirmChannels, onShareSummary)
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ShareOutlineButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(40.dp),
        shape = RoundedCornerShape(AppRadii.Control),
        border = BorderStroke(1.dp, AppColors.HairlineStrong),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = AppColors.PaperElevated, contentColor = AppColors.Ink)
    ) {
        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp), tint = AppColors.InkSecondary)
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}
