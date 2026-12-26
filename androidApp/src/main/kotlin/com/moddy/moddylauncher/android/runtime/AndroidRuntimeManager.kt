package com.moddy.moddylauncher.android.runtime

import android.content.Context
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.domain.repository.AdoptiumRepository
import com.moddy.moddylauncher.domain.repository.DownloadRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Android arm64-v8a JRE/OpenJDK runtime manager implementing [AdoptiumRepository].
 *
 * Manages bionic-compiled OpenJDK runtimes inside Android app-internal storage
 * (`context.filesDir/.ModdyLauncher/jre/<major>-jre`) because Android's `/data/data/<pkg>/files`
 * allows native shared library loading (`dlopen` on `libjli.so`) whereas external storage does not.
 *
 * Supports:
 * 1. Reusing an already-extracted JRE under `filesDir/.ModdyLauncher/jre/<major>-jre`.
 * 2. Downloading arm64-v8a runtime archives from [AndroidRuntimeRegistry] (or user-defined
 *    `filesDir/.ModdyLauncher/jre/runtime_sources.json` overrides).
 * 3. Extracting `.zip`, `.tar.gz`, and `.tar.xz` archives safely with zip-slip protection
 *    and executable permission restoration.
 * 4. Importing an offline local archive via [importLocalRuntimeArchive].
 */
class AndroidRuntimeManager(
    private val context: Context,
    private val downloader: DownloadRepository,
    private val json: Json,
) : AdoptiumRepository {

    override suspend fun downloadAdoptium(version: String, output: (String) -> Unit): File =
        withContext(Dispatchers.IO) {
            val major = version.trim().toIntOrNull() ?: 17
            val destination = AndroidRuntimeRegistry.jreDirFor(major)
            val existing = resolveReadyRuntimeEntry(destination)
            if (existing != null) {
                output("[ANDROID-JRE] Java $major arm64-v8a ready (${existing.absolutePath})")
                return@withContext existing
            }

            val spec = resolveArtifactSpec(major)
                ?: error(
                    "No Android arm64-v8a OpenJDK $major runtime spec configured. " +
                        "Provide a local arm64 JRE archive in ${LauncherPaths.javaJRE.absolutePath}/runtime_sources.json " +
                        "or extract an Android OpenJDK $major tarball into ${destination.absolutePath}.",
                )

            LauncherPaths.javaJRE.mkdirs()
            val archiveFile = File(LauncherPaths.javaJRE, spec.archiveFileName)

            output("[ANDROID-JRE] Downloading Android arm64-v8a OpenJDK $major from ${spec.downloadUrl}...")
            try {
                downloader.downloadFile(
                    url = spec.downloadUrl,
                    destination = archiveFile,
                    output = output,
                )
            } catch (e: Exception) {
                error(
                    "Failed to download Android OpenJDK $major (${e.message}). " +
                        "You can manually place an Android arm64-v8a OpenJDK tarball at ${destination.absolutePath} " +
                        "or configure a mirror in ${customSourcesFile().absolutePath}.",
                )
            }

            if (spec.sha256.isNotBlank()) {
                val actualHash = sha256Hex(archiveFile)
                if (!actualHash.equals(spec.sha256, ignoreCase = true)) {
                    archiveFile.delete()
                    error("SHA-256 mismatch for ${archiveFile.name}: expected ${spec.sha256}, got $actualHash")
                }
            }

            try {
                extractRuntimeArchive(archiveFile, destination, output)
            } finally {
                archiveFile.delete()
            }

            val resolved = resolveReadyRuntimeEntry(destination)
                ?: error(
                    "Extracted runtime into ${destination.absolutePath}, but neither libjli.so nor bin/java was found. " +
                        "Ensure the archive is an Android arm64-v8a bionic OpenJDK build (not desktop glibc Linux).",
                )

            output("[ANDROID-JRE] Java $major runtime extracted and ready (${resolved.absolutePath})")
            resolved
        }

    /**
     * Imports a user-provided local `.zip` / `.tar.gz` / `.tar.xz` Android arm64-v8a OpenJDK archive.
     */
    suspend fun importLocalRuntimeArchive(
        majorVersion: Int,
        archiveFile: File,
        output: (String) -> Unit = {},
    ): File = withContext(Dispatchers.IO) {
        require(archiveFile.exists() && archiveFile.isFile) {
            "Runtime archive not found: ${archiveFile.absolutePath}"
        }
        val destination = AndroidRuntimeRegistry.jreDirFor(majorVersion)
        extractRuntimeArchive(archiveFile, destination, output)
        resolveReadyRuntimeEntry(destination)
            ?: error("Imported archive does not contain libjli.so or bin/java under ${destination.absolutePath}")
    }

    private fun resolveReadyRuntimeEntry(jreRoot: File): File? {
        if (!jreRoot.exists() || !jreRoot.isDirectory) return null
        AndroidRuntimeRegistry.resolveLibJli(jreRoot)?.let { return it }
        val javaBin = File(jreRoot, "bin/java")
        if (javaBin.exists() && javaBin.isFile) return javaBin
        return null
    }

    private fun customSourcesFile(): File = File(LauncherPaths.javaJRE, "runtime_sources.json")

    private fun resolveArtifactSpec(major: Int): AndroidJreArtifactSpec? {
        val customFile = customSourcesFile()
        if (customFile.exists() && customFile.isFile) {
            val overrides = runCatching {
                json.decodeFromString<List<AndroidJreArtifactSpec>>(customFile.readText())
            }.getOrNull().orEmpty()
            overrides.firstOrNull { it.majorVersion == major }?.let { return it }
        }
        return AndroidRuntimeRegistry.defaultJreSpecs[major]
            ?: AndroidRuntimeRegistry.defaultJreSpecs[21]
            ?: AndroidRuntimeRegistry.defaultJreSpecs[17]
    }

    private fun extractRuntimeArchive(
        archiveFile: File,
        destination: File,
        output: (String) -> Unit,
    ) {
        output("[ANDROID-JRE] Extracting ${archiveFile.name} into ${destination.absolutePath}...")
        if (destination.exists()) {
            destination.deleteRecursively()
        }
        destination.mkdirs()

        val lower = archiveFile.name.lowercase()
        when {
            lower.endsWith(".zip") -> extractZipSafely(archiveFile, destination)
            lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> extractViaSystemTar(archiveFile, destination, "-xzf")
            lower.endsWith(".tar.xz") || lower.endsWith(".txz") -> extractViaSystemTar(archiveFile, destination, "-xJf")
            else -> error("Unsupported Android runtime archive format: ${archiveFile.name} (expected .zip, .tar.gz, or .tar.xz)")
        }

        // Flatten single top-level directory if archive wrapped its contents in e.g. `jre17-arm64/`
        flattenSingleRootDirectoryIfNeeded(destination)
        markBinariesAndSharedLibsExecutable(destination)
    }

    private fun extractZipSafely(zipFile: File, destination: File) {
        val root = destination.canonicalFile
        ZipInputStream(zipFile.inputStream().buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val target = File(root, entry.name).canonicalFile
                require(target.path.startsWith(root.path + File.separator) || target == root) {
                    "Blocked unsafe ZIP path traversal: ${entry.name}"
                }
                if (entry.isDirectory) {
                    target.mkdirs()
                } else {
                    target.parentFile?.mkdirs()
                    target.outputStream().buffered().use { zip.copyTo(it) }
                }
                zip.closeEntry()
            }
        }
    }

    private fun extractViaSystemTar(archiveFile: File, destination: File, tarFlags: String) {
        // Android toybox/busybox tar supports -xzf and (on newer builds) -xJf.
        val proc = runCatching {
            ProcessBuilder("tar", tarFlags, archiveFile.absolutePath, "-C", destination.absolutePath)
                .redirectErrorStream(true)
                .start()
        }.getOrElse { err ->
            error(
                "System `tar` command unavailable on this Android device (${err.message}). " +
                    "Use a .zip runtime bundle or extract via ADB into ${destination.absolutePath}.",
            )
        }
        val tarOutput = proc.inputStream.bufferedReader().readText()
        val exitCode = proc.waitFor()
        if (exitCode != 0) {
            error(
                "Failed to extract ${archiveFile.name} with `tar $tarFlags` (exit $exitCode): ${tarOutput.take(300)}. " +
                    "On devices without xz support in toybox tar, convert the tarball to .zip or .tar.gz.",
            )
        }
    }

    private fun flattenSingleRootDirectoryIfNeeded(destination: File) {
        if (resolveReadyRuntimeEntry(destination) != null) return
        val children = destination.listFiles().orEmpty()
        if (children.size == 1 && children[0].isDirectory) {
            val nested = children[0]
            nested.listFiles().orEmpty().forEach { child ->
                child.renameTo(File(destination, child.name))
            }
            nested.delete()
        }
    }

    private fun markBinariesAndSharedLibsExecutable(root: File) {
        root.walkTopDown().forEach { file ->
            if (file.isFile) {
                val isExecCandidate = file.parentFile?.name == "bin" ||
                    file.name.endsWith(".so") ||
                    file.name.contains(".so.") ||
                    file.name == "jspawnhelper"
                if (isExecCandidate) {
                    runCatching { file.setExecutable(true, false) }
                }
            }
        }
    }

    private fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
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
