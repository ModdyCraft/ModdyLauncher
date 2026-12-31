package com.moddy.moddylauncher.core.platform

import java.io.File

/**
 * Platform-specific OS interactions replacing `java.awt.Desktop` and `java.awt.Toolkit`.
 */
expect object PlatformSystemActions {
    fun copyToClipboard(text: String): Boolean
    fun openUrl(url: String): Boolean
    fun openFileOrDirectory(file: File): Boolean
    fun launchInstallerFile(file: File): Boolean
}
