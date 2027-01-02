package com.moddy.moddylauncher.data.local

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.domain.repository.AdoptiumApi
import com.moddy.moddylauncher.domain.repository.AdoptiumRepository
import com.moddy.moddylauncher.domain.repository.DownloadRepository
import java.io.File
import java.util.zip.ZipInputStream

class AdoptiumRepositoryImpl(
    private val api: AdoptiumApi,
    private val downloader: DownloadRepository,
) : AdoptiumRepository {

    override suspend fun downloadAdoptium(version: String, output: (String) -> Unit): File {
        val destination = File(LauncherPaths.javaJRE, "$version-jre")
        val existingJava = LauncherPaths.resolveJavaExecutable(destination)

        if (destination.exists() && existingJava.exists()) {
            output("[JRE] JRE $version ready (${existingJava.absolutePath})")
            return existingJava
        }

        val os = getAdoptiumOS()
        val arch = getAdoptiumArch()

        val (downloadUrl, fileName, expectedSha256) = if (version.equals(LEGACY_JAVA8_VERSION, ignoreCase = true)) {
            val ext = if (LauncherPaths.isWindows) "zip" else "tar.gz"
            val legacyUrl = "https://api.adoptium.net/v3/binary/version/$LEGACY_JAVA8_RELEASE_TAG/$os/$arch/jre/hotspot/normal/eclipse"
            Triple(legacyUrl, "OpenJDK8U-jre_${arch}_${os}_hotspot_$LEGACY_JAVA8_VERSION.$ext", null)
        } else {
            val asset = api.getAssetsById(id = version, arch = arch, os = os)
                ?: error("Could not find JRE $version for $os/$arch on Adoptium.")
            val packageInfo = asset.binary.packageX
            Triple(packageInfo.link, packageInfo.name, packageInfo.checksum.takeIf { it.isNotBlank() })
        }

        val archiveFile = File(LauncherPaths.javaJRE, fileName)

        downloader.downloadFile(
            url = downloadUrl,
            destination = archiveFile,
            output = output,
            expectedSha256 = expectedSha256,
        )

        output("[JRE] Extracting ${archiveFile.name}...")

        val stagingDir = File(LauncherPaths.javaJRE, "$version-jre.staging-${System.currentTimeMillis()}")
        try {
            if (archiveFile.name.endsWith(".zip", ignoreCase = true)) {
                extractZip(archiveFile, stagingDir)
            } else {
                extractTarGz(archiveFile, stagingDir)
            }
            if (destination.exists()) {
                destination.deleteRecursively()
            }
            if (!stagingDir.renameTo(destination)) {
                stagingDir.copyRecursively(destination, overwrite = true)
                stagingDir.deleteRecursively()
            }
        } catch (e: Exception) {
            stagingDir.deleteRecursively()
            throw e
        } finally {
            archiveFile.delete()
        }

        val javaExec = LauncherPaths.resolveJavaExecutable(destination)
        if (!LauncherPaths.isWindows && javaExec.exists()) {
            javaExec.setExecutable(true)
        }
        output("[JRE] JRE $version ready (${javaExec.absolutePath})")

        return javaExec
    }

    private fun extractZip(zipFile: File, destination: File) {
        val root = destination.canonicalFile
        root.mkdirs()

        ZipInputStream(zipFile.inputStream().buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val entryName = entry.name.substringAfter("/", "")
                if (entryName.isEmpty()) {
                    zip.closeEntry()
                    continue
                }

                val file = File(root, entryName).canonicalFile
                require(file.path.startsWith(root.path + File.separator)) {
                    "ZIP invalido: ${entry.name}"
                }

                if (entry.isDirectory) {
                    file.mkdirs()
                } else {
                    file.parentFile?.mkdirs()
                    file.outputStream().buffered().use { zip.copyTo(it) }
                }

                zip.closeEntry()
            }
        }
    }

    private fun extractTarGz(archiveFile: File, destination: File) {
        destination.mkdirs()
        val process = ProcessBuilder(
            "tar", "-xzf", archiveFile.absolutePath, "--strip-components=1", "-C", destination.absolutePath
        ).redirectErrorStream(true).start()

        // Drain merged stdout/stderr so tar can never deadlock on a full pipe buffer
        val tarOutput = runCatching { process.inputStream.bufferedReader().use { it.readText() } }.getOrDefault("")
        val exitCode = process.waitFor()
        if (exitCode != 0) {
            error("Error extracting JRE (${archiveFile.name}), exit code: $exitCode${if (tarOutput.isNotBlank()) " — ${tarOutput.take(300)}" else ""}")
        }
    }

    private fun getAdoptiumOS(): String = when {
        LauncherPaths.isWindows -> "windows"
        LauncherPaths.isMac -> "mac"
        LauncherPaths.isLinux -> "linux"
        else -> error("OS no soportado")
    }

    private fun getAdoptiumArch(): String = when (System.getProperty("os.arch").lowercase()) {
        "amd64", "x86_64" -> "x64"
        "x86", "i386", "i686" -> "x86"
        "aarch64", "arm64" -> "aarch64"
        "arm" -> "arm"
        else -> error("Unsupported CPU architecture")
    }

    companion object {
        /**
         * Java 8u312 (< 8u321) runtime used automatically for legacy Forge 1.16.5 (< 36.2.34)
         * builds that crash on modern Java 8u321+ due to `ManifestEntryVerifier.<init>` changes.
         */
        const val LEGACY_JAVA8_VERSION = "8u312"
        const val LEGACY_JAVA8_RELEASE_TAG = "jdk8u312-b07"
    }
}
