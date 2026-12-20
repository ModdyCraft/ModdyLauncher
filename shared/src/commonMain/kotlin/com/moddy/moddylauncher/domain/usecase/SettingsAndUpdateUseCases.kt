package com.moddy.moddylauncher.domain.usecase

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.JavaRequirementInfo
import com.moddy.moddylauncher.domain.model.LauncherSettings
import com.moddy.moddylauncher.domain.model.UpdateCheckResult
import com.moddy.moddylauncher.domain.model.UpdateInfo
import com.moddy.moddylauncher.domain.repository.AdoptiumRepository
import com.moddy.moddylauncher.domain.repository.AppUpdaterRepository
import com.moddy.moddylauncher.domain.repository.DownloadStateTracker
import com.moddy.moddylauncher.domain.repository.MinecraftRepository
import com.moddy.moddylauncher.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.StateFlow
import java.io.File

class ObserveSettingsUseCase(
    private val settingsRepository: SettingsRepository,
) {
    operator fun invoke(): StateFlow<LauncherSettings> = settingsRepository.settings
}

class UpdateSettingsUseCase(
    private val settingsRepository: SettingsRepository,
) {
    operator fun invoke(transform: (LauncherSettings) -> LauncherSettings): LauncherSettings =
        settingsRepository.updateSettings(transform)
}

class GetJavaRequirementsUseCase {
    operator fun invoke(): List<JavaRequirementInfo> = listOf(
        JavaRequirementInfo(
            majorVersion = 8,
            label = "Java 8 (LTS)",
            minecraftRange = "Minecraft Alpha / Beta / 1.0 – 1.16.5",
            installed = LauncherPaths.isManagedJreInstalled(8),
        ),
        JavaRequirementInfo(
            majorVersion = 17,
            label = "Java 17 (LTS)",
            minecraftRange = "Minecraft 1.17 – 1.20.4",
            installed = LauncherPaths.isManagedJreInstalled(17),
        ),
        JavaRequirementInfo(
            majorVersion = 21,
            label = "Java 21 (LTS)",
            minecraftRange = "Minecraft 1.20.5+ y Snapshots recientes",
            installed = LauncherPaths.isManagedJreInstalled(21),
        ),
    )
}

class InstallJreUseCase(
    private val adoptiumRepository: AdoptiumRepository,
    private val downloadTracker: DownloadStateTracker,
) {
    suspend operator fun invoke(majorVersion: Int) {
        downloadTracker.start(
            instanceId = null,
            title = "Java $majorVersion Runtime",
            stage = "Descargando Java $majorVersion (Adoptium)...",
        )
        try {
            adoptiumRepository.downloadAdoptium(majorVersion.toString()) { line ->
                downloadTracker.updateProgress(
                    stage = "Instalando Java $majorVersion...",
                    detail = line.removePrefix("[JRE] ").removePrefix("[DOWNLOAD] "),
                    progress = 0.6f,
                )
            }
            downloadTracker.complete("Java $majorVersion listo para usar.")
        } catch (e: Exception) {
            downloadTracker.fail("Error descargando Java $majorVersion: ${e.message ?: "desconocido"}")
            throw e
        }
    }
}

class PrepareInstanceUseCase(
    private val minecraftRepository: MinecraftRepository,
) {
    fun isReady(instance: InstanceData): Boolean = minecraftRepository.isInstanceReady(instance)

    suspend operator fun invoke(instance: InstanceData, output: (String) -> Unit = {}) {
        minecraftRepository.prepareInstance(instance, output)
    }
}

class CheckForUpdatesUseCase(
    private val updaterRepository: AppUpdaterRepository,
) {
    suspend operator fun invoke(): UpdateCheckResult = updaterRepository.checkForUpdates()
}

class InstallAppUpdateUseCase(
    private val updaterRepository: AppUpdaterRepository,
) {
    suspend operator fun invoke(
        info: UpdateInfo,
        onProgress: (progress: Float, detail: String) -> Unit,
    ): File = updaterRepository.downloadAndLaunchUpdate(info, onProgress)
}
