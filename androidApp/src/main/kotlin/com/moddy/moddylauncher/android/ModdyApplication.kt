package com.moddy.moddylauncher.android

import android.app.Application
import com.moddy.moddylauncher.android.runtime.AndroidGameLauncher
import com.moddy.moddylauncher.android.runtime.AndroidRuntimeManager
import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.logging.LauncherActivityLogger
import com.moddy.moddylauncher.core.platform.AndroidPlatformHost
import com.moddy.moddylauncher.di.initKoin
import com.moddy.moddylauncher.domain.repository.AdoptiumRepository
import com.moddy.moddylauncher.domain.repository.MinecraftLauncher
import org.koin.dsl.module

class ModdyApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        AndroidPlatformHost.init(this)
        LauncherPaths.initBaseStructure()

        val androidLauncherModule = module {
            single<AdoptiumRepository> {
                AndroidRuntimeManager(
                    context = applicationContext,
                    downloader = get(),
                    json = get(),
                )
            }
            single<MinecraftLauncher> {
                AndroidGameLauncher(
                    context = applicationContext,
                    userRepository = get(),
                    accountRepository = get(),
                    settingsRepository = get(),
                    json = get(),
                )
            }
        }

        initKoin(extraModules = listOf(androidLauncherModule))

        LauncherActivityLogger.info(
            "STARTUP",
            "ModdyLauncher v${AppConfig.APP_VERSION} started on Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT}, ABI=${android.os.Build.SUPPORTED_ABIS.firstOrNull().orEmpty()})",
        )
    }
}
