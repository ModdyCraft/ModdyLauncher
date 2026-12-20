package com.moddy.moddylauncher.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class ButtonStyleVariant {
    SOLID,
    OUTLINE,
    GLASS,
    GRADIENT,
    SOFT,
    ;

    companion object {
        fun fromName(raw: String?): ButtonStyleVariant {
            if (raw.isNullOrBlank()) return SOLID
            return entries.find { it.name.equals(raw.trim(), ignoreCase = true) } ?: SOLID
        }
    }
}

@Immutable
@Serializable
data class LauncherVisualStyle(
    val buttonStyle: ButtonStyleVariant = ButtonStyleVariant.SOLID,
    val buttonCornerRadiusDp: Float = 3f,
    val panelCornerRadiusDp: Float = 4f,
    val inputCornerRadiusDp: Float = 3f,
    val badgeCornerRadiusDp: Float = 2f,
    val buttonBorderWidthDp: Float = 1f,
    val buttonUppercase: Boolean = true,
    val showScanlines: Boolean = true,
    val showMascotSilhouette: Boolean = true,
    val bannerText: String = "",
) {
    fun normalized(): LauncherVisualStyle = copy(
        buttonCornerRadiusDp = buttonCornerRadiusDp.coerceIn(0f, 24f),
        panelCornerRadiusDp = panelCornerRadiusDp.coerceIn(0f, 24f),
        inputCornerRadiusDp = inputCornerRadiusDp.coerceIn(0f, 20f),
        badgeCornerRadiusDp = badgeCornerRadiusDp.coerceIn(0f, 16f),
        buttonBorderWidthDp = buttonBorderWidthDp.coerceIn(0.5f, 3f),
        bannerText = bannerText.take(64),
    )
}

@Serializable
data class AddonPaletteConfig(
    val background: String? = null,
    val backgroundTop: String? = null,
    val backgroundMid: String? = null,
    val backgroundBottom: String? = null,
    val mistPrimary: String? = null,
    val mistSecondary: String? = null,
    val panelBg: String? = null,
    val surfaceElevated: String? = null,
    val surfaceHover: String? = null,
    val inputBg: String? = null,
    val border: String? = null,
    val borderStrong: String? = null,
    val textPrimary: String? = null,
    val textMenuIdle: String? = null,
    val textSecondary: String? = null,
    val textDim: String? = null,
    val accent: String? = null,
    val accentBright: String? = null,
    val accentMuted: String? = null,
    val statusReady: String? = null,
    val danger: String? = null,
    val dangerBright: String? = null,
    val info: String? = null,
)

@Serializable
data class AddonStyleConfig(
    val buttonStyle: String? = null,
    val buttonCornerRadiusDp: Float? = null,
    val panelCornerRadiusDp: Float? = null,
    val inputCornerRadiusDp: Float? = null,
    val badgeCornerRadiusDp: Float? = null,
    val buttonBorderWidthDp: Float? = null,
    val buttonUppercase: Boolean? = null,
    val showScanlines: Boolean? = null,
    val showMascotSilhouette: Boolean? = null,
    val bannerText: String? = null,
)

@Serializable
data class LauncherAddonManifest(
    val id: String,
    val name: String,
    val author: String = "Community",
    val version: String = "1.0.0",
    val description: String = "",
    val builtIn: Boolean = false,
    val isTheme: Boolean = true,
    val palette: AddonPaletteConfig? = null,
    val style: AddonStyleConfig? = null,
    val luaScript: String? = null,
)

data class InstalledLauncherAddon(
    val manifest: LauncherAddonManifest,
    val folderPath: String,
    val luaSource: String? = null,
    val lastError: String? = null,
    val luaLogs: List<String> = emptyList(),
) {
    val id: String get() = manifest.id
    val hasLua: Boolean get() = !luaSource.isNullOrBlank() || !manifest.luaScript.isNullOrBlank()
}

data class LuaVisualPatch(
    val colorOverrides: Map<String, String> = emptyMap(),
    val buttonStyle: ButtonStyleVariant? = null,
    val buttonCornerRadiusDp: Float? = null,
    val panelCornerRadiusDp: Float? = null,
    val inputCornerRadiusDp: Float? = null,
    val badgeCornerRadiusDp: Float? = null,
    val buttonBorderWidthDp: Float? = null,
    val buttonUppercase: Boolean? = null,
    val showScanlines: Boolean? = null,
    val showMascotSilhouette: Boolean? = null,
    val bannerText: String? = null,
    val logs: List<String> = emptyList(),
    val error: String? = null,
)
