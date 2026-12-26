package com.moddy.moddylauncher.android.runtime

import android.content.Context
import android.system.Os
import com.moddy.moddylauncher.android.controls.AndroidRendererProfile
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.domain.repository.AdoptiumRepository
import com.moddy.moddylauncher.domain.repository.DownloadRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Android arm64-v8a JRE/OpenJDK & native library runtime manager implementing [AdoptiumRepository].
 *
 * Uses pure-Java Apache Commons Compress + Tukaani XZ decompression so `.tar.xz`, `.tar.gz`,
 * and `.zip` archives extract reliably on every Android API 26+ device without relying on
 * OEM `toybox tar` binaries. Preserves symlinks (`Os.symlink`) and executable bits.
 */
class AndroidRuntimeManager(
    private val context: Context,
    private val downloader: DownloadRepository,
    private val json: Json,
) : AdoptiumRepository {

    override suspend fun downloadAdoptium(version: String, output: (String) -> Unit): File =
        withContext(Dispatchers.IO) {
            val major = version.trim().toIntOrNull() ?: 21
            val destination = AndroidRuntimeRegistry.jreDirFor(major)
            val existing = resolveReadyRuntimeEntry(destination)
            if (existing != null) {
                output("[ANDROID-JRE] Java $major arm64-v8a ready (${existing.absolutePath})")
                return@withContext existing
            }

            val spec = resolveArtifactSpec(major)
                ?: error(
                    "No Android arm64-v8a OpenJDK $major runtime spec configured. " +
                        "Configure a mirror in ${customSourcesFile().absolutePath} or import a local tarball.",
                )

            LauncherPaths.javaJRE.mkdirs()
            if (destination.exists()) {
                destination.deleteRecursively()
            }
            destination.mkdirs()

            val downloadedPrimary = downloadAndExtractPrimaryOrFallback(major, spec, destination, output)
            if (!downloadedPrimary) {
                error("Failed to download and extract Android OpenJDK $major into ${destination.absolutePath}.")
            }

            flattenSingleRootDirectoryIfNeeded(destination)
            markBinariesAndSharedLibsExecutable(destination)

            val resolved = resolveReadyRuntimeEntry(destination)
                ?: error(
                    "Extracted runtime into ${destination.absolutePath}, but neither libjli.so nor bin/java was found. " +
                        "Ensure the archive is an Android arm64-v8a bionic OpenJDK build.",
                )

            output("[ANDROID-JRE] Java $major arm64-v8a runtime ready (${resolved.absolutePath})")
            resolved
        }

    /**
     * Automatically downloads and verifies required Android arm64-v8a native shared libraries
     * (`libgl4es_114.so`, `liblwjgl.so`, `liblwjgl_opengl.so`, `liblwjgl_stb.so`, `libopenal.so`, etc.)
     * into `filesDir/.ModdyLauncher/android_runtime_libs/arm64-v8a/`.
     */
    suspend fun ensureNativeRuntimeLibraries(
        rendererProfile: AndroidRendererProfile,
        output: (String) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val targetDir = AndroidRuntimeRegistry.androidRuntimeLibsDir().apply { mkdirs() }
        val nativeLibDir = File(context.applicationInfo.nativeLibraryDir)

        val libsToFetch = AndroidRuntimeRegistry.defaultNativeLibs.filter { artifact ->
            val inApk = File(nativeLibDir, artifact.fileName).let { it.exists() && it.length() > 0L }
            val inCache = File(targetDir, artifact.fileName).let { it.exists() && it.length() > 0L }
            !inApk && !inCache
        }

        if (libsToFetch.isEmpty()) {
            output("[ANDROID-LIBS] Native LWJGL 3 + ${rendererProfile.displayName} arm64-v8a libraries ready.")
            return@withContext targetDir
        }

        output("[ANDROID-LIBS] Provisioning ${libsToFetch.size} Android arm64-v8a native runtime libraries...")
        for ((index, artifact) in libsToFetch.withIndex()) {
            val dest = File(targetDir, artifact.fileName)
            val tmp = File(targetDir, "${artifact.fileName}.part")
            output("[ANDROID-LIBS] (${index + 1}/${libsToFetch.size}) Downloading ${artifact.fileName}...")
            val result = runCatching {
                downloader.downloadFile(
                    url = artifact.downloadUrl,
                    destination = tmp,
                    output = output,
                )
                require(tmp.exists() && tmp.length() > 1024L) {
                    "Downloaded ${artifact.fileName} is unexpectedly empty (${tmp.length()} bytes)"
                }
                if (dest.exists()) dest.delete()
                if (!tmp.renameTo(dest)) {
                    tmp.copyTo(dest, overwrite = true)
                    tmp.delete()
                }
                runCatching { dest.setExecutable(true, false) }
            }
            if (result.isFailure) {
                tmp.delete()
                val errMsg = result.exceptionOrNull()?.message ?: "unknown error"
                if (artifact.required) {
                    output("[ERROR] Failed to download required native library ${artifact.fileName}: $errMsg")
                    throw IllegalStateException(
                        "Failed to download required Android native library ${artifact.fileName}: $errMsg",
                        result.exceptionOrNull(),
                    )
                } else {
                    output("[WARN] Optional native library ${artifact.fileName} skipped: $errMsg")
                }
            }
        }

        output("[ANDROID-LIBS] Android arm64-v8a native runtime libraries provisioned in ${targetDir.absolutePath}")
        targetDir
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
        if (destination.exists()) destination.deleteRecursively()
        destination.mkdirs()
        extractArchiveInto(archiveFile, destination, output)
        flattenSingleRootDirectoryIfNeeded(destination)
        markBinariesAndSharedLibsExecutable(destination)
        resolveReadyRuntimeEntry(destination)
            ?: error("Imported archive does not contain libjli.so or bin/java under ${destination.absolutePath}")
    }

    private suspend fun downloadAndExtractPrimaryOrFallback(
        major: Int,
        spec: AndroidJreArtifactSpec,
        destination: File,
        output: (String) -> Unit,
    ): Boolean {
        val primaryResult = runCatching {
            val primaryArchive = File(LauncherPaths.javaJRE, spec.archiveFileName)
            try {
                output("[ANDROID-JRE] Downloading OpenJDK $major (${spec.archiveFileName})...")
                downloader.downloadFile(spec.downloadUrl, primaryArchive, output)
                if (spec.sha256.isNotBlank()) {
                    verifySha256(primaryArchive, spec.sha256)
                }
                extractArchiveInto(primaryArchive, destination, output)
            } finally {
                primaryArchive.delete()
            }

            if (spec.secondaryDownloadUrl.isNotBlank() && spec.secondaryArchiveFileName.isNotBlank()) {
                val secondaryArchive = File(LauncherPaths.javaJRE, spec.secondaryArchiveFileName)
                try {
                    output("[ANDROID-JRE] Downloading OpenJDK $major arm64 binaries (${spec.secondaryArchiveFileName})...")
                    downloader.downloadFile(spec.secondaryDownloadUrl, secondaryArchive, output)
                    extractArchiveInto(secondaryArchive, destination, output)
                } finally {
                    secondaryArchive.delete()
                }
            }
        }

        if (primaryResult.isSuccess) return true

        val primaryErr = primaryResult.exceptionOrNull()?.message ?: "unknown error"
        output("[WARN] Primary OpenJDK $major source failed ($primaryErr).")

        if (spec.fallbackDownloadUrl.isNotBlank() && spec.fallbackArchiveFileName.isNotBlank()) {
            output("[ANDROID-JRE] Trying fallback OpenJDK $major source...")
            destination.deleteRecursively()
            destination.mkdirs()
            val fallbackArchive = File(LauncherPaths.javaJRE, spec.fallbackArchiveFileName)
            try {
                downloader.downloadFile(spec.fallbackDownloadUrl, fallbackArchive, output)
                extractArchiveInto(fallbackArchive, destination, output)
                return true
            } catch (e: Exception) {
                throw IllegalStateException(
                    "Failed to download Android OpenJDK $major from both primary ($primaryErr) and fallback (${e.message}).",
                    e,
                )
            } finally {
                fallbackArchive.delete()
            }
        }

        throw IllegalStateException(
            "Failed to download Android OpenJDK $major ($primaryErr). " +
                "Check your internet connection or configure a custom mirror in ${customSourcesFile().absolutePath}.",
            primaryResult.exceptionOrNull(),
        )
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
            ?: when {
                major >= 25 -> AndroidRuntimeRegistry.defaultJreSpecs[25]
                major >= 21 -> AndroidRuntimeRegistry.defaultJreSpecs[21]
                major >= 17 -> AndroidRuntimeRegistry.defaultJreSpecs[17]
                else -> AndroidRuntimeRegistry.defaultJreSpecs[8]
            }
    }

    private fun extractArchiveInto(
        archiveFile: File,
        destination: File,
        output: (String) -> Unit,
    ) {
        output("[ANDROID-JRE] Extracting ${archiveFile.name}...")
        val lower = archiveFile.name.lowercase()
        when {
            lower.endsWith(".zip") -> extractZipSafely(archiveFile, destination)
            lower.endsWith(".tar.xz") || lower.endsWith(".txz") -> {
                BufferedInputStream(archiveFile.inputStream()).use { raw ->
                    XZCompressorInputStream(raw).use { xz ->
                        TarArchiveInputStream(xz).use { tar ->
                            extractTarStreamSafely(tar, destination)
                        }
                    }
                }
            }

            lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> {
                BufferedInputStream(archiveFile.inputStream()).use { raw ->
                    GzipCompressorInputStream(raw).use { gz ->
                        TarArchiveInputStream(gz).use { tar ->
                            extractTarStreamSafely(tar, destination)
                        }
                    }
                }
            }

            lower.endsWith(".tar") -> {
                BufferedInputStream(archiveFile.inputStream()).use { raw ->
                    TarArchiveInputStream(raw).use { tar ->
                        extractTarStreamSafely(tar, destination)
                    }
                }
            }

            else -> error("Unsupported Android runtime archive format: ${archiveFile.name}")
        }
    }

    private fun extractTarStreamSafely(tar: TarArchiveInputStream, destination: File) {
        val root = destination.canonicalFile
        val buffer = ByteArray(32 * 1024)
        var entry: TarArchiveEntry? = tar.nextEntry
        while (entry != null) {
            val cleanName = entry.name.trimStart('/').removePrefix("./")
            if (cleanName.isNotEmpty()) {
                val target = File(root, cleanName)
                val targetCanonical = target.canonicalFile
                require(targetCanonical.path.startsWith(root.path + File.separator) || targetCanonical == root) {
                    "Blocked unsafe TAR path traversal: ${entry.name}"
                }

                when {
                    entry.isDirectory -> target.mkdirs()
                    entry.isSymbolicLink -> {
                        target.parentFile?.mkdirs()
                        if (target.exists()) target.delete()
                        runCatching { Os.symlink(entry.linkName, target.absolutePath) }
                    }

                    entry.isFile -> {
                        target.parentFile?.mkdirs()
                        if (target.exists()) target.delete()
                        target.outputStream().buffered().use { out ->
                            while (true) {
                                val read = tar.read(buffer)
                                if (read <= 0) break
                                out.write(buffer, 0, read)
                            }
                        }
                        if ((entry.mode and 0b001001001) != 0) {
                            runCatching { target.setExecutable(true, false) }
                        }
                    }
                }
            }
            entry = tar.nextEntry
        }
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

    private fun verifySha256(file: File, expected: String) {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
        if (!actualHash.equals(expected, ignoreCase = true)) {
            file.delete()
            error("SHA-256 mismatch for ${file.name}: expected $expected, got $actualHash")
        }
    }
}
