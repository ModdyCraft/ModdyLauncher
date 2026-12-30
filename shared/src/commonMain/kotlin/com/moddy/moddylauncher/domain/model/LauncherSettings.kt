package com.moddy.moddylauncher.domain.model

import androidx.compose.runtime.Immutable
import com.moddy.moddylauncher.core.config.AppConfig
import kotlinx.serialization.Serializable

@Serializable
enum class InstanceViewMode {
    LIST,
    GRID,
}

@Immutable
data class LauncherVisualStyle(
    val themeMode: ThemeMode = ThemeMode.DARK,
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
    // Personalization & Theme
    val themeMode: ThemeMode = ThemeMode.DARK,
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
    // One-time initial setup / legacy instance migration flag
    val hasCreatedLegacyTest: Boolean = false,
) {
    fun toVisualStyle(): LauncherVisualStyle = LauncherVisualStyle(
        themeMode = themeMode,
        cornerRadius = cornerRadiusPreset,
        borderIntensity = borderIntensity,
        pureBlackOled = pureBlackOled,
        compactMode = compactMode,
        uiScale = uiScale,
        reduceMotion = reduceMotion,
        enableModalBlur = enableModalBlur,
        sidebarStyle = sidebarStyle,
    )

    fun resetPersonalization(): LauncherSettings = copy(
        themeMode = ThemeMode.DARK,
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
}

data class JavaRequirementInfo(
    val majorVersion: Int,
    val label: String,
    val minecraftRange: String,
    val installed: Boolean,
    val downloading: Boolean = false,
)
