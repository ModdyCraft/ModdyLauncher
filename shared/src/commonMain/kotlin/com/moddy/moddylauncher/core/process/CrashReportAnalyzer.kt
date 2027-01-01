package com.moddy.moddylauncher.core.process

import java.io.File

data class CrashDiagnosis(
    val title: String,
    val summary: String,
    val suggestions: List<String>,
    val exitCode: Int,
    val crashReportPath: String? = null,
)

/**
 * Analyzes Minecraft process exit codes, recent console output, and newly generated
 * crash reports / JVM hs_err files to surface actionable, human-readable recovery hints.
 */
object CrashReportAnalyzer {

    private val CLASS_VERSION_REGEX = Regex("""class file version (\d+)\.\d+""")
    private val MISSING_MOD_REGEX = Regex(
        """(?:requires|Missing or unsupported mandatory dependencies|Could not find required mod|Mod ID:\s*['"]?)([a-zA-Z0-9_\-. ]{2,48})""",
        RegexOption.IGNORE_CASE,
    )

    fun analyze(
        exitCode: Int,
        consoleLines: List<String>,
        profileDir: File?,
        sessionStartedAtMillis: Long,
    ): CrashDiagnosis? {
        if (exitCode == 0) return null

        val latestCrashFile = findRecentCrashReport(profileDir, sessionStartedAtMillis)
        val crashFileSnippet = latestCrashFile?.let { file ->
            runCatching { file.readLines().take(120).joinToString("\n") }.getOrNull()
        }.orEmpty()

        val combined = buildString {
            append(consoleLines.takeLast(250).joinToString("\n"))
            if (crashFileSnippet.isNotBlank()) {
                append("\n")
                append(crashFileSnippet)
            }
        }

        // 1. Out of Memory
        if (combined.contains("java.lang.OutOfMemoryError", ignoreCase = true) ||
            combined.contains("OutOfMemoryError", ignoreCase = true) ||
            exitCode == 137
        ) {
            return CrashDiagnosis(
                title = "Out of Memory",
                summary = "Minecraft ran out of allocated memory (exit code $exitCode).",
                suggestions = listOf(
                    "Increase the RAM allocation in Instance Settings (e.g. 4–8 GB for modded packs).",
                    "Close memory-heavy background apps before launching.",
                ),
                exitCode = exitCode,
                crashReportPath = latestCrashFile?.absolutePath,
            )
        }

        // 2. Wrong Java Version (UnsupportedClassVersionError)
        if (combined.contains("UnsupportedClassVersionError", ignoreCase = true)) {
            val classMajor = CLASS_VERSION_REGEX.find(combined)?.groupValues?.getOrNull(1)?.toIntOrNull()
            val neededJava = classMajor?.let { (it - 44).coerceAtLeast(8) }
            val javaHint = if (neededJava != null) "Java $neededJava or newer" else "a newer Java runtime"
            return CrashDiagnosis(
                title = "Incompatible Java Version",
                summary = "This Minecraft version or mod requires $javaHint.",
                suggestions = listOf(
                    "Set Java Runtime to Default (auto-select) or choose $javaHint in Instance Settings.",
                    "Click Repair Instance if the managed JRE installation is incomplete.",
                ),
                exitCode = exitCode,
                crashReportPath = latestCrashFile?.absolutePath,
            )
        }

        // 3. Mod Dependency / Loader Compatibility Error
        if (combined.contains("Incompatible mods found", ignoreCase = true) ||
            combined.contains("ModResolutionException", ignoreCase = true) ||
            combined.contains("Missing or unsupported mandatory dependencies", ignoreCase = true) ||
            combined.contains("ModLoadingException", ignoreCase = true)
        ) {
            val modHint = MISSING_MOD_REGEX.find(combined)?.groupValues?.getOrNull(1)?.trim()
            val detail = if (!modHint.isNullOrBlank()) {
                "A mod dependency or compatibility conflict was detected (near '$modHint')."
            } else {
                "One or more installed mods are missing required dependencies or are incompatible with this Minecraft/loader version."
            }
            return CrashDiagnosis(
                title = "Mod Dependency / Compatibility Error",
                summary = detail,
                suggestions = listOf(
                    "Check the Console log above for the exact missing mod ID and required version.",
                    "Install the missing dependency or disable recently added mods in the Mods tab.",
                ),
                exitCode = exitCode,
                crashReportPath = latestCrashFile?.absolutePath,
            )
        }

        // 4. Mixin Conflict
        if (combined.contains("MixinApplyError", ignoreCase = true) ||
            combined.contains("MixinTransformerError", ignoreCase = true) ||
            combined.contains("InvalidMixinException", ignoreCase = true)
        ) {
            return CrashDiagnosis(
                title = "Mod Mixin Conflict",
                summary = "A mod failed to patch Minecraft classes during startup (Mixin error).",
                suggestions = listOf(
                    "Disable recently added or updated mods to isolate the conflicting mod.",
                    "Make sure all mods match your exact Minecraft version and mod loader.",
                ),
                exitCode = exitCode,
                crashReportPath = latestCrashFile?.absolutePath,
            )
        }

        // 5. OpenGL / GPU Driver / Native Crash
        if (combined.contains("GLFW error 65542", ignoreCase = true) ||
            combined.contains("WGL: The driver does not appear to support OpenGL", ignoreCase = true) ||
            combined.contains("EXCEPTION_ACCESS_VIOLATION", ignoreCase = true) ||
            combined.contains("atio6axx.dll", ignoreCase = true) ||
            combined.contains("nvoglv64.dll", ignoreCase = true) ||
            combined.contains("ig75icd64.dll", ignoreCase = true) ||
            exitCode == -1073741819 || // 0xC0000005
            exitCode == -1073740791    // 0xC0000409
        ) {
            return CrashDiagnosis(
                title = "Graphics / Native Driver Crash",
                summary = "The JVM or OpenGL graphics driver crashed natively (exit code $exitCode).",
                suggestions = listOf(
                    "Update your GPU drivers (NVIDIA, AMD, or Intel).",
                    "If using shaders or optimization mods (Sodium/Iris/OptiFine), try disabling them temporarily.",
                ),
                exitCode = exitCode,
                crashReportPath = latestCrashFile?.absolutePath,
            )
        }

        // 6. Missing Main Class / Corrupted Libraries
        if (combined.contains("Could not find or load main class", ignoreCase = true) ||
            combined.contains("ClassNotFoundException", ignoreCase = true) ||
            combined.contains("NoClassDefFoundError", ignoreCase = true)
        ) {
            return CrashDiagnosis(
                title = "Missing Game or Loader Files",
                summary = "Required Minecraft or mod loader libraries could not be loaded.",
                suggestions = listOf(
                    "Click 'Repair Instance' to verify and re-download missing or corrupted files.",
                    "Check if a mod is built for a different mod loader (e.g. Fabric mod on Forge).",
                ),
                exitCode = exitCode,
                crashReportPath = latestCrashFile?.absolutePath,
            )
        }

        // 7. Generic non-zero crash fallback
        return CrashDiagnosis(
            title = "Minecraft Exited Unexpectedly",
            summary = "The game terminated with exit code $exitCode.",
            suggestions = listOf(
                "Inspect the red ERROR lines in the console or open the crash report for details.",
                "Try 'Repair Instance' if this happens on a fresh or vanilla instance.",
            ),
            exitCode = exitCode,
            crashReportPath = latestCrashFile?.absolutePath,
        )
    }

    private fun findRecentCrashReport(profileDir: File?, sessionStartedAtMillis: Long): File? {
        if (profileDir == null || !profileDir.exists()) return null
        val threshold = sessionStartedAtMillis - 5_000L

        val crashReports = File(profileDir, "crash-reports")
            .takeIf { it.isDirectory }
            ?.listFiles { f -> f.isFile && f.name.endsWith(".txt", ignoreCase = true) }
            .orEmpty()

        val hsErrLogs = profileDir
            .listFiles { f -> f.isFile && f.name.startsWith("hs_err_pid") && f.name.endsWith(".log") }
            .orEmpty()

        return (crashReports.toList() + hsErrLogs.toList())
            .filter { it.lastModified() >= threshold }
            .maxByOrNull { it.lastModified() }
    }
}
