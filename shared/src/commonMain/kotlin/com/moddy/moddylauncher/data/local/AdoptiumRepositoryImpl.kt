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
        com.moddy.moddylauncher.core.platform.ensurePlatformJavaRuntime(version, output)?.let {
            return it
        }

        val destination = File(LauncherPaths.javaJRE, "$version-jre")
        val existingJava = LauncherPaths.resolveJavaExecutable(destination)

        if (destination.exists() && existingJava.exists()) {
            output("[JRE] JRE $version ready (${existingJava.absolutePath})")
            return existingJava
        }

        val os = getAdoptiumOS()
        val arch = getAdoptiumArch()

        val asset = api.getAssetsById(id = version, arch = arch, os = os)
            ?: error("No se encontro JRE $version para $os/$arch en Adoptium.")

        val packageInfo = asset.binary.packageX
        val archiveFile = File(LauncherPaths.javaJRE, packageInfo.name)

        downloader.downloadFile(
            url = packageInfo.link,
            destination = archiveFile,
            output = output,
            expectedSha256 = packageInfo.checksum.takeIf { it.isNotBlank() },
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
        else -> error("Arquitectura no soportada")
    }
}
