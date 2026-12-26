package com.phasecheck.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Warm hi-fi owner's manual palette.
 * Paper (#F5F2ED) matches the exact seamless studio backdrop of speakers_stereo / speakers_trio.
 * Binding-post red (#B83227, +) and charcoal (#1C1A17, -) come straight from real speaker terminals.
 */
object AppColors {
    val Paper = Color(0xFFF5F2ED)          // Primary canvas (seamless with studio photos)
    val PaperElevated = Color(0xFFFCFBF8)  // Crisp lifted card surface
    val PaperRecessed = Color(0xFFEBE6DC)  // Tonal control / active row surface
    val Hairline = Color(0x1A1C1A17)       // Charcoal at 10%
    val HairlineStrong = Color(0x2E1C1A17) // Charcoal at 18%

    val Ink = Color(0xFF1C1A17)            // Primary text, negative (-) terminal, primary CTA
    val InkSecondary = Color(0xFF554F47)
    val InkMuted = Color(0xFF6F685E)       // >4.5:1 on Paper

    val TerminalRed = Color(0xFFB83227)    // Positive (+) binding-post accent
    val TerminalRedSoft = Color(0x14B83227)
    val Positive = Color(0xFF1D6F42)       // Print green for pass verdicts
    val PositiveSoft = Color(0x141D6F42)
    val Negative = TerminalRed
    val Caution = Color(0xFF965E14)        // Deep brass/ochre for inconclusive states
    val CautionSoft = Color(0x14965E14)
}

object AppRadii {
    val Control = 8.dp
    val Card = 12.dp
}

object AppMotion {
    val EaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    const val FAST_MS = 150
    const val MEDIUM_MS = 220
}

object AppType {
    val MonoFigure = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontFeatureSettings = "tnum",
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
        color = AppColors.Ink
    )
    val MonoMeta = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontFeatureSettings = "tnum",
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal,
        color = AppColors.InkMuted
    )
}

private val PhaseCheckPaperColors = lightColorScheme(
    primary = AppColors.Ink,
    onPrimary = AppColors.Paper,
    secondary = AppColors.TerminalRed,
    onSecondary = AppColors.PaperElevated,
    tertiary = AppColors.Caution,
    background = AppColors.Paper,
    onBackground = AppColors.Ink,
    surface = AppColors.PaperElevated,
    onSurface = AppColors.Ink,
    surfaceVariant = AppColors.PaperRecessed,
    onSurfaceVariant = AppColors.InkSecondary,
    error = AppColors.Negative,
    onError = AppColors.PaperElevated,
    outline = AppColors.HairlineStrong
)

private val PhaseCheckTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = (-0.5).sp,
        color = AppColors.Ink
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Normal,
        color = AppColors.Ink
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
        color = AppColors.Ink
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        color = AppColors.InkMuted
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
        color = AppColors.Ink
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
        color = AppColors.InkSecondary
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium
    ),
)

@Composable
fun PhaseCheckTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PhaseCheckPaperColors,
        typography = PhaseCheckTypography,
        content = content
    )
}
