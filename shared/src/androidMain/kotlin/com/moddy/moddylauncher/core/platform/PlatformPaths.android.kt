package com.moddy.moddylauncher.core.platform

import java.io.File

actual object PlatformPaths {
    actual val isAndroid: Boolean = true

    /**
     * External app-specific storage (`getExternalFilesDir(null)`) for instances, mods, assets, and JSON data.
     * Falls back to `filesDir` if external storage is unmounted.
     */
    actual fun dataRootDir(): File {
        val ctx = AndroidContextHolder.getOrNull()
        val base = ctx?.getExternalFilesDir(null) ?: ctx?.filesDir ?: File(".")
        return File(base, "ModdyLauncher")
    }

    /**
     * Private internal storage (`Context.filesDir`) ONLY for executable binaries, OpenJDK ARM64 runtimes,
     * and native `.so` libraries (never external storage, avoiding Android W^X / AccessDeniedException).
     */
    actual fun privateExecDir(): File {
        val ctx = AndroidContextHolder.getOrNull()
        return ctx?.filesDir ?: File(".")
    }

    actual fun defaultUserHomeDir(): File = dataRootDir()
}
