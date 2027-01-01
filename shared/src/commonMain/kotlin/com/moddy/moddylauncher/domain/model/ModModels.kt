package com.moddy.moddylauncher.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class ModPlatform(val displayName: String) {
    MODRINTH("Modrinth"),
    CURSEFORGE("CurseForge"),
}

enum class ResourceType(
    val displayName: String,
    val modrinthProjectType: String,
    val curseForgeClassId: Int,
    val requiresModLoader: Boolean,
) {
    MOD("Mods", "mod", 6, true),
    MODPACK("Modpacks", "modpack", 4471, false),
    SHADER("Shaders", "shader", 6552, false),
    RESOURCE_PACK("Resource Packs", "resourcepack", 12, false),
    DATAPACK("Datapacks", "datapack", 6945, false),
}

enum class ResourceSortOption(
    val displayName: String,
    val modrinthIndex: String,
    val curseForgeSortField: Int,
) {
    RELEVANCE("Relevancia", "relevance", 1),
    DOWNLOADS("Descargas", "downloads", 6),
    UPDATED("Actualizados", "updated", 3),
    NEWEST("Nuevos", "newest", 11),
}

enum class LoaderVersionStability {
    RELEASE,
    BETA,
    ALPHA,
    ;

    companion object {
        fun infer(version: String, stableFlag: Boolean = true): LoaderVersionStability {
            val lower = version.lowercase()
            return when {
                lower.contains("alpha") || lower.contains("-a.") || lower.contains("+alpha") -> ALPHA
                lower.contains("beta") || lower.contains("-b.") || lower.contains("-pre") || lower.contains("-rc") || lower.contains("snapshot") || !stableFlag -> BETA
                else -> RELEASE
            }
        }
    }
}

data class ModLoaderVersion(
    val loader: ClientType,
    val version: String,
    val stable: Boolean = true,
    val stability: LoaderVersionStability = LoaderVersionStability.infer(version, stable),
    val recommended: Boolean = false,
    val isLatest: Boolean = false,
)

data class PendingResourceUpdate(
    val fileName: String,
    val displayName: String,
    val resourceType: ResourceType,
    val latestVersionNumber: String,
    val latestFileName: String,
    val downloadUrl: String,
    val sizeBytes: Long = 0L,
)

data class InstanceRepairReport(
    val checkedFiles: Int,
    val repairedFiles: Int,
    val loaderRepaired: Boolean,
    val errors: List<String> = emptyList(),
)

data class RecentWorldInfo(
    val worldFolderName: String,
    val worldDisplayName: String,
    val instanceId: Int,
    val instanceName: String,
    val minecraftVersion: String,
    val instanceIconKey: String,
    val worldIconPath: String?,
    val lastPlayedMillis: Long,
)

data class InstanceWorldInfo(
    val folderName: String,
    val displayName: String,
    val iconPath: String?,
    val sizeBytes: Long,
    val lastPlayedMillis: Long,
)

data class InstanceDiskSummary(
    val instanceId: Int,
    val totalSizeBytes: Long,
    val lastUsedMillis: Long?,
    val modCount: Int,
)

data class InstanceCreatePreset(
    val suggestedName: String = "",
    val minecraftVersion: String = "",
    val loader: ClientType = ClientType.Vanilla,
    val iconKey: String = InstanceIcon.DEFAULT.key,
)

data class ModpackReleaseOption(
    val versionId: String,
    val versionName: String,
    val minecraftVersion: String,
    val loader: ClientType,
    val fileName: String = "",
    val downloadUrl: String = "",
    val sizeBytes: Long = 0L,
)

data class ResourceCompatibilityInfo(
    val resource: ModSearchItem,
    val supportedGameVersions: Set<String> = emptySet(),
    val supportedLoaders: Set<ClientType> = emptySet(),
    val rawLoaders: List<String> = emptyList(),
    val recommendedMinecraftVersion: String = "",
    val recommendedLoader: ClientType = ClientType.Vanilla,
    val recommendedLoaderVersion: String = "",
    val availableReleases: List<ModpackReleaseOption> = emptyList(),
)

data class ResourceUpdateResult(
    val updated: Boolean,
    val message: String,
    val newFileName: String? = null,
)

data class ModSearchItem(
    val id: String,
    val slug: String,
    val title: String,
    val description: String,
    val author: String,
    val downloads: Long,
    val platform: ModPlatform,
    val resourceType: ResourceType = ResourceType.MOD,
    val iconUrl: String? = null,
    val categories: List<String> = emptyList(),
)

data class ResourceSearchPage(
    val items: List<ModSearchItem>,
    val page: Int,
    val pageSize: Int,
    val totalHits: Int,
) {
    val totalPages: Int
        get() = if (totalHits <= 0) 1 else ((totalHits + pageSize - 1) / pageSize).coerceAtLeast(1)

    val hasPrevious: Boolean get() = page > 0
    val hasNext: Boolean get() = (page + 1) < totalPages
}

data class ModFileDownload(
    val fileName: String,
    val downloadUrl: String,
    val versionNumber: String,
    val sizeBytes: Long = 0L,
)

/**
 * Persisted source metadata saved in `<profile>/.moddy_resources.json` whenever a
 * resource is installed through the browser so installed cards match browser cards
 * and duplicate-install detection works reliably across restarts.
 */
@Serializable
data class InstalledResourceMetadata(
    val fileName: String,
    val platform: String = "",
    val projectId: String = "",
    val slug: String = "",
    val title: String = "",
    val author: String = "",
    val description: String = "",
    val iconUrl: String? = null,
    val versionNumber: String = "",
    val resourceType: String = ResourceType.MOD.name,
    val sha1: String? = null,
    val gameVersions: List<String> = emptyList(),
    val loaders: List<String> = emptyList(),
)

data class InstalledModFile(
    val fileName: String,
    val displayName: String,
    val sizeBytes: Long,
    val enabled: Boolean,
    val resourceType: ResourceType = ResourceType.MOD,
    val platform: ModPlatform? = null,
    val projectId: String? = null,
    val slug: String? = null,
    val author: String = "",
    val description: String = "",
    val iconUrl: String? = null,
    val versionNumber: String = "",
    val sha1: String? = null,
    val gameVersions: List<String> = emptyList(),
    val loaders: List<String> = emptyList(),
)

data class ResourceCompatibilityCheck(
    val compatible: Boolean,
    val reason: String? = null,
)

/**
 * Evaluates whether an installed mod or resource matches the instance's current
 * Minecraft version and mod loader, and derives clean search queries for finding alternatives.
 */
object InstalledResourceCompatibility {

    private fun normalizeLoaderSlug(raw: String): String =
        when (raw.trim().lowercase()) {
            "neo_forge", "neoforge" -> "neoforge"
            "fabric" -> "fabric"
            "forge" -> "forge"
            "quilt" -> "quilt"
            "vanilla" -> "vanilla"
            else -> raw.trim().lowercase()
        }

    fun evaluate(
        file: InstalledModFile,
        instance: InstanceData,
        dynamicIncompatibleReason: String? = null,
    ): ResourceCompatibilityCheck {
        if (!dynamicIncompatibleReason.isNullOrBlank()) {
            return ResourceCompatibilityCheck(compatible = false, reason = dynamicIncompatibleReason)
        }

        val instanceLoader = ClientType.fromName(instance.clientFilter)
        if (file.resourceType == ResourceType.MOD) {
            if (instanceLoader == ClientType.Vanilla) {
                return ResourceCompatibilityCheck(compatible = false, reason = "Vanilla")
            }
            if (file.loaders.isNotEmpty()) {
                val targetSlug = normalizeLoaderSlug(instanceLoader.id)
                val normalized = file.loaders.map(::normalizeLoaderSlug).toSet()
                val matches = targetSlug in normalized || (targetSlug == "quilt" && "fabric" in normalized)
                if (!matches) {
                    val expected = file.loaders.joinToString("/") { it.replaceFirstChar(Char::uppercase) }
                    return ResourceCompatibilityCheck(compatible = false, reason = expected)
                }
            }
        }

        if (file.gameVersions.isNotEmpty() && instance.version.isNotBlank()) {
            val matchesVersion = file.gameVersions.any { it.equals(instance.version, ignoreCase = true) }
            if (!matchesVersion) {
                val targetVersion = file.gameVersions.last()
                return ResourceCompatibilityCheck(compatible = false, reason = "MC $targetVersion")
            }
        }

        return ResourceCompatibilityCheck(compatible = true, reason = null)
    }

    fun alternativeSearchQuery(file: InstalledModFile): String {
        val base = file.displayName.trim().ifBlank {
            file.fileName
                .removeSuffix(".disabled")
                .removeSuffix(".jar")
                .removeSuffix(".zip")
                .removeSuffix(".mrpack")
        }
        return base
            .replace(Regex("""(?i)[-_+\s]+(fabric|forge|neoforge|quilt|mc\d[\d.]*)\b.*$"""), "")
            .replace(Regex("""(?i)[-_+\s]+v?\d+\.\d+[\d.\-+a-z]*$"""), "")
            .replace(Regex("""[\[\(][^\]\)]*[\]\)]"""), " ")
            .replace(Regex("""[_-]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .ifBlank { base }
    }
}

/**
 * Matches catalog items against already-installed instance resources using
 * project ID, slug, and normalized filename stem (catching both tracked and manual installs).
 */
object InstalledResourceMatcher {

    fun normalizeKey(raw: String): String =
        raw.lowercase()
            .removeSuffix(".disabled")
            .removeSuffix(".jar")
            .removeSuffix(".mrpack")
            .removeSuffix(".zip")
            .replace(Regex("[^a-z0-9]"), "")

    fun isInstalled(item: ModSearchItem, installed: List<InstalledModFile>): Boolean {
        if (installed.isEmpty()) return false
        val itemSlugNorm = normalizeKey(item.slug)
        val itemTitleNorm = normalizeKey(item.title)

        return installed.any { file ->
            // 1. Exact platform + projectId match (most reliable)
            if (!file.projectId.isNullOrBlank() && file.projectId.equals(item.id, ignoreCase = true) &&
                (file.platform == null || file.platform == item.platform)
            ) {
                return@any true
            }
            // 2. Exact slug match
            if (!file.slug.isNullOrBlank() && item.slug.isNotBlank() &&
                file.slug.equals(item.slug, ignoreCase = true)
            ) {
                return@any true
            }
            // 3. Filename / displayName stem heuristic for manually dropped files
            // Require exact match or separator boundary (e.g. "sodium-fabric-0.6.jar") so
            // "sodium" does NOT falsely match "sodium-extra".
            val fileStem = file.fileName.lowercase()
                .removeSuffix(".disabled")
                .removeSuffix(".jar")
                .removeSuffix(".mrpack")
                .removeSuffix(".zip")
            val fileNorm = normalizeKey(file.fileName)
            val displayNorm = normalizeKey(file.displayName)
            val slugPrefixWithSep = item.slug.lowercase().takeIf { it.length >= 4 }?.let { slug ->
                fileStem == slug ||
                    fileStem.startsWith("$slug-") && fileStem.removePrefix("$slug-").firstOrNull()?.isDigit() == true ||
                    fileStem.startsWith("${slug}_") && fileStem.removePrefix("${slug}_").firstOrNull()?.isDigit() == true
            } ?: false
            val slugMatchesFile = itemSlugNorm.length >= 4 &&
                (fileNorm == itemSlugNorm || displayNorm == itemSlugNorm || slugPrefixWithSep)
            val titleMatchesFile = itemTitleNorm.length >= 5 &&
                (fileNorm == itemTitleNorm || displayNorm == itemTitleNorm)
            slugMatchesFile || titleMatchesFile
        }
    }
}

/**
 * Subset of a modloader profile JSON (Fabric Meta / Forge / NeoForge version.json).
 */
@Serializable
data class ModLoaderProfile(
    val id: String = "",
    val inheritsFrom: String = "",
    val mainClass: String = "",
    val minecraftArguments: String? = null,
    val arguments: com.moddy.moddylauncher.domain.version.Arguments? = null,
    val libraries: List<ModLoaderLibrary> = emptyList(),
)

@Serializable
data class ModLoaderLibrary(
    val name: String,
    val url: String? = null,
    val downloads: com.moddy.moddylauncher.domain.version.DownloadsX? = null,
    val rules: List<com.moddy.moddylauncher.domain.version.RuleX>? = null,
)

// ==============================
// Fabric Meta DTOs
// ==============================

@Serializable
data class FabricLoaderEntry(
    val loader: FabricLoaderInfo,
)

@Serializable
data class FabricLoaderInfo(
    val version: String,
    val stable: Boolean = true,
)

// ==============================
// NeoForge Maven API DTO
// ==============================

@Serializable
data class NeoForgeVersionsResponse(
    val versions: List<String> = emptyList(),
)

// ==============================
// Modrinth API v2 DTOs
// ==============================

@Serializable
data class ModrinthSearchResponse(
    val hits: List<ModrinthHit> = emptyList(),
    @SerialName("total_hits")
    val totalHits: Int = 0,
    val offset: Int = 0,
    val limit: Int = 15,
)

@Serializable
data class ModrinthHit(
    @SerialName("project_id")
    val projectId: String,
    val slug: String = "",
    val title: String,
    val description: String = "",
    val author: String = "",
    val downloads: Long = 0L,
    @SerialName("icon_url")
    val iconUrl: String? = null,
    val categories: List<String> = emptyList(),
)

@Serializable
data class ModrinthVersion(
    val id: String,
    @SerialName("project_id")
    val projectId: String = "",
    @SerialName("version_number")
    val versionNumber: String = "",
    val loaders: List<String> = emptyList(),
    @SerialName("game_versions")
    val gameVersions: List<String> = emptyList(),
    val dependencies: List<ModrinthDependency> = emptyList(),
    val files: List<ModrinthVersionFile> = emptyList(),
)

@Serializable
data class ModrinthDependency(
    @SerialName("version_id")
    val versionId: String? = null,
    @SerialName("project_id")
    val projectId: String? = null,
    @SerialName("dependency_type")
    val dependencyType: String = "",
)

@Serializable
data class ModrinthUpdateRequest(
    val loaders: List<String> = emptyList(),
    @SerialName("game_versions")
    val gameVersions: List<String> = emptyList(),
)

@Serializable
data class ModrinthVersionFile(
    val url: String,
    val filename: String,
    val primary: Boolean = false,
    val size: Long = 0L,
)

@Serializable
data class ModrinthModpackIndex(
    val formatVersion: Int = 1,
    val game: String = "minecraft",
    val versionId: String = "1.0.0",
    val name: String = "",
    val summary: String = "",
    val dependencies: Map<String, String> = emptyMap(),
    val files: List<ModrinthModpackFile> = emptyList(),
)

@Serializable
data class ModrinthModpackFile(
    val path: String,
    val hashes: Map<String, String> = emptyMap(),
    val env: Map<String, String> = emptyMap(),
    val downloads: List<String> = emptyList(),
    val fileSize: Long = 0L,
)

enum class ResourceEnvironment(val displayName: String, val modrinthFacetKey: String) {
    CLIENT("Client", "client_side"),
    SERVER("Server", "server_side"),
}

enum class ResourceCategoryOption(val slug: String, val displayName: String) {
    ALL("", "All"),
    ADVENTURE("adventure", "Adventure"),
    COMBAT("combat", "Combat"),
    CHALLENGING("challenging", "Challenging"),
    LIGHTWEIGHT("lightweight", "Lightweight"),
    OPTIMIZATION("optimization", "Optimization"),
    MAGIC("magic", "Magic"),
    TECHNOLOGY("technology", "Technology"),
    DECORATION("decoration", "Decoration"),
    UTILITY("utility", "Utility"),
    EQUIPMENT("equipment", "Equipment"),
    MOBS("mobs", "Mobs"),
    WORLDGEN("worldgen", "World Generation"),
    STORAGE("storage", "Storage"),
    TRANSPORTATION("transportation", "Transportation"),
}

data class CatalogFilterPreset(
    val minecraftVersion: String = "",
    val loader: ClientType? = null,
    val resourceType: ResourceType? = null,
    val initialQuery: String = "",
)

// ==============================
// CurseForge API v1 DTOs
// ==============================

@Serializable
data class CurseForgeSearchResponse(
    val data: List<CurseForgeMod> = emptyList(),
    val pagination: CurseForgePagination? = null,
)

@Serializable
data class CurseForgePagination(
    val index: Int = 0,
    val pageSize: Int = 15,
    val resultCount: Int = 0,
    val totalCount: Int = 0,
)

@Serializable
data class CurseForgeFilesResponse(
    val data: List<CurseForgeFile> = emptyList(),
)

@Serializable
data class CurseForgeMod(
    val id: Int,
    val slug: String = "",
    val name: String,
    val summary: String = "",
    val downloadCount: Long = 0L,
    val logo: CurseForgeLogo? = null,
    val authors: List<CurseForgeAuthor> = emptyList(),
    val categories: List<CurseForgeCategory> = emptyList(),
)

@Serializable
data class CurseForgeLogo(
    val thumbnailUrl: String? = null,
    val url: String? = null,
)

@Serializable
data class CurseForgeAuthor(
    val name: String = "",
)

@Serializable
data class CurseForgeDependency(
    val modId: Int,
    val relationType: Int = 0, // 3 = RequiredDependency
)

@Serializable
data class CurseForgeFile(
    val id: Int,
    val displayName: String = "",
    val fileName: String,
    val fileLength: Long = 0L,
    val releaseType: Int = 1, // 1 = Release, 2 = Beta, 3 = Alpha
    val downloadUrl: String? = null,
    val gameVersions: List<String> = emptyList(),
    val dependencies: List<CurseForgeDependency> = emptyList(),
)

// ==============================
// Full Resource Details (Modrinth & CurseForge)
// ==============================

data class ModDetailInfo(
    val id: String,
    val title: String,
    val summary: String,
    val author: String,
    val platform: ModPlatform,
    val resourceType: ResourceType = ResourceType.MOD,
    val iconUrl: String? = null,
    val downloads: Long,
    val webUrl: String,
    val bodyHtml: String,
    val categories: List<String> = emptyList(),
    val loaders: List<String> = emptyList(),
    val gameVersions: List<String> = emptyList(),
    val license: String = "",
    val sourceUrl: String? = null,
    val wikiUrl: String? = null,
    val issuesUrl: String? = null,
    val discordUrl: String? = null,
)

@Serializable
data class ModrinthProjectDetail(
    val id: String,
    val slug: String = "",
    val title: String = "",
    val description: String = "",
    val body: String = "",
    @SerialName("icon_url")
    val iconUrl: String? = null,
    val downloads: Long = 0L,
    val categories: List<String> = emptyList(),
    val loaders: List<String> = emptyList(),
    @SerialName("game_versions")
    val gameVersions: List<String> = emptyList(),
    val license: ModrinthLicense? = null,
    @SerialName("source_url")
    val sourceUrl: String? = null,
    @SerialName("wiki_url")
    val wikiUrl: String? = null,
    @SerialName("issues_url")
    val issuesUrl: String? = null,
    @SerialName("discord_url")
    val discordUrl: String? = null,
)

@Serializable
data class ModrinthLicense(
    val id: String = "",
    val name: String = "",
)

@Serializable
data class CurseForgeModDetailResponse(
    val data: CurseForgeModDetail,
)

@Serializable
data class CurseForgeModDetail(
    val id: Int,
    val slug: String = "",
    val name: String = "",
    val summary: String = "",
    val downloadCount: Long = 0L,
    val logo: CurseForgeLogo? = null,
    val authors: List<CurseForgeAuthor> = emptyList(),
    val links: CurseForgeLinks? = null,
    val categories: List<CurseForgeCategory> = emptyList(),
)

@Serializable
data class CurseForgeLinks(
    val websiteUrl: String? = null,
    val wikiUrl: String? = null,
    val issuesUrl: String? = null,
    val sourceUrl: String? = null,
)

@Serializable
data class CurseForgeCategory(
    val name: String = "",
)

@Serializable
data class CurseForgeDescriptionResponse(
    val data: String = "",
)
