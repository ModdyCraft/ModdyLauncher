package com.moddy.moddylauncher.core.platform

import java.io.File

/**
 * Platform-specific storage roots.
 *
 * - Desktop (JVM): standard OS config/app-data directory for both data and runtimes.
 * - Android:
 *   - [dataRootDir]: `getExternalFilesDir(null) ?: filesDir` for instances, mods, assets, and JSON files.
 *   - [privateExecDir]: `Context.filesDir` for native `.so` libraries and Java runtimes (never external storage).
 */
expect object PlatformPaths {
    val isAndroid: Boolean
    fun dataRootDir(): File
    fun privateExecDir(): File
    fun defaultUserHomeDir(): File
}
