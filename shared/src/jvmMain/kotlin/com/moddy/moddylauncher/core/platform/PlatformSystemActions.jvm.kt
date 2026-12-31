package com.moddy.moddylauncher.core.platform

import com.moddy.moddylauncher.core.config.LauncherPaths
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import java.net.URI

actual object PlatformSystemActions {
    actual fun copyToClipboard(text: String): Boolean = runCatching {
        Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
        true
    }.getOrDefault(false)

    actual fun openUrl(url: String): Boolean {
        if (url.isBlank()) return false
        return runCatching {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI(url))
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }

    actual fun openFileOrDirectory(file: File): Boolean = runCatching {
        if (!file.exists()) return false
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            Desktop.getDesktop().open(file)
            true
        } else {
            false
        }
    }.getOrDefault(false)

    actual fun launchInstallerFile(file: File): Boolean = runCatching {
        when {
            LauncherPaths.isWindows && file.extension.equals("msi", ignoreCase = true) -> {
                ProcessBuilder("msiexec", "/i", file.absolutePath).start()
                true
            }
            LauncherPaths.isWindows -> {
                ProcessBuilder(file.absolutePath).start()
                true
            }
            LauncherPaths.isMac -> {
                ProcessBuilder("open", file.absolutePath).start()
                true
            }
            LauncherPaths.isLinux && file.extension.equals("AppImage", ignoreCase = true) -> {
                file.setExecutable(true)
                ProcessBuilder(file.absolutePath).start()
                true
            }
            Desktop.isDesktopSupported() -> {
                Desktop.getDesktop().open(file)
                true
            }
            else -> false
        }
    }.getOrDefault(false)
}
