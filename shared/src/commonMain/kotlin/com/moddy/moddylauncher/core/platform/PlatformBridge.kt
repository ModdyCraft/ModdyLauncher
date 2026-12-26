package com.moddy.moddylauncher.core.platform

import com.moddy.moddylauncher.core.files.FilePickerFilter
import com.moddy.moddylauncher.core.files.FilePickerMode
import java.io.File

/**
 * Platform-specific OS integration hooks implemented in `jvmMain` (Desktop)
 * and `androidMain` (Android).
 */
expect fun platformIsAndroid(): Boolean

expect fun platformLauncherBaseDir(): String

expect fun platformDefaultFilePickerDir(): File

expect fun platformCopyToClipboard(text: String): Boolean

expect fun platformOpenUrl(url: String): Boolean

expect fun platformOpenFileOrDirectory(file: File): Boolean

expect fun platformCurrentProcessId(): Long

expect fun platformProcessPid(process: Process): Long?

/**
 * Optional Android SAF/native picker hook; returns null when unavailable so callers
 * fall back to the desktop OS picker or in-app file browser.
 */
expect suspend fun platformPickFile(
    mode: FilePickerMode,
    title: String,
    initialDirectory: File,
    defaultFileName: String?,
    filters: List<FilePickerFilter>,
): PlatformFilePickResult

sealed interface PlatformFilePickResult {
    data class Selected(val file: File) : PlatformFilePickResult
    data object Cancelled : PlatformFilePickResult
    data object Unavailable : PlatformFilePickResult
}

/**
 * Optional platform hook to execute a headless Java JAR installer (e.g. Forge / NeoForge)
 * in-process on Android (avoiding SELinux W^X `execve` restrictions in `filesDir`).
 * Returns `true` if handled by the platform, or `false` to fall back to `ProcessBuilder`.
 */
expect suspend fun platformRunHeadlessJar(
    jre: File,
    installerJar: File,
    workDir: File,
    args: List<String>,
    output: (String) -> Unit,
): Boolean
