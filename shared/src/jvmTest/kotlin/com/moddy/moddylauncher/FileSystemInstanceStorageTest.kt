package com.moddy.moddylauncher

import com.moddy.moddylauncher.core.config.InstancePaths
import com.moddy.moddylauncher.data.local.FileSystemInstanceRepository
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.VersionType
import com.moddy.moddylauncher.domain.usecase.DeleteInstanceUseCase
import com.moddy.moddylauncher.domain.usecase.SaveInstanceUseCase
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

class FileSystemInstanceStorageTest {

    @Test
    fun sanitizeAndAllocateUniqueFolderNamesAcrossCollisionsAndReservedNames() {
        assertEquals("mi-perfil-1.21", InstancePaths.sanitizeFolderName("Mi Perfil 1.21!"))
        assertEquals("survival-smp", InstancePaths.sanitizeFolderName("  Surv\u00EDval / SMP: *?  "))
        assertEquals("con-profile", InstancePaths.sanitizeFolderName("CON"))
        assertEquals("instance", InstancePaths.sanitizeFolderName("   !!!   "))

        val tempDir = Files.createTempDirectory("moddy-slug-test").toFile()
        try {
            val first = InstancePaths.allocateUniqueFolderName("Mi Perfil", tempDir)
            assertEquals("mi-perfil", first)
            File(tempDir, first).mkdirs()

            val second = InstancePaths.allocateUniqueFolderName("Mi Perfil", tempDir)
            assertEquals("mi-perfil-2", second)
            File(tempDir, second).mkdirs()

            val third = InstancePaths.allocateUniqueFolderName("mi perfil", tempDir)
            assertEquals("mi-perfil-3", third)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun fileSystemRepositoryPersistsAutonomousInstanceJsonAndHandlesCollisions() {
        val tempProfiles = Files.createTempDirectory("moddy-fs-repo-test").toFile()
        try {
            val repo = FileSystemInstanceRepository(profilesDir = tempProfiles)
            val save = SaveInstanceUseCase(repo)
            val delete = DeleteInstanceUseCase(repo, profilesRoot = tempProfiles)

            val first = save(
                InstanceData(
                    instanceName = "Mi Perfil",
                    versionFilter = VersionType.release.name,
                    clientFilter = ClientType.fabric.name,
                    version = "1.21.4",
                    loaderVersion = "0.16.10",
                ),
            )
            assertEquals("mi-perfil", first.directory)
            assertTrue(File(tempProfiles, "mi-perfil/instance.json").isFile)

            val second = save(
                InstanceData(
                    instanceName = "Mi Perfil",
                    versionFilter = VersionType.release.name,
                    clientFilter = ClientType.vanilla.name,
                    version = "1.21.4",
                ),
            )
            assertEquals("mi-perfil-2", second.directory)
            assertTrue(File(tempProfiles, "mi-perfil-2/instance.json").isFile)

            // Reload from a brand new repository instance (no DB at all)
            val reloaded = FileSystemInstanceRepository(profilesDir = tempProfiles).getAll()
            assertEquals(2, reloaded.size)
            assertEquals(listOf("mi-perfil", "mi-perfil-2"), reloaded.map { it.directory })

            // Update instance name preserves its existing folder on disk
            save(first.copy(instanceName = "Mi Perfil Renombrado"))
            val updated = FileSystemInstanceRepository(profilesDir = tempProfiles).getById(first.id)
            assertNotNull(updated)
            assertEquals("Mi Perfil Renombrado", updated.instanceName)
            assertEquals("mi-perfil", updated.directory)

            // Delete removes folder cleanly without affecting sibling
            delete(first.id)
            assertFalse(File(tempProfiles, "mi-perfil").exists())
            assertTrue(File(tempProfiles, "mi-perfil-2/instance.json").isFile)
        } finally {
            tempProfiles.deleteRecursively()
        }
    }

    @Test
    fun autoDiscoveryDetectsUnmanagedLegacyAndModdedFoldersAndIgnoresJunk() {
        val tempProfiles = Files.createTempDirectory("moddy-autodiscover-test").toFile()
        try {
            // 1. Legacy numeric folder `profiles/2` missing from any DB, containing options.txt and a Fabric mod
            val legacyDir = File(tempProfiles, "2").apply { mkdirs() }
            File(legacyDir, "options.txt").writeText("fov:90")
            val modsDir = File(legacyDir, "mods").apply { mkdirs() }
            ZipOutputStream(FileOutputStream(File(modsDir, "sodium.jar"))).use { zos ->
                zos.putNextEntry(ZipEntry("fabric.mod.json"))
                zos.write("""{"id":"sodium"}""".toByteArray())
                zos.closeEntry()
            }

            // 2. Named unmanaged folder with saves/world
            val namedDir = File(tempProfiles, "survival-1.20.1").apply { mkdirs() }
            val worldDir = File(namedDir, "saves/MyWorld").apply { mkdirs() }
            File(worldDir, "level.dat").writeBytes(byteArrayOf(1, 2, 3))

            // 3. Junk that MUST be ignored: empty folder, temp folder, hidden folder, stray file
            File(tempProfiles, "empty-folder").mkdirs()
            File(tempProfiles, "tmp").apply { mkdirs(); File(this, "options.txt").writeText("ignore") }
            File(tempProfiles, ".hidden").apply { mkdirs(); File(this, "options.txt").writeText("ignore") }
            File(tempProfiles, "notes.txt").writeText("stray file")

            val repo = FileSystemInstanceRepository(profilesDir = tempProfiles)
            val discovered = repo.getAll()

            assertEquals(2, discovered.size)

            val legacy = discovered.firstOrNull { it.directory == "2" }
            assertNotNull(legacy)
            assertEquals(2, legacy.id)
            assertEquals("Instance 2", legacy.instanceName)
            assertEquals(ClientType.fabric.name, legacy.clientFilter)
            assertTrue(File(legacyDir, "instance.json").isFile, "instance.json must be auto-generated")

            val named = discovered.firstOrNull { it.directory == "survival-1.20.1" }
            assertNotNull(named)
            assertEquals("Survival 1.20.1", named.instanceName)
            assertEquals("1.20.1", named.version)
            assertTrue(File(namedDir, "instance.json").isFile)

            // Ignored directories must NOT receive an instance.json
            assertFalse(File(tempProfiles, "empty-folder/instance.json").exists())
            assertFalse(File(tempProfiles, "tmp/instance.json").exists())
            assertFalse(File(tempProfiles, ".hidden/instance.json").exists())
        } finally {
            tempProfiles.deleteRecursively()
        }
    }

    @Test
    fun initialSetupFlagPersistsAndDeletedInstancesAreNeverRegenerated() {
        val tempDir = Files.createTempDirectory("moddy-legacy-once-test").toFile()
        val profilesDir = File(tempDir, "profiles").apply { mkdirs() }
        val settingsFile = File(tempDir, "settings.json")
        try {
            val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true }
            val settingsRepo = com.moddy.moddylauncher.data.local.SettingsRepositoryImpl(json = json, file = settingsFile)
            assertFalse(settingsRepo.getSettings().hasCreatedLegacyTest)

            val firstLaunchRepo = FileSystemInstanceRepository(
                profilesDir = profilesDir,
                json = json,
                settingsRepository = settingsRepo,
            )
            assertEquals(0, firstLaunchRepo.getAll().size)
            assertTrue(settingsRepo.getSettings().hasCreatedLegacyTest)

            val save = SaveInstanceUseCase(firstLaunchRepo)
            val created = save(
                InstanceData(
                    instanceName = "Legacy Test",
                    versionFilter = VersionType.release.name,
                    clientFilter = ClientType.vanilla.name,
                    version = "1.21.4",
                ),
            )
            // Populate real Minecraft files inside the instance folder to verify auto-discovery
            // does NOT resurrect the instance during DeleteInstanceUseCase
            val createdDir = InstancePaths.resolveProfileDir(created, profilesDir)
            File(createdDir, "options.txt").writeText("fov:90")
            File(createdDir, "mods").apply { mkdirs(); File(this, "example.jar").writeText("jar") }
            File(createdDir, "saves/World1").apply { mkdirs(); File(this, "level.dat").writeBytes(byteArrayOf(1, 2, 3)) }
            assertEquals(1, firstLaunchRepo.getAll().size)

            val deleteUseCase = DeleteInstanceUseCase(firstLaunchRepo, profilesRoot = profilesDir)
            deleteUseCase(created.id)
            assertFalse(createdDir.exists(), "Instance directory must be permanently deleted from disk")
            assertEquals(0, firstLaunchRepo.getAll().size, "Deleted instance must not be resurrected by auto-discovery")

            val reloadedSettingsRepo = com.moddy.moddylauncher.data.local.SettingsRepositoryImpl(json = json, file = settingsFile)
            assertTrue(reloadedSettingsRepo.getSettings().hasCreatedLegacyTest)

            val secondLaunchRepo = FileSystemInstanceRepository(
                profilesDir = profilesDir,
                json = json,
                settingsRepository = reloadedSettingsRepo,
            )
            assertEquals(0, secondLaunchRepo.getAll().size)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun accountBackedUserRepositoryReadsAndWritesViaAccountsJson() {
        val tempDir = Files.createTempDirectory("moddy-user-repo-test").toFile()
        try {
            val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true }
            val fakeMs = object : com.moddy.moddylauncher.domain.repository.MicrosoftAuthRepository {
                override suspend fun requestDeviceCode() = error("unused")
                override suspend fun completeDeviceCodeLogin(
                    codeInfo: com.moddy.moddylauncher.domain.model.MicrosoftDeviceCodeInfo,
                    onStep: (com.moddy.moddylauncher.domain.model.MicrosoftAuthStep) -> Unit,
                ) = error("unused")
                override suspend fun refreshAccount(account: com.moddy.moddylauncher.domain.model.MinecraftAccount) = account
                override suspend fun applySkinToProfile(
                    account: com.moddy.moddylauncher.domain.model.MinecraftAccount,
                    skinPngBytes: ByteArray,
                    variant: String,
                ) = account
            }
            val accountsFile = File(tempDir, "accounts.json")
            val accountRepo = com.moddy.moddylauncher.data.local.AccountRepositoryImpl(
                userRepository = null,
                microsoftAuthRepository = fakeMs,
                json = json,
                file = accountsFile,
            )
            val userRepo = com.moddy.moddylauncher.data.local.AccountBackedUserRepository(accountRepo)

            assertEquals(null, userRepo.getUser())
            userRepo.saveUser(com.moddy.moddylauncher.domain.model.UserData(uuid = "u-123", username = "Steve"))
            assertEquals("Steve", userRepo.getUser()?.username)
            assertEquals("Steve", accountRepo.observeActiveAccount().value?.username)
            assertTrue(accountsFile.isFile)

            userRepo.deleteUser()
            assertEquals(null, userRepo.getUser())
            assertEquals(null, accountRepo.observeActiveAccount().value)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
