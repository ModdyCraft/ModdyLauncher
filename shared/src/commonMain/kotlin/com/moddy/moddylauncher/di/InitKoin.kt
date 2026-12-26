package com.moddy.moddylauncher.di

import com.moddy.moddylauncher.core.discord.DiscordRpcManager
import org.koin.core.context.GlobalContext
import org.koin.core.context.GlobalContext.startKoin
import org.koin.core.module.Module
import org.koin.dsl.KoinAppDeclaration

fun initKoin(
    extraModules: List<Module> = emptyList(),
    config: KoinAppDeclaration? = null,
) {
    if (GlobalContext.getOrNull() != null) return
    startKoin {
        allowOverride(true)
        config?.invoke(this)
        modules(
            buildList {
                add(NetworkModule)
                add(DatabaseModule)
                add(RepositoryModule)
                add(UseCaseModule)
                add(ViewModelModule)
                addAll(extraModules)
            },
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