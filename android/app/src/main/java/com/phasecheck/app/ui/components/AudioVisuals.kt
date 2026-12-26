package com.phasecheck.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.phasecheck.app.audio.CloseMicReport
import com.phasecheck.app.audio.FullTestReport
import com.phasecheck.app.audio.LiveMetrics
import com.phasecheck.app.audio.OverallVerdict
import com.phasecheck.app.audio.PhaseBandResult
import com.phasecheck.app.audio.PolarityVerdict
import com.phasecheck.app.audio.PulsePolarityResult
import com.phasecheck.app.audio.TestMode
import com.phasecheck.app.ui.theme.AppColors
import com.phasecheck.app.ui.theme.AppMotion
import com.phasecheck.app.ui.theme.AppRadii
import com.phasecheck.app.ui.theme.AppType
import kotlin.math.abs

fun verdictColor(verdict: OverallVerdict): Color = when (verdict) {
    OverallVerdict.PASS -> AppColors.Positive
    OverallVerdict.POLARITY_SWAPPED, OverallVerdict.CHANNELS_SWAPPED, OverallVerdict.SPEAKER_MISSING -> AppColors.Negative
    OverallVerdict.LEVEL_IMBALANCE, OverallVerdict.INCONCLUSIVE -> AppColors.Accent
}

fun polarityColor(verdict: PolarityVerdict): Color = when (verdict) {
    PolarityVerdict.IN_PHASE -> AppColors.Positive
    PolarityVerdict.OUT_OF_PHASE -> AppColors.Negative
    PolarityVerdict.INCONCLUSIVE -> AppColors.Accent
}

/**
 * Architectural front-stage speaker diagram — the single visual anchor of the app.
 * Uses matte graphite cabinets and a restrained amber highlight on the active channel.
 * No looping resize/glow animations; only a quiet opacity cue when live listening is active.
 */
@Composable
fun SpeakerStageVisualizer(
    leftActive: Boolean,
    rightActive: Boolean,
    statusHint: String? = null,
    isListening: Boolean = false,
    leftLabel: String = "Left",
    rightLabel: String = "Right",
    showCenter: Boolean = false,
    centerActive: Boolean = false,
    centerLabel: String = "Center",
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppRadii.Panel))
            .background(AppColors.Surface)
            .border(1.dp, AppColors.Hairline, RoundedCornerShape(AppRadii.Panel))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Subtle listening status line (signature dot + label)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (showCenter) "Front stage (3.0)" else "Stereo stage (2.0)",
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.TextMuted
            )
            LiveDotLabel(isLive = isListening)
        }

        Spacer(Modifier.height(20.dp))

        // Speaker cabinets seated on a hairline acoustic axis
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SpeakerCabinet(
                    label = leftLabel,
                    active = leftActive,
                    compact = showCenter
                )
                if (showCenter) {
                    SpeakerCabinet(
                        label = centerLabel,
                        active = centerActive,
                        compact = true
                    )
                } else {
                    // Listening position crosshair marker
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(AppColors.Deepest)
                                .border(1.dp, AppColors.HairlineStrong, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (isListening) AppColors.Accent else AppColors.TextMuted)
                            )
                        }
                        Text(
                            text = if (isListening) "Mic" else "Seat",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppColors.TextMuted
                        )
                    }
                }
                SpeakerCabinet(
                    label = rightLabel,
                    active = rightActive,
                    compact = showCenter
                )
            }
        }

        if (statusHint != null) {
            Spacer(Modifier.height(20.dp))
            HorizontalDivider(color = AppColors.Hairline, thickness = 1.dp)
            Spacer(Modifier.height(12.dp))
            Text(
                text = statusHint,
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun LiveDotLabel(isLive: Boolean) {
    val dotAlpha = if (isLive) {
        val transition = rememberInfiniteTransition(label = "liveDot")
        val a by transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 700, easing = AppMotion.EaseOut),
                repeatMode = RepeatMode.Reverse
            ),
            label = "alpha"
        )
        a
    } else {
        1f
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(
                    if (isLive) AppColors.Accent.copy(alpha = dotAlpha)
                    else AppColors.TextMuted.copy(alpha = 0.5f)
                )
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (isLive) "Listening" else "Idle",
            style = MaterialTheme.typography.bodySmall,
            color = if (isLive) AppColors.TextPrimary else AppColors.TextMuted
        )
    }
}

@Composable
private fun SpeakerCabinet(
    label: String,
    active: Boolean,
    compact: Boolean
) {
    val bg by animateColorAsState(
        targetValue = if (active) AppColors.SurfaceRaised else AppColors.Deepest,
        animationSpec = tween(AppMotion.FAST_MS, easing = AppMotion.EaseOut),
        label = "cabBg"
    )
    val border by animateColorAsState(
        targetValue = if (active) AppColors.Accent.copy(alpha = 0.72f) else AppColors.Hairline,
        animationSpec = tween(AppMotion.FAST_MS, easing = AppMotion.EaseOut),
        label = "cabBorder"
    )
    val ringColor by animateColorAsState(
        targetValue = if (active) AppColors.Accent else AppColors.HairlineStrong,
        animationSpec = tween(AppMotion.FAST_MS, easing = AppMotion.EaseOut),
        label = "ringColor"
    )

    Column(
        modifier = Modifier
            .width(if (compact) 88.dp else 104.dp)
            .clip(RoundedCornerShape(AppRadii.Card))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(AppRadii.Card))
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Polarity mark signature (+ dot or quiet dot)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = if (active) AppColors.TextPrimary else AppColors.TextSecondary
            )
            if (active) {
                Text(
                    text = "+",
                    style = AppType.MonoMeta,
                    color = AppColors.Accent
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        // Machined woofer concentric rings
        Box(
            modifier = Modifier
                .size(if (compact) 44.dp else 52.dp)
                .clip(CircleShape)
                .background(AppColors.Deepest)
                .border(1.5.dp, ringColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 28.dp else 32.dp)
                    .clip(CircleShape)
                    .border(1.dp, AppColors.HairlineStrong, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 12.dp else 14.dp)
                        .clip(CircleShape)
                        .background(if (active) AppColors.Accent else AppColors.SurfaceRaised)
                )
            }
        }
    }
}

/**
 * Restrained horizontal mic meter (no neon gradient, tabular mono readout).
 */
@Composable
fun FriendlySoundMeter(
    metrics: LiveMetrics,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val levelNorm = ((metrics.rmsDb + 68f) / 60f).coerceIn(0f, 1f)
    val hintText = when {
        !isActive -> "Microphone ready"
        levelNorm < 0.08f -> "Quiet — raise volume slightly"
        levelNorm > 0.90f -> "Clipping — lower volume slightly"
        else -> "Input level good"
    }
    val fillColor = when {
        !isActive -> AppColors.HairlineStrong
        levelNorm > 0.90f -> AppColors.Negative
        levelNorm < 0.08f -> AppColors.Accent
        else -> AppColors.Positive
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppRadii.Card))
            .background(AppColors.Surface)
            .border(1.dp, AppColors.Hairline, RoundedCornerShape(AppRadii.Card))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(hintText, style = MaterialTheme.typography.bodySmall, color = AppColors.TextSecondary)
            Text(
                text = if (isActive) String.format("%.0f dBFS", metrics.rmsDb) else "—",
                style = AppType.MonoMeta,
                color = AppColors.TextMuted
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(AppColors.SurfaceRaised)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(if (isActive) levelNorm.coerceAtLeast(0.02f) else 0f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(fillColor)
            )
        }
    }
}

enum class CheckState { OK, BAD, UNKNOWN }

@Composable
fun FriendlyCheckRow(label: String, statusText: String, state: CheckState) {
    val color = when (state) {
        CheckState.OK -> AppColors.Positive
        CheckState.BAD -> AppColors.Negative
        CheckState.UNKNOWN -> AppColors.Accent
    }
    val icon = when (state) {
        CheckState.OK -> Icons.Rounded.CheckCircle
        CheckState.BAD -> Icons.Rounded.Cancel
        CheckState.UNKNOWN -> Icons.AutoMirrored.Rounded.HelpOutline
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.width(24.dp), contentAlignment = Alignment.CenterStart) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            }
            Text(label, style = MaterialTheme.typography.bodyMedium, color = AppColors.TextPrimary)
        }
        Text(
            statusText,
            style = MaterialTheme.typography.bodyMedium,
            color = color
        )
    }
}

/**
 * Quiet, unambiguous result card: neutral surface + hairline + single semantic status cue.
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
        OverallVerdict.LEVEL_IMBALANCE -> Icons.Rounded.WarningAmber
        else -> Icons.Rounded.ErrorOutline
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppRadii.Panel))
            .background(AppColors.Surface)
            .border(1.dp, AppColors.HairlineStrong, RoundedCornerShape(AppRadii.Panel))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header row: status mark + title/subtitle left-aligned (no centered hero slop)
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(AppRadii.Control))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = AppColors.TextPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppColors.TextSecondary
                )
            }
        }

        // Check rows inside nested calm surface (inner radius 12 -> 8 inside 16-8)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(AppRadii.Card))
                .background(AppColors.Deepest)
                .border(1.dp, AppColors.Hairline, RoundedCornerShape(AppRadii.Card))
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            checkRows.forEachIndexed { i, (label, status, st) ->
                FriendlyCheckRow(label, status, st)
                if (i < checkRows.lastIndex) {
                    HorizontalDivider(color = AppColors.Hairline, thickness = 1.dp)
                }
            }
        }

        if (stepsToFix.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (verdict == OverallVerdict.PASS) "Notes" else "Next steps",
                    style = MaterialTheme.typography.titleSmall,
                    color = AppColors.TextMuted
                )
                stepsToFix.forEachIndexed { i, step ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (verdict == OverallVerdict.PASS) "·" else "${i + 1}.",
                            style = AppType.MonoMeta,
                            color = AppColors.TextMuted
                        )
                        Text(
                            text = step,
                            style = MaterialTheme.typography.bodySmall,
                            color = AppColors.TextSecondary
                        )
                    }
                }
            }
        }
    }
}

/**
 * Expandable "Advanced results" panel with quiet hairline divider.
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
            .clip(RoundedCornerShape(AppRadii.Panel))
            .background(AppColors.Surface)
            .border(1.dp, AppColors.Hairline, RoundedCornerShape(AppRadii.Panel))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggle() }
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (expanded) "Hide advanced results" else "Advanced results",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Levels, phase bands, pulse overlay, mic path",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.TextMuted
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = AppColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(AppMotion.MEDIUM_MS, easing = AppMotion.EaseOut)) +
                fadeIn(tween(AppMotion.FAST_MS, easing = AppMotion.EaseOut)),
            exit = shrinkVertically(tween(AppMotion.MEDIUM_MS, easing = AppMotion.EaseOut)) +
                fadeOut(tween(AppMotion.FAST_MS, easing = AppMotion.EaseOut))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HorizontalDivider(color = AppColors.Hairline, thickness = 1.dp)
                Spacer(Modifier.height(4.dp))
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
    appendLine("Mic path: ${if (r.usedUnprocessedMic) "UNPROCESSED (raw)" else "MIC / VOICE_RECOGNITION"}")
}

fun buildCloseMicSummaryText(r: CloseMicReport): String = buildString {
    appendLine("PhaseCheck Close-Mic Precision Check")
    appendLine("Verdict: ${r.overallVerdict} — ${r.headline}")
    appendLine("L/R swapped: ${r.channelsSwapped ?: "inconclusive"}")
    appendLine("At Left speaker: L=${String.format("%.1f dB", r.leftAtLeftDb)}, R=${String.format("%.1f dB", r.rightAtLeftDb)} (sep=${String.format("%+.1f dB", r.separationLeftDb)})")
    appendLine("At Right speaker: L=${String.format("%.1f dB", r.leftAtRightDb)}, R=${String.format("%.1f dB", r.rightAtRightDb)} (sep=${String.format("%+.1f dB", r.separationRightDb)})")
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
            label = "Left",
            value = if (report.leftPresent) String.format("%.1f dB", report.leftPresenceDb) else "Missing",
            valueColor = if (report.leftPresent) AppColors.TextPrimary else AppColors.Negative,
            modifier = Modifier.weight(1f)
        )
        MetricPill(
            label = "Right",
            value = if (report.rightPresent) String.format("%.1f dB", report.rightPresenceDb) else "Missing",
            valueColor = if (report.rightPresent) AppColors.TextPrimary else AppColors.Negative,
            modifier = Modifier.weight(1f)
        )
        MetricPill(
            label = "Balance",
            value = String.format("%+.1f dB", report.balanceDb),
            valueColor = if (abs(report.balanceDb) <= 3.0f) AppColors.TextPrimary else AppColors.Accent,
            modifier = Modifier.weight(1f)
        )
    }
    PhaseBandTable(bands = report.phaseBands, combinedDeltaDb = report.combinedPhaseDeltaDb)
    report.pulsePolarity?.let { PulseOverlayCard(result = it) }
    Text(
        text = "Noise floor ${String.format("%.1f dBFS", report.noiseFloorDb)} · Mic ${if (report.usedUnprocessedMic) "unprocessed" else "mic / voice_recognition"}",
        style = AppType.MonoMeta
    )
    SecondaryActionButton(
        label = "Share diagnostic report",
        onClick = { onShareSummary(buildFullSummaryText(report)) }
    )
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
            label = "Isolation L",
            value = String.format("%+.1f dB", report.separationLeftDb),
            modifier = Modifier.weight(1f)
        )
        MetricPill(
            label = "Isolation R",
            value = String.format("%+.1f dB", report.separationRightDb),
            modifier = Modifier.weight(1f)
        )
    }
    Text(
        text = String.format(
            "Left spot  L %.1f · R %.1f dB\nRight spot L %.1f · R %.1f dB",
            report.leftAtLeftDb, report.rightAtLeftDb, report.leftAtRightDb, report.rightAtRightDb
        ),
        style = AppType.MonoMeta
    )
    PulseOverlayCard(result = report.pulsePolarity)
    report.centerResult?.let { c ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(AppRadii.Card))
                .background(AppColors.Deepest)
                .border(1.dp, AppColors.Hairline, RoundedCornerShape(AppRadii.Card))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Center woofer (80–800 Hz)", style = MaterialTheme.typography.titleMedium)
                Text(
                    "${c.detectedPulses}/${c.expectedPulses}",
                    style = AppType.MonoMeta,
                    color = polarityColor(c.verdict)
                )
            }
            Text(
                String.format(
                    "%.1f dB · snr %.1f dB · vs L %+.2f · vs R %+.2f",
                    c.peakRmsDb, c.snrDb, c.corrVsLeft, c.corrVsRight
                ),
                style = AppType.MonoMeta
            )
            if (c.markerInfo.isNotEmpty()) {
                Text("Step 3  ${c.markerInfo}", style = AppType.MonoMeta)
            }
        }
    }
    Text(
        text = buildString {
            append("Mic ${if (report.usedUnprocessedMic) "unprocessed" else "mic / voice_recognition"}")
            if (report.leftMicSourceMarkers.isNotEmpty()) append("\nStep 1  ${report.leftMicSourceMarkers}")
            if (report.rightMicSourceMarkers.isNotEmpty()) append("\nStep 2  ${report.rightMicSourceMarkers}")
        },
        style = AppType.MonoMeta
    )
    SecondaryActionButton(
        label = "Share diagnostic report",
        onClick = { onShareSummary(buildCloseMicSummaryText(report)) }
    )
}

@Composable
private fun SecondaryActionButton(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp),
        shape = RoundedCornerShape(AppRadii.Control),
        border = BorderStroke(1.dp, AppColors.HairlineStrong),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = AppColors.SurfaceRaised,
            contentColor = AppColors.TextPrimary
        )
    ) {
        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp), tint = AppColors.TextSecondary)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * Studio oscilloscope-style overlay: one warm amber trace (Left) vs a quiet neutral trace (Right).
 */
@Composable
fun PulseOverlayCard(result: PulsePolarityResult) {
    val verdictCol = polarityColor(result.verdict)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppRadii.Card))
            .background(AppColors.Deepest)
            .border(1.dp, AppColors.Hairline, RoundedCornerShape(AppRadii.Card))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Pulse overlay", style = MaterialTheme.typography.titleMedium)
            Text(
                text = String.format("r %+.2f", result.correlation),
                style = AppType.MonoMeta,
                color = verdictCol
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .clip(RoundedCornerShape(AppRadii.Control))
                .background(AppColors.Background)
                .border(1.dp, AppColors.Hairline, RoundedCornerShape(AppRadii.Control))
        ) {
            val midY = size.height / 2f
            val gridColor = Color(0x12EDEDED)
            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            // Subtle oscilloscope grid
            drawLine(gridColor, Offset(0f, size.height * 0.25f), Offset(size.width, size.height * 0.25f), strokeWidth = 1f, pathEffect = dash)
            drawLine(gridColor, Offset(0f, size.height * 0.75f), Offset(size.width, size.height * 0.75f), strokeWidth = 1f, pathEffect = dash)
            drawLine(Color(0x20EDEDED), Offset(0f, midY), Offset(size.width, midY), strokeWidth = 1f)

            fun drawWave(wave: FloatArray, color: Color, strokeWidth: Float) {
                if (wave.isEmpty()) return
                val peak = wave.maxOfOrNull { abs(it) }?.takeIf { it > 1e-6f } ?: return
                val path = Path()
                val dx = size.width / (wave.size - 1).coerceAtLeast(1)
                for (i in wave.indices) {
                    val x = i * dx
                    val y = midY - (wave[i] / peak) * (midY * 0.76f)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // Quiet neutral reference behind, warm amber leading trace in front
            drawWave(result.rightPulse.averageWaveform, AppColors.TextSecondary.copy(alpha = 0.7f), 2.5f)
            drawWave(result.leftPulse.averageWaveform, AppColors.Accent, 3f)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LegendDot(AppColors.Accent, "Left (${result.leftPulse.detectedCount}/${result.leftPulse.expectedCount})")
                LegendDot(AppColors.TextSecondary, "Right (${result.rightPulse.detectedCount}/${result.rightPulse.expectedCount})")
            }
            Text("Aligned = match", style = AppType.MonoMeta)
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(8.dp))
        Text(label, style = AppType.MonoMeta, color = AppColors.TextSecondary)
    }
}

@Composable
fun PhaseBandTable(bands: List<PhaseBandResult>, combinedDeltaDb: Float) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppRadii.Card))
            .background(AppColors.Deepest)
            .border(1.dp, AppColors.Hairline, RoundedCornerShape(AppRadii.Card))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Phase sum (3 bands)", style = MaterialTheme.typography.titleMedium)
            val color = when {
                combinedDeltaDb >= 2.0f -> AppColors.Positive
                combinedDeltaDb <= -2.0f -> AppColors.Negative
                else -> AppColors.Accent
            }
            Text(
                text = String.format("%+.1f dB", combinedDeltaDb),
                style = AppType.MonoMeta,
                color = color
            )
        }
        bands.forEachIndexed { idx, b ->
            val color = polarityColor(b.verdict)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(b.name, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = String.format("in %.1f · out %.1f dB", b.inPhaseDb, b.outPhaseDb),
                        style = AppType.MonoMeta
                    )
                }
                Text(
                    text = String.format("%+.1f dB", b.deltaDb),
                    style = AppType.MonoMeta,
                    color = color
                )
            }
            if (idx < bands.lastIndex) {
                HorizontalDivider(color = AppColors.Hairline, thickness = 1.dp)
            }
        }
    }
}

@Composable
fun MetricPill(
    label: String,
    value: String,
    valueColor: Color = AppColors.TextPrimary,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(AppRadii.Card))
            .background(AppColors.Deepest)
            .border(1.dp, AppColors.Hairline, RoundedCornerShape(AppRadii.Card))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted)
        Text(
            value,
            style = AppType.MonoFigure,
            color = valueColor
        )
    }
}
