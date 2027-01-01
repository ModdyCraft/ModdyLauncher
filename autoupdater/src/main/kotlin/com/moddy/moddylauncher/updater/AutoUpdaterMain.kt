package com.moddy.moddylauncher.updater

import java.io.File
import java.io.FileInputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.time.Instant
import java.util.zip.ZipFile
import kotlin.system.exitProcess

data class UpdaterArgs(
    val archive: File,
    val installDir: File,
    val relaunchExe: File,
    val parentPid: Long,
    val logFile: File,
    val expectedSha256: String? = null,
    val skipRelaunch: Boolean = false,
)

/**
 * Standalone JetBrains-style console auto-updater helper for ModdyLauncher.
 *
 * Flow:
 * 1. Validate downloaded update archive (exists, non-empty, optional SHA-256).
 * 2. Wait for the parent ModdyLauncher PID to exit so OS file locks are released.
 * 3. Extract the portable archive (.zip or .tar.gz) into a temporary staging folder.
 * 4. Copy staged application files into `--install-dir` while preserving all user data
 *    (`profiles/`, `settings.json`, `accounts.json`, `languages/`, `cache/`, etc.).
 * 5. Restore executable permissions (+x) on Linux/macOS binaries.
 * 6. Delete the downloaded update archive and temporary staging directory on success.
 * 7. Relaunch the updated ModdyLauncher executable and exit cleanly.
 */
object AutoUpdaterEngine {

    private val PROTECTED_TOP_LEVEL_ENTRIES = setOf(
        "profiles",
        "settings.json",
        "accounts.json",
        "instance_stats.json",
        "languages",
        "cache",
        "icons",
        "skins",
        "logs",
        "meta",
        "jre",
        "updates",
        "updater",
        ".offline_bypass",
        ".instance.lock",
        ".instance.port",
    )

    private val isWindows: Boolean = System.getProperty("os.name").lowercase().contains("win")
    private val isMac: Boolean = System.getProperty("os.name").lowercase().contains("mac")

    fun parseArgs(args: Array<String>): UpdaterArgs {
        val map = mutableMapOf<String, String>()
        var skipRelaunch = false
        var i = 0
        while (i < args.size) {
            val key = args[i]
            if (key == "--skip-relaunch") {
                skipRelaunch = true
                i++
            } else if (key.startsWith("--") && i + 1 < args.size) {
                map[key] = args[i + 1]
                i += 2
            } else {
                i++
            }
        }
        val archive = map["--archive"]?.takeIf { it.isNotBlank() }?.let(::File)
            ?: error("Missing required argument --archive")
        val installDir = map["--install-dir"]?.takeIf { it.isNotBlank() }?.let(::File)
            ?: error("Missing required argument --install-dir")
        val relaunch = map["--relaunch"]?.takeIf { it.isNotBlank() }?.let(::File)
            ?: error("Missing required argument --relaunch")
        val pid = map["--pid"]?.toLongOrNull() ?: -1L
        val logFile = map["--log-file"]?.takeIf { it.isNotBlank() }?.let(::File)
            ?: File(installDir, "update.log")
        val sha256 = map["--sha256"]?.trim()?.lowercase()?.takeIf { it.isNotBlank() }

        return UpdaterArgs(
            archive = archive,
            installDir = installDir,
            relaunchExe = relaunch,
            parentPid = pid,
            logFile = logFile,
            expectedSha256 = sha256,
            skipRelaunch = skipRelaunch,
        )
    }

    fun execute(
        config: UpdaterArgs,
        skipRelaunch: Boolean = false,
    ): Boolean {
        val log = UpdaterLogger(config.logFile)
        log.info("=== ModdyLauncher AutoUpdater started ===")
        log.info("archive=${config.archive.absolutePath}")
        log.info("installDir=${config.installDir.absolutePath}")
        log.info("relaunch=${config.relaunchExe.absolutePath}, parentPid=${config.parentPid}")

        var stagingDir: File? = null
        return try {
            // 1. Validate archive
            require(config.archive.exists() && config.archive.isFile && config.archive.length() > 0L) {
                "Update archive is missing or empty: ${config.archive.absolutePath}"
            }
            if (!config.expectedSha256.isNullOrBlank()) {
                val actual = sha256Hex(config.archive)
                require(actual.equals(config.expectedSha256, ignoreCase = true)) {
                    "SHA-256 mismatch! expected=${config.expectedSha256}, actual=$actual"
                }
                log.info("Archive SHA-256 verified ($actual)")
            }

            // 2. Wait for parent launcher PID to exit
            if (config.parentPid > 0L) {
                waitForProcessExit(config.parentPid, timeoutMillis = 30_000L, log = log)
            }

            // 3. Stage extraction into a temporary directory first
            stagingDir = File(
                config.archive.parentFile ?: config.installDir,
                ".moddy-update-staging-${System.currentTimeMillis()}",
            ).apply { mkdirs() }

            log.info("Extracting archive into staging dir: ${stagingDir.absolutePath}")
            extractArchive(config.archive, stagingDir, log)

            // Unwrap a single top-level wrapper folder (e.g. ModdyLauncher/, or ModdyLauncher.app/ when installDir is already *.app)
            val payloadRoot = unwrapSingleRootDir(stagingDir, config.installDir)
            log.info("Resolved staged payload root: ${payloadRoot.absolutePath}")

            // 4. Replace application files in installDir while preserving user data
            config.installDir.mkdirs()
            applyStagedPayload(payloadRoot, config.installDir, log)

            // 5. Ensure executable permissions on Linux/macOS
            if (!isWindows) {
                restoreExecutablePermissions(config.installDir, config.relaunchExe, log)
            }

            // 6. Clean up downloaded update archive and temporary staging directory on success
            val deletedArchive = deleteWithRetry(config.archive)
            log.info("Deleted downloaded update archive (${config.archive.name}): $deletedArchive")
            stagingDir.deleteRecursively()
            stagingDir = null

            // 7. Relaunch updated ModdyLauncher
            if (!skipRelaunch && !config.skipRelaunch) {
                relaunchLauncher(config.relaunchExe, config.installDir, log)
            }

            log.info("=== Update completed successfully ===")
            true
        } catch (e: Throwable) {
            log.error("Update failed: ${e.message}", e)
            runCatching { stagingDir?.deleteRecursively() }
            false
        }
    }

    private fun waitForProcessExit(pid: Long, timeoutMillis: Long, log: UpdaterLogger) {
        val deadline = System.currentTimeMillis() + timeoutMillis
        val handle = ProcessHandle.of(pid).orElse(null)
        if (handle == null) {
            log.info("Parent PID $pid already exited.")
            return
        }
        log.info("Waiting for parent PID $pid to exit...")
        while (handle.isAlive && System.currentTimeMillis() < deadline) {
            Thread.sleep(250L)
        }
        if (handle.isAlive) {
            log.info("Parent PID $pid still alive after ${timeoutMillis}ms; proceeding with retry-protected copy.")
        } else {
            // Brief grace period for Windows to release DLL/exe file handles
            Thread.sleep(if (isWindows) 1_000L else 200L)
            log.info("Parent PID $pid exited cleanly.")
        }
    }

    internal fun extractArchive(archive: File, destDir: File, log: UpdaterLogger) {
        val lower = archive.name.lowercase()
        when {
            lower.endsWith(".zip") -> extractZip(archive, destDir)
            lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> extractTarGz(archive, destDir, log)
            else -> error("Unsupported portable archive format: ${archive.name}")
        }
    }

    private fun extractZip(zipFile: File, destDir: File) {
        val canonicalDest = destDir.canonicalFile
        val destPrefix = canonicalDest.path + File.separator
        ZipFile(zipFile).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                val target = File(canonicalDest, entry.name).canonicalFile
                if (!target.path.startsWith(destPrefix)) {
                    error("Blocked Zip-Slip entry: ${entry.name}")
                }
                if (entry.isDirectory) {
                    target.mkdirs()
                } else {
                    target.parentFile?.mkdirs()
                    zip.getInputStream(entry).buffered().use { input ->
                        target.outputStream().buffered().use { output -> input.copyTo(output) }
                    }
                }
            }
        }
    }

    private fun extractTarGz(tarGzFile: File, destDir: File, log: UpdaterLogger) {
        val proc = ProcessBuilder("tar", "-xzf", tarGzFile.absolutePath, "-C", destDir.absolutePath)
            .redirectErrorStream(true)
            .start()
        val output = proc.inputStream.bufferedReader().readText().trim()
        val exit = proc.waitFor()
        if (exit != 0) {
            log.info("tar output: $output")
            error("tar extraction failed with exit code $exit")
        }
    }

    internal fun unwrapSingleRootDir(stagingDir: File, installDir: File? = null): File {
        val children = stagingDir.listFiles()?.filterNot { it.name == "__MACOSX" }.orEmpty()
        if (children.size != 1 || !children.first().isDirectory) return stagingDir
        val single = children.first()
        val singleIsAppBundle = single.name.endsWith(".app", ignoreCase = true)
        val installIsAppBundle = installDir?.name?.endsWith(".app", ignoreCase = true) == true
        return if (!singleIsAppBundle || installIsAppBundle) single else stagingDir
    }

    internal fun applyStagedPayload(payloadRoot: File, installDir: File, log: UpdaterLogger) {
        val canonicalPayload = payloadRoot.canonicalFile
        val canonicalInstall = installDir.canonicalFile

        val files = canonicalPayload.walkTopDown().filter { it.isFile }.toList()
        var copied = 0
        for (source in files) {
            val relPath = source.relativeTo(canonicalPayload).invariantSeparatorsPath
            val topLevel = relPath.substringBefore('/').lowercase()
            if (topLevel in PROTECTED_TOP_LEVEL_ENTRIES) {
                log.info("Preserving user data entry: $relPath")
                continue
            }
            val target = File(canonicalInstall, relPath)
            target.parentFile?.mkdirs()
            copyWithRetry(source, target)
            copied++
        }
        log.info("Applied $copied updated application file(s) into ${canonicalInstall.absolutePath}")
    }

    private fun copyWithRetry(source: File, target: File) {
        var lastError: Throwable? = null
        repeat(10) { attempt ->
            try {
                Files.copy(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
                return
            } catch (e: Throwable) {
                lastError = e
                Thread.sleep(300L * (attempt + 1).coerceAtMost(4))
            }
        }
        throw lastError ?: IllegalStateException("Failed to copy ${source.name} to ${target.absolutePath}")
    }

    private fun deleteWithRetry(file: File): Boolean {
        repeat(6) {
            if (!file.exists() || file.delete()) return true
            Thread.sleep(250L)
        }
        return !file.exists()
    }

    private fun restoreExecutablePermissions(installDir: File, relaunchExe: File, log: UpdaterLogger) {
        if (relaunchExe.exists()) {
            relaunchExe.setExecutable(true, false)
        }
        listOf("bin", "lib/runtime/bin", "Contents/MacOS", "Contents/runtime/Contents/Home/bin").forEach { sub ->
            val dir = File(installDir, sub)
            if (dir.isDirectory) {
                dir.listFiles()?.filter { it.isFile }?.forEach { it.setExecutable(true, false) }
            }
        }
        installDir.listFiles()?.filter {
            it.isFile && (it.name == "ModdyLauncher" || it.name.endsWith(".sh"))
        }?.forEach { it.setExecutable(true, false) }
        if (isMac) {
            runCatching {
                ProcessBuilder("xattr", "-dr", "com.apple.quarantine", installDir.absolutePath)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start()
                    .waitFor()
            }
        }
        log.info("Restored executable permissions on Linux/macOS binaries.")
    }

    private fun relaunchLauncher(relaunchExe: File, installDir: File, log: UpdaterLogger) {
        val macAppBundle = if (isMac && installDir.name.endsWith(".app", ignoreCase = true) && installDir.exists()) {
            installDir
        } else if (relaunchExe.name.endsWith(".app", ignoreCase = true) && relaunchExe.exists()) {
            relaunchExe
        } else {
            null
        }
        if (macAppBundle != null) {
            log.info("Relaunching updated macOS app bundle: ${macAppBundle.absolutePath}")
            ProcessBuilder("open", macAppBundle.absolutePath)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start()
            return
        }
        if (!relaunchExe.exists()) {
            log.info("Relaunch executable not found at ${relaunchExe.absolutePath}; skipping relaunch.")
            return
        }
        log.info("Relaunching updated launcher: ${relaunchExe.absolutePath}")
        ProcessBuilder(relaunchExe.absolutePath)
            .directory(installDir)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
    }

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

class UpdaterLogger(private val file: File) {
    fun info(message: String) = append("INFO", message)
    fun error(message: String, throwable: Throwable? = null) {
        append("ERROR", message)
        if (throwable != null) {
            append("ERROR", throwable.stackTraceToString())
        }
    }

    private fun append(level: String, message: String) {
        val line = "[${Instant.now()}] [$level] $message"
        println(line)
        runCatching {
            file.parentFile?.mkdirs()
            file.appendText("$line\n", Charsets.UTF_8)
        }
    }
}

fun main(args: Array<String>) {
    val config = try {
        AutoUpdaterEngine.parseArgs(args)
    } catch (e: Throwable) {
        System.err.println("[ModdyLauncher AutoUpdater] Argument error: ${e.message}")
        exitProcess(2)
    }
    val ok = AutoUpdaterEngine.execute(config)
    exitProcess(if (ok) 0 else 1)
}
