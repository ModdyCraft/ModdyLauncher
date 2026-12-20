package com.moddy.moddylauncher.presentation.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import com.moddy.moddylauncher.core.i18n.TranslationXmlCodec
import com.moddy.moddylauncher.domain.repository.TranslationCatalog

private val DefaultEnglishCatalog: TranslationCatalog by lazy {
    val stream = TranslationXmlCodec::class.java.classLoader?.getResourceAsStream("i18n/strings_en.xml")
    val parsed = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }?.let {
        runCatching { TranslationXmlCodec.parse(it, "en") }.getOrNull()
    }
    if (parsed != null) {
        val map = parsed.entries.associate { it.key to it.value }
        TranslationCatalog(
            languageCode = parsed.languageCode,
            languageName = parsed.languageName,
            strings = map,
            untranslatableKeys = parsed.entries.filter { !it.translatable }.map { it.key }.toSet(),
            fallbackStrings = map,
        )
    } else {
        TranslationCatalog(languageCode = "en", languageName = "English", strings = emptyMap())
    }
}

val LocalStrings = staticCompositionLocalOf { DefaultEnglishCatalog }

@Composable
@ReadOnlyComposable
fun tr(key: String, vararg args: Any): String = LocalStrings.current.get(key, *args)
