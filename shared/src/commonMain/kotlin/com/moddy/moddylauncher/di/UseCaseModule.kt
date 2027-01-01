package com.moddy.moddylauncher.di

import com.moddy.moddylauncher.domain.usecase.CheckForUpdatesUseCase
import com.moddy.moddylauncher.domain.usecase.CheckInstalledResourceUpdatesUseCase
import com.moddy.moddylauncher.domain.usecase.CreateInstanceBackupUseCase
import com.moddy.moddylauncher.domain.usecase.CreateUserUseCase
import com.moddy.moddylauncher.domain.usecase.DeleteInstalledResourceUseCase
import com.moddy.moddylauncher.domain.usecase.DeleteInstanceScreenshotUseCase
import com.moddy.moddylauncher.domain.usecase.DeleteInstanceUseCase
import com.moddy.moddylauncher.domain.usecase.DeleteInstanceWorldUseCase
import com.moddy.moddylauncher.domain.usecase.DeleteUserUseCase
import com.moddy.moddylauncher.domain.usecase.DownloadManifestUseCase
import com.moddy.moddylauncher.domain.usecase.DuplicateInstanceUseCase
import com.moddy.moddylauncher.domain.usecase.ExportInstanceArchiveUseCase
import com.moddy.moddylauncher.domain.usecase.ExportMrpackUseCase
import com.moddy.moddylauncher.domain.usecase.ImportInstanceArchiveUseCase
import com.moddy.moddylauncher.domain.usecase.ListInstanceBackupsUseCase
import com.moddy.moddylauncher.domain.usecase.RestoreInstanceBackupUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstalledResourcesUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstanceByIdUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstanceDiskSummaryUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstanceLogsUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstanceScreenshotsUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstanceWorldsUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstancesUseCase
import com.moddy.moddylauncher.domain.usecase.GetJavaRequirementsUseCase
import com.moddy.moddylauncher.domain.usecase.GetJreListUseCase
import com.moddy.moddylauncher.domain.usecase.GetLoaderVersionsUseCase
import com.moddy.moddylauncher.domain.usecase.GetMinecraftVersionsUseCase
import com.moddy.moddylauncher.domain.usecase.GetModDetailsUseCase
import com.moddy.moddylauncher.domain.usecase.GetRecentWorldsUseCase
import com.moddy.moddylauncher.domain.usecase.GetResourceCompatibilityUseCase
import com.moddy.moddylauncher.domain.usecase.GetUserUseCase
import com.moddy.moddylauncher.domain.usecase.HasCurseForgeKeyUseCase
import com.moddy.moddylauncher.domain.usecase.ImportMrpackUseCase
import com.moddy.moddylauncher.domain.usecase.InstallAppUpdateUseCase
import com.moddy.moddylauncher.domain.usecase.InstallJreUseCase
import com.moddy.moddylauncher.domain.usecase.InstallLoaderVersionUseCase
import com.moddy.moddylauncher.domain.usecase.InstallResourceUseCase
import com.moddy.moddylauncher.domain.usecase.LaunchMinecraftUseCase
import com.moddy.moddylauncher.domain.usecase.ObserveSettingsUseCase
import com.moddy.moddylauncher.domain.usecase.PrepareInstanceUseCase
import com.moddy.moddylauncher.domain.usecase.RepairInstanceUseCase
import com.moddy.moddylauncher.domain.usecase.SaveInstanceUseCase
import com.moddy.moddylauncher.domain.usecase.SearchResourcesUseCase
import com.moddy.moddylauncher.domain.usecase.ToggleResourceUseCase
import com.moddy.moddylauncher.domain.usecase.UpdateInstalledResourceUseCase
import com.moddy.moddylauncher.domain.usecase.UpdateSettingsUseCase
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
        com.moddy.moddylauncher.domain.usecase.FactoryResetLauncherUseCase(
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
