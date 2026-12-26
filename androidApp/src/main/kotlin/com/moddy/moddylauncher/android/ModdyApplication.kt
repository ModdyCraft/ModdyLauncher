package com.moddy.moddylauncher.android

import android.app.Application
import com.moddy.moddylauncher.android.runtime.AndroidGameLauncher
import com.moddy.moddylauncher.android.runtime.AndroidRuntimeManager
import com.moddy.moddylauncher.android.runtime.AndroidRuntimeRegistry
import com.moddy.moddylauncher.android.runtime.NativeGameBridge
import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.logging.LauncherActivityLogger
import com.moddy.moddylauncher.core.platform.AndroidPlatformHost
import com.moddy.moddylauncher.di.initKoin
import com.moddy.moddylauncher.domain.repository.AdoptiumRepository
import com.moddy.moddylauncher.domain.repository.MinecraftLauncher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.dsl.module
import java.io.File

class ModdyApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        AndroidPlatformHost.init(this)
        LauncherPaths.initBaseStructure()

        // Wire in-process headless JAR runner so Forge & NeoForge installers work on Android 10+
        AndroidPlatformHost.headlessJarRunner = { jre, installerJar, workDir, args, output ->
            withContext(Dispatchers.IO) {
                val jreRoot = inferJreRoot(jre)
                val libJli = AndroidRuntimeRegistry.resolveLibJli(jreRoot)
                    ?: error("Android libjli.so not found in ${jreRoot.absolutePath} for headless modloader installer.")
                if (!NativeGameBridge.isNativeLoaded) {
                    error("libmoddy_bridge.so is not loaded (${NativeGameBridge.loadErrorMessage}); cannot run Forge/NeoForge installer in-process.")
                }

                val libPath = listOf(
                    applicationInfo.nativeLibraryDir,
                    File(jreRoot, "lib").absolutePath,
                    File(jreRoot, "lib/jli").absolutePath,
                    File(jreRoot, "lib/server").absolutePath,
                    File(jreRoot, "lib/aarch64").absolutePath,
                ).distinct().joinToString(":")

                val jvmArgs = buildList {
                    add("-Xmx768M")
                    add("-Djava.awt.headless=true")
                    add("-Djava.io.tmpdir=${cacheDir.absolutePath}")
                    add("-Duser.home=${workDir.absolutePath}")
                    add("-jar")
                    add(installerJar.absolutePath)
                    addAll(args)
                }

                val env = mapOf(
                    "HOME" to workDir.absolutePath,
                    "TMPDIR" to cacheDir.absolutePath,
                    "JAVA_HOME" to jreRoot.absolutePath,
                    "LD_LIBRARY_PATH" to libPath,
                    "MODDY_NATIVE_LIB_DIR" to applicationInfo.nativeLibraryDir,
                )

                val prevListener = NativeGameBridge
                output("[INSTALLER-ANDROID] Running ${installerJar.name} via libjli.so...")
                prevListener.setLogListener { line -> output("[INSTALLER] $line") }
                try {
                    val code = NativeGameBridge.launchJvm(
                        libJliPath = libJli.absolutePath,
                        workDir = workDir.absolutePath,
                        jvmArgs = jvmArgs.toTypedArray(),
                        envVars = env,
                    )
                    if (code != 0) {
                        error("Android modloader installer exited with code $code")
                    }
                } finally {
                    prevListener.setLogListener(null)
                }
            }
        }

        val androidLauncherModule = module {
            single {
                AndroidRuntimeManager(
                    context = applicationContext,
                    downloader = get(),
                    json = get(),
                )
            }
            single<AdoptiumRepository> { get<AndroidRuntimeManager>() }
            single<MinecraftLauncher> {
                AndroidGameLauncher(
                    context = applicationContext,
                    runtimeManager = get(),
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
            "ModdyLauncher v${AppConfig.APP_VERSION} started on Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT}, ABI=${android.os.Build.SUPPORTED_ABIS.firstOrNull().orEmpty()}, bridge=${NativeGameBridge.isNativeLoaded})",
        )
    }

    private fun inferJreRoot(jre: File): File {
        var cur: File? = jre
        while (cur != null) {
            if (cur.name.endsWith("-jre")) return cur
            cur = cur.parentFile
        }
        return jre.parentFile?.parentFile ?: LauncherPaths.javaJRE
    }
}
