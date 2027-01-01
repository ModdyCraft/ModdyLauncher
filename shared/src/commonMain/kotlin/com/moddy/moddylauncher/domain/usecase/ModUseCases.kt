package com.moddy.moddylauncher.domain.usecase

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstalledModFile
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.InstanceDiskSummary
import com.moddy.moddylauncher.domain.model.InstanceWorldInfo
import com.moddy.moddylauncher.domain.model.ModDetailInfo
import com.moddy.moddylauncher.domain.model.ModLoaderVersion
import com.moddy.moddylauncher.domain.model.ModPlatform
import com.moddy.moddylauncher.domain.model.ModSearchItem
import com.moddy.moddylauncher.domain.model.RecentWorldInfo
import com.moddy.moddylauncher.domain.model.ResourceCompatibilityInfo
import com.moddy.moddylauncher.domain.model.ResourceSearchPage
import com.moddy.moddylauncher.domain.model.ResourceSortOption
import com.moddy.moddylauncher.domain.model.ResourceType
import com.moddy.moddylauncher.domain.model.ResourceUpdateResult
import com.moddy.moddylauncher.domain.repository.ModCatalogRepository
import com.moddy.moddylauncher.domain.repository.ModLoaderRepository
import java.io.File

class GetLoaderVersionsUseCase(
    private val modLoaderRepository: ModLoaderRepository,
) {
    suspend operator fun invoke(loader: ClientType, minecraftVersion: String): List<ModLoaderVersion> {
        return modLoaderRepository.getLoaderVersions(loader, minecraftVersion)
    }
}

class SearchResourcesUseCase(
    private val modCatalogRepository: ModCatalogRepository,
) {
    suspend operator fun invoke(
        platform: ModPlatform,
        resourceType: ResourceType,
        query: String,
        minecraftVersion: String = "",
        loader: ClientType? = null,
        category: String = "",
        sort: ResourceSortOption = ResourceSortOption.RELEVANCE,
        page: Int = 0,
        pageSize: Int = 12,
        excludedLoaders: Set<ClientType> = emptySet(),
        excludedCategories: Set<String> = emptySet(),
        environments: Set<com.moddy.moddylauncher.domain.model.ResourceEnvironment> = emptySet(),
    ): ResourceSearchPage {
        return modCatalogRepository.searchResources(
            platform = platform,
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
    }
}

class GetModDetailsUseCase(
    private val modCatalogRepository: ModCatalogRepository,
) {
    suspend operator fun invoke(mod: ModSearchItem): ModDetailInfo {
        return modCatalogRepository.getModDetails(mod)
    }
}

class GetResourceCompatibilityUseCase(
    private val modCatalogRepository: ModCatalogRepository,
) {
    suspend operator fun invoke(resource: ModSearchItem): ResourceCompatibilityInfo {
        return modCatalogRepository.getResourceCompatibility(resource)
    }
}

class InstallResourceUseCase(
    private val modCatalogRepository: ModCatalogRepository,
) {
    suspend operator fun invoke(
        instance: InstanceData,
        resource: ModSearchItem,
        selectedRelease: com.moddy.moddylauncher.domain.model.ModpackReleaseOption? = null,
    ): File {
        return modCatalogRepository.installResource(instance, resource, selectedRelease)
    }
}

class UpdateInstalledResourceUseCase(
    private val modCatalogRepository: ModCatalogRepository,
) {
    suspend operator fun invoke(
        instance: InstanceData,
        resourceType: ResourceType,
        fileName: String,
    ): ResourceUpdateResult {
        return modCatalogRepository.updateInstalledResource(instance, resourceType, fileName)
    }
}

class CheckInstalledResourceUpdatesUseCase(
    private val modCatalogRepository: ModCatalogRepository,
) {
    suspend operator fun invoke(
        instance: InstanceData,
        resourceTypes: List<ResourceType> = listOf(ResourceType.MOD, ResourceType.RESOURCE_PACK),
    ): List<com.moddy.moddylauncher.domain.model.PendingResourceUpdate> {
        return modCatalogRepository.checkInstalledResourceUpdates(instance, resourceTypes)
    }
}

class InstallLoaderVersionUseCase(
    private val minecraftApi: com.moddy.moddylauncher.domain.repository.MinecraftApi,
    private val adoptiumRepository: com.moddy.moddylauncher.domain.repository.AdoptiumRepository,
    private val modLoaderRepository: ModLoaderRepository,
    private val saveInstance: SaveInstanceUseCase,
) {
    /**
     * Safely installs [newLoaderVersion] for [instance] and persists the updated instance
     * metadata ONLY after the loader installation succeeds.
     */
    suspend operator fun invoke(
        instance: InstanceData,
        newLoaderVersion: String,
        output: (String) -> Unit = {},
    ): InstanceData {
        val loader = ClientType.fromName(instance.clientFilter)
        require(loader != ClientType.vanilla && loader != ClientType.optifine) {
            "Vanilla instances do not use a modloader."
        }
        require(newLoaderVersion.isNotBlank()) { "Target loader version is empty." }

        val manifest = runCatching { minecraftApi.getVersion(instance.version) }.getOrNull()
        val javaMajor = if (!instance.javaExec.equals("Default", ignoreCase = true) && instance.javaExec.isNotBlank()) {
            instance.javaExec
        } else {
            com.moddy.moddylauncher.data.local.MinecraftRepositoryImpl
                .resolveRequiredJavaMajor(instance.version, manifest)
                .toString()
        }
        val jre = adoptiumRepository.downloadAdoptium(javaMajor, output)

        modLoaderRepository.prepareModLoader(
            loader = loader,
            minecraftVersion = instance.version,
            loaderVersion = newLoaderVersion,
            jre = jre,
            output = output,
            forceReinstall = true,
        )

        val updated = instance.copy(loaderVersion = newLoaderVersion)
        return saveInstance(updated)
    }
}

class GetInstalledResourcesUseCase(
    private val modCatalogRepository: ModCatalogRepository,
) {
    operator fun invoke(instance: InstanceData, resourceType: ResourceType): List<InstalledModFile> {
        return modCatalogRepository.getInstalledResources(instance, resourceType)
    }
}

class ToggleResourceUseCase(
    private val modCatalogRepository: ModCatalogRepository,
) {
    operator fun invoke(instance: InstanceData, resourceType: ResourceType, fileName: String) {
        modCatalogRepository.toggleResourceEnabled(instance, resourceType, fileName)
    }
}

class DeleteInstalledResourceUseCase(
    private val modCatalogRepository: ModCatalogRepository,
) {
    operator fun invoke(instance: InstanceData, resourceType: ResourceType, fileName: String) {
        modCatalogRepository.deleteInstalledResource(instance, resourceType, fileName)
    }
}

class HasCurseForgeKeyUseCase(
    private val modCatalogRepository: ModCatalogRepository,
) {
    operator fun invoke(): Boolean = modCatalogRepository.hasCurseForgeApiKey()
}

/**
 * Pure helper to determine which instances are compatible with a given resource.
 */
object ResourceCompatibilityMatcher {

    fun isCompatible(
        instance: InstanceData,
        compatibility: ResourceCompatibilityInfo,
    ): Boolean {
        val instanceLoader = ClientType.fromName(instance.clientFilter)
        val type = compatibility.resource.resourceType

        if (type.requiresModLoader) {
            if (instanceLoader == ClientType.vanilla) return false
            if (compatibility.supportedLoaders.isNotEmpty() && instanceLoader !in compatibility.supportedLoaders) {
                return false
            }
        }

        if (compatibility.supportedGameVersions.isNotEmpty() && instance.version.isNotBlank()) {
            if (instance.version !in compatibility.supportedGameVersions) {
                return false
            }
        }
        return true
    }

    fun filterCompatibleInstances(
        instances: List<InstanceData>,
        compatibility: ResourceCompatibilityInfo,
    ): List<InstanceData> = instances.filter { isCompatible(it, compatibility) }

    fun parseRamGb(jvmArgs: String, fallbackGb: Int = 4): Int {
        val match = Regex("""-Xmx(\d+)\s*([GMgm])""").find(jvmArgs) ?: return fallbackGb
        val amount = match.groupValues[1].toIntOrNull() ?: return fallbackGb
        return when (match.groupValues[2].uppercase()) {
            "M" -> (amount / 1024).coerceAtLeast(1)
            else -> amount.coerceIn(1, 32)
        }
    }

    fun applyRamGb(jvmArgs: String, ramGb: Int): String {
        val maxGb = ramGb.coerceIn(1, 32)
        val minGb = (maxGb / 2).coerceAtLeast(1)
        val cleaned = jvmArgs
            .replace(Regex("""-Xm[sx]\d+[GMgm]\b"""), "")
            .trim()
            .replace(Regex("""\s+"""), " ")
        return buildString {
            append("-Xms").append(minGb).append("G -Xmx").append(maxGb).append("G")
            if (cleaned.isNotBlank()) {
                append(' ').append(cleaned)
            }
        }
    }
}

/**
 * Scans all instance save folders and returns the most recently played Minecraft worlds.
 */
class GetRecentWorldsUseCase {
    operator fun invoke(
        instances: List<InstanceData>,
        limit: Int? = null,
        profilesDir: File = LauncherPaths.profiles,
    ): List<RecentWorldInfo> {
        val worlds = mutableListOf<RecentWorldInfo>()
        for (instance in instances) {
            val savesDir = File(com.moddy.moddylauncher.core.config.InstancePaths.resolveProfileDir(instance, profilesDir), "saves")
            if (!savesDir.exists() || !savesDir.isDirectory) continue

            savesDir.listFiles()
                .orEmpty()
                .filter { it.isDirectory }
                .forEach { worldDir ->
                    val levelDat = File(worldDir, "level.dat")
                    if (!levelDat.exists()) return@forEach
                    val iconFile = File(worldDir, "icon.png").takeIf { it.exists() && it.length() > 0L }
                    worlds += RecentWorldInfo(
                        worldFolderName = worldDir.name,
                        worldDisplayName = worldDir.name.replace('_', ' '),
                        instanceId = instance.id,
                        instanceName = instance.instanceName,
                        minecraftVersion = instance.version,
                        instanceIconKey = instance.iconKey,
                        worldIconPath = iconFile?.absolutePath,
                        lastPlayedMillis = levelDat.lastModified().takeIf { it > 0L } ?: worldDir.lastModified(),
                    )
                }
        }
        val sorted = worlds.sortedByDescending { it.lastPlayedMillis }
        return if (limit != null && limit > 0) sorted.take(limit) else sorted
    }
}

/**
 * Lists all worlds belonging to a single instance.
 */
class GetInstanceWorldsUseCase {
    operator fun invoke(
        instance: InstanceData,
        profilesDir: File = LauncherPaths.profiles,
    ): List<InstanceWorldInfo> {
        val savesDir = File(com.moddy.moddylauncher.core.config.InstancePaths.resolveProfileDir(instance, profilesDir), "saves")
        if (!savesDir.exists() || !savesDir.isDirectory) return emptyList()

        return savesDir.listFiles()
            .orEmpty()
            .filter { it.isDirectory && File(it, "level.dat").exists() }
            .map { worldDir ->
                val levelDat = File(worldDir, "level.dat")
                val iconFile = File(worldDir, "icon.png").takeIf { it.exists() && it.length() > 0L }
                InstanceWorldInfo(
                    folderName = worldDir.name,
                    displayName = worldDir.name.replace('_', ' '),
                    iconPath = iconFile?.absolutePath,
                    sizeBytes = computeDirectorySize(worldDir),
                    lastPlayedMillis = levelDat.lastModified().takeIf { it > 0L } ?: worldDir.lastModified(),
                )
            }
            .sortedByDescending { it.lastPlayedMillis }
    }
}

class DeleteInstanceWorldUseCase {
    operator fun invoke(
        instance: InstanceData,
        worldFolderName: String,
        profilesDir: File = LauncherPaths.profiles,
    ): Boolean {
        val savesDir = File(com.moddy.moddylauncher.core.config.InstancePaths.resolveProfileDir(instance, profilesDir), "saves").canonicalFile
        val target = File(savesDir, worldFolderName).canonicalFile
        if (!target.path.startsWith(savesDir.path + File.separator)) return false
        return if (target.exists() && target.isDirectory) target.deleteRecursively() else false
    }
}

/**
 * Computes lightweight disk usage & last-used timestamps for instances (used by List view).
 */
class GetInstanceDiskSummaryUseCase {
    operator fun invoke(
        instances: List<InstanceData>,
        profilesDir: File = LauncherPaths.profiles,
    ): Map<Int, InstanceDiskSummary> {
        return instances.associate { instance ->
            val root = com.moddy.moddylauncher.core.config.InstancePaths.resolveProfileDir(instance, profilesDir)
            val size = if (root.exists()) computeDirectorySize(root) else 0L
            val modsDir = File(root, "mods")
            val modCount = if (modsDir.exists()) {
                modsDir.listFiles().orEmpty().count { it.isFile && it.name.endsWith(".jar", ignoreCase = true) }
            } else {
                0
            }
            val latestWorldTouch = File(root, "saves")
                .takeIf { it.exists() }
                ?.listFiles()
                .orEmpty()
                .mapNotNull { File(it, "level.dat").takeIf { f -> f.exists() }?.lastModified() }
                .maxOrNull()
            val latestLogTouch = File(root, "logs/latest.log").takeIf { it.exists() }?.lastModified()
            val lastUsed = listOfNotNull(latestWorldTouch, latestLogTouch, root.takeIf { it.exists() }?.lastModified())
                .filter { it > 0L }
                .maxOrNull()

            instance.id to InstanceDiskSummary(
                instanceId = instance.id,
                totalSizeBytes = size,
                lastUsedMillis = lastUsed,
                modCount = modCount,
            )
        }
    }
}

private fun computeDirectorySize(dir: File): Long {
    if (!dir.exists()) return 0L
    if (dir.isFile) return dir.length()
    return dir.walkTopDown()
        .filter { it.isFile }
        .sumOf { it.length() }
}
