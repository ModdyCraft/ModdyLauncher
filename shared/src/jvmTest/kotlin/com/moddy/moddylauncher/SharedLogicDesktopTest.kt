package com.moddy.moddylauncher

import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.i18n.TranslationXmlCodec
import com.moddy.moddylauncher.core.process.SandboxEnvironmentInfo
import com.moddy.moddylauncher.core.process.SandboxLaunchConfig
import com.moddy.moddylauncher.core.process.SandboxLaunchWrapper
import com.moddy.moddylauncher.core.process.SandboxMechanism
import com.moddy.moddylauncher.core.util.ByteFormatter
import com.moddy.moddylauncher.core.util.ColorHexUtil
import com.moddy.moddylauncher.core.util.LaunchArgResolver
import com.moddy.moddylauncher.core.util.MarkdownToHtmlConverter
import com.moddy.moddylauncher.data.download.DownloadStateTrackerImpl
import com.moddy.moddylauncher.data.local.*
import com.moddy.moddylauncher.data.remote.GitHubUpdaterRepositoryImpl
import com.moddy.moddylauncher.data.remote.MicrosoftAuthRepositoryImpl
import com.moddy.moddylauncher.data.remote.ModCatalogRepositoryImpl
import com.moddy.moddylauncher.domain.model.*
import com.moddy.moddylauncher.domain.repository.InstanceRepository
import com.moddy.moddylauncher.domain.repository.MicrosoftAuthRepository
import com.moddy.moddylauncher.domain.repository.UserRepository
import com.moddy.moddylauncher.domain.usecase.*
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipFile
import kotlin.test.*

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
                versionFilter = VersionType.Release.name,
                clientFilter = ClientType.Vanilla.name,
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
    fun settingsRepositoryPersistsPersonalizationSandboxRamAndCompatibilityFlags() {
        val tempDir = Files.createTempDirectory("moddy-settings-test").toFile()
        val settingsFile = File(tempDir, "settings.json")
        val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

        val repo = SettingsRepositoryImpl(json = json, file = settingsFile)
        repo.updateSettings {
            it.copy(
                themeMode = ThemeMode.LIGHT,
                pureBlackOled = true,
                compactMode = true,
                cornerRadiusPreset = CornerRadiusPreset.ROUNDED,
                borderIntensity = BorderIntensity.HIGH_CONTRAST,
                uiScale = UiScalePreset.LARGE,
                reduceMotion = true,
                sidebarStyle = SidebarStyle.SLIM_ICONS,
                sandboxDefaultEnabled = true,
                defaultRamGb = 8,
                defaultJvmArgs = AppConfig.buildDefaultJvmArgs(8),
                enableSnapshots = false,
                enableOldVersions = true,
            )
        }

        val reloaded = SettingsRepositoryImpl(json = json, file = settingsFile).getSettings()
        assertEquals(ThemeMode.LIGHT, reloaded.themeMode)
        assertTrue(reloaded.pureBlackOled)
        assertTrue(reloaded.compactMode)
        assertEquals(CornerRadiusPreset.ROUNDED, reloaded.cornerRadiusPreset)
        assertEquals(BorderIntensity.HIGH_CONTRAST, reloaded.borderIntensity)
        assertEquals(UiScalePreset.LARGE, reloaded.uiScale)
        assertTrue(reloaded.reduceMotion)
        assertEquals(SidebarStyle.SLIM_ICONS, reloaded.sidebarStyle)
        assertTrue(reloaded.sandboxDefaultEnabled)
        assertEquals(8, reloaded.defaultRamGb)
        assertFalse(reloaded.enableSnapshots)
        assertTrue(reloaded.enableOldVersions)

        val allowed = VersionType.availableFor(reloaded.enableSnapshots, reloaded.enableOldVersions)
        assertEquals(listOf(VersionType.Release, VersionType.OldBeta, VersionType.OldAlpha), allowed)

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
            ModCatalogRepositoryImpl.buildModrinthFacets(ResourceType.MOD, "1.21.4", ClientType.Fabric),
        )
        assertEquals(
            """[["project_type:mod"],["versions:1.21.1"],["categories:neoforge"]]""",
            ModCatalogRepositoryImpl.buildModrinthFacets(ResourceType.MOD, "1.21.1", ClientType.NeoForge),
        )
        assertEquals(
            """[["project_type:modpack"],["versions:1.21.4"],["categories:fabric"]]""",
            ModCatalogRepositoryImpl.buildModrinthFacets(ResourceType.MODPACK, "1.21.4", ClientType.Fabric),
        )
        assertEquals(
            """[["project_type:shader"],["versions:1.21.4"]]""",
            ModCatalogRepositoryImpl.buildModrinthFacets(ResourceType.SHADER, "1.21.4", ClientType.Fabric),
        )
        assertEquals(
            """[["project_type:resourcepack"],["versions:1.21.4"]]""",
            ModCatalogRepositoryImpl.buildModrinthFacets(ResourceType.RESOURCE_PACK, "1.21.4", ClientType.Vanilla),
        )
        assertEquals(1, ModCatalogRepositoryImpl.curseForgeLoaderId(ClientType.Forge))
        assertEquals(4, ModCatalogRepositoryImpl.curseForgeLoaderId(ClientType.Fabric))
        assertEquals(6, ModCatalogRepositoryImpl.curseForgeLoaderId(ClientType.NeoForge))
        assertEquals(null, ModCatalogRepositoryImpl.curseForgeLoaderId(ClientType.Vanilla))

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
            ModCatalogRepositoryImpl.buildModrinthFacets(ResourceType.DATAPACK, "1.21.4", ClientType.Fabric),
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
            supportedLoaders = setOf(ClientType.Fabric, ClientType.NeoForge),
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

    @Test
    fun microsoftAuthHelpersMultiAccountStoreAndMsaLaunchArgs() {
        assertEquals(
            "069a79f4-44e9-4726-a5be-fca90e38aaf5",
            MicrosoftAuthRepositoryImpl.formatUuid("069a79f444e94726a5befca90e38aaf5"),
        )
        assertTrue(MicrosoftAuthRepositoryImpl.describeXstsError(2148916233L, null).contains("Xbox Live"))
        assertTrue(MicrosoftAuthRepositoryImpl.describeXstsError(2148916238L, null).contains("menor"))

        val tempDir = Files.createTempDirectory("moddy-accounts-test").toFile()
        try {
            val userRepo = InMemoryUserRepository()
            val accountsFile = File(tempDir, "accounts.json")
            val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
            val repo = AccountRepositoryImpl(userRepo, FakeMicrosoftAuthRepository(), json, accountsFile)

            val offline = repo.addOfflineAccount("Offline_Hero")
            assertEquals("Offline_Hero", repo.getActiveAccount()?.username)
            assertEquals("Offline_Hero", userRepo.getUser()?.username)

            val official = MinecraftAccount(
                id = "069a79f4-44e9-4726-a5be-fca90e38aaf5",
                username = "Notch",
                type = AccountType.MICROSOFT,
                mcAccessToken = "eyJ.valid.token",
                msRefreshToken = "refresh-tok",
                xuid = "xuid123",
                expiresAtEpochSeconds = (System.currentTimeMillis() / 1000L) + 7200L,
            )
            assertFalse(official.isTokenExpired())
            repo.saveAccount(official, makeActive = true)
            assertEquals(2, repo.observeAccounts().value.size)
            assertEquals("Notch", repo.getActiveAccount()?.username)
            assertEquals("Notch", userRepo.getUser()?.username)

            val resolvedToken = LaunchArgResolver.resolveGameArgument(
                argument = "--accessToken \${auth_access_token} --userType \${user_type} --xuid \${auth_xuid}",
                versionId = "1.21.4",
                assetIndex = "1.21",
                versionType = "release",
                directory = tempDir.absolutePath,
                width = "1280",
                height = "720",
                userData = official.toUserData(),
                accessToken = official.mcAccessToken,
                userType = "msa",
                xuid = official.xuid,
            )
            assertTrue(resolvedToken.contains("eyJ.valid.token"))
            assertTrue(resolvedToken.contains("--userType msa"))
            assertTrue(resolvedToken.contains("--xuid xuid123"))

            repo.setActiveAccount(offline.id)
            assertEquals("Offline_Hero", repo.getActiveAccount()?.username)

            val reloaded = AccountRepositoryImpl(userRepo, FakeMicrosoftAuthRepository(), json, accountsFile)
            assertEquals(2, reloaded.observeAccounts().value.size)
            assertEquals("Offline_Hero", reloaded.getActiveAccount()?.username)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun quiltFacetsCategoryFilterDuplicateExportMrpackLogsAndScreenshots() {
        assertEquals(
            """[["project_type:mod"],["versions:1.21.4"],["categories:quilt"],["categories:optimization"]]""",
            ModCatalogRepositoryImpl.buildModrinthFacets(ResourceType.MOD, "1.21.4", ClientType.Quilt, "optimization"),
        )
        assertEquals(5, ModCatalogRepositoryImpl.curseForgeLoaderId(ClientType.Quilt))
        assertEquals(
            ClientType.Quilt to "0.26.0",
            ImportMrpackUseCase.resolveLoaderFromDependencies(mapOf("minecraft" to "1.21.1", "quilt-loader" to "0.26.0")),
        )

        val tempDir = Files.createTempDirectory("moddy-power-test").toFile()
        try {
            val profilesDir = File(tempDir, "profiles").apply { mkdirs() }
            val instanceRepo = InMemoryInstanceRepository()
            val saveUseCase = SaveInstanceUseCase(instanceRepo)
            val original = saveUseCase(
                InstanceData(
                    instanceName = "Alpha Pack",
                    versionFilter = "release",
                    clientFilter = ClientType.Fabric.name,
                    version = "1.21.4",
                    loaderVersion = "0.16.10",
                ),
            )

            val origRoot = File(profilesDir, original.id.toString()).apply { mkdirs() }
            File(origRoot, "mods").apply { mkdirs() }
            File(origRoot, "mods/sodium.jar").writeText("jar-bytes")
            File(origRoot, "options.txt").writeText("fov:90")
            File(origRoot, "logs").apply { mkdirs() }
            File(origRoot, "logs/latest.log").writeText("[INFO] Hello\n[ERROR] Crash line")
            File(origRoot, "screenshots").apply { mkdirs() }
            File(origRoot, "screenshots/shot1.png").writeBytes(byteArrayOf(1, 2, 3, 4))

            // Duplicate
            val copy = DuplicateInstanceUseCase(saveUseCase)(original, profilesDir = profilesDir)
            assertEquals("Alpha Pack (Copia)", copy.instanceName)
            assertTrue(File(profilesDir, "${copy.id}/mods/sodium.jar").exists())
            assertTrue(File(profilesDir, "${copy.id}/options.txt").exists())

            // Export .mrpack
            val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
            val mrpack = ExportMrpackUseCase(json)(original, File(tempDir, "exported.mrpack"), profilesDir = profilesDir)
            assertTrue(mrpack.exists())
            ZipFile(mrpack).use { zip ->
                assertTrue(zip.getEntry("modrinth.index.json") != null)
                assertTrue(zip.getEntry("overrides/mods/sodium.jar") != null)
                assertTrue(zip.getEntry("overrides/options.txt") != null)
            }

            // Logs & Screenshots
            val logsUseCase = GetInstanceLogsUseCase()
            val logs = logsUseCase(original, profilesDir = profilesDir)
            assertEquals(1, logs.size)
            assertTrue(logsUseCase.readTail(logs.first().path).contains("[ERROR] Crash line"))

            val shots = GetInstanceScreenshotsUseCase()(original, profilesDir = profilesDir)
            assertEquals(1, shots.size)
            assertTrue(DeleteInstanceScreenshotUseCase()(original, "shot1.png", profilesDir = profilesDir))
            assertEquals(0, GetInstanceScreenshotsUseCase()(original, profilesDir = profilesDir).size)

            // Playtime stats
            val statsFile = File(tempDir, "stats.json")
            val statsRepo = InstanceStatsRepositoryImpl(json, statsFile)
            statsRepo.recordPlaySession(original.id, 3725L)
            assertEquals("1h 2m", PlaytimeFormatter.format(statsRepo.getStats(original.id).playTimeSeconds))
            assertEquals("Sin jugar", PlaytimeFormatter.format(0L))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun deleteInstanceAlsoDeletesProfileDirectoryAndStatsSafely() {
        val tempDir = Files.createTempDirectory("moddy-delete-folder-test").toFile()
        try {
            val profilesRoot = File(tempDir, "profiles").apply { mkdirs() }
            val outsideFile = File(tempDir, "do-not-delete.txt").apply { writeText("keep") }
            val json = Json { ignoreUnknownKeys = true }
            val statsRepo = InstanceStatsRepositoryImpl(json, File(tempDir, "stats.json"))
            val instanceRepo = InMemoryInstanceRepository()
            val saveUseCase = SaveInstanceUseCase(instanceRepo)

            val created = saveUseCase(
                InstanceData(
                    instanceName = "TempWorld",
                    versionFilter = "release",
                    clientFilter = ClientType.Fabric.name,
                    version = "1.21.4",
                ),
            )
            val profileDir = File(profilesRoot, created.id.toString()).apply { mkdirs() }
            File(profileDir, "mods").apply { mkdirs() }
            File(profileDir, "mods/example.jar").writeText("data")
            statsRepo.recordPlaySession(created.id, 600L)

            val deleteUseCase = DeleteInstanceUseCase(instanceRepo, statsRepo, profilesRoot)
            deleteUseCase(created.id)

            assertEquals(0, instanceRepo.getAll().size)
            assertFalse(profileDir.exists(), "Profile directory must be deleted on disk")
            assertEquals(0L, statsRepo.getStats(created.id).playTimeSeconds)
            assertTrue(outsideFile.exists(), "Files outside profilesRoot must never be touched")

            // Path traversal guard: an instance pointing outside profilesRoot must NOT delete external dirs
            val rogue = saveUseCase(
                InstanceData(
                    instanceName = "Rogue",
                    versionFilter = "release",
                    clientFilter = ClientType.Vanilla.name,
                    version = "1.21.4",
                    directory = tempDir.absolutePath,
                ),
            )
            deleteUseCase(rogue.id)
            assertTrue(outsideFile.exists(), "External directory must be protected from deletion")
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun personalizationPalettePureBlackBordersResetAndFactoryResetWork() {
        val tempDir = Files.createTempDirectory("moddy-personalization-reset-test").toFile()
        try {
            val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; isLenient = true }
            val defaults = LauncherSettings()
            val defaultPalette = com.moddy.moddylauncher.presentation.theme.resolvePersonalizedPalette(defaults)
            assertEquals("#FF7719", ColorHexUtil.toHex(defaultPalette.accent))
            assertEquals("#16181C", ColorHexUtil.toHex(defaultPalette.background))
            assertEquals(
                androidx.compose.ui.graphics.Color(0xFFFFFFFF),
                com.moddy.moddylauncher.presentation.theme.contrastOn(defaultPalette.accent),
            )

            // Light mode and System mode resolution
            val lightPalette = com.moddy.moddylauncher.presentation.theme.resolvePersonalizedPalette(
                defaults.copy(themeMode = ThemeMode.LIGHT),
                isSystemDark = true,
            )
            assertEquals("#F3F4F6", ColorHexUtil.toHex(lightPalette.background))
            assertEquals("#FF7719", ColorHexUtil.toHex(lightPalette.accent))

            val systemLightPalette = com.moddy.moddylauncher.presentation.theme.resolvePersonalizedPalette(
                defaults.copy(themeMode = ThemeMode.SYSTEM),
                isSystemDark = false,
            )
            assertEquals("#F3F4F6", ColorHexUtil.toHex(systemLightPalette.background))

            val systemDarkPalette = com.moddy.moddylauncher.presentation.theme.resolvePersonalizedPalette(
                defaults.copy(themeMode = ThemeMode.SYSTEM),
                isSystemDark = true,
            )
            assertEquals("#16181C", ColorHexUtil.toHex(systemDarkPalette.background))

            // Pure Black OLED + Borderless + Compact + Reduce Motion
            val custom = defaults.copy(
                themeMode = ThemeMode.DARK,
                pureBlackOled = true,
                borderIntensity = BorderIntensity.BORDERLESS,
                cornerRadiusPreset = CornerRadiusPreset.ROUNDED,
                compactMode = true,
                uiScale = UiScalePreset.SMALL,
                reduceMotion = true,
                sidebarStyle = SidebarStyle.SLIM_ICONS,
            )
            val oledPalette = com.moddy.moddylauncher.presentation.theme.resolvePersonalizedPalette(custom)
            assertEquals("#FF7719", ColorHexUtil.toHex(oledPalette.accent))
            assertEquals("#000000", ColorHexUtil.toHex(oledPalette.background))
            assertEquals(androidx.compose.ui.graphics.Color.Transparent, oledPalette.border)
            val customStyle = custom.toVisualStyle()
            assertEquals(12f, customStyle.buttonCornerRadiusDp)
            assertEquals(16f, customStyle.panelCornerRadiusDp)
            assertFalse(customStyle.showBorders)
            assertEquals(0, customStyle.animMs(180))
            assertTrue(customStyle.sidebarIconsOnly)

            // Reset personalization restores visual defaults while preserving non-visual settings
            val restored = custom.copy(
                themeMode = ThemeMode.LIGHT,
                defaultRamGb = 8,
                sandboxDefaultEnabled = true,
            ).resetPersonalization()
            assertEquals(ThemeMode.DARK, restored.themeMode)
            assertFalse(restored.pureBlackOled)
            assertFalse(restored.compactMode)
            assertEquals(8, restored.defaultRamGb)
            assertTrue(restored.sandboxDefaultEnabled)

            // Factory Reset: keep instances vs wipe instances
            val settingsRepo = SettingsRepositoryImpl(json, File(tempDir, "settings.json"))
            settingsRepo.updateSettings { custom.copy(language = "es") }
            val userRepo = object : UserRepository {
                private var user: UserData? = UserData("u1", "Steve")
                override fun getUser(): UserData? = user
                override fun saveUser(user: UserData) { this.user = user }
                override fun deleteUser() { this.user = null }
            }
            val fakeMsAuth = object : MicrosoftAuthRepository {
                override suspend fun requestDeviceCode() = error("unused")
                override suspend fun completeDeviceCodeLogin(codeInfo: MicrosoftDeviceCodeInfo, onStep: (MicrosoftAuthStep) -> Unit) = error("unused")
                override suspend fun refreshAccount(account: MinecraftAccount) = account
                override suspend fun applySkinToProfile(account: MinecraftAccount, skinPngBytes: ByteArray, variant: String): MinecraftAccount = account
            }
            val accountRepo = AccountRepositoryImpl(userRepo, fakeMsAuth, json, File(tempDir, "accounts.json"))
            accountRepo.addOfflineAccount("ModdyPlayer")
            val instances = mutableListOf(
                InstanceData(
                    id = 1,
                    instanceName = "KeepMe",
                    versionFilter = "release",
                    clientFilter = "vanilla",
                    version = "1.21.4",
                ),
            )
            val instRepo = object : InstanceRepository {
                override fun getAll(): List<InstanceData> = instances.toList()
                override fun getById(id: Int): InstanceData? = instances.find { it.id == id }
                override fun insert(instance: InstanceData) { instances += instance }
                override fun update(instance: InstanceData) {}
                override fun delete(id: Int) { instances.removeAll { it.id == id } }
            }
            val statsRepo = InstanceStatsRepositoryImpl(json, File(tempDir, "instance_stats.json"))
            statsRepo.recordPlaySession(1, 120L)
            val transRepo = TranslationRepositoryImpl(settingsRepo, File(tempDir, "languages"))
            val dlTracker = DownloadStateTrackerImpl()
            val dummyMcRepo = object : com.moddy.moddylauncher.domain.repository.MinecraftRepository {
                override fun isInstanceReady(instance: InstanceData) = false
                override suspend fun prepareInstance(instance: InstanceData, output: (String) -> Unit) {}
                override suspend fun repairInstance(instance: InstanceData, output: (String) -> Unit) = error("unused")
                override suspend fun playVersion(instance: InstanceData, output: (String) -> Unit, sandboxOverride: Boolean?) = error("unused")
            }
            val procMgr = com.moddy.moddylauncher.core.process.InstanceProcessManager(
                launchMinecraft = LaunchMinecraftUseCase(dummyMcRepo),
                getInstanceById = GetInstanceByIdUseCase(instRepo),
                instanceStatsRepository = statsRepo,
            )

            File(tempDir, "logs").apply { mkdirs(); File(this, "launcher.log").writeText("old") }
            val profileDir = File(tempDir, "profiles/1").apply { mkdirs(); File(this, "options.txt").writeText("fov:90") }

            val resetUseCase = FactoryResetLauncherUseCase(
                settingsRepository = settingsRepo,
                accountRepository = accountRepo,
                userRepository = userRepo,
                instanceRepository = instRepo,
                instanceStatsRepository = statsRepo,
                translationRepository = transRepo,
                downloadTracker = dlTracker,
                processManager = procMgr,
                launcherRoot = tempDir,
            )

            // First reset keeping instances/worlds
            val keepRes = resetUseCase(deleteInstancesAndWorlds = false)
            assertFalse(keepRes.deletedInstances)
            assertEquals(0, keepRes.deletedInstanceCount)
            assertEquals(null, accountRepo.getActiveAccount())
            assertEquals(LauncherSettings(), settingsRepo.getSettings())
            assertEquals("en", transRepo.getCurrentCatalog().languageCode)
            assertFalse(File(tempDir, "logs/launcher.log").exists())
            assertTrue(profileDir.exists())
            assertEquals(1, instRepo.getAll().size)

            // Second reset deleting instances & worlds
            val wipeRes = resetUseCase(deleteInstancesAndWorlds = true)
            assertTrue(wipeRes.deletedInstances)
            assertEquals(1, wipeRes.deletedInstanceCount)
            assertTrue(instRepo.getAll().isEmpty())
            assertFalse(profileDir.exists())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun xmlTranslationsDefaultToEnglishRespectUntranslatableAndLoadCustomXml() {
        val tempDir = Files.createTempDirectory("moddy-i18n-test").toFile()
        try {
            val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
            val settingsRepo = SettingsRepositoryImpl(json, File(tempDir, "settings.json"))
            val langDir = File(tempDir, "languages")

            // Default language in LauncherSettings must be English ("en")
            assertEquals("en", settingsRepo.getSettings().language)

            val repo = TranslationRepositoryImpl(settingsRepo, langDir)
            assertTrue(File(langDir, "strings_en.xml").exists())
            assertTrue(File(langDir, "strings_es.xml").exists())

            val en = repo.getCurrentCatalog()
            assertEquals("en", en.languageCode)
            assertEquals("Play", en.get("menu.play"))
            assertEquals("MODDY", en.get("app.brand"))
            assertTrue("app.brand" in en.untranslatableKeys)

            // Switch to Spanish
            repo.setLanguage("es")
            val es = repo.getCurrentCatalog()
            assertEquals("es", es.languageCode)
            assertEquals("Jugar", es.get("menu.play"))
            assertEquals("MODDY", es.get("app.brand"))

            // Custom XML attempting to override an untranslatable key must NOT override it
            File(langDir, "strings_fr.xml").writeText(
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <resources lang="fr" name="Français">
                    <string name="app.brand">SHOULD_NOT_CHANGE</string>
                    <string name="menu.play">Jouer</string>
                </resources>
                """.trimIndent(),
            )
            repo.reloadLanguages()
            repo.setLanguage("fr")
            val fr = repo.getCurrentCatalog()
            assertEquals("Jouer", fr.get("menu.play"))
            assertEquals("MODDY", fr.get("app.brand"), "Untranslatable keys must remain locked")

            // Exported translation template omits translatable="false" entries
            val templateFile = repo.exportTranslationTemplate(File(langDir, "strings_template.xml"))
            val parsedTemplate = TranslationXmlCodec.parse(templateFile.readText(), "custom")
            assertTrue(parsedTemplate.entries.any { it.key == "menu.play" })
            assertFalse(parsedTemplate.entries.any { it.key == "app.brand" })
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun updaterSelectPlatformAssetAvoidsOppositeOsArchives() {
        val mixedAssets = listOf(
            GitHubReleaseAsset("ModdyLauncher-1.0.9-linux-x64.zip", "https://example.com/linux.zip", 10L),
            GitHubReleaseAsset("ModdyLauncher-1.0.9-windows-x64.zip", "https://example.com/win.zip", 10L),
            GitHubReleaseAsset("ModdyLauncher-1.0.9-linux-x64.deb", "https://example.com/linux.deb", 10L),
        )
        assertEquals(
            "ModdyLauncher-1.0.9-windows-x64.zip",
            GitHubUpdaterRepositoryImpl.selectPlatformAsset(mixedAssets, isWindows = true, isMac = false)?.name,
        )
        assertEquals(
            "ModdyLauncher-1.0.9-linux-x64.deb",
            GitHubUpdaterRepositoryImpl.selectPlatformAsset(mixedAssets, isWindows = false, isMac = false)?.name,
        )
        assertEquals(
            null,
            GitHubUpdaterRepositoryImpl.selectPlatformAsset(mixedAssets, isWindows = false, isMac = true),
        )
    }

    @Test
    fun sandboxWrapperModpackVersionSelectionAndUpdatedI18nWork() {
        val tempDir = Files.createTempDirectory("moddy-sandbox-modpack-test").toFile()
        try {
            val profileDir = File(tempDir, "profiles/42").apply { mkdirs() }
            val jreRoot = File(tempDir, "jre/21-jre").apply { mkdirs() }
            val metaDir = File(tempDir, "meta").apply { mkdirs() }
            val javaCmd = listOf("/jre/bin/java", "-Xmx4G", "net.minecraft.client.main.Main")

            // 1. Disabled sandbox passes command untouched
            val disabled = SandboxLaunchWrapper.wrapCommand(
                javaCommand = javaCmd,
                profileDir = profileDir,
                jreRoot = jreRoot,
                metaDir = metaDir,
                config = SandboxLaunchConfig.DISABLED,
            )
            assertEquals(javaCmd, disabled.command)
            assertTrue(disabled.environmentOverrides.isEmpty())

            // 2. Linux Bubblewrap isolates PID + mounts JRE/meta read-only + instance writable + optional --unshare-net
            val bwrapEnv = SandboxEnvironmentInfo(
                mechanism = SandboxMechanism.LINUX_BUBBLEWRAP,
                toolAvailable = true,
                toolPath = "/usr/bin/bwrap",
                platformName = "Linux",
                supportsNetworkIsolation = true,
                supportsFilesystemIsolation = true,
            )
            val bwrapSpec = SandboxLaunchWrapper.wrapCommand(
                javaCommand = javaCmd,
                profileDir = profileDir,
                jreRoot = jreRoot,
                metaDir = metaDir,
                config = SandboxLaunchConfig(enabled = true, readOnlySharedDirs = true, blockNetwork = true),
                envInfo = bwrapEnv,
            )
            assertEquals("/usr/bin/bwrap", bwrapSpec.command.first())
            assertTrue("--unshare-pid" in bwrapSpec.command)
            assertTrue("--die-with-parent" in bwrapSpec.command)
            assertTrue("--unshare-net" in bwrapSpec.command)
            assertTrue("--bind" in bwrapSpec.command)
            assertTrue("--ro-bind" in bwrapSpec.command)
            assertEquals("net.minecraft.client.main.Main", bwrapSpec.command.last())

            // 3. Windows Job Object generates PowerShell launcher script & redirects USERPROFILE/APPDATA
            val winEnv = SandboxEnvironmentInfo(
                mechanism = SandboxMechanism.WINDOWS_JOB_OBJECT,
                toolAvailable = true,
                toolPath = "powershell.exe",
                platformName = "Windows",
                supportsNetworkIsolation = false,
                supportsFilesystemIsolation = false,
            )
            val winSpec = SandboxLaunchWrapper.wrapCommand(
                javaCommand = javaCmd,
                profileDir = profileDir,
                jreRoot = jreRoot,
                metaDir = metaDir,
                config = SandboxLaunchConfig(enabled = true),
                envInfo = winEnv,
            )
            assertEquals("powershell.exe", winSpec.command.first())
            assertTrue(File(profileDir, ".sandbox_home/moddy_sandbox_launch.ps1").exists())
            assertTrue(winSpec.environmentOverrides["USERPROFILE"]?.contains(".sandbox_home") == true)

            // 4. Fallback warns clearly and isolates HOME/TEMP
            val fallbackEnv = SandboxEnvironmentInfo(
                mechanism = SandboxMechanism.ENV_ISOLATION_FALLBACK,
                toolAvailable = false,
                toolPath = null,
                platformName = "Linux",
                supportsNetworkIsolation = false,
                supportsFilesystemIsolation = false,
            )
            val fallbackSpec = SandboxLaunchWrapper.wrapCommand(
                javaCommand = javaCmd,
                profileDir = profileDir,
                jreRoot = jreRoot,
                metaDir = metaDir,
                config = SandboxLaunchConfig(enabled = true),
                envInfo = fallbackEnv,
            )
            assertEquals(javaCmd, fallbackSpec.command)
            assertTrue(fallbackSpec.environmentOverrides["HOME"]?.contains(".sandbox_home") == true)
            assertTrue(fallbackSpec.logs.any { it.contains("[WARN]") })

            // 5. ModpackReleaseOption groups distinct Minecraft versions cleanly
            val releases = listOf(
                ModpackReleaseOption(
                    "v2::1.21.4",
                    "2.0.0",
                    "1.21.4",
                    ClientType.Fabric
                ),
                ModpackReleaseOption(
                    "v1::1.20.1",
                    "1.5.0",
                    "1.20.1",
                    ClientType.Forge
                ),
            )
            assertEquals(listOf("1.21.4", "1.20.1"), releases.map { it.minecraftVersion }.distinct())

            // 6. Updated EN & ES XML localization (legacy addon/Old theme keys removed; new keys present)
            val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
            val settingsRepo = SettingsRepositoryImpl(json, File(tempDir, "settings.json"))
            val transRepo = TranslationRepositoryImpl(settingsRepo, File(tempDir, "languages"))
            val en = transRepo.getCurrentCatalog()
            assertEquals("theme.old_title", en.get("theme.old_title")) // removed
            assertEquals("addons.import", en.get("addons.import")) // removed
            assertEquals("Pure Black (OLED) Mode", en.get("personalization.pure_black_title"))
            assertEquals("Reset Launcher", en.get("reset.button"))
            assertEquals("Play in Sandbox", en.get("sandbox.play_button"))
            assertEquals("Instance Locked", en.get("scoped.locked_badge"))
            assertEquals("Minecraft Version", en.get("modpack.mc_version_label"))

            transRepo.setLanguage("es")
            val es = transRepo.getCurrentCatalog()
            assertEquals("Modo Negro Puro (OLED)", es.get("personalization.pure_black_title"))
            assertEquals("Restablecer Launcher", es.get("reset.button"))
            assertEquals("Jugar en Sandbox", es.get("sandbox.play_button"))
            assertEquals("Bloqueado a instancia", es.get("scoped.locked_badge"))
            assertEquals("Versión de Minecraft", es.get("modpack.mc_version_label"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun downloadQueueTracksBytesSpeedCancelRetryDedupeAndDiskGuard() {
        val tracker = DownloadStateTrackerImpl()
        var cancelled = false
        var retried = false

        val taskId = tracker.enqueueTask(
            title = "Fabric 1.21.4",
            kind = DownloadTaskKind.INSTANCE_PREP,
            stage = "Preparing...",
            instanceId = 42,
            onCancel = { cancelled = true },
            onRetry = { retried = true },
        )
        assertEquals(1, tracker.tasks.value.size)
        assertEquals(1, tracker.state.value.activeCount)

        // Legacy start() for same instanceId reuses the active task instead of duplicating
        tracker.start(instanceId = 42, title = "Fabric 1.21.4", stage = "Libraries")
        assertEquals(1, tracker.tasks.value.size)

        tracker.updateTaskProgress(
            taskId = taskId,
            stage = "Assets",
            detail = "50 / 100",
            progress = 0.5f,
            downloadedBytes = 2L * 1024 * 1024,
            totalBytes = 4L * 1024 * 1024,
            speedBytesPerSec = 1024L * 1024L,
        )
        val updated = tracker.tasks.value.first()
        assertEquals(0.5f, updated.progress)
        assertEquals(1024L * 1024L, updated.speedBytesPerSec)
        assertEquals("1.00 MB/s", ByteFormatter.formatSpeed(updated.speedBytesPerSec))

        tracker.cancelTask(taskId)
        assertTrue(cancelled)
        assertEquals(DownloadTaskStatus.CANCELLED, tracker.tasks.value.first().status)

        tracker.retryTask(taskId)
        assertTrue(retried)
        assertEquals(0, tracker.tasks.value.size)

        val doneId = tracker.enqueueTask(
            title = "Sodium",
            kind = DownloadTaskKind.MOD,
        )
        tracker.completeTask(doneId, "Installed")
        // Completed tasks are automatically cleared from the Downloads queue
        assertEquals(0, tracker.tasks.value.size)
        assertTrue(tracker.state.value.completed)

        val failId = tracker.enqueueTask(
            title = "BrokenMod",
            kind = DownloadTaskKind.MOD,
            onRetry = {},
        )
        tracker.failTask(failId, "Network timeout")
        assertEquals(1, tracker.tasks.value.size)
        assertEquals(DownloadTaskStatus.FAILED, tracker.tasks.value.first().status)
        tracker.clearCompleted()
        assertEquals(1, tracker.tasks.value.size) // Failed item stays for retry

        // Disk space guard rejects impossibly large downloads cleanly
        val tmpDir = Files.createTempDirectory("moddy-disk-test").toFile()
        try {
            assertFailsWith<com.moddy.moddylauncher.data.download.DownloadRepositoryImpl.InsufficientDiskSpaceException> {
                com.moddy.moddylauncher.data.download.DownloadRepositoryImpl.verifyDiskSpace(tmpDir, Long.MAX_VALUE / 2)
            }
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun epicOverhaulFiltersEtaAndLocalizationKeysWorkCleanly() {
        // 1. Download ETA formatting
        assertEquals(
            "30s",
            com.moddy.moddylauncher.presentation.downloads.formatEta(
                downloadedBytes = 70L * 1024 * 1024,
                totalBytes = 100L * 1024 * 1024,
                speedBytesPerSec = 1L * 1024 * 1024,
            ),
        )
        assertEquals(
            "2m 5s",
            com.moddy.moddylauncher.presentation.downloads.formatEta(
                downloadedBytes = 0L,
                totalBytes = 125L * 1024 * 1024,
                speedBytesPerSec = 1L * 1024 * 1024,
            ),
        )
        assertEquals(
            "1h 5m",
            com.moddy.moddylauncher.presentation.downloads.formatEta(
                downloadedBytes = 0L,
                totalBytes = 3900L * 1024 * 1024,
                speedBytesPerSec = 1L * 1024 * 1024,
            ),
        )
        assertEquals(
            "",
            com.moddy.moddylauncher.presentation.downloads.formatEta(
                downloadedBytes = 10L,
                totalBytes = 100L,
                speedBytesPerSec = 0L,
            ),
        )

        // 2. HomeUiState Library filtering, sorting, and global search
        val inst1 = InstanceData(
            id = 1,
            instanceName = "Alpha Fabric",
            versionFilter = "release",
            clientFilter = ClientType.Fabric.name,
            version = "1.21.4",
        )
        val inst2 = InstanceData(
            id = 2,
            instanceName = "Retro Forge",
            versionFilter = "release",
            clientFilter = ClientType.Forge.name,
            version = "1.20.1",
        )
        val state = com.moddy.moddylauncher.presentation.home.HomeUiState(
            instances = listOf(inst1, inst2),
            readyInstanceIds = setOf(1),
            consoleInstanceId = 2,
            instanceVersionFilter = "1.21.4",
            instanceStatusFilter = com.moddy.moddylauncher.presentation.home.InstanceStatusFilter.INSTALLED,
            globalSearchQuery = "forge",
        )
        assertEquals(listOf(1), state.filteredInstances.map { it.id })
        assertEquals(listOf(2), state.globalSearchMatchingInstances.map { it.id })

        val runningOnly = state.copy(
            instanceVersionFilter = null,
            instanceStatusFilter = com.moddy.moddylauncher.presentation.home.InstanceStatusFilter.RUNNING,
        )
        assertEquals(listOf(2), runningOnly.filteredInstances.map { it.id })

        val sortedByCreated = state.copy(
            instanceVersionFilter = null,
            instanceStatusFilter = com.moddy.moddylauncher.presentation.home.InstanceStatusFilter.ALL,
            instanceSortMode = com.moddy.moddylauncher.presentation.home.InstanceSortMode.CREATED,
        )
        assertEquals(listOf(2, 1), sortedByCreated.filteredInstances.map { it.id })

        // 3. New Epic EN & ES XML localization keys
        val tempDir = Files.createTempDirectory("moddy-epic-i18n-test").toFile()
        try {
            val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
            val settingsRepo = SettingsRepositoryImpl(json, File(tempDir, "settings.json"))
            val translationRepo = TranslationRepositoryImpl(settingsRepo, File(tempDir, "languages"))
            val requiredKeys = listOf(
                "epic.nav_discover",
                "epic.nav_library",
                "epic.nav_browse",
                "epic.global_search_placeholder",
                "epic.search_store_action",
                "epic.manage_accounts",
                "epic.welcome_kicker",
                "epic.featured_modpack_kicker",
                "epic.view_in_browse",
                "epic.shelf_recently_played",
                "epic.shelf_quick_launch",
                "epic.shelf_featured_modpacks",
                "epic.view_library",
                "epic.browse_all",
                "epic.sort_created",
                "epic.filter_installed",
                "epic.filters_title",
                "epic.filter_source",
                "epic.downloads_active_now",
                "epic.downloads_up_next",
                "epic.downloads_history",
                "epic.downloads_eta",
                "epic.settings_ram_slider",
                "epic.settings_game_dir",
                "epic.settings_open_dir",
            )
            translationRepo.setLanguage("en")
            val enCatalog = translationRepo.getCurrentCatalog()
            requiredKeys.forEach { key ->
                assertTrue(enCatalog.get(key) != key, "Missing EN key: $key")
            }
            translationRepo.setLanguage("es")
            val esCatalog = translationRepo.getCurrentCatalog()
            requiredKeys.forEach { key ->
                assertTrue(esCatalog.get(key) != key, "Missing ES key: $key")
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun instanceIconManagerFiltersResizesSurvivesSourceDeleteAndExtractsMrpackIcon() {
        val mgr = com.moddy.moddylauncher.core.icon.InstanceIconManager

        // 1. Dynamic "instance"-filtered discovery excludes non-instance assets
        val filtered = mgr.filterInstanceDrawableNames(
            listOf(
                "logo",
                "compose_multiplatform",
                "instance_survival",
                "INSTANCE_DEFAULT",
                "banner_hero",
                "custom_Instance_skyblock",
                "instance_end",
            ),
        )
        assertEquals(
            listOf("INSTANCE_DEFAULT", "custom_Instance_skyblock", "instance_end", "instance_survival"),
            filtered,
        )
        assertEquals("default", mgr.normalizeBuiltInIconKey("INSTANCE_DEFAULT"))
        assertEquals("survival", mgr.normalizeBuiltInIconKey("instance_survival"))
        assertEquals("Hardcore", mgr.displayLabelForResourceName("instance_hardcore"))

        val tempDir = Files.createTempDirectory("moddy-icon-manager-test").toFile()
        try {
            val iconsDir = File(tempDir, "icons")
            val userSource = File(tempDir, "user_banner.png")

            // Create a large 800x400 image to verify square center-crop + downscale <= 256x256
            val bigImg = java.awt.image.BufferedImage(800, 400, java.awt.image.BufferedImage.TYPE_INT_ARGB)
            val g = bigImg.createGraphics()
            g.color = java.awt.Color(0x00, 0x74, 0xE4)
            g.fillRect(0, 0, 800, 400)
            g.dispose()
            javax.imageio.ImageIO.write(bigImg, "png", userSource)

            val importRes = mgr.importCustomIconFromFile(userSource, iconsDir)
            assertTrue(importRes.isSuccess, "Expected PNG import to succeed: ${importRes.exceptionOrNull()}")
            val managedKey = importRes.getOrThrow()
            assertTrue(mgr.isCustomIconKey(managedKey))

            // Delete the user's original source image — launcher copy MUST remain intact!
            assertTrue(userSource.delete())
            assertFalse(userSource.exists())

            val cachedFile = mgr.resolveCustomIconFile(managedKey, iconsDir)
            assertTrue(cachedFile != null && cachedFile.exists(), "Cached icon should survive original deletion")
            val cachedImg = javax.imageio.ImageIO.read(cachedFile)
            assertEquals(256, cachedImg.width)
            assertEquals(256, cachedImg.height)

            // Path traversal blocked
            assertEquals(null, mgr.resolveCustomIconFile("custom:../escape.png", iconsDir))
            assertEquals(null, mgr.resolveCustomIconFile("custom:sub/icon.png", iconsDir))

            // Error handling: unsupported format, corrupt image, missing file
            val txtFile = File(tempDir, "notes.txt").apply { writeText("not an image") }
            val unsupportedErr = mgr.importCustomIconFromFile(txtFile, iconsDir).exceptionOrNull()
                as? com.moddy.moddylauncher.core.icon.IconImportException
            assertEquals(com.moddy.moddylauncher.core.icon.IconImportErrorCode.UNSUPPORTED_FORMAT, unsupportedErr?.code)

            val corruptPng = File(tempDir, "broken.png").apply { writeBytes(byteArrayOf(1, 2, 3, 4, 5)) }
            val corruptErr = mgr.importCustomIconFromFile(corruptPng, iconsDir).exceptionOrNull()
                as? com.moddy.moddylauncher.core.icon.IconImportException
            assertEquals(com.moddy.moddylauncher.core.icon.IconImportErrorCode.CORRUPT_OR_INVALID_IMAGE, corruptErr?.code)

            val missingErr = mgr.importCustomIconFromFile(File(tempDir, "nope.png"), iconsDir).exceptionOrNull()
                as? com.moddy.moddylauncher.core.icon.IconImportException
            assertEquals(com.moddy.moddylauncher.core.icon.IconImportErrorCode.FILE_NOT_FOUND, missingErr?.code)

            // 2. Auto-icon extraction from .mrpack archive
            val mrpackWithIcon = File(tempDir, "with_icon.mrpack")
            java.util.zip.ZipOutputStream(mrpackWithIcon.outputStream()).use { zip ->
                zip.putNextEntry(java.util.zip.ZipEntry("modrinth.index.json"))
                zip.write("""{"formatVersion":1,"game":"minecraft","versionId":"1.0","name":"Pack","dependencies":{"minecraft":"1.21.4"}}""".toByteArray())
                zip.closeEntry()

                val iconOut = java.io.ByteArrayOutputStream()
                javax.imageio.ImageIO.write(bigImg, "png", iconOut)
                zip.putNextEntry(java.util.zip.ZipEntry("icon.png"))
                zip.write(iconOut.toByteArray())
                zip.closeEntry()
            }
            val extractedKey = mgr.extractIconFromMrpack(mrpackWithIcon, iconsDir)
            assertTrue(extractedKey != null && mgr.isCustomIconKey(extractedKey))
            assertTrue(mgr.resolveCustomIconFile(extractedKey, iconsDir)?.exists() == true)

            // .mrpack with corrupt/missing icon gracefully returns null instead of crashing
            val mrpackCorruptIcon = File(tempDir, "corrupt_icon.mrpack")
            java.util.zip.ZipOutputStream(mrpackCorruptIcon.outputStream()).use { zip ->
                zip.putNextEntry(java.util.zip.ZipEntry("icon.png"))
                zip.write("not-a-valid-png".toByteArray())
                zip.closeEntry()
            }
            assertEquals(null, mgr.extractIconFromMrpack(mrpackCorruptIcon, iconsDir))

            // 3. New Editor & Icon Picker XML localization keys exist in EN & ES
            val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
            val settingsRepo = SettingsRepositoryImpl(json, File(tempDir, "settings.json"))
            val translationRepo = TranslationRepositoryImpl(settingsRepo, File(tempDir, "languages"))
            val requiredKeys = listOf(
                "detail.utilities_title",
                "editor.sections_header",
                "editor.section_identity",
                "editor.section_identity_desc",
                "editor.section_version",
                "editor.section_version_desc",
                "editor.section_java",
                "editor.section_java_desc",
                "editor.section_window",
                "editor.section_window_desc",
                "editor.mc_version",
                "editor.loader_version",
                "editor.no_builds",
                "editor.live_preview",
                "editor.validation_incomplete",
                "icon.section_label",
                "icon.change_button",
                "icon.builtin_badge",
                "icon.custom_badge",
                "icon.custom_label",
                "icon.picker_hint",
                "icon.modal_title",
                "icon.modal_subtitle",
                "icon.builtin_section_title",
                "icon.custom_section_title",
                "icon.custom_formats_hint",
                "icon.add_custom_button",
                "icon.file_chooser_title",
                "icon.error_not_found",
                "icon.error_unsupported",
                "icon.error_too_large",
                "icon.error_corrupt",
                "icon.error_io",
            )
            translationRepo.setLanguage("en")
            val enCatalog = translationRepo.getCurrentCatalog()
            requiredKeys.forEach { key ->
                assertTrue(enCatalog.get(key) != key, "Missing EN key: $key")
            }
            translationRepo.setLanguage("es")
            val esCatalog = translationRepo.getCurrentCatalog()
            requiredKeys.forEach { key ->
                assertTrue(esCatalog.get(key) != key, "Missing ES key: $key")
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun forgeNeoForge261LaunchRulesJava25RepairSha1ConsoleLevelsAndI18nWork() {
        // 1. NeoForge 26.1+ year-based versioning + legacy 1.x versioning + Beta/Alpha stability inference
        assertEquals(listOf("26.1."), ModLoaderRepositoryImpl.neoForgePrefixesFor("26.1"))
        assertEquals(listOf("26.1.1.", "26.1."), ModLoaderRepositoryImpl.neoForgePrefixesFor("26.1.1"))
        assertEquals(listOf("21.4."), ModLoaderRepositoryImpl.neoForgePrefixesFor("1.21.4"))
        assertEquals(listOf("21.0."), ModLoaderRepositoryImpl.neoForgePrefixesFor("1.21"))
        assertEquals(
            LoaderVersionStability.BETA,
            LoaderVersionStability.infer("26.1.0.5-beta"),
        )
        assertEquals(
            LoaderVersionStability.ALPHA,
            LoaderVersionStability.infer("0.28.0-alpha.1"),
        )
        assertEquals(
            LoaderVersionStability.RELEASE,
            LoaderVersionStability.infer("0.16.10", stableFlag = true),
        )

        // 2. Java runtime inference (26.1+ -> Java 25, 1.20.5+ -> Java 21, 1.17-1.20.4 -> Java 17, <=1.16.5 -> Java 8)
        assertEquals(25, MinecraftRepositoryImpl.resolveRequiredJavaMajor("26.1"))
        assertEquals(25, MinecraftRepositoryImpl.resolveRequiredJavaMajor("26.1.1"))
        assertEquals(25, MinecraftRepositoryImpl.resolveRequiredJavaMajor("26w02a"))
        assertEquals(21, MinecraftRepositoryImpl.resolveRequiredJavaMajor("1.21.4"))
        assertEquals(21, MinecraftRepositoryImpl.resolveRequiredJavaMajor("1.20.5"))
        assertEquals(17, MinecraftRepositoryImpl.resolveRequiredJavaMajor("1.20.4"))
        assertEquals(8, MinecraftRepositoryImpl.resolveRequiredJavaMajor("1.16.5"))

        // 3. Modular Forge/NeoForge detection + classifier-preserving library dedupe
        val neoProfile = ModLoaderProfile(
            id = "neoforge-26.1.0.5-beta",
            mainClass = "cpw.mods.bootstraplauncher.BootstrapLauncher",
        )
        assertTrue(ModLoaderRepositoryImpl.isModularBootstrapLoader(neoProfile))
        val fabricProfile = ModLoaderProfile(
            id = "fabric-loader-0.16.10-1.21.4",
            mainClass = "net.fabricmc.loader.impl.launch.knot.KnotClient",
        )
        assertFalse(ModLoaderRepositoryImpl.isModularBootstrapLoader(fabricProfile))
        assertTrue(
            ModLoaderRepositoryImpl.libraryDedupeKey("org.lwjgl:lwjgl-glfw:3.3.3") !=
                ModLoaderRepositoryImpl.libraryDedupeKey("org.lwjgl:lwjgl-glfw:3.3.3:natives-linux"),
        )

        // 4. LaunchArgResolver evaluates features & os.arch rules cleanly (no empty --width/--height!)
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val customResRule = json.parseToJsonElement(
            """{"rules":[{"action":"allow","features":{"has_custom_resolution":true}}],"value":["--width","${'$'}{resolution_width}","--height","${'$'}{resolution_height}"]}""",
        ) as kotlinx.serialization.json.JsonObject
        assertFalse(LaunchArgResolver.isArgAllowed(customResRule, features = mapOf("has_custom_resolution" to false)))
        assertTrue(LaunchArgResolver.isArgAllowed(customResRule, features = mapOf("has_custom_resolution" to true)))

        val x86Rule = json.parseToJsonElement(
            """{"rules":[{"action":"allow","os":{"arch":"x86"}}],"value":"-Xss1M"}""",
        ) as kotlinx.serialization.json.JsonObject
        assertFalse(LaunchArgResolver.isArgAllowed(x86Rule, currentArch = "x64"))
        assertTrue(LaunchArgResolver.isArgAllowed(x86Rule, currentArch = "x86"))

        assertEquals(
            listOf("--username", "Alex", "--version", "26.1"),
            MinecraftLauncherImpl.stripEmptyOptionPairs(
                listOf("--username", "Alex", "--width", "", "--height", "", "--version", "26.1"),
                setOf("--width", "--height"),
            ),
        )
        assertEquals(
            listOf("-Xmx4G", "-Dmy.path=/tmp/my folder/lib"),
            MinecraftLauncherImpl.parseJvmArgs(
                """-Xmx4G "-Dmy.path=/tmp/my folder/lib"""",
            ),
        )

        // 5. Embedded console log level classification
        assertEquals(
            com.moddy.moddylauncher.core.process.ConsoleLogLevel.ERROR,
            com.moddy.moddylauncher.core.process.InstanceProcessManager.classifyLogLevel("[12:00:00] [main/ERROR]: Launch failed"),
        )
        assertEquals(
            com.moddy.moddylauncher.core.process.ConsoleLogLevel.ERROR,
            com.moddy.moddylauncher.core.process.InstanceProcessManager.classifyLogLevel("Caused by: java.lang.module.ResolutionException"),
        )
        assertEquals(
            com.moddy.moddylauncher.core.process.ConsoleLogLevel.WARN,
            com.moddy.moddylauncher.core.process.InstanceProcessManager.classifyLogLevel("[12:00:01] [Render thread/WARN]: Missing texture"),
        )
        assertEquals(
            com.moddy.moddylauncher.core.process.ConsoleLogLevel.SUCCESS,
            com.moddy.moddylauncher.core.process.InstanceProcessManager.classifyLogLevel("[REPAIR] Checked 10 files, repaired 1"),
        )

        // 6. SHA-1 integrity verification for Repair + all new EN/ES XML localization keys
        val tempDir = Files.createTempDirectory("moddy-repair-i18n-test").toFile()
        try {
            val sample = File(tempDir, "client.jar").apply { writeText("hello-minecraft") }
            val expectedSha1 = java.security.MessageDigest.getInstance("SHA-1")
                .digest("hello-minecraft".toByteArray())
                .joinToString("") { "%02x".format(it) }
            assertTrue(MinecraftRepositoryImpl.verifyFileSha1(sample, expectedSha1))
            assertFalse(MinecraftRepositoryImpl.verifyFileSha1(sample, "0000000000000000000000000000000000000000"))

            val settingsRepo = SettingsRepositoryImpl(json, File(tempDir, "settings.json"))
            val translationRepo = TranslationRepositoryImpl(settingsRepo, File(tempDir, "languages"))
            val requiredKeys = listOf(
                "detail.tab_console",
                "console.status_running",
                "console.status_stopped",
                "console.status_crashed",
                "console.auto_scroll",
                "console.copy_all",
                "console.copied",
                "console.clear",
                "console.stop_game",
                "console.empty_title",
                "console.filter_empty",
                "console.select_hint",
                "repair.button",
                "repair.in_progress",
                "repair.checked_badge",
                "repair.repaired_badge",
                "repair.loader_ok",
                "loader.stability_release",
                "loader.stability_beta",
                "loader.stability_alpha",
                "loader.show_beta_toggle",
                "loader.locked_running",
                "loader.locked_repairing",
                "loader.locked_updating",
                "loader.locked_downloading",
                "loader.locked_existing_mc",
                "loader.unlocked_mc_warning",
                "loader.unlock_button",
                "loader.lock_button",
                "loader.update_section_title",
                "loader.update_section_desc",
                "loader.update_available_label",
                "loader.up_to_date_label",
                "loader.update_badge",
                "loader.update_button",
                "loader.updating_button",
                "loader.update_mod_check_hint",
                "loader.post_update_title",
                "loader.post_update_checking",
                "loader.post_update_all_current",
                "loader.post_update_found",
                "loader.post_update_all_button",
                "loader.post_update_done_badge",
                "loader.post_update_skip",
            )
            translationRepo.setLanguage("en")
            val enCatalog = translationRepo.getCurrentCatalog()
            requiredKeys.forEach { key ->
                assertTrue(enCatalog.get(key) != key, "Missing EN key: $key")
            }
            translationRepo.setLanguage("es")
            val esCatalog = translationRepo.getCurrentCatalog()
            requiredKeys.forEach { key ->
                assertTrue(esCatalog.get(key) != key, "Missing ES key: $key")
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun v1015FeaturesOfflineBypassStatsActivityLogsInstanceArchiveAndSkinsWork() {
        val tempDir = Files.createTempDirectory("moddy-v1015-test").toFile()
        try {
            // 1. Official account requirement + hidden .offline_bypass dotfile
            val bypassFile = File(tempDir, ".offline_bypass")
            val offlineAcc = MinecraftAccount(id = "off-1", username = "OfflineGuy", type = AccountType.OFFLINE)
            val officialAcc = MinecraftAccount(id = "ms-1", username = "OfficialGuy", type = AccountType.MICROSOFT)

            assertFalse(com.moddy.moddylauncher.core.auth.OfflineBypassConfig.isBypassEnabled(bypassFile))
            assertFalse(com.moddy.moddylauncher.core.auth.OfflineBypassConfig.isOfflineAccountUnlocked(listOf(offlineAcc), bypassFile))
            assertFalse(com.moddy.moddylauncher.core.auth.OfflineBypassConfig.canLaunchMinecraft(listOf(offlineAcc), offlineAcc, bypassFile))

            // Official account unlocks offline profiles and launching
            assertTrue(com.moddy.moddylauncher.core.auth.OfflineBypassConfig.isOfflineAccountUnlocked(listOf(officialAcc, offlineAcc), bypassFile))
            assertTrue(com.moddy.moddylauncher.core.auth.OfflineBypassConfig.canLaunchMinecraft(listOf(officialAcc, offlineAcc), offlineAcc, bypassFile))

            // Hidden bypass file unlocks offline accounts without an official sign-in
            com.moddy.moddylauncher.core.auth.OfflineBypassConfig.writeHiddenBypassFile(enabled = true, file = bypassFile)
            assertTrue(com.moddy.moddylauncher.core.auth.OfflineBypassConfig.isBypassEnabled(bypassFile))
            assertTrue(com.moddy.moddylauncher.core.auth.OfflineBypassConfig.canLaunchMinecraft(listOf(offlineAcc), offlineAcc, bypassFile))

            com.moddy.moddylauncher.core.auth.OfflineBypassConfig.writeHiddenBypassFile(enabled = false, file = bypassFile)
            assertFalse(com.moddy.moddylauncher.core.auth.OfflineBypassConfig.isBypassEnabled(bypassFile))

            // 2. Statistics Calculator (hours, days, streaks, sessions, per-instance share)
            val instA = InstanceData(id = 1, instanceName = "Alpha", versionFilter = "release", clientFilter = "fabric", version = "1.21.4")
            val instB = InstanceData(id = 2, instanceName = "Beta", versionFilter = "release", clientFilter = "vanilla", version = "1.20.4")
            val today = java.time.LocalDate.of(2026, 12, 20)
            val statsSummary = LauncherStatsCalculator.compute(
                instances = listOf(instA, instB),
                statsMap = mapOf(
                    1 to InstancePlayStats(
                        playTimeSeconds = 7200L,
                        lastPlayedEpochMillis = 2000L,
                        sessionCount = 4,
                        activeDays = setOf("2026-12-18", "2026-12-19", "2026-12-20"),
                    ),
                    2 to InstancePlayStats(
                        playTimeSeconds = 3600L,
                        lastPlayedEpochMillis = 1000L,
                        sessionCount = 2,
                        activeDays = setOf("2026-12-15", "2026-12-20"),
                    ),
                ),
                today = today,
            )
            assertEquals(10800L, statsSummary.totalPlayTimeSeconds)
            assertEquals(3.0, statsSummary.totalHoursDecimal, 0.001)
            assertEquals(4, statsSummary.totalActiveDays)
            assertEquals(3, statsSummary.currentDayStreak)
            assertEquals(3, statsSummary.bestDayStreak)
            assertEquals(6, statsSummary.totalSessions)
            assertEquals("Alpha", statsSummary.mostPlayedInstance?.instance?.instanceName)

            // 3. Activity Logging + ZIP & LOG Export
            val logsDir = File(tempDir, "logs")
            val prevLogsDir = com.moddy.moddylauncher.core.logging.LauncherActivityLogger.logsDirectory
            try {
                com.moddy.moddylauncher.core.logging.LauncherActivityLogger.logsDirectory = logsDir
                com.moddy.moddylauncher.core.logging.LauncherActivityLogger.info("TEST", "Launcher boot test")
                com.moddy.moddylauncher.core.logging.LauncherActivityLogger.warn("TEST", "Warning test")
                assertTrue(com.moddy.moddylauncher.core.logging.LauncherActivityLogger.listLogFiles(logsDir).isNotEmpty())

                val zipExport = com.moddy.moddylauncher.core.logging.LauncherActivityLogger.exportLogs(
                    File(tempDir, "exported-logs.zip"),
                    logsDir,
                )
                assertTrue(zipExport.exists() && zipExport.length() > 0L)
                ZipFile(zipExport).use { z ->
                    assertTrue(z.getEntry("system_summary.txt") != null)
                }
            } finally {
                com.moddy.moddylauncher.core.logging.LauncherActivityLogger.logsDirectory = prevLogsDir
            }

            // 4. Instance Export & Import (Sandbox enabled by default on import!)
            val testJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }
            val profilesDir = File(tempDir, "profiles")
            val iconsDir = File(tempDir, "icons")
            val instRepo = InMemoryInstanceRepository()
            val saveUseCase = SaveInstanceUseCase(instRepo)
            val settingsRepo = SettingsRepositoryImpl(testJson, File(tempDir, "settings.json"))
            val sourceInst = saveUseCase(
                InstanceData(
                    instanceName = "PackSource",
                    versionFilter = "release",
                    clientFilter = "fabric",
                    version = "1.21.4",
                    loaderVersion = "0.16.10",
                    sandboxEnabled = false,
                ),
            )
            File(profilesDir, "${sourceInst.id}/mods").apply { mkdirs() }.resolve("demo.jar").writeText("jar-bytes")
            val exporter = ExportInstanceArchiveUseCase(testJson)
            val archiveFile = exporter(sourceInst, File(tempDir, "pack_backup.moddyinst"), profilesDir = profilesDir)
            assertTrue(archiveFile.exists())

            val importer = ImportInstanceArchiveUseCase(saveUseCase, settingsRepo, testJson)
            val importedInst = importer(archiveFile, profilesDir = profilesDir, iconsDir = iconsDir)
            assertTrue(importedInst.sandboxEnabled, "Imported instances MUST enable Sandbox Mode by default")
            assertEquals("1.21.4", importedInst.version)
            assertTrue(File(profilesDir, "${importedInst.id}/mods/demo.jar").exists())

            // 5. Bundled Skin Library + Import (editor/export removed in 1.1.3)
            val bundledSkins = com.moddy.moddylauncher.core.skin.SkinLibraryManager.loadBundledSkins()
            assertTrue(bundledSkins.size >= 4, "Expected at least 4 bundled skins from resources/skins/")
            val samplePng = File(tempDir, "custom.png")
            val img = java.awt.image.BufferedImage(64, 64, java.awt.image.BufferedImage.TYPE_INT_ARGB)
            img.setRGB(0, 0, 64, 64, bundledSkins.first().pixels64x64, 0, 64)
            javax.imageio.ImageIO.write(img, "png", samplePng)
            val skinsDir = File(tempDir, "skins")
            val importedSkin = com.moddy.moddylauncher.core.skin.SkinLibraryManager.importSkinFile(samplePng, skinsDir).getOrThrow()
            assertEquals(64 * 64, importedSkin.pixels64x64.size)

            // 5a. Rename local skin & inject into instance resource pack for offline/local play
            val renamedSkin = com.moddy.moddylauncher.core.skin.SkinLibraryManager.renameLocalSkin(importedSkin, "My Hero Skin", skinsDir).getOrThrow()
            assertEquals("My Hero Skin", renamedSkin.name)
            assertTrue(File(renamedSkin.filePath!!).exists())
            val skinProfileDir = File(tempDir, "skin-profile").apply { mkdirs() }
            val fakeAssetsDir = File(tempDir, "skin-assets").apply { mkdirs() }
            val fakeHash = "abcdef1234567890abcdef1234567890"
            val officialSkinAcc = MinecraftAccount(
                id = "00000000-0000-0000-0000-000000000001",
                username = "OfficialTester",
                type = AccountType.MICROSOFT,
                skinUrl = "http://textures.minecraft.net/texture/$fakeHash",
            )
            val injected = com.moddy.moddylauncher.core.skin.LocalSkinInjector.syncForLaunch(
                profileDir = skinProfileDir,
                settings = LauncherSettings(selectedSkinId = renamedSkin.id, selectedSkinModel = "CLASSIC"),
                mcVersion = "1.21.4",
                localSkinsDir = skinsDir,
                activeAccount = officialSkinAcc,
                assetsDir = fakeAssetsDir,
            )
            assertTrue(injected)
            assertTrue(File(skinProfileDir, "resourcepacks/${com.moddy.moddylauncher.core.skin.LocalSkinInjector.PACK_FILE_NAME}").exists())
            assertTrue(File(skinProfileDir, "options.txt").readText().contains(com.moddy.moddylauncher.core.skin.LocalSkinInjector.PACK_FILE_NAME))
            assertTrue(File(fakeAssetsDir, "skins/ab/$fakeHash").exists(), "Local skin must override official account skin cache")
            // Resetting to Default Skin (empty selectedSkinId) cleans up both the pack and the official skin cache override
            val cleaned = com.moddy.moddylauncher.core.skin.LocalSkinInjector.syncForLaunch(
                profileDir = skinProfileDir,
                settings = LauncherSettings(selectedSkinId = ""),
                mcVersion = "1.21.4",
                localSkinsDir = skinsDir,
                activeAccount = officialSkinAcc,
                assetsDir = fakeAssetsDir,
            )
            assertFalse(cleaned)
            assertFalse(File(skinProfileDir, "resourcepacks/${com.moddy.moddylauncher.core.skin.LocalSkinInjector.PACK_FILE_NAME}").exists())
            assertFalse(File(fakeAssetsDir, "skins/ab/$fakeHash").exists(), "Default Skin must clear official skin cache override")

            // 5b. InstalledResourceMatcher duplicate detection (projectId, slug, filename)
            val installedList = listOf(
                InstalledModFile(
                    fileName = "sodium-fabric-0.6.0.jar",
                    displayName = "Sodium",
                    sizeBytes = 1024L,
                    enabled = true,
                    resourceType = ResourceType.MOD,
                    platform = ModPlatform.MODRINTH,
                    projectId = "AANobbMI",
                    slug = "sodium",
                ),
            )
            assertTrue(
                InstalledResourceMatcher.isInstalled(
                    ModSearchItem(id = "AANobbMI", slug = "sodium", title = "Sodium", description = "", author = "jellysquid3", downloads = 1, iconUrl = null, platform = ModPlatform.MODRINTH, resourceType = ResourceType.MOD),
                    installedList,
                ),
            )
            assertFalse(
                InstalledResourceMatcher.isInstalled(
                    ModSearchItem(id = "gvQqBUqZ", slug = "lithium", title = "Lithium", description = "", author = "jellysquid3", downloads = 1, iconUrl = null, platform = ModPlatform.MODRINTH, resourceType = ResourceType.MOD),
                    installedList,
                ),
            )

            // 6. Native/Custom FilePickerController filter & extension helpers
            val normalized = com.moddy.moddylauncher.core.files.FilePickerController.normalizeSaveExtension(
                File(tempDir, "backup"),
                com.moddy.moddylauncher.core.files.FilePickerMode.SAVE_FILE,
                listOf(com.moddy.moddylauncher.core.files.FilePickerFilter("Archive", listOf("moddyinst"))),
            )
            assertEquals("backup.moddyinst", normalized.name)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun forgeProfileWithoutJvmArgumentsDeserializesAndLegacyJava8DetectionWorks() {
        val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }
        val forge1165Json = """
            {
              "id": "1.16.5-forge-36.0.0",
              "inheritsFrom": "1.16.5",
              "mainClass": "cpw.mods.modlauncher.Launcher",
              "arguments": {
                "game": ["--launchTarget", "fmlclient"]
              },
              "libraries": []
            }
        """.trimIndent()
        val profile = json.decodeFromString<ModLoaderProfile>(forge1165Json)
        assertEquals("1.16.5-forge-36.0.0", profile.id)
        assertEquals(2, profile.arguments?.game?.size)
        assertTrue(profile.arguments?.jvm?.isEmpty() == true)

        // Forge version sorting places newest first
        val sorted = listOf("36.0.0", "36.2.34", "36.2.42", "36.1.0")
            .sortedWith(ModLoaderRepositoryImpl::compareLoaderVersionsDesc)
        assertEquals(listOf("36.2.42", "36.2.34", "36.1.0", "36.0.0"), sorted)

        // Legacy Forge 1.16.5 (< 36.2.34) triggers automatic Temurin 8u312
        assertTrue(MinecraftRepositoryImpl.requiresLegacyJava8ForForge("forge", "1.16.5", "36.0.0"))
        assertTrue(MinecraftRepositoryImpl.requiresLegacyJava8ForForge("forge", "1.16.5", "36.2.20"))
        assertFalse(MinecraftRepositoryImpl.requiresLegacyJava8ForForge("forge", "1.16.5", "36.2.34"))
        assertFalse(MinecraftRepositoryImpl.requiresLegacyJava8ForForge("forge", "1.16.5", "36.2.42"))
        assertFalse(MinecraftRepositoryImpl.requiresLegacyJava8ForForge("fabric", "1.16.5", "0.14.21"))

        // Modrinth facets support excluded loaders, excluded categories, and Client/Server environments
        val facets = ModCatalogRepositoryImpl.buildModrinthFacets(
            resourceType = ResourceType.MOD,
            minecraftVersion = "1.16.5",
            loader = ClientType.Forge,
            category = "adventure",
            excludedLoaders = setOf(ClientType.Fabric),
            excludedCategories = setOf("magic"),
            environments = setOf(ResourceEnvironment.CLIENT),
        )
        assertTrue(facets.contains(""""versions:1.16.5""""))
        assertTrue(facets.contains(""""categories:forge""""))
        assertTrue(facets.contains(""""categories!=fabric""""))
        assertTrue(facets.contains(""""categories:adventure""""))
        assertTrue(facets.contains(""""categories!=magic""""))
        assertTrue(facets.contains(""""client_side:required","client_side:optional""""))

        // Smart default instance naming & expanded built-in icon library
        assertEquals(
            "1.21.1",
            com.moddy.moddylauncher.presentation.instance.InstanceEditorViewModel.defaultInstanceName(
                "1.21.1",
                ClientType.Vanilla
            )
        )
        assertEquals(
            "1.16.5 Forge",
            com.moddy.moddylauncher.presentation.instance.InstanceEditorViewModel.defaultInstanceName(
                "1.16.5",
                ClientType.Forge
            )
        )
        assertEquals(
            "1.21.1 Fabric",
            com.moddy.moddylauncher.presentation.instance.InstanceEditorViewModel.defaultInstanceName(
                "1.21.1",
                ClientType.Fabric
            )
        )
        assertEquals(
            "1.21.1 NeoForge",
            com.moddy.moddylauncher.presentation.instance.InstanceEditorViewModel.defaultInstanceName(
                "1.21.1",
                ClientType.NeoForge
            )
        )
        assertEquals(
            "1.20.4 Quilt",
            com.moddy.moddylauncher.presentation.instance.InstanceEditorViewModel.defaultInstanceName(
                "1.20.4",
                ClientType.Quilt
            )
        )
        assertTrue(InstanceIcon.entries.size >= 16)
    }

    @Test
    fun startupPreloadCacheStoresBrowsePage1AndClearsOnlyDisposableCacheOnExit() {
        val tempRoot = Files.createTempDirectory("moddy-cache-cleanup-test").toFile()
        try {
            val cache = com.moddy.moddylauncher.core.cache.StartupPreloadCache()
            val samplePage = ResourceSearchPage(
                items = listOf(
                    ModSearchItem(
                        id = "AANobbMI",
                        slug = "sodium",
                        title = "Sodium",
                        description = "Rendering optimization",
                        author = "jellysquid3",
                        downloads = 10_000_000,
                        iconUrl = null,
                        platform = ModPlatform.MODRINTH,
                        resourceType = ResourceType.MOD,
                    ),
                ),
                page = 0,
                pageSize = 12,
                totalHits = 500,
            )

            cache.updateBrowsePage1(ModPlatform.MODRINTH, ResourceType.MOD, samplePage)
            assertEquals("Sodium", cache.getBrowsePage1(ModPlatform.MODRINTH, ResourceType.MOD)?.items?.firstOrNull()?.title)

            cache.clearAll()
            assertNull(cache.getBrowsePage1(ModPlatform.MODRINTH, ResourceType.MOD))

            // Disk cache cleanup must delete only files inside cache/ and preserve all user data
            val cacheDir = File(tempRoot, "cache").apply { mkdirs() }
            val cachedImg = File(cacheDir, "images/abc123.img").apply { parentFile.mkdirs(); writeText("bytes") }
            val tempCacheFile = File(cacheDir, "browse_tmp.json").apply { writeText("{}") }
            val userSettings = File(tempRoot, "settings.json").apply { writeText("""{"language":"en"}""") }
            val userProfile = File(tempRoot, "profiles/my-world/instance.json").apply { parentFile.mkdirs(); writeText("""{"id":1}""") }

            val deleted = com.moddy.moddylauncher.core.cache.StartupPreloadCache.clearSessionDiskCache(cacheDir)
            assertTrue(deleted >= 2)
            assertFalse(cachedImg.exists())
            assertFalse(tempCacheFile.exists())
            assertTrue(userSettings.isFile)
            assertTrue(userProfile.isFile)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun auditFixesKoinGraphEnumIdsAndXmlXxeProtectionWork() {
        // 1. Canonical Mojang/on-disk IDs and backward-compatible fromName parsing
        assertEquals("release", VersionType.Release.id)
        assertEquals("snapshot", VersionType.Snapshot.id)
        assertEquals("old_beta", VersionType.OldBeta.id)
        assertEquals("old_alpha", VersionType.OldAlpha.id)
        assertEquals(VersionType.OldBeta, VersionType.fromName("old_beta"))
        assertEquals(VersionType.OldBeta, VersionType.fromName("OldBeta"))
        assertEquals(VersionType.OldAlpha, VersionType.fromName("old_alpha"))
        assertEquals(VersionType.OldAlpha, VersionType.fromName("OldAlpha"))

        assertEquals("neo_forge", ClientType.NeoForge.id)
        assertEquals("fabric", ClientType.Fabric.id)
        assertEquals(ClientType.NeoForge, ClientType.fromName("neo_forge"))
        assertEquals(ClientType.NeoForge, ClientType.fromName("NeoForge"))
        assertEquals(ClientType.Fabric, ClientType.fromName("fabric"))
        assertEquals(ClientType.Fabric, ClientType.fromName("Fabric"))

        // 2. TranslationXmlCodec must reject DOCTYPE declarations (XXE protection active)
        val xxePayload = """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE foo [ <!ENTITY xxe "pwned"> ]>
            <resources lang="en" name="English"><string name="test">&xxe;</string></resources>
        """.trimIndent()
        assertFailsWith<Exception> {
            com.moddy.moddylauncher.core.i18n.TranslationXmlCodec.parse(xxePayload)
        }

        // 3. Koin DI graph resolves all repositories, services, and use cases with default params
        val koinApp = org.koin.dsl.koinApplication {
            modules(
                com.moddy.moddylauncher.di.NetworkModule,
                com.moddy.moddylauncher.di.RepositoryModule,
                com.moddy.moddylauncher.di.UseCaseModule,
                com.moddy.moddylauncher.di.ViewModelModule,
            )
        }
        try {
            val koin = koinApp.koin
            assertNotNull(koin.get<com.moddy.moddylauncher.domain.repository.SettingsRepository>())
            assertNotNull(koin.get<com.moddy.moddylauncher.domain.repository.TranslationRepository>())
            assertNotNull(koin.get<com.moddy.moddylauncher.domain.repository.InstanceStatsRepository>())
            assertNotNull(koin.get<com.moddy.moddylauncher.core.discord.DiscordRpcManager>())
            assertNotNull(koin.get<DeleteInstanceUseCase>())
            assertNotNull(koin.get<com.moddy.moddylauncher.domain.usecase.FactoryResetLauncherUseCase>())
            assertNotNull(koin.get<com.moddy.moddylauncher.domain.repository.MinecraftLauncher>())
        } finally {
            koinApp.close()
        }
    }

    @Test
    fun instanceManagementSearchCompatibilityAndToastsWork() {
        // 1. InstalledResourceCompatibility evaluates version, loader, vanilla, and dynamic mismatches
        val fabric1214 = InstanceData(
            id = 10,
            instanceName = "Main Fabric",
            versionFilter = VersionType.Release.id,
            clientFilter = ClientType.Fabric.id,
            version = "1.21.4",
            loaderVersion = "0.16.10",
        )
        val compatibleMod = InstalledModFile(
            fileName = "sodium-fabric-0.6.5+mc1.21.4.jar",
            displayName = "Sodium",
            sizeBytes = 1024L,
            enabled = true,
            resourceType = ResourceType.MOD,
            platform = ModPlatform.MODRINTH,
            author = "jellysquid3",
            gameVersions = listOf("1.21.4"),
            loaders = listOf("fabric"),
        )
        assertTrue(InstalledResourceCompatibility.evaluate(compatibleMod, fabric1214).compatible)

        val oldMcMod = compatibleMod.copy(gameVersions = listOf("1.20.4"))
        val mcMismatch = InstalledResourceCompatibility.evaluate(oldMcMod, fabric1214)
        assertFalse(mcMismatch.compatible)
        assertEquals("MC 1.20.4", mcMismatch.reason)

        val forgeMod = compatibleMod.copy(loaders = listOf("forge"))
        val loaderMismatch = InstalledResourceCompatibility.evaluate(forgeMod, fabric1214)
        assertFalse(loaderMismatch.compatible)
        assertEquals("Forge", loaderMismatch.reason)

        val vanillaInst = fabric1214.copy(clientFilter = ClientType.Vanilla.id)
        val vanillaMismatch = InstalledResourceCompatibility.evaluate(compatibleMod, vanillaInst)
        assertFalse(vanillaMismatch.compatible)

        val dynamicMismatch = InstalledResourceCompatibility.evaluate(
            compatibleMod,
            fabric1214,
            dynamicIncompatibleReason = "No build for MC 1.21.4",
        )
        assertFalse(dynamicMismatch.compatible)
        assertEquals("No build for MC 1.21.4", dynamicMismatch.reason)

        // 2. Alternative search query strips version/loader noise cleanly
        assertEquals(
            "Sodium",
            InstalledResourceCompatibility.alternativeSearchQuery(compatibleMod),
        )
        assertEquals(
            "iris shaders",
            InstalledResourceCompatibility.alternativeSearchQuery(
                compatibleMod.copy(
                    fileName = "iris-shaders-fabric-1.8.0+mc1.21.4.jar",
                    displayName = "iris-shaders-fabric-1.8.0+mc1.21.4",
                ),
            ),
        )

        // 3. InstanceDetailUiState filters installed resources by name, filename, author, and slug
        val irisMod = InstalledModFile(
            fileName = "iris-mc1.21.4.jar",
            displayName = "Iris Shaders",
            sizeBytes = 2048L,
            enabled = true,
            author = "coderbot",
            slug = "iris",
        )
        val detailState = com.moddy.moddylauncher.presentation.instance.InstanceDetailUiState(
            instance = fabric1214,
            installedResources = listOf(compatibleMod, irisMod),
            resourceSearchQuery = "coderbot",
        )
        assertEquals(listOf("Iris Shaders"), detailState.filteredInstalledResources.map { it.displayName })
        assertEquals(
            listOf("Sodium"),
            detailState.copy(resourceSearchQuery = "0.6.5").filteredInstalledResources.map { it.displayName },
        )

        // 4. LauncherToastBus queues, caps, and dismisses toasts cleanly
        com.moddy.moddylauncher.presentation.components.LauncherToastBus.clear()
        val t1 = com.moddy.moddylauncher.presentation.components.LauncherToastBus.show("Sodium", "Enabled")
        val t2 = com.moddy.moddylauncher.presentation.components.LauncherToastBus.show("Iris", "Disabled")
        assertEquals(2, com.moddy.moddylauncher.presentation.components.LauncherToastBus.toasts.value.size)
        com.moddy.moddylauncher.presentation.components.LauncherToastBus.dismiss(t1)
        assertEquals(listOf(t2), com.moddy.moddylauncher.presentation.components.LauncherToastBus.toasts.value.map { it.id })
        com.moddy.moddylauncher.presentation.components.LauncherToastBus.clear()

        // 5. New EN & ES localization keys exist
        val tempDir = Files.createTempDirectory("moddy-instance-i18n-test").toFile()
        try {
            val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
            val settingsRepo = SettingsRepositoryImpl(json, File(tempDir, "settings.json"))
            val translationRepo = TranslationRepositoryImpl(settingsRepo, File(tempDir, "languages"))
            val requiredKeys = listOf(
                "common.clear",
                "inst_settings.mc_version_title",
                "inst_settings.mc_version_desc",
                "inst_settings.mc_channel_label",
                "inst_settings.mc_version_change_hint",
                "inst_settings.loader_incompatible_hint",
                "detail.search_installed_placeholder",
                "detail.search_installed_empty",
                "detail.incompatible_badge",
                "detail.find_alternative",
            )
            translationRepo.setLanguage("en")
            val enCatalog = translationRepo.getCurrentCatalog()
            requiredKeys.forEach { key -> assertTrue(enCatalog.get(key) != key, "Missing EN key: $key") }
            translationRepo.setLanguage("es")
            val esCatalog = translationRepo.getCurrentCatalog()
            requiredKeys.forEach { key -> assertTrue(esCatalog.get(key) != key, "Missing ES key: $key") }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun settingsModalDraftDirtyStateAndI18nWork() {
        // 1. Global SettingsUiState tracks draft vs saved changes accurately
        val saved = LauncherSettings(themeMode = ThemeMode.DARK, defaultRamGb = 4)
        val cleanGlobal = com.moddy.moddylauncher.presentation.settings.SettingsUiState(
            savedSettings = saved,
            settings = saved,
        )
        assertFalse(cleanGlobal.hasUnsavedChanges)

        val dirtyGlobal = cleanGlobal.copy(settings = saved.copy(themeMode = ThemeMode.LIGHT))
        assertTrue(dirtyGlobal.hasUnsavedChanges)

        val revertedGlobal = dirtyGlobal.copy(settings = saved)
        assertFalse(revertedGlobal.hasUnsavedChanges)

        // 2. InstanceDetailUiState tracks draft edits against configBaseline accurately
        val baseline = com.moddy.moddylauncher.presentation.instance.InstanceConfigSnapshot(
            instanceName = "Survival",
            iconKey = "default",
            versionFilter = VersionType.Release,
            clientFilter = ClientType.Fabric,
            version = "1.21.4",
            loaderVersion = "0.16.10",
            javaExecutable = "Default",
            jvmArgs = AppConfig.DEFAULT_JVM_ARGS,
            width = "",
            height = "",
            fullWindow = false,
            sandboxEnabled = false,
        )
        val cleanInst = com.moddy.moddylauncher.presentation.instance.InstanceDetailUiState(
            configBaseline = baseline,
            instanceName = "Survival",
            iconKey = "default",
            versionFilter = VersionType.Release,
            clientFilter = ClientType.Fabric,
            version = "1.21.4",
            loaderVersion = "0.16.10",
            javaExecutable = "Default",
            jvmArgs = AppConfig.DEFAULT_JVM_ARGS,
            width = "",
            height = "",
            fullWindow = false,
            sandboxEnabled = false,
        )
        assertFalse(cleanInst.hasUnsavedConfigChanges)
        assertFalse(cleanInst.hasVersionOrLoaderChange)
        assertTrue(cleanInst.copy(version = "1.21.5").hasUnsavedConfigChanges)
        assertTrue(cleanInst.copy(version = "1.21.5").hasVersionOrLoaderChange)
        assertTrue(cleanInst.copy(loaderVersion = "0.16.12").hasVersionOrLoaderChange)
        assertTrue(cleanInst.copy(clientFilter = ClientType.NeoForge).hasVersionOrLoaderChange)
        assertTrue(cleanInst.copy(sandboxEnabled = true).hasUnsavedConfigChanges)
        assertFalse(cleanInst.copy(sandboxEnabled = true).hasVersionOrLoaderChange)
        assertFalse(cleanInst.copy(version = "1.21.5").copy(version = "1.21.4").hasUnsavedConfigChanges)

        // 3. New EN & ES settings modal localization keys exist
        val tempDir = Files.createTempDirectory("moddy-settings-modal-i18n-test").toFile()
        try {
            val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
            val settingsRepo = SettingsRepositoryImpl(json, File(tempDir, "settings.json"))
            val translationRepo = TranslationRepositoryImpl(settingsRepo, File(tempDir, "languages"))
            val requiredKeys = listOf(
                "settings.apply",
                "settings.discard",
                "settings.unsaved_changes_label",
                "settings.unsaved_tab_warning",
                "inst_settings.syncing_resources",
                "inst_settings.save_update_sync",
                "sync_modal.title_sync",
                "sync_modal.title_repair",
                "sync_modal.step_files",
                "sync_modal.step_repair_files",
                "sync_modal.step_resources",
                "sync_modal.step_updates",
                "sync_modal.complete_sync",
                "sync_modal.complete_repair",
                "sync_modal.in_progress_hint",
                "sync_modal.review_updates",
                "sync_modal.updates_badge",
            )
            translationRepo.setLanguage("en")
            val enCatalog = translationRepo.getCurrentCatalog()
            requiredKeys.forEach { key -> assertTrue(enCatalog.get(key) != key, "Missing EN key: $key") }
            assertEquals("5482 files checked", enCatalog.get("repair.checked_badge", 5482))
            assertEquals("1 repaired", enCatalog.get("repair.repaired_badge", 1))
            assertEquals("3 updates", enCatalog.get("sync_modal.updates_badge", 3))
            translationRepo.setLanguage("es")
            val esCatalog = translationRepo.getCurrentCatalog()
            requiredKeys.forEach { key -> assertTrue(esCatalog.get(key) != key, "Missing ES key: $key") }
            assertEquals("5482 archivos verificados", esCatalog.get("repair.checked_badge", 5482))
            assertEquals("1 reparados", esCatalog.get("repair.repaired_badge", 1))
            assertEquals("3 actualizaciones", esCatalog.get("sync_modal.updates_badge", 3))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private class FakeMicrosoftAuthRepository : MicrosoftAuthRepository {
        override suspend fun requestDeviceCode(): MicrosoftDeviceCodeInfo =
            MicrosoftDeviceCodeInfo("ABCD-1234", "dev", "https://microsoft.com/link", 900, 5, "")

        override suspend fun completeDeviceCodeLogin(
            codeInfo: MicrosoftDeviceCodeInfo,
            onStep: (MicrosoftAuthStep) -> Unit,
        ): MinecraftAccount = error("Not used in unit test")

        override suspend fun refreshAccount(account: MinecraftAccount): MinecraftAccount = account

        override suspend fun applySkinToProfile(
            account: MinecraftAccount,
            skinPngBytes: ByteArray,
            variant: String,
        ): MinecraftAccount = account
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