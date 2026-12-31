package com.moddy.moddylauncher.android.runtime

import com.moddy.moddylauncher.core.platform.AndroidContextHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream

enum class AndroidRendererBackend(val id: String, val libraryFileName: String) {
    GL4ES("gl4es", "libgl4es_114.so"),
    ZINK_TURNIP("zink_turnip", "libzink_turnip.so"),
}

data class AndroidRuntimeSpec(
    val majorVersion: Int,
    val archiveUrl: String,
    val archiveFileName: String,
    val expectedSha256: String? = null,
)

/**
 * Manages OpenJDK ARM64 runtimes (Java 8, 17, 21, 25) and external native graphics/audio `.so`
 * artifacts strictly inside `Context.filesDir` (`filesDir/runtimes` and `filesDir/natives`),
 * never on shared external storage (avoids Android W^X / SELinux `AccessDeniedException`).
 */
object AndroidRuntimeManager {

    const val SUPPORTED_ABI = "arm64-v8a"

    /**
     * Default release manifest for Android ARM64 (Bionic-linked) OpenJDK runtimes.
     * Override via `filesDir/runtimes/runtime_manifest.properties` (`java.<major>.url=...`)
     * or by placing an extracted runtime directly into `filesDir/runtimes/java-<major>/`.
     */
    private val defaultSpecs: Map<Int, AndroidRuntimeSpec> = mapOf(
        8 to AndroidRuntimeSpec(
            majorVersion = 8,
            archiveUrl = "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/jre8-pojav/jre8-arm64-20240527-release.tar.xz",
            archiveFileName = "jre8-arm64.tar.xz",
        ),
        17 to AndroidRuntimeSpec(
            majorVersion = 17,
            archiveUrl = "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/jre17-pojav/jre17-arm64-20240527-release.tar.xz",
            archiveFileName = "jre17-arm64.tar.xz",
        ),
        21 to AndroidRuntimeSpec(
            majorVersion = 21,
            archiveUrl = "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/jre21-pojav/jre21-arm64-20240527-release.tar.xz",
            archiveFileName = "jre21-arm64.tar.xz",
        ),
        25 to AndroidRuntimeSpec(
            majorVersion = 25,
            archiveUrl = "https://github.com/ModdyCraft/ModdyLauncher-Android-Runtimes/releases/latest/download/jre25-android-arm64.tar.xz",
            archiveFileName = "jre25-arm64.tar.xz",
        ),
    )

    fun runtimesRootDir(): File {
        val ctx = AndroidContextHolder.requireContext()
        return File(ctx.filesDir, "runtimes").apply { mkdirs() }
    }

    fun nativesRootDir(): File {
        val ctx = AndroidContextHolder.requireContext()
        return File(ctx.filesDir, "natives").apply { mkdirs() }
    }

    fun runtimeDir(majorVersion: Int): File = File(runtimesRootDir(), "java-$majorVersion")

    fun resolveLibJvm(jreRoot: File): File? {
        val candidates = listOf(
            File(jreRoot, "lib/server/libjvm.so"),
            File(jreRoot, "lib/aarch64/server/libjvm.so"),
            File(jreRoot, "jre/lib/aarch64/server/libjvm.so"),
        )
        return candidates.firstOrNull { it.exists() && it.isFile && it.length() > 0L }
    }

    fun resolveLibJli(jreRoot: File): File? {
        val candidates = listOf(
            File(jreRoot, "lib/libjli.so"),
            File(jreRoot, "lib/jli/libjli.so"),
            File(jreRoot, "lib/aarch64/jli/libjli.so"),
            File(jreRoot, "jre/lib/aarch64/jli/libjli.so"),
        )
        return candidates.firstOrNull { it.exists() && it.isFile && it.length() > 0L }
    }

    fun resolveRendererLibrary(backend: AndroidRendererBackend): File {
        val dir = File(nativesRootDir(), "renderers").apply { mkdirs() }
        return File(dir, backend.libraryFileName)
    }

    fun resolveOpenAlLibrary(): File {
        val dir = File(nativesRootDir(), "audio").apply { mkdirs() }
        return File(dir, "libopenal.so")
    }

    /**
     * Ensures OpenJDK ARM64 for [majorVersion] (8, 17, 21, 25) is installed in `filesDir/runtimes/java-<major>`
     * and returns the resolved `libjvm.so` file ready for `dlopen` + `JNI_CreateJavaVM`.
     */
    suspend fun ensureRuntimeInstalled(
        majorVersion: Int,
        output: (String) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val targetDir = runtimeDir(majorVersion)
        resolveLibJvm(targetDir)?.let { existing ->
            output("[ANDROID-JRE] Java $majorVersion ARM64 ready (${existing.absolutePath})")
            return@withContext existing
        }

        val spec = resolveSpec(majorVersion)
        val downloadDir = File(runtimesRootDir(), "downloads").apply { mkdirs() }
        val archiveFile = File(downloadDir, spec.archiveFileName)

        output("[ANDROID-JRE] Downloading OpenJDK $majorVersion ($SUPPORTED_ABI) from ${spec.archiveUrl}...")
        downloadToFile(spec.archiveUrl, archiveFile, spec.expectedSha256, output)

        val stagingDir = File(runtimesRootDir(), "java-$majorVersion.staging-${System.currentTimeMillis()}")
        try {
            output("[ANDROID-JRE] Extracting ${archiveFile.name} into private filesDir/runtimes...")
            extractArchive(archiveFile, stagingDir)
            normalizeSingleRootDir(stagingDir)
            applyExecutablePermissions(stagingDir)

            if (targetDir.exists()) targetDir.deleteRecursively()
            if (!stagingDir.renameTo(targetDir)) {
                stagingDir.copyRecursively(targetDir, overwrite = true)
                stagingDir.deleteRecursively()
            }
        } catch (e: Exception) {
            stagingDir.deleteRecursively()
            throw e
        } finally {
            archiveFile.delete()
        }

        val libJvm = resolveLibJvm(targetDir)
            ?: error(
                "OpenJDK $majorVersion ARM64 extracted into ${targetDir.absolutePath} " +
                    "but libjvm.so was not found. Expected lib/server/libjvm.so or lib/aarch64/server/libjvm.so.",
            )
        output("[ANDROID-JRE] Java $majorVersion ARM64 installed (${libJvm.absolutePath})")
        libJvm
    }

    private fun resolveSpec(majorVersion: Int): AndroidRuntimeSpec {
        val overrideFile = File(runtimesRootDir(), "runtime_manifest.properties")
        val props = java.util.Properties()
        if (overrideFile.exists() && overrideFile.isFile) {
            runCatching { overrideFile.inputStream().use(props::load) }
        }
        val base = defaultSpecs[majorVersion]
            ?: defaultSpecs[21]!!.copy(
                majorVersion = majorVersion,
                archiveUrl = "https://github.com/ModdyCraft/ModdyLauncher-Android-Runtimes/releases/latest/download/jre$majorVersion-android-arm64.tar.xz",
                archiveFileName = "jre$majorVersion-arm64.tar.xz",
            )
        val overrideUrl = props.getProperty("java.$majorVersion.url")?.trim()?.takeIf { it.isNotBlank() }
        val overrideSha = props.getProperty("java.$majorVersion.sha256")?.trim()?.takeIf { it.isNotBlank() }
        return base.copy(
            archiveUrl = overrideUrl ?: base.archiveUrl,
            expectedSha256 = overrideSha ?: base.expectedSha256,
        )
    }

    private fun downloadToFile(
        url: String,
        dest: File,
        expectedSha256: String?,
        output: (String) -> Unit,
    ) {
        dest.parentFile?.mkdirs()
        val temp = File(dest.parentFile, "${dest.name}.part")
        val conn = (URI(url).toURL().openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 30_000
            readTimeout = 180_000
            setRequestProperty("User-Agent", "ModdyLauncher-Android/1.3")
        }
        val code = conn.responseCode
        if (code !in 200..299) {
            conn.disconnect()
            error("Failed to download runtime ($code): $url")
        }
        val total = conn.contentLengthLong
        val digest = MessageDigest.getInstance("SHA-256")
        try {
            conn.inputStream.use { input ->
                FileOutputStream(temp).use { fos ->
                    val buf = ByteArray(32 * 1024)
                    var downloaded = 0L
                    var lastReport = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        fos.write(buf, 0, n)
                        digest.update(buf, 0, n)
                        downloaded += n
                        if (downloaded - lastReport >= 4L * 1024L * 1024L) {
                            lastReport = downloaded
                            val pct = if (total > 0L) " (${(downloaded * 100 / total)}%)" else ""
                            output("[ANDROID-JRE] Downloaded ${downloaded / (1024 * 1024)} MB$pct")
                        }
                    }
                }
            }
        } finally {
            conn.disconnect()
        }

        if (!expectedSha256.isNullOrBlank()) {
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actual.equals(expectedSha256, ignoreCase = true)) {
                temp.delete()
                error("SHA-256 mismatch for ${dest.name}: expected $expectedSha256, got $actual")
            }
        }

        if (dest.exists()) dest.delete()
        if (!temp.renameTo(dest)) {
            temp.copyTo(dest, overwrite = true)
            temp.delete()
        }
    }

    private fun extractArchive(archiveFile: File, destDir: File) {
        destDir.mkdirs()
        val name = archiveFile.name.lowercase()
        when {
            name.endsWith(".zip") -> extractZip(archiveFile, destDir)
            name.endsWith(".tar.xz") || name.endsWith(".txz") -> extractTarSystem(archiveFile, destDir, "-xJf")
            name.endsWith(".tar.gz") || name.endsWith(".tgz") -> {
                if (!runCatching { extractTarSystem(archiveFile, destDir, "-xzf"); true }.getOrDefault(false)) {
                    extractTarGzFallback(archiveFile, destDir)
                }
            }
            else -> extractTarSystem(archiveFile, destDir, "-xf")
        }
    }

    private fun extractTarSystem(archiveFile: File, destDir: File, flags: String) {
        val proc = ProcessBuilder("tar", flags, archiveFile.absolutePath, "-C", destDir.absolutePath)
            .redirectErrorStream(true)
            .start()
        val log = runCatching { proc.inputStream.bufferedReader().use { it.readText() } }.getOrDefault("")
        val exit = proc.waitFor()
        if (exit != 0) {
            error("tar $flags failed (exit=$exit) for ${archiveFile.name}: ${log.take(300)}")
        }
    }

    private fun extractZip(zipFile: File, destDir: File) {
        val root = destDir.canonicalFile
        ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                val out = File(root, entry.name).canonicalFile
                require(out.path.startsWith(root.path + File.separator)) { "Zip slip blocked: ${entry.name}" }
                if (entry.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile?.mkdirs()
                    FileOutputStream(out).use { zis.copyTo(it) }
                }
                zis.closeEntry()
            }
        }
    }

    private fun extractTarGzFallback(archiveFile: File, destDir: File) {
        val root = destDir.canonicalFile
        GZIPInputStream(BufferedInputStream(FileInputStream(archiveFile))).use { gzip ->
            val header = ByteArray(512)
            while (true) {
                val read = readFully(gzip, header)
                if (read < 512 || header.all { it == 0.toByte() }) break
                val name = String(header, 0, 100, Charsets.UTF_8).trimEnd('\u0000').trim()
                val sizeOctal = String(header, 124, 12, Charsets.UTF_8).trimEnd('\u0000', ' ').trim()
                val size = sizeOctal.toLongOrNull(8) ?: 0L
                val typeFlag = header[156].toInt().toChar()
                if (name.isNotEmpty() && !name.startsWith("pax_global_header")) {
                    val out = File(root, name).canonicalFile
                    if (out.path.startsWith(root.path + File.separator)) {
                        if (typeFlag == '5' || name.endsWith("/")) {
                            out.mkdirs()
                        } else if (typeFlag == '0' || typeFlag == '\u0000') {
                            out.parentFile?.mkdirs()
                            FileOutputStream(out).use { fos ->
                                copyExact(gzip, fos, size)
                            }
                        } else {
                            skipExact(gzip, size)
                        }
                    } else {
                        skipExact(gzip, size)
                    }
                } else {
                    skipExact(gzip, size)
                }
                val remainder = (512 - (size % 512)) % 512
                if (remainder > 0) skipExact(gzip, remainder)
            }
        }
    }

    private fun readFully(input: java.io.InputStream, buf: ByteArray): Int {
        var offset = 0
        while (offset < buf.size) {
            val n = input.read(buf, offset, buf.size - offset)
            if (n <= 0) break
            offset += n
        }
        return offset
    }

    private fun copyExact(input: java.io.InputStream, output: java.io.OutputStream, bytes: Long) {
        val buf = ByteArray(16 * 1024)
        var remaining = bytes
        while (remaining > 0) {
            val toRead = minOf(buf.size.toLong(), remaining).toInt()
            val n = input.read(buf, 0, toRead)
            if (n <= 0) break
            output.write(buf, 0, n)
            remaining -= n
        }
    }

    private fun skipExact(input: java.io.InputStream, bytes: Long) {
        val buf = ByteArray(8 * 1024)
        var remaining = bytes
        while (remaining > 0) {
            val toRead = minOf(buf.size.toLong(), remaining).toInt()
            val n = input.read(buf, 0, toRead)
            if (n <= 0) break
            remaining -= n
        }
    }

    private fun normalizeSingleRootDir(stagingDir: File) {
        val children = stagingDir.listFiles().orEmpty()
        if (children.size == 1 && children.first().isDirectory && resolveLibJvm(stagingDir) == null) {
            val inner = children.first()
            inner.listFiles().orEmpty().forEach { child ->
                child.renameTo(File(stagingDir, child.name))
            }
            inner.deleteRecursively()
        }
    }

    private fun applyExecutablePermissions(root: File) {
        root.walkTopDown().forEach { file ->
            if (file.isFile && (file.extension == "so" || file.parentFile?.name == "bin")) {
                file.setReadable(true, false)
                file.setExecutable(true, false)
            }
        }
    }
}
