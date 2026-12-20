package com.moddy.moddylauncher.domain.usecase

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstalledModFile
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.ModDetailInfo
import com.moddy.moddylauncher.domain.model.ModLoaderVersion
import com.moddy.moddylauncher.domain.model.ModPlatform
import com.moddy.moddylauncher.domain.model.ModSearchItem
import com.moddy.moddylauncher.domain.model.RecentWorldInfo
import com.moddy.moddylauncher.domain.model.ResourceSearchPage
import com.moddy.moddylauncher.domain.model.ResourceSortOption
import com.moddy.moddylauncher.domain.model.ResourceType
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
        minecraftVersion: String,
        loader: ClientType,
        sort: ResourceSortOption = ResourceSortOption.RELEVANCE,
        page: Int = 0,
        pageSize: Int = 12,
    ): ResourceSearchPage {
        return modCatalogRepository.searchResources(
            platform = platform,
            resourceType = resourceType,
            query = query,
            minecraftVersion = minecraftVersion,
            loader = loader,
            sort = sort,
            page = page,
            pageSize = pageSize,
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

class InstallResourceUseCase(
    private val modCatalogRepository: ModCatalogRepository,
) {
    suspend operator fun invoke(instance: InstanceData, resource: ModSearchItem): File {
        return modCatalogRepository.installResource(instance, resource)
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
 * Scans all instance save folders and returns the most recently played Minecraft worlds.
 */
class GetRecentWorldsUseCase {
    operator fun invoke(
        instances: List<InstanceData>,
        limit: Int = 2,
        profilesDir: File = LauncherPaths.profiles,
    ): List<RecentWorldInfo> {
        val worlds = mutableListOf<RecentWorldInfo>()
        for (instance in instances) {
            val savesDir = File(File(profilesDir, instance.id.toString()), "saves")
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
        return worlds
            .sortedByDescending { it.lastPlayedMillis }
            .take(limit)
    }
}
