package com.moddy.moddylauncher.core.updater

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.logging.LauncherActivityLogger
import java.io.File
import java.io.FileInputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/**
 * Manages the bundled standalone `autoupdater` console helper:
 * 1. On every launcher startup (when `autoupdater` is not running), compares the SHA-256 hash
 *    of the installed `autoupdater.jar` on disk against the bundled resource and replaces it
 *    atomically if missing or outdated (preserving +x permissions on Linux/macOS).
 * 2. On mandatory update completion, spawns a visible detached updater process passing
 *    absolute paths for `--archive`, `--install-dir`, `--relaunch`, `--pid`, `--log-file`, and `--sha256`.
 * 3. On Windows, generates a self-contained PowerShell runner (`run-update.ps1`) with all
 *    absolute paths embedded as escaped literals (avoiding `Start-Process` space-splitting and
 *    UAC `WorkingDirectory` reset to `System32`), shows a visible console window with live
 *    progress (keeping the window open on error), writes logs to `.ModdyLauncher/updater/update.log`,
 *    and relaunches ModdyLauncher non-elevated via `explorer.exe` after UAC elevation.
 */
object AutoUpdaterManager {

    private const val BUNDLED_JAR_RESOURCE = "autoupdater/autoupdater.jar"
    private const val BUNDLED_SHA_RESOURCE = "autoupdater/autoupdater.sha256"
    private const val INSTALLED_JAR_NAME = "autoupdater.jar"
    private const val INSTALLED_SHA_NAME = "autoupdater.sha256"

    /**
     * Ensures the installed `autoupdater.jar` in [updaterDir] matches the bundled SHA-256.
     * Safe to invoke on every startup when `autoupdater` is not running.
     */
    fun syncBundledUpdater(updaterDir: File = LauncherPaths.updaterDir): File? {
        return runCatching {
            updaterDir.mkdirs()
            val bundledSha = readResourceText(BUNDLED_SHA_RESOURCE)?.trim()?.lowercase()
                ?: return null
            val installedJar = File(updaterDir, INSTALLED_JAR_NAME)
            val installedShaFile = File(updaterDir, INSTALLED_SHA_NAME)

            val currentSha = if (installedJar.isFile && installedJar.length() > 0L) {
                sha256Hex(installedJar)
            } else {
                null
            }

            if (currentSha.equals(bundledSha, ignoreCase = true) && installedShaFile.isFile) {
                return installedJar
            }

            val stream = openResourceStream(BUNDLED_JAR_RESOURCE) ?: return null
            val tmp = File(updaterDir, "$INSTALLED_JAR_NAME.tmp")
            stream.use { input ->
                tmp.outputStream().buffered().use { output -> input.copyTo(output) }
            }
            try {
                Files.move(tmp.toPath(), installedJar.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: Exception) {
                Files.move(tmp.toPath(), installedJar.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
            installedShaFile.writeText(bundledSha, Charsets.UTF_8)

            LauncherActivityLogger.info(
                "UPDATER",
                "Synced bundled autoupdater.jar (sha256=${bundledSha.take(12)}...) -> ${installedJar.absolutePath}",
            )
            installedJar
        }.onFailure { err ->
            LauncherActivityLogger.warn("UPDATER", "Failed to sync bundled autoupdater: ${err.message}")
        }.getOrNull()
    }

    /**
     * Spawns the standalone `autoupdater` helper as a detached process for a portable archive.
     * Returns `true` if the updater process was started successfully (caller should exit immediately).
     */
    fun launchDetachedUpdater(
        archiveFile: File,
        updaterDir: File = LauncherPaths.updaterDir,
        logFile: File = LauncherPaths.updaterLogFile,
    ): Boolean {
        require(archiveFile.exists() && archiveFile.isFile && archiveFile.length() > 0L) {
            "Downloaded update archive is missing or empty: ${archiveFile.absolutePath}"
        }

        updaterDir.mkdirs()
        logFile.parentFile?.mkdirs()

        val updaterJar = syncBundledUpdater(updaterDir)
            ?: File(updaterDir, INSTALLED_JAR_NAME).takeIf { it.isFile && it.length() > 0L }

        val javaExe = resolveJavaExecutableOrNull()
        val (installDir, relaunchExe) = resolveInstallDirAndExecutable()
        val currentPid = ProcessHandle.current().pid()
        val archiveSha256 = sha256Hex(archiveFile)

        if (LauncherPaths.isWindows) {
            val needsElevation = !canWriteToDirectory(installDir)
            val runnerScript = writeWindowsUpdateRunnerScript(
                updaterDir = updaterDir,
                archiveFile = archiveFile.canonicalFile,
                installDir = installDir.canonicalFile,
                relaunchExe = relaunchExe.canonicalFile,
                parentPid = currentPid,
                logFile = logFile.canonicalFile,
                expectedSha256 = archiveSha256,
                javaExe = javaExe?.canonicalFile,
                updaterJar = updaterJar?.canonicalFile,
                isElevated = needsElevation,
            )

            LauncherActivityLogger.info(
                "UPDATER",
                "Spawning visible Windows autoupdater (${runnerScript.absolutePath}) for ${archiveFile.name} " +
                    "(pid=$currentPid, installDir=${installDir.canonicalPath}, javaExe=${javaExe?.absolutePath ?: "native-ps"}, elevated=$needsElevation)",
            )

            launchWindowsVisibleRunner(
                updaterDir = updaterDir,
                runnerScript = runnerScript,
                elevated = needsElevation,
            )
            return true
        }

        // Linux / macOS: self-contained runner that executes as the normal user and elevates
        // ONLY the file-apply step (pkexec on Linux, osascript on macOS) when installDir is read-only.
        val needsElevation = !canWriteToDirectory(installDir)
        val (runScript, _) = writeUnixUpdateScripts(
            updaterDir = updaterDir,
            archiveFile = archiveFile.canonicalFile,
            installDir = installDir.canonicalFile,
            relaunchExe = relaunchExe.canonicalFile,
            parentPid = currentPid,
            logFile = logFile.canonicalFile,
            expectedSha256 = archiveSha256,
            javaExe = javaExe?.canonicalFile,
            updaterJar = updaterJar?.canonicalFile,
            isMac = LauncherPaths.isMac,
            needsElevation = needsElevation,
        )

        LauncherActivityLogger.info(
            "UPDATER",
            "Spawning Unix autoupdater (${runScript.absolutePath}) for ${archiveFile.name} " +
                "(pid=$currentPid, installDir=${installDir.canonicalPath}, javaExe=${javaExe?.absolutePath ?: "native-sh"}, elevated=$needsElevation)",
        )

        launchUnixVisibleRunner(
            updaterDir = updaterDir,
            runScript = runScript,
            isMac = LauncherPaths.isMac,
        )
        return true
    }

    fun isPortableArchive(file: File): Boolean {
        val lower = file.name.lowercase()
        return lower.endsWith(".zip") || lower.endsWith(".tar.gz") || lower.endsWith(".tgz")
    }

    /**
     * Dynamically resolves an existing Java executable (`java.exe`/`javaw.exe`/`java`).
     * Prefers `java.exe` on Windows so console output is visible in the updater window.
     * Returns `null` if none exists on disk (e.g. a `jpackage` install whose bundled runtime
     * stripped `bin/java(w).exe` on a machine without a separate JDK/JRE).
     */
    internal fun resolveJavaExecutableOrNull(
        currentProcessCmd: String? = runCatching { ProcessHandle.current().info().command().orElse(null) }.getOrNull(),
        javaHomeProp: String? = System.getProperty("java.home"),
        managedJreDir: File = LauncherPaths.javaJRE,
        envJavaHome: String? = System.getenv("JAVA_HOME"),
        envPath: String? = System.getenv("PATH"),
        isWindows: Boolean = LauncherPaths.isWindows,
        isMac: Boolean = LauncherPaths.isMac,
    ): File? {
        // 1. Current process command if it is already a java/javaw binary
        currentProcessCmd?.takeIf { it.isNotBlank() }?.let(::File)?.let { cmdFile ->
            val lower = cmdFile.name.lowercase()
            if (cmdFile.isFile && (lower == "java" || lower == "java.exe" || lower == "javaw" || lower == "javaw.exe")) {
                // On Windows, prefer sibling java.exe if current process is javaw.exe so console output is visible
                if (isWindows && lower == "javaw.exe") {
                    val consoleJava = File(cmdFile.parentFile, "java.exe")
                    if (consoleJava.isFile) return consoleJava
                }
                return cmdFile
            }
        }

        // 2. Current JVM's java.home (verifying the binary actually exists)
        javaHomeProp?.takeIf { it.isNotBlank() }?.let { home ->
            findExistingJavaInHome(File(home), isWindows, isMac)?.let { return it }
        }

        // 3. Managed JREs downloaded by ModdyLauncher (prefer newest major version)
        if (managedJreDir.isDirectory) {
            val jreDirs = managedJreDir.listFiles()
                ?.filter { it.isDirectory }
                ?.sortedByDescending { dir ->
                    dir.name.substringBefore('-').toIntOrNull() ?: 0
                }
                .orEmpty()
            for (dir in jreDirs) {
                findExistingJavaInHome(dir, isWindows, isMac)?.let { return it }
            }
        }

        // 4. System JAVA_HOME environment variable
        envJavaHome?.takeIf { it.isNotBlank() }?.let { home ->
            findExistingJavaInHome(File(home), isWindows, isMac)?.let { return it }
        }

        // 5. System PATH scan
        if (!envPath.isNullOrBlank()) {
            val names = if (isWindows) listOf("java.exe", "javaw.exe") else listOf("java")
            for (entry in envPath.split(File.pathSeparatorChar)) {
                val trimmed = entry.trim().trim('"')
                if (trimmed.isBlank()) continue
                val dir = File(trimmed)
                if (!dir.isDirectory) continue
                for (name in names) {
                    val candidate = File(dir, name)
                    if (candidate.isFile) return candidate
                }
            }
        }

        return null
    }

    private fun findExistingJavaInHome(jreRoot: File, isWindows: Boolean, isMac: Boolean): File? {
        if (!jreRoot.isDirectory) return null
        val candidates = when {
            isWindows -> listOf(
                jreRoot.resolve("bin").resolve("java.exe"),
                jreRoot.resolve("bin").resolve("javaw.exe"),
            )
            isMac -> listOf(
                jreRoot.resolve("Contents").resolve("Home").resolve("bin").resolve("java"),
                jreRoot.resolve("bin").resolve("java"),
            )
            else -> listOf(
                jreRoot.resolve("bin").resolve("java"),
            )
        }
        return candidates.firstOrNull { it.isFile }
    }

    internal fun canWriteToDirectory(dir: File): Boolean {
        val existing = generateSequence(dir) { it.parentFile }.firstOrNull { it.exists() } ?: return false
        if (!existing.isDirectory) return false
        return runCatching {
            val probe = File(existing, ".moddy-write-probe-${System.nanoTime()}.tmp")
            val created = probe.createNewFile()
            if (created) {
                probe.delete()
            }
            created
        }.getOrDefault(false)
    }

    private fun resolvePowerShellExecutable(): String {
        val sysRoot = System.getenv("SystemRoot") ?: "C:\\Windows"
        val full = File(sysRoot, "System32\\WindowsPowerShell\\v1.0\\powershell.exe")
        return if (full.isFile) full.absolutePath else "powershell.exe"
    }

    /**
     * Launches the self-contained Windows PowerShell runner in a **visible** console window.
     * Passes a single properly-quoted `-ArgumentList` string so paths with spaces never break
     * across UAC elevation (`Start-Process -Verb RunAs`).
     */
    private fun launchWindowsVisibleRunner(
        updaterDir: File,
        runnerScript: File,
        elevated: Boolean,
    ) {
        val psExe = resolvePowerShellExecutable()
        val launcherScript = File(updaterDir, "launch-updater.ps1")
        val verbClause = if (elevated) " -Verb RunAs" else ""
        val content = buildString {
            appendLine("\$ErrorActionPreference = 'Stop'")
            appendLine("\$psExe = '${psSingleQuoteEscape(psExe)}'")
            appendLine("\$runner = '${psSingleQuoteEscape(runnerScript.canonicalPath)}'")
            appendLine("\$argString = '-NoProfile -ExecutionPolicy Bypass -File \"' + \$runner + '\"'")
            appendLine("Start-Process -FilePath \$psExe -ArgumentList \$argString$verbClause -WindowStyle Normal")
        }
        launcherScript.writeText(content, Charsets.UTF_8)

        ProcessBuilder(
            psExe,
            "-NoProfile",
            "-NonInteractive",
            "-ExecutionPolicy",
            "Bypass",
            "-WindowStyle",
            "Hidden",
            "-File",
            launcherScript.canonicalPath,
        )
            .directory(updaterDir)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
    }

    private fun psSingleQuoteEscape(value: String): String = value.replace("'", "''")

    /**
     * Generates a self-contained visible Windows PowerShell update runner (`run-update.ps1`)
     * with all absolute paths embedded directly as escaped literals.
     *
     * This prevents:
     * - Argument splitting on spaces (e.g. `C:\Program Files\ModdyLauncher`) across UAC.
     * - `WorkingDirectory` resetting to `C:\Windows\System32` after UAC (`Set-Location` resets it).
     * - Silent failures (prints clear step-by-step progress, logs to `update.log`, and pauses on error).
     */
    internal fun writeWindowsUpdateRunnerScript(
        updaterDir: File,
        archiveFile: File,
        installDir: File,
        relaunchExe: File,
        parentPid: Long,
        logFile: File,
        expectedSha256: String,
        javaExe: File? = null,
        updaterJar: File? = null,
        isElevated: Boolean = false,
        skipRelaunch: Boolean = false,
        pauseOnError: Boolean = true,
    ): File {
        updaterDir.mkdirs()
        val script = File(updaterDir, "run-update.ps1")
        val content = buildString {
            appendLine("\$ErrorActionPreference = 'Stop'")
            appendLine("try { [Console]::OutputEncoding = [System.Text.Encoding]::UTF8 } catch {}")
            appendLine("try { \$Host.UI.RawUI.WindowTitle = 'ModdyLauncher AutoUpdater' } catch {}")
            appendLine()
            appendLine("\$UpdaterDir     = '${psSingleQuoteEscape(updaterDir.canonicalPath)}'")
            appendLine("\$Archive        = '${psSingleQuoteEscape(archiveFile.canonicalPath)}'")
            appendLine("\$InstallDir     = '${psSingleQuoteEscape(installDir.canonicalPath)}'")
            appendLine("\$Relaunch       = '${psSingleQuoteEscape(relaunchExe.canonicalPath)}'")
            appendLine("\$ParentPid      = $parentPid")
            appendLine("\$LogFile        = '${psSingleQuoteEscape(logFile.canonicalPath)}'")
            appendLine("\$ExpectedSha256 = '${psSingleQuoteEscape(expectedSha256)}'")
            appendLine("\$JavaExe        = '${psSingleQuoteEscape(javaExe?.canonicalPath.orEmpty())}'")
            appendLine("\$UpdaterJar     = '${psSingleQuoteEscape(updaterJar?.canonicalPath.orEmpty())}'")
            appendLine("\$IsElevated     = \$${if (isElevated) "true" else "false"}")
            appendLine("\$SkipRelaunch   = \$${if (skipRelaunch) "true" else "false"}")
            appendLine("\$PauseOnError   = \$${if (pauseOnError) "true" else "false"}")
            appendLine()
            appendLine(WINDOWS_RUNNER_BODY_PS1)
        }
        script.writeText(content, Charsets.UTF_8)
        return script
    }

    private fun shSingleQuoteEscape(value: String): String = value.replace("'", "'\"'\"'")

    /**
     * Generates a pair of self-contained Unix POSIX `sh` scripts (`run-update.sh` and `apply-update.sh`)
     * for Linux and macOS:
     * - `run-update.sh` ALWAYS runs as the original non-root user: waits for the launcher PID,
     *   invokes `apply-update.sh` (elevating ONLY `apply-update.sh` via `pkexec` on Linux or
     *   `osascript ... with administrator privileges` on macOS when `needsElevation` is true),
     *   pauses on error if running in a terminal, and relaunches ModdyLauncher as the normal user
     *   (never as `root`, and using `open` for `.app` bundles on macOS).
     * - `apply-update.sh` runs `java -jar autoupdater.jar --skip-relaunch` when Java is available,
     *   or falls back to native POSIX `tar`/`unzip` + `.app`-aware unwrap + `cp -Rp` + `chmod +x`
     *   + macOS `xattr -dr com.apple.quarantine`.
     */
    internal fun writeUnixUpdateScripts(
        updaterDir: File,
        archiveFile: File,
        installDir: File,
        relaunchExe: File,
        parentPid: Long,
        logFile: File,
        expectedSha256: String,
        javaExe: File? = null,
        updaterJar: File? = null,
        isMac: Boolean = LauncherPaths.isMac,
        needsElevation: Boolean = false,
        skipRelaunch: Boolean = false,
    ): Pair<File, File> {
        updaterDir.mkdirs()
        val applyScript = File(updaterDir, "apply-update.sh")
        val runScript = File(updaterDir, "run-update.sh")

        val applyContent = buildString {
            appendLine("#!/usr/bin/env sh")
            appendLine("set -eu")
            appendLine()
            appendLine("UPDATER_DIR='${shSingleQuoteEscape(updaterDir.canonicalPath)}'")
            appendLine("ARCHIVE='${shSingleQuoteEscape(archiveFile.canonicalPath)}'")
            appendLine("INSTALL_DIR='${shSingleQuoteEscape(installDir.canonicalPath)}'")
            appendLine("RELAUNCH='${shSingleQuoteEscape(relaunchExe.canonicalPath)}'")
            appendLine("LOG_FILE='${shSingleQuoteEscape(logFile.canonicalPath)}'")
            appendLine("EXPECTED_SHA256='${shSingleQuoteEscape(expectedSha256)}'")
            appendLine("JAVA_EXE='${shSingleQuoteEscape(javaExe?.canonicalPath.orEmpty())}'")
            appendLine("UPDATER_JAR='${shSingleQuoteEscape(updaterJar?.canonicalPath.orEmpty())}'")
            appendLine("IS_MAC=${if (isMac) "1" else "0"}")
            appendLine()
            appendLine(UNIX_APPLY_BODY_SH)
        }
        applyScript.writeText(applyContent, Charsets.UTF_8)
        applyScript.setExecutable(true, false)

        val runContent = buildString {
            appendLine("#!/usr/bin/env sh")
            appendLine("set -u")
            appendLine()
            appendLine("UPDATER_DIR='${shSingleQuoteEscape(updaterDir.canonicalPath)}'")
            appendLine("APPLY_SCRIPT='${shSingleQuoteEscape(applyScript.canonicalPath)}'")
            appendLine("INSTALL_DIR='${shSingleQuoteEscape(installDir.canonicalPath)}'")
            appendLine("RELAUNCH='${shSingleQuoteEscape(relaunchExe.canonicalPath)}'")
            appendLine("PARENT_PID=$parentPid")
            appendLine("LOG_FILE='${shSingleQuoteEscape(logFile.canonicalPath)}'")
            appendLine("IS_MAC=${if (isMac) "1" else "0"}")
            appendLine("NEEDS_ELEVATION=${if (needsElevation) "1" else "0"}")
            appendLine("SKIP_RELAUNCH=${if (skipRelaunch) "1" else "0"}")
            appendLine()
            appendLine(UNIX_RUNNER_BODY_SH)
        }
        runScript.writeText(runContent, Charsets.UTF_8)
        runScript.setExecutable(true, false)

        return runScript to applyScript
    }

    private fun launchUnixVisibleRunner(
        updaterDir: File,
        runScript: File,
        isMac: Boolean,
    ) {
        val scriptPath = runScript.canonicalPath
        if (isMac) {
            val startedInTerminal = runCatching {
                ProcessBuilder("open", "-a", "Terminal", scriptPath)
                    .directory(updaterDir)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start()
            }.isSuccess
            if (startedInTerminal) return
        } else {
            val terminalCmd = findLinuxTerminalCommand(scriptPath)
            if (terminalCmd != null) {
                val started = runCatching {
                    ProcessBuilder(terminalCmd)
                        .directory(updaterDir)
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                        .redirectError(ProcessBuilder.Redirect.DISCARD)
                        .start()
                }.isSuccess
                if (started) return
            }
        }

        // Headless / no-terminal fallback (still logs everything to .ModdyLauncher/updater/update.log)
        ProcessBuilder("/bin/sh", scriptPath)
            .directory(updaterDir)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
    }

    private fun findLinuxTerminalCommand(scriptPath: String): List<String>? {
        val pathDirs = System.getenv("PATH").orEmpty()
            .split(File.pathSeparatorChar)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .map(::File)
            .filter { it.isDirectory }

        fun findOnPath(name: String): String? =
            pathDirs.firstNotNullOfOrNull { dir ->
                File(dir, name).takeIf { it.isFile && it.canExecute() }?.absolutePath
            }

        findOnPath("x-terminal-emulator")?.let { return listOf(it, "-e", "/bin/sh", scriptPath) }
        findOnPath("gnome-terminal")?.let { return listOf(it, "--", "/bin/sh", scriptPath) }
        findOnPath("konsole")?.let { return listOf(it, "-e", "/bin/sh", scriptPath) }
        findOnPath("xfce4-terminal")?.let { return listOf(it, "-x", "/bin/sh", scriptPath) }
        findOnPath("xterm")?.let { return listOf(it, "-T", "ModdyLauncher AutoUpdater", "-e", "/bin/sh", scriptPath) }
        return null
    }

    /**
     * Resolves the current launcher installation root directory and the executable binary to relaunch.
     */
    internal fun resolveInstallDirAndExecutable(): Pair<File, File> {
        val processCmd = runCatching { ProcessHandle.current().info().command().orElse(null) }
            .getOrNull()
            ?.let(::File)
            ?.takeIf { it.exists() && it.isFile }

        if (processCmd != null && !processCmd.name.lowercase().startsWith("java")) {
            val parent = processCmd.parentFile ?: LauncherPaths.launcher
            // Packaged jpackage layout on Linux/macOS puts binary in `<root>/bin/ModdyLauncher` or `Contents/MacOS/ModdyLauncher`
            val installRoot = when {
                parent.name.equals("bin", ignoreCase = true) && parent.parentFile != null -> parent.parentFile
                parent.name.equals("MacOS", ignoreCase = true) && parent.parentFile?.parentFile != null -> parent.parentFile.parentFile
                else -> parent
            }
            return installRoot to processCmd
        }

        // Dev / JAR fallback
        val codeDir = runCatching {
            File(AutoUpdaterManager::class.java.protectionDomain.codeSource.location.toURI()).parentFile
        }.getOrNull() ?: LauncherPaths.launcher
        val fallbackExe = processCmd ?: resolveJavaExecutableOrNull() ?: File(codeDir, "ModdyLauncher")
        return codeDir to fallbackExe
    }

    private fun openResourceStream(path: String) =
        Thread.currentThread().contextClassLoader?.getResourceAsStream(path)
            ?: AutoUpdaterManager::class.java.classLoader?.getResourceAsStream(path)
            ?: ClassLoader.getSystemResourceAsStream(path)

    private fun readResourceText(path: String): String? =
        openResourceStream(path)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }

    fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).buffered().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private val WINDOWS_RUNNER_BODY_PS1 = """
        function Write-Log([string]${'$'}level, [string]${'$'}msg, [ConsoleColor]${'$'}color = [ConsoleColor]::Gray) {
            ${'$'}line = "[{0}] [{1}] {2}" -f ([DateTime]::UtcNow.ToString("o")), ${'$'}level, ${'$'}msg
            try {
                Write-Host ${'$'}msg -ForegroundColor ${'$'}color
            } catch {
                Write-Output ${'$'}msg
            }
            if (-not [string]::IsNullOrWhiteSpace(${'$'}LogFile)) {
                try {
                    ${'$'}logParent = Split-Path -Parent ${'$'}LogFile
                    if (-not [string]::IsNullOrWhiteSpace(${'$'}logParent)) {
                        New-Item -ItemType Directory -Force -Path ${'$'}logParent | Out-Null
                    }
                    Add-Content -LiteralPath ${'$'}LogFile -Value ${'$'}line -Encoding UTF8
                } catch {}
            }
        }

        ${'$'}protected = @(
            'profiles','settings.json','accounts.json','instance_stats.json','languages',
            'cache','icons','skins','logs','meta','jre','updates','updater',
            '.offline_bypass','.instance.lock','.instance.port'
        )

        ${'$'}stagingDir = ${'$'}null

        Write-Host ""
        Write-Host "==================================================" -ForegroundColor DarkYellow
        Write-Host "           ModdyLauncher AutoUpdater              " -ForegroundColor Yellow
        Write-Host "==================================================" -ForegroundColor DarkYellow
        Write-Host ""

        try {
            if (Test-Path -LiteralPath ${'$'}UpdaterDir -PathType Container) {
                Set-Location -LiteralPath ${'$'}UpdaterDir
            }

            Write-Log "INFO" "Iniciando actualizacion de ModdyLauncher..." ([ConsoleColor]::Cyan)
            Write-Log "INFO" "Archivo: ${'$'}Archive" ([ConsoleColor]::DarkGray)
            Write-Log "INFO" "Destino: ${'$'}InstallDir" ([ConsoleColor]::DarkGray)
            Write-Log "INFO" "Log:     ${'$'}LogFile" ([ConsoleColor]::DarkGray)

            if (-not (Test-Path -LiteralPath ${'$'}Archive -PathType Leaf)) {
                throw "No se encontro el archivo de actualizacion: ${'$'}Archive"
            }
            if ((Get-Item -LiteralPath ${'$'}Archive).Length -le 0) {
                throw "El archivo de actualizacion esta vacio: ${'$'}Archive"
            }

            if (${'$'}ParentPid -gt 0) {
                Write-Log "INFO" "Esperando a que se cierre ModdyLauncher (PID ${'$'}ParentPid)..." ([ConsoleColor]::Yellow)
                ${'$'}deadline = [DateTime]::UtcNow.AddSeconds(30)
                while ([DateTime]::UtcNow -lt ${'$'}deadline) {
                    ${'$'}proc = Get-Process -Id ${'$'}ParentPid -ErrorAction SilentlyContinue
                    if (${'$'}null -eq ${'$'}proc) { break }
                    Start-Sleep -Milliseconds 250
                }
                Start-Sleep -Milliseconds 1000
                Write-Log "INFO" "ModdyLauncher cerrado correctamente." ([ConsoleColor]::Green)
            }

            ${'$'}useJavaUpdater = (
                -not [string]::IsNullOrWhiteSpace(${'$'}JavaExe) -and
                -not [string]::IsNullOrWhiteSpace(${'$'}UpdaterJar) -and
                (Test-Path -LiteralPath ${'$'}JavaExe -PathType Leaf) -and
                (Test-Path -LiteralPath ${'$'}UpdaterJar -PathType Leaf) -and
                (-not ${'$'}JavaExe.EndsWith('javaw.exe', [StringComparison]::OrdinalIgnoreCase))
            )

            if (${'$'}useJavaUpdater) {
                Write-Log "INFO" "Ejecutando instalador de actualizacion (autoupdater.jar)..." ([ConsoleColor]::Cyan)
                & ${'$'}JavaExe `
                    '-Dfile.encoding=UTF-8' `
                    '-jar' ${'$'}UpdaterJar `
                    '--archive' ${'$'}Archive `
                    '--install-dir' ${'$'}InstallDir `
                    '--relaunch' ${'$'}Relaunch `
                    '--pid' "${'$'}ParentPid" `
                    '--log-file' ${'$'}LogFile `
                    '--sha256' ${'$'}ExpectedSha256 `
                    '--skip-relaunch'
                if (${'$'}LASTEXITCODE -ne 0) {
                    throw "autoupdater.jar termino con codigo de error ${'$'}LASTEXITCODE. Revisa el log en: ${'$'}LogFile"
                }
            } else {
                if (-not [string]::IsNullOrWhiteSpace(${'$'}ExpectedSha256)) {
                    Write-Log "INFO" "Verificando integridad SHA-256 del paquete..." ([ConsoleColor]::Cyan)
                    ${'$'}actual = (Get-FileHash -LiteralPath ${'$'}Archive -Algorithm SHA256).Hash.ToLowerInvariant()
                    if (${'$'}actual -ne ${'$'}ExpectedSha256.Trim().ToLowerInvariant()) {
                        throw "Error de integridad SHA-256. Esperado=${'$'}ExpectedSha256, Actual=${'$'}actual"
                    }
                    Write-Log "INFO" "Integridad SHA-256 verificada." ([ConsoleColor]::Green)
                }

                ${'$'}archiveParent = Split-Path -Parent ${'$'}Archive
                if ([string]::IsNullOrWhiteSpace(${'$'}archiveParent)) { ${'$'}archiveParent = ${'$'}InstallDir }
                ${'$'}stagingDir = Join-Path ${'$'}archiveParent (".moddy-update-staging-" + [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds())
                New-Item -ItemType Directory -Force -Path ${'$'}stagingDir | Out-Null

                Write-Log "INFO" "Extrayendo nueva version..." ([ConsoleColor]::Cyan)
                Add-Type -AssemblyName System.IO.Compression.FileSystem
                [System.IO.Compression.ZipFile]::ExtractToDirectory(${'$'}Archive, ${'$'}stagingDir)

                ${'$'}children = @(Get-ChildItem -LiteralPath ${'$'}stagingDir -Force | Where-Object { ${'$'}_.Name -ne '__MACOSX' })
                if (${'$'}children.Count -eq 1 -and ${'$'}children[0].PSIsContainer -and -not ${'$'}children[0].Name.EndsWith('.app', [StringComparison]::OrdinalIgnoreCase)) {
                    ${'$'}payloadRoot = ${'$'}children[0].FullName
                } else {
                    ${'$'}payloadRoot = ${'$'}stagingDir
                }

                Write-Log "INFO" "Instalando archivos en ${'$'}InstallDir..." ([ConsoleColor]::Cyan)
                New-Item -ItemType Directory -Force -Path ${'$'}InstallDir | Out-Null
                ${'$'}copied = 0
                ${'$'}files = Get-ChildItem -LiteralPath ${'$'}payloadRoot -Recurse -File -Force
                foreach (${'$'}src in ${'$'}files) {
                    ${'$'}rel = ${'$'}src.FullName.Substring(${'$'}payloadRoot.Length).TrimStart('\', '/')
                    ${'$'}topLevel = (${'$'}rel -split '[/\\]')[0].ToLowerInvariant()
                    if (${'$'}protected -contains ${'$'}topLevel) {
                        Write-Log "INFO" "Conservando datos de usuario: ${'$'}rel" ([ConsoleColor]::DarkGray)
                        continue
                    }
                    ${'$'}target = Join-Path ${'$'}InstallDir ${'$'}rel
                    ${'$'}targetDir = Split-Path -Parent ${'$'}target
                    if (-not [string]::IsNullOrWhiteSpace(${'$'}targetDir)) {
                        New-Item -ItemType Directory -Force -Path ${'$'}targetDir | Out-Null
                    }
                    ${'$'}ok = ${'$'}false
                    ${'$'}lastErr = ${'$'}null
                    for (${'$'}attempt = 1; ${'$'}attempt -le 12; ${'$'}attempt++) {
                        try {
                            [System.IO.File]::Copy(${'$'}src.FullName, ${'$'}target, ${'$'}true)
                            ${'$'}ok = ${'$'}true
                            break
                        } catch {
                            ${'$'}lastErr = ${'$'}_
                            Start-Sleep -Milliseconds (350 * [Math]::Min(${'$'}attempt, 4))
                        }
                    }
                    if (-not ${'$'}ok) { throw ${'$'}lastErr }
                    ${'$'}copied++
                }
                Write-Log "INFO" "Se actualizaron ${'$'}copied archivo(s) correctamente." ([ConsoleColor]::Green)

                for (${'$'}i = 0; ${'$'}i -lt 6; ${'$'}i++) {
                    if (-not (Test-Path -LiteralPath ${'$'}Archive)) { break }
                    try { Remove-Item -LiteralPath ${'$'}Archive -Force -ErrorAction Stop; break } catch { Start-Sleep -Milliseconds 250 }
                }
                Remove-Item -LiteralPath ${'$'}stagingDir -Recurse -Force -ErrorAction SilentlyContinue
                ${'$'}stagingDir = ${'$'}null
            }

            Write-Log "INFO" "=== Update completed successfully ===" ([ConsoleColor]::Green)

            if (-not ${'$'}SkipRelaunch -and -not [string]::IsNullOrWhiteSpace(${'$'}Relaunch) -and (Test-Path -LiteralPath ${'$'}Relaunch -PathType Leaf)) {
                Write-Log "INFO" "Actualizacion completada. Iniciando ModdyLauncher..." ([ConsoleColor]::Green)
                if (${'$'}IsElevated) {
                    # Delegate launch to desktop explorer.exe so ModdyLauncher starts without admin elevation
                    Start-Process -FilePath 'explorer.exe' -ArgumentList ('"' + ${'$'}Relaunch + '"')
                } else {
                    Start-Process -FilePath ${'$'}Relaunch -WorkingDirectory ${'$'}InstallDir
                }
                Start-Sleep -Seconds 2
            }

            exit 0
        } catch {
            Write-Log "ERROR" ("ERROR durante la actualizacion: " + ${'$'}_.Exception.Message) ([ConsoleColor]::Red)
            if (${'$'}null -ne ${'$'}stagingDir) {
                Remove-Item -LiteralPath ${'$'}stagingDir -Recurse -Force -ErrorAction SilentlyContinue
            }
            Write-Host ""
            Write-Host "Revisa el registro completo en: ${'$'}LogFile" -ForegroundColor Yellow
            if (${'$'}PauseOnError) {
                Write-Host ""
                try { Read-Host "Presiona ENTER para cerrar esta ventana" | Out-Null } catch {}
            }
            exit 1
        }
    """.trimIndent() + "\n"

    private val UNIX_APPLY_BODY_SH = """
        log() {
            mkdir -p "${'$'}(dirname "${'$'}LOG_FILE")" 2>/dev/null || true
            printf '[%s] [%s] %s\n' "${'$'}(date -u +%Y-%m-%dT%H:%M:%SZ)" "${'$'}1" "${'$'}2" | tee -a "${'$'}LOG_FILE" 2>/dev/null || true
        }

        [ -d "${'$'}UPDATER_DIR" ] && cd "${'$'}UPDATER_DIR"

        if [ ! -f "${'$'}ARCHIVE" ] || [ ! -s "${'$'}ARCHIVE" ]; then
            log ERROR "No se encontro el archivo de actualizacion o esta vacio: ${'$'}ARCHIVE"
            exit 1
        fi

        if [ -n "${'$'}JAVA_EXE" ] && [ -x "${'$'}JAVA_EXE" ] && [ -n "${'$'}UPDATER_JAR" ] && [ -f "${'$'}UPDATER_JAR" ]; then
            log INFO "Ejecutando instalador de actualizacion (autoupdater.jar)..."
            "${'$'}JAVA_EXE" -Dfile.encoding=UTF-8 -jar "${'$'}UPDATER_JAR" \
                --archive "${'$'}ARCHIVE" \
                --install-dir "${'$'}INSTALL_DIR" \
                --relaunch "${'$'}RELAUNCH" \
                --pid "-1" \
                --log-file "${'$'}LOG_FILE" \
                --sha256 "${'$'}EXPECTED_SHA256" \
                --skip-relaunch
            exit 0
        fi

        log INFO "Aplicando actualizacion mediante script nativo Unix..."

        if [ -n "${'$'}EXPECTED_SHA256" ]; then
            log INFO "Verificando integridad SHA-256 del paquete..."
            ACTUAL=""
            if command -v sha256sum >/dev/null 2>&1; then
                ACTUAL="${'$'}(sha256sum "${'$'}ARCHIVE" | awk '{print tolower(${'$'}1)}')"
            elif command -v shasum >/dev/null 2>&1; then
                ACTUAL="${'$'}(shasum -a 256 "${'$'}ARCHIVE" | awk '{print tolower(${'$'}1)}')"
            fi
            if [ -n "${'$'}ACTUAL" ] && [ "${'$'}ACTUAL" != "${'$'}EXPECTED_SHA256" ]; then
                log ERROR "Error de integridad SHA-256! esperado=${'$'}EXPECTED_SHA256 actual=${'$'}ACTUAL"
                exit 1
            fi
            log INFO "Integridad SHA-256 verificada."
        fi

        STAGING="${'$'}(dirname "${'$'}ARCHIVE")/.moddy-update-staging-${'$'}(date +%s)"
        mkdir -p "${'$'}STAGING"
        cleanup() { rm -rf "${'$'}STAGING" 2>/dev/null || true; }
        trap cleanup EXIT

        log INFO "Extrayendo nueva version..."
        case "${'$'}ARCHIVE" in
            *.tar.gz|*.tgz) tar -xzf "${'$'}ARCHIVE" -C "${'$'}STAGING" ;;
            *.zip) unzip -oq "${'$'}ARCHIVE" -d "${'$'}STAGING" ;;
            *) log ERROR "Formato de archivo no soportado: ${'$'}ARCHIVE"; exit 1 ;;
        esac

        PAYLOAD="${'$'}STAGING"
        ENTRIES=0
        SINGLE=""
        for entry in "${'$'}STAGING"/*; do
            [ -e "${'$'}entry" ] || continue
            base="${'$'}(basename "${'$'}entry")"
            [ "${'$'}base" = "__MACOSX" ] && continue
            ENTRIES=${'$'}((ENTRIES + 1))
            SINGLE="${'$'}entry"
        done
        if [ "${'$'}ENTRIES" -eq 1 ] && [ -d "${'$'}SINGLE" ]; then
            case "${'$'}SINGLE" in
                *.app|*.APP)
                    # Unwrap ModdyLauncher.app/ ONLY when INSTALL_DIR is already the target *.app bundle
                    case "${'$'}INSTALL_DIR" in
                        *.app|*.APP) PAYLOAD="${'$'}SINGLE" ;;
                    esac
                    ;;
                *)
                    PAYLOAD="${'$'}SINGLE"
                    ;;
            esac
        fi

        log INFO "Instalando archivos en ${'$'}INSTALL_DIR..."
        mkdir -p "${'$'}INSTALL_DIR"
        for item in "${'$'}PAYLOAD"/*; do
            [ -e "${'$'}item" ] || continue
            name="${'$'}(basename "${'$'}item")"
            case "${'$'}name" in
                profiles|settings.json|accounts.json|instance_stats.json|languages|cache|icons|skins|logs|meta|jre|updates|updater|.offline_bypass|.instance.lock|.instance.port)
                    log INFO "Conservando datos de usuario: ${'$'}name"
                    continue
                    ;;
            esac
            if cp -a "${'$'}item" "${'$'}INSTALL_DIR/" 2>/dev/null; then
                :
            else
                cp -Rp "${'$'}item" "${'$'}INSTALL_DIR/"
            fi
        done

        [ -f "${'$'}RELAUNCH" ] && chmod +x "${'$'}RELAUNCH" 2>/dev/null || true
        for bindir in "bin" "lib/runtime/bin" "Contents/MacOS" "Contents/runtime/Contents/Home/bin"; do
            if [ -d "${'$'}INSTALL_DIR/${'$'}bindir" ]; then
                for binfile in "${'$'}INSTALL_DIR/${'$'}bindir"/*; do
                    [ -f "${'$'}binfile" ] && chmod +x "${'$'}binfile" 2>/dev/null || true
                done
            fi
        done

        if [ "${'$'}IS_MAC" = "1" ] && command -v xattr >/dev/null 2>&1; then
            xattr -dr com.apple.quarantine "${'$'}INSTALL_DIR" 2>/dev/null || true
        fi

        rm -f "${'$'}ARCHIVE" 2>/dev/null || true
        log INFO "=== Update completed successfully ==="
        exit 0
    """.trimIndent() + "\n"

    private val UNIX_RUNNER_BODY_SH = """
        log() {
            mkdir -p "${'$'}(dirname "${'$'}LOG_FILE")" 2>/dev/null || true
            printf '[%s] [%s] %s\n' "${'$'}(date -u +%Y-%m-%dT%H:%M:%SZ)" "${'$'}1" "${'$'}2" | tee -a "${'$'}LOG_FILE" 2>/dev/null || true
        }

        [ -d "${'$'}UPDATER_DIR" ] && cd "${'$'}UPDATER_DIR"

        printf '\n==================================================\n'
        printf '           ModdyLauncher AutoUpdater              \n'
        printf '==================================================\n\n'

        log INFO "Iniciando actualizacion de ModdyLauncher..."
        log INFO "Destino: ${'$'}INSTALL_DIR"
        log INFO "Log:     ${'$'}LOG_FILE"

        if [ "${'$'}PARENT_PID" -gt 0 ] 2>/dev/null; then
            log INFO "Esperando a que se cierre ModdyLauncher (PID ${'$'}PARENT_PID)..."
            COUNT=0
            while kill -0 "${'$'}PARENT_PID" 2>/dev/null && [ "${'$'}COUNT" -lt 30 ]; do
                sleep 1
                COUNT=${'$'}((COUNT + 1))
            done
            sleep 1
            log INFO "ModdyLauncher cerrado correctamente."
        fi

        APPLY_STATUS=0
        if [ "${'$'}NEEDS_ELEVATION" = "1" ]; then
            log INFO "Se requieren permisos de administrador para actualizar ${'$'}INSTALL_DIR..."
            if [ "${'$'}IS_MAC" = "1" ]; then
                osascript -e "do shell script \"/bin/sh \" & quoted form of \"${'$'}APPLY_SCRIPT\" with administrator privileges" || APPLY_STATUS=${'$'}?
            elif command -v pkexec >/dev/null 2>&1; then
                pkexec /bin/sh "${'$'}APPLY_SCRIPT" || APPLY_STATUS=${'$'}?
            else
                log ERROR "No se encontro pkexec para elevar permisos en ${'$'}INSTALL_DIR."
                APPLY_STATUS=1
            fi
        else
            /bin/sh "${'$'}APPLY_SCRIPT" || APPLY_STATUS=${'$'}?
        fi

        if [ "${'$'}APPLY_STATUS" -ne 0 ]; then
            log ERROR "ERROR durante la actualizacion (codigo ${'$'}APPLY_STATUS). Revisa el log en: ${'$'}LOG_FILE"
            if [ -t 0 ]; then
                printf '\nRevisa el registro completo en: %s\n' "${'$'}LOG_FILE"
                printf 'Presiona ENTER para cerrar esta ventana...'
                read -r _ || true
            elif [ "${'$'}IS_MAC" = "1" ] && command -v osascript >/dev/null 2>&1; then
                osascript -e "display alert \"ModdyLauncher AutoUpdater\" message \"Error al actualizar (codigo ${'$'}APPLY_STATUS). Revisa el log en: ${'$'}LOG_FILE\" as critical" 2>/dev/null || true
            fi
            exit "${'$'}APPLY_STATUS"
        fi

        # Relaunch ALWAYS runs here as the original non-root user (never elevated)
        if [ "${'$'}SKIP_RELAUNCH" != "1" ]; then
            log INFO "Actualizacion completada. Iniciando ModdyLauncher..."
            if [ "${'$'}IS_MAC" = "1" ]; then
                case "${'$'}INSTALL_DIR" in
                    *.app|*.APP)
                        open -n "${'$'}INSTALL_DIR" >/dev/null 2>&1 || open "${'$'}INSTALL_DIR" >/dev/null 2>&1 || true
                        ;;
                    *)
                        [ -e "${'$'}RELAUNCH" ] && (cd "${'$'}INSTALL_DIR" && nohup "${'$'}RELAUNCH" >/dev/null 2>&1 &)
                        ;;
                esac
            else
                if [ -e "${'$'}RELAUNCH" ]; then
                    (cd "${'$'}INSTALL_DIR" && nohup "${'$'}RELAUNCH" >/dev/null 2>&1 &)
                fi
            fi
            sleep 2
        fi

        exit 0
    """.trimIndent() + "\n"
}
