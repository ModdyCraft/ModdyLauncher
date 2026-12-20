package com.moddy.moddylauncher.domain.usecase

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.repository.InstanceRepository
import com.moddy.moddylauncher.domain.repository.InstanceStatsRepository
import java.io.File

class GetInstancesUseCase(
    private val instanceRepository: InstanceRepository,
) {
    operator fun invoke(): List<InstanceData> = instanceRepository.getAll()
}

class GetInstanceByIdUseCase(
    private val instanceRepository: InstanceRepository,
) {
    operator fun invoke(id: Int): InstanceData? = instanceRepository.getById(id)
}

class SaveInstanceUseCase(
    private val instanceRepository: InstanceRepository,
) {
    operator fun invoke(instance: InstanceData): InstanceData {
        return if (instance.id == 0) {
            instanceRepository.insert(instance)
            instanceRepository.getAll().maxByOrNull { it.id } ?: instance
        } else {
            instanceRepository.update(instance)
            instance
        }
    }
}

class DeleteInstanceUseCase(
    private val instanceRepository: InstanceRepository,
    private val instanceStatsRepository: InstanceStatsRepository? = null,
    private val profilesRoot: File = LauncherPaths.profiles,
) {
    operator fun invoke(id: Int) {
        val target = instanceRepository.getById(id)
        instanceRepository.delete(id)
        instanceStatsRepository?.deleteStats(id)

        if (target == null) return

        val remainingCanonicalDirs = instanceRepository.getAll()
            .flatMap { other -> resolveDirectories(other) }
            .mapNotNull { it.safeCanonicalPath() }
            .toSet()

        val candidates = resolveDirectories(target)
            .distinctBy { it.safeCanonicalPath() }

        val rootCanonical = profilesRoot.safeCanonicalPath() ?: return
        val rootPrefix = if (rootCanonical.endsWith(File.separator)) rootCanonical else "$rootCanonical${File.separator}"

        candidates.forEach { dir ->
            val canonical = dir.safeCanonicalPath() ?: return@forEach
            val isInsideProfiles = canonical.startsWith(rootPrefix) && canonical != rootCanonical
            val isSharedByOther = canonical in remainingCanonicalDirs
            if (isInsideProfiles && !isSharedByOther && dir.exists()) {
                runCatching { dir.deleteRecursively() }
            }
        }
    }

    private fun resolveDirectories(instance: InstanceData): List<File> = buildList {
        if (instance.id > 0) {
            add(File(profilesRoot, instance.id.toString()))
        }
        if (instance.directory.isNotBlank()) {
            val raw = File(instance.directory)
            add(if (raw.isAbsolute) raw else File(profilesRoot, instance.directory))
        }
        if (instance.instanceName.isNotBlank()) {
            add(File(profilesRoot, instance.instanceName))
        }
    }

    private fun File.safeCanonicalPath(): String? = runCatching { canonicalFile.path }.getOrNull()
}
