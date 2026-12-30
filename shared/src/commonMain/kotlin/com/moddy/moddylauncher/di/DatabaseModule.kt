package com.moddy.moddylauncher.di

import app.cash.sqldelight.db.SqlDriver
import com.moddy.moddylauncher.cache.AppDatabase
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.data.local.FileSystemInstanceRepository
import com.moddy.moddylauncher.data.local.database.DatabaseDriverFactory
import com.moddy.moddylauncher.data.local.database.DatabaseFactory
import com.moddy.moddylauncher.data.local.database.UserRepositoryImpl
import com.moddy.moddylauncher.domain.repository.InstanceRepository
import com.moddy.moddylauncher.domain.repository.SettingsRepository
import com.moddy.moddylauncher.domain.repository.UserRepository
import kotlinx.serialization.json.Json
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val DatabaseModule = module {
    single<DatabaseDriverFactory> { DatabaseFactory() }
    single<SqlDriver> { get<DatabaseDriverFactory>().createDriver() }
    single<AppDatabase> { AppDatabase(get()) }

    singleOf(::UserRepositoryImpl) bind UserRepository::class
    single<InstanceRepository> {
        FileSystemInstanceRepository(
            profilesDir = LauncherPaths.profiles,
            json = get<Json>(),
            legacyDatabase = getOrNull<AppDatabase>(),
            settingsRepository = getOrNull<SettingsRepository>(),
        )
    }
}