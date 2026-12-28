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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.core.util.ColorHexUtil
import com.moddy.moddylauncher.domain.model.BorderIntensity
import com.moddy.moddylauncher.domain.model.LauncherSettings
import com.moddy.moddylauncher.domain.model.LauncherVisualStyle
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
 * hover surfaces (#2A2E35), and Modrinth Green (#1BD96A) primary accent.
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
 * Derives the live runtime palette from user personalization settings
 * (custom accent color, Pure Black OLED surfaces, and border contrast).
 */
fun resolvePersonalizedPalette(settings: LauncherSettings): ModdyPalette {
    val accent = ColorHexUtil.parseHexColor(settings.accentColorHex) ?: ModernPalette.accent
    val accentBright = lerp(accent, Color.White, 0.22f)
    val accentMuted = lerp(accent, Color.Black, 0.34f)
    val mistPrimary = lerp(Color(0xFF0A0A0C), accent, 0.20f)
    val mistSecondary = lerp(Color(0xFF101216), accent, 0.12f)

    val base = if (settings.pureBlackOled) {
        ModernPalette.copy(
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
    } else {
        ModernPalette
    }

    val (border, borderStrong) = when (settings.borderIntensity) {
        BorderIntensity.SUBTLE -> base.border to base.borderStrong
        BorderIntensity.HIGH_CONTRAST -> {
            if (settings.pureBlackOled) {
                Color(0xFF3D3D45) to Color(0xFF62626E)
            } else {
                Color(0xFF47474E) to Color(0xFF686872)
            }
        }
        BorderIntensity.BORDERLESS -> Color.Transparent to base.border.copy(alpha = 0.35f)
    }

    return base.copy(
        mistPrimary = mistPrimary,
        mistSecondary = mistSecondary,
        border = border,
        borderStrong = borderStrong,
        accent = accent,
        accentBright = accentBright,
        accentMuted = accentMuted,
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

    val palette = remember(settings.accentColorHex, settings.pureBlackOled, settings.borderIntensity) {
        resolvePersonalizedPalette(settings)
    }
    val style = remember(
        settings.cornerRadiusPreset,
        settings.borderIntensity,
        settings.pureBlackOled,
        settings.compactMode,
        settings.uiScale,
        settings.reduceMotion,
        settings.sidebarStyle,
    ) {
        settings.toVisualStyle()
    }

    ModdyModdyTheme(
        paletteOverride = palette,
        visualStyle = style,
        strings = catalog,
        content = content,
    )
}

@Composable
fun ModdyModdyTheme(
    paletteOverride: ModdyPalette? = null,
    visualStyle: LauncherVisualStyle = LauncherVisualStyle.Default,
    strings: TranslationCatalog? = null,
    content: @Composable () -> Unit,
) {
    val palette = paletteOverride ?: ModernPalette
    val colorScheme = darkColorScheme(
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
