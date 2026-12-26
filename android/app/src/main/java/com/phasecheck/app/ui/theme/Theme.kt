package com.phasecheck.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Palette tokens for PhaseCheck's warm hi-fi aesthetic in both Light (paper manual)
 * and Dark (matte walnut-charcoal listening room) modes.
 * Paper / Dark canvas hexes match the seamless studio backdrops of the speaker drawables.
 */
@Immutable
data class PhaseCheckPalette(
    val isDark: Boolean,
    val paper: Color,
    val paperElevated: Color,
    val paperRecessed: Color,
    val hairline: Color,
    val hairlineStrong: Color,
    val ink: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val terminalRed: Color,
    val terminalRedSoft: Color,
    val positive: Color,
    val positiveSoft: Color,
    val caution: Color,
    val cautionSoft: Color,
    val negativePostFill: Color,
    val negativePostStroke: Color,
    val negativeWire: Color
)

private val LightPalette = PhaseCheckPalette(
    isDark = false,
    paper = Color(0xFFF5F2ED),          // Seamless with speakers_stereo / speakers_trio
    paperElevated = Color(0xFFFCFBF8),  // Crisp lifted card surface
    paperRecessed = Color(0xFFEBE6DC),  // Tonal control / active row surface
    hairline = Color(0x1A1C1A17),       // Charcoal at 10%
    hairlineStrong = Color(0x2E1C1A17), // Charcoal at 18%
    ink = Color(0xFF1C1A17),            // Primary text, negative (-) terminal, primary CTA
    inkSecondary = Color(0xFF554F47),
    inkMuted = Color(0xFF6F685E),       // >4.5:1 on Paper
    terminalRed = Color(0xFFB83227),    // Positive (+) binding-post accent
    terminalRedSoft = Color(0x14B83227),
    positive = Color(0xFF1D6F42),       // Print green for pass verdicts
    positiveSoft = Color(0x141D6F42),
    caution = Color(0xFF965E14),        // Deep brass/ochre for inconclusive states
    cautionSoft = Color(0x14965E14),
    negativePostFill = Color(0xFF1C1A17),
    negativePostStroke = Color.Transparent,
    negativeWire = Color(0xFF1C1A17)
)

private val DarkPalette = PhaseCheckPalette(
    isDark = true,
    paper = Color(0xFF1E1C19),          // Seamless with off-white speakers_stereo_dark / speakers_trio_dark
    paperElevated = Color(0xFF272521),  // Warm matte raised card surface
    paperRecessed = Color(0xFF312E29),  // Tonal control / active row surface
    hairline = Color(0x17F0EBE2),       // Warm ink at 9%
    hairlineStrong = Color(0x2BF0EBE2), // Warm ink at 17%
    ink = Color(0xFFF0EBE2),            // Primary text, primary CTA fill
    inkSecondary = Color(0xFFB8B1A5),
    inkMuted = Color(0xFF948D81),       // >4.5:1 on PaperElevated
    terminalRed = Color(0xFFEC6E61),    // Positive (+) binding-post accent (>4.7:1 on dark)
    terminalRedSoft = Color(0x22EC6E61),
    positive = Color(0xFF4FC38C),
    positiveSoft = Color(0x224FC38C),
    caution = Color(0xFFE5A954),
    cautionSoft = Color(0x22E5A954),
    negativePostFill = Color(0xFF2E2B26),
    negativePostStroke = Color(0xFFB8B1A5),
    negativeWire = Color(0xFF9E978B)
)

val LocalPhaseCheckPalette = staticCompositionLocalOf { LightPalette }

object AppColors {
    val isDark: Boolean
        @Composable @ReadOnlyComposable get() = LocalPhaseCheckPalette.current.isDark
    val Paper: Color
        @Composable @ReadOnlyComposable get() = LocalPhaseCheckPalette.current.paper
    val PaperElevated: Color
        @Composable @ReadOnlyComposable get() = LocalPhaseCheckPalette.current.paperElevated
    val PaperRecessed: Color
        @Composable @ReadOnlyComposable get() = LocalPhaseCheckPalette.current.paperRecessed
    val Hairline: Color
        @Composable @ReadOnlyComposable get() = LocalPhaseCheckPalette.current.hairline
    val HairlineStrong: Color
        @Composable @ReadOnlyComposable get() = LocalPhaseCheckPalette.current.hairlineStrong
    val Ink: Color
        @Composable @ReadOnlyComposable get() = LocalPhaseCheckPalette.current.ink
    val InkSecondary: Color
        @Composable @ReadOnlyComposable get() = LocalPhaseCheckPalette.current.inkSecondary
    val InkMuted: Color
        @Composable @ReadOnlyComposable get() = LocalPhaseCheckPalette.current.inkMuted
    val TerminalRed: Color
        @Composable @ReadOnlyComposable get() = LocalPhaseCheckPalette.current.terminalRed
    val TerminalRedSoft: Color
        @Composable @ReadOnlyComposable get() = LocalPhaseCheckPalette.current.terminalRedSoft
    val Positive: Color
        @Composable @ReadOnlyComposable get() = LocalPhaseCheckPalette.current.positive
    val PositiveSoft: Color
        @Composable @ReadOnlyComposable get() = LocalPhaseCheckPalette.current.positiveSoft
    val Negative: Color
        @Composable @ReadOnlyComposable get() = LocalPhaseCheckPalette.current.terminalRed
    val Caution: Color
        @Composable @ReadOnlyComposable get() = LocalPhaseCheckPalette.current.caution
    val CautionSoft: Color
        @Composable @ReadOnlyComposable get() = LocalPhaseCheckPalette.current.cautionSoft
    val NegativePostFill: Color
        @Composable @ReadOnlyComposable get() = LocalPhaseCheckPalette.current.negativePostFill
    val NegativePostStroke: Color
        @Composable @ReadOnlyComposable get() = LocalPhaseCheckPalette.current.negativePostStroke
    val NegativeWire: Color
        @Composable @ReadOnlyComposable get() = LocalPhaseCheckPalette.current.negativeWire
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
    val MonoFigure: TextStyle
        @Composable @ReadOnlyComposable get() = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontFeatureSettings = "tnum",
            fontSize = 15.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Medium,
            color = AppColors.Ink
        )
    val MonoMeta: TextStyle
        @Composable @ReadOnlyComposable get() = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontFeatureSettings = "tnum",
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Normal,
            color = AppColors.InkMuted
        )
}

private fun buildColorScheme(palette: PhaseCheckPalette) = if (palette.isDark) {
    darkColorScheme(
        primary = palette.ink,
        onPrimary = palette.paper,
        secondary = palette.terminalRed,
        onSecondary = palette.paper,
        tertiary = palette.caution,
        background = palette.paper,
        onBackground = palette.ink,
        surface = palette.paperElevated,
        onSurface = palette.ink,
        surfaceVariant = palette.paperRecessed,
        onSurfaceVariant = palette.inkSecondary,
        error = palette.terminalRed,
        onError = palette.paper,
        outline = palette.hairlineStrong
    )
} else {
    lightColorScheme(
        primary = palette.ink,
        onPrimary = palette.paper,
        secondary = palette.terminalRed,
        onSecondary = palette.paperElevated,
        tertiary = palette.caution,
        background = palette.paper,
        onBackground = palette.ink,
        surface = palette.paperElevated,
        onSurface = palette.ink,
        surfaceVariant = palette.paperRecessed,
        onSurfaceVariant = palette.inkSecondary,
        error = palette.terminalRed,
        onError = palette.paperElevated,
        outline = palette.hairlineStrong
    )
}

private fun buildTypography(palette: PhaseCheckPalette) = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = (-0.5).sp,
        color = palette.ink
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Normal,
        color = palette.ink
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
        color = palette.ink
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        color = palette.inkMuted
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
        color = palette.ink
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
        color = palette.inkSecondary
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium
    ),
)

@Composable
fun PhaseCheckTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkPalette else LightPalette
    CompositionLocalProvider(LocalPhaseCheckPalette provides palette) {
        MaterialTheme(
            colorScheme = buildColorScheme(palette),
            typography = buildTypography(palette),
            content = content
        )
    }
}
