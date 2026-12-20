package com.moddy.moddylauncher.data.local

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.i18n.ParsedTranslationDocument
import com.moddy.moddylauncher.core.i18n.TranslationXmlCodec
import com.moddy.moddylauncher.domain.repository.LanguageInfo
import com.moddy.moddylauncher.domain.repository.SettingsRepository
import com.moddy.moddylauncher.domain.repository.TranslationCatalog
import com.moddy.moddylauncher.domain.repository.TranslationEntry
import com.moddy.moddylauncher.domain.repository.TranslationRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

class TranslationRepositoryImpl(
    private val settingsRepository: SettingsRepository,
    private val languagesDir: File = LauncherPaths.languagesDir,
) : TranslationRepository {

    private var masterDoc: ParsedTranslationDocument = loadBundledXml("en")
        ?: ParsedTranslationDocument("en", "English", emptyList())

    private val docsByCode = linkedMapOf<String, Pair<ParsedTranslationDocument, File?>>()

    private val _languages = MutableStateFlow<List<LanguageInfo>>(emptyList())
    private val _catalog = MutableStateFlow(buildCatalog("en"))

    init {
        ensureBundledXmlExported()
        reloadLanguages()
        applyLanguage(settingsRepository.getSettings().language)
    }

    override fun observeCatalog(): StateFlow<TranslationCatalog> = _catalog.asStateFlow()

    override fun observeAvailableLanguages(): StateFlow<List<LanguageInfo>> = _languages.asStateFlow()

    override fun getCurrentCatalog(): TranslationCatalog = _catalog.value

    override fun setLanguage(code: String) {
        val normalized = code.trim().lowercase().ifBlank { "en" }
        settingsRepository.updateSettings { it.copy(language = normalized) }
        applyLanguage(normalized)
    }

    override fun reloadLanguages() {
        ensureBundledXmlExported()
        docsByCode.clear()

        // 1. Load bundled English (master) and Spanish
        loadBundledXml("en")?.let { doc ->
            masterDoc = doc
            docsByCode["en"] = doc to File(languagesDir, "strings_en.xml")
        }
        loadBundledXml("es")?.let { doc ->
            docsByCode["es"] = doc to File(languagesDir, "strings_es.xml")
        }

        // 2. Load any external/edited XML language files from ~/.ModdyLauncher/languages/strings_*.xml
        languagesDir.listFiles()
            ?.filter { it.isFile && it.name.startsWith("strings_") && it.name.endsWith(".xml", ignoreCase = true) }
            ?.sortedBy { it.name.lowercase() }
            ?.forEach { file ->
                val inferredCode = file.name
                    .removePrefix("strings_")
                    .removeSuffix(".xml")
                    .lowercase()
                runCatching {
                    val parsed = TranslationXmlCodec.parse(file.readText(), fallbackLangCode = inferredCode)
                    // Merge with bundled entries if overriding a built-in language so missing keys stay intact
                    val existing = docsByCode[parsed.languageCode]?.first
                    val mergedEntries = if (existing != null) {
                        val map = existing.entries.associateBy { it.key }.toMutableMap()
                        parsed.entries.forEach { entry ->
                            // Never allow overriding an untranslatable master key
                            val masterEntry = masterDoc.entries.firstOrNull { it.key == entry.key }
                            if (masterEntry == null || masterEntry.translatable) {
                                map[entry.key] = entry
                            }
                        }
                        map.values.toList()
                    } else {
                        parsed.entries
                    }
                    val mergedDoc = parsed.copy(entries = mergedEntries)
                    if (mergedDoc.languageCode == "en") {
                        masterDoc = mergedDoc
                    }
                    docsByCode[mergedDoc.languageCode] = mergedDoc to file
                }
            }

        _languages.value = docsByCode.entries
            .map { (code, pair) ->
                LanguageInfo(
                    code = code,
                    displayName = pair.first.languageName,
                    builtIn = code == "en" || code == "es",
                    filePath = pair.second?.absolutePath,
                )
            }
            .sortedWith(
                compareByDescending<LanguageInfo> { it.code == "en" }
                    .thenByDescending { it.builtIn }
                    .thenBy { it.displayName.lowercase() },
            )

        applyLanguage(settingsRepository.getSettings().language)
    }

    override fun exportTranslationTemplate(targetFile: File): File {
        targetFile.parentFile?.mkdirs()
        val xml = TranslationXmlCodec.serialize(
            languageCode = "custom",
            languageName = "Custom Language",
            entries = masterDoc.entries,
            includeUntranslatable = false,
        )
        targetFile.writeText(xml)
        return targetFile
    }

    override fun exportCurrentLanguageXml(targetFile: File): File {
        targetFile.parentFile?.mkdirs()
        val current = _catalog.value
        val entries = masterDoc.entries.map { masterEntry ->
            val value = if (!masterEntry.translatable) {
                masterEntry.value
            } else {
                current.strings[masterEntry.key] ?: masterEntry.value
            }
            TranslationEntry(
                key = masterEntry.key,
                value = value,
                translatable = masterEntry.translatable,
            )
        }
        val xml = TranslationXmlCodec.serialize(
            languageCode = current.languageCode,
            languageName = current.languageName,
            entries = entries,
            includeUntranslatable = true,
        )
        targetFile.writeText(xml)
        return targetFile
    }

    private fun applyLanguage(requestedCode: String) {
        val code = requestedCode.trim().lowercase().ifBlank { "en" }
        _catalog.value = buildCatalog(code)
    }

    private fun buildCatalog(code: String): TranslationCatalog {
        val fallbackMap = masterDoc.entries.associate { it.key to it.value }
        val untranslatable = masterDoc.entries
            .filter { !it.translatable }
            .map { it.key }
            .toSet()

        val selected = docsByCode[code]?.first ?: masterDoc
        val merged = linkedMapOf<String, String>()
        merged.putAll(fallbackMap)
        selected.entries.forEach { entry ->
            if (entry.key !in untranslatable && entry.translatable) {
                merged[entry.key] = entry.value
            }
        }
        // Guarantee untranslatable entries always retain canonical master values
        untranslatable.forEach { key ->
            fallbackMap[key]?.let { merged[key] = it }
        }

        return TranslationCatalog(
            languageCode = selected.languageCode,
            languageName = selected.languageName,
            strings = merged,
            untranslatableKeys = untranslatable,
            fallbackStrings = fallbackMap,
        )
    }

    private fun ensureBundledXmlExported() {
        runCatching {
            languagesDir.mkdirs()
            listOf("en", "es").forEach { code ->
                val target = File(languagesDir, "strings_$code.xml")
                if (!target.exists()) {
                    readBundledResourceText("i18n/strings_$code.xml")?.let { xml ->
                        target.writeText(xml)
                    }
                }
            }
        }
    }

    private fun loadBundledXml(code: String): ParsedTranslationDocument? {
        val text = readBundledResourceText("i18n/strings_$code.xml") ?: return null
        return runCatching {
            TranslationXmlCodec.parse(text, fallbackLangCode = code)
        }.getOrNull()
    }

    private fun readBundledResourceText(path: String): String? {
        val stream = javaClass.classLoader?.getResourceAsStream(path)
            ?: Thread.currentThread().contextClassLoader?.getResourceAsStream(path)
            ?: return null
        return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }
}
