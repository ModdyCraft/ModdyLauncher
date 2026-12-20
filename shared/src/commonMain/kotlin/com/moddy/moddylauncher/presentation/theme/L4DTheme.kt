package com.moddy.moddylauncher.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object L4DColors {
    // Cinematic dark night / fog backdrop
    val Background = Color(0xFF090C0A)
    val BackgroundMist = Color(0xFF131915)
    val BackgroundGlow = Color(0xFF221A12)

    // Smoked translucent surfaces (Source Engine / L4D overlay style)
    val PanelBg = Color(0xFF101411)
    val SurfaceElevated = Color(0xFF171D19)
    val SurfaceHover = Color(0xFF212823)
    val InputBg = Color(0xFF0C100D)

    // Borders & dividers
    val Border = Color(0xFF2A322C)
    val BorderStrong = Color(0xFF424E45)

    // Typography hierarchy
    val TextPrimary = Color(0xFFF0F3EC)
    val TextMenuIdle = Color(0xFFA3ACA0)
    val TextSecondary = Color(0xFF838C80)
    val TextDim = Color(0xFF5B6359)

    // Signature accents (Moddy Orange x L4D Gritty Amber / Crimson / Olive)
    val Accent = Color(0xFFE67A1A)
    val AccentBright = Color(0xFFFF9636)
    val AccentMuted = Color(0xFF8A470E)

    val StatusReady = Color(0xFF7CA35F)
    val Danger = Color(0xFFC43D3D)
    val DangerBright = Color(0xFFE05252)
    val Info = Color(0xFF7FA3B8)
}

private val L4DColorScheme = darkColorScheme(
    primary = L4DColors.Accent,
    onPrimary = Color(0xFF0B0D0B),
    primaryContainer = L4DColors.AccentMuted,
    onPrimaryContainer = L4DColors.TextPrimary,
    secondary = L4DColors.StatusReady,
    onSecondary = Color(0xFF0B0D0B),
    background = L4DColors.Background,
    onBackground = L4DColors.TextPrimary,
    surface = L4DColors.PanelBg,
    onSurface = L4DColors.TextPrimary,
    surfaceVariant = L4DColors.SurfaceElevated,
    onSurfaceVariant = L4DColors.TextSecondary,
    outline = L4DColors.Border,
    error = L4DColors.Danger,
    onError = L4DColors.TextPrimary,
)

private val L4DTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 34.sp,
        letterSpacing = 3.sp,
        color = L4DColors.TextPrimary,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 22.sp,
        letterSpacing = 2.sp,
        color = L4DColors.TextPrimary,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        letterSpacing = 1.6.sp,
        color = L4DColors.TextPrimary,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        letterSpacing = 0.8.sp,
        color = L4DColors.TextPrimary,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = L4DColors.TextPrimary,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = L4DColors.TextSecondary,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        letterSpacing = 1.4.sp,
        color = L4DColors.TextPrimary,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.8.sp,
        color = L4DColors.TextSecondary,
    ),
)

private val L4DShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(3.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(4.dp),
)

@Composable
fun ModdyL4DTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = L4DColorScheme,
        typography = L4DTypography,
        shapes = L4DShapes,
        content = content,
    )
}
