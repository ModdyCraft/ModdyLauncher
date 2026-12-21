package com.moddy.moddylauncher.di

import com.moddy.moddylauncher.presentation.auth.AuthViewModel
import com.moddy.moddylauncher.presentation.home.HomeViewModel
import com.moddy.moddylauncher.presentation.instance.InstanceDetailViewModel
import com.moddy.moddylauncher.presentation.instance.InstanceEditorViewModel
import com.moddy.moddylauncher.presentation.mods.ModDetailViewModel
import com.moddy.moddylauncher.presentation.mods.ModsViewModel
import com.moddy.moddylauncher.presentation.settings.SettingsViewModel
import com.moddy.moddylauncher.presentation.splash.SplashViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val ViewModelModule = module {
    viewModelOf(::SplashViewModel)
    viewModelOf(::AuthViewModel)
    viewModelOf(::HomeViewModel)
    viewModelOf(::InstanceEditorViewModel)
    viewModel {
        InstanceDetailViewModel(
            getInstanceById = get(),
            getVersions = get(),
            getLoaderVersions = get(),
            getJreList = get(),
            saveInstance = get(),
            deleteInstance = get(),
            duplicateInstance = get(),
            exportMrpack = get(),
            exportInstanceArchive = get(),
            repairInstanceUseCase = get(),
            installLoaderVersionUseCase = get(),
            checkInstalledResourceUpdatesUseCase = get(),
            processManager = get(),
            observeSettings = get(),
            instanceStatsRepository = get(),
            getInstalledResources = get(),
            toggleResource = get(),
            deleteInstalledResource = get(),
            updateInstalledResource = get(),
            getInstanceWorlds = get(),
            deleteInstanceWorld = get(),
            getInstanceLogs = get(),
            getInstanceScreenshots = get(),
            deleteInstanceScreenshot = get(),
        )
    }
    viewModelOf(::ModsViewModel)
    viewModelOf(::ModDetailViewModel)
    viewModelOf(::SettingsViewModel)
}
