package com.moddy.moddylauncher.data.remote

import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.util.ByteFormatter
import com.moddy.moddylauncher.core.util.MarkdownToHtmlConverter
import com.moddy.moddylauncher.domain.model.*
import com.moddy.moddylauncher.domain.repository.DownloadRepository
import com.moddy.moddylauncher.domain.repository.DownloadStateTracker
import com.moddy.moddylauncher.domain.repository.ModCatalogRepository
import com.moddy.moddylauncher.domain.repository.SettingsRepository
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.http.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile

class ModCatalogRepositoryImpl(
    private val httpClient: HttpClient,
    private val downloader: DownloadRepository,
    private val downloadTracker: DownloadStateTracker,
    private val settingsRepository: SettingsRepository,
    private val json: Json,
) : ModCatalogRepository {

    override fun hasCurseForgeApiKey(): Boolean = resolveCurseForgeKey().isNotBlank()

    private val metadataStore = InstanceResourceMetadataStore(json)

    override suspend fun searchResources(
        platform: ModPlatform,
        resourceType: ResourceType,
        query: String,
        minecraftVersion: String,
        loader: ClientType?,
        category: String,
        sort: ResourceSortOption,
        page: Int,
        pageSize: Int,
        excludedLoaders: Set<ClientType>,
        excludedCategories: Set<String>,
        environments: Set<ResourceEnvironment>,
    ): ResourceSearchPage = when (platform) {
        ModPlatform.MODRINTH -> searchModrinth(
            resourceType = resourceType,
            query = query,
            minecraftVersion = minecraftVersion,
            loader = loader,
            category = category,
            sort = sort,
            page = page,
            pageSize = pageSize,
            excludedLoaders = excludedLoaders,
            excludedCategories = excludedCategories,
            environments = environments,
        )

        ModPlatform.CURSEFORGE -> searchCurseForge(
            resourceType = resourceType,
            query = query,
            minecraftVersion = minecraftVersion,
            loader = loader,
            sort = sort,
            page = page,
            pageSize = pageSize,
        )
    }

    override suspend fun getModDetails(mod: ModSearchItem): ModDetailInfo = when (mod.platform) {
        ModPlatform.MODRINTH -> fetchModrinthDetails(mod)
        ModPlatform.CURSEFORGE -> fetchCurseForgeDetails(mod)
    }

    override suspend fun getResourceCompatibility(resource: ModSearchItem): ResourceCompatibilityInfo =
        when (resource.platform) {
            ModPlatform.MODRINTH -> fetchModrinthCompatibility(resource)
            ModPlatform.CURSEFORGE -> fetchCurseForgeCompatibility(resource)
        }

    override suspend fun resolveCompatibleFile(
        mod: ModSearchItem,
        minecraftVersion: String,
        loader: ClientType,
    ): ModFileDownload = when (mod.platform) {
        ModPlatform.MODRINTH -> resolveModrinthVersion(mod.id, mod.resourceType, minecraftVersion, loader).second
        ModPlatform.CURSEFORGE -> resolveCurseForgeFile(mod.id, mod.resourceType, minecraftVersion, loader)
    }

    override suspend fun installResource(
        instance: InstanceData,
        resource: ModSearchItem,
        selectedRelease: ModpackReleaseOption?,
    ): File {
        val loader = ClientType.fromName(instance.clientFilter)
        if (resource.resourceType == ResourceType.MOD && loader == ClientType.Vanilla) {
            error("This instance uses Vanilla. Switch it to Fabric, Forge, NeoForge, or Quilt to install mods.")
        }

        // Prevent duplicate installation of an already-installed resource in this instance
        if (resource.resourceType != ResourceType.MODPACK) {
            val existingInstalled = getInstalledResources(instance, resource.resourceType)
            if (InstalledResourceMatcher.isInstalled(resource, existingInstalled)) {
                error("'${resource.title}' is already installed in '${instance.instanceName}'.")
            }
        }

        downloadTracker.start(
            instanceId = instance.id,
            title = resource.title,
            stage = "Finding compatible file (${resource.resourceType.displayName})...",
        )

        try {
            var resolvedModrinthVersion: ModrinthVersion? = null
            val fileInfo = when {
                selectedRelease != null && selectedRelease.downloadUrl.isNotBlank() && selectedRelease.fileName.isNotBlank() -> {
                    ModFileDownload(
                        fileName = selectedRelease.fileName,
                        downloadUrl = selectedRelease.downloadUrl,
                        versionNumber = selectedRelease.versionName,
                        sizeBytes = selectedRelease.sizeBytes,
                    )
                }

                resource.platform == ModPlatform.MODRINTH -> {
                    val (ver, dl) = resolveModrinthVersion(resource.id, resource.resourceType, instance.version, loader)
                    resolvedModrinthVersion = ver
                    dl
                }

                else -> {
                    resolveCurseForgeFile(resource.id, resource.resourceType, instance.version, loader)
                }
            }

            val targetDir = directoryFor(instance, resource.resourceType)
            targetDir.mkdirs()
            val destination = File(targetDir, fileInfo.fileName)

            downloadTracker.updateProgress(
                stage = "Downloading ${resource.title}...",
                detail = fileInfo.fileName,
                progress = 0.15f,
            )

            downloader.downloadFile(
                url = fileInfo.downloadUrl,
                destination = destination,
                onProgress = { downloaded, total ->
                    val expected = if (total > 0) total else fileInfo.sizeBytes
                    val ratio = if (expected > 0) downloaded.toFloat() / expected else 0.5f
                    val detail = if (expected > 0) {
                        "${ByteFormatter.format(downloaded)} / ${ByteFormatter.format(expected)}"
                    } else {
                        ByteFormatter.format(downloaded)
                    }
                    downloadTracker.updateProgress(
                        stage = "Downloading ${resource.title}...",
                        detail = detail,
                        progress = 0.15f + ratio * 0.55f,
                    )
                },
            )

            if (resource.resourceType == ResourceType.MODPACK && destination.name.endsWith(
                    ".mrpack",
                    ignoreCase = true
                )
            ) {
                installMrpackIntoInstance(instance, destination, resource.title)
            } else if (destination.exists()) {
                val sha1 = runCatching { computeSha1(destination) }.getOrNull()
                val resolvedGameVersions = resolvedModrinthVersion?.gameVersions
                    ?.takeIf { it.isNotEmpty() }
                    ?: listOfNotNull(instance.version.takeIf { it.isNotBlank() })
                val resolvedLoaders = resolvedModrinthVersion?.loaders
                    ?.takeIf { it.isNotEmpty() }
                    ?: if (resource.resourceType == ResourceType.MOD) {
                        listOfNotNull(modrinthLoaderSlug(loader))
                    } else {
                        emptyList()
                    }
                saveResourceMetadata(
                    instance = instance,
                    metadata = InstalledResourceMetadata(
                        fileName = destination.name,
                        platform = resource.platform.name,
                        projectId = resource.id,
                        slug = resource.slug,
                        title = resource.title,
                        author = resource.author,
                        description = resource.description,
                        iconUrl = resource.iconUrl,
                        versionNumber = fileInfo.versionNumber,
                        resourceType = resource.resourceType.name,
                        sha1 = sha1,
                        gameVersions = resolvedGameVersions,
                        loaders = resolvedLoaders,
                    ),
                )
            }

            // Automatic required dependency installation (Modrinth & CurseForge)
            var depsInstalled = 0
            if (resource.resourceType == ResourceType.MOD) {
                if (resource.platform == ModPlatform.MODRINTH && resolvedModrinthVersion != null) {
                    depsInstalled = installRequiredModrinthDependencies(
                        instance = instance,
                        version = resolvedModrinthVersion,
                        targetDir = targetDir,
                        minecraftVersion = instance.version,
                        loader = loader,
                        visitedProjectIds = mutableSetOf(resource.id),
                    )
                } else if (resource.platform == ModPlatform.CURSEFORGE) {
                    val cfModId = resource.id.toIntOrNull()
                    if (cfModId != null) {
                        depsInstalled = installRequiredCurseForgeDependencies(
                            instance = instance,
                            modId = cfModId,
                            targetDir = targetDir,
                            minecraftVersion = instance.version,
                            loader = loader,
                            visitedModIds = mutableSetOf(cfModId),
                        )
                    }
                }
            }

            val depSuffix = if (depsInstalled > 0) " (+$depsInstalled dep.)" else ""
            downloadTracker.complete("${resource.title}$depSuffix instalado en ${instance.instanceName}.")
            return destination
        } catch (e: Exception) {
            downloadTracker.fail(e.message ?: "Error installing ${resource.title}")
            throw e
        }
    }

    private suspend fun installRequiredModrinthDependencies(
        instance: InstanceData,
        version: ModrinthVersion,
        targetDir: File,
        minecraftVersion: String,
        loader: ClientType,
        visitedProjectIds: MutableSet<String>,
        depth: Int = 0,
    ): Int {
        if (depth >= 5) return 0
        val installedProjectIds = loadResourceMetadataMap(instance).values
            .mapNotNull { it.projectId.takeIf { id -> id.isNotBlank() } }
            .toSet()

        val required = version.dependencies
            .filter { it.dependencyType.equals("required", ignoreCase = true) }
            .mapNotNull { it.projectId?.takeIf { id -> id.isNotBlank() && visitedProjectIds.add(id) } }

        var count = 0
        for ((index, depProjectId) in required.withIndex()) {
            if (depProjectId in installedProjectIds) continue
            runCatching {
                val (depVersion, depFile) = resolveModrinthVersion(
                    depProjectId,
                    ResourceType.MOD,
                    minecraftVersion,
                    loader
                )
                val dest = File(targetDir, depFile.fileName)
                if (!dest.exists() && !File(targetDir, "${depFile.fileName}.disabled").exists()) {
                    downloadTracker.updateProgress(
                        stage = "Installing required dependency...",
                        detail = "${depFile.fileName} (${index + 1}/${required.size})",
                        progress = 0.75f + (index.toFloat() / required.size.coerceAtLeast(1)) * 0.22f,
                    )
                    downloader.downloadFile(depFile.downloadUrl, dest)
                    val sha1 = runCatching { computeSha1(dest) }.getOrNull()
                    saveResourceMetadata(
                        instance = instance,
                        metadata = InstalledResourceMetadata(
                            fileName = dest.name,
                            platform = ModPlatform.MODRINTH.name,
                            projectId = depProjectId,
                            slug = "",
                            title = depFile.fileName.removeSuffix(".jar"),
                            author = "",
                            description = "Required dependency",
                            iconUrl = null,
                            versionNumber = depFile.versionNumber,
                            resourceType = ResourceType.MOD.name,
                            sha1 = sha1,
                        ),
                    )
                    count++
                }
                count += installRequiredModrinthDependencies(
                    instance = instance,
                    version = depVersion,
                    targetDir = targetDir,
                    minecraftVersion = minecraftVersion,
                    loader = loader,
                    visitedProjectIds = visitedProjectIds,
                    depth = depth + 1,
                )
            }.onFailure {
                if (it is CancellationException) {
                    currentCoroutineContext().ensureActive()
                }
            }
        }
        return count
    }

    private suspend fun installRequiredCurseForgeDependencies(
        instance: InstanceData,
        modId: Int,
        targetDir: File,
        minecraftVersion: String,
        loader: ClientType,
        visitedModIds: MutableSet<Int>,
        depth: Int = 0,
    ): Int {
        if (depth >= 4) return 0
        val apiKey = resolveCurseForgeKey()
        if (apiKey.isBlank()) return 0

        val installedProjectIds = loadResourceMetadataMap(instance).values
            .mapNotNull { it.projectId.takeIf { id -> id.isNotBlank() } }
            .toSet()

        val parentFile = runCatching {
            val loaderId = curseForgeLoaderId(loader)
            val response = httpClient.get("https://api.curseforge.com/v1/mods/$modId/files") {
                header("x-api-key", apiKey)
                header(HttpHeaders.Accept, "application/json")
                if (minecraftVersion.isNotBlank()) parameter("gameVersion", minecraftVersion)
                if (loaderId != null) parameter("modLoaderType", loaderId)
                parameter("pageSize", 10)
            }
            if (!response.status.isSuccess()) return 0
            response.body<CurseForgeFilesResponse>().data.minByOrNull { it.releaseType.coerceIn(1, 3) }
        }.onFailure {
            if (it is CancellationException) {
                currentCoroutineContext().ensureActive()
            }
        }.getOrNull() ?: return 0

        val requiredDepIds = parentFile.dependencies
            .filter { it.relationType == 3 } // 3 = RequiredDependency
            .map { it.modId }
            .filter { it > 0 && visitedModIds.add(it) }

        var count = 0
        for ((index, depModId) in requiredDepIds.withIndex()) {
            if (depModId.toString() in installedProjectIds) continue
            runCatching {
                val depFile = resolveCurseForgeFile(depModId.toString(), ResourceType.MOD, minecraftVersion, loader)
                val dest = File(targetDir, depFile.fileName)
                if (!dest.exists() && !File(targetDir, "${depFile.fileName}.disabled").exists()) {
                    downloadTracker.updateProgress(
                        stage = "Installing required dependency...",
                        detail = "${depFile.fileName} (${index + 1}/${requiredDepIds.size})",
                        progress = 0.75f + (index.toFloat() / requiredDepIds.size.coerceAtLeast(1)) * 0.22f,
                    )
                    downloader.downloadFile(depFile.downloadUrl, dest)
                    val sha1 = runCatching { computeSha1(dest) }.getOrNull()
                    saveResourceMetadata(
                        instance = instance,
                        metadata = InstalledResourceMetadata(
                            fileName = dest.name,
                            platform = ModPlatform.CURSEFORGE.name,
                            projectId = depModId.toString(),
                            slug = "",
                            title = depFile.fileName.removeSuffix(".jar"),
                            author = "",
                            description = "Required dependency",
                            iconUrl = null,
                            versionNumber = depFile.versionNumber,
                            resourceType = ResourceType.MOD.name,
                            sha1 = sha1,
                        ),
                    )
                    count++
                }
                count += installRequiredCurseForgeDependencies(
                    instance = instance,
                    modId = depModId,
                    targetDir = targetDir,
                    minecraftVersion = minecraftVersion,
                    loader = loader,
                    visitedModIds = visitedModIds,
                    depth = depth + 1,
                )
            }.onFailure {
                if (it is CancellationException) {
                    currentCoroutineContext().ensureActive()
                }
            }
        }
        return count
    }

    override suspend fun updateInstalledResource(
        instance: InstanceData,
        resourceType: ResourceType,
        fileName: String,
    ): ResourceUpdateResult {
        val dir = directoryFor(instance, resourceType)
        val currentFile = File(dir, fileName)
        if (!currentFile.exists() || !currentFile.isFile) {
            return ResourceUpdateResult(false, "File no longer exists on disk.")
        }

        val sha1 = computeSha1(currentFile)
        val loader = ClientType.fromName(instance.clientFilter)
        val loaders = when (resourceType) {
            ResourceType.MOD, ResourceType.MODPACK -> listOfNotNull(modrinthLoaderSlug(loader))
            ResourceType.SHADER -> listOf("iris", "optifine", "canvas", "minecraft")
            ResourceType.RESOURCE_PACK -> listOf("minecraft")
            ResourceType.DATAPACK -> listOf("datapack", "minecraft")
        }

        val response = httpClient.post("https://api.modrinth.com/v2/version_file/$sha1/update") {
            header(HttpHeaders.UserAgent, "${AppConfig.APP_NAME}/${AppConfig.APP_VERSION}")
            parameter("algorithm", "sha1")
            contentType(ContentType.Application.Json)
            setBody(
                ModrinthUpdateRequest(
                    loaders = loaders,
                    gameVersions = listOfNotNull(instance.version.takeIf { it.isNotBlank() }),
                ),
            )
        }

        if (response.status == HttpStatusCode.NotFound) {
            return ResourceUpdateResult(
                updated = false,
                message = "Not found on Modrinth (manual or CurseForge file).",
            )
        }
        if (!response.status.isSuccess()) {
            error("Modrinth returned HTTP ${response.status.value} while checking for updates.")
        }

        val latestVersion = response.body<ModrinthVersion>()
        val latestFile = latestVersion.files.firstOrNull { it.primary } ?: latestVersion.files.firstOrNull()
        ?: return ResourceUpdateResult(false, "The latest version does not contain any files.")

        val wasDisabled = fileName.endsWith(".disabled", ignoreCase = true)
        val cleanCurrentName = fileName.removeSuffix(".disabled")
        if (latestFile.filename.equals(
                cleanCurrentName,
                ignoreCase = true
            ) && latestFile.size == currentFile.length()
        ) {
            return ResourceUpdateResult(
                updated = false,
                message = "Ya esta actualizado (${latestVersion.versionNumber}).",
            )
        }

        val targetName = if (wasDisabled) "${latestFile.filename}.disabled" else latestFile.filename
        val targetFile = File(dir, targetName)
        val tempFile = File(dir, "$targetName.updating")

        downloadTracker.start(
            instanceId = instance.id,
            title = cleanCurrentName,
            stage = "Actualizando a ${latestVersion.versionNumber}...",
        )
        try {
            downloader.downloadFile(
                url = latestFile.url,
                destination = tempFile,
                onProgress = { downloaded, total ->
                    val expected = if (total > 0) total else latestFile.size
                    val ratio = if (expected > 0) downloaded.toFloat() / expected else 0.5f
                    downloadTracker.updateProgress(
                        stage = "Updating to ${latestVersion.versionNumber}...",
                        detail = latestFile.filename,
                        progress = 0.1f + ratio * 0.85f,
                    )
                },
            )
            val existingMeta = loadResourceMetadataMap(instance)[cleanCurrentName]
            if (currentFile.exists() && currentFile.canonicalFile != targetFile.canonicalFile) {
                currentFile.delete()
            } else if (targetFile.exists()) {
                targetFile.delete()
            }
            tempFile.renameTo(targetFile)

            val newBaseName = targetFile.name.removeSuffix(".disabled")
            if (!newBaseName.equals(cleanCurrentName, ignoreCase = true)) {
                removeResourceMetadata(instance, cleanCurrentName)
            }
            val newSha1 = runCatching { computeSha1(targetFile) }.getOrNull()
            saveResourceMetadata(
                instance = instance,
                metadata = InstalledResourceMetadata(
                    fileName = newBaseName,
                    platform = existingMeta?.platform?.ifBlank { ModPlatform.MODRINTH.name } ?: ModPlatform.MODRINTH.name,
                    projectId = existingMeta?.projectId.orEmpty(),
                    slug = existingMeta?.slug.orEmpty(),
                    title = existingMeta?.title.orEmpty(),
                    author = existingMeta?.author.orEmpty(),
                    description = existingMeta?.description.orEmpty(),
                    iconUrl = existingMeta?.iconUrl,
                    versionNumber = latestVersion.versionNumber,
                    resourceType = existingMeta?.resourceType?.ifBlank { resourceType.name } ?: resourceType.name,
                    sha1 = newSha1,
                    gameVersions = latestVersion.gameVersions.ifEmpty { listOfNotNull(instance.version.takeIf { it.isNotBlank() }) },
                    loaders = latestVersion.loaders.ifEmpty { loaders },
                ),
            )

            downloadTracker.complete("Actualizado a ${latestVersion.versionNumber}.")
            return ResourceUpdateResult(
                updated = true,
                message = "Actualizado a ${latestVersion.versionNumber}.",
                newFileName = targetName,
            )
        } catch (e: Exception) {
            tempFile.delete()
            downloadTracker.fail(e.message ?: "Error updating $cleanCurrentName")
            throw e
        }
    }

    override suspend fun checkInstalledResourceUpdates(
        instance: InstanceData,
        resourceTypes: List<ResourceType>,
    ): List<PendingResourceUpdate> {
        val loader = ClientType.fromName(instance.clientFilter)
        val pending = mutableListOf<PendingResourceUpdate>()

        for (resourceType in resourceTypes) {
            val installed = getInstalledResources(instance, resourceType)
            if (installed.isEmpty()) continue
            val dir = directoryFor(instance, resourceType)
            val loaders = when (resourceType) {
                ResourceType.MOD, ResourceType.MODPACK -> listOfNotNull(modrinthLoaderSlug(loader))
                ResourceType.SHADER -> listOf("iris", "optifine", "canvas", "minecraft")
                ResourceType.RESOURCE_PACK -> listOf("minecraft")
                ResourceType.DATAPACK -> listOf("datapack", "minecraft")
            }

            for ((fileName, displayName) in installed) {
                val file = File(dir, fileName)
                if (!file.exists() || !file.isFile) continue
                runCatching {
                    val sha1 = computeSha1(file)
                    val response = httpClient.post("https://api.modrinth.com/v2/version_file/$sha1/update") {
                        header(HttpHeaders.UserAgent, "${AppConfig.APP_NAME}/${AppConfig.APP_VERSION}")
                        parameter("algorithm", "sha1")
                        contentType(ContentType.Application.Json)
                        setBody(
                            ModrinthUpdateRequest(
                                loaders = loaders,
                                gameVersions = listOfNotNull(instance.version.takeIf { it.isNotBlank() }),
                            ),
                        )
                    }
                    if (!response.status.isSuccess()) return@runCatching

                    val latestVersion = response.body<ModrinthVersion>()
                    val latestFile = latestVersion.files.firstOrNull { it.primary }
                        ?: latestVersion.files.firstOrNull()
                        ?: return@runCatching

                    val cleanCurrentName = fileName.removeSuffix(".disabled")
                    val alreadyLatest = latestFile.filename.equals(cleanCurrentName, ignoreCase = true) &&
                            (latestFile.size <= 0L || latestFile.size == file.length())
                    if (!alreadyLatest) {
                        pending += PendingResourceUpdate(
                            fileName = fileName,
                            displayName = displayName,
                            resourceType = resourceType,
                            latestVersionNumber = latestVersion.versionNumber,
                            latestFileName = latestFile.filename,
                            downloadUrl = latestFile.url,
                            sizeBytes = latestFile.size,
                        )
                    }
                }.onFailure {
                    if (it is CancellationException) {
                        currentCoroutineContext().ensureActive()
                    }
                }
            }
        }
        return pending
    }

    private suspend fun installMrpackIntoInstance(
        instance: InstanceData,
        mrpackFile: File,
        packTitle: String,
    ) {
        val profileRoot = com.moddy.moddylauncher.core.config.InstancePaths.resolveProfileDir(instance)
            .apply { mkdirs() }.canonicalFile
        var index: ModrinthModpackIndex? = null

        withContext(Dispatchers.IO) {
            ZipFile(mrpackFile).use { zip ->
                zip.getEntry("modrinth.index.json")?.let { entry ->
                    val raw = zip.getInputStream(entry).bufferedReader().readText()
                    index = runCatching { json.decodeFromString<ModrinthModpackIndex>(raw) }.getOrNull()
                }

                val allEntries = zip.entries().toList()
                // Extract overrides/ first, then client-overrides/ so client-specific overrides always win
                val orderedOverrides = allEntries.filter { it.name.startsWith("overrides/") } +
                        allEntries.filter { it.name.startsWith("client-overrides/") }

                for (entry in orderedOverrides) {
                    val relativePath = when {
                        entry.name.startsWith("overrides/") -> entry.name.removePrefix("overrides/")
                        entry.name.startsWith("client-overrides/") -> entry.name.removePrefix("client-overrides/")
                        else -> null
                    } ?: continue

                    if (relativePath.isBlank()) continue
                    val outFile = File(profileRoot, relativePath).canonicalFile
                    if (!outFile.path.startsWith(profileRoot.path + File.separator)) continue

                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        zip.getInputStream(entry).buffered().use { input ->
                            outFile.outputStream().buffered().use { output -> input.copyTo(output) }
                        }
                    }
                }
            }
        }

        val packFiles = index?.files.orEmpty().mapNotNull { file ->
            // Skip server-only files per Modrinth .mrpack specification
            if (file.env["client"].equals("unsupported", ignoreCase = true)) return@mapNotNull null
            val url = file.downloads.firstOrNull()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val dest = File(profileRoot, file.path).canonicalFile
            if (!dest.path.startsWith(profileRoot.path + File.separator)) return@mapNotNull null
            url to dest
        }

        if (packFiles.isNotEmpty()) {
            downloadTracker.updateProgress(
                stage = "Installing files for $packTitle...",
                detail = "0 / ${packFiles.size} files",
                progress = 0.72f,
            )
            downloader.downloadFilesInParallel(
                files = packFiles,
                maxParallelDownloads = 6,
                onBatchProgress = { done, total ->
                    val ratio = if (total > 0) done.toFloat() / total else 1f
                    downloadTracker.updateProgress(
                        stage = "Installing files for $packTitle...",
                        detail = "$done / $total files",
                        progress = 0.72f + ratio * 0.26f,
                    )
                },
            )
        }
    }

    override fun getInstalledResources(instance: InstanceData, resourceType: ResourceType): List<InstalledModFile> {
        val dir = directoryFor(instance, resourceType)
        if (!dir.exists()) return emptyList()

        val allowedExtensions = when (resourceType) {
            ResourceType.MOD -> listOf(".jar", ".jar.disabled")
            ResourceType.MODPACK -> listOf(".mrpack", ".zip", ".mrpack.disabled", ".zip.disabled")
            ResourceType.SHADER, ResourceType.RESOURCE_PACK, ResourceType.DATAPACK -> listOf(".zip", ".zip.disabled")
        }

        val metadataMap = loadResourceMetadataMap(instance)

        return dir.listFiles()
            .orEmpty()
            .filter { file ->
                file.isFile && allowedExtensions.any { ext -> file.name.endsWith(ext, ignoreCase = true) }
            }
            .sortedBy { it.name.lowercase() }
            .map { file ->
                val enabled = !file.name.endsWith(".disabled", ignoreCase = true)
                val baseFileName = file.name.removeSuffix(".disabled")
                val meta = metadataMap[baseFileName]
                val cleanName = meta?.title?.takeIf { it.isNotBlank() } ?: baseFileName
                    .removeSuffix(".jar")
                    .removeSuffix(".mrpack")
                    .removeSuffix(".zip")
                val platform = meta?.platform?.takeIf { it.isNotBlank() }?.let { raw ->
                    runCatching { ModPlatform.valueOf(raw) }.getOrNull()
                }
                val resolvedLoaders = meta?.loaders?.takeIf { it.isNotEmpty() }
                    ?: if (resourceType == ResourceType.MOD && baseFileName.endsWith(".jar", ignoreCase = true)) {
                        detectJarLoaders(file)
                    } else {
                        emptyList()
                    }
                InstalledModFile(
                    fileName = file.name,
                    displayName = cleanName,
                    sizeBytes = file.length(),
                    enabled = enabled,
                    resourceType = resourceType,
                    platform = platform,
                    projectId = meta?.projectId?.takeIf { it.isNotBlank() },
                    slug = meta?.slug?.takeIf { it.isNotBlank() },
                    author = meta?.author.orEmpty(),
                    description = meta?.description.orEmpty(),
                    iconUrl = meta?.iconUrl,
                    versionNumber = meta?.versionNumber.orEmpty(),
                    sha1 = meta?.sha1,
                    gameVersions = meta?.gameVersions.orEmpty(),
                    loaders = resolvedLoaders,
                )
            }
    }

    private fun detectJarLoaders(file: File): List<String> = runCatching {
        ZipFile(file).use { zip ->
            buildList {
                if (zip.getEntry("fabric.mod.json") != null) add("fabric")
                if (zip.getEntry("quilt.mod.json") != null) add("quilt")
                if (zip.getEntry("META-INF/neoforge.mods.toml") != null) add("neoforge")
                if (zip.getEntry("META-INF/mods.toml") != null) add("forge")
            }
        }
    }.getOrDefault(emptyList())

    override fun toggleResourceEnabled(instance: InstanceData, resourceType: ResourceType, fileName: String) {
        val dir = directoryFor(instance, resourceType)
        val current = File(dir, fileName)
        if (!current.exists()) return

        val targetName = if (fileName.endsWith(".disabled", ignoreCase = true)) {
            fileName.removeSuffix(".disabled")
        } else {
            "$fileName.disabled"
        }
        current.renameTo(File(dir, targetName))
    }

    override fun deleteInstalledResource(instance: InstanceData, resourceType: ResourceType, fileName: String) {
        val dir = directoryFor(instance, resourceType)
        val target = File(dir, fileName)
        if (target.exists()) {
            target.delete()
        }
        removeResourceMetadata(instance, fileName.removeSuffix(".disabled"))
    }

    private fun loadResourceMetadataMap(instance: InstanceData): Map<String, InstalledResourceMetadata> =
        metadataStore.loadMap(instance)

    private fun saveResourceMetadata(instance: InstanceData, metadata: InstalledResourceMetadata) =
        metadataStore.save(instance, metadata)

    private fun removeResourceMetadata(instance: InstanceData, baseFileName: String) =
        metadataStore.remove(instance, baseFileName)

    private fun directoryFor(instance: InstanceData, resourceType: ResourceType): File {
        val profile = com.moddy.moddylauncher.core.config.InstancePaths.profileDirectory(instance)
        return when (resourceType) {
            ResourceType.MOD -> profile.mods
            ResourceType.SHADER -> profile.shaderpacks
            ResourceType.RESOURCE_PACK -> profile.resourcepacks
            ResourceType.DATAPACK -> profile.dataPacks
            ResourceType.MODPACK -> File(profile.root, "modpacks")
        }
    }

    // ==============================
    // Modrinth API v2
    // ==============================

    private suspend fun searchModrinth(
        resourceType: ResourceType,
        query: String,
        minecraftVersion: String,
        loader: ClientType?,
        category: String,
        sort: ResourceSortOption,
        page: Int,
        pageSize: Int,
        excludedLoaders: Set<ClientType> = emptySet(),
        excludedCategories: Set<String> = emptySet(),
        environments: Set<ResourceEnvironment> = emptySet(),
    ): ResourceSearchPage {
        val safePage = page.coerceAtLeast(0)
        val facets = buildModrinthFacets(
            resourceType = resourceType,
            minecraftVersion = minecraftVersion,
            loader = loader,
            category = category,
            excludedLoaders = excludedLoaders,
            excludedCategories = excludedCategories,
            environments = environments,
        )
        val response = httpClient.get("https://api.modrinth.com/v2/search") {
            header(
                HttpHeaders.UserAgent,
                "${AppConfig.APP_NAME}/${AppConfig.APP_VERSION} (github.com/${AppConfig.GITHUB_OWNER}/${AppConfig.GITHUB_REPO})"
            )
            if (query.isNotBlank()) parameter("query", query.trim())
            parameter("facets", facets)
            parameter("index", sort.modrinthIndex)
            parameter("offset", safePage * pageSize)
            parameter("limit", pageSize)
        }
        if (!response.status.isSuccess()) {
            error("Modrinth returned HTTP ${response.status.value}")
        }
        val body = response.body<ModrinthSearchResponse>()
        val items = body.hits.map { hit ->
            ModSearchItem(
                id = hit.projectId,
                slug = hit.slug,
                title = hit.title,
                description = hit.description,
                author = hit.author,
                downloads = hit.downloads,
                platform = ModPlatform.MODRINTH,
                resourceType = resourceType,
                iconUrl = hit.iconUrl,
                categories = hit.categories,
            )
        }
        return ResourceSearchPage(
            items = items,
            page = safePage,
            pageSize = pageSize,
            totalHits = body.totalHits,
        )
    }

    private suspend fun fetchModrinthCompatibility(resource: ModSearchItem): ResourceCompatibilityInfo {
        val projectResp = httpClient.get("https://api.modrinth.com/v2/project/${resource.id}") {
            header(HttpHeaders.UserAgent, "${AppConfig.APP_NAME}/${AppConfig.APP_VERSION}")
        }
        if (!projectResp.status.isSuccess()) {
            error("Modrinth returned HTTP ${projectResp.status.value} while checking compatibility.")
        }
        val detail = projectResp.body<ModrinthProjectDetail>()

        val allVersions = runCatching {
            val verResp = httpClient.get("https://api.modrinth.com/v2/project/${resource.id}/version") {
                header(HttpHeaders.UserAgent, "${AppConfig.APP_NAME}/${AppConfig.APP_VERSION}")
            }
            if (verResp.status.isSuccess()) verResp.body<List<ModrinthVersion>>() else emptyList()
        }.onFailure {
            if (it is CancellationException) {
                currentCoroutineContext().ensureActive()
            }
        }.getOrDefault(emptyList())

        val latestVersion = allVersions.firstOrNull()

        val allGameVersions = detail.gameVersions.ifEmpty {
            allVersions.flatMap { it.gameVersions }.distinct()
        }
        val rawLoaders = detail.loaders.ifEmpty {
            allVersions.flatMap { it.loaders }.distinct()
        }
        val supportedLoaders = rawLoaders.mapNotNull(::parseClientTypeFromLoaderName).toSet()

        val recommendedMc = latestVersion?.gameVersions?.lastOrNull()
            ?: allGameVersions.lastOrNull()
            ?: ""
        val latestLoaders = latestVersion?.loaders.orEmpty().mapNotNull(::parseClientTypeFromLoaderName)
        val recommendedLoader = when {
            !resource.resourceType.requiresModLoader && resource.resourceType != ResourceType.MODPACK -> ClientType.Vanilla
            latestLoaders.isNotEmpty() -> latestLoaders.first()
            supportedLoaders.isNotEmpty() -> supportedLoaders.first()
            else -> ClientType.Vanilla
        }

        val availableReleases = allVersions.flatMap { ver ->
            val primaryFile = ver.files.firstOrNull { it.primary } ?: ver.files.firstOrNull()
            val verLoader = ver.loaders.firstNotNullOfOrNull(::parseClientTypeFromLoaderName)
                ?: recommendedLoader
            val mcList = ver.gameVersions.ifEmpty { listOf(recommendedMc) }.filter { it.isNotBlank() }
            mcList.map { mcVer ->
                ModpackReleaseOption(
                    versionId = "${ver.id}::$mcVer",
                    versionName = ver.versionNumber.ifBlank { primaryFile?.filename ?: ver.id },
                    minecraftVersion = mcVer,
                    loader = verLoader,
                    fileName = primaryFile?.filename.orEmpty(),
                    downloadUrl = primaryFile?.url.orEmpty(),
                    sizeBytes = primaryFile?.size ?: 0L,
                )
            }
        }

        return ResourceCompatibilityInfo(
            resource = resource.copy(iconUrl = detail.iconUrl ?: resource.iconUrl),
            supportedGameVersions = allGameVersions.toSet(),
            supportedLoaders = supportedLoaders,
            rawLoaders = rawLoaders,
            recommendedMinecraftVersion = recommendedMc,
            recommendedLoader = recommendedLoader,
            availableReleases = availableReleases,
        )
    }

    private suspend fun resolveModrinthVersion(
        projectId: String,
        resourceType: ResourceType,
        minecraftVersion: String,
        loader: ClientType,
    ): Pair<ModrinthVersion, ModFileDownload> {
        val modrinthLoader = if (resourceType == ResourceType.MOD || resourceType == ResourceType.MODPACK) {
            modrinthLoaderSlug(loader)
        } else {
            null
        }

        val response = httpClient.get("https://api.modrinth.com/v2/project/$projectId/version") {
            header(HttpHeaders.UserAgent, "${AppConfig.APP_NAME}/${AppConfig.APP_VERSION}")
            if (modrinthLoader != null) parameter("loaders", """["$modrinthLoader"]""")
            if (minecraftVersion.isNotBlank()) parameter("game_versions", """["$minecraftVersion"]""")
        }
        if (!response.status.isSuccess()) {
            error("Modrinth returned HTTP ${response.status.value}")
        }

        val versions = response.body<List<ModrinthVersion>>()
        val chosenVersion = versions.firstOrNull()
            ?: fetchAnyModrinthVersionFallback(projectId)
            ?: error("No hay version compatible para $minecraftVersion en Modrinth.")
        val file = chosenVersion.files.firstOrNull { it.primary } ?: chosenVersion.files.firstOrNull()
        ?: error("The selected Modrinth version does not contain any files.")

        return chosenVersion to ModFileDownload(
            fileName = file.filename,
            downloadUrl = file.url,
            versionNumber = chosenVersion.versionNumber,
            sizeBytes = file.size,
        )
    }

    private suspend fun fetchAnyModrinthVersionFallback(projectId: String): ModrinthVersion? {
        return runCatching {
            val resp = httpClient.get("https://api.modrinth.com/v2/project/$projectId/version") {
                header(HttpHeaders.UserAgent, "${AppConfig.APP_NAME}/${AppConfig.APP_VERSION}")
            }
            if (resp.status.isSuccess()) resp.body<List<ModrinthVersion>>().firstOrNull() else null
        }.onFailure {
            if (it is CancellationException) {
                currentCoroutineContext().ensureActive()
            }
        }.getOrNull()
    }

    // ==============================
    // CurseForge API v1
    // ==============================

    private suspend fun searchCurseForge(
        resourceType: ResourceType,
        query: String,
        minecraftVersion: String,
        loader: ClientType?,
        sort: ResourceSortOption,
        page: Int,
        pageSize: Int,
    ): ResourceSearchPage {
        val apiKey = resolveCurseForgeKey()
        require(apiKey.isNotBlank()) {
            "Configure your CurseForge API Key in Settings -> General to search CurseForge."
        }

        val safePage = page.coerceAtLeast(0)
        val loaderId =
            if ((resourceType == ResourceType.MOD || resourceType == ResourceType.MODPACK) && loader != null) {
                curseForgeLoaderId(loader)
            } else {
                null
            }

        val response = httpClient.get("https://api.curseforge.com/v1/mods/search") {
            header("x-api-key", apiKey)
            header(HttpHeaders.Accept, "application/json")
            parameter("gameId", MINECRAFT_CURSEFORGE_GAME_ID)
            parameter("classId", resourceType.curseForgeClassId)
            if (minecraftVersion.isNotBlank()) parameter("gameVersion", minecraftVersion)
            if (loaderId != null) parameter("modLoaderType", loaderId)
            if (query.isNotBlank()) parameter("searchFilter", query.trim())
            parameter("sortField", sort.curseForgeSortField)
            parameter("sortOrder", "desc")
            parameter("index", safePage * pageSize)
            parameter("pageSize", pageSize)
        }
        if (!response.status.isSuccess()) {
            error("CurseForge returned HTTP ${response.status.value}. Please check your API Key.")
        }

        val body = response.body<CurseForgeSearchResponse>()
        val items = body.data.map { mod ->
            ModSearchItem(
                id = mod.id.toString(),
                slug = mod.slug,
                title = mod.name,
                description = mod.summary,
                author = mod.authors.firstOrNull()?.name.orEmpty(),
                downloads = mod.downloadCount,
                platform = ModPlatform.CURSEFORGE,
                resourceType = resourceType,
                iconUrl = mod.logo?.thumbnailUrl ?: mod.logo?.url,
                categories = mod.categories.map { it.name }.filter { it.isNotBlank() },
            )
        }
        val total = body.pagination?.totalCount ?: items.size
        return ResourceSearchPage(
            items = items,
            page = safePage,
            pageSize = pageSize,
            totalHits = total,
        )
    }

    private suspend fun fetchCurseForgeCompatibility(resource: ModSearchItem): ResourceCompatibilityInfo {
        val apiKey = resolveCurseForgeKey()
        require(apiKey.isNotBlank()) {
            "Configura tu CurseForge API Key en Configuracion -> General."
        }

        val filesResp = httpClient.get("https://api.curseforge.com/v1/mods/${resource.id}/files") {
            header("x-api-key", apiKey)
            header(HttpHeaders.Accept, "application/json")
            parameter("pageSize", 50)
        }
        if (!filesResp.status.isSuccess()) {
            error("CurseForge returned HTTP ${filesResp.status.value} while checking compatibility.")
        }

        val files = filesResp.body<CurseForgeFilesResponse>().data
        val allTags = files.flatMap { it.gameVersions }
        val supportedVersions = allTags.filter(::looksLikeMinecraftVersion).toSet()
        val supportedLoaders = allTags.mapNotNull(::parseClientTypeFromLoaderName).toSet()

        val latestTags = files.firstOrNull()?.gameVersions.orEmpty()
        val recommendedMc = latestTags.firstOrNull(::looksLikeMinecraftVersion)
            ?: supportedVersions.firstOrNull().orEmpty()
        val recommendedLoader = when {
            !resource.resourceType.requiresModLoader && resource.resourceType != ResourceType.MODPACK -> ClientType.Vanilla
            else -> latestTags.firstNotNullOfOrNull(::parseClientTypeFromLoaderName)
                ?: supportedLoaders.firstOrNull()
                ?: ClientType.Vanilla
        }

        val availableReleases = files.flatMap { cfFile ->
            val mcList = cfFile.gameVersions.filter(::looksLikeMinecraftVersion)
                .ifEmpty { listOfNotNull(recommendedMc.takeIf { it.isNotBlank() }) }
            val fileLoader = cfFile.gameVersions.firstNotNullOfOrNull(::parseClientTypeFromLoaderName)
                ?: recommendedLoader
            mcList.map { mcVer ->
                ModpackReleaseOption(
                    versionId = "${cfFile.id}::$mcVer",
                    versionName = cfFile.displayName.ifBlank { cfFile.fileName },
                    minecraftVersion = mcVer,
                    loader = fileLoader,
                    fileName = cfFile.fileName,
                    downloadUrl = cfFile.downloadUrl.orEmpty(),
                    sizeBytes = cfFile.fileLength,
                )
            }
        }

        return ResourceCompatibilityInfo(
            resource = resource,
            supportedGameVersions = supportedVersions,
            supportedLoaders = supportedLoaders,
            rawLoaders = supportedLoaders.map { it.displayName },
            recommendedMinecraftVersion = recommendedMc,
            recommendedLoader = recommendedLoader,
            availableReleases = availableReleases,
        )
    }

    private suspend fun resolveCurseForgeFile(
        modId: String,
        resourceType: ResourceType,
        minecraftVersion: String,
        loader: ClientType,
    ): ModFileDownload {
        val apiKey = resolveCurseForgeKey()
        require(apiKey.isNotBlank()) {
            "Configura tu CurseForge API Key en Configuracion para descargar desde CurseForge."
        }

        val loaderId = if (resourceType == ResourceType.MOD || resourceType == ResourceType.MODPACK) {
            curseForgeLoaderId(loader)
        } else {
            null
        }

        val response = httpClient.get("https://api.curseforge.com/v1/mods/$modId/files") {
            header("x-api-key", apiKey)
            header(HttpHeaders.Accept, "application/json")
            if (minecraftVersion.isNotBlank()) parameter("gameVersion", minecraftVersion)
            if (loaderId != null) parameter("modLoaderType", loaderId)
            parameter("pageSize", 10)
        }
        if (!response.status.isSuccess()) {
            error("CurseForge returned HTTP ${response.status.value}")
        }

        val files = response.body<CurseForgeFilesResponse>().data
        // Prefer stable Release (1) > Beta (2) > Alpha (3)
        val file = files.minByOrNull { it.releaseType.coerceIn(1, 3) }
            ?: error("No compatible file found for $minecraftVersion on CurseForge.")

        val url = resolveCurseForgeDownloadUrl(file)
            ?: error("El autor de este recurso restringio la descarga directa en CurseForge.")

        return ModFileDownload(
            fileName = file.fileName,
            downloadUrl = url,
            versionNumber = file.displayName.ifBlank { file.fileName },
            sizeBytes = file.fileLength,
        )
    }

    private suspend fun fetchModrinthDetails(mod: ModSearchItem): ModDetailInfo {
        val response = httpClient.get("https://api.modrinth.com/v2/project/${mod.id}") {
            header(HttpHeaders.UserAgent, "${AppConfig.APP_NAME}/${AppConfig.APP_VERSION}")
        }
        if (!response.status.isSuccess()) {
            error("Modrinth returned HTTP ${response.status.value} while loading details.")
        }
        val detail = response.body<ModrinthProjectDetail>()
        val slugOrId = detail.slug.ifBlank { mod.slug.ifBlank { mod.id } }
        val rawBody = detail.body.ifBlank { detail.description.ifBlank { mod.description } }
        val section = when (mod.resourceType) {
            ResourceType.MOD -> "mod"
            ResourceType.MODPACK -> "modpack"
            ResourceType.SHADER -> "shader"
            ResourceType.RESOURCE_PACK -> "resourcepack"
            ResourceType.DATAPACK -> "datapack"
        }

        return ModDetailInfo(
            id = detail.id.ifBlank { mod.id },
            title = detail.title.ifBlank { mod.title },
            summary = detail.description.ifBlank { mod.description },
            author = mod.author,
            platform = ModPlatform.MODRINTH,
            resourceType = mod.resourceType,
            iconUrl = detail.iconUrl ?: mod.iconUrl,
            downloads = detail.downloads.takeIf { it > 0 } ?: mod.downloads,
            webUrl = "https://modrinth.com/$section/$slugOrId",
            bodyHtml = MarkdownToHtmlConverter.toHtml(rawBody),
            categories = detail.categories.ifEmpty { mod.categories },
            loaders = detail.loaders,
            gameVersions = detail.gameVersions.takeLast(8).reversed(),
            license = detail.license?.name?.ifBlank { detail.license.id }.orEmpty(),
            sourceUrl = detail.sourceUrl,
            wikiUrl = detail.wikiUrl,
            issuesUrl = detail.issuesUrl,
            discordUrl = detail.discordUrl,
        )
    }

    private suspend fun fetchCurseForgeDetails(mod: ModSearchItem): ModDetailInfo {
        val apiKey = resolveCurseForgeKey()
        require(apiKey.isNotBlank()) {
            "Configura tu CurseForge API Key en Configuracion para ver detalles de CurseForge."
        }

        val detailResp = httpClient.get("https://api.curseforge.com/v1/mods/${mod.id}") {
            header("x-api-key", apiKey)
            header(HttpHeaders.Accept, "application/json")
        }
        if (!detailResp.status.isSuccess()) {
            error("CurseForge returned HTTP ${detailResp.status.value} while loading resource.")
        }
        val detail = detailResp.body<CurseForgeModDetailResponse>().data

        val descriptionHtml = runCatching {
            val descResp = httpClient.get("https://api.curseforge.com/v1/mods/${mod.id}/description") {
                header("x-api-key", apiKey)
                header(HttpHeaders.Accept, "application/json")
            }
            if (descResp.status.isSuccess()) {
                descResp.body<CurseForgeDescriptionResponse>().data
            } else {
                "<p>${detail.summary.ifBlank { mod.description }}</p>"
            }
        }.onFailure {
            if (it is CancellationException) {
                currentCoroutineContext().ensureActive()
            }
        }.getOrDefault("<p>${detail.summary.ifBlank { mod.description }}</p>")

        val fallbackWebUrl = if (detail.slug.isNotBlank()) {
            "https://www.curseforge.com/minecraft/mc-mods/${detail.slug}"
        } else {
            "https://www.curseforge.com/minecraft"
        }

        return ModDetailInfo(
            id = detail.id.toString(),
            title = detail.name.ifBlank { mod.title },
            summary = detail.summary.ifBlank { mod.description },
            author = detail.authors.firstOrNull()?.name?.ifBlank { mod.author } ?: mod.author,
            platform = ModPlatform.CURSEFORGE,
            resourceType = mod.resourceType,
            iconUrl = detail.logo?.thumbnailUrl ?: detail.logo?.url ?: mod.iconUrl,
            downloads = detail.downloadCount.takeIf { it > 0 } ?: mod.downloads,
            webUrl = detail.links?.websiteUrl?.takeIf { it.isNotBlank() } ?: fallbackWebUrl,
            bodyHtml = descriptionHtml,
            categories = detail.categories.map { it.name }.filter { it.isNotBlank() },
            sourceUrl = detail.links?.sourceUrl,
            wikiUrl = detail.links?.wikiUrl,
            issuesUrl = detail.links?.issuesUrl,
        )
    }

    private fun resolveCurseForgeKey(): String {
        val configured = settingsRepository.getSettings().curseForgeApiKey.trim()
        if (configured.isNotBlank()) return configured
        val envKey = System.getenv("CURSEFORGE_API_KEY")?.trim().orEmpty()
        if (envKey.isNotBlank()) return envKey
        return AppConfig.BUILT_IN_CURSEFORGE_API_KEY
    }

    private fun computeSha1(file: File): String {
        val digest = MessageDigest.getInstance("SHA-1")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(8192)
            var read = input.read(buffer)
            while (read != -1) {
                digest.update(buffer, 0, read)
                read = input.read(buffer)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val MINECRAFT_CURSEFORGE_GAME_ID = 432
        private val MC_VERSION_REGEX = Regex("""^\d+\.\d+(\.\d+)?$""")

        fun looksLikeMinecraftVersion(tag: String): Boolean = MC_VERSION_REGEX.matches(tag.trim())

        fun parseClientTypeFromLoaderName(raw: String): ClientType? = when (raw.trim().lowercase()) {
            "fabric" -> ClientType.Fabric
            "quilt" -> ClientType.Quilt
            "forge" -> ClientType.Forge
            "neoforge", "neo_forge", "neo-forge" -> ClientType.NeoForge
            else -> null
        }

        fun modrinthLoaderSlug(loader: ClientType): String? = when (loader) {
            ClientType.Fabric -> "fabric"
            ClientType.Quilt -> "quilt"
            ClientType.Forge -> "forge"
            ClientType.NeoForge -> "neoforge"
            else -> null
        }

        fun curseForgeLoaderId(loader: ClientType): Int? = when (loader) {
            ClientType.Forge -> 1
            ClientType.Fabric -> 4
            ClientType.Quilt -> 5
            ClientType.NeoForge -> 6
            else -> null
        }

        fun buildModrinthFacets(
            resourceType: ResourceType,
            minecraftVersion: String = "",
            loader: ClientType? = null,
            category: String = "",
            excludedLoaders: Set<ClientType> = emptySet(),
            excludedCategories: Set<String> = emptySet(),
            environments: Set<ResourceEnvironment> = emptySet(),
        ): String {
            val parts = mutableListOf("""["project_type:${resourceType.modrinthProjectType}"]""")
            if (minecraftVersion.isNotBlank()) {
                parts += """["versions:$minecraftVersion"]"""
            }
            if ((resourceType == ResourceType.MOD || resourceType == ResourceType.MODPACK) && loader != null) {
                modrinthLoaderSlug(loader)?.let { slug ->
                    parts += """["categories:$slug"]"""
                }
            }
            if (resourceType == ResourceType.MOD || resourceType == ResourceType.MODPACK) {
                excludedLoaders.forEach { excluded ->
                    if (excluded != loader) {
                        modrinthLoaderSlug(excluded)?.let { slug ->
                            parts += """["categories!=$slug"]"""
                        }
                    }
                }
            }
            if (category.isNotBlank()) {
                parts += """["categories:${category.trim().lowercase()}"]"""
            }
            excludedCategories.forEach { excludedSlug ->
                val clean = excludedSlug.trim().lowercase()
                if (clean.isNotBlank() && clean != category.trim().lowercase()) {
                    parts += """["categories!=$clean"]"""
                }
            }
            environments.forEach { env ->
                parts += """["${env.modrinthFacetKey}:required","${env.modrinthFacetKey}:optional"]"""
            }
            return "[${parts.joinToString(",")}]"
        }

        fun resolveCurseForgeDownloadUrl(file: CurseForgeFile): String? {
            if (!file.downloadUrl.isNullOrBlank()) return file.downloadUrl
            if (file.id <= 0 || file.fileName.isBlank()) return null
            val firstPart = file.id / 1000
            val secondPart = file.id % 1000
            val encodedName = java.net.URLEncoder.encode(file.fileName, "UTF-8").replace("+", "%20")
            return "https://edge.forgecdn.net/files/$firstPart/$secondPart/$encodedName"
        }
    }
}
