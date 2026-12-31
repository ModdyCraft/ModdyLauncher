package com.moddy.moddylauncher.android.runtime

import com.moddy.moddylauncher.core.platform.AndroidContextHolder
import java.io.File

/**
 * Prepares Android-compatible JVM options for running desktop Minecraft inside an embedded
 * ARM64 OpenJDK via `JNI_CreateJavaVM`, including OSHI hardware-probe workarounds and LWJGL3
 * native library redirects to ModdyLauncher's C++ GLFW/GL4ES/OpenAL bridges.
 */
object AndroidJvmPatcher {

    /**
     * Creates a minimal mock `/proc`-like directory inside `filesDir/oshi_mock` so OSHI calls
     * (used by Minecraft 1.18+ crash reports and hardware telemetry) do not crash on Android
     * SELinux restrictions when reading `/proc/stat`, `/proc/meminfo`, or `/proc/cpuinfo`.
     */
    fun ensureOshiMockProcDir(): File {
        val ctx = AndroidContextHolder.requireContext()
        val mockDir = File(ctx.filesDir, "oshi_mock").apply { mkdirs() }

        val cpuInfo = File(mockDir, "cpuinfo")
        if (!cpuInfo.exists()) {
            val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
            val content = buildString {
                for (i in 0 until cores) {
                    appendLine("processor\t: $i")
                    appendLine("BogoMIPS\t: 38.40")
                    appendLine("Features\t: fp asimd evtstrm aes pmull sha1 sha2 crc32")
                    appendLine("CPU implementer\t: 0x41")
                    appendLine("CPU architecture: 8")
                    appendLine("Hardware\t: Android ARM64")
                    appendLine()
                }
            }
            cpuInfo.writeText(content)
        }

        val statFile = File(mockDir, "stat")
        if (!statFile.exists()) {
            statFile.writeText(
                """
                cpu  1000 0 1000 10000 0 0 0 0 0 0
                btime ${System.currentTimeMillis() / 1000L}
                processes 100
                procs_running 2
                procs_blocked 0
                """.trimIndent() + "\n",
            )
        }

        val uptimeFile = File(mockDir, "uptime")
        if (!uptimeFile.exists()) {
            uptimeFile.writeText("3600.00 3600.00\n")
        }

        return mockDir
    }

    /**
     * Sanitizes desktop JVM args and appends Android-required flags:
     * - Strips desktop-only macOS/X11 flags (`-XstartOnFirstThread`, etc.)
     * - Points `java.library.path` and `org.lwjgl.librarypath` to `nativeLibraryDir` + `filesDir/natives`
     * - Redirects LWJGL GLFW, OpenGL, and OpenAL to ModdyLauncher's Android native bridges
     * - Configures OSHI mock proc path and safe system properties
     */
    fun buildAndroidJvmArgs(
        baseJvmArgs: List<String>,
        classpath: String,
        profileDir: File,
        jreRootDir: File,
        rendererBackend: AndroidRendererBackend,
    ): List<String> {
        val ctx = AndroidContextHolder.requireContext()
        val appNativeLibDir = ctx.applicationInfo.nativeLibraryDir
        val privateNativesDir = AndroidRuntimeManager.nativesRootDir()
        val tmpDir = File(ctx.cacheDir, "mc_tmp").apply { mkdirs() }
        val mockProcDir = ensureOshiMockProcDir()

        val jreLibDirs = listOf(
            File(jreRootDir, "lib"),
            File(jreRootDir, "lib/server"),
            File(jreRootDir, "lib/aarch64"),
            File(jreRootDir, "lib/aarch64/server"),
        ).filter { it.exists() }.map { it.absolutePath }

        val combinedLibPath = (listOf(
            appNativeLibDir,
            privateNativesDir.absolutePath,
            File(privateNativesDir, "renderers").absolutePath,
            File(privateNativesDir, "audio").absolutePath,
        ) + jreLibDirs).distinct().joinToString(File.pathSeparator)

        val filtered = baseJvmArgs.filterNot { arg ->
            arg == "-XstartOnFirstThread" ||
                arg.startsWith("-Djava.library.path=") ||
                arg.startsWith("-Dorg.lwjgl.librarypath=") ||
                arg.startsWith("-Djava.class.path=") ||
                arg.startsWith("-XX:HeapDumpPath=")
        }

        val rendererLibName = if (AndroidRuntimeManager.resolveRendererLibrary(rendererBackend).exists()) {
            AndroidRuntimeManager.resolveRendererLibrary(rendererBackend).absolutePath
        } else {
            "libmoddy_gl_bridge.so"
        }

        val openAlLibName = if (AndroidRuntimeManager.resolveOpenAlLibrary().exists()) {
            AndroidRuntimeManager.resolveOpenAlLibrary().absolutePath
        } else {
            "libmoddy_openal_bridge.so"
        }

        return buildList {
            addAll(filtered)
            add("-Djava.class.path=$classpath")
            add("-Djava.home=${jreRootDir.absolutePath}")
            add("-Djava.io.tmpdir=${tmpDir.absolutePath}")
            add("-Duser.home=${profileDir.absolutePath}")
            add("-Duser.dir=${profileDir.absolutePath}")
            add("-Djava.library.path=$combinedLibPath")
            add("-Dorg.lwjgl.librarypath=$combinedLibPath")
            add("-Dorg.lwjgl.glfw.libname=libmoddy_glfw.so")
            add("-Dorg.lwjgl.opengl.libname=$rendererLibName")
            add("-Dorg.lwjgl.openal.libname=$openAlLibName")
            add("-Dorg.lwjgl.system.allocator=system")
            add("-Dorg.lwjgl.util.NoChecks=true")
            add("-Djava.awt.headless=true")
            add("-Dos.name=Linux")
            add("-Dos.arch=aarch64")
            // OSHI Android compatibility (prevents SELinux /proc & /sys crashes in MC 1.18+)
            add("-Doshi.os.linux.procPath=${mockProcDir.absolutePath}")
            add("-Doshi.util.memoizer.expiration=3600")
            add("-Doshi.pseudo.filesystem.types=tmpfs,proc,sysfs")
            add("-Dmoddy.android.renderer=${rendererBackend.id}")
            add("-Dmoddy.android.bridge=true")
        }
    }
}
