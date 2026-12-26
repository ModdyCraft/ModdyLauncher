package com.moddy.moddylauncher.core.platform

import com.moddy.moddylauncher.core.files.FilePickerFilter
import com.moddy.moddylauncher.core.files.FilePickerMode
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import java.net.URI

actual fun platformIsAndroid(): Boolean = false

actual fun platformLauncherBaseDir(): String {
    val os = System.getProperty("os.name").orEmpty().lowercase()
    return when {
        os.contains("win") -> System.getenv("APPDATA") ?: "${System.getProperty("user.home")}\\AppData\\Roaming"
        os.contains("mac") -> "${System.getProperty("user.home")}/Library/Application Support"
        else -> System.getenv("XDG_CONFIG_HOME") ?: "${System.getProperty("user.home")}/.config"
    }
}

actual fun platformDefaultFilePickerDir(): File {
    val home = File(System.getProperty("user.home") ?: ".")
    return home.takeIf { it.exists() && it.isDirectory } ?: File(".")
}

actual fun platformCopyToClipboard(text: String): Boolean = runCatching {
    Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
    true
}.getOrDefault(false)

actual fun platformOpenUrl(url: String): Boolean {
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

actual fun platformOpenFileOrDirectory(file: File): Boolean = runCatching {
    if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
        Desktop.getDesktop().open(file)
        true
    } else {
        false
    }
}.getOrDefault(false)

actual fun platformCurrentProcessId(): Long = runCatching {
    ProcessHandle.current().pid()
}.getOrDefault(0L)

actual fun platformProcessPid(process: Process): Long? = runCatching {
    process.pid()
}.getOrNull()

actual suspend fun platformPickFile(
    mode: FilePickerMode,
    title: String,
    initialDirectory: File,
    defaultFileName: String?,
    filters: List<FilePickerFilter>,
): PlatformFilePickResult = PlatformFilePickResult.Unavailable

actual suspend fun platformRunHeadlessJar(
    jre: File,
    installerJar: File,
    workDir: File,
    args: List<String>,
    output: (String) -> Unit,
): Boolean = false
