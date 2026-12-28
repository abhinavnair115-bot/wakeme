package com.wakeme.alarm.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object WakeColors {
    val Bg = Color(0xFF0B1020)
    val Surface = Color(0xFF141B30)
    val SurfaceAlt = Color(0xFF1E2742)
    val Border = Color(0xFF2E3B5E)
    val Text = Color(0xFFF1F5F9)
    val Muted = Color(0xFF94A3B8)
    val Sunrise = Color(0xFFFF9F1C)
    val SunriseDark = Color(0xFF2A1700)
    val Mint = Color(0xFF2EC4B6)
    val MintDark = Color(0xFF042622)
    val Coral = Color(0xFFFF5A5F)
    val Gold = Color(0xFFFFD166)
    val Sky = Color(0xFF38BDF8)
}

private val WakeDarkScheme = darkColorScheme(
    primary = WakeColors.Sunrise,
    onPrimary = WakeColors.SunriseDark,
    secondary = WakeColors.Mint,
    onSecondary = WakeColors.MintDark,
    background = WakeColors.Bg,
    onBackground = WakeColors.Text,
    surface = WakeColors.Surface,
    onSurface = WakeColors.Text,
    surfaceVariant = WakeColors.SurfaceAlt,
    onSurfaceVariant = WakeColors.Muted,
    outline = WakeColors.Border,
    error = WakeColors.Coral
)

private val WakeTypography = Typography(
    displayMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 44.sp,
        letterSpacing = (-1.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 26.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp
    )
)

@Composable
fun WakeMeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = WakeDarkScheme,
        typography = WakeTypography,
        content = content
    )
}
