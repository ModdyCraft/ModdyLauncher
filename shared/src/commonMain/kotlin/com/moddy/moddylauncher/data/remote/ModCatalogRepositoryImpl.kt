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
import com.moddy.moddylauncher.domain.model.ModrinthProjectDetail
import com.moddy.moddylauncher.domain.model.ModrinthSearchResponse
import com.moddy.moddylauncher.domain.model.ModrinthVersion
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
import java.io.File

class ModCatalogRepositoryImpl(
    private val httpClient: HttpClient,
    private val downloader: DownloadRepository,
    private val downloadTracker: DownloadStateTracker,
    private val settingsRepository: SettingsRepository,
) : ModCatalogRepository {

    override fun hasCurseForgeApiKey(): Boolean = resolveCurseForgeKey().isNotBlank()

    override suspend fun searchMods(
        platform: ModPlatform,
        query: String,
        minecraftVersion: String,
        loader: ClientType,
    ): List<ModSearchItem> = when (platform) {
        ModPlatform.MODRINTH -> searchModrinth(query, minecraftVersion, loader)
        ModPlatform.CURSEFORGE -> searchCurseForge(query, minecraftVersion, loader)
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
        ModPlatform.MODRINTH -> resolveModrinthFile(mod.id, minecraftVersion, loader)
        ModPlatform.CURSEFORGE -> resolveCurseForgeFile(mod.id, minecraftVersion, loader)
    }

    override suspend fun installMod(
        instance: InstanceData,
        mod: ModSearchItem,
    ): File {
        val loader = ClientType.fromName(instance.clientFilter)
        require(loader != ClientType.vanilla) {
            "Esta instancia es Vanilla. Cambiala a Fabric, Forge o NeoForge para instalar mods."
        }

        downloadTracker.start(
            instanceId = instance.id,
            title = mod.title,
            stage = "Buscando archivo compatible (${loader.displayName} ${instance.version})...",
        )

        try {
            val modFile = resolveCompatibleFile(
                mod = mod,
                minecraftVersion = instance.version,
                loader = loader,
            )

            val modsDir = LauncherPaths.newProfile(instance.id.toString()).mods
            val destination = File(modsDir, modFile.fileName)

            downloadTracker.updateProgress(
                stage = "Descargando ${mod.title}...",
                detail = modFile.fileName,
                progress = 0.15f,
            )

            downloader.downloadFile(
                url = modFile.downloadUrl,
                destination = destination,
                onProgress = { downloaded, total ->
                    val expected = if (total > 0) total else modFile.sizeBytes
                    val ratio = if (expected > 0) downloaded.toFloat() / expected else 0.5f
                    val detail = if (expected > 0) {
                        "${ByteFormatter.format(downloaded)} / ${ByteFormatter.format(expected)}"
                    } else {
                        ByteFormatter.format(downloaded)
                    }
                    downloadTracker.updateProgress(
                        stage = "Descargando ${mod.title}...",
                        detail = detail,
                        progress = 0.15f + ratio * 0.85f,
                    )
                },
            )

            downloadTracker.complete("${mod.title} instalado en ${instance.instanceName}.")
            return destination
        } catch (e: Exception) {
            downloadTracker.fail(e.message ?: "Error instalando ${mod.title}")
            throw e
        }
    }

    override fun getInstalledMods(instance: InstanceData): List<InstalledModFile> {
        val modsDir = LauncherPaths.newProfile(instance.id.toString()).mods
        if (!modsDir.exists()) return emptyList()

        return modsDir.listFiles()
            .orEmpty()
            .filter { file ->
                file.isFile && (file.name.endsWith(".jar", ignoreCase = true) ||
                    file.name.endsWith(".jar.disabled", ignoreCase = true))
            }
            .sortedBy { it.name.lowercase() }
            .map { file ->
                val enabled = file.name.endsWith(".jar", ignoreCase = true)
                val cleanName = file.name
                    .removeSuffix(".disabled")
                    .removeSuffix(".jar")
                InstalledModFile(
                    fileName = file.name,
                    displayName = cleanName,
                    sizeBytes = file.length(),
                    enabled = enabled,
                )
            }
    }

    override fun toggleModEnabled(instance: InstanceData, fileName: String) {
        val modsDir = LauncherPaths.newProfile(instance.id.toString()).mods
        val current = File(modsDir, fileName)
        if (!current.exists()) return

        val targetName = if (fileName.endsWith(".disabled", ignoreCase = true)) {
            fileName.removeSuffix(".disabled")
        } else {
            "$fileName.disabled"
        }
        current.renameTo(File(modsDir, targetName))
    }

    override fun deleteInstalledMod(instance: InstanceData, fileName: String) {
        val modsDir = LauncherPaths.newProfile(instance.id.toString()).mods
        val target = File(modsDir, fileName)
        if (target.exists()) {
            target.delete()
        }
    }

    // ==============================
    // Modrinth API v2
    // ==============================

    private suspend fun searchModrinth(
        query: String,
        minecraftVersion: String,
        loader: ClientType,
    ): List<ModSearchItem> {
        val facets = buildModrinthFacets(minecraftVersion, loader)
        val response = httpClient.get("https://api.modrinth.com/v2/search") {
            header(HttpHeaders.UserAgent, "${AppConfig.APP_NAME}/${AppConfig.APP_VERSION} (github.com/${AppConfig.GITHUB_OWNER}/${AppConfig.GITHUB_REPO})")
            if (query.isNotBlank()) parameter("query", query.trim())
            parameter("facets", facets)
            parameter("limit", 20)
        }
        if (!response.status.isSuccess()) {
            error("Modrinth devolvio HTTP ${response.status.value}")
        }
        return response.body<ModrinthSearchResponse>().hits.map { hit ->
            ModSearchItem(
                id = hit.projectId,
                slug = hit.slug,
                title = hit.title,
                description = hit.description,
                author = hit.author,
                downloads = hit.downloads,
                platform = ModPlatform.MODRINTH,
                categories = hit.categories,
            )
        }
    }

    private suspend fun resolveModrinthFile(
        projectId: String,
        minecraftVersion: String,
        loader: ClientType,
    ): ModFileDownload {
        val modrinthLoader = modrinthLoaderSlug(loader)
            ?: error("Loader ${loader.displayName} no compatible con Modrinth.")

        val response = httpClient.get("https://api.modrinth.com/v2/project/$projectId/version") {
            header(HttpHeaders.UserAgent, "${AppConfig.APP_NAME}/${AppConfig.APP_VERSION}")
            parameter("loaders", """["$modrinthLoader"]""")
            parameter("game_versions", """["$minecraftVersion"]""")
        }
        if (!response.status.isSuccess()) {
            error("Modrinth devolvio HTTP ${response.status.value}")
        }

        val versions = response.body<List<ModrinthVersion>>()
        val chosenVersion = versions.firstOrNull()
            ?: error("No hay version compatible para ${loader.displayName} $minecraftVersion en Modrinth.")
        val file = chosenVersion.files.firstOrNull { it.primary } ?: chosenVersion.files.firstOrNull()
            ?: error("La version seleccionada en Modrinth no contiene archivos.")

        return ModFileDownload(
            fileName = file.filename,
            downloadUrl = file.url,
            versionNumber = chosenVersion.versionNumber,
            sizeBytes = file.size,
        )
    }

    // ==============================
    // CurseForge API v1
    // ==============================

    private suspend fun searchCurseForge(
        query: String,
        minecraftVersion: String,
        loader: ClientType,
    ): List<ModSearchItem> {
        val apiKey = resolveCurseForgeKey()
        require(apiKey.isNotBlank()) {
            "Configura tu CurseForge API Key en Configuracion -> General/APIs para buscar en CurseForge."
        }

        val loaderId = curseForgeLoaderId(loader)
        val response = httpClient.get("https://api.curseforge.com/v1/mods/search") {
            header("x-api-key", apiKey)
            header(HttpHeaders.Accept, "application/json")
            parameter("gameId", MINECRAFT_CURSEFORGE_GAME_ID)
            parameter("classId", MINECRAFT_CURSEFORGE_MODS_CLASS_ID)
            if (minecraftVersion.isNotBlank()) parameter("gameVersion", minecraftVersion)
            if (loaderId != null) parameter("modLoaderType", loaderId)
            if (query.isNotBlank()) parameter("searchFilter", query.trim())
            parameter("sortField", 2) // Popularity
            parameter("sortOrder", "desc")
            parameter("pageSize", 20)
        }
        if (!response.status.isSuccess()) {
            error("CurseForge devolvio HTTP ${response.status.value}. Verifica tu API Key.")
        }

        return response.body<CurseForgeSearchResponse>().data.map { mod ->
            ModSearchItem(
                id = mod.id.toString(),
                slug = mod.slug,
                title = mod.name,
                description = mod.summary,
                author = mod.authors.firstOrNull()?.name.orEmpty(),
                downloads = mod.downloadCount,
                platform = ModPlatform.CURSEFORGE,
            )
        }
    }

    private suspend fun resolveCurseForgeFile(
        modId: String,
        minecraftVersion: String,
        loader: ClientType,
    ): ModFileDownload {
        val apiKey = resolveCurseForgeKey()
        require(apiKey.isNotBlank()) {
            "Configura tu CurseForge API Key en Configuracion para descargar desde CurseForge."
        }

        val loaderId = curseForgeLoaderId(loader)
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
            ?: error("No hay archivo compatible para ${loader.displayName} $minecraftVersion en CurseForge.")

        val url = resolveCurseForgeDownloadUrl(file)
            ?: error("El autor de este mod restringio la descarga directa por terceros en CurseForge.")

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

        return ModDetailInfo(
            id = detail.id.ifBlank { mod.id },
            title = detail.title.ifBlank { mod.title },
            summary = detail.description.ifBlank { mod.description },
            author = mod.author,
            platform = ModPlatform.MODRINTH,
            downloads = detail.downloads.takeIf { it > 0 } ?: mod.downloads,
            webUrl = "https://modrinth.com/mod/$slugOrId",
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
            error("CurseForge devolvio HTTP ${detailResp.status.value} al cargar el mod.")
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
            "https://www.curseforge.com/minecraft/mc-mods"
        }

        return ModDetailInfo(
            id = detail.id.toString(),
            title = detail.name.ifBlank { mod.title },
            summary = detail.summary.ifBlank { mod.description },
            author = detail.authors.firstOrNull()?.name?.ifBlank { mod.author } ?: mod.author,
            platform = ModPlatform.CURSEFORGE,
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
        private const val MINECRAFT_CURSEFORGE_MODS_CLASS_ID = 6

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

        fun buildModrinthFacets(minecraftVersion: String, loader: ClientType): String {
            val parts = mutableListOf("""["project_type:mod"]""")
            if (minecraftVersion.isNotBlank()) {
                parts += """["versions:$minecraftVersion"]"""
            }
            modrinthLoaderSlug(loader)?.let { slug ->
                parts += """["categories:$slug"]"""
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
