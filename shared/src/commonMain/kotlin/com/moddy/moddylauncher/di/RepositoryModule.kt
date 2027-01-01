package com.moddy.moddylauncher.di

import com.moddy.moddylauncher.core.cache.StartupPreloadCache
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.discord.DiscordRpcManager
import com.moddy.moddylauncher.core.process.InstanceProcessManager
import com.moddy.moddylauncher.data.download.DownloadRepositoryImpl
import com.moddy.moddylauncher.data.download.DownloadStateTrackerImpl
import com.moddy.moddylauncher.data.local.*
import com.moddy.moddylauncher.data.remote.*
import com.moddy.moddylauncher.domain.model.AboutRepository
import com.moddy.moddylauncher.domain.repository.*
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val RepositoryModule = module {
    singleOf(::StartupPreloadCache)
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
    singleOf(::AccountBackedUserRepository) bind UserRepository::class
    singleOf(::DownloadStateTrackerImpl) bind DownloadStateTracker::class
    singleOf(::MinecraftApiImpl) bind MinecraftApi::class
    singleOf(::AdoptiumApiImpl) bind AdoptiumApi::class
    singleOf(::DownloadRepositoryImpl) bind DownloadRepository::class
    singleOf(::AdoptiumRepositoryImpl) bind AdoptiumRepository::class
    singleOf(::ModLoaderRepositoryImpl) bind ModLoaderRepository::class
    singleOf(::ModCatalogRepositoryImpl) bind ModCatalogRepository::class
    singleOf(::MinecraftLauncherImpl) bind MinecraftLauncher::class
    singleOf(::MinecraftRepositoryImpl) bind MinecraftRepository::class
    singleOf(::GitHubUpdaterRepositoryImpl) bind AppUpdaterRepository::class
    singleOf(::GitHubAboutRepositoryImpl) bind AboutRepository::class
    singleOf(::InstanceProcessManager)
    single { DiscordRpcManager(get(), get(), get()) }
}
