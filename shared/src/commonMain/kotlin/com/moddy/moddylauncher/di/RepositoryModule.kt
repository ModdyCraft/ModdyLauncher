package com.moddy.moddylauncher.di

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.data.download.DownloadRepositoryImpl
import com.moddy.moddylauncher.data.download.DownloadStateTrackerImpl
import com.moddy.moddylauncher.data.local.AccountBackedUserRepository
import com.moddy.moddylauncher.data.local.AccountRepositoryImpl
import com.moddy.moddylauncher.data.local.AdoptiumRepositoryImpl
import com.moddy.moddylauncher.data.local.FileSystemInstanceRepository
import com.moddy.moddylauncher.data.local.InstanceStatsRepositoryImpl
import com.moddy.moddylauncher.data.local.MinecraftLauncherImpl
import com.moddy.moddylauncher.data.local.MinecraftRepositoryImpl
import com.moddy.moddylauncher.data.local.ModLoaderRepositoryImpl
import com.moddy.moddylauncher.data.local.SettingsRepositoryImpl
import com.moddy.moddylauncher.data.local.TranslationRepositoryImpl
import com.moddy.moddylauncher.data.remote.AdoptiumApiImpl
import com.moddy.moddylauncher.data.remote.GitHubUpdaterRepositoryImpl
import com.moddy.moddylauncher.data.remote.MicrosoftAuthRepositoryImpl
import com.moddy.moddylauncher.data.remote.MinecraftApiImpl
import com.moddy.moddylauncher.data.remote.ModCatalogRepositoryImpl
import com.moddy.moddylauncher.domain.repository.AccountRepository
import com.moddy.moddylauncher.domain.repository.AdoptiumApi
import com.moddy.moddylauncher.domain.repository.AdoptiumRepository
import com.moddy.moddylauncher.domain.repository.AppUpdaterRepository
import com.moddy.moddylauncher.domain.repository.DownloadRepository
import com.moddy.moddylauncher.domain.repository.DownloadStateTracker
import com.moddy.moddylauncher.domain.repository.InstanceRepository
import com.moddy.moddylauncher.domain.repository.InstanceStatsRepository
import com.moddy.moddylauncher.domain.repository.MicrosoftAuthRepository
import com.moddy.moddylauncher.domain.repository.MinecraftApi
import com.moddy.moddylauncher.domain.repository.MinecraftLauncher
import com.moddy.moddylauncher.domain.repository.MinecraftRepository
import com.moddy.moddylauncher.domain.repository.ModCatalogRepository
import com.moddy.moddylauncher.domain.repository.ModLoaderRepository
import com.moddy.moddylauncher.domain.repository.SettingsRepository
import com.moddy.moddylauncher.domain.repository.TranslationRepository
import com.moddy.moddylauncher.domain.repository.UserRepository
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val RepositoryModule = module {
    single { com.moddy.moddylauncher.core.cache.StartupPreloadCache() }
    single<SettingsRepository> { SettingsRepositoryImpl(get()) }
    single<TranslationRepository> { TranslationRepositoryImpl(get()) }
    single<InstanceStatsRepository> { InstanceStatsRepositoryImpl(get()) }
    single<InstanceRepository> {
        FileSystemInstanceRepository(
            profilesDir = LauncherPaths.profiles,
            json = get(),
        )
    }
    singleOf(::MicrosoftAuthRepositoryImpl) bind MicrosoftAuthRepository::class
    single<AccountRepository> {
        AccountRepositoryImpl(
            userRepository = null,
            microsoftAuthRepository = get(),
            json = get(),
        )
    }
    single<UserRepository> { AccountBackedUserRepository(get()) }
    singleOf(::DownloadStateTrackerImpl) bind DownloadStateTracker::class
    singleOf(::MinecraftApiImpl) bind MinecraftApi::class
    singleOf(::AdoptiumApiImpl) bind AdoptiumApi::class
    singleOf(::DownloadRepositoryImpl) bind DownloadRepository::class
    singleOf(::AdoptiumRepositoryImpl) bind AdoptiumRepository::class
    singleOf(::ModLoaderRepositoryImpl) bind ModLoaderRepository::class
    singleOf(::ModCatalogRepositoryImpl) bind ModCatalogRepository::class
    single<MinecraftLauncher> { MinecraftLauncherImpl(get(), get(), get()) }
    singleOf(::MinecraftRepositoryImpl) bind MinecraftRepository::class
    singleOf(::GitHubUpdaterRepositoryImpl) bind AppUpdaterRepository::class
    single<com.moddy.moddylauncher.domain.model.AboutRepository> {
        com.moddy.moddylauncher.data.remote.GitHubAboutRepositoryImpl(get())
    }
    single { com.moddy.moddylauncher.core.process.InstanceProcessManager(get(), get(), get()) }
    single { com.moddy.moddylauncher.core.discord.DiscordRpcManager(get(), get(), get()) }
}
