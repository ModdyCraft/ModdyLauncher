package com.moddy.moddylauncher.domain.repository

import kotlinx.coroutines.flow.StateFlow
import java.io.File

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
                .replace($$"%$${index + 1}$s", str)
                .replace($$"%$${index + 1}$d", str)
                .replace("{$index}", str)
        }
        if (args.size == 1 && (formatted.contains("%s") || formatted.contains("%d"))) {
            formatted = formatted.replaceFirst("%s", args[0].toString()).replaceFirst("%d", args[0].toString())
        }
        return formatted
    }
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
