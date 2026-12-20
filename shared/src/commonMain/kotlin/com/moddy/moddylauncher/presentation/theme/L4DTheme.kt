package com.moddy.moddylauncher.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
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
import com.moddy.moddylauncher.domain.model.AppTheme

@Immutable
data class L4DPalette(
    val background: Color,
    val backgroundTop: Color,
    val backgroundMid: Color,
    val backgroundBottom: Color,
    val mistPrimary: Color,
    val mistSecondary: Color,
    val panelBg: Color,
    val surfaceElevated: Color,
    val surfaceHover: Color,
    val inputBg: Color,
    val border: Color,
    val borderStrong: Color,
    val textPrimary: Color,
    val textMenuIdle: Color,
    val textSecondary: Color,
    val textDim: Color,
    val accent: Color,
    val accentBright: Color,
    val accentMuted: Color,
    val statusReady: Color,
    val danger: Color,
    val dangerBright: Color,
    val info: Color,
)

private val ClassicPalette = L4DPalette(
    background = Color(0xFF090C0A),
    backgroundTop = Color(0xFF0A0D0B),
    backgroundMid = Color(0xFF101612),
    backgroundBottom = Color(0xFF080A09),
    mistPrimary = Color(0xFF223025),
    mistSecondary = Color(0xFF3A210D),
    panelBg = Color(0xFF101411),
    surfaceElevated = Color(0xFF171D19),
    surfaceHover = Color(0xFF212823),
    inputBg = Color(0xFF0C100D),
    border = Color(0xFF2A322C),
    borderStrong = Color(0xFF424E45),
    textPrimary = Color(0xFFF0F3EC),
    textMenuIdle = Color(0xFFA3ACA0),
    textSecondary = Color(0xFF838C80),
    textDim = Color(0xFF5B6359),
    accent = Color(0xFFE67A1A),
    accentBright = Color(0xFFFF9636),
    accentMuted = Color(0xFF8A470E),
    statusReady = Color(0xFF7CA35F),
    danger = Color(0xFFC43D3D),
    dangerBright = Color(0xFFE05252),
    info = Color(0xFF7FA3B8),
)

private val BloodHarvestPalette = ClassicPalette.copy(
    background = Color(0xFF0C0909),
    backgroundTop = Color(0xFF0E0A0A),
    backgroundMid = Color(0xFF181010),
    backgroundBottom = Color(0xFF090707),
    mistPrimary = Color(0xFF331818),
    mistSecondary = Color(0xFF421612),
    panelBg = Color(0xFF141010),
    surfaceElevated = Color(0xFF1E1717),
    surfaceHover = Color(0xFF292020),
    inputBg = Color(0xFF0F0B0B),
    border = Color(0xFF352828),
    borderStrong = Color(0xFF523C3C),
    accent = Color(0xFFD63F36),
    accentBright = Color(0xFFF25C52),
    accentMuted = Color(0xFF7E221D),
)

private val DarkCarnivalPalette = ClassicPalette.copy(
    background = Color(0xFF080C09),
    backgroundTop = Color(0xFF090E0A),
    backgroundMid = Color(0xFF0F1B12),
    backgroundBottom = Color(0xFF070A08),
    mistPrimary = Color(0xFF1D3A22),
    mistSecondary = Color(0xFF1B3520),
    panelBg = Color(0xFF0F1510),
    surfaceElevated = Color(0xFF162018),
    surfaceHover = Color(0xFF1E2C21),
    inputBg = Color(0xFF0B100C),
    border = Color(0xFF263829),
    borderStrong = Color(0xFF3B5740),
    accent = Color(0xFF6CC44A),
    accentBright = Color(0xFF8BE067),
    accentMuted = Color(0xFF3A6E27),
)

private val DeadCenterPalette = ClassicPalette.copy(
    background = Color(0xFF080B0F),
    backgroundTop = Color(0xFF090D12),
    backgroundMid = Color(0xFF101822),
    backgroundBottom = Color(0xFF070A0E),
    mistPrimary = Color(0xFF1B2B3D),
    mistSecondary = Color(0xFF18293A),
    panelBg = Color(0xFF0E1319),
    surfaceElevated = Color(0xFF151D26),
    surfaceHover = Color(0xFF1D2834),
    inputBg = Color(0xFF0A0E13),
    border = Color(0xFF263342),
    borderStrong = Color(0xFF3A4E66),
    accent = Color(0xFF4AA3E0),
    accentBright = Color(0xFF6EC0F7),
    accentMuted = Color(0xFF245B82),
)

private val ModrinthNocturnePalette = ClassicPalette.copy(
    background = Color(0xFF0A0D0C),
    backgroundTop = Color(0xFF0C110F),
    backgroundMid = Color(0xFF111916),
    backgroundBottom = Color(0xFF080A09),
    mistPrimary = Color(0xFF133624),
    mistSecondary = Color(0xFF112922),
    panelBg = Color(0xFF111615),
    surfaceElevated = Color(0xFF18201E),
    surfaceHover = Color(0xFF202B28),
    inputBg = Color(0xFF0C100F),
    border = Color(0xFF26332F),
    borderStrong = Color(0xFF394D46),
    accent = Color(0xFF1BD96A),
    accentBright = Color(0xFF47F08B),
    accentMuted = Color(0xFF127A3E),
    statusReady = Color(0xFF1BD96A),
)

fun paletteFor(theme: AppTheme): L4DPalette = when (theme) {
    AppTheme.L4D_CLASSIC -> ClassicPalette
    AppTheme.MODRINTH_NOCTURNE -> ModrinthNocturnePalette
    AppTheme.BLOOD_HARVEST -> BloodHarvestPalette
    AppTheme.DARK_CARNIVAL -> DarkCarnivalPalette
    AppTheme.DEAD_CENTER -> DeadCenterPalette
}

val LocalL4DPalette = staticCompositionLocalOf { ClassicPalette }
val LocalL4DVisualStyle = staticCompositionLocalOf { com.moddy.moddylauncher.domain.model.LauncherVisualStyle() }

object L4DTheme {
    val colors: L4DPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalL4DPalette.current

    val style: com.moddy.moddylauncher.domain.model.LauncherVisualStyle
        @Composable
        @ReadOnlyComposable
        get() = LocalL4DVisualStyle.current
}

/**
 * Convenience accessor mirroring the active theme palette inside Composables.
 */
object L4DColors {
    val Background: Color @Composable @ReadOnlyComposable get() = L4DTheme.colors.background
    val PanelBg: Color @Composable @ReadOnlyComposable get() = L4DTheme.colors.panelBg
    val SurfaceElevated: Color @Composable @ReadOnlyComposable get() = L4DTheme.colors.surfaceElevated
    val SurfaceHover: Color @Composable @ReadOnlyComposable get() = L4DTheme.colors.surfaceHover
    val InputBg: Color @Composable @ReadOnlyComposable get() = L4DTheme.colors.inputBg
    val Border: Color @Composable @ReadOnlyComposable get() = L4DTheme.colors.border
    val BorderStrong: Color @Composable @ReadOnlyComposable get() = L4DTheme.colors.borderStrong
    val TextPrimary: Color @Composable @ReadOnlyComposable get() = L4DTheme.colors.textPrimary
    val TextMenuIdle: Color @Composable @ReadOnlyComposable get() = L4DTheme.colors.textMenuIdle
    val TextSecondary: Color @Composable @ReadOnlyComposable get() = L4DTheme.colors.textSecondary
    val TextDim: Color @Composable @ReadOnlyComposable get() = L4DTheme.colors.textDim
    val Accent: Color @Composable @ReadOnlyComposable get() = L4DTheme.colors.accent
    val AccentBright: Color @Composable @ReadOnlyComposable get() = L4DTheme.colors.accentBright
    val AccentMuted: Color @Composable @ReadOnlyComposable get() = L4DTheme.colors.accentMuted
    val StatusReady: Color @Composable @ReadOnlyComposable get() = L4DTheme.colors.statusReady
    val Danger: Color @Composable @ReadOnlyComposable get() = L4DTheme.colors.danger
    val DangerBright: Color @Composable @ReadOnlyComposable get() = L4DTheme.colors.dangerBright
    val Info: Color @Composable @ReadOnlyComposable get() = L4DTheme.colors.info
}

private fun typographyFor(p: L4DPalette) = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 34.sp,
        letterSpacing = 3.sp,
        color = p.textPrimary,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 22.sp,
        letterSpacing = 2.sp,
        color = p.textPrimary,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        letterSpacing = 1.6.sp,
        color = p.textPrimary,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        letterSpacing = 0.8.sp,
        color = p.textPrimary,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = p.textPrimary,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = p.textSecondary,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        letterSpacing = 1.4.sp,
        color = p.textPrimary,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.8.sp,
        color = p.textSecondary,
    ),
)

private fun shapesFor(style: com.moddy.moddylauncher.domain.model.LauncherVisualStyle) = Shapes(
    extraSmall = RoundedCornerShape(style.badgeCornerRadiusDp.dp),
    small = RoundedCornerShape(style.buttonCornerRadiusDp.dp),
    medium = RoundedCornerShape(style.panelCornerRadiusDp.dp),
    large = RoundedCornerShape(style.panelCornerRadiusDp.dp),
)

@Composable
fun ModdyL4DTheme(
    appTheme: AppTheme = AppTheme.L4D_CLASSIC,
    paletteOverride: L4DPalette? = null,
    visualStyle: com.moddy.moddylauncher.domain.model.LauncherVisualStyle = com.moddy.moddylauncher.domain.model.LauncherVisualStyle(),
    strings: com.moddy.moddylauncher.domain.repository.TranslationCatalog? = null,
    content: @Composable () -> Unit,
) {
    val palette = paletteOverride ?: paletteFor(appTheme)
    val safeStyle = visualStyle.normalized()
    val colorScheme = darkColorScheme(
        primary = palette.accent,
        onPrimary = Color(0xFF0B0D0B),
        primaryContainer = palette.accentMuted,
        onPrimaryContainer = palette.textPrimary,
        secondary = palette.statusReady,
        onSecondary = Color(0xFF0B0D0B),
        background = palette.background,
        onBackground = palette.textPrimary,
        surface = palette.panelBg,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surfaceElevated,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.border,
        error = palette.danger,
        onError = palette.textPrimary,
    )

    val providedLocals = buildList {
        add(LocalL4DPalette provides palette)
        add(LocalL4DVisualStyle provides safeStyle)
        if (strings != null) {
            add(LocalStrings provides strings)
        }
    }.toTypedArray()

    CompositionLocalProvider(*providedLocals) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typographyFor(palette),
            shapes = shapesFor(safeStyle),
            content = content,
        )
    }
}
