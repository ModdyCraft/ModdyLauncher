package com.moddy.moddylauncher.core.platform

import java.io.InputStream

/**
 * Cross-platform helper to read bundled classpath resources packaged from `commonMain/resources/`
 * reliably on both Desktop JVM and Android ART (`PathClassLoader`).
 */
object BundledResourceReader {

    fun openStream(path: String): InputStream? {
        val normalized = path.trimStart('/')
        val leadingSlash = "/$normalized"
        return BundledResourceReader::class.java.classLoader?.getResourceAsStream(normalized)
            ?: Thread.currentThread().contextClassLoader?.getResourceAsStream(normalized)
            ?: BundledResourceReader::class.java.getResourceAsStream(leadingSlash)
            ?: ClassLoader.getSystemResourceAsStream(normalized)
    }

    fun readText(path: String): String? =
        openStream(path)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }

    fun readBytes(path: String): ByteArray? =
        openStream(path)?.use { it.readBytes() }
}
