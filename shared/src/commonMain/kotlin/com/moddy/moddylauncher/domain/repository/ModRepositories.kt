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
    ): ModLoaderProfile?
}

interface ModCatalogRepository {
    fun hasCurseForgeApiKey(): Boolean
    suspend fun searchMods(
        platform: ModPlatform,
        query: String,
        minecraftVersion: String,
        loader: ClientType,
    ): List<ModSearchItem>

    suspend fun getModDetails(mod: ModSearchItem): ModDetailInfo

    suspend fun resolveCompatibleFile(
        mod: ModSearchItem,
        minecraftVersion: String,
        loader: ClientType,
    ): ModFileDownload

    suspend fun installMod(
        instance: InstanceData,
        mod: ModSearchItem,
    ): File

    fun getInstalledMods(instance: InstanceData): List<InstalledModFile>
    fun toggleModEnabled(instance: InstanceData, fileName: String)
    fun deleteInstalledMod(instance: InstanceData, fileName: String)
}
