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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Weekend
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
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
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Friendly header
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Check your speakers", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Make sure Left & Right aren't swapped and the red/black wires match on both speakers.",
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.TextSecondary
            )
        }

        // Quick 2-pill style selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StylePill(
                icon = Icons.Rounded.Weekend,
                title = "From your seat",
                subtitle = "Recommended · ~25 s",
                selected = !isCloseMic,
                enabled = !busy,
                onClick = { onSelectCheckStyle(TestMode.DIRECT) },
                modifier = Modifier.weight(1f)
            )
            StylePill(
                icon = Icons.Rounded.Mic,
                title = "Up close",
                subtitle = "Most accurate · 2 steps",
                selected = isCloseMic,
                enabled = !busy,
                onClick = { onSelectCheckStyle(TestMode.CLOSE_MIC) },
                modifier = Modifier.weight(1f)
            )
        }

        // Compact 2-item receiver prep strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(AppColors.Surface)
                .border(1.dp, AppColors.Border, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PrepItem(Icons.Rounded.Tune, "AVR: Stereo / Direct", modifier = Modifier.weight(1f))
            PrepItem(Icons.AutoMirrored.Rounded.VolumeUp, "Volume: comfortable", modifier = Modifier.weight(1f))
        }

        if (!isCloseMic) {
            // --- FROM YOUR SEAT (DIRECT) ---
            val leftActive = state.stage == TestStage.CAPTURING_LEFT || state.stage == TestStage.CAPTURING_PHASE
            val rightActive = state.stage == TestStage.CAPTURING_RIGHT || state.stage == TestStage.CAPTURING_PHASE
            val stageHint = when (state.stage) {
                TestStage.PLAYING_INTRO -> "Waking up your receiver…"
                TestStage.CAPTURING_LEFT -> "Listening to your LEFT speaker…"
                TestStage.CAPTURING_RIGHT -> "Listening to your RIGHT speaker…"
                TestStage.CAPTURING_PHASE -> "Comparing bass fullness (both speakers)…"
                TestStage.ANALYZING -> "Checking the results…"
                else -> "Connect phone to your receiver (Bluetooth or AUX) and sit centered."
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
                    color = AppColors.AccentBlue,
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
                    Text("Stop")
                }
            } else {
                Button(
                    onClick = onStartDirect,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.AccentBlue)
                ) {
                    Icon(
                        if (state.directReport == null) Icons.Rounded.PlayArrow else Icons.Rounded.Refresh,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (state.directReport == null) "Start Speaker Check" else "Run Check Again",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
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
            // --- UP CLOSE (CLOSE-MIC 2-STEP OR 3-STEP WITH CENTER) ---
            val withCenter = state.includeCenter
            val totalSteps = if (withCenter) 3 else 2

            // Stereo (2.0) / L+C+R (3.0) toggle row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(AppColors.Surface)
                    .border(1.dp, if (withCenter) AppColors.AccentPurple.copy(alpha = 0.55f) else AppColors.Border, RoundedCornerShape(14.dp))
                    .clickable(enabled = !closeMeasuring) { onSetIncludeCenter(!withCenter) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Also check Center speaker (3.0)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Adds a 3rd step (asks you to switch your receiver to Dolby Surround / Multi-Ch Stereo).",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Spacer(Modifier.width(10.dp))
                Switch(
                    checked = withCenter,
                    onCheckedChange = onSetIncludeCenter,
                    enabled = !closeMeasuring,
                    colors = SwitchDefaults.colors(checkedTrackColor = AppColors.AccentPurple)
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
                    if (withCenter) "Checks Left, Right, then Center up close — detects L/R swap and compares all 3 woofers."
                    else "Hold your phone close to each speaker in turn. Ignores room echo and checks if Left & Right are swapped."
                CloseMicPhase.POSITION_LEFT_READY -> "Step 1 of $totalSteps: Keep receiver in Stereo/Direct. Hold bottom of phone ~20 cm in front of LEFT woofer."
                CloseMicPhase.MEASURING_LEFT -> "Hold steady — measuring at your LEFT speaker…"
                CloseMicPhase.POSITION_RIGHT_READY -> "Step 2 of $totalSteps: Great! Now move ~20 cm in front of your RIGHT woofer."
                CloseMicPhase.MEASURING_RIGHT -> "Hold steady — measuring at your RIGHT speaker…"
                CloseMicPhase.POSITION_CENTER_READY -> "Step 3 of 3: Switch receiver to Dolby Surround (or Multi-Ch Stereo), then hold phone ~15–20 cm in front of your CENTER woofer."
                CloseMicPhase.MEASURING_CENTER -> "Hold steady — measuring your CENTER woofer…"
                CloseMicPhase.ANALYZING -> if (withCenter) "Comparing Left, Right & Center…" else "Comparing Left & Right speakers…"
                CloseMicPhase.DONE -> "Done! See your results below."
                CloseMicPhase.ERROR -> "Something interrupted the check — try again."
            }

            SpeakerStageVisualizer(
                leftActive = leftActive,
                rightActive = rightActive,
                pulseHint = hint,
                isListening = closeMeasuring,
                leftLabel = "1. LEFT",
                rightLabel = "2. RIGHT",
                showCenter = withCenter,
                centerActive = centerActive,
                centerLabel = "3. CENTER"
            )

            if (closeMeasuring) {
                FriendlySoundMeter(metrics = state.liveMetrics, isActive = true)
                LinearProgressIndicator(
                    progress = { state.closeMicProgress },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                    color = if (centerActive) AppColors.AccentPurple else AppColors.AccentGreen,
                    trackColor = AppColors.SurfaceElevated
                )
            }

            state.errorMessage?.let { err ->
                Text(err, color = AppColors.AccentRed, style = MaterialTheme.typography.bodySmall)
            }

            when (state.closeMicPhase) {
                CloseMicPhase.IDLE, CloseMicPhase.ERROR -> {
                    Button(
                        onClick = onStartCloseMic,
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = if (withCenter) AppColors.AccentPurple else AppColors.AccentGreen)
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (withCenter) "Start 3-Step Check (L/R/C)" else "Start 2-Step Check")
                    }
                }
                CloseMicPhase.POSITION_LEFT_READY -> {
                    Button(
                        onClick = onMeasureCloseLeft,
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.AccentGreen)
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("I'm at the LEFT speaker — Go!")
                    }
                }
                CloseMicPhase.POSITION_RIGHT_READY -> {
                    Button(
                        onClick = onMeasureCloseRight,
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.AccentBlue)
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("I'm at the RIGHT speaker — Go!")
                    }
                }
                CloseMicPhase.POSITION_CENTER_READY -> {
                    Button(
                        onClick = onMeasureCloseCenter,
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.AccentPurple)
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Switched & at CENTER — Go!")
                    }
                }
                CloseMicPhase.MEASURING_LEFT, CloseMicPhase.MEASURING_RIGHT, CloseMicPhase.MEASURING_CENTER -> {
                    OutlinedButton(
                        onClick = onStop,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Cancel")
                    }
                }
                CloseMicPhase.DONE -> {
                    OutlinedButton(
                        onClick = onStartCloseMic,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (withCenter) "Run 3-Step Check Again" else "Run 2-Step Check Again")
                    }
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

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun StylePill(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (selected) AppColors.AccentBlue else AppColors.Border
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) AppColors.AccentBlue.copy(alpha = 0.14f) else AppColors.Surface)
            .border(if (selected) 1.5.dp else 1.dp, accent, RoundedCornerShape(16.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(12.dp)
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (selected) AppColors.AccentBlue else AppColors.TextSecondary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (selected) AppColors.TextPrimary else AppColors.TextSecondary
        )
        Text(subtitle, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun PrepItem(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = AppColors.AccentBlue, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = AppColors.TextPrimary.copy(alpha = 0.9f))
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
        OverallVerdict.PASS -> "All wired correctly!"
        OverallVerdict.POLARITY_SWAPPED -> "Wires flipped on one speaker"
        OverallVerdict.CHANNELS_SWAPPED -> "Left & Right are swapped"
        OverallVerdict.SPEAKER_MISSING -> if (!report.leftPresent && !report.rightPresent) "Couldn't hear your speakers" else "One speaker is silent"
        OverallVerdict.LEVEL_IMBALANCE -> "One speaker is much louder"
        OverallVerdict.INCONCLUSIVE -> "Not quite sure yet"
    }
    val friendlySubtitle = when (report.overallVerdict) {
        OverallVerdict.PASS -> "Both speakers played clearly and worked together with strong, full bass."
        OverallVerdict.POLARITY_SWAPPED -> "The red (+) and black (−) wires appear reversed on one speaker, making the bass thinner."
        OverallVerdict.CHANNELS_SWAPPED -> "Sound for the Left channel came out of the Right speaker (or vice versa)."
        OverallVerdict.SPEAKER_MISSING -> "Turn the volume up slightly and make sure both speakers are connected."
        OverallVerdict.LEVEL_IMBALANCE -> "Both speakers work, though one side sounded much quieter than the other."
        OverallVerdict.INCONCLUSIVE -> "Room echo made it hard to decide cleanly. Try the 'Up close' check for a crystal-clear answer."
    }
    val wiringState = when {
        report.phaseSumVerdict == PolarityVerdict.IN_PHASE -> "Matching" to CheckState.OK
        report.phaseSumVerdict == PolarityVerdict.OUT_OF_PHASE -> "Flipped" to CheckState.BAD
        report.pulsePolarity?.verdict == PolarityVerdict.IN_PHASE -> "Matching" to CheckState.OK
        report.pulsePolarity?.verdict == PolarityVerdict.OUT_OF_PHASE -> "Flipped" to CheckState.BAD
        else -> "Unclear" to CheckState.UNKNOWN
    }
    val sideState = when (report.channelConfirm) {
        ChannelConfirm.MATCHED -> "Correct" to CheckState.OK
        ChannelConfirm.SWAPPED -> "Swapped" to CheckState.BAD
        ChannelConfirm.UNANSWERED -> "Confirm below" to CheckState.UNKNOWN
    }
    val rows = listOf(
        Triple("Left speaker", if (report.leftPresent) "Working" else "Not heard", if (report.leftPresent) CheckState.OK else CheckState.BAD),
        Triple("Right speaker", if (report.rightPresent) "Working" else "Not heard", if (report.rightPresent) CheckState.OK else CheckState.BAD),
        Triple("Red / Black wiring", wiringState.first, wiringState.second),
        Triple("Left / Right sides", sideState.first, sideState.second),
    )
    val steps = when (report.overallVerdict) {
        OverallVerdict.PASS -> listOf(
            "If room calibration (e.g. Audyssey) still shows a phase warning, its manual says that can be a false alarm from wall reflections — safe to press 'Ignore' once visually checked."
        )
        OverallVerdict.POLARITY_SWAPPED -> listOf(
            "Turn off your receiver.",
            "Swap the red (+) and black (−) wires on ONLY ONE speaker (either Left or Right).",
            "Run this check again to confirm everything turns green."
        )
        OverallVerdict.CHANNELS_SWAPPED -> listOf(
            "Turn off your receiver.",
            "Swap the Left and Right cable pairs on the back of the receiver (keep red with red, black with black).",
            "Run this check again."
        )
        else -> report.recommendations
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
                    .clip(RoundedCornerShape(16.dp))
                    .background(AppColors.Surface)
                    .border(1.dp, AppColors.Border, RoundedCornerShape(16.dp))
                    .padding(14.dp)
            ) {
                Text("Quick ear check: did Left & Right match?", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Or switch to 'Up close' to detect L/R swap automatically.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val matched = report.channelConfirm == ChannelConfirm.MATCHED
                    val swapped = report.channelConfirm == ChannelConfirm.SWAPPED
                    Button(
                        onClick = { onConfirmChannels(ChannelConfirm.MATCHED) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (matched) AppColors.AccentGreen else AppColors.SurfaceElevated,
                            contentColor = if (matched) AppColors.Background else AppColors.TextPrimary
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Sounds right")
                    }
                    Button(
                        onClick = { onConfirmChannels(ChannelConfirm.SWAPPED) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (swapped) AppColors.AccentRed else AppColors.SurfaceElevated,
                            contentColor = AppColors.TextPrimary
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("They're swapped")
                    }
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
fun FriendlyCloseMicResultSection(
    report: CloseMicReport,
    showAdvanced: Boolean,
    onToggleAdvanced: () -> Unit,
    onShareSummary: (String) -> Unit
) {
    val title = when (report.overallVerdict) {
        OverallVerdict.PASS -> if (report.centerResult != null) "All 3 speakers wired right!" else "All wired correctly!"
        OverallVerdict.POLARITY_SWAPPED -> report.headline
        OverallVerdict.CHANNELS_SWAPPED -> "Left & Right are swapped"
        else -> report.headline
    }
    val rows = buildList {
        add(
            Triple(
                "Left / Right sides",
                when (report.channelsSwapped) {
                    false -> "Correct"
                    true -> "Swapped"
                    null -> "Hold closer"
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
                "L / R wiring (+/−)",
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
                    "Center wiring (+/−)",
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
            subtitle = report.summary,
            stepsToFix = report.recommendations,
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
