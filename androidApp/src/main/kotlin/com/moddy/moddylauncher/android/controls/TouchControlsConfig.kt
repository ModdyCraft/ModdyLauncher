package com.moddy.moddylauncher.android.controls

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
enum class MovementControlStyle {
    DPAD,
    THUMBSTICK,
}

@Serializable
enum class ButtonSizeScale(val factor: Float, val label: String) {
    SMALL(0.82f, "Small"),
    MEDIUM(1.0f, "Medium"),
    LARGE(1.22f, "Large"),
}

@Serializable
enum class AndroidRendererProfile(
    val id: String,
    val displayName: String,
    val libraryFileName: String,
    val lwjglGlLibName: String,
    val defaultEnv: Map<String, String>,
) {
    GL4ES(
        id = "gl4es",
        displayName = "GL4ES (OpenGL 2.1 -> GLES 2/3)",
        libraryFileName = "libgl4es_114.so",
        lwjglGlLibName = "libgl4es_114.so",
        defaultEnv = mapOf(
            "POJAV_RENDERER" to "opengles2",
            "LIBGL_ES" to "2",
            "LIBGL_MIPMAP" to "3",
            "LIBGL_BATCH" to "1",
            "LIBGL_NOERROR" to "1",
            "LIBGL_NORMALIZE" to "1",
        ),
    ),
    ANGLE(
        id = "angle",
        displayName = "ANGLE (Vulkan / GLES 3)",
        libraryFileName = "libEGL_angle.so",
        lwjglGlLibName = "libGLESv2_angle.so",
        defaultEnv = mapOf(
            "POJAV_RENDERER" to "opengles3",
            "LIBGL_ES" to "3",
            "ANGLE_DEFAULT_PLATFORM" to "vulkan",
        ),
    ),
    MOBILEGL_ZINK(
        id = "mobilegl_zink",
        displayName = "MobileGL / Zink (OpenGL 4.6 -> Vulkan)",
        libraryFileName = "libmobileglues.so",
        lwjglGlLibName = "libmobileglues.so",
        defaultEnv = mapOf(
            "POJAV_RENDERER" to "vulkan_zink",
            "LIBGL_ES" to "3",
            "MESA_GL_VERSION_OVERRIDE" to "4.6",
            "MESA_GLSL_VERSION_OVERRIDE" to "460",
        ),
    ),
}

@Serializable
data class TouchControlsConfig(
    val opacity: Float = 0.72f,
    val buttonScale: ButtonSizeScale = ButtonSizeScale.MEDIUM,
    val movementStyle: MovementControlStyle = MovementControlStyle.DPAD,
    val cameraSensitivity: Float = 1.0f,
    val sneakToggleMode: Boolean = true,
    val virtualMouseMode: Boolean = false,
    val controlsVisible: Boolean = true,
    val showHotbar: Boolean = true,
    val rendererProfile: AndroidRendererProfile = AndroidRendererProfile.GL4ES,
    val interpreterFallbackMode: Boolean = false,
) {
    fun normalized(): TouchControlsConfig = copy(
        opacity = opacity.coerceIn(0.20f, 1.0f),
        cameraSensitivity = cameraSensitivity.coerceIn(0.30f, 2.50f),
    )
}

class TouchControlsPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun load(): TouchControlsConfig {
        val raw = prefs.getString(KEY_CONFIG_JSON, null) ?: return TouchControlsConfig()
        return runCatching {
            json.decodeFromString<TouchControlsConfig>(raw).normalized()
        }.getOrDefault(TouchControlsConfig())
    }

    fun save(config: TouchControlsConfig) {
        val normalized = config.normalized()
        val encoded = runCatching { json.encodeToString(normalized) }.getOrNull() ?: return
        prefs.edit().putString(KEY_CONFIG_JSON, encoded).apply()
    }

    companion object {
        private const val PREFS_NAME = "moddy_android_touch_controls"
        private const val KEY_CONFIG_JSON = "touch_controls_config_v1"
    }
}
