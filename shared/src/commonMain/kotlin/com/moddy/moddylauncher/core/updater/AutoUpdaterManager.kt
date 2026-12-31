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
 * 2. On mandatory update completion, spawns `autoupdater` as a detached process passing
 *    `--archive`, `--install-dir`, `--relaunch`, `--pid`, `--log-file`, and `--sha256`.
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

            // Also maintain a convenient OS launcher wrapper script with +x on Unix
            writePlatformWrapper(updaterDir, installedJar)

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

        val updaterJar = syncBundledUpdater(updaterDir)
            ?: File(updaterDir, INSTALLED_JAR_NAME).takeIf { it.isFile && it.length() > 0L }
            ?: error("Bundled autoupdater.jar is unavailable.")

        val javaExe = resolveJavaExecutable()
        val (installDir, relaunchExe) = resolveInstallDirAndExecutable()
        val currentPid = ProcessHandle.current().pid()
        val archiveSha256 = sha256Hex(archiveFile)

        val command = listOf(
            javaExe.absolutePath,
            "-Dfile.encoding=UTF-8",
            "-jar",
            updaterJar.absolutePath,
            "--archive",
            archiveFile.canonicalPath,
            "--install-dir",
            installDir.canonicalPath,
            "--relaunch",
            relaunchExe.canonicalPath,
            "--pid",
            currentPid.toString(),
            "--log-file",
            logFile.canonicalPath,
            "--sha256",
            archiveSha256,
        )

        LauncherActivityLogger.info(
            "UPDATER",
            "Spawning detached autoupdater for ${archiveFile.name} (pid=$currentPid, installDir=${installDir.absolutePath})",
        )

        val nullFile = File(if (LauncherPaths.isWindows) "NUL" else "/dev/null")
        val pb = ProcessBuilder(command)
            .directory(updaterDir)
            .redirectOutput(ProcessBuilder.Redirect.to(nullFile))
            .redirectError(ProcessBuilder.Redirect.to(nullFile))
        pb.start()
        return true
    }

    fun isPortableArchive(file: File): Boolean {
        val lower = file.name.lowercase()
        return lower.endsWith(".zip") || lower.endsWith(".tar.gz") || lower.endsWith(".tgz")
    }

    private fun writePlatformWrapper(updaterDir: File, updaterJar: File) {
        if (LauncherPaths.isWindows) {
            val bat = File(updaterDir, "autoupdater.bat")
            bat.writeText(
                "@echo off\r\njava -Dfile.encoding=UTF-8 -jar \"${updaterJar.absolutePath}\" %*\r\n",
                Charsets.UTF_8,
            )
        } else {
            val sh = File(updaterDir, "autoupdater")
            sh.writeText(
                "#!/usr/bin/env sh\nexec java -Dfile.encoding=UTF-8 -jar \"${updaterJar.absolutePath}\" \"\$@\"\n",
                Charsets.UTF_8,
            )
            sh.setExecutable(true, false)
        }
    }

    private fun resolveJavaExecutable(): File {
        val javaHome = File(System.getProperty("java.home"))
        return LauncherPaths.resolveJavaExecutable(javaHome)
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
        val fallbackExe = processCmd ?: resolveJavaExecutable()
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
}
