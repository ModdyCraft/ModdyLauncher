package com.moddy.moddylauncher.core.files

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.platform.PlatformFilePickResult
import com.moddy.moddylauncher.core.platform.platformDefaultFilePickerDir
import com.moddy.moddylauncher.core.platform.platformIsAndroid
import com.moddy.moddylauncher.core.platform.platformPickFile
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

enum class FilePickerMode {
    OPEN_FILE,
    SAVE_FILE,
    SELECT_DIRECTORY,
}

data class FilePickerFilter(
    val description: String,
    val extensions: List<String>,
) {
    fun matches(file: File): Boolean {
        if (extensions.isEmpty()) return true
        val ext = file.extension.lowercase()
        return extensions.any { it.equals(ext, ignoreCase = true) }
    }
}

data class FilePickerRequest(
    val mode: FilePickerMode,
    val title: String,
    val initialDirectory: File,
    val defaultFileName: String? = null,
    val filters: List<FilePickerFilter> = emptyList(),
    val onResult: (File?) -> Unit,
)

internal sealed interface NativeDialogOutcome {
    data class Selected(val file: File) : NativeDialogOutcome
    data object Cancelled : NativeDialogOutcome
    data object Unavailable : NativeDialogOutcome
}

/**
 * Cross-platform file/folder picker that completely eliminates Java Swing/AWT
 * (`JFileChooser` / `FileDialog`).
 *
 * Strategy:
 * 1. Invokes the native OS dialog:
 *    - Android: Storage Access Framework (SAF) ActivityResult delegate
 *    - Windows: PowerShell WinForms/Explorer native dialogs (OpenFileDialog / SaveFileDialog / FolderBrowserDialog)
 *    - Linux: `zenity` (GTK native) or `kdialog` (KDE Plasma native)
 *    - macOS: `osascript` native Finder dialogs
 * 2. If no native OS dialog tool is installed or the OS dialog fails to launch,
 *    seamlessly falls back to the themed in-app `InAppFilePickerDialog` hosted via [FilePickerController].
 */
object FilePickerController {

    private val _activeRequest = MutableStateFlow<FilePickerRequest?>(null)
    val activeRequest: StateFlow<FilePickerRequest?> = _activeRequest.asStateFlow()

    /**
     * Picks a file or directory. Runs native dialog probe on [Dispatchers.IO] and falls back
     * to the custom in-app modal dialog whenever native dialogs are unavailable.
     */
    suspend fun pick(
        mode: FilePickerMode,
        title: String,
        initialDirectory: File = defaultStartDirectory(),
        defaultFileName: String? = null,
        filters: List<FilePickerFilter> = emptyList(),
        forceInAppFallback: Boolean = false,
    ): File? {
        val startDir = initialDirectory.takeIf { it.exists() && it.isDirectory } ?: defaultStartDirectory()
        if (!forceInAppFallback) {
            if (platformIsAndroid()) {
                when (val result = platformPickFile(mode, title, startDir, defaultFileName, filters)) {
                    is PlatformFilePickResult.Selected -> return normalizeSaveExtension(result.file, mode, filters)
                    PlatformFilePickResult.Cancelled -> return null
                    PlatformFilePickResult.Unavailable -> Unit
                }
            } else {
                val nativeOutcome = withContext(Dispatchers.IO) {
                    runNativeOsPicker(
                        mode = mode,
                        title = title,
                        initialDirectory = startDir,
                        defaultFileName = defaultFileName,
                        filters = filters,
                    )
                }
                when (nativeOutcome) {
                    is NativeDialogOutcome.Selected -> return normalizeSaveExtension(nativeOutcome.file, mode, filters)
                    NativeDialogOutcome.Cancelled -> return null
                    NativeDialogOutcome.Unavailable -> Unit // Fall through to themed in-app browser
                }
            }
        }

        val deferred = CompletableDeferred<File?>()
        _activeRequest.value = FilePickerRequest(
            mode = mode,
            title = title,
            initialDirectory = startDir,
            defaultFileName = defaultFileName,
            filters = filters,
            onResult = { chosen ->
                _activeRequest.value = null
                deferred.complete(chosen?.let { normalizeSaveExtension(it, mode, filters) })
            },
        )
        return deferred.await()
    }

    fun dismissActive() {
        val current = _activeRequest.value ?: return
        _activeRequest.value = null
        current.onResult(null)
    }

    fun defaultStartDirectory(): File = platformDefaultFilePickerDir()

    internal fun normalizeSaveExtension(
        file: File,
        mode: FilePickerMode,
        filters: List<FilePickerFilter>,
    ): File {
        if (mode != FilePickerMode.SAVE_FILE) return file
        val preferredExt = filters.firstOrNull()?.extensions?.firstOrNull()?.trimStart('.') ?: return file
        if (preferredExt.isBlank()) return file
        val hasKnownExt = filters.any { filter ->
            filter.extensions.any { ext -> file.name.endsWith(".${ext.trimStart('.')}", ignoreCase = true) }
        }
        return if (hasKnownExt) file else File(file.parentFile ?: defaultStartDirectory(), "${file.name}.$preferredExt")
    }

    internal fun runNativeOsPicker(
        mode: FilePickerMode,
        title: String,
        initialDirectory: File,
        defaultFileName: String?,
        filters: List<FilePickerFilter>,
    ): NativeDialogOutcome {
        return when {
            LauncherPaths.isWindows -> runWindowsNativeDialog(mode, title, initialDirectory, defaultFileName, filters)
            LauncherPaths.isMac -> runMacNativeDialog(mode, title, initialDirectory, defaultFileName)
            else -> runLinuxNativeDialog(mode, title, initialDirectory, defaultFileName, filters)
        }
    }

    private fun runWindowsNativeDialog(
        mode: FilePickerMode,
        title: String,
        initialDirectory: File,
        defaultFileName: String?,
        filters: List<FilePickerFilter>,
    ): NativeDialogOutcome {
        val safeTitle = escapePs(title)
        val safeDir = escapePs(initialDirectory.absolutePath)
        val safeFile = escapePs(defaultFileName.orEmpty())
        val filterStr = escapePs(buildWindowsFilterString(filters))

        val script = when (mode) {
            FilePickerMode.OPEN_FILE -> """
                Add-Type -AssemblyName System.Windows.Forms
                [System.Windows.Forms.Application]::EnableVisualStyles()
                ${'$'}dlg = New-Object System.Windows.Forms.OpenFileDialog
                ${'$'}dlg.Title = '$safeTitle'
                ${'$'}dlg.InitialDirectory = '$safeDir'
                ${'$'}dlg.Filter = '$filterStr'
                ${'$'}dlg.RestoreDirectory = ${'$'}true
                if (${'$'}dlg.ShowDialog() -eq [System.Windows.Forms.DialogResult]::OK) {
                    Write-Output ${'$'}dlg.FileName
                    exit 0
                }
                exit 2
            """.trimIndent()

            FilePickerMode.SAVE_FILE -> """
                Add-Type -AssemblyName System.Windows.Forms
                [System.Windows.Forms.Application]::EnableVisualStyles()
                ${'$'}dlg = New-Object System.Windows.Forms.SaveFileDialog
                ${'$'}dlg.Title = '$safeTitle'
                ${'$'}dlg.InitialDirectory = '$safeDir'
                ${'$'}dlg.FileName = '$safeFile'
                ${'$'}dlg.Filter = '$filterStr'
                ${'$'}dlg.RestoreDirectory = ${'$'}true
                if (${'$'}dlg.ShowDialog() -eq [System.Windows.Forms.DialogResult]::OK) {
                    Write-Output ${'$'}dlg.FileName
                    exit 0
                }
                exit 2
            """.trimIndent()

            FilePickerMode.SELECT_DIRECTORY -> """
                Add-Type -AssemblyName System.Windows.Forms
                [System.Windows.Forms.Application]::EnableVisualStyles()
                ${'$'}dlg = New-Object System.Windows.Forms.FolderBrowserDialog
                ${'$'}dlg.Description = '$safeTitle'
                ${'$'}dlg.SelectedPath = '$safeDir'
                ${'$'}dlg.ShowNewFolderButton = ${'$'}true
                if (${'$'}dlg.ShowDialog() -eq [System.Windows.Forms.DialogResult]::OK) {
                    Write-Output ${'$'}dlg.SelectedPath
                    exit 0
                }
                exit 2
            """.trimIndent()
        }

        return executeNativeCommand(
            command = listOf("powershell.exe", "-NoProfile", "-NonInteractive", "-STA", "-Command", script),
            cancelExitCodes = setOf(2),
        )
    }

    private fun runLinuxNativeDialog(
        mode: FilePickerMode,
        title: String,
        initialDirectory: File,
        defaultFileName: String?,
        filters: List<FilePickerFilter>,
    ): NativeDialogOutcome {
        // Guard headless / missing display so we immediately show the clean in-app fallback
        val hasDisplay = !System.getenv("DISPLAY").isNullOrBlank() || !System.getenv("WAYLAND_DISPLAY").isNullOrBlank()
        if (!hasDisplay) return NativeDialogOutcome.Unavailable

        val startTarget = if (mode == FilePickerMode.SAVE_FILE && !defaultFileName.isNullOrBlank()) {
            File(initialDirectory, defaultFileName).absolutePath
        } else {
            initialDirectory.absolutePath.trimEnd('/') + "/"
        }

        if (isExecutableOnPath("zenity")) {
            val cmd = buildList {
                add("zenity")
                add("--file-selection")
                add("--title=$title")
                add("--filename=$startTarget")
                when (mode) {
                    FilePickerMode.SAVE_FILE -> {
                        add("--save")
                        add("--confirm-overwrite")
                    }
                    FilePickerMode.SELECT_DIRECTORY -> add("--directory")
                    FilePickerMode.OPEN_FILE -> Unit
                }
                if (mode != FilePickerMode.SELECT_DIRECTORY) {
                    filters.forEach { f ->
                        if (f.extensions.isNotEmpty()) {
                            val globs = f.extensions.joinToString(" ") { "*.${it.trimStart('.')}" }
                            add("--file-filter=${f.description} | $globs")
                        }
                    }
                    add("--file-filter=All Files | *")
                }
            }
            val result = executeNativeCommand(cmd, cancelExitCodes = setOf(1))
            if (result != NativeDialogOutcome.Unavailable) return result
        }

        if (isExecutableOnPath("kdialog")) {
            val filterExpr = filters.flatMap { it.extensions }
                .joinToString(" ") { "*.${it.trimStart('.')}" }
                .ifBlank { "*" }
            val cmd = when (mode) {
                FilePickerMode.OPEN_FILE -> listOf("kdialog", "--title", title, "--getopenfilename", startTarget, filterExpr)
                FilePickerMode.SAVE_FILE -> listOf("kdialog", "--title", title, "--getsavefilename", startTarget, filterExpr)
                FilePickerMode.SELECT_DIRECTORY -> listOf("kdialog", "--title", title, "--getexistingdirectory", initialDirectory.absolutePath)
            }
            val result = executeNativeCommand(cmd, cancelExitCodes = setOf(1))
            if (result != NativeDialogOutcome.Unavailable) return result
        }

        return NativeDialogOutcome.Unavailable
    }

    private fun runMacNativeDialog(
        mode: FilePickerMode,
        title: String,
        initialDirectory: File,
        defaultFileName: String?,
    ): NativeDialogOutcome {
        val safeTitle = title.replace("\"", "\\\"")
        val safeDir = initialDirectory.absolutePath.replace("\"", "\\\"")
        val safeName = defaultFileName.orEmpty().replace("\"", "\\\"")
        val script = when (mode) {
            FilePickerMode.OPEN_FILE ->
                """POSIX path of (choose file with prompt "$safeTitle" default location POSIX file "$safeDir")"""
            FilePickerMode.SAVE_FILE ->
                """POSIX path of (choose file name with prompt "$safeTitle" default name "$safeName" default location POSIX file "$safeDir")"""
            FilePickerMode.SELECT_DIRECTORY ->
                """POSIX path of (choose folder with prompt "$safeTitle" default location POSIX file "$safeDir")"""
        }
        return executeNativeCommand(
            command = listOf("osascript", "-e", script),
            cancelExitCodes = setOf(1),
        )
    }

    private fun executeNativeCommand(
        command: List<String>,
        cancelExitCodes: Set<Int>,
    ): NativeDialogOutcome {
        return try {
            val process = ProcessBuilder(command)
                .redirectErrorStream(false)
                .start()
            val stdout = process.inputStream.bufferedReader().readText().trim()
            val finished = process.waitFor(5, TimeUnit.MINUTES)
            if (!finished) {
                process.destroyForcibly()
                return NativeDialogOutcome.Unavailable
            }
            val exitCode = process.exitValue()
            when {
                exitCode == 0 && stdout.isNotBlank() -> NativeDialogOutcome.Selected(File(stdout.lines().first().trim()))
                exitCode in cancelExitCodes -> NativeDialogOutcome.Cancelled
                else -> NativeDialogOutcome.Unavailable
            }
        } catch (_: Exception) {
            NativeDialogOutcome.Unavailable
        }
    }

    internal fun buildWindowsFilterString(filters: List<FilePickerFilter>): String {
        val parts = filters.mapNotNull { filter ->
            if (filter.extensions.isEmpty()) return@mapNotNull null
            val patterns = filter.extensions.joinToString(";") { "*.${it.trimStart('.')}" }
            "${filter.description}|$patterns"
        }
        return (parts + "All Files (*.*)|*.*").joinToString("|")
    }

    private fun escapePs(raw: String): String = raw.replace("'", "''")

    private fun isExecutableOnPath(binary: String): Boolean {
        val pathEnv = System.getenv("PATH") ?: return false
        return pathEnv.split(File.pathSeparatorChar).any { dir ->
            val candidate = File(dir, binary)
            candidate.exists() && candidate.isFile && candidate.canExecute()
        }
    }
}
