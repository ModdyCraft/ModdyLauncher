package com.moddy.moddylauncher.domain.repository

import com.moddy.moddylauncher.domain.model.InstalledLauncherAddon
import com.moddy.moddylauncher.domain.model.LauncherSettings
import com.moddy.moddylauncher.domain.model.LauncherVisualStyle
import com.moddy.moddylauncher.presentation.theme.L4DPalette
import kotlinx.coroutines.flow.StateFlow
import java.io.File

data class ResolvedLauncherAppearance(
    val palette: L4DPalette,
    val style: LauncherVisualStyle,
    val activeThemeAddonId: String,
    val luaErrors: Map<String, String> = emptyMap(),
    val luaLogs: Map<String, List<String>> = emptyMap(),
)

data class LanguageInfo(
    val code: String,
    val displayName: String,
    val builtIn: Boolean,
    val filePath: String? = null,
)

data class TranslationEntry(
    val key: String,
    val value: String,
    val translatable: Boolean = true,
)

data class TranslationCatalog(
    val languageCode: String,
    val languageName: String,
    val strings: Map<String, String>,
    val untranslatableKeys: Set<String> = emptySet(),
    val fallbackStrings: Map<String, String> = emptyMap(),
) {
    fun get(key: String, vararg args: Any): String {
        val raw = when {
            key in untranslatableKeys -> fallbackStrings[key] ?: strings[key] ?: key
            else -> strings[key] ?: fallbackStrings[key] ?: key
        }
        if (args.isEmpty()) return raw
        var formatted = raw
        args.forEachIndexed { index, arg ->
            val str = arg.toString()
            formatted = formatted
                .replace("%${index + 1}\$s", str)
                .replace("%${index + 1}\$d", str)
                .replace("{$index}", str)
        }
        if (args.size == 1 && (formatted.contains("%s") || formatted.contains("%d"))) {
            formatted = formatted.replaceFirst("%s", args[0].toString()).replaceFirst("%d", args[0].toString())
        }
        return formatted
    }
}

interface AddonRepository {
    fun observeAddons(): StateFlow<List<InstalledLauncherAddon>>
    fun ensureBuiltInAddonsInstalled()
    fun reloadAddons(): List<InstalledLauncherAddon>
    fun resolveAppearance(settings: LauncherSettings): ResolvedLauncherAppearance
    fun importAddon(sourceFile: File): InstalledLauncherAddon
    fun exportStyleAsAddon(
        name: String,
        description: String,
        palette: L4DPalette,
        style: LauncherVisualStyle,
        luaScript: String? = null,
    ): InstalledLauncherAddon
    fun saveLuaScript(addonId: String, luaScript: String): InstalledLauncherAddon
    fun deleteAddon(addonId: String): Boolean
}

interface TranslationRepository {
    fun observeCatalog(): StateFlow<TranslationCatalog>
    fun observeAvailableLanguages(): StateFlow<List<LanguageInfo>>
    fun getCurrentCatalog(): TranslationCatalog
    fun setLanguage(code: String)
    fun reloadLanguages()
    fun exportTranslationTemplate(targetFile: File): File
    fun exportCurrentLanguageXml(targetFile: File): File
}
