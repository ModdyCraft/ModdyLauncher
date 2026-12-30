package com.moddy.moddylauncher

import com.moddy.moddylauncher.core.java.JavaRuntimeDetector
import com.moddy.moddylauncher.core.process.CrashReportAnalyzer
import com.moddy.moddylauncher.core.system.SystemHardware
import com.moddy.moddylauncher.data.download.DownloadRepositoryImpl
import com.moddy.moddylauncher.domain.model.InstalledModFile
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.InstalledResourceMatcher
import com.moddy.moddylauncher.domain.model.ModPlatform
import com.moddy.moddylauncher.domain.model.ModSearchItem
import com.moddy.moddylauncher.domain.model.ResourceType
import com.moddy.moddylauncher.domain.usecase.CreateInstanceBackupUseCase
import com.moddy.moddylauncher.domain.usecase.ListInstanceBackupsUseCase
import com.moddy.moddylauncher.domain.usecase.RestoreInstanceBackupUseCase
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AuditHardeningTest {

    @Test
    fun systemHardwareMemoryProfileComputesSafeBounds() {
        val gib = 1024L * 1024L * 1024L

        val host4 = SystemHardware.computeMemoryProfile(4L * gib)
        assertEquals(4, host4.totalPhysicalGb)
        assertEquals(1, host4.minAllocatableGb)
        assertEquals(3, host4.maxAllocatableGb)
        assertEquals(1, host4.reservedForOsGb)

        val host8 = SystemHardware.computeMemoryProfile(8L * gib)
        assertEquals(8, host8.totalPhysicalGb)
        assertEquals(1, host8.minAllocatableGb)
        assertEquals(6, host8.maxAllocatableGb)
        assertEquals(2, host8.reservedForOsGb)
        assertEquals(4, host8.recommendedGb)

        val host16 = SystemHardware.computeMemoryProfile(16L * gib)
        assertEquals(16, host16.totalPhysicalGb)
        assertEquals(12, host16.maxAllocatableGb)
        assertEquals(4, host16.reservedForOsGb)

        val host32 = SystemHardware.computeMemoryProfile(32L * gib)
        assertEquals(32, host32.totalPhysicalGb)
        assertEquals(24, host32.maxAllocatableGb)
        assertEquals(8, host32.reservedForOsGb)
        assertEquals(8, host32.recommendedGb)
        assertTrue(SystemHardware.ramPresetsForHost(host32).all { it in host32.minAllocatableGb..host32.maxAllocatableGb })

        // Clamping previously saved RAM values & launch JVM flags
        assertEquals(6, SystemHardware.clampRamGb(16, host8))
        assertEquals(1, SystemHardware.clampRamGb(0, host8))
        val clampedArgs = SystemHardware.clampJvmMemoryArgs(listOf("-Xms8G", "-Xmx16G", "-XX:+UseG1GC"), host8)
        assertEquals(listOf("-Xms6G", "-Xmx6G", "-XX:+UseG1GC"), clampedArgs)
    }

    @Test
    fun javaRuntimeDetectorParsesModernAndLegacyVersionOutputs() {
        val java8 = JavaRuntimeDetector.parseJavaVersionOutput(
            """openjdk version "1.8.0_412"
OpenJDK Runtime Environment (Temurin)(build 1.8.0_412-b08)""",
        )
        assertNotNull(java8)
        assertEquals(8, java8.first)
        assertEquals("Eclipse Temurin", java8.third)

        val java21 = JavaRuntimeDetector.parseJavaVersionOutput(
            """openjdk version "21.0.5" 2024-10-15 LTS
OpenJDK Runtime Environment Corretto-21.0.5.11.1 (build 21.0.5+11-LTS)""",
        )
        assertNotNull(java21)
        assertEquals(21, java21.first)
        assertEquals("Amazon Corretto", java21.third)

        val java25 = JavaRuntimeDetector.parseJavaVersionOutput(
            """openjdk version "25.0.2" 2026-01-20
OpenJDK Runtime Environment (build 25.0.2+10)""",
        )
        assertNotNull(java25)
        assertEquals(25, java25.first)
        assertEquals("OpenJDK", java25.third)
    }

    @Test
    fun crashReportAnalyzerIdentifiesCommonFailureCauses() {
        assertNull(CrashReportAnalyzer.analyze(0, listOf("Normal exit"), null, 0L))

        val oom = CrashReportAnalyzer.analyze(
            exitCode = 1,
            consoleLines = listOf("[ERROR] java.lang.OutOfMemoryError: Java heap space"),
            profileDir = null,
            sessionStartedAtMillis = System.currentTimeMillis(),
        )
        assertNotNull(oom)
        assertTrue(oom.title.contains("Memory", ignoreCase = true))

        val wrongJava = CrashReportAnalyzer.analyze(
            exitCode = 1,
            consoleLines = listOf("java.lang.UnsupportedClassVersionError: net/minecraft/client/main/Main has been compiled by a more recent version of the Java Runtime (class file version 65.0)"),
            profileDir = null,
            sessionStartedAtMillis = System.currentTimeMillis(),
        )
        assertNotNull(wrongJava)
        assertTrue(wrongJava.summary.contains("Java 21"))

        val mixin = CrashReportAnalyzer.analyze(
            exitCode = -1,
            consoleLines = listOf("org.spongepowered.asm.mixin.transformer.throwables.MixinTransformerError: An unexpected critical error was encountered"),
            profileDir = null,
            sessionStartedAtMillis = System.currentTimeMillis(),
        )
        assertNotNull(mixin)
        assertTrue(mixin.title.contains("Mixin", ignoreCase = true))
    }

    @Test
    fun installedResourceMatcherAvoidsPrefixFalsePositives() {
        val sodium = ModSearchItem(
            id = "AANobbMI",
            slug = "sodium",
            title = "Sodium",
            description = "",
            author = "jellysquid3",
            downloads = 1000,
            iconUrl = null,
            platform = ModPlatform.MODRINTH,
            resourceType = ResourceType.MOD,
        )
        val installedSodiumExtra = listOf(
            InstalledModFile(
                fileName = "sodium-extra-0.5.4+mc1.20.4.jar",
                displayName = "sodium-extra-0.5.4+mc1.20.4",
                sizeBytes = 1000L,
                enabled = true,
            ),
        )
        assertFalse(InstalledResourceMatcher.isInstalled(sodium, installedSodiumExtra))

        val installedSodium = listOf(
            InstalledModFile(
                fileName = "sodium-0.5.8.jar",
                displayName = "sodium-0.5.8",
                sizeBytes = 1000L,
                enabled = true,
            ),
        )
        assertTrue(InstalledResourceMatcher.isInstalled(sodium, installedSodium))
    }

    @Test
    fun instanceBackupCreateListAndRestoreRoundTrip() {
        val tempRoot = Files.createTempDirectory("moddy-backup-test").toFile()
        try {
            val instance = InstanceData(
                id = 42,
                instanceName = "Survival",
                versionFilter = "release",
                clientFilter = "fabric",
                version = "1.21.4",
            )
            val profileDir = File(tempRoot, "42").apply { mkdirs() }
            val worldFile = File(profileDir, "saves/MyWorld/level.dat").apply {
                parentFile.mkdirs()
                writeText("world-bytes-v1")
            }
            val configFile = File(profileDir, "config/sodium-options.json").apply {
                parentFile.mkdirs()
                writeText("""{"fps":true}""")
            }

            val createBackup = CreateInstanceBackupUseCase()
            val listBackups = ListInstanceBackupsUseCase()
            val restoreBackup = RestoreInstanceBackupUseCase()

            val backup = createBackup(instance, reason = "pre-update", profilesDir = tempRoot)
            assertTrue(backup.file.exists())
            assertEquals(1, listBackups(42, profilesDir = tempRoot).size)

            // Mutate files and verify restore brings original contents back
            worldFile.writeText("corrupted")
            configFile.delete()

            val restoredCount = restoreBackup(42, backup.file, profilesDir = tempRoot)
            assertEquals(2, restoredCount)
            assertEquals("world-bytes-v1", worldFile.readText())
            assertEquals("""{"fps":true}""", configFile.readText())
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun downloadRepositoryVerifiesSha1AndSha256Checksums() {
        val tempFile = Files.createTempFile("moddy-sha-test", ".bin").toFile()
        try {
            tempFile.writeText("ModdyLauncher", Charsets.UTF_8)
            val sha1 = DownloadRepositoryImpl.computeDigestHex(tempFile, "SHA-1")
            val sha256 = DownloadRepositoryImpl.computeDigestHex(tempFile, "SHA-256")
            assertTrue(DownloadRepositoryImpl.verifyChecksum(tempFile, expectedSha1 = sha1, expectedSha256 = null))
            assertTrue(DownloadRepositoryImpl.verifyChecksum(tempFile, expectedSha1 = null, expectedSha256 = sha256))
            assertFalse(DownloadRepositoryImpl.verifyChecksum(tempFile, expectedSha1 = "0000000000000000000000000000000000000000", expectedSha256 = null))
        } finally {
            tempFile.delete()
        }
    }
}
