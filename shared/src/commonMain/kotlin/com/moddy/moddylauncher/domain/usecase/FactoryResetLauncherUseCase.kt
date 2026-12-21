package com.moddy.moddylauncher.domain.usecase

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.process.InstanceProcessManager
import com.moddy.moddylauncher.domain.model.LauncherSettings
import com.moddy.moddylauncher.domain.repository.AccountRepository
import com.moddy.moddylauncher.domain.repository.DownloadStateTracker
import com.moddy.moddylauncher.domain.repository.InstanceRepository
import com.moddy.moddylauncher.domain.repository.InstanceStatsRepository
import com.moddy.moddylauncher.domain.repository.SettingsRepository
import com.moddy.moddylauncher.domain.repository.TranslationRepository
import com.moddy.moddylauncher.domain.repository.UserRepository
import java.io.File

data class FactoryResetResult(
    val deletedInstances: Boolean,
    val deletedInstanceCount: Int,
)

/**
 * Cleanly resets ModdyLauncher to factory defaults:
 * - Stops any active Minecraft processes and clears download history.
 * - Wipes settings, sessions/tokens, caches, logs, update downloads, and legacy addon folders.
 * - Optionally wipes all saved Minecraft instances, worlds, stats, and custom icons when requested.
 * - Restores clean default settings, English language, and base folder layout.
 */
class FactoryResetLauncherUseCase(
    private val settingsRepository: SettingsRepository,
    private val accountRepository: AccountRepository,
    private val userRepository: UserRepository,
    private val instanceRepository: InstanceRepository,
    private val instanceStatsRepository: InstanceStatsRepository,
    private val translationRepository: TranslationRepository,
    private val downloadTracker: DownloadStateTracker,
    private val processManager: InstanceProcessManager,
    private val launcherRoot: File = LauncherPaths.launcher,
) {
    operator fun invoke(deleteInstancesAndWorlds: Boolean): FactoryResetResult {
        // 1. Halt active game processes and clear download UI
        runCatching { processManager.stopAll() }
        runCatching { downloadTracker.clearCompleted() }
        runCatching { downloadTracker.dismiss() }

        // 2. Clear sessions, OAuth tokens, and offline accounts
        runCatching { accountRepository.clearAllAccounts() }
        runCatching { userRepository.deleteUser() }

        // 3. Optionally wipe saved Minecraft instances, worlds, stats, and custom icons
        var removedInstances = 0
        if (deleteInstancesAndWorlds) {
            val allInstances = runCatching { instanceRepository.getAll() }.getOrDefault(emptyList())
            removedInstances = allInstances.size
            allInstances.forEach { inst ->
                runCatching { instanceRepository.delete(inst.id) }
            }
            runCatching { instanceStatsRepository.clearAll() }
            runCatching { File(launcherRoot, "profiles").deleteRecursively() }
            runCatching { File(launcherRoot, "icons").deleteRecursively() }
        }

        // 4. Wipe launcher logs, update cache, manifest cache, and any legacy addon folder
        listOf(
            File(launcherRoot, "logs"),
            File(launcherRoot, "updates"),
            File(launcherRoot, "addons"),
            File(launcherRoot, "meta/version_manifest_v2.json"),
            File(launcherRoot, "settings.json"),
            File(launcherRoot, "accounts.json"),
        ).forEach { target ->
            runCatching {
                if (target.isDirectory) target.deleteRecursively() else if (target.exists()) target.delete()
            }
        }

        // 5. Restore clean default settings & language
        settingsRepository.updateSettings { LauncherSettings() }
        runCatching { translationRepository.setLanguage("en") }

        // 6. Recreate clean base directories
        runCatching { LauncherPaths.initBaseStructure() }

        return FactoryResetResult(
            deletedInstances = deleteInstancesAndWorlds,
            deletedInstanceCount = removedInstances,
        )
    }
}
