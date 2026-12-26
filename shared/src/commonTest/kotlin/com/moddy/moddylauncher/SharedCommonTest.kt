package com.moddy.moddylauncher

import androidx.compose.ui.unit.dp
import com.moddy.moddylauncher.core.i18n.TranslationXmlCodec
import com.moddy.moddylauncher.core.platform.BundledResourceReader
import com.moddy.moddylauncher.presentation.theme.WindowWidthSizeClass
import com.moddy.moddylauncher.presentation.theme.classifyWindowWidth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SharedCommonTest {

    @Test
    fun example() {
        assertEquals(3, 1 + 2)
    }

    @Test
    fun responsiveBreakpointsClassifyPhonesTabletsAndDesktop() {
        assertEquals(WindowWidthSizeClass.COMPACT, classifyWindowWidth(360.dp))
        assertEquals(WindowWidthSizeClass.COMPACT, classifyWindowWidth(599.dp))
        assertEquals(WindowWidthSizeClass.MEDIUM, classifyWindowWidth(600.dp))
        assertEquals(WindowWidthSizeClass.MEDIUM, classifyWindowWidth(839.dp))
        assertEquals(WindowWidthSizeClass.EXPANDED, classifyWindowWidth(840.dp))
        // Desktop minimum width is 980.dp, ensuring Desktop always uses EXPANDED layout.
        assertEquals(WindowWidthSizeClass.EXPANDED, classifyWindowWidth(980.dp))
    }

    @Test
    fun pureKotlinTranslationXmlCodecParsesBundledEnAndEsWithoutDomDependency() {
        val enXml = BundledResourceReader.readText("i18n/strings_en.xml")
        val esXml = BundledResourceReader.readText("i18n/strings_es.xml")
        assertNotNull(enXml, "Bundled strings_en.xml must be readable")
        assertNotNull(esXml, "Bundled strings_es.xml must be readable")

        val enDoc = TranslationXmlCodec.parse(enXml, "en")
        val esDoc = TranslationXmlCodec.parse(esXml, "es")
        assertEquals("en", enDoc.languageCode)
        assertEquals("es", esDoc.languageCode)
        assertTrue(enDoc.entries.size > 500, "Expected 500+ English strings, got ${enDoc.entries.size}")
        assertTrue(esDoc.entries.size > 500, "Expected 500+ Spanish strings, got ${esDoc.entries.size}")

        val enMap = enDoc.entries.associate { it.key to it.value }
        val esMap = esDoc.entries.associate { it.key to it.value }
        assertEquals("Discover", enMap["epic.nav_discover"])
        assertEquals("Inicio", esMap["epic.nav_discover"])
        assertEquals("More", enMap["mobile.nav_more"])
        assertEquals("Más", esMap["mobile.nav_more"])
        assertEquals("Tools & Preferences", enMap["mobile.tools_section"])

        // XXE safety: DOCTYPE declarations must be rejected
        assertFailsWith<IllegalArgumentException> {
            TranslationXmlCodec.parse(
                """<?xml version="1.0"?><!DOCTYPE foo [<!ENTITY xxe "bad">]><resources lang="en"><string name="a">&xxe;</string></resources>""",
                "en",
            )
        }
    }
}