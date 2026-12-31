package com.moddy.moddylauncher.di

import com.moddy.moddylauncher.core.platform.createPlatformHttpClient
import kotlinx.serialization.json.Json
import org.koin.dsl.module

val NetworkModule = module {
    single {
        Json {
            ignoreUnknownKeys = true
            isLenient = true
            prettyPrint = false
        }
    }

    single {
        createPlatformHttpClient(get())
    }
}
