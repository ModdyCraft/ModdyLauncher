package com.moddy.moddylauncher.core.platform

import java.io.File

actual object PlatformPaths {
    actual val isAndroid: Boolean = false

    private val os: String = System.getProperty("os.name").orEmpty().lowercase()
    private val isWindows: Boolean get() = os.contains("win")
    private val isMac: Boolean get() = os.contains("mac")

    actual fun dataRootDir(): File {
        val baseDir = when {
            isWindows -> System.getenv("APPDATA") ?: "${System.getProperty("user.home")}\\AppData\\Roaming"
            isMac -> "${System.getProperty("user.home")}/Library/Application Support"
            else -> System.getenv("XDG_CONFIG_HOME") ?: "${System.getProperty("user.home")}/.config"
        }
        return File(baseDir, ".ModdyLauncher")
    }

    actual fun privateExecDir(): File = dataRootDir()

    actual fun defaultUserHomeDir(): File {
        val home = File(System.getProperty("user.home") ?: ".")
        return home.takeIf { it.exists() && it.isDirectory } ?: File(".")
    }
}
