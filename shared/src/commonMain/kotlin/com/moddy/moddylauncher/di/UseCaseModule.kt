package com.moddy.moddylauncher.di

import com.moddy.moddylauncher.domain.usecase.*
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.module

val UseCaseModule = module {
    // User
    factoryOf(::GetUserUseCase)
    factoryOf(::CreateUserUseCase)
    factoryOf(::DeleteUserUseCase)

    // Instances, Worlds, Logs, Screenshots & Modpack I/O
    factoryOf(::GetInstancesUseCase)
    factoryOf(::GetInstanceByIdUseCase)
    factoryOf(::GetRecentWorldsUseCase)
    factoryOf(::GetInstanceWorldsUseCase)
    factoryOf(::DeleteInstanceWorldUseCase)
    factoryOf(::GetInstanceDiskSummaryUseCase)
    factoryOf(::GetInstanceLogsUseCase)
    factoryOf(::GetInstanceScreenshotsUseCase)
    factoryOf(::DeleteInstanceScreenshotUseCase)
    factoryOf(::DuplicateInstanceUseCase)
    factoryOf(::CreateInstanceBackupUseCase)
    factoryOf(::ListInstanceBackupsUseCase)
    factoryOf(::RestoreInstanceBackupUseCase)
    factoryOf(::ExportMrpackUseCase)
    factoryOf(::ImportMrpackUseCase)
    factoryOf(::ExportInstanceArchiveUseCase)
    factoryOf(::ImportInstanceArchiveUseCase)
    factoryOf(::SaveInstanceUseCase)
    factory { DeleteInstanceUseCase(get(), get()) }

    // Minecraft & Modloaders
    factoryOf(::DownloadManifestUseCase)
    factoryOf(::GetMinecraftVersionsUseCase)
    factoryOf(::GetLoaderVersionsUseCase)
    factoryOf(::GetJreListUseCase)
    factoryOf(::PrepareInstanceUseCase)
    factoryOf(::RepairInstanceUseCase)
    factoryOf(::LaunchMinecraftUseCase)
    factoryOf(::InstallLoaderVersionUseCase)

    // Modrinth & CurseForge Additional Content
    factoryOf(::SearchResourcesUseCase)
    factoryOf(::GetModDetailsUseCase)
    factoryOf(::GetResourceCompatibilityUseCase)
    factoryOf(::InstallResourceUseCase)
    factoryOf(::UpdateInstalledResourceUseCase)
    factoryOf(::CheckInstalledResourceUpdatesUseCase)
    factoryOf(::GetInstalledResourcesUseCase)
    factoryOf(::ToggleResourceUseCase)
    factoryOf(::DeleteInstalledResourceUseCase)
    factoryOf(::HasCurseForgeKeyUseCase)

    // Settings, Java, Updates & Maintenance
    factoryOf(::ObserveSettingsUseCase)
    factoryOf(::UpdateSettingsUseCase)
    factoryOf(::GetJavaRequirementsUseCase)
    factoryOf(::InstallJreUseCase)
    factoryOf(::CheckForUpdatesUseCase)
    factoryOf(::InstallAppUpdateUseCase)
    factory {
        FactoryResetLauncherUseCase(
            settingsRepository = get(),
            accountRepository = get(),
            userRepository = get(),
            instanceRepository = get(),
            instanceStatsRepository = get(),
            translationRepository = get(),
            downloadTracker = get(),
            processManager = get(),
        )
    }
}
