package com.moddy.moddylauncher.android.runtime

import android.content.Context
import com.moddy.moddylauncher.android.controls.AndroidRendererProfile
import com.moddy.moddylauncher.core.config.LauncherPaths
import kotlinx.serialization.Serializable
import java.io.File

/**
 * Metadata describing an Android arm64-v8a bionic-compiled OpenJDK/JRE runtime artifact.
 *
 * Supports either:
 * - Split OpenJDK bundles (`universal.tar.xz` + `bin-arm64.tar.xz`, e.g. ZalithLauncher/PojavLauncher)
 * - Single-archive tarballs (`.tar.xz`, `.tar.gz`, or `.zip`)
 *
 * Users can override URLs via `<filesDir>/.ModdyLauncher/jre/runtime_sources.json` or import
 * a local tarball via [AndroidRuntimeManager.importLocalRuntimeArchive].
 */
@Serializable
data class AndroidJreArtifactSpec(
    val majorVersion: Int,
    val abi: String = "arm64-v8a",
    val downloadUrl: String,
    val archiveFileName: String,
    val secondaryDownloadUrl: String = "",
    val secondaryArchiveFileName: String = "",
    val fallbackDownloadUrl: String = "",
    val fallbackArchiveFileName: String = "",
    val sha256: String = "",
    val notes: String = "",
)

data class NativeSharedLibArtifact(
    val fileName: String,
    val downloadUrl: String,
    val required: Boolean = true,
)

data class AndroidRuntimeDiagnostics(
    val deviceAbi: String,
    val isArm64: Boolean,
    val isNativeBridgeLoaded: Boolean,
    val nativeBridgeLoadError: String?,
    val jreMajorVersion: Int,
    val jreRootDir: File,
    val libJvmFile: File?,
    val libJliFile: File?,
    val rendererProfile: AndroidRendererProfile,
    val rendererLibFile: File?,
    val lwjglNativeDir: File,
    val hasLwjglNatives: Boolean,
    val hasGlfwBridge: Boolean,
    val missingArtifacts: List<String>,
) {
    val isReadyForFullJvmExecution: Boolean
        get() = isArm64 &&
            isNativeBridgeLoaded &&
            libJvmFile != null &&
            rendererLibFile != null &&
            hasLwjglNatives &&
            hasGlfwBridge
}

object AndroidRuntimeRegistry {

    private const val ZALITH_RAW =
        "https://raw.githubusercontent.com/ZalithLauncher/ZalithLauncher/main/ZalithLauncher/src/main/assets/components"
    private const val POJAV_JNILIBS_ARM64 =
        "https://raw.githubusercontent.com/PojavLauncherTeam/PojavLauncher/v3_openjdk/app_pojavlauncher/src/main/jniLibs/arm64-v8a"

    /**
     * Verified open-source Android arm64-v8a bionic OpenJDK download endpoints.
     * Uses ZalithLauncher's split universal + arm64 bundles (Java 8, 17, 21, 25) with
     * PojavLauncher `android-openjdk-build-multiarch` release fallbacks for Java 8 & 17.
     */
    val defaultJreSpecs: Map<Int, AndroidJreArtifactSpec> = mapOf(
        8 to AndroidJreArtifactSpec(
            majorVersion = 8,
            downloadUrl = "$ZALITH_RAW/jre-8/universal.tar.xz",
            archiveFileName = "jre8-universal.tar.xz",
            secondaryDownloadUrl = "$ZALITH_RAW/jre-8/bin-arm64.tar.xz",
            secondaryArchiveFileName = "jre8-bin-arm64.tar.xz",
            fallbackDownloadUrl = "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/jre8-40df388/jre8-arm64-20220811-release.tar.xz",
            fallbackArchiveFileName = "jre8-arm64-release.tar.xz",
            notes = "Android bionic OpenJDK 8 (arm64-v8a) for Minecraft <= 1.16.5",
        ),
        17 to AndroidJreArtifactSpec(
            majorVersion = 17,
            downloadUrl = "$ZALITH_RAW/jre-17/universal.tar.xz",
            archiveFileName = "jre17-universal.tar.xz",
            secondaryDownloadUrl = "$ZALITH_RAW/jre-17/bin-arm64.tar.xz",
            secondaryArchiveFileName = "jre17-bin-arm64.tar.xz",
            fallbackDownloadUrl = "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/jre17-ca01427/jre17-arm64-20220817-release.tar.xz",
            fallbackArchiveFileName = "jre17-arm64-release.tar.xz",
            notes = "Android bionic OpenJDK 17 (arm64-v8a) for Minecraft 1.17 - 1.20.4",
        ),
        21 to AndroidJreArtifactSpec(
            majorVersion = 21,
            downloadUrl = "$ZALITH_RAW/jre-21/universal.tar.xz",
            archiveFileName = "jre21-universal.tar.xz",
            secondaryDownloadUrl = "$ZALITH_RAW/jre-21/bin-arm64.tar.xz",
            secondaryArchiveFileName = "jre21-bin-arm64.tar.xz",
            notes = "Android bionic OpenJDK 21 (arm64-v8a) for Minecraft 1.20.5+",
        ),
        25 to AndroidJreArtifactSpec(
            majorVersion = 25,
            downloadUrl = "$ZALITH_RAW/jre-25/universal.tar.xz",
            archiveFileName = "jre25-universal.tar.xz",
            secondaryDownloadUrl = "$ZALITH_RAW/jre-25/bin-arm64.tar.xz",
            secondaryArchiveFileName = "jre25-bin-arm64.tar.xz",
            notes = "Android bionic OpenJDK 25 (arm64-v8a) for Minecraft 26.1+",
        ),
    )

    /**
     * Verified open-source Android arm64-v8a LWJGL 3 + OpenAL + GL4ES native shared libraries
     * automatically downloaded on-demand into app-internal storage (`android_runtime_libs/arm64-v8a`).
     */
    val defaultNativeLibs: List<NativeSharedLibArtifact> = listOf(
        NativeSharedLibArtifact("libgl4es_114.so", "$POJAV_JNILIBS_ARM64/libgl4es_114.so", required = true),
        NativeSharedLibArtifact("liblwjgl.so", "$POJAV_JNILIBS_ARM64/liblwjgl.so", required = true),
        NativeSharedLibArtifact("liblwjgl_opengl.so", "$POJAV_JNILIBS_ARM64/liblwjgl_opengl.so", required = true),
        NativeSharedLibArtifact("liblwjgl_stb.so", "$POJAV_JNILIBS_ARM64/liblwjgl_stb.so", required = true),
        NativeSharedLibArtifact("liblwjgl_tinyfd.so", "$POJAV_JNILIBS_ARM64/liblwjgl_tinyfd.so", required = false),
        NativeSharedLibArtifact("liblwjgl_nanovg.so", "$POJAV_JNILIBS_ARM64/liblwjgl_nanovg.so", required = false),
        NativeSharedLibArtifact("libopenal.so", "$POJAV_JNILIBS_ARM64/libopenal.so", required = true),
        NativeSharedLibArtifact("libfreetype.so", "$POJAV_JNILIBS_ARM64/libfreetype.so", required = false),
        NativeSharedLibArtifact("libjnidispatch.so", "$POJAV_JNILIBS_ARM64/libjnidispatch.so", required = true),
    )

    fun jreDirFor(majorVersion: Int): File =
        File(LauncherPaths.javaJRE, "$majorVersion-jre")

    fun androidRuntimeLibsDir(): File =
        File(LauncherPaths.launcher, "android_runtime_libs/arm64-v8a")

    fun resolveLibJvm(jreRoot: File): File? {
        val candidates = listOf(
            File(jreRoot, "lib/server/libjvm.so"),
            File(jreRoot, "lib/aarch64/server/libjvm.so"),
            File(jreRoot, "lib/client/libjvm.so"),
            File(jreRoot, "lib/aarch64/client/libjvm.so"),
        )
        return candidates.firstOrNull { it.exists() && it.isFile && it.length() > 0L }
    }

    fun resolveLibJli(jreRoot: File): File? {
        val candidates = listOf(
            File(jreRoot, "lib/jli/libjli.so"),
            File(jreRoot, "lib/aarch64/jli/libjli.so"),
            File(jreRoot, "lib/libjli.so"),
        )
        return candidates.firstOrNull { it.exists() && it.isFile }
    }

    fun resolveSdl3Lib(context: Context): File? {
        val nativeLibDir = File(context.applicationInfo.nativeLibraryDir)
        val candidates = listOf(
            File(nativeLibDir, "libSDL3.so"),
            File(androidRuntimeLibsDir(), "libSDL3.so"),
            File(LauncherPaths.nativeDirectory, "libSDL3.so"),
        )
        return candidates.firstOrNull { it.exists() && it.isFile && it.length() > 0L }
    }

    /**
     * Minecraft 26.3 (starting in 26.3-snapshot-4) replaced GLFW with SDL3 (`libSDL3.so`)
     * via LWJGL 3.4.3 and removed the GLFW windowing backend. Versions <= 26.2 use GLFW (`libglfw.so`).
     */
    fun requiresSdl3Backend(mcVersion: String): Boolean {
        val parts = Regex("""^(\d+)\.(\d+)""").find(mcVersion.trim()) ?: return false
        val major = parts.groupValues[1].toIntOrNull() ?: return false
        val minor = parts.groupValues[2].toIntOrNull() ?: return false
        return major > 26 || (major == 26 && minor >= 3)
    }

    fun resolveRendererLib(context: Context, profile: AndroidRendererProfile): File? {
        val nativeLibDir = File(context.applicationInfo.nativeLibraryDir)
        val candidates = listOf(
            File(nativeLibDir, profile.libraryFileName),
            File(androidRuntimeLibsDir(), profile.libraryFileName),
            File(LauncherPaths.nativeDirectory, profile.libraryFileName),
            // Graceful fallback to GL4ES when ANGLE/MobileGLues isn't installed yet
            File(androidRuntimeLibsDir(), AndroidRendererProfile.GL4ES.libraryFileName),
            File(nativeLibDir, AndroidRendererProfile.GL4ES.libraryFileName),
        )
        return candidates.firstOrNull { it.exists() && it.isFile && it.length() > 0L }
    }

    fun inspectDiagnostics(
        context: Context,
        jreMajorVersion: Int,
        rendererProfile: AndroidRendererProfile,
    ): AndroidRuntimeDiagnostics {
        NativeGameBridge.ensureLoaded(context)
        val supportedAbis = android.os.Build.SUPPORTED_ABIS.orEmpty().toList()
        val primaryAbi = supportedAbis.firstOrNull() ?: "unknown"
        val isArm64 = supportedAbis.any { it.equals("arm64-v8a", ignoreCase = true) }

        val jreRoot = jreDirFor(jreMajorVersion)
        val libJvm = resolveLibJvm(jreRoot)
        val libJli = resolveLibJli(jreRoot)
        val rendererLib = resolveRendererLib(context, rendererProfile)
        val nativeLibDir = File(context.applicationInfo.nativeLibraryDir)
        val runtimeLibsDir = androidRuntimeLibsDir()
        val searchDirs = listOf(nativeLibDir, runtimeLibsDir, LauncherPaths.nativeDirectory)

        val hasLwjgl = searchDirs.any { File(it, "liblwjgl.so").exists() } &&
            searchDirs.any { File(it, "liblwjgl_opengl.so").exists() }
        val hasGlfw = NativeGameBridge.isGlfwLoaded || searchDirs.any { File(it, "libglfw.so").exists() }

        val missing = buildList {
            if (!isArm64) {
                add("arm64-v8a ABI required (detected: $primaryAbi)")
            }
            if (!NativeGameBridge.isNativeLoaded) {
                add("libmoddy_bridge.so (${NativeGameBridge.loadErrorMessage ?: "not found in APK nativeLibraryDir"})")
            }
            if (!hasGlfw) {
                add("libglfw.so Android EGL bridge (not found in APK nativeLibraryDir)")
            }
            if (libJvm == null) {
                add("Android OpenJDK $jreMajorVersion arm64-v8a libjvm.so (tap DOWNLOAD RUNTIME to install)")
            }
            if (rendererLib == null) {
                add("OpenGL ES renderer ${rendererProfile.libraryFileName} (tap DOWNLOAD RUNTIME to install)")
            }
            if (!hasLwjgl) {
                add("Android LWJGL 3 arm64-v8a native libraries (tap DOWNLOAD RUNTIME to install)")
            }
        }

        return AndroidRuntimeDiagnostics(
            deviceAbi = primaryAbi,
            isArm64 = isArm64,
            isNativeBridgeLoaded = NativeGameBridge.isNativeLoaded,
            nativeBridgeLoadError = NativeGameBridge.loadErrorMessage,
            jreMajorVersion = jreMajorVersion,
            jreRootDir = jreRoot,
            libJvmFile = libJvm,
            libJliFile = libJli,
            rendererProfile = rendererProfile,
            rendererLibFile = rendererLib,
            lwjglNativeDir = runtimeLibsDir,
            hasLwjglNatives = hasLwjgl,
            hasGlfwBridge = hasGlfw,
            missingArtifacts = missing,
        )
    }
}
