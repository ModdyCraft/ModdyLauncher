#pragma once

#include <android/native_window.h>
#include <cstdint>

#ifdef __cplusplus
extern "C" {
#endif

/**
 * Configures the graphics renderer backend ("gl4es" or "zink_turnip") and optional
 * absolute path to the external translator shared library inside filesDir/natives/renderers/.
 */
bool gl_bridge_configure(const char* backend_id, const char* custom_lib_path);

/**
 * Attaches or updates the Android ANativeWindow backing the SurfaceView.
 */
bool gl_bridge_set_window(ANativeWindow* window, int32_t width, int32_t height);

/**
 * Releases the attached ANativeWindow and EGL surface.
 */
void gl_bridge_destroy_window();

/**
 * Makes the EGL/OpenGL context current on the calling (render) thread.
 */
bool gl_bridge_make_current(bool bind);

/**
 * Swaps the front and back buffers on the active EGL window surface.
 */
bool gl_bridge_swap_buffers();

/**
 * Sets swap interval (vsync: 0 or 1).
 */
void gl_bridge_swap_interval(int interval);

/**
 * Resolves an OpenGL function pointer from the active translator library (GL4ES/Zink)
 * or falls back to eglGetProcAddress / libGLESv3.
 */
void* gl_bridge_get_proc_address(const char* proc_name);

void gl_bridge_get_size(int32_t* out_width, int32_t* out_height);
const char* gl_bridge_active_backend();

#ifdef __cplusplus
}
#endif
