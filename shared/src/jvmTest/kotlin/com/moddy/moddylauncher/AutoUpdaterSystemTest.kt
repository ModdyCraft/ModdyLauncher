package com.moddy.moddylauncher

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.updater.AutoUpdaterManager
import com.moddy.moddylauncher.data.remote.GitHubUpdaterRepositoryImpl
import com.moddy.moddylauncher.domain.model.GitHubReleaseAsset
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AutoUpdaterSystemTest {

    @Test
    fun selectPortableAssetPicksCorrectOsAndArchArchive() {
        val assets = listOf(
            GitHubReleaseAsset("ModdyLauncher-1.2.27-windows-x64.zip", "https://example/win.zip", 100),
            GitHubReleaseAsset("ModdyLauncher-1.2.27-linux-x64.tar.gz", "https://example/linux-x64.tar.gz", 100),
            GitHubReleaseAsset("ModdyLauncher-1.2.27-linux-arm64.tar.gz", "https://example/linux-arm64.tar.gz", 100),
            GitHubReleaseAsset("ModdyLauncher-1.2.27-macos-arm64.tar.gz", "https://example/mac-arm64.tar.gz", 100),
        )
        assertEquals(
            "ModdyLauncher-1.2.27-windows-x64.zip",
            GitHubUpdaterRepositoryImpl.selectPortableAsset(assets, isWindows = true, isMac = false, osArch = "amd64")?.name,
        )
        assertEquals(
            "ModdyLauncher-1.2.27-linux-arm64.tar.gz",
            GitHubUpdaterRepositoryImpl.selectPortableAsset(assets, isWindows = false, isMac = false, osArch = "aarch64")?.name,
        )
        assertEquals(
            "ModdyLauncher-1.2.27-macos-arm64.tar.gz",
            GitHubUpdaterRepositoryImpl.selectPortableAsset(assets, isWindows = false, isMac = true, osArch = "arm64")?.name,
        )
    }

    @Test
    fun bundledAutoUpdaterSyncsSelfUpdatesAndAppliesPortableZipDeletingArchive() {
        val tempDir = Files.createTempDirectory("moddy-autoupdater-e2e").toFile()
        try {
            val updaterDir = File(tempDir, "updater")
            val installedJar = AutoUpdaterManager.syncBundledUpdater(updaterDir)
            assertNotNull(installedJar, "Bundled autoupdater.jar must be embedded in resources")
            assertTrue(installedJar.isFile && installedJar.length() > 10_000L)
            val originalHash = AutoUpdaterManager.sha256Hex(installedJar)

            // Corrupt the installed jar to verify self-update overwrites outdated/corrupted copy
            installedJar.writeText("outdated-binary")
            val resynced = AutoUpdaterManager.syncBundledUpdater(updaterDir)
            assertNotNull(resynced)
            assertEquals(originalHash, AutoUpdaterManager.sha256Hex(resynced))

            // Prepare fake install dir with old app file + protected user data
            val installDir = File(tempDir, "install").apply { mkdirs() }
            File(installDir, "app/ModdyLauncher.jar").apply { parentFile.mkdirs(); writeText("old-v1") }
            File(installDir, "settings.json").writeText("""{"language":"es"}""")
            File(installDir, "profiles/my-world/instance.json").apply { parentFile.mkdirs(); writeText("""{"id":1}""") }

            // Create portable update zip containing a wrapper folder + updated jar + attempted overwrite of settings.json
            val archiveZip = File(tempDir, "ModdyLauncher-1.2.27-windows-x64.zip")
            ZipOutputStream(FileOutputStream(archiveZip)).use { zos ->
                zos.putNextEntry(ZipEntry("ModdyLauncher/app/ModdyLauncher.jar"))
                zos.write("new-v2".toByteArray(Charsets.UTF_8))
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("ModdyLauncher/settings.json"))
                zos.write("""{"language":"corrupted"}""".toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            val archiveSha = AutoUpdaterManager.sha256Hex(archiveZip)
            val logFile = File(tempDir, "logs/updater.log")
            val javaExe = LauncherPaths.resolveJavaExecutable(File(System.getProperty("java.home")))

            // Execute the real standalone autoupdater.jar with a non-existent relaunch path (so it exits cleanly after apply)
            val proc = ProcessBuilder(
                javaExe.absolutePath,
                "-Dfile.encoding=UTF-8",
                "-jar",
                resynced.absolutePath,
                "--archive",
                archiveZip.absolutePath,
                "--install-dir",
                installDir.absolutePath,
                "--relaunch",
                File(installDir, "NonExistentForTest.exe").absolutePath,
                "--pid",
                "-1",
                "--log-file",
                logFile.absolutePath,
                "--sha256",
                archiveSha,
            ).redirectErrorStream(true).start()

            val exitCode = proc.waitFor()
            assertEquals(0, exitCode, "autoupdater.jar must exit 0. Log:\n${logFile.takeIf { it.exists() }?.readText().orEmpty()}")

            // App file was updated
            assertEquals("new-v2", File(installDir, "app/ModdyLauncher.jar").readText(Charsets.UTF_8))
            // User data was preserved untouched
            assertEquals("""{"language":"es"}""", File(installDir, "settings.json").readText(Charsets.UTF_8))
            assertTrue(File(installDir, "profiles/my-world/instance.json").isFile)
            // Downloaded update archive was deleted on success
            assertFalse(archiveZip.exists(), "Downloaded update archive must be deleted after successful update")
            // Updater log was written
            assertTrue(logFile.isFile && logFile.readText(Charsets.UTF_8).contains("Update completed successfully"))
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
