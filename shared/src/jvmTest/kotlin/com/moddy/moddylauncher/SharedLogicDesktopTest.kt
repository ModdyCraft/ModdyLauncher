package com.moddy.moddylauncher

import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.util.ByteFormatter
import com.moddy.moddylauncher.core.util.LaunchArgResolver
import com.moddy.moddylauncher.core.util.MarkdownToHtmlConverter
import com.moddy.moddylauncher.data.download.DownloadStateTrackerImpl
import com.moddy.moddylauncher.data.local.MinecraftLauncherImpl
import com.moddy.moddylauncher.data.local.ModLoaderRepositoryImpl
import com.moddy.moddylauncher.data.local.SettingsRepositoryImpl
import com.moddy.moddylauncher.data.remote.GitHubUpdaterRepositoryImpl
import com.moddy.moddylauncher.data.remote.ModCatalogRepositoryImpl
import com.moddy.moddylauncher.domain.model.AppTheme
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.CurseForgeFile
import com.moddy.moddylauncher.domain.model.GitHubReleaseAsset
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.InstanceIcon
import com.moddy.moddylauncher.domain.model.InstanceViewMode
import com.moddy.moddylauncher.domain.model.ModPlatform
import com.moddy.moddylauncher.domain.model.ModSearchItem
import com.moddy.moddylauncher.domain.model.ResourceCompatibilityInfo
import com.moddy.moddylauncher.domain.model.ResourceSearchPage
import com.moddy.moddylauncher.domain.model.ResourceType
import com.moddy.moddylauncher.domain.model.UserData
import com.moddy.moddylauncher.domain.model.VersionType
import com.moddy.moddylauncher.domain.repository.InstanceRepository
import com.moddy.moddylauncher.domain.repository.UserRepository
import com.moddy.moddylauncher.domain.usecase.CreateUserUseCase
import com.moddy.moddylauncher.domain.usecase.DeleteInstanceUseCase
import com.moddy.moddylauncher.domain.usecase.DeleteInstanceWorldUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstanceDiskSummaryUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstanceWorldsUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstancesUseCase
import com.moddy.moddylauncher.domain.usecase.GetRecentWorldsUseCase
import com.moddy.moddylauncher.domain.usecase.ResourceCompatibilityMatcher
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
    fun modLoaderHelpersResolveMavenNeoForgeAndForgeMetadata() {
        assertEquals(
            "net/fabricmc/fabric-loader/0.16.10/fabric-loader-0.16.10.jar",
            ModLoaderRepositoryImpl.mavenCoordinateToPath("net.fabricmc:fabric-loader:0.16.10"),
        )
        assertEquals(
            "net/neoforged/neoforge/21.4.80/neoforge-21.4.80-universal.jar",
            ModLoaderRepositoryImpl.mavenCoordinateToPath("net.neoforged:neoforge:21.4.80:universal"),
        )
        assertEquals("21.4.", ModLoaderRepositoryImpl.neoForgePrefixFor("1.21.4"))
        assertEquals("21.0.", ModLoaderRepositoryImpl.neoForgePrefixFor("1.21"))
        assertEquals("20.4.", ModLoaderRepositoryImpl.neoForgePrefixFor("1.20.4"))
        assertEquals(null, ModLoaderRepositoryImpl.neoForgePrefixFor("1.19.4"))

        val xml = """
            <metadata><versioning><versions>
                <version>1.20.1-47.3.0</version>
                <version>1.21.4-54.0.20</version>
            </versions></versioning></metadata>
        """.trimIndent()
        assertEquals(listOf("1.20.1-47.3.0", "1.21.4-54.0.20"), ModLoaderRepositoryImpl.parseForgeMetadataXml(xml))
    }

    @Test
    fun modrinthAndCurseForgeHelpersBuildCorrectQueriesAndUrls() {
        assertEquals(
            """[["project_type:mod"],["versions:1.21.4"],["categories:fabric"]]""",
            ModCatalogRepositoryImpl.buildModrinthFacets(ResourceType.MOD, "1.21.4", ClientType.fabric),
        )
        assertEquals(
            """[["project_type:mod"],["versions:1.21.1"],["categories:neoforge"]]""",
            ModCatalogRepositoryImpl.buildModrinthFacets(ResourceType.MOD, "1.21.1", ClientType.neo_forge),
        )
        assertEquals(
            """[["project_type:modpack"],["versions:1.21.4"],["categories:fabric"]]""",
            ModCatalogRepositoryImpl.buildModrinthFacets(ResourceType.MODPACK, "1.21.4", ClientType.fabric),
        )
        assertEquals(
            """[["project_type:shader"],["versions:1.21.4"]]""",
            ModCatalogRepositoryImpl.buildModrinthFacets(ResourceType.SHADER, "1.21.4", ClientType.fabric),
        )
        assertEquals(
            """[["project_type:resourcepack"],["versions:1.21.4"]]""",
            ModCatalogRepositoryImpl.buildModrinthFacets(ResourceType.RESOURCE_PACK, "1.21.4", ClientType.vanilla),
        )
        assertEquals(1, ModCatalogRepositoryImpl.curseForgeLoaderId(ClientType.forge))
        assertEquals(4, ModCatalogRepositoryImpl.curseForgeLoaderId(ClientType.fabric))
        assertEquals(6, ModCatalogRepositoryImpl.curseForgeLoaderId(ClientType.neo_forge))
        assertEquals(null, ModCatalogRepositoryImpl.curseForgeLoaderId(ClientType.vanilla))

        val directFile = CurseForgeFile(id = 5123456, fileName = "jei.jar", downloadUrl = "https://cdn.example/jei.jar")
        assertEquals("https://cdn.example/jei.jar", ModCatalogRepositoryImpl.resolveCurseForgeDownloadUrl(directFile))

        val fallbackFile = CurseForgeFile(id = 5123456, fileName = "jei.jar", downloadUrl = null)
        assertEquals("https://edge.forgecdn.net/files/5123/456/jei.jar", ModCatalogRepositoryImpl.resolveCurseForgeDownloadUrl(fallbackFile))
    }

    @Test
    fun resourceSearchPageComputesPaginationBounds() {
        val firstPage = ResourceSearchPage(items = emptyList(), page = 0, pageSize = 12, totalHits = 30)
        assertEquals(3, firstPage.totalPages)
        assertFalse(firstPage.hasPrevious)
        assertTrue(firstPage.hasNext)

        val lastPage = ResourceSearchPage(items = emptyList(), page = 2, pageSize = 12, totalHits = 30)
        assertTrue(lastPage.hasPrevious)
        assertFalse(lastPage.hasNext)

        val emptyPage = ResourceSearchPage(items = emptyList(), page = 0, pageSize = 12, totalHits = 0)
        assertEquals(1, emptyPage.totalPages)
        assertFalse(emptyPage.hasPrevious)
        assertFalse(emptyPage.hasNext)
    }

    @Test
    fun getRecentWorldsReturnsTopTwoMostRecentlyModifiedWorlds() {
        val tempProfiles = Files.createTempDirectory("moddy-worlds-test").toFile()
        try {
            val inst1 = InstanceData(id = 1, instanceName = "Survival", versionFilter = "release", clientFilter = "vanilla", version = "1.21.4")
            val inst2 = InstanceData(id = 2, instanceName = "Fabric Modded", versionFilter = "release", clientFilter = "fabric", version = "1.21.1")

            fun createWorld(instanceId: Int, folder: String, modifiedAt: Long, withIcon: Boolean = false) {
                val dir = File(tempProfiles, "$instanceId/saves/$folder").apply { mkdirs() }
                File(dir, "level.dat").apply {
                    writeBytes(byteArrayOf(1, 2, 3))
                    setLastModified(modifiedAt)
                }
                if (withIcon) {
                    File(dir, "icon.png").writeBytes(byteArrayOf(9, 9, 9))
                }
            }

            createWorld(1, "Old_World", 1_700_000_000_000L)
            createWorld(2, "New_Survival", 1_700_000_200_000L, withIcon = true)
            createWorld(1, "Latest_Base", 1_700_000_500_000L)
            // Folder without level.dat must be ignored
            File(tempProfiles, "1/saves/Invalid_Folder").mkdirs()

            val recent = GetRecentWorldsUseCase()(listOf(inst1, inst2), limit = 2, profilesDir = tempProfiles)
            assertEquals(2, recent.size)
            assertEquals("Latest Base", recent[0].worldDisplayName)
            assertEquals(1, recent[0].instanceId)
            assertEquals(null, recent[0].worldIconPath)

            assertEquals("New Survival", recent[1].worldDisplayName)
            assertEquals(2, recent[1].instanceId)
            assertTrue(recent[1].worldIconPath?.endsWith("icon.png") == true)
        } finally {
            tempProfiles.deleteRecursively()
        }
    }

    @Test
    fun markdownToHtmlConverterFormatsAndSanitizesSafely() {
        val md = """
            # Sodium
            Mejora **FPS** con *renderizado moderno* y [wiki](https://modrinth.com/mod/sodium).
            - Rapido
            - Compatible con `Fabric`
            <script>alert('xss')</script>
        """.trimIndent()

        val html = MarkdownToHtmlConverter.toHtml(md)
        assertTrue(html.contains("<h1>Sodium</h1>"))
        assertTrue(html.contains("<b>FPS</b>"))
        assertTrue(html.contains("<i>renderizado moderno</i>"))
        assertTrue(html.contains("""<a href="https://modrinth.com/mod/sodium">wiki</a>"""))
        assertTrue(html.contains("<ul>"))
        assertTrue(html.contains("<code>Fabric</code>"))
        assertFalse(html.contains("<script>"))

        val wrapped = MarkdownToHtmlConverter.wrapThemedDocument(
            bodyHtml = html,
            backgroundHex = "#0C100D",
            surfaceHex = "#171D19",
            borderHex = "#2A322C",
            textHex = "#F0F3EC",
            mutedHex = "#838C80",
            accentHex = "#FF9636",
        )
        assertTrue(wrapped.contains("background-color: #0C100D"))
        assertTrue(wrapped.contains("<h1>Sodium</h1>"))
    }

    @Test
    fun byteFormatterFormatsHumanReadableSizes() {
        assertEquals("512 B", ByteFormatter.format(512))
        assertEquals("1.00 KB", ByteFormatter.format(1024))
        assertEquals("2.00 MB", ByteFormatter.format(2L * 1024 * 1024))
        assertEquals("Unknown", ByteFormatter.format(-1))
    }

    @Test
    fun globalSearchFacetsSupportDatapacksAndUnfilteredQueries() {
        assertEquals(
            """[["project_type:mod"]]""",
            ModCatalogRepositoryImpl.buildModrinthFacets(ResourceType.MOD),
        )
        assertEquals(
            """[["project_type:datapack"]]""",
            ModCatalogRepositoryImpl.buildModrinthFacets(ResourceType.DATAPACK),
        )
        assertEquals(
            """[["project_type:datapack"],["versions:1.21.4"]]""",
            ModCatalogRepositoryImpl.buildModrinthFacets(ResourceType.DATAPACK, "1.21.4", ClientType.fabric),
        )
    }

    @Test
    fun resourceCompatibilityMatcherFiltersByLoaderAndVersion() {
        val vanilla1214 = InstanceData(id = 1, instanceName = "Vanilla", versionFilter = "release", clientFilter = "vanilla", version = "1.21.4")
        val fabric1214 = InstanceData(id = 2, instanceName = "Fabric 21.4", versionFilter = "release", clientFilter = "fabric", version = "1.21.4")
        val forge1214 = InstanceData(id = 3, instanceName = "Forge 21.4", versionFilter = "release", clientFilter = "forge", version = "1.21.4")
        val fabric1201 = InstanceData(id = 4, instanceName = "Fabric 20.1", versionFilter = "release", clientFilter = "fabric", version = "1.20.1")
        val all = listOf(vanilla1214, fabric1214, forge1214, fabric1201)

        val modItem = ModSearchItem(
            id = "sodium",
            slug = "sodium",
            title = "Sodium",
            description = "",
            author = "jellysquid3",
            downloads = 1000,
            platform = ModPlatform.MODRINTH,
            resourceType = ResourceType.MOD,
        )
        val modCompat = ResourceCompatibilityInfo(
            resource = modItem,
            supportedGameVersions = setOf("1.21.4"),
            supportedLoaders = setOf(ClientType.fabric, ClientType.neo_forge),
        )
        val matchedMod = ResourceCompatibilityMatcher.filterCompatibleInstances(all, modCompat)
        assertEquals(listOf(2), matchedMod.map { it.id })

        val shaderItem = modItem.copy(id = "bsl", title = "BSL Shaders", resourceType = ResourceType.SHADER)
        val shaderCompat = ResourceCompatibilityInfo(
            resource = shaderItem,
            supportedGameVersions = setOf("1.21.4"),
            supportedLoaders = emptySet(),
        )
        val matchedShader = ResourceCompatibilityMatcher.filterCompatibleInstances(all, shaderCompat)
        assertEquals(listOf(1, 2, 3), matchedShader.map { it.id })
    }

    @Test
    fun ramJvmArgHelpersParseAndUpdateWithoutLosingCustomFlags() {
        val initial = "-Xms2G -Xmx4G -XX:+AlwaysPreTouch -XX:+UseStringDeduplication"
        assertEquals(4, ResourceCompatibilityMatcher.parseRamGb(initial))

        val updated = ResourceCompatibilityMatcher.applyRamGb(initial, 8)
        assertEquals(8, ResourceCompatibilityMatcher.parseRamGb(updated))
        assertTrue(updated.contains("-Xms4G"))
        assertTrue(updated.contains("-Xmx8G"))
        assertTrue(updated.contains("-XX:+AlwaysPreTouch"))
    }

    @Test
    fun settingsRepositoryPersistsInstanceViewModePreference() {
        val tempDir = Files.createTempDirectory("moddy-viewmode-test").toFile()
        try {
            val file = File(tempDir, "settings.json")
            val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
            val repo = SettingsRepositoryImpl(json = json, file = file)
            assertEquals(InstanceViewMode.LIST, repo.getSettings().instanceViewMode)

            repo.updateSettings { it.copy(instanceViewMode = InstanceViewMode.GRID) }
            val reloaded = SettingsRepositoryImpl(json = json, file = file).getSettings()
            assertEquals(InstanceViewMode.GRID, reloaded.instanceViewMode)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun instanceWorldsAndDiskSummaryInspectAndDeleteSafely() {
        val tempProfiles = Files.createTempDirectory("moddy-detail-test").toFile()
        try {
            val inst = InstanceData(id = 7, instanceName = "Modded", versionFilter = "release", clientFilter = "fabric", version = "1.21.4")
            val worldDir = File(tempProfiles, "7/saves/My_Castle").apply { mkdirs() }
            File(worldDir, "level.dat").writeBytes(ByteArray(256))
            File(tempProfiles, "7/mods").apply { mkdirs() }
            File(tempProfiles, "7/mods/sodium.jar").writeBytes(ByteArray(512))

            val worlds = GetInstanceWorldsUseCase()(inst, profilesDir = tempProfiles)
            assertEquals(1, worlds.size)
            assertEquals("My Castle", worlds.first().displayName)
            assertEquals(256L, worlds.first().sizeBytes)

            val summary = GetInstanceDiskSummaryUseCase()(listOf(inst), profilesDir = tempProfiles)[7]
            assertTrue(summary != null)
            assertEquals(1, summary.modCount)
            assertTrue(summary.totalSizeBytes >= 768L)

            assertFalse(DeleteInstanceWorldUseCase()(inst, "../mods", profilesDir = tempProfiles))
            assertTrue(DeleteInstanceWorldUseCase()(inst, "My_Castle", profilesDir = tempProfiles))
            assertEquals(0, GetInstanceWorldsUseCase()(inst, profilesDir = tempProfiles).size)
        } finally {
            tempProfiles.deleteRecursively()
        }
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