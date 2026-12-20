package com.moddy.moddylauncher.data.remote

import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.util.ByteFormatter
import com.moddy.moddylauncher.core.util.MarkdownToHtmlConverter
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.CurseForgeDescriptionResponse
import com.moddy.moddylauncher.domain.model.CurseForgeFile
import com.moddy.moddylauncher.domain.model.CurseForgeFilesResponse
import com.moddy.moddylauncher.domain.model.CurseForgeModDetailResponse
import com.moddy.moddylauncher.domain.model.CurseForgeSearchResponse
import com.moddy.moddylauncher.domain.model.InstalledModFile
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.ModDetailInfo
import com.moddy.moddylauncher.domain.model.ModFileDownload
import com.moddy.moddylauncher.domain.model.ModPlatform
import com.moddy.moddylauncher.domain.model.ModSearchItem
import com.moddy.moddylauncher.domain.model.ModrinthModpackIndex
import com.moddy.moddylauncher.domain.model.ModrinthProjectDetail
import com.moddy.moddylauncher.domain.model.ModrinthSearchResponse
import com.moddy.moddylauncher.domain.model.ModrinthVersion
import com.moddy.moddylauncher.domain.model.ResourceSearchPage
import com.moddy.moddylauncher.domain.model.ResourceSortOption
import com.moddy.moddylauncher.domain.model.ResourceType
import com.moddy.moddylauncher.domain.repository.DownloadRepository
import com.moddy.moddylauncher.domain.repository.DownloadStateTracker
import com.moddy.moddylauncher.domain.repository.ModCatalogRepository
import com.moddy.moddylauncher.domain.repository.SettingsRepository
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import java.io.File
import java.util.zip.ZipFile

class ModCatalogRepositoryImpl(
    private val httpClient: HttpClient,
    private val downloader: DownloadRepository,
    private val downloadTracker: DownloadStateTracker,
    private val settingsRepository: SettingsRepository,
    private val json: Json,
) : ModCatalogRepository {

    override fun hasCurseForgeApiKey(): Boolean = resolveCurseForgeKey().isNotBlank()

    override suspend fun searchResources(
        platform: ModPlatform,
        resourceType: ResourceType,
        query: String,
        minecraftVersion: String,
        loader: ClientType,
        sort: ResourceSortOption,
        page: Int,
        pageSize: Int,
    ): ResourceSearchPage = when (platform) {
        ModPlatform.MODRINTH -> searchModrinth(
            resourceType = resourceType,
            query = query,
            minecraftVersion = minecraftVersion,
            loader = loader,
            sort = sort,
            page = page,
            pageSize = pageSize,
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

    override suspend fun resolveCompatibleFile(
        mod: ModSearchItem,
        minecraftVersion: String,
        loader: ClientType,
    ): ModFileDownload = when (mod.platform) {
        ModPlatform.MODRINTH -> resolveModrinthFile(mod.id, mod.resourceType, minecraftVersion, loader)
        ModPlatform.CURSEFORGE -> resolveCurseForgeFile(mod.id, mod.resourceType, minecraftVersion, loader)
    }

    override suspend fun installResource(
        instance: InstanceData,
        resource: ModSearchItem,
    ): File {
        val loader = ClientType.fromName(instance.clientFilter)
        if (resource.resourceType == ResourceType.MOD && loader == ClientType.vanilla) {
            error("Esta instancia es Vanilla. Cambiala a Fabric, Forge o NeoForge para instalar mods.")
        }

        downloadTracker.start(
            instanceId = instance.id,
            title = resource.title,
            stage = "Buscando archivo compatible (${resource.resourceType.displayName})...",
        )

        try {
            val fileInfo = resolveCompatibleFile(
                mod = resource,
                minecraftVersion = instance.version,
                loader = loader,
            )

            val targetDir = directoryFor(instance, resource.resourceType)
            targetDir.mkdirs()
            val destination = File(targetDir, fileInfo.fileName)

            downloadTracker.updateProgress(
                stage = "Descargando ${resource.title}...",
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
                        stage = "Descargando ${resource.title}...",
                        detail = detail,
                        progress = 0.15f + ratio * 0.55f,
                    )
                },
            )

            // If Modrinth .mrpack modpack, also unpack overrides & download embedded mod files
            if (resource.resourceType == ResourceType.MODPACK && destination.name.endsWith(".mrpack", ignoreCase = true)) {
                installMrpackIntoInstance(instance, destination, resource.title)
            }

            downloadTracker.complete("${resource.title} instalado en ${instance.instanceName}.")
            return destination
        } catch (e: Exception) {
            downloadTracker.fail(e.message ?: "Error instalando ${resource.title}")
            throw e
        }
    }

    private suspend fun installMrpackIntoInstance(
        instance: InstanceData,
        mrpackFile: File,
        packTitle: String,
    ) {
        val profileRoot = LauncherPaths.newProfile(instance.id.toString()).root.canonicalFile
        var index: ModrinthModpackIndex? = null

        ZipFile(mrpackFile).use { zip ->
            zip.getEntry("modrinth.index.json")?.let { entry ->
                val raw = zip.getInputStream(entry).bufferedReader().readText()
                index = runCatching { json.decodeFromString<ModrinthModpackIndex>(raw) }.getOrNull()
            }

            // Copy overrides/* into profile root safely
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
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

        val packFiles = index?.files.orEmpty().mapNotNull { file ->
            val url = file.downloads.firstOrNull()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val dest = File(profileRoot, file.path).canonicalFile
            if (!dest.path.startsWith(profileRoot.path + File.separator)) return@mapNotNull null
            url to dest
        }

        if (packFiles.isNotEmpty()) {
            downloadTracker.updateProgress(
                stage = "Instalando archivos de $packTitle...",
                detail = "0 / ${packFiles.size} archivos",
                progress = 0.72f,
            )
            downloader.downloadFilesInParallel(
                files = packFiles,
                maxParallelDownloads = 6,
                onBatchProgress = { done, total ->
                    val ratio = if (total > 0) done.toFloat() / total else 1f
                    downloadTracker.updateProgress(
                        stage = "Instalando archivos de $packTitle...",
                        detail = "$done / $total archivos",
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
            ResourceType.SHADER, ResourceType.RESOURCE_PACK -> listOf(".zip", ".zip.disabled")
        }

        return dir.listFiles()
            .orEmpty()
            .filter { file ->
                file.isFile && allowedExtensions.any { ext -> file.name.endsWith(ext, ignoreCase = true) }
            }
            .sortedBy { it.name.lowercase() }
            .map { file ->
                val enabled = !file.name.endsWith(".disabled", ignoreCase = true)
                val cleanName = file.name
                    .removeSuffix(".disabled")
                    .removeSuffix(".jar")
                    .removeSuffix(".mrpack")
                    .removeSuffix(".zip")
                InstalledModFile(
                    fileName = file.name,
                    displayName = cleanName,
                    sizeBytes = file.length(),
                    enabled = enabled,
                    resourceType = resourceType,
                )
            }
    }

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
    }

    private fun directoryFor(instance: InstanceData, resourceType: ResourceType): File {
        val profile = LauncherPaths.newProfile(instance.id.toString())
        return when (resourceType) {
            ResourceType.MOD -> profile.mods
            ResourceType.SHADER -> profile.shaderpacks
            ResourceType.RESOURCE_PACK -> profile.resourcepacks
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
        loader: ClientType,
        sort: ResourceSortOption,
        page: Int,
        pageSize: Int,
    ): ResourceSearchPage {
        val safePage = page.coerceAtLeast(0)
        val facets = buildModrinthFacets(resourceType, minecraftVersion, loader)
        val response = httpClient.get("https://api.modrinth.com/v2/search") {
            header(HttpHeaders.UserAgent, "${AppConfig.APP_NAME}/${AppConfig.APP_VERSION} (github.com/${AppConfig.GITHUB_OWNER}/${AppConfig.GITHUB_REPO})")
            if (query.isNotBlank()) parameter("query", query.trim())
            parameter("facets", facets)
            parameter("index", sort.modrinthIndex)
            parameter("offset", safePage * pageSize)
            parameter("limit", pageSize)
        }
        if (!response.status.isSuccess()) {
            error("Modrinth devolvio HTTP ${response.status.value}")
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

    private suspend fun resolveModrinthFile(
        projectId: String,
        resourceType: ResourceType,
        minecraftVersion: String,
        loader: ClientType,
    ): ModFileDownload {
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
            error("Modrinth devolvio HTTP ${response.status.value}")
        }

        val versions = response.body<List<ModrinthVersion>>()
        val chosenVersion = versions.firstOrNull()
            ?: fetchAnyModrinthVersionFallback(projectId)
            ?: error("No hay version compatible para $minecraftVersion en Modrinth.")
        val file = chosenVersion.files.firstOrNull { it.primary } ?: chosenVersion.files.firstOrNull()
            ?: error("La version seleccionada en Modrinth no contiene archivos.")

        return ModFileDownload(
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
        }.getOrNull()
    }

    // ==============================
    // CurseForge API v1
    // ==============================

    private suspend fun searchCurseForge(
        resourceType: ResourceType,
        query: String,
        minecraftVersion: String,
        loader: ClientType,
        sort: ResourceSortOption,
        page: Int,
        pageSize: Int,
    ): ResourceSearchPage {
        val apiKey = resolveCurseForgeKey()
        require(apiKey.isNotBlank()) {
            "Configura tu CurseForge API Key en Configuracion -> General para buscar en CurseForge."
        }

        val safePage = page.coerceAtLeast(0)
        val loaderId = if (resourceType == ResourceType.MOD || resourceType == ResourceType.MODPACK) {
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
            error("CurseForge devolvio HTTP ${response.status.value}. Verifica tu API Key.")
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
            error("CurseForge devolvio HTTP ${response.status.value}")
        }

        val files = response.body<CurseForgeFilesResponse>().data
        val file = files.firstOrNull()
            ?: error("No hay archivo compatible para $minecraftVersion en CurseForge.")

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
            error("Modrinth devolvio HTTP ${response.status.value} al cargar detalles.")
        }
        val detail = response.body<ModrinthProjectDetail>()
        val slugOrId = detail.slug.ifBlank { mod.slug.ifBlank { mod.id } }
        val rawBody = detail.body.ifBlank { detail.description.ifBlank { mod.description } }
        val section = when (mod.resourceType) {
            ResourceType.MOD -> "mod"
            ResourceType.MODPACK -> "modpack"
            ResourceType.SHADER -> "shader"
            ResourceType.RESOURCE_PACK -> "resourcepack"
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
            error("CurseForge devolvio HTTP ${detailResp.status.value} al cargar el recurso.")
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
        return System.getenv("CURSEFORGE_API_KEY")?.trim().orEmpty()
    }

    companion object {
        private const val MINECRAFT_CURSEFORGE_GAME_ID = 432

        fun modrinthLoaderSlug(loader: ClientType): String? = when (loader) {
            ClientType.fabric -> "fabric"
            ClientType.forge -> "forge"
            ClientType.neo_forge -> "neoforge"
            else -> null
        }

        fun curseForgeLoaderId(loader: ClientType): Int? = when (loader) {
            ClientType.forge -> 1
            ClientType.fabric -> 4
            ClientType.neo_forge -> 6
            else -> null
        }

        fun buildModrinthFacets(
            resourceType: ResourceType,
            minecraftVersion: String,
            loader: ClientType,
        ): String {
            val parts = mutableListOf("""["project_type:${resourceType.modrinthProjectType}"]""")
            if (minecraftVersion.isNotBlank()) {
                parts += """["versions:$minecraftVersion"]"""
            }
            if (resourceType == ResourceType.MOD || resourceType == ResourceType.MODPACK) {
                modrinthLoaderSlug(loader)?.let { slug ->
                    parts += """["categories:$slug"]"""
                }
            }
            return "[${parts.joinToString(",")}]"
        }

        fun resolveCurseForgeDownloadUrl(file: CurseForgeFile): String? {
            if (!file.downloadUrl.isNullOrBlank()) return file.downloadUrl
            if (file.id <= 0 || file.fileName.isBlank()) return null
            val firstPart = file.id / 1000
            val secondPart = file.id % 1000
            return "https://edge.forgecdn.net/files/$firstPart/$secondPart/${file.fileName}"
        }
    }
}
