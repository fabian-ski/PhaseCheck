package com.phasecheck.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Matte graphite studio ramp with a single warm acoustic-amber accent.
 * Semantic green/red are reserved strictly for pass/fail measurement verdicts.
 */
object AppColors {
    val Deepest = Color(0xFF0F0F10)
    val Background = Color(0xFF141415)
    val Surface = Color(0xFF19191B)
    val SurfaceRaised = Color(0xFF232325)
    val Hairline = Color(0x14EDEDED)       // Primary text at ~8%
    val HairlineStrong = Color(0x24EDEDED) // Primary text at ~14%

    val TextPrimary = Color(0xFFEDEDED)
    val TextSecondary = Color(0xFFA1A1A6)
    val TextMuted = Color(0xFF85858B)

    val Accent = Color(0xFFE5A046)         // Studio signal amber
    val AccentSubtle = Color(0x1FE5A046)   // ~12% tint for subtle selection fill
    val Positive = Color(0xFF4CC38A)
    val PositiveSubtle = Color(0x1A4CC38A)
    val Negative = Color(0xFFE5484D)
    val NegativeSubtle = Color(0x1AE5484D)
}

object AppRadii {
    val Tag = 6.dp
    val Control = 8.dp
    val Card = 12.dp
    val Panel = 16.dp
}

object AppMotion {
    val EaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    const val FAST_MS = 150
    const val MEDIUM_MS = 220
    const val SLOW_MS = 320
}

object AppType {
    val MonoFigure = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontFeatureSettings = "tnum",
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
        color = AppColors.TextPrimary
    )
    val MonoMeta = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontFeatureSettings = "tnum",
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal,
        color = AppColors.TextMuted
    )
}

private val PhaseCheckDarkColors = darkColorScheme(
    primary = AppColors.TextPrimary,
    onPrimary = AppColors.Deepest,
    secondary = AppColors.Accent,
    onSecondary = AppColors.Deepest,
    tertiary = AppColors.Accent,
    background = AppColors.Background,
    onBackground = AppColors.TextPrimary,
    surface = AppColors.Surface,
    onSurface = AppColors.TextPrimary,
    surfaceVariant = AppColors.SurfaceRaised,
    onSurfaceVariant = AppColors.TextSecondary,
    error = AppColors.Negative,
    onError = AppColors.TextPrimary,
    outline = AppColors.HairlineStrong
)

private val PhaseCheckTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 28.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.4).sp,
        color = AppColors.TextPrimary
    ),
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Medium,
        color = AppColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
        color = AppColors.TextPrimary
    ),
    titleSmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp,
        color = AppColors.TextSecondary
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
        color = AppColors.TextPrimary
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.sp,
        color = AppColors.TextSecondary
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium
    ),
)

@Composable
fun PhaseCheckTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PhaseCheckDarkColors,
        typography = PhaseCheckTypography,
        content = content
    )
}
