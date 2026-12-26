package com.phasecheck.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.phasecheck.app.PhaseCheckUiState
import com.phasecheck.app.audio.ChannelConfirm
import com.phasecheck.app.audio.FileExporter
import com.phasecheck.app.audio.TestStage
import com.phasecheck.app.ui.components.FriendlySoundMeter
import com.phasecheck.app.ui.components.SpeakerStageVisualizer
import com.phasecheck.app.ui.theme.AppColors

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
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Check using your TV", style = MaterialTheme.typography.headlineSmall)
            Text(
                "No Bluetooth needed — play our test video or sound file on your TV and let your phone listen.",
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.TextSecondary
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(AppColors.Surface)
                .border(1.dp, AppColors.Border, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StepHeader(number = "1", title = "Send the test file to your TV")
            Text(
                "Share the lossless WAV to USB, Plex, Google Drive, or your PC (or play stereo_check_tv.mp4).",
                style = MaterialTheme.typography.bodySmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { onShareWav(FileExporter.ExportTrack.FULL) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Full WAV")
                }
                OutlinedButton(
                    onClick = { onShareWav(FileExporter.ExportTrack.CLOSE_MIC) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pulses WAV")
                }
            }
        }

        val leftActive = state.stage == TestStage.CAPTURING_LEFT || state.stage == TestStage.CAPTURING_PHASE
        val rightActive = state.stage == TestStage.CAPTURING_RIGHT || state.stage == TestStage.CAPTURING_PHASE
        val stageHint = when (state.stage) {
            TestStage.WAITING_FOR_LEFT_MARKER -> "Press Play on your TV — waiting for the test to start…"
            TestStage.CAPTURING_LEFT -> "Synced! Listening to your LEFT speaker…"
            TestStage.WAITING_FOR_RIGHT_MARKER -> "Left done! Waiting for RIGHT speaker…"
            TestStage.CAPTURING_RIGHT -> "Synced! Listening to your RIGHT speaker…"
            TestStage.WAITING_FOR_PHASE_MARKER -> "Right done! Waiting for bass phase check…"
            TestStage.CAPTURING_PHASE -> "Comparing bass fullness (both speakers)…"
            TestStage.ANALYZING -> "Checking the results…"
            else -> "Tap Start Listening below, then press Play on your TV (receiver in Stereo/Direct)."
        }

        SpeakerStageVisualizer(
            leftActive = leftActive,
            rightActive = rightActive,
            pulseHint = stageHint,
            isListening = state.isRunning
        )

        if (state.isRunning) {
            FriendlySoundMeter(metrics = state.liveMetrics, isActive = true)
            LinearProgressIndicator(
                progress = { state.progress },
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                color = AppColors.AccentPurple,
                trackColor = AppColors.SurfaceElevated
            )
        }

        state.errorMessage?.let { err ->
            Text(err, color = AppColors.AccentRed, style = MaterialTheme.typography.bodySmall)
        }

        if (state.isRunning) {
            OutlinedButton(
                onClick = onStop,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Stop, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Stop Listening")
            }
        } else {
            Button(
                onClick = onStartListening,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.AccentPurple)
            ) {
                Icon(Icons.Rounded.Hearing, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (state.tvReport == null) "2. Start Listening for TV" else "Listen Again")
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

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun StepHeader(number: String, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(AppColors.AccentPurple.copy(alpha = 0.22f))
                .border(1.dp, AppColors.AccentPurple.copy(alpha = 0.6f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(number, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = AppColors.AccentPurple)
        }
        Spacer(Modifier.width(10.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
    }
}
