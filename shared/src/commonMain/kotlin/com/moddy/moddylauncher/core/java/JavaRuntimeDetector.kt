package com.moddy.moddylauncher.core.java

import com.moddy.moddylauncher.core.config.LauncherPaths
import java.io.File
import java.util.concurrent.TimeUnit

data class DetectedJavaRuntime(
    val executablePath: String,
    val majorVersion: Int,
    val versionString: String,
    val vendor: String,
    val isManaged: Boolean,
    val is64Bit: Boolean = true,
) {
    val displayLabel: String
        get() {
            val tag = if (isManaged) "Managed" else vendor.ifBlank { "System" }
            return "Java $majorVersion ($tag) — $versionString"
        }
}

/**
 * Discovers both ModdyLauncher-managed Adoptium JREs and system-installed JDKs/JREs
 * across Windows, Linux, and macOS, probing each binary safely with a strict timeout.
 */
object JavaRuntimeDetector {

    private val VERSION_REGEX = Regex(""""(\d+)(?:\.(\d+))?(?:\.(\d+))?[^"]*"""")

    @Volatile
    private var cachedRuntimes: List<DetectedJavaRuntime>? = null

    fun detectAll(forceRefresh: Boolean = false): List<DetectedJavaRuntime> {
        if (!forceRefresh) {
            cachedRuntimes?.let { return it }
        }

        val candidates = LinkedHashMap<String, Boolean>() // canonicalPath -> isManaged

        // 1. Managed Adoptium JREs under LauncherPaths.javaJRE
        LauncherPaths.javaJRE.listFiles()?.forEach { dir ->
            if (dir.isDirectory && dir.name.endsWith("-jre")) {
                val exec = LauncherPaths.resolveJavaExecutable(dir)
                if (exec.exists() && exec.isFile) {
                    runCatching { exec.canonicalPath }.getOrNull()?.let { candidates[it] = true }
                }
            }
        }

        // 2. JAVA_HOME
        System.getenv("JAVA_HOME")?.takeIf { it.isNotBlank() }?.let { home ->
            addJavaHomeCandidate(File(home), candidates)
        }

        // 3. PATH entries
        System.getenv("PATH")?.split(File.pathSeparator)?.forEach { entry ->
            if (entry.isNotBlank()) {
                val dir = File(entry)
                val exeNames = if (LauncherPaths.isWindows) listOf("javaw.exe", "java.exe") else listOf("java")
                exeNames.forEach { name ->
                    val candidate = File(dir, name)
                    if (candidate.exists() && candidate.isFile) {
                        runCatching { candidate.canonicalPath }.getOrNull()?.let { path ->
                            candidates.putIfAbsent(path, false)
                        }
                    }
                }
            }
        }

        // 4. OS-specific standard JDK/JRE installation roots
        standardJvmRoots().forEach { root ->
            if (root.exists() && root.isDirectory) {
                root.listFiles()?.forEach { child ->
                    if (child.isDirectory) {
                        addJavaHomeCandidate(child, candidates)
                    }
                }
            }
        }

        val detected = candidates.entries.mapNotNull { (path, isManaged) ->
            probeJavaExecutable(File(path), isManaged = isManaged)
        }.sortedWith(
            compareByDescending<DetectedJavaRuntime> { it.isManaged }
                .thenByDescending { it.majorVersion }
                .thenBy { it.executablePath },
        )

        cachedRuntimes = detected
        return detected
    }

    fun probeJavaExecutable(executable: File, isManaged: Boolean = false): DetectedJavaRuntime? {
        if (!executable.exists() || !executable.isFile) return null
        // On Windows, javaw.exe does not print to stderr; probe sibling java.exe when present
        val probeBin = if (LauncherPaths.isWindows && executable.name.equals("javaw.exe", ignoreCase = true)) {
            File(executable.parentFile, "java.exe").takeIf { it.exists() } ?: executable
        } else {
            executable
        }

        return runCatching {
            val process = ProcessBuilder(probeBin.absolutePath, "-version")
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            val finished = process.waitFor(3L, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return@runCatching null
            }
            if (process.exitValue() != 0 || output.isBlank()) return@runCatching null

            val parsed = parseJavaVersionOutput(output) ?: return@runCatching null
            DetectedJavaRuntime(
                executablePath = executable.canonicalPath,
                majorVersion = parsed.first,
                versionString = parsed.second,
                vendor = parsed.third,
                isManaged = isManaged,
                is64Bit = output.contains("64-Bit", ignoreCase = true) ||
                    !output.contains("32-Bit", ignoreCase = true),
            )
        }.getOrNull()
    }

    /**
     * Parses `java -version` output into (majorVersion, versionString, vendor).
     */
    internal fun parseJavaVersionOutput(output: String): Triple<Int, String, String>? {
        val match = VERSION_REGEX.find(output) ?: return null
        val first = match.groupValues[1].toIntOrNull() ?: return null
        val second = match.groupValues[2].toIntOrNull()
        val major = if (first == 1 && second != null) second else first
        val rawVersion = match.value.trim('"')
        val vendor = when {
            output.contains("Temurin", ignoreCase = true) || output.contains("Adoptium", ignoreCase = true) -> "Eclipse Temurin"
            output.contains("Corretto", ignoreCase = true) -> "Amazon Corretto"
            output.contains("Zulu", ignoreCase = true) -> "Azul Zulu"
            output.contains("Microsoft", ignoreCase = true) -> "Microsoft"
            output.contains("JetBrains", ignoreCase = true) -> "JetBrains"
            output.contains("GraalVM", ignoreCase = true) -> "GraalVM"
            output.contains("OpenJDK", ignoreCase = true) -> "OpenJDK"
            output.contains("Java(TM)", ignoreCase = true) -> "Oracle"
            else -> "Java"
        }
        return Triple(major, rawVersion, vendor)
    }

    /**
     * Returns true when [javaExec] refers to a custom file path rather than `"Default"` or a managed major number.
     */
    fun isCustomExecutablePath(javaExec: String): Boolean {
        val trimmed = javaExec.trim()
        if (trimmed.isBlank() || trimmed.equals("Default", ignoreCase = true)) return false
        if (trimmed.toIntOrNull() != null) return false
        return trimmed.contains('/') || trimmed.contains('\\') || File(trimmed).exists()
    }

    private fun addJavaHomeCandidate(dir: File, out: MutableMap<String, Boolean>) {
        val direct = LauncherPaths.resolveJavaExecutable(dir)
        if (direct.exists() && direct.isFile) {
            runCatching { direct.canonicalPath }.getOrNull()?.let { out.putIfAbsent(it, false) }
            return
        }
        val jbr = File(dir, "jbr")
        if (jbr.exists() && jbr.isDirectory) {
            val jbrExec = LauncherPaths.resolveJavaExecutable(jbr)
            if (jbrExec.exists() && jbrExec.isFile) {
                runCatching { jbrExec.canonicalPath }.getOrNull()?.let { out.putIfAbsent(it, false) }
            }
        }
    }

    private fun standardJvmRoots(): List<File> {
        val userHome = System.getProperty("user.home").orEmpty()
        return when {
            LauncherPaths.isWindows -> listOf(
                File("C:\\Program Files\\Java"),
                File("C:\\Program Files\\Eclipse Adoptium"),
                File("C:\\Program Files\\AdoptOpenJDK"),
                File("C:\\Program Files\\Microsoft"),
                File("C:\\Program Files\\Zulu"),
                File("C:\\Program Files\\Amazon Corretto"),
                File(userHome, ".jdks"),
            )
            LauncherPaths.isMac -> listOf(
                File("/Library/Java/JavaVirtualMachines"),
                File(userHome, "Library/Java/JavaVirtualMachines"),
                File(userHome, ".sdkman/candidates/java"),
            )
            else -> listOf(
                File("/usr/lib/jvm"),
                File("/usr/lib64/jvm"),
                File("/usr/java"),
                File(userHome, ".jdks"),
                File(userHome, ".sdkman/candidates/java"),
            )
        }
    }
}
