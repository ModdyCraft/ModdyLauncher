package com.moddy.moddylauncher.di

import com.moddy.moddylauncher.domain.usecase.CheckForUpdatesUseCase
import com.moddy.moddylauncher.domain.usecase.CreateUserUseCase
import com.moddy.moddylauncher.domain.usecase.DeleteInstalledModUseCase
import com.moddy.moddylauncher.domain.usecase.DeleteInstanceUseCase
import com.moddy.moddylauncher.domain.usecase.DeleteUserUseCase
import com.moddy.moddylauncher.domain.usecase.DownloadManifestUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstalledModsUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstanceByIdUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstancesUseCase
import com.moddy.moddylauncher.domain.usecase.GetJavaRequirementsUseCase
import com.moddy.moddylauncher.domain.usecase.GetJreListUseCase
import com.moddy.moddylauncher.domain.usecase.GetLoaderVersionsUseCase
import com.moddy.moddylauncher.domain.usecase.GetMinecraftVersionsUseCase
import com.moddy.moddylauncher.domain.usecase.GetModDetailsUseCase
import com.moddy.moddylauncher.domain.usecase.GetUserUseCase
import com.moddy.moddylauncher.domain.usecase.HasCurseForgeKeyUseCase
import com.moddy.moddylauncher.domain.usecase.InstallAppUpdateUseCase
import com.moddy.moddylauncher.domain.usecase.InstallJreUseCase
import com.moddy.moddylauncher.domain.usecase.InstallModUseCase
import com.moddy.moddylauncher.domain.usecase.LaunchMinecraftUseCase
import com.moddy.moddylauncher.domain.usecase.ObserveSettingsUseCase
import com.moddy.moddylauncher.domain.usecase.PrepareInstanceUseCase
import com.moddy.moddylauncher.domain.usecase.SaveInstanceUseCase
import com.moddy.moddylauncher.domain.usecase.SearchModsUseCase
import com.moddy.moddylauncher.domain.usecase.ToggleModUseCase
import com.moddy.moddylauncher.domain.usecase.UpdateSettingsUseCase
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.module

val UseCaseModule = module {
    // User
    factoryOf(::GetUserUseCase)
    factoryOf(::CreateUserUseCase)
    factoryOf(::DeleteUserUseCase)

    // Instances
    factoryOf(::GetInstancesUseCase)
    factoryOf(::GetInstanceByIdUseCase)
    factoryOf(::SaveInstanceUseCase)
    factoryOf(::DeleteInstanceUseCase)

    // Minecraft & Modloaders
    factoryOf(::DownloadManifestUseCase)
    factoryOf(::GetMinecraftVersionsUseCase)
    factoryOf(::GetLoaderVersionsUseCase)
    factoryOf(::GetJreListUseCase)
    factoryOf(::PrepareInstanceUseCase)
    factoryOf(::LaunchMinecraftUseCase)

    // Modrinth & CurseForge Mods
    factoryOf(::SearchModsUseCase)
    factoryOf(::GetModDetailsUseCase)
    factoryOf(::InstallModUseCase)
    factoryOf(::GetInstalledModsUseCase)
    factoryOf(::ToggleModUseCase)
    factoryOf(::DeleteInstalledModUseCase)
    factoryOf(::HasCurseForgeKeyUseCase)

    // Settings, Java & Updates
    factoryOf(::ObserveSettingsUseCase)
    factoryOf(::UpdateSettingsUseCase)
    factoryOf(::GetJavaRequirementsUseCase)
    factoryOf(::InstallJreUseCase)
    factoryOf(::CheckForUpdatesUseCase)
    factoryOf(::InstallAppUpdateUseCase)
}
