package com.moddy.moddylauncher.di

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