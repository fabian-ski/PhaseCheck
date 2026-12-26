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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.runtime.ReadOnlyComposable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.phasecheck.app.R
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

@Composable
@ReadOnlyComposable
fun verdictColor(verdict: OverallVerdict): Color = when (verdict) {
    OverallVerdict.PASS -> AppColors.Positive
    OverallVerdict.POLARITY_SWAPPED, OverallVerdict.CHANNELS_SWAPPED, OverallVerdict.SPEAKER_MISSING -> AppColors.Negative
    OverallVerdict.LEVEL_IMBALANCE, OverallVerdict.INCONCLUSIVE -> AppColors.Caution
}

@Composable
@ReadOnlyComposable
fun polarityColor(verdict: PolarityVerdict): Color = when (verdict) {
    PolarityVerdict.IN_PHASE -> AppColors.Positive
    PolarityVerdict.OUT_OF_PHASE -> AppColors.Negative
    PolarityVerdict.INCONCLUSIVE -> AppColors.Caution
}

/**
 * Red (+) and charcoal (-) binding-post pair — PhaseCheck's signature mark.
 */
@Composable
fun BindingPostPair(modifier: Modifier = Modifier) {
    val isDark = AppColors.isDark
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(AppColors.TerminalRed)
        )
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(AppColors.NegativePostFill)
                .then(
                    if (isDark) Modifier.border(1.dp, AppColors.NegativePostStroke, CircleShape)
                    else Modifier
                )
        )
    }
}

/**
 * Real studio bookshelf speaker photo resting seamlessly on the active light or dark canvas.
 * No card border or box chrome around the photograph — only quiet hairline channel labels underneath.
 */
@Composable
fun SpeakerStageHero(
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
    val isDark = AppColors.isDark
    val imageRes = when {
        showCenter && isDark -> R.drawable.speakers_trio_dark
        showCenter -> R.drawable.speakers_trio
        isDark -> R.drawable.speakers_stereo_dark
        else -> R.drawable.speakers_stereo
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Seamless studio photograph with feathered edges into the theme canvas
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = imageRes),
                contentDescription = if (showCenter) "Left, center, and right speakers" else "Left and right stereo speakers",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (showCenter) 2.0f else 2.05f)
            )
            // Soft edge vignette matching Paper hides any 1-byte JPEG/WebP seam
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            0.0f to AppColors.Paper,
                            0.10f to Color.Transparent,
                            0.90f to Color.Transparent,
                            1.0f to AppColors.Paper
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        androidx.compose.ui.graphics.Brush.horizontalGradient(
                            0.0f to AppColors.Paper,
                            0.08f to Color.Transparent,
                            0.92f to Color.Transparent,
                            1.0f to AppColors.Paper
                        )
                    )
            )
        }

        // Quiet hairline channel indicators aligned directly under the speaker cabinets
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (showCenter) 20.dp else 72.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            ChannelIndicator(label = leftLabel, active = leftActive, modifier = Modifier.weight(1f))
            if (showCenter) {
                ChannelIndicator(label = centerLabel, active = centerActive, modifier = Modifier.weight(1f))
            }
            ChannelIndicator(label = rightLabel, active = rightActive, modifier = Modifier.weight(1f))
        }

        if (statusHint != null || isListening) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = statusHint ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isListening) AppColors.Ink else AppColors.InkMuted,
                    modifier = Modifier.weight(1f)
                )
                if (isListening) {
                    Spacer(Modifier.width(12.dp))
                    LiveListeningTag()
                }
            }
        }
    }
}

@Composable
private fun ChannelIndicator(label: String, active: Boolean, modifier: Modifier = Modifier) {
    val barColor by animateColorAsState(
        targetValue = if (active) AppColors.TerminalRed else AppColors.HairlineStrong,
        animationSpec = tween(AppMotion.FAST_MS, easing = AppMotion.EaseOut),
        label = "chBar"
    )
    Column(
        modifier = modifier.padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (active) 2.dp else 1.dp)
                .background(barColor)
        )
        Text(
            text = if (active) "$label +" else label,
            style = AppType.MonoMeta,
            color = if (active) AppColors.TerminalRed else AppColors.InkMuted
        )
    }
}

@Composable
private fun LiveListeningTag() {
    val transition = rememberInfiniteTransition(label = "micPulse")
    val alpha by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = AppMotion.EaseOut),
            repeatMode = RepeatMode.Reverse
        ),
        label = "micAlpha"
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(AppColors.TerminalRed.copy(alpha = alpha))
        )
        Spacer(Modifier.width(6.dp))
        Text("Listening", style = AppType.MonoMeta, color = AppColors.TerminalRed)
    }
}

/**
 * Compact schematic showing red (+) and charcoal (-) wires between receiver and speaker.
 * Clearly shows straight wiring vs. flipped (reversed) wiring when polarity fails.
 */
@Composable
fun BindingPostDiagram(
    flipped: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppRadii.Control))
            .background(AppColors.Paper)
            .border(1.dp, AppColors.Hairline, RoundedCornerShape(AppRadii.Control))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Receiver", style = AppType.MonoMeta, color = AppColors.InkMuted)
            Text(
                text = if (flipped) "Crossed (swap one end)" else "Matched (+ to +, − to −)",
                style = AppType.MonoMeta,
                color = if (flipped) AppColors.TerminalRed else AppColors.Positive
            )
            Text("Speaker", style = AppType.MonoMeta, color = AppColors.InkMuted)
        }
        val redColor = AppColors.TerminalRed
        val wireColor = AppColors.NegativeWire
        val negPostFill = AppColors.NegativePostFill
        val negPostStroke = AppColors.NegativePostStroke
        val isDark = AppColors.isDark

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
        ) {
            val leftX = 24f
            val rightX = size.width - 24f
            val topY = 12f
            val botY = size.height - 12f
            val stroke = Stroke(width = 4f, cap = StrokeCap.Round)
            val ringStroke = Stroke(width = 2f)

            // Red (+) wire
            val redPath = Path().apply {
                moveTo(leftX, topY)
                if (flipped) {
                    cubicTo(size.width * 0.4f, topY, size.width * 0.6f, botY, rightX, botY)
                } else {
                    lineTo(rightX, topY)
                }
            }
            // Negative (-) wire
            val blkPath = Path().apply {
                moveTo(leftX, botY)
                if (flipped) {
                    cubicTo(size.width * 0.4f, botY, size.width * 0.6f, topY, rightX, topY)
                } else {
                    lineTo(rightX, botY)
                }
            }

            drawPath(blkPath, color = wireColor, style = stroke)
            drawPath(redPath, color = redColor, style = stroke)

            fun drawNegPost(center: Offset) {
                drawCircle(negPostFill, radius = 8f, center = center)
                if (isDark) drawCircle(negPostStroke, radius = 8f, center = center, style = ringStroke)
            }

            // Left (Receiver) binding posts: + top (red), - bottom (charcoal)
            drawCircle(redColor, radius = 8f, center = Offset(leftX, topY))
            drawNegPost(Offset(leftX, botY))
            // Right (Speaker) binding posts
            if (flipped) {
                drawNegPost(Offset(rightX, topY))
                drawCircle(redColor, radius = 8f, center = Offset(rightX, botY))
            } else {
                drawCircle(redColor, radius = 8f, center = Offset(rightX, topY))
                drawNegPost(Offset(rightX, botY))
            }
        }
    }
}

/**
 * Calm ink-on-paper sound level strip (visible only while measuring).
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
        levelNorm < 0.08f -> "Quiet — turn volume up slightly"
        levelNorm > 0.90f -> "Very loud — lower volume slightly"
        else -> "Hearing speakers clearly"
    }
    val fillColor = when {
        !isActive -> AppColors.HairlineStrong
        levelNorm > 0.90f -> AppColors.TerminalRed
        levelNorm < 0.08f -> AppColors.Caution
        else -> AppColors.Positive
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(hintText, style = MaterialTheme.typography.bodySmall, color = AppColors.InkSecondary)
            Text(
                text = if (isActive) String.format("%.0f dBFS", metrics.rmsDb) else "—",
                style = AppType.MonoMeta
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(AppColors.PaperRecessed)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(if (isActive) levelNorm.coerceAtLeast(0.02f) else 0f)
                    .height(3.dp)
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
        CheckState.BAD -> AppColors.TerminalRed
        CheckState.UNKNOWN -> AppColors.Caution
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
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(10.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = AppColors.Ink)
        }
        Text(statusText, style = AppType.MonoMeta, color = color)
    }
}

/**
 * Editorial verdict card printed like a hi-fi test certificate.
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
            .clip(RoundedCornerShape(AppRadii.Card))
            .background(AppColors.PaperElevated)
            .border(1.dp, AppColors.HairlineStrong, RoundedCornerShape(AppRadii.Card))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.padding(top = 4.dp).size(22.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.headlineSmall, color = AppColors.Ink)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = AppColors.InkSecondary)
            }
        }

        // Visual wiring diagram right inside flipped/pass polarity verdicts!
        if (verdict == OverallVerdict.POLARITY_SWAPPED) {
            BindingPostDiagram(flipped = true)
        } else if (verdict == OverallVerdict.PASS) {
            BindingPostDiagram(flipped = false)
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = AppColors.Hairline, thickness = 1.dp)
            checkRows.forEach { (label, status, st) ->
                FriendlyCheckRow(label, status, st)
                HorizontalDivider(color = AppColors.Hairline, thickness = 1.dp)
            }
        }

        if (stepsToFix.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (verdict == OverallVerdict.PASS) "Notes" else "How to fix it",
                    style = MaterialTheme.typography.titleSmall,
                    color = AppColors.InkMuted
                )
                stepsToFix.forEachIndexed { i, step ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (verdict == OverallVerdict.PASS) "·" else "0${i + 1}",
                            style = AppType.MonoMeta,
                            color = AppColors.InkMuted
                        )
                        Text(step, style = MaterialTheme.typography.bodySmall, color = AppColors.InkSecondary)
                    }
                }
            }
        }
    }
}

@Composable
fun AdvancedDetailsToggle(
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AppColors.Hairline, RoundedCornerShape(AppRadii.Card))
            .clip(RoundedCornerShape(AppRadii.Card))
            .background(AppColors.PaperElevated)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggle() }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (expanded) "Hide technical details" else "Technical details",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Decibels, phase bands, pulse waveform, mic path",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.InkMuted
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = AppColors.InkSecondary,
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
                Spacer(Modifier.height(2.dp))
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
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MetricColumn("Left", if (report.leftPresent) String.format("%.1f dB", report.leftPresenceDb) else "—", Modifier.weight(1f))
        MetricColumn("Right", if (report.rightPresent) String.format("%.1f dB", report.rightPresenceDb) else "—", Modifier.weight(1f))
        MetricColumn("Balance", String.format("%+.1f dB", report.balanceDb), Modifier.weight(1f))
    }
    HorizontalDivider(color = AppColors.Hairline, thickness = 1.dp)
    PhaseBandTable(bands = report.phaseBands, combinedDeltaDb = report.combinedPhaseDeltaDb)
    report.pulsePolarity?.let { PulseOverlayCard(result = it) }
    Text(
        text = "Noise floor ${String.format("%.1f dBFS", report.noiseFloorDb)} · Mic ${if (report.usedUnprocessedMic) "unprocessed" else "mic / voice_recognition"}",
        style = AppType.MonoMeta
    )
    SecondaryActionButton("Share diagnostic report") { onShareSummary(buildFullSummaryText(report)) }
}

@Composable
fun AdvancedCloseMicDetails(
    report: CloseMicReport,
    onShareSummary: (String) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MetricColumn("Isolation L", String.format("%+.1f dB", report.separationLeftDb), Modifier.weight(1f))
        MetricColumn("Isolation R", String.format("%+.1f dB", report.separationRightDb), Modifier.weight(1f))
    }
    Text(
        text = String.format(
            "Left spot   L %.1f · R %.1f dB\nRight spot  L %.1f · R %.1f dB",
            report.leftAtLeftDb, report.rightAtLeftDb, report.leftAtRightDb, report.rightAtRightDb
        ),
        style = AppType.MonoMeta
    )
    PulseOverlayCard(result = report.pulsePolarity)
    report.centerResult?.let { c ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(AppRadii.Control))
                .background(AppColors.Paper)
                .border(1.dp, AppColors.Hairline, RoundedCornerShape(AppRadii.Control))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Center woofer (80–800 Hz)", style = MaterialTheme.typography.titleMedium)
                Text("${c.detectedPulses}/${c.expectedPulses}", style = AppType.MonoMeta, color = polarityColor(c.verdict))
            }
            Text(
                String.format("%.1f dB · snr %.1f dB · vs L %+.2f · vs R %+.2f", c.peakRmsDb, c.snrDb, c.corrVsLeft, c.corrVsRight),
                style = AppType.MonoMeta
            )
            if (c.markerInfo.isNotEmpty()) Text("Step 3  ${c.markerInfo}", style = AppType.MonoMeta)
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
    SecondaryActionButton("Share diagnostic report") { onShareSummary(buildCloseMicSummaryText(report)) }
}

@Composable
private fun MetricColumn(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = AppColors.InkMuted)
        Text(value, style = AppType.MonoFigure)
    }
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
            containerColor = AppColors.Paper,
            contentColor = AppColors.Ink
        )
    ) {
        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp), tint = AppColors.InkSecondary)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * Paper strip-chart oscilloscope: binding-post red (Left) vs charcoal ink (Right).
 */
@Composable
fun PulseOverlayCard(result: PulsePolarityResult) {
    val verdictCol = polarityColor(result.verdict)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Pulse overlay", style = MaterialTheme.typography.titleMedium)
            Text(String.format("r %+.2f", result.correlation), style = AppType.MonoMeta, color = verdictCol)
        }
        val hairline = AppColors.Hairline
        val hairlineStrong = AppColors.HairlineStrong
        val rightWaveColor = AppColors.NegativeWire.copy(alpha = 0.8f)
        val leftWaveColor = AppColors.TerminalRed

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .clip(RoundedCornerShape(AppRadii.Control))
                .background(AppColors.Paper)
                .border(1.dp, hairline, RoundedCornerShape(AppRadii.Control))
        ) {
            val midY = size.height / 2f
            val dash = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
            drawLine(hairline, Offset(0f, size.height * 0.25f), Offset(size.width, size.height * 0.25f), 1f, pathEffect = dash)
            drawLine(hairline, Offset(0f, size.height * 0.75f), Offset(size.width, size.height * 0.75f), 1f, pathEffect = dash)
            drawLine(hairlineStrong, Offset(0f, midY), Offset(size.width, midY), 1f)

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
                drawPath(path, color = color, style = Stroke(strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }

            drawWave(result.rightPulse.averageWaveform, rightWaveColor, 2.5f)
            drawWave(result.leftPulse.averageWaveform, leftWaveColor, 3f)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LegendDot(AppColors.TerminalRed, "Left (${result.leftPulse.detectedCount}/${result.leftPulse.expectedCount})")
                LegendDot(AppColors.NegativeWire, "Right (${result.rightPulse.detectedCount}/${result.rightPulse.expectedCount})")
            }
            Text("Aligned = match", style = AppType.MonoMeta)
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(label, style = AppType.MonoMeta, color = AppColors.InkSecondary)
    }
}

@Composable
fun PhaseBandTable(bands: List<PhaseBandResult>, combinedDeltaDb: Float) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Bass phase sum", style = MaterialTheme.typography.titleMedium)
            val color = when {
                combinedDeltaDb >= 2.0f -> AppColors.Positive
                combinedDeltaDb <= -2.0f -> AppColors.TerminalRed
                else -> AppColors.Caution
            }
            Text(String.format("%+.1f dB", combinedDeltaDb), style = AppType.MonoMeta, color = color)
        }
        bands.forEachIndexed { idx, b ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(b.name, style = MaterialTheme.typography.bodyMedium)
                    Text(String.format("in %.1f · out %.1f dB", b.inPhaseDb, b.outPhaseDb), style = AppType.MonoMeta)
                }
                Text(String.format("%+.1f dB", b.deltaDb), style = AppType.MonoMeta, color = polarityColor(b.verdict))
            }
            if (idx < bands.lastIndex) HorizontalDivider(color = AppColors.Hairline, thickness = 1.dp)
        }
    }
}
