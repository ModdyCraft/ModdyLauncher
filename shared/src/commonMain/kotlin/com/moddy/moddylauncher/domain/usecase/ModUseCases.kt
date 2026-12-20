package com.moddy.moddylauncher.domain.usecase

import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstalledModFile
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.ModDetailInfo
import com.moddy.moddylauncher.domain.model.ModLoaderVersion
import com.moddy.moddylauncher.domain.model.ModPlatform
import com.moddy.moddylauncher.domain.model.ModSearchItem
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

class SearchModsUseCase(
    private val modCatalogRepository: ModCatalogRepository,
) {
    suspend operator fun invoke(
        platform: ModPlatform,
        query: String,
        minecraftVersion: String,
        loader: ClientType,
    ): List<ModSearchItem> {
        return modCatalogRepository.searchMods(platform, query, minecraftVersion, loader)
    }
}

class GetModDetailsUseCase(
    private val modCatalogRepository: ModCatalogRepository,
) {
    suspend operator fun invoke(mod: ModSearchItem): ModDetailInfo {
        return modCatalogRepository.getModDetails(mod)
    }
}

class InstallModUseCase(
    private val modCatalogRepository: ModCatalogRepository,
) {
    suspend operator fun invoke(instance: InstanceData, mod: ModSearchItem): File {
        return modCatalogRepository.installMod(instance, mod)
    }
}

class GetInstalledModsUseCase(
    private val modCatalogRepository: ModCatalogRepository,
) {
    operator fun invoke(instance: InstanceData): List<InstalledModFile> {
        return modCatalogRepository.getInstalledMods(instance)
    }
}

class ToggleModUseCase(
    private val modCatalogRepository: ModCatalogRepository,
) {
    operator fun invoke(instance: InstanceData, fileName: String) {
        modCatalogRepository.toggleModEnabled(instance, fileName)
    }
}

class DeleteInstalledModUseCase(
    private val modCatalogRepository: ModCatalogRepository,
) {
    operator fun invoke(instance: InstanceData, fileName: String) {
        modCatalogRepository.deleteInstalledMod(instance, fileName)
    }
}

class HasCurseForgeKeyUseCase(
    private val modCatalogRepository: ModCatalogRepository,
) {
    operator fun invoke(): Boolean = modCatalogRepository.hasCurseForgeApiKey()
}
