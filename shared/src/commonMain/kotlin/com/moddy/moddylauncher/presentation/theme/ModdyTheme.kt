package com.moddy.moddylauncher.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.domain.model.BorderIntensity
import com.moddy.moddylauncher.domain.model.LauncherSettings
import com.moddy.moddylauncher.domain.model.LauncherVisualStyle
import com.moddy.moddylauncher.domain.model.ThemeMode
import com.moddy.moddylauncher.domain.repository.TranslationCatalog
import com.moddy.moddylauncher.domain.repository.TranslationRepository
import com.moddy.moddylauncher.domain.usecase.ObserveSettingsUseCase
import org.koin.compose.koinInject

@Immutable
data class ModdyPalette(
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

/**
 * Clean, borderless Modrinth App-inspired dark design system:
 * deep charcoal canvas (#16181C), rail (#111316), flat card surfaces (#22252A),
 * hover surfaces (#2A2E35), and ModdyLauncher signature orange (#FF7719) accent.
 */
val ModernPalette = ModdyPalette(
    background = Color(0xFF16181C),
    backgroundTop = Color(0xFF16181C),
    backgroundMid = Color(0xFF16181C),
    backgroundBottom = Color(0xFF111316),
    mistPrimary = Color(0xFF281910),
    mistSecondary = Color(0xFF1C1815),
    panelBg = Color(0xFF22252A),
    surfaceElevated = Color(0xFF2A2E35),
    surfaceHover = Color(0xFF323740),
    inputBg = Color(0xFF1B1E22),
    border = Color(0xFF2E323A),
    borderStrong = Color(0xFF3E434D),
    textPrimary = Color(0xFFF3F4F6),
    textMenuIdle = Color(0xFFD1D5DB),
    textSecondary = Color(0xFF9CA3AF),
    textDim = Color(0xFF6B7280),
    accent = Color(0xFFFF7719),
    accentBright = Color(0xFFFF964D),
    accentMuted = Color(0xFFE5650D),
    statusReady = Color(0xFFFF7719),
    danger = Color(0xFFEF4444),
    dangerBright = Color(0xFFF87171),
    info = Color(0xFF38BDF8),
)

/**
 * Clean, flat light theme counterpart preserving ModdyLauncher's #FF7719 orange accent.
 */
val LightPalette = ModdyPalette(
    background = Color(0xFFF3F4F6),
    backgroundTop = Color(0xFFF3F4F6),
    backgroundMid = Color(0xFFF3F4F6),
    backgroundBottom = Color(0xFFE5E7EB),
    mistPrimary = Color(0xFFFFEDE0),
    mistSecondary = Color(0xFFF3F4F6),
    panelBg = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFEAECEF),
    surfaceHover = Color(0xFFDFE3E8),
    inputBg = Color(0xFFECEEF1),
    border = Color(0xFFD5D9E0),
    borderStrong = Color(0xFFB8BFC9),
    textPrimary = Color(0xFF111827),
    textMenuIdle = Color(0xFF374151),
    textSecondary = Color(0xFF4B5563),
    textDim = Color(0xFF6B7280),
    accent = Color(0xFFFF7719),
    accentBright = Color(0xFFE5650D),
    accentMuted = Color(0xFFD95B07),
    statusReady = Color(0xFFFF7719),
    danger = Color(0xFFDC2626),
    dangerBright = Color(0xFFEF4444),
    info = Color(0xFF0284C7),
)

/**
 * Resolves whether the launcher should render in dark mode for the given [ThemeMode]
 * and current operating system dark-theme preference.
 */
fun isDarkThemeResolved(themeMode: ThemeMode, isSystemDark: Boolean): Boolean = when (themeMode) {
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
    ThemeMode.SYSTEM -> isSystemDark
}

/**
 * Derives the live runtime palette from user personalization settings
 * (System / Light / Dark theme mode, Pure Black OLED surfaces, and border contrast).
 */
fun resolvePersonalizedPalette(
    settings: LauncherSettings,
    isSystemDark: Boolean = true,
): ModdyPalette {
    val useDark = isDarkThemeResolved(settings.themeMode, isSystemDark)

    val base = when {
        !useDark -> LightPalette
        settings.pureBlackOled -> ModernPalette.copy(
            background = Color(0xFF000000),
            backgroundTop = Color(0xFF000000),
            backgroundMid = Color(0xFF000000),
            backgroundBottom = Color(0xFF000000),
            panelBg = Color(0xFF070708),
            surfaceElevated = Color(0xFF101012),
            surfaceHover = Color(0xFF1A1A1E),
            inputBg = Color(0xFF0B0B0D),
            border = Color(0xFF232327),
            borderStrong = Color(0xFF3A3A40),
        )
        else -> ModernPalette
    }

    val (border, borderStrong) = when (settings.borderIntensity) {
        BorderIntensity.SUBTLE -> base.border to base.borderStrong
        BorderIntensity.HIGH_CONTRAST -> when {
            !useDark -> Color(0xFF9CA3AF) to Color(0xFF6B7280)
            settings.pureBlackOled -> Color(0xFF3D3D45) to Color(0xFF62626E)
            else -> Color(0xFF47474E) to Color(0xFF686872)
        }
        BorderIntensity.BORDERLESS -> Color.Transparent to base.border.copy(alpha = if (useDark) 0.35f else 0.6f)
    }

    return base.copy(
        border = border,
        borderStrong = borderStrong,
    )
}

/**
 * Computes crisp accessible foreground color for solid accent/status buttons.
 */
fun contrastOn(background: Color): Color =
    if (background.luminance() > 0.36f) Color(0xFF111814) else Color(0xFFFFFFFF)

val LocalModdyPalette = staticCompositionLocalOf { ModernPalette }
val LocalModdyVisualStyle = staticCompositionLocalOf { LauncherVisualStyle.Default }

object ModdyTheme {
    val colors: ModdyPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalModdyPalette.current

    val style: LauncherVisualStyle
        @Composable
        @ReadOnlyComposable
        get() = LocalModdyVisualStyle.current
}

/**
 * Convenience accessor mirroring the active personalized palette inside Composables.
 */
object ModdyColors {
    val Background: Color @Composable @ReadOnlyComposable get() = ModdyTheme.colors.background
    val PanelBg: Color @Composable @ReadOnlyComposable get() = ModdyTheme.colors.panelBg
    val SurfaceElevated: Color @Composable @ReadOnlyComposable get() = ModdyTheme.colors.surfaceElevated
    val SurfaceHover: Color @Composable @ReadOnlyComposable get() = ModdyTheme.colors.surfaceHover
    val InputBg: Color @Composable @ReadOnlyComposable get() = ModdyTheme.colors.inputBg
    val Border: Color @Composable @ReadOnlyComposable get() = ModdyTheme.colors.border
    val BorderStrong: Color @Composable @ReadOnlyComposable get() = ModdyTheme.colors.borderStrong
    val TextPrimary: Color @Composable @ReadOnlyComposable get() = ModdyTheme.colors.textPrimary
    val TextMenuIdle: Color @Composable @ReadOnlyComposable get() = ModdyTheme.colors.textMenuIdle
    val TextSecondary: Color @Composable @ReadOnlyComposable get() = ModdyTheme.colors.textSecondary
    val TextDim: Color @Composable @ReadOnlyComposable get() = ModdyTheme.colors.textDim
    val Accent: Color @Composable @ReadOnlyComposable get() = ModdyTheme.colors.accent
    val AccentBright: Color @Composable @ReadOnlyComposable get() = ModdyTheme.colors.accentBright
    val AccentMuted: Color @Composable @ReadOnlyComposable get() = ModdyTheme.colors.accentMuted
    val StatusReady: Color @Composable @ReadOnlyComposable get() = ModdyTheme.colors.statusReady
    val Danger: Color @Composable @ReadOnlyComposable get() = ModdyTheme.colors.danger
    val DangerBright: Color @Composable @ReadOnlyComposable get() = ModdyTheme.colors.dangerBright
    val Info: Color @Composable @ReadOnlyComposable get() = ModdyTheme.colors.info
}

private fun typographyFor(p: ModdyPalette, scale: Float) = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = (30f * scale).sp,
        letterSpacing = (-0.5).sp,
        color = p.textPrimary,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = (22f * scale).sp,
        letterSpacing = (-0.2).sp,
        color = p.textPrimary,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = (18f * scale).sp,
        letterSpacing = 0.sp,
        color = p.textPrimary,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = (15f * scale).sp,
        letterSpacing = 0.sp,
        color = p.textPrimary,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = (14f * scale).sp,
        lineHeight = (20f * scale).sp,
        color = p.textPrimary,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = (12f * scale).sp,
        lineHeight = (16f * scale).sp,
        color = p.textSecondary,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = (13f * scale).sp,
        letterSpacing = 0.2.sp,
        color = p.textPrimary,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = (11f * scale).sp,
        letterSpacing = 0.3.sp,
        color = p.textSecondary,
    ),
)

private fun shapesFor(style: LauncherVisualStyle) = Shapes(
    extraSmall = RoundedCornerShape(style.badgeCornerRadiusDp.dp),
    small = RoundedCornerShape(style.buttonCornerRadiusDp.dp),
    medium = RoundedCornerShape(style.panelCornerRadiusDp.dp),
    large = RoundedCornerShape(style.panelCornerRadiusDp.dp),
)

/**
 * Wraps any root window or secondary DialogWindow with the live resolved
 * modern design system (Settings > Personalization tokens + i18n catalog).
 */
@Composable
fun ModdyActiveTheme(
    content: @Composable () -> Unit,
) {
    val observeSettings: ObserveSettingsUseCase = koinInject()
    val translationRepository: TranslationRepository = koinInject()

    val settings by observeSettings().collectAsState()
    val catalog by translationRepository.observeCatalog().collectAsState()
    val systemDark = isSystemInDarkTheme()
    val isDark = isDarkThemeResolved(settings.themeMode, systemDark)

    val palette = remember(settings.themeMode, settings.pureBlackOled, settings.borderIntensity, systemDark) {
        resolvePersonalizedPalette(settings, isSystemDark = systemDark)
    }
    val style = remember(
        settings.themeMode,
        settings.cornerRadiusPreset,
        settings.borderIntensity,
        settings.pureBlackOled,
        settings.compactMode,
        settings.uiScale,
        settings.reduceMotion,
        settings.enableModalBlur,
        settings.sidebarStyle,
    ) {
        settings.toVisualStyle()
    }

    ModdyModdyTheme(
        paletteOverride = palette,
        isDark = isDark,
        visualStyle = style,
        strings = catalog,
        content = content,
    )
}

@Composable
fun ModdyModdyTheme(
    paletteOverride: ModdyPalette? = null,
    isDark: Boolean = true,
    visualStyle: LauncherVisualStyle = LauncherVisualStyle.Default,
    strings: TranslationCatalog? = null,
    content: @Composable () -> Unit,
) {
    val palette = paletteOverride ?: if (isDark) ModernPalette else LightPalette
    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = contrastOn(palette.accent),
            primaryContainer = palette.accentMuted,
            onPrimaryContainer = palette.textPrimary,
            secondary = palette.statusReady,
            onSecondary = contrastOn(palette.statusReady),
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.panelBg,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.danger,
            onError = contrastOn(palette.danger),
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = contrastOn(palette.accent),
            primaryContainer = palette.accentMuted,
            onPrimaryContainer = Color.White,
            secondary = palette.statusReady,
            onSecondary = contrastOn(palette.statusReady),
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.panelBg,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.danger,
            onError = contrastOn(palette.danger),
        )
    }

    val providedLocals = buildList {
        add(LocalModdyPalette provides palette)
        add(LocalModdyVisualStyle provides visualStyle)
        if (strings != null) {
            add(LocalStrings provides strings)
        }
    }.toTypedArray()

    CompositionLocalProvider(*providedLocals) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typographyFor(palette, visualStyle.fontScale),
            shapes = shapesFor(visualStyle),
            content = content,
        )
    }
}
