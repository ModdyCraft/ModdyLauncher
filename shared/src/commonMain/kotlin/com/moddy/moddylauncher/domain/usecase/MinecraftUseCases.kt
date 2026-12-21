package com.moddy.moddylauncher.domain.usecase

import com.moddy.moddylauncher.domain.manifest.Version
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.VersionType
import com.moddy.moddylauncher.domain.repository.AdoptiumApi
import com.moddy.moddylauncher.domain.repository.MinecraftApi
import com.moddy.moddylauncher.domain.repository.MinecraftRepository

class DownloadManifestUseCase(
    private val minecraftApi: MinecraftApi,
) {
    suspend operator fun invoke() {
        minecraftApi.getManifest()
    }
}

class GetMinecraftVersionsUseCase(
    private val minecraftApi: MinecraftApi,
) {
    suspend operator fun invoke(vararg filter: VersionType): List<Version> {
        return minecraftApi.getVersions(*filter)
    }
}

class GetJreListUseCase(
    private val adoptiumApi: AdoptiumApi,
) {
    suspend operator fun invoke(): List<Int> {
        return adoptiumApi.getAdoptiumReleases()?.available_releases.orEmpty()
    }
}

class LaunchMinecraftUseCase(
    private val minecraftRepository: MinecraftRepository,
) {
    suspend operator fun invoke(
        instance: InstanceData,
        sandboxOverride: Boolean? = null,
        output: (String) -> Unit,
    ): Process {
        return minecraftRepository.playVersion(
            instance = instance,
            output = output,
            sandboxOverride = sandboxOverride,
        )
    }
}

class RepairInstanceUseCase(
    private val minecraftRepository: MinecraftRepository,
) {
    suspend operator fun invoke(
        instance: InstanceData,
        output: (String) -> Unit = {},
    ): com.moddy.moddylauncher.domain.model.InstanceRepairReport {
        return minecraftRepository.repairInstance(instance, output = output)
    }
}
