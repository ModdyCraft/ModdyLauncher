package com.moddy.moddylauncher.domain.usecase

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.domain.model.DownloadTaskKind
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
import kotlinx.coroutines.CancellationException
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
            minecraftRange = "Minecraft 1.20.5 – 1.21.x",
            installed = LauncherPaths.isManagedJreInstalled(21),
        ),
        JavaRequirementInfo(
            majorVersion = 25,
            label = "Java 25 (LTS)",
            minecraftRange = "Minecraft 26.1+ & latest Snapshots",
            installed = LauncherPaths.isManagedJreInstalled(25),
        ),
    )
}

class InstallJreUseCase(
    private val adoptiumRepository: AdoptiumRepository,
    private val downloadTracker: DownloadStateTracker,
) {
    suspend operator fun invoke(majorVersion: Int) {
        val taskId = downloadTracker.enqueueTask(
            title = "Java $majorVersion Runtime (Adoptium)",
            kind = DownloadTaskKind.JAVA_RUNTIME,
            stage = "Downloading Java $majorVersion...",
        )
        try {
            var lastProgress = 0.08f
            adoptiumRepository.downloadAdoptium(majorVersion.toString()) { line ->
                val clean = line.removePrefix("[JRE] ").removePrefix("[DOWNLOAD] ")
                val pctMatch = Regex("""(\d{1,3})%""").find(clean)?.groupValues?.getOrNull(1)?.toIntOrNull()
                if (pctMatch != null) {
                    lastProgress = (pctMatch / 100f).coerceIn(0.05f, 0.92f)
                } else if (clean.contains("extract", ignoreCase = true) || clean.contains("descompr", ignoreCase = true)) {
                    lastProgress = 0.94f
                }
                downloadTracker.updateTaskProgress(
                    taskId = taskId,
                    stage = "Installing Java $majorVersion...",
                    detail = clean,
                    progress = lastProgress,
                )
            }
            downloadTracker.completeTask(taskId, "Java $majorVersion ready to use.")
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            downloadTracker.failTask(taskId, "Failed to install Java $majorVersion: ${e.message ?: "unknown error"}")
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
    private val downloadTracker: DownloadStateTracker,
) {
    suspend operator fun invoke(
        info: UpdateInfo,
        onProgress: (progress: Float, detail: String) -> Unit,
    ): File {
        val taskId = downloadTracker.enqueueTask(
            title = "ModdyLauncher v${info.latestVersion}",
            kind = DownloadTaskKind.APP_UPDATE,
            stage = "Downloading launcher update...",
        )
        return try {
            val file = updaterRepository.downloadAndLaunchUpdate(info) { progress, detail ->
                downloadTracker.updateTaskProgress(
                    taskId = taskId,
                    stage = "Downloading launcher update...",
                    detail = detail,
                    progress = progress,
                )
                onProgress(progress, detail)
            }
            downloadTracker.completeTask(taskId, "Installer launched: ${file.name}")
            file
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            downloadTracker.failTask(taskId, e.message ?: "Update download failed")
            throw e
        }
    }
}
