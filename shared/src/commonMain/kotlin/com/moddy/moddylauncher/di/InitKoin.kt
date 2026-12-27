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
            DatabaseModule,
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

fun getLauncherSettingsRepository(): SettingsRepository? =
    runCatching { GlobalContext.getOrNull()?.get<SettingsRepository>() }.getOrNull()