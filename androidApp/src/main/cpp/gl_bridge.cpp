#include "gl_bridge.h"

#include <EGL/egl.h>
#include <android/log.h>
#include <dlfcn.h>
#include <cstdlib>
#include <mutex>
#include <string>

#define LOG_TAG "ModdyGLBridge"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

std::mutex g_gl_mutex;
ANativeWindow* g_window = nullptr;
int32_t g_width = 1280;
int32_t g_height = 720;

EGLDisplay g_display = EGL_NO_DISPLAY;
EGLConfig g_config = nullptr;
EGLContext g_context = EGL_NO_CONTEXT;
EGLSurface g_surface = EGL_NO_SURFACE;

void* g_translator_handle = nullptr;
void* g_gles_handle = nullptr;
std::string g_backend_name = "gles3_direct";

using GlGetProcAddressFn = void* (*)(const char*);
GlGetProcAddressFn g_translator_get_proc = nullptr;

bool ensure_egl_display_and_context_locked() {
    if (g_display == EGL_NO_DISPLAY) {
        g_display = eglGetDisplay(EGL_DEFAULT_DISPLAY);
        if (g_display == EGL_NO_DISPLAY) {
            LOGE("eglGetDisplay failed");
            return false;
        }
        EGLint major = 0;
        EGLint minor = 0;
        if (!eglInitialize(g_display, &major, &minor)) {
            LOGE("eglInitialize failed: 0x%x", eglGetError());
            g_display = EGL_NO_DISPLAY;
            return false;
        }
        LOGI("EGL initialized: %d.%d", major, minor);
    }

    if (g_config == nullptr) {
        const EGLint attribs[] = {
            EGL_SURFACE_TYPE, EGL_WINDOW_BIT,
            EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
            EGL_RED_SIZE, 8,
            EGL_GREEN_SIZE, 8,
            EGL_BLUE_SIZE, 8,
            EGL_ALPHA_SIZE, 8,
            EGL_DEPTH_SIZE, 24,
            EGL_STENCIL_SIZE, 8,
            EGL_NONE
        };
        EGLint num_configs = 0;
        if (!eglChooseConfig(g_display, attribs, &g_config, 1, &num_configs) || num_configs <= 0) {
            const EGLint fallback_attribs[] = {
                EGL_SURFACE_TYPE, EGL_WINDOW_BIT,
                EGL_RENDERABLE_TYPE, EGL_OPENGL_ES2_BIT,
                EGL_RED_SIZE, 8,
                EGL_GREEN_SIZE, 8,
                EGL_BLUE_SIZE, 8,
                EGL_DEPTH_SIZE, 16,
                EGL_NONE
            };
            if (!eglChooseConfig(g_display, fallback_attribs, &g_config, 1, &num_configs) || num_configs <= 0) {
                LOGE("eglChooseConfig failed: 0x%x", eglGetError());
                return false;
            }
        }
    }

    if (g_context == EGL_NO_CONTEXT) {
        const EGLint ctx_attribs_es3[] = {EGL_CONTEXT_CLIENT_VERSION, 3, EGL_NONE};
        g_context = eglCreateContext(g_display, g_config, EGL_NO_CONTEXT, ctx_attribs_es3);
        if (g_context == EGL_NO_CONTEXT) {
            const EGLint ctx_attribs_es2[] = {EGL_CONTEXT_CLIENT_VERSION, 2, EGL_NONE};
            g_context = eglCreateContext(g_display, g_config, EGL_NO_CONTEXT, ctx_attribs_es2);
        }
        if (g_context == EGL_NO_CONTEXT) {
            LOGE("eglCreateContext failed: 0x%x", eglGetError());
            return false;
        }
    }
    return true;
}

bool create_egl_surface_locked() {
    if (g_window == nullptr) return false;
    if (!ensure_egl_display_and_context_locked()) return false;

    if (g_surface != EGL_NO_SURFACE) {
        eglDestroySurface(g_display, g_surface);
        g_surface = EGL_NO_SURFACE;
    }

    EGLint format = 0;
    eglGetConfigAttrib(g_display, g_config, EGL_NATIVE_VISUAL_ID, &format);
    ANativeWindow_setBuffersGeometry(g_window, g_width, g_height, format);

    g_surface = eglCreateWindowSurface(g_display, g_config, g_window, nullptr);
    if (g_surface == EGL_NO_SURFACE) {
        LOGE("eglCreateWindowSurface failed: 0x%x", eglGetError());
        return false;
    }
    LOGI("Created EGL surface (%dx%d) backend=%s", g_width, g_height, g_backend_name.c_str());
    return true;
}

} // namespace

extern "C" {

bool gl_bridge_configure(const char* backend_id, const char* custom_lib_path) {
    std::lock_guard<std::mutex> lock(g_gl_mutex);

    const std::string requested = backend_id ? backend_id : "gl4es";
    if (requested == "gl4es") {
        setenv("LIBGL_ES", "3", 1);
        setenv("LIBGL_MIPMAP", "3", 1);
        setenv("LIBGL_NORMALIZE", "1", 1);
        setenv("LIBGL_NOINTOVLHACK", "1", 1);
        setenv("LIBGL_SHADERCONVERTER", "1", 1);
    } else if (requested == "zink_turnip") {
        setenv("MESA_LOADER_DRIVER_OVERRIDE", "zink", 1);
        setenv("GALLIUM_DRIVER", "zink", 1);
        setenv("MESA_GL_VERSION_OVERRIDE", "4.6", 1);
        setenv("MESA_GLSL_VERSION_OVERRIDE", "460", 1);
    }

    if (g_gles_handle == nullptr) {
        g_gles_handle = dlopen("libGLESv3.so", RTLD_NOW | RTLD_LOCAL);
    }

    if (custom_lib_path != nullptr && custom_lib_path[0] != '\0') {
        if (g_translator_handle != nullptr) {
            dlclose(g_translator_handle);
            g_translator_handle = nullptr;
            g_translator_get_proc = nullptr;
        }
        g_translator_handle = dlopen(custom_lib_path, RTLD_NOW | RTLD_GLOBAL);
        if (g_translator_handle != nullptr) {
            g_translator_get_proc = reinterpret_cast<GlGetProcAddressFn>(
                dlsym(g_translator_handle, "glXGetProcAddressARB"));
            if (!g_translator_get_proc) {
                g_translator_get_proc = reinterpret_cast<GlGetProcAddressFn>(
                    dlsym(g_translator_handle, "gl4es_GetProcAddress"));
            }
            g_backend_name = requested;
            LOGI("Loaded external renderer library: %s (backend=%s)", custom_lib_path, g_backend_name.c_str());
            return true;
        }
        LOGW("External renderer %s not found/loadable (%s); falling back to system EGL/GLESv3",
             custom_lib_path, dlerror());
    }

    g_backend_name = requested + "_egl_fallback";
    return true;
}

bool gl_bridge_set_window(ANativeWindow* window, int32_t width, int32_t height) {
    std::lock_guard<std::mutex> lock(g_gl_mutex);
    if (g_window != nullptr) {
        ANativeWindow_release(g_window);
        g_window = nullptr;
    }
    if (window == nullptr) {
        return false;
    }
    ANativeWindow_acquire(window);
    g_window = window;
    g_width = width > 0 ? width : ANativeWindow_getWidth(window);
    g_height = height > 0 ? height : ANativeWindow_getHeight(window);
    return create_egl_surface_locked();
}

void gl_bridge_destroy_window() {
    std::lock_guard<std::mutex> lock(g_gl_mutex);
    if (g_display != EGL_NO_DISPLAY) {
        eglMakeCurrent(g_display, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
        if (g_surface != EGL_NO_SURFACE) {
            eglDestroySurface(g_display, g_surface);
            g_surface = EGL_NO_SURFACE;
        }
    }
    if (g_window != nullptr) {
        ANativeWindow_release(g_window);
        g_window = nullptr;
    }
}

bool gl_bridge_make_current(bool bind) {
    std::lock_guard<std::mutex> lock(g_gl_mutex);
    if (g_display == EGL_NO_DISPLAY) return false;
    if (!bind) {
        return eglMakeCurrent(g_display, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT) == EGL_TRUE;
    }
    if (g_surface == EGL_NO_SURFACE && g_window != nullptr) {
        if (!create_egl_surface_locked()) return false;
    }
    if (g_surface == EGL_NO_SURFACE || g_context == EGL_NO_CONTEXT) return false;
    return eglMakeCurrent(g_display, g_surface, g_surface, g_context) == EGL_TRUE;
}

bool gl_bridge_swap_buffers() {
    std::lock_guard<std::mutex> lock(g_gl_mutex);
    if (g_display == EGL_NO_DISPLAY || g_surface == EGL_NO_SURFACE) return false;
    return eglSwapBuffers(g_display, g_surface) == EGL_TRUE;
}

void gl_bridge_swap_interval(int interval) {
    std::lock_guard<std::mutex> lock(g_gl_mutex);
    if (g_display != EGL_NO_DISPLAY) {
        eglSwapInterval(g_display, interval);
    }
}

void* gl_bridge_get_proc_address(const char* proc_name) {
    if (!proc_name || proc_name[0] == '\0') return nullptr;
    if (g_translator_handle != nullptr) {
        if (void* sym = dlsym(g_translator_handle, proc_name)) return sym;
        if (g_translator_get_proc != nullptr) {
            if (void* sym = g_translator_get_proc(proc_name)) return sym;
        }
    }
    if (g_gles_handle != nullptr) {
        if (void* sym = dlsym(g_gles_handle, proc_name)) return sym;
    }
    return reinterpret_cast<void*>(eglGetProcAddress(proc_name));
}

void gl_bridge_get_size(int32_t* out_width, int32_t* out_height) {
    std::lock_guard<std::mutex> lock(g_gl_mutex);
    if (out_width) *out_width = g_width;
    if (out_height) *out_height = g_height;
}

const char* gl_bridge_active_backend() {
    return g_backend_name.c_str();
}

} // extern "C"
