package com.moddy.moddylauncher.domain.model

import androidx.compose.runtime.Immutable
import com.moddy.moddylauncher.core.config.AppConfig
import kotlinx.serialization.Serializable

@Serializable
enum class InstanceViewMode {
    LIST,
    GRID,
}

data class AccentColorPreset(
    val id: String,
    val label: String,
    val hex: String,
) {
    companion object {
        const val DEFAULT_HEX = "#FF7719"

        val Presets: List<AccentColorPreset> = listOf(
            AccentColorPreset("orange", "Orange", "#FF7719"),
            AccentColorPreset("blue", "Blue", "#3B82F6"),
            AccentColorPreset("violet", "Violet", "#8B5CF6"),
            AccentColorPreset("cyan", "Cyan", "#06B6D4"),
            AccentColorPreset("crimson", "Crimson", "#EF4444"),
            AccentColorPreset("amber", "Amber", "#F59E0B"),
        )
    }
}

@Immutable
data class LauncherVisualStyle(
    val cornerRadius: CornerRadiusPreset = CornerRadiusPreset.BALANCED,
    val borderIntensity: BorderIntensity = BorderIntensity.BORDERLESS,
    val pureBlackOled: Boolean = false,
    val compactMode: Boolean = false,
    val uiScale: UiScalePreset = UiScalePreset.NORMAL,
    val reduceMotion: Boolean = false,
    val enableModalBlur: Boolean = true,
    val sidebarStyle: SidebarStyle = SidebarStyle.STANDARD,
) {
    val buttonCornerRadiusDp: Float get() = cornerRadius.buttonDp
    val panelCornerRadiusDp: Float get() = cornerRadius.panelDp
    val inputCornerRadiusDp: Float get() = cornerRadius.inputDp
    val badgeCornerRadiusDp: Float get() = cornerRadius.badgeDp
    val borderWidthDp: Float get() = borderIntensity.widthDp
    val showBorders: Boolean get() = borderIntensity != BorderIntensity.BORDERLESS
    val spacingScale: Float get() = if (compactMode) 0.78f else 1f
    val fontScale: Float get() = uiScale.scale
    val sidebarWidthDp: Float get() = if (compactMode && sidebarStyle == SidebarStyle.STANDARD) 204f else sidebarStyle.widthDp
    val sidebarIconsOnly: Boolean get() = sidebarStyle.iconsOnly

    fun animMs(defaultMs: Int): Int = if (reduceMotion) 0 else defaultMs

    companion object {
        val Default = LauncherVisualStyle()
    }
}

@Serializable
data class LauncherSettings(
    // Personalization (Modern Epic Games-inspired design system)
    val accentColorHex: String = AccentColorPreset.DEFAULT_HEX,
    val recentAccentColors: List<String> = emptyList(),
    val cornerRadiusPreset: CornerRadiusPreset = CornerRadiusPreset.BALANCED,
    val borderIntensity: BorderIntensity = BorderIntensity.BORDERLESS,
    val pureBlackOled: Boolean = false,
    val compactMode: Boolean = false,
    val uiScale: UiScalePreset = UiScalePreset.NORMAL,
    val reduceMotion: Boolean = false,
    val enableModalBlur: Boolean = true,
    val sidebarStyle: SidebarStyle = SidebarStyle.STANDARD,
    val discordRichPresenceEnabled: Boolean = true,
    // Localization
    val language: String = "en",
    // Default instance settings
    val defaultRamGb: Int = 4,
    val defaultJvmArgs: String = AppConfig.DEFAULT_JVM_ARGS,
    val defaultJavaExec: String = "Default",
    val defaultWidth: Long = 0L,
    val defaultHeight: Long = 0L,
    val defaultFullWindow: Boolean = false,
    val enableSnapshots: Boolean = true,
    val enableOldVersions: Boolean = true,
    val autoCheckUpdates: Boolean = true,
    // Integrations
    val curseForgeApiKey: String = "",
    val microsoftClientId: String = "",
    // Library view mode & persisted sort/filter preferences
    val instanceViewMode: InstanceViewMode = InstanceViewMode.LIST,
    val librarySortMode: String = "RECENTLY_PLAYED",
    val libraryLoaderFilter: String = "",
    val libraryVersionFilter: String = "",
    val libraryStatusFilter: String = "ALL",
    // Persisted desktop window geometry
    val windowX: Int? = null,
    val windowY: Int? = null,
    val windowWidth: Int = 1260,
    val windowHeight: Int = 780,
    val windowMaximized: Boolean = false,
    // Skins (persisted selection)
    val selectedSkinId: String = "",
    val selectedSkinModel: String = "CLASSIC",
    // Optional Sandboxed Launch Mode (global settings)
    val sandboxDefaultEnabled: Boolean = false,
    val sandboxReadOnlySharedDirs: Boolean = true,
    val sandboxBlockNetwork: Boolean = false,
) {
    fun toVisualStyle(): LauncherVisualStyle = LauncherVisualStyle(
        cornerRadius = cornerRadiusPreset,
        borderIntensity = borderIntensity,
        pureBlackOled = pureBlackOled,
        compactMode = compactMode,
        uiScale = uiScale,
        reduceMotion = reduceMotion,
        enableModalBlur = enableModalBlur,
        sidebarStyle = sidebarStyle,
    )

    /**
     * Applies a confirmed custom accent color and records it in [recentAccentColors]
     * with a hard FIFO cap of [maxRecent] (3 by default) — adding a 4th drops the oldest.
     * Built-in preset hexes are applied without duplicating into [recentAccentColors].
     */
    fun withCustomAccentColor(
        hex: String,
        maxRecent: Int = MAX_RECENT_ACCENT_COLORS,
    ): LauncherSettings {
        val normalized = hex.trim().uppercase().let { if (it.startsWith("#")) it else "#$it" }
        val isBuiltInPreset = AccentColorPreset.Presets.any { it.hex.equals(normalized, ignoreCase = true) }
        val updatedRecents = if (isBuiltInPreset) {
            recentAccentColors.takeLast(maxRecent)
        } else {
            (recentAccentColors.filterNot { it.equals(normalized, ignoreCase = true) } + normalized)
                .takeLast(maxRecent)
        }
        return copy(
            accentColorHex = normalized,
            recentAccentColors = updatedRecents,
        )
    }

    fun resetPersonalization(): LauncherSettings = copy(
        accentColorHex = AccentColorPreset.DEFAULT_HEX,
        recentAccentColors = emptyList(),
        cornerRadiusPreset = CornerRadiusPreset.BALANCED,
        borderIntensity = BorderIntensity.BORDERLESS,
        pureBlackOled = false,
        compactMode = false,
        uiScale = UiScalePreset.NORMAL,
        reduceMotion = false,
        enableModalBlur = true,
        sidebarStyle = SidebarStyle.STANDARD,
        discordRichPresenceEnabled = true,
    )

    companion object {
        const val MAX_RECENT_ACCENT_COLORS = 3
    }
}

data class JavaRequirementInfo(
    val majorVersion: Int,
    val label: String,
    val minecraftRange: String,
    val installed: Boolean,
    val downloading: Boolean = false,
)
