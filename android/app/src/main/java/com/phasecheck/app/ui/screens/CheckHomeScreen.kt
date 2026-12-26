package com.phasecheck.app.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.phasecheck.app.PhaseCheckUiState
import com.phasecheck.app.audio.ChannelConfirm
import com.phasecheck.app.audio.CloseMicPhase
import com.phasecheck.app.audio.CloseMicReport
import com.phasecheck.app.audio.FullTestReport
import com.phasecheck.app.audio.OverallVerdict
import com.phasecheck.app.audio.PolarityVerdict
import com.phasecheck.app.audio.TestMode
import com.phasecheck.app.audio.TestStage
import com.phasecheck.app.ui.components.AdvancedCloseMicDetails
import com.phasecheck.app.ui.components.AdvancedDetailsToggle
import com.phasecheck.app.ui.components.AdvancedFullDetails
import com.phasecheck.app.ui.components.CheckState
import com.phasecheck.app.ui.components.FriendlySoundMeter
import com.phasecheck.app.ui.components.FriendlyVerdictCard
import com.phasecheck.app.ui.components.SpeakerStageVisualizer
import com.phasecheck.app.ui.theme.AppColors
import com.phasecheck.app.ui.theme.AppRadii

@Composable
fun CheckHomeScreen(
    state: PhaseCheckUiState,
    onSelectCheckStyle: (TestMode) -> Unit, // DIRECT or CLOSE_MIC
    onSetIncludeCenter: (Boolean) -> Unit,
    onStartDirect: () -> Unit,
    onStartCloseMic: () -> Unit,
    onMeasureCloseLeft: () -> Unit,
    onMeasureCloseRight: () -> Unit,
    onMeasureCloseCenter: () -> Unit,
    onStop: () -> Unit,
    onConfirmChannels: (ChannelConfirm) -> Unit,
    onShareSummary: (String) -> Unit
) {
    val isCloseMic = state.selectedMode == TestMode.CLOSE_MIC
    val closeMeasuring = state.closeMicPhase == CloseMicPhase.MEASURING_LEFT ||
        state.closeMicPhase == CloseMicPhase.MEASURING_RIGHT ||
        state.closeMicPhase == CloseMicPhase.MEASURING_CENTER
    val busy = state.isRunning || closeMeasuring

    var showAdvancedDirect by remember { mutableStateOf(false) }
    var showAdvancedClose by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Speaker check", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Verify left/right channels and wire polarity",
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.TextSecondary
            )
        }

        // Calm segmented control (replaces two loud colored cards)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(AppRadii.Card))
                .background(AppColors.Deepest)
                .border(1.dp, AppColors.Hairline, RoundedCornerShape(AppRadii.Card))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SegmentOption(
                label = "From seat",
                selected = !isCloseMic,
                enabled = !busy,
                onClick = { onSelectCheckStyle(TestMode.DIRECT) },
                modifier = Modifier.weight(1f)
            )
            SegmentOption(
                label = "Up close",
                selected = isCloseMic,
                enabled = !busy,
                onClick = { onSelectCheckStyle(TestMode.CLOSE_MIC) },
                modifier = Modifier.weight(1f)
            )
        }

        if (!isCloseMic) {
            val leftActive = state.stage == TestStage.CAPTURING_LEFT || state.stage == TestStage.CAPTURING_PHASE
            val rightActive = state.stage == TestStage.CAPTURING_RIGHT || state.stage == TestStage.CAPTURING_PHASE
            val stageHint = when (state.stage) {
                TestStage.PLAYING_INTRO -> "Waking up audio output"
                TestStage.CAPTURING_LEFT -> "Listening to left speaker"
                TestStage.CAPTURING_RIGHT -> "Listening to right speaker"
                TestStage.CAPTURING_PHASE -> "Comparing bass sum across both speakers"
                TestStage.ANALYZING -> "Analyzing recording"
                else -> "Receiver in Stereo or Direct mode, phone centered"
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
                StopOutlineButton(label = "Stop", onClick = onStop)
            } else {
                PrimaryButton(
                    label = if (state.directReport == null) "Start check" else "Run again",
                    icon = if (state.directReport == null) Icons.Rounded.PlayArrow else Icons.Rounded.Refresh,
                    onClick = onStartDirect
                )
            }

            state.directReport?.let { report ->
                FriendlyFullResultSection(
                    report = report,
                    showAdvanced = showAdvancedDirect,
                    onToggleAdvanced = { showAdvancedDirect = !showAdvancedDirect },
                    onConfirmChannels = onConfirmChannels,
                    onShareSummary = onShareSummary
                )
            }
        } else {
            val withCenter = state.includeCenter
            val totalSteps = if (withCenter) 3 else 2

            // Quiet toggle row for optional Center (3.0)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AppRadii.Card))
                    .background(AppColors.Surface)
                    .border(1.dp, AppColors.Hairline, RoundedCornerShape(AppRadii.Card))
                    .clickable(enabled = !closeMeasuring) { onSetIncludeCenter(!withCenter) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Include center speaker", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Adds step 3 using Dolby Surround or Multi-Ch Stereo",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.TextMuted
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = withCenter,
                    onCheckedChange = onSetIncludeCenter,
                    enabled = !closeMeasuring,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = AppColors.Deepest,
                        checkedTrackColor = AppColors.Accent,
                        uncheckedThumbColor = AppColors.TextSecondary,
                        uncheckedTrackColor = AppColors.SurfaceRaised,
                        uncheckedBorderColor = AppColors.HairlineStrong
                    )
                )
            }

            val leftActive = state.closeMicPhase == CloseMicPhase.POSITION_LEFT_READY ||
                state.closeMicPhase == CloseMicPhase.MEASURING_LEFT
            val rightActive = state.closeMicPhase == CloseMicPhase.POSITION_RIGHT_READY ||
                state.closeMicPhase == CloseMicPhase.MEASURING_RIGHT
            val centerActive = state.closeMicPhase == CloseMicPhase.POSITION_CENTER_READY ||
                state.closeMicPhase == CloseMicPhase.MEASURING_CENTER
            val hint = when (state.closeMicPhase) {
                CloseMicPhase.IDLE ->
                    if (withCenter) "Measures left, right, then center close to the woofer"
                    else "Measures left and right close to each woofer to detect channel swap and polarity"
                CloseMicPhase.POSITION_LEFT_READY -> "Step 1 of $totalSteps — hold phone 20 cm from left woofer"
                CloseMicPhase.MEASURING_LEFT -> "Hold steady at left speaker"
                CloseMicPhase.POSITION_RIGHT_READY -> "Step 2 of $totalSteps — hold phone 20 cm from right woofer"
                CloseMicPhase.MEASURING_RIGHT -> "Hold steady at right speaker"
                CloseMicPhase.POSITION_CENTER_READY -> "Step 3 of 3 — switch receiver to Dolby Surround, hold 20 cm from center woofer"
                CloseMicPhase.MEASURING_CENTER -> "Hold steady at center speaker"
                CloseMicPhase.ANALYZING -> if (withCenter) "Comparing left, right, and center" else "Comparing left and right"
                CloseMicPhase.DONE -> "Measurement complete"
                CloseMicPhase.ERROR -> "Check stopped — try again"
            }

            SpeakerStageVisualizer(
                leftActive = leftActive,
                rightActive = rightActive,
                statusHint = hint,
                isListening = closeMeasuring,
                leftLabel = "Left",
                rightLabel = "Right",
                showCenter = withCenter,
                centerActive = centerActive,
                centerLabel = "Center"
            )

            if (closeMeasuring) {
                FriendlySoundMeter(metrics = state.liveMetrics, isActive = true)
                LinearProgressIndicator(
                    progress = { state.closeMicProgress },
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

            when (state.closeMicPhase) {
                CloseMicPhase.IDLE, CloseMicPhase.ERROR -> PrimaryButton(
                    label = if (withCenter) "Start 3-step check" else "Start 2-step check",
                    icon = Icons.Rounded.Mic,
                    onClick = onStartCloseMic
                )
                CloseMicPhase.POSITION_LEFT_READY -> PrimaryButton(
                    label = "Measure left",
                    icon = Icons.Rounded.Mic,
                    onClick = onMeasureCloseLeft
                )
                CloseMicPhase.POSITION_RIGHT_READY -> PrimaryButton(
                    label = "Measure right",
                    icon = Icons.Rounded.Mic,
                    onClick = onMeasureCloseRight
                )
                CloseMicPhase.POSITION_CENTER_READY -> PrimaryButton(
                    label = "Measure center",
                    icon = Icons.Rounded.Mic,
                    onClick = onMeasureCloseCenter
                )
                CloseMicPhase.MEASURING_LEFT, CloseMicPhase.MEASURING_RIGHT, CloseMicPhase.MEASURING_CENTER ->
                    StopOutlineButton(label = "Cancel", onClick = onStop)
                CloseMicPhase.DONE -> OutlinedButton(
                    onClick = onStartCloseMic,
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
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Run again", style = MaterialTheme.typography.labelLarge)
                }
                CloseMicPhase.ANALYZING -> {}
            }

            state.closeMicReport?.let { report ->
                FriendlyCloseMicResultSection(
                    report = report,
                    showAdvanced = showAdvancedClose,
                    onToggleAdvanced = { showAdvancedClose = !showAdvancedClose },
                    onShareSummary = onShareSummary
                )
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SegmentOption(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(AppRadii.Control))
            .background(if (selected) AppColors.SurfaceRaised else Color.Transparent)
            .then(
                if (selected) Modifier.border(1.dp, AppColors.HairlineStrong, RoundedCornerShape(AppRadii.Control))
                else Modifier
            )
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) AppColors.TextPrimary else AppColors.TextMuted
        )
    }
}

@Composable
private fun PrimaryButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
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
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun StopOutlineButton(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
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
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun FriendlyFullResultSection(
    report: FullTestReport,
    showAdvanced: Boolean,
    onToggleAdvanced: () -> Unit,
    onConfirmChannels: (ChannelConfirm) -> Unit,
    onShareSummary: (String) -> Unit
) {
    val friendlyTitle = when (report.overallVerdict) {
        OverallVerdict.PASS -> "Wiring looks right"
        OverallVerdict.POLARITY_SWAPPED -> "Polarity inverted"
        OverallVerdict.CHANNELS_SWAPPED -> "Channels swapped"
        OverallVerdict.SPEAKER_MISSING -> if (!report.leftPresent && !report.rightPresent) "No speaker detected" else "One speaker silent"
        OverallVerdict.LEVEL_IMBALANCE -> "Level imbalance"
        OverallVerdict.INCONCLUSIVE -> "Inconclusive"
    }
    val friendlySubtitle = when (report.overallVerdict) {
        OverallVerdict.PASS -> "Both speakers played clearly and summed in phase"
        OverallVerdict.POLARITY_SWAPPED -> "Red (+) and black (−) appear reversed on one speaker"
        OverallVerdict.CHANNELS_SWAPPED -> "Left channel played from the right speaker or vice versa"
        OverallVerdict.SPEAKER_MISSING -> "Raise volume slightly and confirm both speakers are wired"
        OverallVerdict.LEVEL_IMBALANCE -> "One side measured noticeably louder than the other"
        OverallVerdict.INCONCLUSIVE -> "Try Up close to remove room reflections"
    }
    val wiringState = when {
        report.phaseSumVerdict == PolarityVerdict.IN_PHASE -> "Matching" to CheckState.OK
        report.phaseSumVerdict == PolarityVerdict.OUT_OF_PHASE -> "Flipped" to CheckState.BAD
        report.pulsePolarity?.verdict == PolarityVerdict.IN_PHASE -> "Matching" to CheckState.OK
        report.pulsePolarity?.verdict == PolarityVerdict.OUT_OF_PHASE -> "Flipped" to CheckState.BAD
        else -> "Unclear" to CheckState.UNKNOWN
    }
    val sideState = when (report.channelConfirm) {
        ChannelConfirm.MATCHED -> "Confirmed" to CheckState.OK
        ChannelConfirm.SWAPPED -> "Swapped" to CheckState.BAD
        ChannelConfirm.UNANSWERED -> "Unconfirmed" to CheckState.UNKNOWN
    }
    val rows = listOf(
        Triple("Left speaker", if (report.leftPresent) "Detected" else "Not heard", if (report.leftPresent) CheckState.OK else CheckState.BAD),
        Triple("Right speaker", if (report.rightPresent) "Detected" else "Not heard", if (report.rightPresent) CheckState.OK else CheckState.BAD),
        Triple("Polarity (+/−)", wiringState.first, wiringState.second),
        Triple("Left / right sides", sideState.first, sideState.second),
    )
    val steps = when (report.overallVerdict) {
        OverallVerdict.PASS -> listOf(
            "Room calibration (e.g. Audyssey) can occasionally report false phase warnings from reflections. If wires match visually, press Ignore"
        )
        OverallVerdict.POLARITY_SWAPPED -> listOf(
            "Turn off the receiver",
            "Swap red (+) and black (−) on one speaker only",
            "Run this check again"
        )
        OverallVerdict.CHANNELS_SWAPPED -> listOf(
            "Turn off the receiver",
            "Swap the Left and Right cable pairs on the receiver",
            "Run this check again"
        )
        else -> report.recommendations.map { it.trimEnd('.') }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FriendlyVerdictCard(
            verdict = report.overallVerdict,
            title = friendlyTitle,
            subtitle = friendlySubtitle,
            stepsToFix = steps,
            checkRows = rows
        )

        if (report.leftPresent && report.rightPresent) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AppRadii.Panel))
                    .background(AppColors.Surface)
                    .border(1.dp, AppColors.Hairline, RoundedCornerShape(AppRadii.Panel))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Did left and right match?", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Switch to Up close to verify automatically",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.TextMuted
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val matched = report.channelConfirm == ChannelConfirm.MATCHED
                    val swapped = report.channelConfirm == ChannelConfirm.SWAPPED
                    ConfirmChoiceButton(
                        label = "Correct",
                        selected = matched,
                        selectedColor = AppColors.Positive,
                        onClick = { onConfirmChannels(ChannelConfirm.MATCHED) },
                        modifier = Modifier.weight(1f)
                    )
                    ConfirmChoiceButton(
                        label = "Swapped",
                        selected = swapped,
                        selectedColor = AppColors.Negative,
                        onClick = { onConfirmChannels(ChannelConfirm.SWAPPED) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        AdvancedDetailsToggle(
            expanded = showAdvanced,
            onToggle = onToggleAdvanced
        ) {
            AdvancedFullDetails(report = report, onShareSummary = onShareSummary)
        }
    }
}

@Composable
private fun ConfirmChoiceButton(
    label: String,
    selected: Boolean,
    selectedColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(AppRadii.Control))
            .background(if (selected) selectedColor.copy(alpha = 0.16f) else AppColors.SurfaceRaised)
            .border(
                1.dp,
                if (selected) selectedColor.copy(alpha = 0.6f) else AppColors.HairlineStrong,
                RoundedCornerShape(AppRadii.Control)
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) selectedColor else AppColors.TextPrimary
        )
    }
}

@Composable
fun FriendlyCloseMicResultSection(
    report: CloseMicReport,
    showAdvanced: Boolean,
    onToggleAdvanced: () -> Unit,
    onShareSummary: (String) -> Unit
) {
    val title = when (report.overallVerdict) {
        OverallVerdict.PASS -> if (report.centerResult != null) "All 3 speakers match" else "Wiring looks right"
        OverallVerdict.POLARITY_SWAPPED -> report.headline.trimEnd('!', '.')
        OverallVerdict.CHANNELS_SWAPPED -> "Channels swapped"
        else -> report.headline.trimEnd('!', '.')
    }
    val rows = buildList {
        add(
            Triple(
                "Left / right sides",
                when (report.channelsSwapped) {
                    false -> "Correct"
                    true -> "Swapped"
                    null -> "Unclear"
                },
                when (report.channelsSwapped) {
                    false -> CheckState.OK
                    true -> CheckState.BAD
                    null -> CheckState.UNKNOWN
                }
            )
        )
        add(
            Triple(
                "L / R polarity",
                when (report.pulsePolarity.verdict) {
                    PolarityVerdict.IN_PHASE -> "Matching"
                    PolarityVerdict.OUT_OF_PHASE -> "Flipped"
                    PolarityVerdict.INCONCLUSIVE -> "Unclear"
                },
                when (report.pulsePolarity.verdict) {
                    PolarityVerdict.IN_PHASE -> CheckState.OK
                    PolarityVerdict.OUT_OF_PHASE -> CheckState.BAD
                    PolarityVerdict.INCONCLUSIVE -> CheckState.UNKNOWN
                }
            )
        )
        report.centerResult?.let { c ->
            add(
                Triple(
                    "Center polarity",
                    when (c.verdict) {
                        PolarityVerdict.IN_PHASE -> "Matching"
                        PolarityVerdict.OUT_OF_PHASE -> "Flipped"
                        PolarityVerdict.INCONCLUSIVE -> if (c.detectedPulses < 2) "Not heard" else "Unclear"
                    },
                    when (c.verdict) {
                        PolarityVerdict.IN_PHASE -> CheckState.OK
                        PolarityVerdict.OUT_OF_PHASE -> CheckState.BAD
                        PolarityVerdict.INCONCLUSIVE -> CheckState.UNKNOWN
                    }
                )
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FriendlyVerdictCard(
            verdict = report.overallVerdict,
            title = title,
            subtitle = report.summary.trimEnd('!', '.'),
            stepsToFix = report.recommendations.map { it.trimEnd('!', '.') },
            checkRows = rows
        )
        AdvancedDetailsToggle(
            expanded = showAdvanced,
            onToggle = onToggleAdvanced
        ) {
            AdvancedCloseMicDetails(report = report, onShareSummary = onShareSummary)
        }
    }
}
