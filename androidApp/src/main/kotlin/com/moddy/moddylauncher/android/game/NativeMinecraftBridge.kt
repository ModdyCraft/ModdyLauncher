package com.moddy.moddylauncher.android.game

import android.view.Surface

/**
 * JNI bridge to ModdyLauncher's Android NDK C++ libraries:
 * - `libmoddy_gl_bridge.so` (EGL + GL4ES / Zink-Turnip)
 * - `libmoddy_glfw.so` (LWJGL3 GLFW window/input replacement)
 * - `libmoddy_openal_bridge.so` (OpenAL Soft / AAudio / OpenSL ES)
 * - `libmoddy_jni_bridge.so` (`dlopen(libjvm.so)` + `JNI_CreateJavaVM`)
 */
object NativeMinecraftBridge {

    // GLFW Actions
    const val GLFW_RELEASE = 0
    const val GLFW_PRESS = 1
    const val GLFW_REPEAT = 2

    // GLFW Mouse Buttons
    const val GLFW_MOUSE_BUTTON_LEFT = 0
    const val GLFW_MOUSE_BUTTON_RIGHT = 1
    const val GLFW_MOUSE_BUTTON_MIDDLE = 2

    // GLFW Keycodes
    const val GLFW_KEY_SPACE = 32
    const val GLFW_KEY_1 = 49
    const val GLFW_KEY_2 = 50
    const val GLFW_KEY_3 = 51
    const val GLFW_KEY_4 = 52
    const val GLFW_KEY_5 = 53
    const val GLFW_KEY_6 = 54
    const val GLFW_KEY_7 = 55
    const val GLFW_KEY_8 = 56
    const val GLFW_KEY_9 = 57
    const val GLFW_KEY_A = 65
    const val GLFW_KEY_D = 68
    const val GLFW_KEY_E = 69
    const val GLFW_KEY_Q = 81
    const val GLFW_KEY_S = 83
    const val GLFW_KEY_T = 84
    const val GLFW_KEY_W = 87
    const val GLFW_KEY_ESCAPE = 256
    const val GLFW_KEY_F3 = 292
    const val GLFW_KEY_F5 = 294
    const val GLFW_KEY_LEFT_SHIFT = 340
    const val GLFW_KEY_LEFT_CONTROL = 341

    @Volatile
    private var librariesLoaded = false

    fun ensureLoaded() {
        if (librariesLoaded) return
        synchronized(this) {
            if (librariesLoaded) return
            System.loadLibrary("moddy_gl_bridge")
            System.loadLibrary("moddy_glfw")
            System.loadLibrary("moddy_openal_bridge")
            System.loadLibrary("moddy_jni_bridge")
            librariesLoaded = true
        }
    }

    external fun nativeConfigureRenderer(backendId: String, customLibPath: String): Boolean
    external fun nativeInitAudio(openAlLibPath: String): Boolean
    external fun nativeSetSurface(surface: Surface?, width: Int, height: Int): Boolean
    external fun nativeDestroySurface()
    external fun nativeGetActiveRenderer(): String

    external fun nativeSendKey(key: Int, scancode: Int, action: Int, mods: Int)
    external fun nativeSendChar(codepoint: Int)
    external fun nativeSendCursorPos(xpos: Double, ypos: Double)
    external fun nativeSendMouseButton(button: Int, action: Int, mods: Int)
    external fun nativeSendScroll(xoffset: Double, yoffset: Double)
    external fun nativeRequestShutdown()

    external fun nativeLaunchJvm(
        libJvmPath: String,
        libJliPath: String,
        mainClass: String,
        jvmArgs: Array<String>,
        gameArgs: Array<String>,
    ): Int
}
