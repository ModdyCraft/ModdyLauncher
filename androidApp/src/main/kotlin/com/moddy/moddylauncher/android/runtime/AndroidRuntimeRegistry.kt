package com.moddy.moddylauncher.android.runtime

import android.content.Context
import com.moddy.moddylauncher.android.controls.AndroidRendererProfile
import com.moddy.moddylauncher.core.config.LauncherPaths
import kotlinx.serialization.Serializable
import java.io.File

/**
 * Metadata describing an Android arm64-v8a bionic-compiled OpenJDK/JRE runtime artifact.
 *
 * Desktop Adoptium builds target glibc/musl Linux and cannot be dynamically linked against
 * Android's bionic libc. This registry maps Java major versions (8, 17, 21) to open-source
 * Android-built OpenJDK tarballs (PojavLauncher / AngelAura compatible) and supports user
 * overrides via `<filesDir>/.ModdyLauncher/jre/runtime_sources.json` or local tarball import.
 */
@Serializable
data class AndroidJreArtifactSpec(
    val majorVersion: Int,
    val abi: String = "arm64-v8a",
    val downloadUrl: String,
    val archiveFileName: String,
    val sha256: String = "",
    val notes: String = "",
)

data class AndroidRuntimeDiagnostics(
    val deviceAbi: String,
    val isArm64: Boolean,
    val isNativeBridgeLoaded: Boolean,
    val nativeBridgeLoadError: String?,
    val jreMajorVersion: Int,
    val jreRootDir: File,
    val libJliFile: File?,
    val rendererProfile: AndroidRendererProfile,
    val rendererLibFile: File?,
    val lwjglNativeDir: File,
    val hasLwjglNatives: Boolean,
    val missingArtifacts: List<String>,
) {
    val isReadyForFullJvmExecution: Boolean
        get() = isArm64 && isNativeBridgeLoaded && libJliFile != null && rendererLibFile != null && hasLwjglNatives
}

object AndroidRuntimeRegistry {

    /**
     * Default open-source Android arm64-v8a JRE download endpoints (PojavLauncher Team
     * android-openjdk-build-multiarch releases). Users can override these URLs or import
     * local tarballs into `filesDir/.ModdyLauncher/jre/<major>-jre`.
     */
    val defaultJreSpecs: Map<Int, AndroidJreArtifactSpec> = mapOf(
        8 to AndroidJreArtifactSpec(
            majorVersion = 8,
            downloadUrl = "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/jre8-pojav/jre8-arm64-20240615-release.tar.xz",
            archiveFileName = "jre8-arm64.tar.xz",
            notes = "Android bionic OpenJDK 8 (arm64-v8a) for Minecraft <= 1.16.5",
        ),
        17 to AndroidJreArtifactSpec(
            majorVersion = 17,
            downloadUrl = "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/jre17-pojav/jre17-arm64-20240615-release.tar.xz",
            archiveFileName = "jre17-arm64.tar.xz",
            notes = "Android bionic OpenJDK 17 (arm64-v8a) for Minecraft 1.17 - 1.20.4",
        ),
        21 to AndroidJreArtifactSpec(
            majorVersion = 21,
            downloadUrl = "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/jre21-pojav/jre21-arm64-20240615-release.tar.xz",
            archiveFileName = "jre21-arm64.tar.xz",
            notes = "Android bionic OpenJDK 21 (arm64-v8a) for Minecraft 1.20.5+",
        ),
    )

    fun jreDirFor(majorVersion: Int): File =
        File(LauncherPaths.javaJRE, "$majorVersion-jre")

    fun androidRuntimeLibsDir(): File =
        File(LauncherPaths.launcher, "android_runtime_libs/arm64-v8a")

    fun resolveLibJli(jreRoot: File): File? {
        val candidates = listOf(
            File(jreRoot, "lib/jli/libjli.so"),
            File(jreRoot, "lib/aarch64/jli/libjli.so"),
            File(jreRoot, "lib/libjli.so"),
        )
        return candidates.firstOrNull { it.exists() && it.isFile }
    }

    fun resolveRendererLib(context: Context, profile: AndroidRendererProfile): File? {
        val nativeLibDir = File(context.applicationInfo.nativeLibraryDir)
        val candidates = listOf(
            File(nativeLibDir, profile.libraryFileName),
            File(androidRuntimeLibsDir(), profile.libraryFileName),
            File(LauncherPaths.nativeDirectory, profile.libraryFileName),
        )
        return candidates.firstOrNull { it.exists() && it.isFile }
    }

    fun inspectDiagnostics(
        context: Context,
        jreMajorVersion: Int,
        rendererProfile: AndroidRendererProfile,
    ): AndroidRuntimeDiagnostics {
        val supportedAbis = android.os.Build.SUPPORTED_ABIS.orEmpty().toList()
        val primaryAbi = supportedAbis.firstOrNull() ?: "unknown"
        val isArm64 = supportedAbis.any { it.equals("arm64-v8a", ignoreCase = true) }

        val jreRoot = jreDirFor(jreMajorVersion)
        val libJli = resolveLibJli(jreRoot)
        val rendererLib = resolveRendererLib(context, rendererProfile)
        val nativeLibDir = File(context.applicationInfo.nativeLibraryDir)
        val runtimeLibsDir = androidRuntimeLibsDir()
        val lwjglPresent = listOf(nativeLibDir, runtimeLibsDir, LauncherPaths.nativeDirectory).any { dir ->
            File(dir, "liblwjgl.so").exists() || File(dir, "liblwjgl_opengl.so").exists() || File(dir, "libglfw.so").exists()
        }

        val missing = buildList {
            if (!isArm64) {
                add("arm64-v8a ABI required (detected: $primaryAbi)")
            }
            if (!NativeGameBridge.isNativeLoaded) {
                add("libmoddy_bridge.so (compile with Android NDK + CMake via -PenableNativeBridge=true)")
            }
            if (libJli == null) {
                add("Android OpenJDK $jreMajorVersion arm64-v8a runtime (expected ${jreRoot.absolutePath}/lib/jli/libjli.so)")
            }
            if (rendererLib == null) {
                add("OpenGL ES translation library ${rendererProfile.libraryFileName} (place in androidApp/src/main/jniLibs/arm64-v8a/ or ${runtimeLibsDir.absolutePath}/)")
            }
            if (!lwjglPresent) {
                add("Android LWJGL 3 + GLFW stub native libraries (liblwjgl.so, liblwjgl_opengl.so, libglfw.so for arm64-v8a)")
            }
        }

        return AndroidRuntimeDiagnostics(
            deviceAbi = primaryAbi,
            isArm64 = isArm64,
            isNativeBridgeLoaded = NativeGameBridge.isNativeLoaded,
            nativeBridgeLoadError = NativeGameBridge.loadErrorMessage,
            jreMajorVersion = jreMajorVersion,
            jreRootDir = jreRoot,
            libJliFile = libJli,
            rendererProfile = rendererProfile,
            rendererLibFile = rendererLib,
            lwjglNativeDir = runtimeLibsDir,
            hasLwjglNatives = lwjglPresent,
            missingArtifacts = missing,
        )
    }
}
