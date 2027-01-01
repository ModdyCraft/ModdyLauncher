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
import kotlin.test.assertNull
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
    fun selectAssetReturnsNullWhenCurrentOsOrArchAssetIsMissing() {
        val linuxOnlyAssets = listOf(
            GitHubReleaseAsset("ModdyLauncher-1.3.1-linux-x64.tar.gz", "https://example/linux-x64.tar.gz", 100),
            GitHubReleaseAsset("ModdyLauncher-1.3.1-linux-x64.deb", "https://example/linux-x64.deb", 100),
        )
        assertNull(
            GitHubUpdaterRepositoryImpl.selectPortableAsset(linuxOnlyAssets, isWindows = true, isMac = false, osArch = "amd64"),
        )
        assertNull(
            GitHubUpdaterRepositoryImpl.selectPlatformAsset(linuxOnlyAssets, isWindows = true, isMac = false, osArch = "amd64"),
        )

        val macX64Only = listOf(
            GitHubReleaseAsset("ModdyLauncher-1.3.1-macos-x64.tar.gz", "https://example/mac-x64.tar.gz", 100),
            GitHubReleaseAsset("ModdyLauncher-1.3.1-macos-x64.dmg", "https://example/mac-x64.dmg", 100),
        )
        assertNull(
            GitHubUpdaterRepositoryImpl.selectPortableAsset(macX64Only, isWindows = false, isMac = true, osArch = "arm64"),
        )
        assertNull(
            GitHubUpdaterRepositoryImpl.selectPlatformAsset(macX64Only, isWindows = false, isMac = true, osArch = "arm64"),
        )
    }

    @Test
    fun resolveJavaExecutableOrNullHandlesStrippedJpackageRuntimeAndFallbacks() {
        val tempDir = Files.createTempDirectory("moddy-java-resolve-test").toFile()
        try {
            // Simulate a jpackage runtime without bin/javaw.exe or bin/java.exe
            val strippedRuntime = File(tempDir, "runtime").apply { File(this, "bin").mkdirs() }
            val fakeLauncherExe = File(tempDir, "ModdyLauncher.exe").apply { writeText("exe") }
            val emptyManagedJre = File(tempDir, "jre").apply { mkdirs() }

            val noneFound = AutoUpdaterManager.resolveJavaExecutableOrNull(
                currentProcessCmd = fakeLauncherExe.absolutePath,
                javaHomeProp = strippedRuntime.absolutePath,
                managedJreDir = emptyManagedJre,
                envJavaHome = null,
                envPath = "",
                isWindows = true,
                isMac = false,
            )
            assertNull(noneFound, "Must return null instead of a non-existent runtime/bin/javaw.exe path")

            // Add managed JREs (17 and 21) and verify it prefers the newest existing one
            val jre17Java = File(emptyManagedJre, "17-jre/bin/javaw.exe").apply { parentFile.mkdirs(); writeText("17") }
            val jre21Java = File(emptyManagedJre, "21-jre/bin/javaw.exe").apply { parentFile.mkdirs(); writeText("21") }
            val resolvedManaged = AutoUpdaterManager.resolveJavaExecutableOrNull(
                currentProcessCmd = fakeLauncherExe.absolutePath,
                javaHomeProp = strippedRuntime.absolutePath,
                managedJreDir = emptyManagedJre,
                envJavaHome = null,
                envPath = "",
                isWindows = true,
                isMac = false,
            )
            assertEquals(jre21Java.canonicalPath, resolvedManaged?.canonicalPath)
            assertTrue(jre17Java.isFile)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun windowsVisibleRunnerAppliesPortableZipWithSpacesInPathsAndPreservesUserData() {
        if (!LauncherPaths.isWindows) return
        val tempDir = Files.createTempDirectory("moddy ps updater e2e").toFile()
        try {
            val updaterDir = File(tempDir, "updater dir").apply { mkdirs() }
            val installDir = File(tempDir, "Program Files Mock/Moddy Launcher").apply { mkdirs() }
            File(installDir, "app/ModdyLauncher.jar").apply { parentFile.mkdirs(); writeText("old-v1") }
            File(installDir, "settings.json").writeText("""{"language":"es"}""")
            File(installDir, "profiles/my-world/instance.json").apply { parentFile.mkdirs(); writeText("""{"id":1}""") }

            val archiveZip = File(tempDir, "updates folder/ModdyLauncher-1.3.2-windows-x64.zip").apply {
                parentFile.mkdirs()
            }
            ZipOutputStream(FileOutputStream(archiveZip)).use { zos ->
                zos.putNextEntry(ZipEntry("ModdyLauncher/app/ModdyLauncher.jar"))
                zos.write("new-v2".toByteArray(Charsets.UTF_8))
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("ModdyLauncher/settings.json"))
                zos.write("""{"language":"corrupted"}""".toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            val archiveSha = AutoUpdaterManager.sha256Hex(archiveZip)
            val logFile = File(updaterDir, "update.log")

            val scriptFile = AutoUpdaterManager.writeWindowsUpdateRunnerScript(
                updaterDir = updaterDir,
                archiveFile = archiveZip,
                installDir = installDir,
                relaunchExe = File(installDir, "NonExistentForTest.exe"),
                parentPid = -1L,
                logFile = logFile,
                expectedSha256 = archiveSha,
                javaExe = null,
                updaterJar = null,
                isElevated = false,
                skipRelaunch = true,
                pauseOnError = false,
            )
            assertTrue(scriptFile.isFile)

            // Simulate UAC resetting WorkingDirectory to System32
            val proc = ProcessBuilder(
                "powershell.exe",
                "-NoProfile",
                "-NonInteractive",
                "-ExecutionPolicy",
                "Bypass",
                "-File",
                scriptFile.absolutePath,
            )
                .directory(File(System.getenv("SystemRoot") ?: "C:\\Windows", "System32"))
                .redirectErrorStream(true)
                .start()

            val output = proc.inputStream.bufferedReader().readText()
            val exitCode = proc.waitFor()
            assertEquals(0, exitCode, "Windows visible runner must exit 0. Output:\n$output\nLog:\n${logFile.takeIf { it.exists() }?.readText().orEmpty()}")

            assertEquals("new-v2", File(installDir, "app/ModdyLauncher.jar").readText(Charsets.UTF_8))
            assertEquals("""{"language":"es"}""", File(installDir, "settings.json").readText(Charsets.UTF_8))
            assertTrue(File(installDir, "profiles/my-world/instance.json").isFile)
            assertFalse(archiveZip.exists(), "Downloaded update archive must be deleted after successful update")
            assertTrue(logFile.isFile && logFile.readText(Charsets.UTF_8).contains("Update completed successfully"))
        } finally {
            tempDir.deleteRecursively()
        }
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

    @Test
    fun bundledAutoUpdaterUnwrapsMacAppBundleWithoutNesting() {
        val tempDir = Files.createTempDirectory("moddy-mac-app-e2e").toFile()
        try {
            val updaterDir = File(tempDir, "updater")
            val installedJar = AutoUpdaterManager.syncBundledUpdater(updaterDir)
            assertNotNull(installedJar)

            // Simulate /Applications/ModdyLauncher.app
            val appBundleDir = File(tempDir, "Applications/ModdyLauncher.app").apply { mkdirs() }
            File(appBundleDir, "Contents/app/ModdyLauncher.jar").apply { parentFile.mkdirs(); writeText("old-mac-v1") }

            // Archive contains top-level ModdyLauncher.app/Contents/...
            val archiveZip = File(tempDir, "ModdyLauncher-1.3.3-macos-arm64.zip")
            ZipOutputStream(FileOutputStream(archiveZip)).use { zos ->
                zos.putNextEntry(ZipEntry("ModdyLauncher.app/Contents/app/ModdyLauncher.jar"))
                zos.write("new-mac-v2".toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            val archiveSha = AutoUpdaterManager.sha256Hex(archiveZip)
            val logFile = File(updaterDir, "update.log")
            val javaExe = LauncherPaths.resolveJavaExecutable(File(System.getProperty("java.home")))

            val proc = ProcessBuilder(
                javaExe.absolutePath,
                "-Dfile.encoding=UTF-8",
                "-jar",
                installedJar.absolutePath,
                "--archive",
                archiveZip.absolutePath,
                "--install-dir",
                appBundleDir.absolutePath,
                "--relaunch",
                File(appBundleDir, "Contents/MacOS/ModdyLauncher").absolutePath,
                "--pid",
                "-1",
                "--log-file",
                logFile.absolutePath,
                "--sha256",
                archiveSha,
                "--skip-relaunch",
            ).redirectErrorStream(true).start()

            val exitCode = proc.waitFor()
            assertEquals(0, exitCode, "autoupdater.jar must exit 0 for macOS .app. Log:\n${logFile.takeIf { it.exists() }?.readText().orEmpty()}")

            assertEquals("new-mac-v2", File(appBundleDir, "Contents/app/ModdyLauncher.jar").readText(Charsets.UTF_8))
            assertFalse(File(appBundleDir, "ModdyLauncher.app").exists(), "Must NOT nest ModdyLauncher.app inside ModdyLauncher.app")
            assertFalse(archiveZip.exists(), "Downloaded archive must be deleted on success")
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun unixUpdateScriptsScopeElevationToApplyStepAndPreserveNonRootRelaunch() {
        val tempDir = Files.createTempDirectory("moddy-unix-scripts-test").toFile()
        try {
            val updaterDir = File(tempDir, "updater dir").apply { mkdirs() }
            val archiveFile = File(tempDir, "ModdyLauncher-1.3.3-linux-x64.tar.gz").apply { writeText("tar") }
            val linuxInstallDir = File(tempDir, "opt/moddylauncher").apply { mkdirs() }
            val logFile = File(updaterDir, "update.log")

            val (linuxRun, linuxApply) = AutoUpdaterManager.writeUnixUpdateScripts(
                updaterDir = updaterDir,
                archiveFile = archiveFile,
                installDir = linuxInstallDir,
                relaunchExe = File(linuxInstallDir, "bin/ModdyLauncher"),
                parentPid = 12345L,
                logFile = logFile,
                expectedSha256 = "abc123",
                javaExe = null,
                updaterJar = null,
                isMac = false,
                needsElevation = true,
            )

            val runText = linuxRun.readText(Charsets.UTF_8)
            val applyText = linuxApply.readText(Charsets.UTF_8)

            // Elevation wraps ONLY apply-update.sh via pkexec; relaunch runs outside as normal user
            assertTrue(runText.contains("NEEDS_ELEVATION=1"))
            assertTrue(runText.contains("pkexec /bin/sh \"\$APPLY_SCRIPT\""))
            assertTrue(runText.contains("nohup \"\$RELAUNCH\""))
            assertFalse(runText.contains("sleep 0."), "Must use POSIX integer sleep, not fractional sleep")
            assertTrue(applyText.contains("lib/runtime/bin"))

            // Verify macOS script generation
            val macAppDir = File(tempDir, "Applications/ModdyLauncher.app").apply { mkdirs() }
            val (macRun, macApply) = AutoUpdaterManager.writeUnixUpdateScripts(
                updaterDir = updaterDir,
                archiveFile = archiveFile,
                installDir = macAppDir,
                relaunchExe = File(macAppDir, "Contents/MacOS/ModdyLauncher"),
                parentPid = 12345L,
                logFile = logFile,
                expectedSha256 = "abc123",
                javaExe = null,
                updaterJar = null,
                isMac = true,
                needsElevation = true,
            )
            val macRunText = macRun.readText(Charsets.UTF_8)
            val macApplyText = macApply.readText(Charsets.UTF_8)
            assertTrue(macRunText.contains("IS_MAC=1"))
            assertTrue(macRunText.contains("with administrator privileges"))
            assertTrue(macRunText.contains("open -n \"\$INSTALL_DIR\""))
            assertTrue(macApplyText.contains("xattr -dr com.apple.quarantine"))
            assertTrue(macApplyText.contains("*.app|*.APP"))
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
