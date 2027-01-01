package com.moddy.moddylauncher.domain.repository

import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstalledModFile
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.ModDetailInfo
import com.moddy.moddylauncher.domain.model.ModFileDownload
import com.moddy.moddylauncher.domain.model.ModLoaderProfile
import com.moddy.moddylauncher.domain.model.ModLoaderVersion
import com.moddy.moddylauncher.domain.model.ModPlatform
import com.moddy.moddylauncher.domain.model.ModSearchItem
import com.moddy.moddylauncher.domain.model.PendingResourceUpdate
import com.moddy.moddylauncher.domain.model.ResourceCompatibilityInfo
import com.moddy.moddylauncher.domain.model.ResourceSearchPage
import com.moddy.moddylauncher.domain.model.ResourceSortOption
import com.moddy.moddylauncher.domain.model.ResourceType
import com.moddy.moddylauncher.domain.model.ResourceUpdateResult
import java.io.File

interface ModLoaderRepository {
    suspend fun getLoaderVersions(loader: ClientType, minecraftVersion: String): List<ModLoaderVersion>
    fun isModLoaderReady(loader: ClientType, minecraftVersion: String, loaderVersion: String): Boolean
    suspend fun prepareModLoader(
        loader: ClientType,
        minecraftVersion: String,
        loaderVersion: String,
        jre: File,
        output: (String) -> Unit = {},
        forceReinstall: Boolean = false,
    ): ModLoaderProfile?
}

interface ModCatalogRepository {
    fun hasCurseForgeApiKey(): Boolean
    suspend fun searchResources(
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
    ): ResourceSearchPage

    suspend fun getModDetails(mod: ModSearchItem): ModDetailInfo

    suspend fun getResourceCompatibility(resource: ModSearchItem): ResourceCompatibilityInfo

    suspend fun resolveCompatibleFile(
        mod: ModSearchItem,
        minecraftVersion: String,
        loader: ClientType,
    ): ModFileDownload

    suspend fun installResource(
        instance: InstanceData,
        resource: ModSearchItem,
        selectedRelease: com.moddy.moddylauncher.domain.model.ModpackReleaseOption? = null,
    ): File

    suspend fun updateInstalledResource(
        instance: InstanceData,
        resourceType: ResourceType,
        fileName: String,
    ): ResourceUpdateResult

    suspend fun checkInstalledResourceUpdates(
        instance: InstanceData,
        resourceTypes: List<ResourceType> = listOf(ResourceType.MOD, ResourceType.RESOURCE_PACK),
    ): List<PendingResourceUpdate>

    fun getInstalledResources(instance: InstanceData, resourceType: ResourceType): List<InstalledModFile>
    fun toggleResourceEnabled(instance: InstanceData, resourceType: ResourceType, fileName: String)
    fun deleteInstalledResource(instance: InstanceData, resourceType: ResourceType, fileName: String)
}
