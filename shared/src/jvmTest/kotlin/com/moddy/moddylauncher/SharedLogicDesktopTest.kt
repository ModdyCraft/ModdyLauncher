package com.moddy.moddylauncher

import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.util.ByteFormatter
import com.moddy.moddylauncher.core.util.LaunchArgResolver
import com.moddy.moddylauncher.data.download.DownloadStateTrackerImpl
import com.moddy.moddylauncher.data.local.MinecraftLauncherImpl
import com.moddy.moddylauncher.data.local.SettingsRepositoryImpl
import com.moddy.moddylauncher.data.remote.GitHubUpdaterRepositoryImpl
import com.moddy.moddylauncher.domain.model.AppTheme
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.GitHubReleaseAsset
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.InstanceIcon
import com.moddy.moddylauncher.domain.model.UserData
import com.moddy.moddylauncher.domain.model.VersionType
import com.moddy.moddylauncher.domain.repository.InstanceRepository
import com.moddy.moddylauncher.domain.repository.UserRepository
import com.moddy.moddylauncher.domain.usecase.CreateUserUseCase
import com.moddy.moddylauncher.domain.usecase.DeleteInstanceUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstancesUseCase
import com.moddy.moddylauncher.domain.usecase.SaveInstanceUseCase
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SharedLogicDesktopTest {

    @Test
    fun sanitizeUsernameTrimsReplacesSpacesAndEnforcesMaxLength() {
        assertEquals("Moddy_Player_01", CreateUserUseCase.sanitizeUsername("  Moddy  Player 01  "))
        assertEquals("SixteenCharsMax1", CreateUserUseCase.sanitizeUsername("SixteenCharsMax123456789"))
        assertEquals("Clean_Name", CreateUserUseCase.sanitizeUsername("Clean!@# Name$%"))
    }

    @Test
    fun createUserPreservesUuidOnRenameAndRejectsBlank() {
        val repo = InMemoryUserRepository()
        val createUser = CreateUserUseCase(repo)

        val first = createUser("Alex")
        val renamed = createUser("Alex_Pro")

        assertEquals("Alex_Pro", renamed.username)
        assertEquals(first.uuid, renamed.uuid)
        assertFailsWith<IllegalArgumentException> { createUser("   ") }
    }

    @Test
    fun instanceUseCasesSaveListIconAndDelete() {
        val repo = InMemoryInstanceRepository()
        val save = SaveInstanceUseCase(repo)
        val getAll = GetInstancesUseCase(repo)
        val delete = DeleteInstanceUseCase(repo)

        save(
            InstanceData(
                instanceName = "Survival",
                versionFilter = VersionType.release.name,
                clientFilter = ClientType.vanilla.name,
                version = "1.21.4",
                iconKey = InstanceIcon.SURVIVAL.key,
            ),
        )
        assertEquals(1, getAll().size)
        assertEquals("survival", getAll().first().iconKey)

        val created = getAll().first()
        save(created.copy(instanceName = "Hardcore", iconKey = InstanceIcon.HARDCORE.key))
        assertEquals("Hardcore", getAll().first().instanceName)
        assertEquals("hardcore", getAll().first().iconKey)

        delete(created.id)
        assertEquals(0, getAll().size)
    }

    @Test
    fun settingsRepositoryPersistsThemeRamAndCompatibilityFlags() {
        val tempDir = Files.createTempDirectory("moddy-settings-test").toFile()
        val settingsFile = File(tempDir, "settings.json")
        val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

        val repo = SettingsRepositoryImpl(json = json, file = settingsFile)
        repo.updateSettings {
            it.copy(
                theme = AppTheme.BLOOD_HARVEST,
                defaultRamGb = 8,
                defaultJvmArgs = AppConfig.buildDefaultJvmArgs(8),
                enableSnapshots = false,
                enableOldVersions = true,
            )
        }

        val reloaded = SettingsRepositoryImpl(json = json, file = settingsFile).getSettings()
        assertEquals(AppTheme.BLOOD_HARVEST, reloaded.theme)
        assertEquals(8, reloaded.defaultRamGb)
        assertFalse(reloaded.enableSnapshots)
        assertTrue(reloaded.enableOldVersions)

        val allowed = VersionType.availableFor(reloaded.enableSnapshots, reloaded.enableOldVersions)
        assertEquals(listOf(VersionType.release, VersionType.old_beta, VersionType.old_alpha), allowed)

        tempDir.deleteRecursively()
    }

    @Test
    fun githubUpdaterVersionComparisonAndPlatformAssetSelection() {
        assertTrue(GitHubUpdaterRepositoryImpl.isNewerVersion("v1.0.2", "1.0.2-beta"))
        assertTrue(GitHubUpdaterRepositoryImpl.isNewerVersion("v1.1.0", "1.0.9"))
        assertTrue(GitHubUpdaterRepositoryImpl.isNewerVersion("1.0.10", "1.0.2"))
        assertFalse(GitHubUpdaterRepositoryImpl.isNewerVersion("v1.0.2-beta", "1.0.2"))
        assertFalse(GitHubUpdaterRepositoryImpl.isNewerVersion("v1.0.2", "1.0.2"))

        val assets = listOf(
            GitHubReleaseAsset("ModdyLauncher-1.1.0.msi", "https://example/win.msi", 100),
            GitHubReleaseAsset("ModdyLauncher-1.1.0.deb", "https://example/linux.deb", 100),
            GitHubReleaseAsset("ModdyLauncher-1.1.0.dmg", "https://example/mac.dmg", 100),
        )
        assertEquals("ModdyLauncher-1.1.0.msi", GitHubUpdaterRepositoryImpl.selectPlatformAsset(assets, isWindows = true, isMac = false)?.name)
        assertEquals("ModdyLauncher-1.1.0.dmg", GitHubUpdaterRepositoryImpl.selectPlatformAsset(assets, isWindows = false, isMac = true)?.name)
        assertEquals("ModdyLauncher-1.1.0.deb", GitHubUpdaterRepositoryImpl.selectPlatformAsset(assets, isWindows = false, isMac = false)?.name)
    }

    @Test
    fun downloadStateTrackerTransitionsCleanly() {
        val tracker = DownloadStateTrackerImpl()
        assertFalse(tracker.state.value.isActive)

        tracker.start(instanceId = 5, title = "Survival", stage = "Descargando...")
        assertTrue(tracker.state.value.isActive)
        assertEquals(5, tracker.state.value.instanceId)

        tracker.updateProgress("Librerias", "10 / 20", 0.5f)
        assertEquals(0.5f, tracker.state.value.progress)

        tracker.complete("Listo")
        assertFalse(tracker.state.value.isActive)
        assertTrue(tracker.state.value.completed)
    }

    @Test
    fun launchArgResolverAndLegacyArgsWorkForOldVersions() {
        assertEquals(-1, LaunchArgResolver.compareVersions("10.0.1", "10.0.2"))
        assertEquals(0, LaunchArgResolver.compareVersions("1.21", "1.21.0"))
        assertEquals(1, LaunchArgResolver.compareVersions("11.0", "10.0.19045"))

        val userRepo = InMemoryUserRepository().apply {
            saveUser(UserData(username = "Zoey", uuid = "uuid-zoey"))
        }
        val launcher = MinecraftLauncherImpl(userRepo)
        val legacyArgs = launcher.buildLegacyGameArgs(
            minecraftArguments = "--username \${auth_player_name} --version \${version_name} --userProperties \${user_properties} --userType \${user_type}",
            assetIndex = "1.8",
            versionId = "1.8.9",
            directory = "legacy-test",
            versionType = "release",
            width = "1280",
            height = "720",
        )
        assertTrue(legacyArgs.contains("Zoey"))
        assertTrue(legacyArgs.contains("1.8.9"))
        assertTrue(legacyArgs.contains("{}"))
        assertTrue(legacyArgs.contains("legacy"))
        assertTrue(legacyArgs.contains("--width"))
        assertTrue(legacyArgs.contains("1280"))
    }

    @Test
    fun byteFormatterFormatsHumanReadableSizes() {
        assertEquals("512 B", ByteFormatter.format(512))
        assertEquals("1.00 KB", ByteFormatter.format(1024))
        assertEquals("2.00 MB", ByteFormatter.format(2L * 1024 * 1024))
        assertEquals("Unknown", ByteFormatter.format(-1))
    }

    private class InMemoryUserRepository : UserRepository {
        private var stored: UserData? = null
        override fun getUser(): UserData? = stored
        override fun saveUser(user: UserData) { stored = user }
        override fun deleteUser() { stored = null }
    }

    private class InMemoryInstanceRepository : InstanceRepository {
        private val items = mutableListOf<InstanceData>()
        private var nextId = 1

        override fun getAll(): List<InstanceData> = items.toList()
        override fun getById(id: Int): InstanceData? = items.find { it.id == id }
        override fun insert(instance: InstanceData) {
            items += instance.copy(id = nextId++)
        }

        override fun update(instance: InstanceData) {
            val idx = items.indexOfFirst { it.id == instance.id }
            if (idx >= 0) items[idx] = instance
        }

        override fun delete(id: Int) {
            items.removeAll { it.id == id }
        }
    }
}