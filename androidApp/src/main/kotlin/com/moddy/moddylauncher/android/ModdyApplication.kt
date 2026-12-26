package com.moddy.moddylauncher.android

import android.app.Application
import android.os.Build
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
import java.util.jar.JarFile

class ModdyApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        val processName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Application.getProcessName()
        } else {
            packageName
        }
        val isGameProcess = processName.endsWith(":game")

        AndroidPlatformHost.init(this)
        LauncherPaths.initBaseStructure()

        // Wire in-process headless JAR runner via JNI_CreateJavaVM (zero bin/java execve)
        // so Forge & NeoForge installers work cleanly on Android 10+.
        if (!isGameProcess) {
            AndroidPlatformHost.headlessJarRunner = { jre, installerJar, workDir, args, output ->
                withContext(Dispatchers.IO) {
                    val jreRoot = inferJreRoot(jre)
                    val libJvm = AndroidRuntimeRegistry.resolveLibJvm(jreRoot)
                        ?: error("Android libjvm.so not found in ${jreRoot.absolutePath} for headless modloader installer.")
                    if (!NativeGameBridge.ensureLoaded(this@ModdyApplication)) {
                        error("libmoddy_bridge.so is not loaded (${NativeGameBridge.loadErrorMessage}); cannot run Forge/NeoForge installer in-process.")
                    }

                    val mainClass = JarFile(installerJar).use { jar ->
                        jar.manifest?.mainAttributes?.getValue("Main-Class")?.trim()
                    } ?: error("Installer JAR ${installerJar.name} does not declare Main-Class in MANIFEST.MF.")

                    val libPath = listOf(
                        applicationInfo.nativeLibraryDir,
                        File(jreRoot, "lib").absolutePath,
                        File(jreRoot, "lib/jli").absolutePath,
                        File(jreRoot, "lib/server").absolutePath,
                        File(jreRoot, "lib/aarch64").absolutePath,
                        File(jreRoot, "lib/aarch64/server").absolutePath,
                    ).distinct().joinToString(":")

                    val nativeTempDirs = com.moddy.moddylauncher.android.game.AndroidNativeTempDirs.ensureCreated(cacheDir)

                    val jvmOptions = arrayOf(
                        "-Xmx768M",
                        "-XX:+UnlockDiagnosticVMOptions",
                        "-XX:-UseCompressedOops",
                        "-XX:-UseCompressedClassPointers",
                        "-XX:-SegmentedCodeCache",
                        "-XX:ReservedCodeCacheSize=64m",
                        "-XX:TieredStopAtLevel=1",
                        "-XX:UseSVE=0",
                        "-XX:ErrorFile=${workDir.absolutePath}/hs_err_pid%p.log",
                        "-Djava.awt.headless=true",
                        "-Djava.io.tmpdir=${nativeTempDirs.tmpDir.absolutePath}",
                        "-Djna.tmpdir=${nativeTempDirs.jnaTmpDir.absolutePath}",
                        "-Djna.library.path=$libPath",
                        "-Dorg.lwjgl.system.SharedLibraryExtractPath=${nativeTempDirs.lwjglExtractDir.absolutePath}",
                        "-Dio.netty.native.workdir=${nativeTempDirs.nettyWorkDir.absolutePath}",
                        "-Duser.home=${workDir.absolutePath}",
                        "-Djava.library.path=$libPath",
                        "-Djava.class.path=${installerJar.absolutePath}",
                    )

                    val env = mapOf(
                        "HOME" to workDir.absolutePath,
                        "TMPDIR" to nativeTempDirs.tmpDir.absolutePath,
                        "JAVA_HOME" to jreRoot.absolutePath,
                        "LD_LIBRARY_PATH" to libPath,
                        "MODDY_NATIVE_LIB_DIR" to applicationInfo.nativeLibraryDir,
                    )

                    output("[INSTALLER-ANDROID] Running ${installerJar.name} ($mainClass) via JNI_CreateJavaVM...")
                    NativeGameBridge.setLogListener { line -> output("[INSTALLER] $line") }
                    try {
                        val code = NativeGameBridge.launchJvm(
                            libJvmPath = libJvm.absolutePath,
                            workDir = workDir.absolutePath,
                            mainClass = mainClass,
                            jvmOptions = jvmOptions,
                            gameArgs = args.toTypedArray(),
                            envVars = env,
                            terminateOnExitHook = false,
                        )
                        if (code != 0) {
                            error("Android modloader installer exited with code $code")
                        }
                    } finally {
                        NativeGameBridge.setLogListener(null)
                    }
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
            "ModdyLauncher v${AppConfig.APP_VERSION} started on Android ${Build.VERSION.RELEASE} " +
                "(API ${Build.VERSION.SDK_INT}, proc=$processName, ABI=${Build.SUPPORTED_ABIS.firstOrNull().orEmpty()}, bridge=${NativeGameBridge.isNativeLoaded})",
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
