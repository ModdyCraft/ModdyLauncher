package com.moddy.moddylauncher.core.logging

import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.config.LauncherPaths
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class ActivityLogLevel {
    INFO,
    WARN,
    ERROR,
}

/**
 * Structured, thread-safe activity logger writing daily rotating logs to `LauncherPaths.launcherLogs/`.
 *
 * Captures launcher lifecycle, account actions, instance operations, downloads, launches/exits,
 * mod/modpack installs, repairs, imports/exports, and errors so users can export clean diagnostic logs.
 */
object LauncherActivityLogger {

    private val lock = Any()
    private val timestampFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS")
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    private const val MAX_FILE_BYTES = 5L * 1024L * 1024L // 5 MiB per file before roll
    private const val MAX_LOG_FILES = 14

    @Volatile
    var logsDirectory: File = LauncherPaths.launcherLogs

    fun info(category: String, message: String) = log(ActivityLogLevel.INFO, category, message)

    fun warn(category: String, message: String) = log(ActivityLogLevel.WARN, category, message)

    fun error(category: String, message: String, throwable: Throwable? = null) {
        val fullMessage = if (throwable != null) {
            "$message | ${throwable::class.simpleName}: ${throwable.message.orEmpty()}"
        } else {
            message
        }
        log(ActivityLogLevel.ERROR, category, fullMessage)
    }

    fun log(level: ActivityLogLevel, category: String, message: String) {
        val sanitizedMsg = message.replace('\n', ' ').replace('\r', ' ').trim()
        if (sanitizedMsg.isBlank()) return
        val line = "[${LocalDateTime.now().format(timestampFormatter)}] [${level.name}] [${category.uppercase()}] $sanitizedMsg\n"

        synchronized(lock) {
            runCatching {
                val dir = logsDirectory
                if (!dir.exists()) dir.mkdirs()

                val activeFile = resolveActiveLogFile(dir)
                activeFile.appendText(line, Charsets.UTF_8)
                pruneOldLogFiles(dir)
            }
        }
    }

    fun currentLogFile(dir: File = logsDirectory): File {
        val today = LocalDate.now().format(dateFormatter)
        return File(dir, "launcher-$today.log")
    }

    fun listLogFiles(dir: File = logsDirectory): List<File> {
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        return dir.listFiles()
            .orEmpty()
            .filter { it.isFile && it.name.endsWith(".log", ignoreCase = true) }
            .sortedByDescending { it.lastModified() }
    }

    /**
     * Exports launcher activity logs to either a `.zip` bundle (all log files + system_summary.txt)
     * or a single `.log` file (latest/merged log) depending on [destination]'s extension.
     */
    fun exportLogs(destination: File, dir: File = logsDirectory): File {
        synchronized(lock) {
            destination.parentFile?.mkdirs()
            val files = listLogFiles(dir)
            if (destination.name.endsWith(".log", ignoreCase = true)) {
                val content = buildString {
                    appendLine(buildSystemSummary())
                    appendLine()
                    if (files.isEmpty()) {
                        appendLine("(No launcher log files recorded yet.)")
                    } else {
                        files.reversed().forEach { logFile ->
                            appendLine("===== ${logFile.name} =====")
                            append(runCatching { logFile.readText(Charsets.UTF_8) }.getOrDefault(""))
                            appendLine()
                        }
                    }
                }
                destination.writeText(content, Charsets.UTF_8)
                info("LOGS", "Exported combined log to ${destination.name}")
                return destination
            }

            val outZip = if (destination.name.endsWith(".zip", ignoreCase = true)) {
                destination
            } else {
                File(destination.parentFile, "${destination.name}.zip")
            }

            ZipOutputStream(FileOutputStream(outZip).buffered()).use { zip ->
                zip.putNextEntry(ZipEntry("system_summary.txt"))
                zip.write(buildSystemSummary().toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                files.forEach { logFile ->
                    zip.putNextEntry(ZipEntry("logs/${logFile.name}"))
                    logFile.inputStream().buffered().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            info("LOGS", "Exported ${files.size} log file(s) to ${outZip.name}")
            return outZip
        }
    }

    private fun resolveActiveLogFile(dir: File): File {
        val base = currentLogFile(dir)
        if (!base.exists() || base.length() < MAX_FILE_BYTES) {
            return base
        }
        val today = LocalDate.now().format(dateFormatter)
        var index = 1
        while (index < 50) {
            val rotated = File(dir, "launcher-$today-$index.log")
            if (!rotated.exists() || rotated.length() < MAX_FILE_BYTES) {
                return rotated
            }
            index++
        }
        return base
    }

    private fun pruneOldLogFiles(dir: File) {
        val logFiles = listLogFiles(dir)
        if (logFiles.size <= MAX_LOG_FILES) return
        logFiles.drop(MAX_LOG_FILES).forEach { oldFile ->
            runCatching { oldFile.delete() }
        }
    }

    private fun buildSystemSummary(): String = buildString {
        appendLine("ModdyLauncher Diagnostic Summary")
        appendLine("================================")
        appendLine("App Version : ${AppConfig.APP_VERSION}")
        appendLine("Generated   : ${LocalDateTime.now().format(timestampFormatter)}")
        appendLine("OS          : ${System.getProperty("os.name")} ${System.getProperty("os.version")} (${System.getProperty("os.arch")})")
        appendLine("Java        : ${System.getProperty("java.version")} (${System.getProperty("java.vendor")})")
        appendLine("Data Dir    : ${LauncherPaths.launcher.absolutePath}")
    }
}
