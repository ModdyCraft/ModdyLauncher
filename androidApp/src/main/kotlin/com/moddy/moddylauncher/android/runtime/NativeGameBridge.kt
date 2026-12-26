package com.moddy.moddylauncher.android.runtime

import android.content.Context
import android.view.Surface
import com.moddy.moddylauncher.android.controls.GlfwKeyCodes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File

data class BridgeInputSnapshot(
    val lastEventSummary: String = "Idle",
    val activeKeys: Set<Int> = emptySet(),
    val activeMouseButtons: Set<Int> = emptySet(),
    val cursorX: Double = 0.0,
    val cursorY: Double = 0.0,
    val totalEventsForwarded: Long = 0L,
    val surfaceWidth: Int = 0,
    val surfaceHeight: Int = 0,
    val surfaceAttached: Boolean = false,
)

/**
 * Kotlin-to-JNI bridge connecting Android's `GameActivity` (`SurfaceView`, touch controls,
 * physical keyboard/mouse) to `libmoddy_bridge.so` (`moddy_bridge.cpp`) and `libglfw.so`
 * (`moddy_glfw_android.cpp`).
 *
 * Supports dynamic reloading via [ensureLoaded] so freshly provisioned runtime libraries can
 * be loaded without restarting the application.
 */
object NativeGameBridge {

    @Volatile
    var isNativeLoaded: Boolean = false
        private set

    @Volatile
    var isGlfwLoaded: Boolean = false
        private set

    @Volatile
    var loadErrorMessage: String? = null
        private set

    init {
        tryLoadFromSystem()
    }

    private fun tryLoadFromSystem(): Boolean {
        if (isNativeLoaded && isGlfwLoaded) return true
        return try {
            // Preload libc++_shared.so into the app linker namespace before any JRE/JNI libraries
            runCatching { System.loadLibrary("c++_shared") }
            if (!isNativeLoaded) {
                System.loadLibrary("moddy_bridge")
                isNativeLoaded = true
            }
            if (!isGlfwLoaded) {
                System.loadLibrary("glfw")
                isGlfwLoaded = true
            }
            loadErrorMessage = null
            true
        } catch (t: UnsatisfiedLinkError) {
            loadErrorMessage = t.message ?: "Native bridge libraries not loaded"
            isNativeLoaded
        }
    }

    /**
     * Attempts to load `libc++_shared.so`, `libmoddy_bridge.so`, and `libglfw.so` from the APK's
     * `nativeLibraryDir` first, falling back to `filesDir/.ModdyLauncher/android_runtime_libs/arm64-v8a/`.
     */
    @Synchronized
    fun ensureLoaded(context: Context): Boolean {
        if (tryLoadFromSystem() && isGlfwLoaded) return true

        val candidateDirs = listOf(
            File(context.applicationInfo.nativeLibraryDir),
            AndroidRuntimeRegistry.androidRuntimeLibsDir(),
        )

        val cppSharedFile = candidateDirs
            .map { File(it, "libc++_shared.so") }
            .firstOrNull { it.exists() && it.length() > 0L }
        if (cppSharedFile != null) {
            runCatching { System.load(cppSharedFile.absolutePath) }
        }

        if (!isNativeLoaded) {
            val bridgeFile = candidateDirs
                .map { File(it, "libmoddy_bridge.so") }
                .firstOrNull { it.exists() && it.length() > 0L }
            if (bridgeFile != null) {
                runCatching {
                    System.load(bridgeFile.absolutePath)
                    isNativeLoaded = true
                    loadErrorMessage = null
                }.onFailure { err ->
                    loadErrorMessage = err.message ?: "Failed to load ${bridgeFile.absolutePath}"
                }
            }
        }

        if (isNativeLoaded && !isGlfwLoaded) {
            val glfwFile = candidateDirs
                .map { File(it, "libglfw.so") }
                .firstOrNull { it.exists() && it.length() > 0L }
            if (glfwFile != null) {
                runCatching {
                    System.load(glfwFile.absolutePath)
                    isGlfwLoaded = true
                }.onFailure { err ->
                    loadErrorMessage = err.message ?: "Failed to load ${glfwFile.absolutePath}"
                }
            }
        }

        return isNativeLoaded && isGlfwLoaded
    }

    /**
     * Preloads non-GL arm64-v8a LWJGL 3 + OpenAL shared libraries via `System.load`
     * so they are available in Android's linker namespace before `JNI_CreateJavaVM`.
     *
     * IMPORTANT: Never preload `libgl4es_114.so` or any OpenGL ES renderer here!
     * The renderer is loaded lazily with `RTLD_LOCAL` strictly on Minecraft's GLFW render thread
     * so it cannot collide with Android Compose/Skia's HWUI `RenderThread`.
     */
    fun preloadRuntimeLibraries(runtimeLibsDir: File): List<String> {
        val loaded = mutableListOf<String>()
        val ordered = listOf(
            "libfreetype.so",
            "libopenal.so",
            "liblwjgl.so",
            "liblwjgl_opengl.so",
            "liblwjgl_stb.so",
            "liblwjgl_tinyfd.so",
            "liblwjgl_nanovg.so",
            "libjnidispatch.so",
        ).map { File(runtimeLibsDir, it) }
            .filter { it.exists() && it.length() > 0L }

        ordered.forEach { lib ->
            runCatching {
                System.load(lib.absolutePath)
                loaded.add(lib.name)
            }
        }
        return loaded
    }

    private val _telemetry = MutableStateFlow(BridgeInputSnapshot())
    val telemetry: StateFlow<BridgeInputSnapshot> = _telemetry.asStateFlow()

    private val _cursorGrabbed = MutableStateFlow(false)
    val cursorGrabbed: StateFlow<Boolean> = _cursorGrabbed.asStateFlow()

    @Volatile
    private var logListener: ((String) -> Unit)? = null

    @Volatile
    private var jvmExitListener: ((Int) -> Unit)? = null

    fun setLogListener(listener: ((String) -> Unit)?) {
        logListener = listener
    }

    fun setJvmExitListener(listener: ((Int) -> Unit)?) {
        jvmExitListener = listener
    }

    /** Invoked from C++ (`moddy_bridge.cpp`) for every captured JVM stdout/stderr line. */
    @JvmStatic
    fun onNativeLogLine(line: String) {
        logListener?.invoke(line)
    }

    /** Invoked from C++ (`moddy_bridge.cpp`) when OpenJDK's exit/abort hook fires. */
    @JvmStatic
    fun onNativeJvmExit(exitCode: Int) {
        jvmExitListener?.invoke(exitCode)
    }

    /** Invoked from C++ (`moddy_glfw_android.cpp`) when Minecraft changes GLFW_CURSOR mode. */
    @JvmStatic
    fun onCursorGrabChanged(grabbed: Boolean) {
        _cursorGrabbed.value = grabbed
    }

    fun initBridge(rendererLibPath: String, nativeLibDir: String): Boolean {
        if (!isNativeLoaded) return false
        return runCatching {
            nativeInitBridge(rendererLibPath, nativeLibDir)
        }.getOrDefault(false)
    }

    fun attachSurface(surface: Surface, width: Int, height: Int) {
        _telemetry.update {
            it.copy(
                surfaceAttached = true,
                surfaceWidth = width,
                surfaceHeight = height,
                lastEventSummary = "Surface attached (${width}x${height})",
            )
        }
        if (isNativeLoaded) {
            nativeAttachSurface(surface, width, height)
        }
    }

    fun resizeSurface(width: Int, height: Int) {
        _telemetry.update {
            it.copy(
                surfaceWidth = width,
                surfaceHeight = height,
                lastEventSummary = "Surface resized (${width}x${height})",
            )
        }
        if (isNativeLoaded) {
            nativeResizeSurface(width, height)
        }
    }

    fun detachSurface() {
        _telemetry.update {
            it.copy(
                surfaceAttached = false,
                lastEventSummary = "Surface detached",
            )
        }
        if (isNativeLoaded) {
            nativeDetachSurface()
        }
    }

    fun sendKeyEvent(glfwKey: Int, pressed: Boolean, mods: Int = 0) {
        val action = if (pressed) GlfwKeyCodes.ACTION_PRESS else GlfwKeyCodes.ACTION_RELEASE
        _telemetry.update { snap ->
            val updatedKeys = if (pressed) snap.activeKeys + glfwKey else snap.activeKeys - glfwKey
            snap.copy(
                activeKeys = updatedKeys,
                totalEventsForwarded = snap.totalEventsForwarded + 1,
                lastEventSummary = "KEY ${GlfwKeyCodes.keyLabel(glfwKey)} ${if (pressed) "DOWN" else "UP"}",
            )
        }
        if (isNativeLoaded) {
            nativeSendKeyEvent(glfwKey, 0, action, mods)
        }
    }

    fun sendCharEvent(codepoint: Int) {
        _telemetry.update {
            it.copy(
                totalEventsForwarded = it.totalEventsForwarded + 1,
                lastEventSummary = "CHAR U+${codepoint.toString(16).uppercase()}",
            )
        }
        if (isNativeLoaded) {
            nativeSendCharEvent(codepoint)
        }
    }

    fun sendMouseButton(button: Int, pressed: Boolean, mods: Int = 0) {
        val action = if (pressed) GlfwKeyCodes.ACTION_PRESS else GlfwKeyCodes.ACTION_RELEASE
        val label = when (button) {
            GlfwKeyCodes.MOUSE_BUTTON_LEFT -> "LMB"
            GlfwKeyCodes.MOUSE_BUTTON_RIGHT -> "RMB"
            GlfwKeyCodes.MOUSE_BUTTON_MIDDLE -> "MMB"
            else -> "MB$button"
        }
        _telemetry.update { snap ->
            val updatedButtons = if (pressed) snap.activeMouseButtons + button else snap.activeMouseButtons - button
            snap.copy(
                activeMouseButtons = updatedButtons,
                totalEventsForwarded = snap.totalEventsForwarded + 1,
                lastEventSummary = "$label ${if (pressed) "DOWN" else "UP"}",
            )
        }
        if (isNativeLoaded) {
            nativeSendMouseButton(button, action, mods)
        }
    }

    fun sendCursorPos(x: Double, y: Double) {
        _telemetry.update {
            it.copy(
                cursorX = x,
                cursorY = y,
                totalEventsForwarded = it.totalEventsForwarded + 1,
                lastEventSummary = "CURSOR (${x.toInt()}, ${y.toInt()})",
            )
        }
        if (isNativeLoaded) {
            nativeSendCursorPos(x, y)
        }
    }

    fun sendCursorDelta(dx: Double, dy: Double) {
        _telemetry.update {
            it.copy(
                cursorX = it.cursorX + dx,
                cursorY = it.cursorY + dy,
                totalEventsForwarded = it.totalEventsForwarded + 1,
                lastEventSummary = "LOOK Δ(${dx.toInt()}, ${dy.toInt()})",
            )
        }
        if (isNativeLoaded) {
            nativeSendCursorDelta(dx, dy)
        }
    }

    fun sendScroll(xOffset: Double, yOffset: Double) {
        _telemetry.update {
            it.copy(
                totalEventsForwarded = it.totalEventsForwarded + 1,
                lastEventSummary = "SCROLL (${xOffset.toInt()}, ${yOffset.toInt()})",
            )
        }
        if (isNativeLoaded) {
            nativeSendScroll(xOffset, yOffset)
        }
    }

    fun launchJvm(
        libJvmPath: String,
        workDir: String,
        mainClass: String,
        jvmOptions: Array<String>,
        gameArgs: Array<String>,
        envVars: Map<String, String>,
        terminateOnExitHook: Boolean = true,
    ): Int {
        if (!isNativeLoaded) {
            return -100
        }
        val keys = envVars.keys.toTypedArray()
        val values = keys.map { envVars[it].orEmpty() }.toTypedArray()
        return nativeLaunchJvm(
            libJvmPath = libJvmPath,
            workDir = workDir,
            mainClass = mainClass,
            jvmOptions = jvmOptions,
            gameArgs = gameArgs,
            envKeys = keys,
            envValues = values,
            terminateOnExitHook = terminateOnExitHook,
        )
    }

    fun resetTelemetry() {
        _telemetry.value = BridgeInputSnapshot()
        _cursorGrabbed.value = false
    }

    private external fun nativeInitBridge(rendererLibPath: String, nativeLibDir: String): Boolean
    private external fun nativeAttachSurface(surface: Surface, width: Int, height: Int)
    private external fun nativeResizeSurface(width: Int, height: Int)
    private external fun nativeDetachSurface()
    private external fun nativeSendKeyEvent(glfwKey: Int, scancode: Int, action: Int, mods: Int)
    private external fun nativeSendCharEvent(codepoint: Int)
    private external fun nativeSendMouseButton(button: Int, action: Int, mods: Int)
    private external fun nativeSendCursorPos(x: Double, y: Double)
    private external fun nativeSendCursorDelta(dx: Double, dy: Double)
    private external fun nativeSendScroll(xOffset: Double, yOffset: Double)
    private external fun nativeLaunchJvm(
        libJvmPath: String,
        workDir: String,
        mainClass: String,
        jvmOptions: Array<String>,
        gameArgs: Array<String>,
        envKeys: Array<String>,
        envValues: Array<String>,
        terminateOnExitHook: Boolean,
    ): Int
}
