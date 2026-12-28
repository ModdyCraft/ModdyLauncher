package com.moddy.moddylauncher

import com.moddy.moddylauncher.core.system.SingleInstanceBridge
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.usecase.ExportInstanceArchiveUseCase
import com.moddy.moddylauncher.domain.usecase.InspectInstanceArchiveUseCase
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ModdyInstIntegrationTest {

    @Test
    fun extractArchiveArgFindsOnlyValidExistingModdyInstFiles() {
        val tempDir = Files.createTempDirectory("moddy-args-test").toFile()
        try {
            val valid = File(tempDir, "pack.moddyinst").apply { writeText("zip") }
            val other = File(tempDir, "readme.txt").apply { writeText("hi") }

            assertNull(SingleInstanceBridge.extractArchiveArg(emptyArray()))
            assertNull(SingleInstanceBridge.extractArchiveArg(arrayOf("--debug", other.absolutePath)))
            assertNull(SingleInstanceBridge.extractArchiveArg(arrayOf(File(tempDir, "missing.moddyinst").absolutePath)))
            assertEquals(
                valid.canonicalFile,
                SingleInstanceBridge.extractArchiveArg(arrayOf("--flag", "\"${valid.absolutePath}\"")),
            )
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun singleInstanceBridgeForwardsModdyInstToPrimaryInstanceAndTriggersFocus() {
        val tempDir = Files.createTempDirectory("moddy-ipc-test").toFile()
        val sampleArchive = File(tempDir, "demo.moddyinst").apply { writeText("data") }
        val primary = SingleInstanceBridge(baseDir = tempDir)
        val secondary = SingleInstanceBridge(baseDir = tempDir)
        try {
            val latch = CountDownLatch(1)
            val focused = AtomicBoolean(false)
            val receivedFile = AtomicReference<File?>(null)

            primary.setHandlers(
                onBringToFront = {
                    focused.set(true)
                    latch.countDown()
                },
                onOpenArchive = { file ->
                    receivedFile.set(file)
                },
            )

            assertTrue(primary.tryAcquireOrForward(null), "First instance must become primary")
            assertFalse(secondary.tryAcquireOrForward(sampleArchive), "Second instance must forward and exit")

            assertTrue(latch.await(3, TimeUnit.SECONDS), "Primary must receive IPC notification promptly")
            assertTrue(focused.get(), "Primary window must be brought to front")
            assertEquals(sampleArchive.canonicalFile, receivedFile.get())
        } finally {
            secondary.close()
            primary.close()
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun inspectInstanceArchiveReadsMetadataModCountAndSavesFlag() {
        val tempDir = Files.createTempDirectory("moddy-inspect-test").toFile()
        try {
            val profilesDir = File(tempDir, "profiles").apply { mkdirs() }
            val inst = InstanceData(
                id = 1,
                instanceName = "Cobblemon Pack",
                versionFilter = "release",
                clientFilter = ClientType.fabric.name,
                version = "1.21.1",
                loaderVersion = "0.16.10",
                directory = "cobblemon-pack",
            )
            val instRoot = File(profilesDir, "cobblemon-pack").apply { mkdirs() }
            File(instRoot, "mods").apply { mkdirs(); File(this, "sodium.jar").writeText("jar1"); File(this, "lithium.jar").writeText("jar2") }
            File(instRoot, "saves/World1").apply { mkdirs(); File(this, "level.dat").writeBytes(ByteArray(32)) }

            val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true }
            val archive = ExportInstanceArchiveUseCase(json)(
                instance = inst,
                destinationFile = File(tempDir, "cobblemon.moddyinst"),
                includeSaves = true,
                profilesDir = profilesDir,
            )

            val preview = InspectInstanceArchiveUseCase(json)(archive)
            assertEquals("Cobblemon Pack", preview.instanceName)
            assertEquals("1.21.1", preview.minecraftVersion)
            assertEquals("Fabric", preview.loaderName)
            assertEquals("0.16.10", preview.loaderVersion)
            assertEquals(2, preview.modCount)
            assertTrue(preview.includesSaves)
            assertTrue(preview.archiveSizeBytes > 0L)
            assertNotNull(preview.archiveFile)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
