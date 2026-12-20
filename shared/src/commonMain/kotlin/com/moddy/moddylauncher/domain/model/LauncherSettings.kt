package com.moddy.moddylauncher.domain.model

import com.moddy.moddylauncher.core.config.AppConfig
import kotlinx.serialization.Serializable

@Serializable
enum class InstanceViewMode {
    LIST,
    GRID,
}

@Serializable
data class LauncherSettings(
    val theme: AppTheme = AppTheme.MODERN,
    val activeThemeAddonId: String = "modern",
    val enabledVisualAddonIds: List<String> = emptyList(),
    val overrideVisualStyle: Boolean = false,
    val buttonStyleVariant: ButtonStyleVariant = ButtonStyleVariant.SOLID,
    val buttonCornerRadiusDp: Float = 8f,
    val panelCornerRadiusDp: Float = 12f,
    val language: String = "en",
    val defaultRamGb: Int = 4,
    val defaultJvmArgs: String = AppConfig.DEFAULT_JVM_ARGS,
    val defaultJavaExec: String = "Default",
    val defaultWidth: Long = 0L,
    val defaultHeight: Long = 0L,
    val defaultFullWindow: Boolean = false,
    val enableSnapshots: Boolean = true,
    val enableOldVersions: Boolean = true,
    val autoCheckUpdates: Boolean = true,
    val curseForgeApiKey: String = "",
    val microsoftClientId: String = "",
    val instanceViewMode: InstanceViewMode = InstanceViewMode.LIST,
)

data class JavaRequirementInfo(
    val majorVersion: Int,
    val label: String,
    val minecraftRange: String,
    val installed: Boolean,
    val downloading: Boolean = false,
)
