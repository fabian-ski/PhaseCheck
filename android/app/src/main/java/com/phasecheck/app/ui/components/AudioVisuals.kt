package com.phasecheck.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.phasecheck.app.audio.ChannelConfirm
import com.phasecheck.app.audio.CloseMicReport
import com.phasecheck.app.audio.FullTestReport
import com.phasecheck.app.audio.LiveMetrics
import com.phasecheck.app.audio.OverallVerdict
import com.phasecheck.app.audio.PhaseBandResult
import com.phasecheck.app.audio.PolarityVerdict
import com.phasecheck.app.audio.PulsePolarityResult
import com.phasecheck.app.audio.TestMode
import com.phasecheck.app.ui.theme.AppColors
import kotlin.math.abs

fun verdictColor(verdict: OverallVerdict): Color = when (verdict) {
    OverallVerdict.PASS -> AppColors.AccentGreen
    OverallVerdict.POLARITY_SWAPPED, OverallVerdict.CHANNELS_SWAPPED, OverallVerdict.SPEAKER_MISSING -> AppColors.AccentRed
    OverallVerdict.LEVEL_IMBALANCE, OverallVerdict.INCONCLUSIVE -> AppColors.AccentAmber
}

fun polarityColor(verdict: PolarityVerdict): Color = when (verdict) {
    PolarityVerdict.IN_PHASE -> AppColors.AccentGreen
    PolarityVerdict.OUT_OF_PHASE -> AppColors.AccentRed
    PolarityVerdict.INCONCLUSIVE -> AppColors.AccentAmber
}

/**
 * Animated Left / Right speaker visual stage shown during tests (and at rest).
 */
@Composable
fun SpeakerStageVisualizer(
    leftActive: Boolean,
    rightActive: Boolean,
    pulseHint: String? = null,
    isListening: Boolean = false,
    leftLabel: String = "LEFT",
    rightLabel: String = "RIGHT",
    showCenter: Boolean = false,
    centerActive: Boolean = false,
    centerLabel: String = "CENTER",
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "speakerPulse")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseVal"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(AppColors.Surface)
            .border(1.dp, AppColors.Border, RoundedCornerShape(20.dp))
            .padding(vertical = 18.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SpeakerCabinet(
                label = leftLabel,
                active = leftActive,
                accent = AppColors.AccentGreen,
                pulse = if (leftActive) pulse else 0f,
                compact = showCenter
            )
            if (showCenter) {
                SpeakerCabinet(
                    label = centerLabel,
                    active = centerActive,
                    accent = AppColors.AccentPurple,
                    pulse = if (centerActive) pulse else 0f,
                    compact = true
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(if (isListening) 14.dp else 10.dp)
                            .clip(CircleShape)
                            .background(
                                if (isListening) AppColors.AccentBlue.copy(alpha = 0.45f + 0.55f * pulse)
                                else AppColors.Border
                            )
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (isListening) "Listening" else "You",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isListening) AppColors.AccentBlue else AppColors.TextSecondary
                    )
                }
            }
            SpeakerCabinet(
                label = rightLabel,
                active = rightActive,
                accent = AppColors.AccentBlue,
                pulse = if (rightActive) pulse else 0f,
                compact = showCenter
            )
        }
        if (pulseHint != null) {
            Spacer(Modifier.height(14.dp))
            Text(
                text = pulseHint,
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.TextPrimary.copy(alpha = 0.9f),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun SpeakerCabinet(
    label: String,
    active: Boolean,
    accent: Color,
    pulse: Float,
    compact: Boolean = false
) {
    val borderColor = if (active) accent.copy(alpha = 0.55f + 0.45f * pulse) else AppColors.Border
    val bgColor = if (active) accent.copy(alpha = 0.12f + 0.08f * pulse) else AppColors.Background
    Column(
        modifier = Modifier
            .width(if (compact) 94.dp else 104.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(if (active) 2.dp else 1.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            label,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = if (compact) 10.sp else 11.sp),
            color = if (active) AppColors.TextPrimary else AppColors.TextSecondary
        )
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .size(if (compact) 38.dp else 44.dp)
                .clip(CircleShape)
                .background(if (active) accent.copy(alpha = 0.25f) else AppColors.SurfaceElevated)
                .border(
                    width = if (active) (2.5f + pulse * 1.5f).dp else 1.5.dp,
                    color = if (active) accent else AppColors.Border,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(if (active) (13f + pulse * 4f).dp else 11.dp)
                    .clip(CircleShape)
                    .background(if (active) accent else AppColors.TextSecondary.copy(alpha = 0.4f))
            )
        }
    }
}

/**
 * Simple, friendly sound level bar (hides technical dBFS unless requested).
 */
@Composable
fun FriendlySoundMeter(
    metrics: LiveMetrics,
    isActive: Boolean,
    showTechnicalReadout: Boolean = false,
    modifier: Modifier = Modifier
) {
    val levelNorm = ((metrics.rmsDb + 68f) / 60f).coerceIn(0f, 1f)
    val hintText = when {
        !isActive -> "Microphone ready"
        levelNorm < 0.08f -> "Quiet — play audio or turn up slightly"
        levelNorm > 0.90f -> "Very loud — turn volume down a little"
        else -> "Hearing sound clearly"
    }
    val barColor = when {
        !isActive -> AppColors.Border
        levelNorm > 0.90f -> AppColors.AccentRed
        levelNorm < 0.08f -> AppColors.AccentAmber
        else -> AppColors.AccentGreen
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(AppColors.Surface)
            .border(1.dp, AppColors.Border, RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (isActive) barColor else AppColors.TextSecondary)
                )
                Spacer(Modifier.width(8.dp))
                Text(hintText, style = MaterialTheme.typography.bodySmall, color = AppColors.TextPrimary.copy(alpha = 0.9f))
            }
            if (showTechnicalReadout && isActive) {
                Text(String.format("%.0f dBFS", metrics.rmsDb), style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(AppColors.SurfaceElevated)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(if (isActive) levelNorm.coerceAtLeast(0.03f) else 0f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(barColor)
            )
        }
    }
}

enum class CheckState { OK, BAD, UNKNOWN }

@Composable
fun FriendlyCheckRow(label: String, statusText: String, state: CheckState) {
    val color = when (state) {
        CheckState.OK -> AppColors.AccentGreen
        CheckState.BAD -> AppColors.AccentRed
        CheckState.UNKNOWN -> AppColors.AccentAmber
    }
    val icon = when (state) {
        CheckState.OK -> Icons.Rounded.CheckCircle
        CheckState.BAD -> Icons.Rounded.Cancel
        CheckState.UNKNOWN -> Icons.AutoMirrored.Rounded.HelpOutline
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
        Text(
            statusText,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = color
        )
    }
}

/**
 * Big, reassuring consumer-friendly hero verdict card (zero DSP jargon).
 */
@Composable
fun FriendlyVerdictCard(
    verdict: OverallVerdict,
    title: String,
    subtitle: String,
    stepsToFix: List<String>,
    checkRows: List<Triple<String, String, CheckState>>
) {
    val accent = verdictColor(verdict)
    val icon = when (verdict) {
        OverallVerdict.PASS -> Icons.Rounded.CheckCircle
        OverallVerdict.INCONCLUSIVE -> Icons.AutoMirrored.Rounded.HelpOutline
        OverallVerdict.LEVEL_IMBALANCE -> Icons.Rounded.Warning
        else -> Icons.Rounded.Error
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(accent.copy(alpha = 0.11f))
            .border(1.5.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            color = AppColors.TextPrimary
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = AppColors.TextPrimary.copy(alpha = 0.88f)
        )

        Spacer(Modifier.height(14.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(AppColors.Background.copy(alpha = 0.55f))
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            checkRows.forEach { (label, status, st) ->
                FriendlyCheckRow(label, status, st)
            }
        }

        if (stepsToFix.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(AppColors.Background.copy(alpha = 0.42f))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = if (verdict == OverallVerdict.PASS) "Good to know" else "How to fix it",
                    style = MaterialTheme.typography.titleSmall,
                    color = accent
                )
                stepsToFix.forEachIndexed { i, step ->
                    Text(
                        text = if (verdict == OverallVerdict.PASS) "• $step" else "${i + 1}. $step",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.TextPrimary.copy(alpha = 0.88f)
                    )
                }
            }
        }
    }
}

/**
 * Expandable "Advanced details" drawer shared across all result views.
 */
@Composable
fun AdvancedDetailsToggle(
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AppColors.Surface)
            .border(1.dp, AppColors.Border, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggle() }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (expanded) "Hide advanced results" else "Show advanced results",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Decibels, phase bands, pulse waveforms & mic info",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = AppColors.AccentBlue
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                content()
            }
        }
    }
}

fun buildFullSummaryText(r: FullTestReport): String = buildString {
    appendLine("PhaseCheck Stereo Check (${if (r.mode == TestMode.TV_LISTEN) "TV Sync" else "Direct"})")
    appendLine("Verdict: ${r.overallVerdict} — ${r.headline}")
    appendLine("Left: ${if (r.leftPresent) String.format("%.1f dBFS", r.leftPresenceDb) else "Missing"} | Right: ${if (r.rightPresent) String.format("%.1f dBFS", r.rightPresenceDb) else "Missing"} | Balance: ${String.format("%+.1f dB", r.balanceDb)}")
    appendLine("Ambient noise floor: ${String.format("%.1f dBFS", r.noiseFloorDb)}")
    appendLine("Combined 3-band phase delta: ${String.format("%+.1f dB", r.combinedPhaseDeltaDb)} (${r.phaseSumVerdict})")
    r.phaseBands.forEach {
        appendLine("  - ${it.name}: in=${String.format("%.1f", it.inPhaseDb)} dB, out=${String.format("%.1f", it.outPhaseDb)} dB, delta=${String.format("%+.1f", it.deltaDb)} dB (${it.verdict})")
    }
    r.pulsePolarity?.let { p ->
        appendLine("Pulse polarity: ${p.verdict}, r=${String.format("%+.2f", p.correlation)}, L=${p.leftPulse.detectedCount}/${p.leftPulse.expectedCount}, R=${p.rightPulse.detectedCount}/${p.rightPulse.expectedCount}")
    }
    appendLine("L/R confirmation: ${r.channelConfirm}")
    appendLine("Mic path: ${if (r.usedUnprocessedMic) "UNPROCESSED (raw)" else "VOICE_RECOGNITION/MIC"}")
}

fun buildCloseMicSummaryText(r: CloseMicReport): String = buildString {
    appendLine("PhaseCheck Close-Mic Precision Check")
    appendLine("Verdict: ${r.overallVerdict} — ${r.headline}")
    appendLine("L/R swapped: ${r.channelsSwapped ?: "inconclusive"}")
    appendLine("At LEFT speaker: L=${String.format("%.1f dB", r.leftAtLeftDb)}, R=${String.format("%.1f dB", r.rightAtLeftDb)} (sep=${String.format("%+.1f dB", r.separationLeftDb)})")
    appendLine("At RIGHT speaker: L=${String.format("%.1f dB", r.leftAtRightDb)}, R=${String.format("%.1f dB", r.rightAtRightDb)} (sep=${String.format("%+.1f dB", r.separationRightDb)})")
    appendLine("Pulse polarity: ${r.pulsePolarity.verdict}, r=${String.format("%+.2f", r.pulsePolarity.correlation)}, conf=${String.format("%.0f%%", r.pulsePolarity.confidence * 100)}")
    r.centerResult?.let { c ->
        appendLine("Center (80-800 Hz): ${c.verdict}, pulses=${c.detectedPulses}/${c.expectedPulses}, peak=${String.format("%.1f dB", c.peakRmsDb)}, snr=${String.format("%.1f dB", c.snrDb)}, vsL=${String.format("%+.2f", c.corrVsLeft)}, vsR=${String.format("%+.2f", c.corrVsRight)}")
        if (c.markerInfo.isNotEmpty()) appendLine("Step 3 (Center): ${c.markerInfo}")
    }
    if (r.leftMicSourceMarkers.isNotEmpty()) appendLine("Step 1: ${r.leftMicSourceMarkers}")
    if (r.rightMicSourceMarkers.isNotEmpty()) appendLine("Step 2: ${r.rightMicSourceMarkers}")
    appendLine("Mic path: ${if (r.usedUnprocessedMic) "UNPROCESSED (raw)" else "MIC / VOICE_RECOGNITION"}")
}

@Composable
fun AdvancedFullDetails(
    report: FullTestReport,
    onShareSummary: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MetricPill(
            label = "Left Level",
            value = if (report.leftPresent) String.format("%.1f dB", report.leftPresenceDb) else "Missing",
            valueColor = if (report.leftPresent) AppColors.AccentGreen else AppColors.AccentRed,
            modifier = Modifier.weight(1f)
        )
        MetricPill(
            label = "Right Level",
            value = if (report.rightPresent) String.format("%.1f dB", report.rightPresenceDb) else "Missing",
            valueColor = if (report.rightPresent) AppColors.AccentBlue else AppColors.AccentRed,
            modifier = Modifier.weight(1f)
        )
        MetricPill(
            label = "Balance",
            value = String.format("%+.1f dB", report.balanceDb),
            valueColor = if (abs(report.balanceDb) <= 3.0f) AppColors.TextPrimary else AppColors.AccentAmber,
            modifier = Modifier.weight(1f)
        )
    }
    PhaseBandTable(bands = report.phaseBands, combinedDeltaDb = report.combinedPhaseDeltaDb)
    report.pulsePolarity?.let { PulseOverlayCard(result = it) }
    Text(
        text = "Noise floor: ${String.format("%.1f dBFS", report.noiseFloorDb)}  •  Mic: ${if (report.usedUnprocessedMic) "UNPROCESSED (raw)" else "VOICE_RECOGNITION / MIC"}",
        style = MaterialTheme.typography.bodySmall
    )
    OutlinedButton(
        onClick = { onShareSummary(buildFullSummaryText(report)) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp)
    ) {
        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Share diagnostic report")
    }
}

@Composable
fun AdvancedCloseMicDetails(
    report: CloseMicReport,
    onShareSummary: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MetricPill(
            label = "L/R Isolation (L)",
            value = String.format("%+.1f dB", report.separationLeftDb),
            modifier = Modifier.weight(1f)
        )
        MetricPill(
            label = "L/R Isolation (R)",
            value = String.format("%+.1f dB", report.separationRightDb),
            modifier = Modifier.weight(1f)
        )
    }
    Text(
        text = String.format(
            "At LEFT spot: L %.1f dB / R %.1f dB  •  At RIGHT spot: L %.1f dB / R %.1f dB",
            report.leftAtLeftDb, report.rightAtLeftDb, report.leftAtRightDb, report.rightAtRightDb
        ),
        style = MaterialTheme.typography.bodySmall
    )
    PulseOverlayCard(result = report.pulsePolarity)
    report.centerResult?.let { c ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(AppColors.Background)
                .border(1.dp, AppColors.Border, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Center Woofer (80–800 Hz)", style = MaterialTheme.typography.titleMedium)
                Text(
                    "${c.detectedPulses}/${c.expectedPulses} pulses",
                    style = MaterialTheme.typography.bodySmall,
                    color = polarityColor(c.verdict)
                )
            }
            Text(
                String.format(
                    "Level %.1f dB (SNR %.1f dB)  •  vs Left %+.2f  •  vs Right %+.2f",
                    c.peakRmsDb, c.snrDb, c.corrVsLeft, c.corrVsRight
                ),
                style = MaterialTheme.typography.bodySmall
            )
            if (c.markerInfo.isNotEmpty()) {
                Text("Step 3: ${c.markerInfo}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    Text(
        text = buildString {
            append("Mic: ${if (report.usedUnprocessedMic) "UNPROCESSED (raw)" else "MIC / VOICE_RECOGNITION"}")
            if (report.leftMicSourceMarkers.isNotEmpty()) append("\nStep 1: ${report.leftMicSourceMarkers}")
            if (report.rightMicSourceMarkers.isNotEmpty()) append("\nStep 2: ${report.rightMicSourceMarkers}")
        },
        style = MaterialTheme.typography.bodySmall
    )
    OutlinedButton(
        onClick = { onShareSummary(buildCloseMicSummaryText(report)) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp)
    ) {
        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Share diagnostic report")
    }
}

@Composable
fun PulseOverlayCard(result: PulsePolarityResult) {
    val accent = polarityColor(result.verdict)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(AppColors.Background)
            .border(1.dp, AppColors.Border, RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Asymmetric Pulse Overlay", style = MaterialTheme.typography.titleMedium)
            Text(
                text = String.format("r = %+.2f", result.correlation),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Left (${result.leftPulse.detectedCount}/${result.leftPulse.expectedCount}) vs Right (${result.rightPulse.detectedCount}/${result.rightPulse.expectedCount}) — aligned curves = matching wiring, mirrored = flipped.",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(8.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(AppColors.Surface)
        ) {
            val midY = size.height / 2f
            drawLine(
                color = AppColors.Border,
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 1.5f
            )

            fun drawWave(wave: FloatArray, color: Color) {
                if (wave.isEmpty()) return
                val peak = wave.maxOfOrNull { abs(it) }?.takeIf { it > 1e-6f } ?: return
                val path = Path()
                val dx = size.width / (wave.size - 1).coerceAtLeast(1)
                for (i in wave.indices) {
                    val x = i * dx
                    val y = midY - (wave[i] / peak) * (midY * 0.78f)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path = path, color = color, style = Stroke(width = 3f, cap = StrokeCap.Round))
            }

            drawWave(result.leftPulse.averageWaveform, AppColors.AccentGreen)
            drawWave(result.rightPulse.averageWaveform, AppColors.AccentBlue)
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendDot(AppColors.AccentGreen, "Left pulse")
            LegendDot(AppColors.AccentBlue, "Right pulse")
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun PhaseBandTable(bands: List<PhaseBandResult>, combinedDeltaDb: Float) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(AppColors.Background)
            .border(1.dp, AppColors.Border, RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("3-Band Phase Sum Check", style = MaterialTheme.typography.titleMedium)
            val color = when {
                combinedDeltaDb >= 2.0f -> AppColors.AccentGreen
                combinedDeltaDb <= -2.0f -> AppColors.AccentRed
                else -> AppColors.AccentAmber
            }
            Text(
                text = String.format("%+.1f dB", combinedDeltaDb),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                color = color
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Positive Δ means in-phase bass sounded louder than out-of-phase bass.",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(8.dp))
        bands.forEach { b ->
            val color = polarityColor(b.verdict)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(b.name, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = String.format("In %.1f dB  •  Out %.1f dB", b.inPhaseDb, b.outPhaseDb),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(color.copy(alpha = 0.16f))
                        .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = String.format("%+.1f dB", b.deltaDb),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = color
                    )
                }
            }
        }
    }
}

@Composable
fun MetricPill(label: String, value: String, valueColor: Color = AppColors.TextPrimary, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(AppColors.Background)
            .border(1.dp, AppColors.Border, RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(2.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = valueColor
        )
    }
}

