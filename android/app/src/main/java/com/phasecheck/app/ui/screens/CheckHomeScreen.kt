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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.phasecheck.app.ui.components.SpeakerStageHero
import com.phasecheck.app.ui.theme.AppColors
import com.phasecheck.app.ui.theme.AppRadii
import com.phasecheck.app.ui.theme.AppType

@Composable
fun CheckHomeScreen(
    state: PhaseCheckUiState,
    onSelectCheckStyle: (TestMode) -> Unit,
    onSetIncludeCenter: (Boolean) -> Unit,
    onStartDirect: () -> Unit,
    onStartCloseMic: () -> Unit,
    onMeasureCloseLeft: () -> Unit,
    onMeasureCloseRight: () -> Unit,
    onMeasureCloseCenter: () -> Unit,
    onStop: () -> Unit,
    onConfirmChannels: (ChannelConfirm) -> Unit,
    onOpenTvSync: () -> Unit,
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
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Editorial header: immediately explains what the app does
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Check your speaker wires",
                style = MaterialTheme.typography.headlineLarge
            )
            Text(
                text = "Connect this phone to your receiver (Bluetooth or AUX) to play test tones and listen with the mic",
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.InkSecondary
            )
        }

        // Seamless studio speaker photograph (no card frame)
        val leftActive = if (!isCloseMic) {
            state.stage == TestStage.CAPTURING_LEFT || state.stage == TestStage.CAPTURING_PHASE
        } else {
            state.closeMicPhase == CloseMicPhase.POSITION_LEFT_READY || state.closeMicPhase == CloseMicPhase.MEASURING_LEFT
        }
        val rightActive = if (!isCloseMic) {
            state.stage == TestStage.CAPTURING_RIGHT || state.stage == TestStage.CAPTURING_PHASE
        } else {
            state.closeMicPhase == CloseMicPhase.POSITION_RIGHT_READY || state.closeMicPhase == CloseMicPhase.MEASURING_RIGHT
        }
        val centerActive = isCloseMic && (
            state.closeMicPhase == CloseMicPhase.POSITION_CENTER_READY ||
                state.closeMicPhase == CloseMicPhase.MEASURING_CENTER
            )
        val activeHint = if (!isCloseMic) {
            when (state.stage) {
                TestStage.PLAYING_INTRO -> "Waking up your receiver"
                TestStage.CAPTURING_LEFT -> "Listening to left speaker"
                TestStage.CAPTURING_RIGHT -> "Listening to right speaker"
                TestStage.CAPTURING_PHASE -> "Comparing bass fullness across both speakers"
                TestStage.ANALYZING -> "Analyzing recording"
                else -> null
            }
        } else {
            val totalSteps = if (state.includeCenter) 3 else 2
            when (state.closeMicPhase) {
                CloseMicPhase.POSITION_LEFT_READY -> "Step 1 of $totalSteps — hold bottom of phone 20 cm from left woofer"
                CloseMicPhase.MEASURING_LEFT -> "Hold steady at left speaker"
                CloseMicPhase.POSITION_RIGHT_READY -> "Step 2 of $totalSteps — hold bottom of phone 20 cm from right woofer"
                CloseMicPhase.MEASURING_RIGHT -> "Hold steady at right speaker"
                CloseMicPhase.POSITION_CENTER_READY -> "Step 3 of 3 — set receiver to Dolby Surround, hold 20 cm from center"
                CloseMicPhase.MEASURING_CENTER -> "Hold steady at center speaker"
                CloseMicPhase.ANALYZING -> if (state.includeCenter) "Comparing left, right, and center" else "Comparing left and right"
                CloseMicPhase.ERROR -> "Check stopped — try again"
                else -> null
            }
        }

        SpeakerStageHero(
            leftActive = leftActive,
            rightActive = rightActive,
            statusHint = activeHint,
            isListening = busy,
            showCenter = isCloseMic && state.includeCenter,
            centerActive = centerActive
        )

        if (busy) {
            FriendlySoundMeter(metrics = state.liveMetrics, isActive = true)
            LinearProgressIndicator(
                progress = { if (!isCloseMic) state.progress else state.closeMicProgress },
                modifier = Modifier.fillMaxWidth().height(3.dp),
                color = AppColors.TerminalRed,
                trackColor = AppColors.PaperRecessed
            )
        }

        state.errorMessage?.let { err ->
            Text(err, color = AppColors.TerminalRed, style = MaterialTheme.typography.bodySmall)
        }

        // Primary action right under the speakers
        if (!isCloseMic) {
            if (state.isRunning) {
                SecondaryStopButton("Stop", onStop)
            } else {
                PrimaryInkButton(
                    label = if (state.directReport == null) "Start speaker check" else "Run check again",
                    icon = if (state.directReport == null) Icons.Rounded.PlayArrow else Icons.Rounded.Refresh,
                    onClick = onStartDirect
                )
            }
        } else {
            when (state.closeMicPhase) {
                CloseMicPhase.IDLE, CloseMicPhase.ERROR -> PrimaryInkButton(
                    label = if (state.includeCenter) "Start 3-step check" else "Start 2-step check",
                    icon = Icons.Rounded.Mic,
                    onClick = onStartCloseMic
                )
                CloseMicPhase.POSITION_LEFT_READY -> PrimaryInkButton("Measure left speaker", Icons.Rounded.Mic, onMeasureCloseLeft)
                CloseMicPhase.POSITION_RIGHT_READY -> PrimaryInkButton("Measure right speaker", Icons.Rounded.Mic, onMeasureCloseRight)
                CloseMicPhase.POSITION_CENTER_READY -> PrimaryInkButton("Measure center speaker", Icons.Rounded.Mic, onMeasureCloseCenter)
                CloseMicPhase.MEASURING_LEFT, CloseMicPhase.MEASURING_RIGHT, CloseMicPhase.MEASURING_CENTER ->
                    SecondaryStopButton("Cancel", onStop)
                CloseMicPhase.DONE -> SecondaryOutlineButton("Run check again", Icons.Rounded.Refresh, onStartCloseMic)
                CloseMicPhase.ANALYZING -> {}
            }
        }

        // Results appear immediately beneath the button when done
        if (!isCloseMic) {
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
            state.closeMicReport?.let { report ->
                FriendlyCloseMicResultSection(
                    report = report,
                    showAdvanced = showAdvancedClose,
                    onToggleAdvanced = { showAdvancedClose = !showAdvancedClose },
                    onShareSummary = onShareSummary
                )
            }
        }

        // Choose method — plain radio rows explaining the difference clearly
        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("How to run it", style = MaterialTheme.typography.titleSmall, color = AppColors.InkMuted)
                Text(
                    text = "No Bluetooth? TV sync →",
                    style = MaterialTheme.typography.titleSmall,
                    color = AppColors.InkSecondary,
                    modifier = Modifier.clickable(enabled = !busy) { onOpenTvSync() }
                )
            }
            Spacer(Modifier.height(6.dp))
            HorizontalDivider(color = AppColors.Hairline, thickness = 1.dp)
            MethodRadioRow(
                title = "From your seat",
                meta = "25s",
                description = "Plays from phone — receiver in Stereo or Direct",
                selected = !isCloseMic,
                enabled = !busy,
                onClick = { onSelectCheckStyle(TestMode.DIRECT) }
            )
            HorizontalDivider(color = AppColors.Hairline, thickness = 1.dp)
            MethodRadioRow(
                title = "Up close to each speaker",
                meta = "Auto L/R",
                description = "Plays from phone — hold mic 20 cm from each woofer",
                selected = isCloseMic,
                enabled = !busy,
                onClick = { onSelectCheckStyle(TestMode.CLOSE_MIC) }
            )
            if (isCloseMic) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !busy) { onSetIncludeCenter(!state.includeCenter) }
                        .padding(start = 28.dp, top = 4.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = state.includeCenter,
                        onCheckedChange = onSetIncludeCenter,
                        enabled = !busy,
                        colors = CheckboxDefaults.colors(
                            checkedColor = AppColors.TerminalRed,
                            uncheckedColor = AppColors.InkMuted,
                            checkmarkColor = AppColors.Paper
                        ),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Also check center speaker (3.0)", style = MaterialTheme.typography.bodyMedium)
                        Text("Uses Dolby Surround for step 3 only", style = MaterialTheme.typography.bodySmall, color = AppColors.InkMuted)
                    }
                }
            }
            HorizontalDivider(color = AppColors.Hairline, thickness = 1.dp)
        }

        // Plain-English explanation of what the app checks — fills screen purposefully, zero fluff
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("What gets checked", style = MaterialTheme.typography.titleSmall, color = AppColors.InkMuted)
            CheckExplainerRow("01", "Both speakers play", "Finds loose, muted, or disconnected cables")
            CheckExplainerRow("02", "Left and right aren't crossed", "Verified automatically in Up close mode")
            CheckExplainerRow("03", "Red (+) and black (−) match", "Flipped wires cancel bass and hollow out vocals")
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun MethodRadioRow(
    title: String,
    meta: String,
    description: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onClick() }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 3.dp)
                .size(16.dp)
                .clip(CircleShape)
                .border(
                    width = if (selected) 5.dp else 1.5.dp,
                    color = if (selected) AppColors.Ink else AppColors.InkMuted,
                    shape = CircleShape
                )
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = AppColors.Ink)
                Text(meta, style = AppType.MonoMeta)
            }
            Text(description, style = MaterialTheme.typography.bodySmall, color = AppColors.InkSecondary)
        }
    }
}

@Composable
private fun CheckExplainerRow(index: String, title: String, detail: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(index, style = AppType.MonoMeta, color = AppColors.TerminalRed, modifier = Modifier.padding(top = 2.dp))
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = AppColors.Ink)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = AppColors.InkMuted)
        }
    }
}

@Composable
private fun PrimaryInkButton(label: String, icon: ImageVector, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(AppRadii.Control),
        colors = ButtonDefaults.buttonColors(
            containerColor = AppColors.Ink,
            contentColor = AppColors.Paper
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun SecondaryStopButton(label: String, onClick: () -> Unit) {
    SecondaryOutlineButton(label, Icons.Rounded.Stop, onClick)
}

@Composable
private fun SecondaryOutlineButton(label: String, icon: ImageVector, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(AppRadii.Control),
        border = BorderStroke(1.dp, AppColors.HairlineStrong),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = AppColors.PaperElevated,
            contentColor = AppColors.Ink
        )
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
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
        OverallVerdict.SPEAKER_MISSING -> "Raise volume slightly and check both speaker connections"
        OverallVerdict.LEVEL_IMBALANCE -> "One side measured noticeably louder than the other"
        OverallVerdict.INCONCLUSIVE -> "Try Up close to eliminate room reflections"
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
            "Room calibration (e.g. Audyssey) can occasionally show false phase warnings from reflections; safe to press Ignore if wires match visually"
        )
        OverallVerdict.POLARITY_SWAPPED -> listOf(
            "Turn off the receiver",
            "Swap red (+) and black (−) on one speaker only",
            "Run this check again"
        )
        OverallVerdict.CHANNELS_SWAPPED -> listOf(
            "Turn off the receiver",
            "Swap the left and right cable pairs on the receiver",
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
                    .clip(RoundedCornerShape(AppRadii.Card))
                    .background(AppColors.PaperElevated)
                    .border(1.dp, AppColors.Hairline, RoundedCornerShape(AppRadii.Card))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Did left and right match?", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ConfirmChoiceButton("Correct", report.channelConfirm == ChannelConfirm.MATCHED, AppColors.Positive, Modifier.weight(1f)) {
                        onConfirmChannels(ChannelConfirm.MATCHED)
                    }
                    ConfirmChoiceButton("Swapped", report.channelConfirm == ChannelConfirm.SWAPPED, AppColors.TerminalRed, Modifier.weight(1f)) {
                        onConfirmChannels(ChannelConfirm.SWAPPED)
                    }
                }
            }
        }

        AdvancedDetailsToggle(showAdvanced, onToggleAdvanced) {
            AdvancedFullDetails(report, onShareSummary)
        }
    }
}

@Composable
private fun ConfirmChoiceButton(
    label: String,
    selected: Boolean,
    selectedColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(AppRadii.Control))
            .background(if (selected) selectedColor.copy(alpha = 0.12f) else AppColors.Paper)
            .border(1.dp, if (selected) selectedColor else AppColors.HairlineStrong, RoundedCornerShape(AppRadii.Control))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = if (selected) selectedColor else AppColors.Ink)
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
        AdvancedDetailsToggle(showAdvanced, onToggleAdvanced) {
            AdvancedCloseMicDetails(report, onShareSummary)
        }
    }
}
