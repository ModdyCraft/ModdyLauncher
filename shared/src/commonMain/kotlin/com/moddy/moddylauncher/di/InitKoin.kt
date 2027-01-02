package com.moddy.moddylauncher.di

import com.moddy.moddylauncher.core.discord.DiscordRpcManager
import com.moddy.moddylauncher.domain.repository.SettingsRepository
import org.koin.core.context.GlobalContext
import org.koin.core.context.GlobalContext.startKoin
import org.koin.dsl.KoinAppDeclaration

fun initKoin(config: KoinAppDeclaration? = null) {
    startKoin {
        config?.invoke(this)
        modules(
            NetworkModule,
            RepositoryModule,
            UseCaseModule,
            ViewModelModule,
        )
    }
}

fun startDiscordRpc() {
    runCatching {
        GlobalContext.getOrNull()?.get<DiscordRpcManager>()?.start()
    }
}

fun shutdownDiscordRpc() {
    runCatching {
        GlobalContext.getOrNull()?.get<DiscordRpcManager>()?.shutdown()
    }
}

/**
 * Clears in-memory session caches (`StartupPreloadCache`, `BitmapLruCache`) and disposable
 * temporary files under `.ModdyLauncher/cache/` on normal launcher shutdown without touching
 * user instances, accounts, settings, skins, or game files.
 */
fun clearSessionCache() {
    runCatching {
        GlobalContext.getOrNull()?.get<com.moddy.moddylauncher.core.cache.StartupPreloadCache>()?.clearAll()
    }
    runCatching {
        com.moddy.moddylauncher.presentation.components.BitmapLruCache.clear()
    }
    runCatching {
        com.moddy.moddylauncher.core.cache.StartupPreloadCache.clearSessionDiskCache()
    }
}

fun getLauncherSettingsRepository(): SettingsRepository? =
    runCatching { GlobalContext.getOrNull()?.get<SettingsRepository>() }.getOrNull()