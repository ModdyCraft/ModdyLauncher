package com.moddy.moddylauncher.android

import android.app.Application
import android.os.Build
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.platform.AndroidContextHolder
import com.moddy.moddylauncher.di.initKoin

class ModdyApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        AndroidContextHolder.init(this)

        val processName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            getProcessName()
        } else {
            packageName
        }

        // Skip launcher UI DI in the isolated :game process to keep RAM footprint minimal for Minecraft.
        if (processName.endsWith(":game")) return

        LauncherPaths.initBaseStructure()
        initKoin()
    }
}
