package com.moddy.moddylauncher.di

import com.moddy.moddylauncher.data.download.DownloadRepositoryImpl
import com.moddy.moddylauncher.data.download.DownloadStateTrackerImpl
import com.moddy.moddylauncher.data.local.AdoptiumRepositoryImpl
import com.moddy.moddylauncher.data.local.MinecraftLauncherImpl
import com.moddy.moddylauncher.data.local.MinecraftRepositoryImpl
import com.moddy.moddylauncher.data.local.ModLoaderRepositoryImpl
import com.moddy.moddylauncher.data.local.SettingsRepositoryImpl
import com.moddy.moddylauncher.data.remote.AdoptiumApiImpl
import com.moddy.moddylauncher.data.remote.GitHubUpdaterRepositoryImpl
import com.moddy.moddylauncher.data.remote.MinecraftApiImpl
import com.moddy.moddylauncher.data.remote.ModCatalogRepositoryImpl
import com.moddy.moddylauncher.domain.repository.AdoptiumApi
import com.moddy.moddylauncher.domain.repository.AdoptiumRepository
import com.moddy.moddylauncher.domain.repository.AppUpdaterRepository
import com.moddy.moddylauncher.domain.repository.DownloadRepository
import com.moddy.moddylauncher.domain.repository.DownloadStateTracker
import com.moddy.moddylauncher.domain.repository.MinecraftApi
import com.moddy.moddylauncher.domain.repository.MinecraftLauncher
import com.moddy.moddylauncher.domain.repository.MinecraftRepository
import com.moddy.moddylauncher.domain.repository.ModCatalogRepository
import com.moddy.moddylauncher.domain.repository.ModLoaderRepository
import com.moddy.moddylauncher.domain.repository.SettingsRepository
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val RepositoryModule = module {
    single<SettingsRepository> { SettingsRepositoryImpl(get()) }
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
}
