package com.phasecheck.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object AppColors {
    val Background = Color(0xFF0B1020)
    val Surface = Color(0xFF131B30)
    val SurfaceElevated = Color(0xFF1B2642)
    val Border = Color(0xFF283556)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val AccentBlue = Color(0xFF38BDF8)
    val AccentGreen = Color(0xFF22C55E)
    val AccentAmber = Color(0xFFF59E0B)
    val AccentRed = Color(0xFFEF4444)
    val AccentPurple = Color(0xFFA78BFA)
}

private val PhaseCheckDarkColors = darkColorScheme(
    primary = AppColors.AccentBlue,
    onPrimary = Color(0xFF06131F),
    secondary = AppColors.AccentGreen,
    onSecondary = Color(0xFF042211),
    tertiary = AppColors.AccentAmber,
    background = AppColors.Background,
    onBackground = AppColors.TextPrimary,
    surface = AppColors.Surface,
    onSurface = AppColors.TextPrimary,
    surfaceVariant = AppColors.SurfaceElevated,
    onSurfaceVariant = AppColors.TextSecondary,
    error = AppColors.AccentRed,
    onError = Color.White,
    outline = AppColors.Border
)

private val PhaseCheckTypography = Typography(
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = AppColors.TextPrimary),
    titleSmall = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AppColors.TextSecondary, letterSpacing = 0.6.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = AppColors.TextPrimary),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, color = AppColors.TextSecondary),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
)

@Composable
fun PhaseCheckTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PhaseCheckDarkColors,
        typography = PhaseCheckTypography,
        content = content
    )
}
