#include "moddy_bridge.h"

#include <EGL/egl.h>
#include <GLES2/gl2.h>
#include <android/log.h>
#include <android/native_window.h>
#include <dlfcn.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>

#include <atomic>
#include <mutex>
#include <string>

#define GLFW_LOG_TAG "ModdyGLFW"
#define GLOGI(...) __android_log_print(ANDROID_LOG_INFO, GLFW_LOG_TAG, __VA_ARGS__)
#define GLOGW(...) __android_log_print(ANDROID_LOG_WARN, GLFW_LOG_TAG, __VA_ARGS__)
#define GLOGE(...) __android_log_print(ANDROID_LOG_ERROR, GLFW_LOG_TAG, __VA_ARGS__)

// Standard GLFW 3 constants
#define GLFW_TRUE 1
#define GLFW_FALSE 0
#define GLFW_RELEASE 0
#define GLFW_PRESS 1
#define GLFW_REPEAT 2
#define GLFW_CURSOR 0x00033001
#define GLFW_STICKY_KEYS 0x00033002
#define GLFW_STICKY_MOUSE_BUTTONS 0x00033003
#define GLFW_LOCK_KEY_MODS 0x00033004
#define GLFW_RAW_MOUSE_MOTION 0x00033005
#define GLFW_CURSOR_NORMAL 0x00034001
#define GLFW_CURSOR_HIDDEN 0x00034002
#define GLFW_CURSOR_DISABLED 0x00034003
#define GLFW_FOCUSED 0x00020001
#define GLFW_VISIBLE 0x00020004
#define GLFW_RESIZABLE 0x00020003
#define GLFW_DECORATED 0x00020005
#define GLFW_CONTEXT_VERSION_MAJOR 0x00022002
#define GLFW_CONTEXT_VERSION_MINOR 0x00022003
#define GLFW_OPENGL_PROFILE 0x00022008
#define GLFW_KEY_LAST 348
#define GLFW_MOUSE_BUTTON_LAST 7

extern "C" {

typedef struct GLFWwindow GLFWwindow;
typedef struct GLFWmonitor GLFWmonitor;
typedef struct GLFWcursor GLFWcursor;

typedef struct GLFWvidmode {
    int width;
    int height;
    int redBits;
    int greenBits;
    int blueBits;
    int refreshRate;
} GLFWvidmode;

typedef struct GLFWgammaramp {
    unsigned short* red;
    unsigned short* green;
    unsigned short* blue;
    unsigned int size;
} GLFWgammaramp;

typedef struct GLFWimage {
    int width;
    int height;
    unsigned char* pixels;
} GLFWimage;

typedef struct GLFWgamepadstate {
    unsigned char buttons[15];
    float axes[6];
} GLFWgamepadstate;

typedef void (*GLFWglproc)(void);
typedef void (*GLFWerrorfun)(int, const char*);
typedef void (*GLFWwindowposfun)(GLFWwindow*, int, int);
typedef void (*GLFWwindowsizefun)(GLFWwindow*, int, int);
typedef void (*GLFWwindowclosefun)(GLFWwindow*);
typedef void (*GLFWwindowrefreshfun)(GLFWwindow*);
typedef void (*GLFWwindowfocusfun)(GLFWwindow*, int);
typedef void (*GLFWwindowiconifyfun)(GLFWwindow*, int);
typedef void (*GLFWwindowmaximizefun)(GLFWwindow*, int);
typedef void (*GLFWframebuffersizefun)(GLFWwindow*, int, int);
typedef void (*GLFWwindowcontentscalefun)(GLFWwindow*, float, float);
typedef void (*GLFWmousebuttonfun)(GLFWwindow*, int, int, int);
typedef void (*GLFWcursorposfun)(GLFWwindow*, double, double);
typedef void (*GLFWcursorenterfun)(GLFWwindow*, int);
typedef void (*GLFWscrollfun)(GLFWwindow*, double, double);
typedef void (*GLFWkeyfun)(GLFWwindow*, int, int, int, int);
typedef void (*GLFWcharfun)(GLFWwindow*, unsigned int);
typedef void (*GLFWcharmodsfun)(GLFWwindow*, unsigned int, int);
typedef void (*GLFWdropfun)(GLFWwindow*, int, const char**);
typedef void (*GLFWmonitorfun)(GLFWmonitor*, int);
typedef void (*GLFWjoystickfun)(int, int);

struct GLFWmonitor {
    char name[64];
    GLFWvidmode mode;
};

struct GLFWcursor {
    int shape;
};

struct GLFWwindow {
    int width = 1280;
    int height = 720;
    int shouldClose = GLFW_FALSE;
    int cursorMode = GLFW_CURSOR_NORMAL;
    int stickyKeys = GLFW_FALSE;
    int stickyMouseButtons = GLFW_FALSE;
    int lockKeyMods = GLFW_FALSE;
    int rawMouseMotion = GLFW_FALSE;
    int focused = GLFW_TRUE;
    int visible = GLFW_TRUE;
    int contextMajor = 3;
    int contextMinor = 2;
    double cursorX = 640.0;
    double cursorY = 360.0;
    void* userPointer = nullptr;
    std::string title;
    uint8_t keys[GLFW_KEY_LAST + 1]{};
    uint8_t mouseButtons[GLFW_MOUSE_BUTTON_LAST + 1]{};

    EGLDisplay eglDisplay = EGL_NO_DISPLAY;
    EGLConfig eglConfig = nullptr;
    EGLSurface eglSurface = EGL_NO_SURFACE;
    EGLContext eglContext = EGL_NO_CONTEXT;

    GLFWwindowposfun posCb = nullptr;
    GLFWwindowsizefun sizeCb = nullptr;
    GLFWwindowclosefun closeCb = nullptr;
    GLFWwindowrefreshfun refreshCb = nullptr;
    GLFWwindowfocusfun focusCb = nullptr;
    GLFWwindowiconifyfun iconifyCb = nullptr;
    GLFWwindowmaximizefun maximizeCb = nullptr;
    GLFWframebuffersizefun fbSizeCb = nullptr;
    GLFWwindowcontentscalefun contentScaleCb = nullptr;
    GLFWmousebuttonfun mouseButtonCb = nullptr;
    GLFWcursorposfun cursorPosCb = nullptr;
    GLFWcursorenterfun cursorEnterCb = nullptr;
    GLFWscrollfun scrollCb = nullptr;
    GLFWkeyfun keyCb = nullptr;
    GLFWcharfun charCb = nullptr;
    GLFWcharmodsfun charModsCb = nullptr;
    GLFWdropfun dropCb = nullptr;
};

} // extern "C"

namespace {

// Immortal heap-allocated synchronization primitives so process teardown can never destroy
// a mutex while RenderThread or Minecraft's render thread holds it.
std::mutex& glfw_mutex() {
    static auto* m = new std::mutex();
    return *m;
}

std::mutex& renderer_load_mutex() {
    static auto* m = new std::mutex();
    return *m;
}

std::string& clipboard_storage() {
    static auto* s = new std::string();
    return *s;
}

bool g_initialized = false;
GLFWmonitor g_primary_monitor = {"ModdyAndroidDisplay", {1280, 720, 8, 8, 8, 60}};
GLFWmonitor* g_monitor_list[1] = {&g_primary_monitor};
GLFWwindow* g_active_window = nullptr;
thread_local GLFWwindow* t_current_context = nullptr;
GLFWerrorfun g_error_cb = nullptr;
GLFWmonitorfun g_monitor_cb = nullptr;
GLFWjoystickfun g_joystick_cb = nullptr;
uint64_t g_timer_origin_ns = 0;
int g_hint_context_major = 3;
int g_hint_context_minor = 2;

using GlProcLookupFn = void* (*)(const char*);
using GlGetStringFn = const GLubyte* (*)(GLenum);

bool g_renderer_load_attempted = false;
void* g_renderer_local_handle = nullptr;
GlProcLookupFn g_renderer_get_proc_address = nullptr;
GlGetStringFn g_renderer_gl_get_string = nullptr;

/**
 * Lazily opens libgl4es_114.so (or configured OpenGL ES translator) with RTLD_LOCAL | RTLD_NOW
 * strictly on Minecraft's GLFW render thread after the game's EGL context is current and
 * LIBGL_ES / LIBGL_GL env vars are configured. Never uses RTLD_GLOBAL, preventing any symbol
 * collision with Android Compose/Skia HWUI RenderThread.
 */
void ensure_renderer_loaded_on_render_thread() {
    std::lock_guard<std::mutex> lock(renderer_load_mutex());
    if (g_renderer_load_attempted) return;
    g_renderer_load_attempted = true;

    const char* path = moddy_bridge_get_renderer_path();
    if (path == nullptr || path[0] == '\0') {
        GLOGW("No deferred renderer library path registered; using raw EGL/GLES");
        return;
    }

    GLOGI("Loading OpenGL ES renderer lazily on game render thread (RTLD_LOCAL): %s", path);
    g_renderer_local_handle = dlopen(path, RTLD_LOCAL | RTLD_NOW);
    if (g_renderer_local_handle == nullptr) {
        const char* err = dlerror();
        GLOGE("dlopen(%s, RTLD_LOCAL) failed on render thread: %s", path, err ? err : "unknown");
        std::string msg = std::string("[GLFW-ANDROID] Failed to load renderer on render thread: ") + (err ? err : "unknown");
        moddy_bridge_emit_log(msg.c_str());
        return;
    }

    g_renderer_get_proc_address = reinterpret_cast<GlProcLookupFn>(
        dlsym(g_renderer_local_handle, "gl4es_GetProcAddress")
    );
    if (g_renderer_get_proc_address == nullptr) {
        g_renderer_get_proc_address = reinterpret_cast<GlProcLookupFn>(
            dlsym(g_renderer_local_handle, "gl4es_glXGetProcAddress")
        );
    }
    if (g_renderer_get_proc_address == nullptr) {
        g_renderer_get_proc_address = reinterpret_cast<GlProcLookupFn>(
            dlsym(g_renderer_local_handle, "glXGetProcAddress")
        );
    }
    g_renderer_gl_get_string = reinterpret_cast<GlGetStringFn>(
        dlsym(g_renderer_local_handle, "glGetString")
    );

    GLOGI(
        "Renderer loaded on render thread (handle=%p, getProc=%p)",
        g_renderer_local_handle,
        reinterpret_cast<void*>(g_renderer_get_proc_address)
    );
    moddy_bridge_emit_log("[GLFW-ANDROID] OpenGL ES renderer initialized on game render thread (RTLD_LOCAL)");
}

uint64_t monotonic_ns() {
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return static_cast<uint64_t>(ts.tv_sec) * 1000000000ULL + static_cast<uint64_t>(ts.tv_nsec);
}

void update_monitor_dimensions() {
    int32_t w = moddy_bridge_get_surface_width();
    int32_t h = moddy_bridge_get_surface_height();
    if (w > 0 && h > 0) {
        g_primary_monitor.mode.width = w;
        g_primary_monitor.mode.height = h;
    }
}

bool create_egl_for_window(GLFWwindow* win) {
    // Acquire a refcounted ANativeWindow so surfaceDestroyed cannot free it mid-EGL creation.
    ANativeWindow* nativeWin = nullptr;
    for (int attempt = 0; attempt < 100; ++attempt) {
        nativeWin = static_cast<ANativeWindow*>(moddy_bridge_acquire_native_window());
        if (nativeWin != nullptr) break;
        struct timespec ts{0, 20 * 1000 * 1000}; // 20 ms
        nanosleep(&ts, nullptr);
    }
    if (nativeWin == nullptr) {
        GLOGE("create_egl_for_window: ANativeWindow is null (SurfaceView not attached yet)");
        return false;
    }

    EGLDisplay display = eglGetDisplay(EGL_DEFAULT_DISPLAY);
    if (display == EGL_NO_DISPLAY) {
        GLOGE("eglGetDisplay failed");
        moddy_bridge_release_native_window(nativeWin);
        return false;
    }
    EGLint major = 0, minor = 0;
    if (!eglInitialize(display, &major, &minor)) {
        GLOGE("eglInitialize failed: 0x%x", eglGetError());
        moddy_bridge_release_native_window(nativeWin);
        return false;
    }
    GLOGI("EGL initialized %d.%d", major, minor);

    const EGLint configAttribs[] = {
        EGL_SURFACE_TYPE, EGL_WINDOW_BIT,
        EGL_RENDERABLE_TYPE, EGL_OPENGL_ES2_BIT,
        EGL_RED_SIZE, 8,
        EGL_GREEN_SIZE, 8,
        EGL_BLUE_SIZE, 8,
        EGL_ALPHA_SIZE, 8,
        EGL_DEPTH_SIZE, 24,
        EGL_STENCIL_SIZE, 8,
        EGL_NONE
    };
    EGLConfig config = nullptr;
    EGLint numConfigs = 0;
    if (!eglChooseConfig(display, configAttribs, &config, 1, &numConfigs) || numConfigs == 0) {
        const EGLint fallbackAttribs[] = {
            EGL_SURFACE_TYPE, EGL_WINDOW_BIT,
            EGL_RENDERABLE_TYPE, EGL_OPENGL_ES2_BIT,
            EGL_RED_SIZE, 8,
            EGL_GREEN_SIZE, 8,
            EGL_BLUE_SIZE, 8,
            EGL_DEPTH_SIZE, 16,
            EGL_NONE
        };
        if (!eglChooseConfig(display, fallbackAttribs, &config, 1, &numConfigs) || numConfigs == 0) {
            GLOGE("eglChooseConfig failed: 0x%x", eglGetError());
            moddy_bridge_release_native_window(nativeWin);
            return false;
        }
    }

    EGLint format = 0;
    if (eglGetConfigAttrib(display, config, EGL_NATIVE_VISUAL_ID, &format)) {
        ANativeWindow_setBuffersGeometry(nativeWin, 0, 0, format);
    }

    EGLSurface surface = eglCreateWindowSurface(display, config, nativeWin, nullptr);
    // EGL retains its own reference to nativeWin inside eglCreateWindowSurface; release ours now.
    moddy_bridge_release_native_window(nativeWin);
    if (surface == EGL_NO_SURFACE) {
        GLOGE("eglCreateWindowSurface failed: 0x%x", eglGetError());
        return false;
    }

    // Match EGL_CONTEXT_CLIENT_VERSION to LIBGL_ES (GL4ES uses LIBGL_ES=2 by default).
    const char* libglEsEnv = getenv("LIBGL_ES");
    const bool preferEs2 = (libglEsEnv != nullptr && strcmp(libglEsEnv, "2") == 0);
    const EGLint ctxAttribs2[] = {EGL_CONTEXT_CLIENT_VERSION, 2, EGL_NONE};
    const EGLint ctxAttribs3[] = {EGL_CONTEXT_CLIENT_VERSION, 3, EGL_NONE};
    EGLContext ctx = preferEs2
        ? eglCreateContext(display, config, EGL_NO_CONTEXT, ctxAttribs2)
        : eglCreateContext(display, config, EGL_NO_CONTEXT, ctxAttribs3);
    if (ctx == EGL_NO_CONTEXT) {
        ctx = preferEs2
            ? eglCreateContext(display, config, EGL_NO_CONTEXT, ctxAttribs3)
            : eglCreateContext(display, config, EGL_NO_CONTEXT, ctxAttribs2);
    }
    if (ctx == EGL_NO_CONTEXT) {
        GLOGE("eglCreateContext failed: 0x%x", eglGetError());
        eglDestroySurface(display, surface);
        return false;
    }

    win->eglDisplay = display;
    win->eglConfig = config;
    win->eglSurface = surface;
    win->eglContext = ctx;

    EGLint surfW = 0, surfH = 0;
    if (eglQuerySurface(display, surface, EGL_WIDTH, &surfW) &&
        eglQuerySurface(display, surface, EGL_HEIGHT, &surfH) &&
        surfW > 0 && surfH > 0) {
        win->width = surfW;
        win->height = surfH;
    }
    GLOGI("Created EGL WindowSurface & Context (%dx%d, preferEs2=%d)", win->width, win->height, preferEs2 ? 1 : 0);
    return true;
}

void recreate_egl_surface_if_needed(GLFWwindow* win) {
    if (win == nullptr || win->eglDisplay == EGL_NO_DISPLAY || win->eglConfig == nullptr) return;
    auto* nativeWin = static_cast<ANativeWindow*>(moddy_bridge_acquire_native_window());
    if (nativeWin == nullptr) return;

    eglMakeCurrent(win->eglDisplay, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
    if (win->eglSurface != EGL_NO_SURFACE) {
        eglDestroySurface(win->eglDisplay, win->eglSurface);
        win->eglSurface = EGL_NO_SURFACE;
    }
    EGLint format = 0;
    if (eglGetConfigAttrib(win->eglDisplay, win->eglConfig, EGL_NATIVE_VISUAL_ID, &format)) {
        ANativeWindow_setBuffersGeometry(nativeWin, 0, 0, format);
    }
    win->eglSurface = eglCreateWindowSurface(win->eglDisplay, win->eglConfig, nativeWin, nullptr);
    moddy_bridge_release_native_window(nativeWin);
    if (win->eglSurface != EGL_NO_SURFACE && win->eglContext != EGL_NO_CONTEXT) {
        eglMakeCurrent(win->eglDisplay, win->eglSurface, win->eglSurface, win->eglContext);
    }
}

} // namespace

extern "C" {

int glfwInit(void) {
    std::lock_guard<std::mutex> lock(glfw_mutex());
    g_initialized = true;
    g_timer_origin_ns = monotonic_ns();
    update_monitor_dimensions();
    GLOGI("glfwInit() ready (%dx%d)", g_primary_monitor.mode.width, g_primary_monitor.mode.height);
    return GLFW_TRUE;
}

void glfwTerminate(void) {
    std::lock_guard<std::mutex> lock(glfw_mutex());
    g_initialized = false;
    g_active_window = nullptr;
    t_current_context = nullptr;
}

void glfwInitHint(int /* hint */, int /* value */) {}

void glfwGetVersion(int* major, int* minor, int* rev) {
    if (major) *major = 3;
    if (minor) *minor = 3;
    if (rev) *rev = 8;
}

const char* glfwGetVersionString(void) {
    return "3.3.8 ModdyAndroid EGL";
}

int glfwGetError(const char** description) {
    if (description) *description = nullptr;
    return 0;
}

GLFWerrorfun glfwSetErrorCallback(GLFWerrorfun callback) {
    GLFWerrorfun prev = g_error_cb;
    g_error_cb = callback;
    return prev;
}

GLFWmonitor** glfwGetMonitors(int* count) {
    update_monitor_dimensions();
    if (count) *count = 1;
    return g_monitor_list;
}

GLFWmonitor* glfwGetPrimaryMonitor(void) {
    update_monitor_dimensions();
    return &g_primary_monitor;
}

void glfwGetMonitorPos(GLFWmonitor* /* monitor */, int* xpos, int* ypos) {
    if (xpos) *xpos = 0;
    if (ypos) *ypos = 0;
}

void glfwGetMonitorWorkarea(GLFWmonitor* /* monitor */, int* xpos, int* ypos, int* width, int* height) {
    update_monitor_dimensions();
    if (xpos) *xpos = 0;
    if (ypos) *ypos = 0;
    if (width) *width = g_primary_monitor.mode.width;
    if (height) *height = g_primary_monitor.mode.height;
}

void glfwGetMonitorPhysicalSize(GLFWmonitor* /* monitor */, int* widthMM, int* heightMM) {
    if (widthMM) *widthMM = 140;
    if (heightMM) *heightMM = 70;
}

void glfwGetMonitorContentScale(GLFWmonitor* /* monitor */, float* xscale, float* yscale) {
    if (xscale) *xscale = 1.0f;
    if (yscale) *yscale = 1.0f;
}

const char* glfwGetMonitorName(GLFWmonitor* monitor) {
    return monitor ? monitor->name : g_primary_monitor.name;
}

GLFWmonitorfun glfwSetMonitorCallback(GLFWmonitorfun callback) {
    GLFWmonitorfun prev = g_monitor_cb;
    g_monitor_cb = callback;
    return prev;
}

const GLFWvidmode* glfwGetVideoModes(GLFWmonitor* /* monitor */, int* count) {
    update_monitor_dimensions();
    if (count) *count = 1;
    return &g_primary_monitor.mode;
}

const GLFWvidmode* glfwGetVideoMode(GLFWmonitor* /* monitor */) {
    update_monitor_dimensions();
    return &g_primary_monitor.mode;
}

void glfwSetGamma(GLFWmonitor* /* monitor */, float /* gamma */) {}
const GLFWgammaramp* glfwGetGammaRamp(GLFWmonitor* /* monitor */) { return nullptr; }
void glfwSetGammaRamp(GLFWmonitor* /* monitor */, const GLFWgammaramp* /* ramp */) {}

void glfwDefaultWindowHints(void) {
    g_hint_context_major = 3;
    g_hint_context_minor = 2;
}

void glfwWindowHint(int hint, int value) {
    if (hint == GLFW_CONTEXT_VERSION_MAJOR) g_hint_context_major = value;
    if (hint == GLFW_CONTEXT_VERSION_MINOR) g_hint_context_minor = value;
}

void glfwWindowHintString(int /* hint */, const char* /* value */) {}

GLFWwindow* glfwCreateWindow(int width, int height, const char* title, GLFWmonitor* /* monitor */, GLFWwindow* /* share */) {
    std::lock_guard<std::mutex> lock(glfw_mutex());
    update_monitor_dimensions();
    auto* win = new GLFWwindow();
    const int32_t surfW = moddy_bridge_get_surface_width();
    const int32_t surfH = moddy_bridge_get_surface_height();
    win->width = surfW > 0 ? surfW : (width > 0 ? width : 1280);
    win->height = surfH > 0 ? surfH : (height > 0 ? height : 720);
    win->cursorX = win->width * 0.5;
    win->cursorY = win->height * 0.5;
    win->contextMajor = g_hint_context_major;
    win->contextMinor = g_hint_context_minor;
    win->title = title ? title : "Minecraft";

    if (!create_egl_for_window(win)) {
        GLOGE("glfwCreateWindow failed to initialize EGL");
        delete win;
        return nullptr;
    }

    g_active_window = win;
    moddy_bridge_emit_log("[GLFW-ANDROID] Window & EGL context created successfully");
    return win;
}

void glfwDestroyWindow(GLFWwindow* window) {
    if (!window) return;
    std::lock_guard<std::mutex> lock(glfw_mutex());
    if (window->eglDisplay != EGL_NO_DISPLAY) {
        eglMakeCurrent(window->eglDisplay, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
        if (window->eglSurface != EGL_NO_SURFACE) eglDestroySurface(window->eglDisplay, window->eglSurface);
        if (window->eglContext != EGL_NO_CONTEXT) eglDestroyContext(window->eglDisplay, window->eglContext);
    }
    if (g_active_window == window) g_active_window = nullptr;
    if (t_current_context == window) t_current_context = nullptr;
    delete window;
}

int glfwWindowShouldClose(GLFWwindow* window) { return window ? window->shouldClose : GLFW_TRUE; }
void glfwSetWindowShouldClose(GLFWwindow* window, int value) { if (window) window->shouldClose = value; }
void glfwSetWindowTitle(GLFWwindow* window, const char* title) { if (window && title) window->title = title; }
void glfwSetWindowIcon(GLFWwindow* /* window */, int /* count */, const GLFWimage* /* images */) {}
void glfwGetWindowPos(GLFWwindow* /* window */, int* xpos, int* ypos) { if (xpos) *xpos = 0; if (ypos) *ypos = 0; }
void glfwSetWindowPos(GLFWwindow* /* window */, int /* xpos */, int /* ypos */) {}

void glfwGetWindowSize(GLFWwindow* window, int* width, int* height) {
    const int w = window ? window->width : g_primary_monitor.mode.width;
    const int h = window ? window->height : g_primary_monitor.mode.height;
    if (width) *width = w;
    if (height) *height = h;
}

void glfwSetWindowSizeLimits(GLFWwindow* /* window */, int /* minw */, int /* minh */, int /* maxw */, int /* maxh */) {}
void glfwSetWindowAspectRatio(GLFWwindow* /* window */, int /* numer */, int /* denom */) {}

void glfwSetWindowSize(GLFWwindow* window, int width, int height) {
    if (!window || width <= 0 || height <= 0) return;
    window->width = width;
    window->height = height;
}

void glfwGetFramebufferSize(GLFWwindow* window, int* width, int* height) {
    glfwGetWindowSize(window, width, height);
}

void glfwGetWindowFrameSize(GLFWwindow* /* window */, int* left, int* top, int* right, int* bottom) {
    if (left) *left = 0;
    if (top) *top = 0;
    if (right) *right = 0;
    if (bottom) *bottom = 0;
}

void glfwGetWindowContentScale(GLFWwindow* /* window */, float* xscale, float* yscale) {
    if (xscale) *xscale = 1.0f;
    if (yscale) *yscale = 1.0f;
}

float glfwGetWindowOpacity(GLFWwindow* /* window */) { return 1.0f; }
void glfwSetWindowOpacity(GLFWwindow* /* window */, float /* opacity */) {}
void glfwIconifyWindow(GLFWwindow* /* window */) {}
void glfwRestoreWindow(GLFWwindow* /* window */) {}
void glfwMaximizeWindow(GLFWwindow* /* window */) {}
void glfwShowWindow(GLFWwindow* window) { if (window) window->visible = GLFW_TRUE; }
void glfwHideWindow(GLFWwindow* window) { if (window) window->visible = GLFW_FALSE; }
void glfwFocusWindow(GLFWwindow* window) { if (window) window->focused = GLFW_TRUE; }
void glfwRequestWindowAttention(GLFWwindow* /* window */) {}
GLFWmonitor* glfwGetWindowMonitor(GLFWwindow* /* window */) { return &g_primary_monitor; }
void glfwSetWindowMonitor(GLFWwindow* /* window */, GLFWmonitor* /* monitor */, int /* xpos */, int /* ypos */, int /* width */, int /* height */, int /* refreshRate */) {}

int glfwGetWindowAttrib(GLFWwindow* window, int attrib) {
    if (!window) return 0;
    switch (attrib) {
        case GLFW_FOCUSED: return window->focused;
        case GLFW_VISIBLE: return window->visible;
        case GLFW_RESIZABLE: return GLFW_TRUE;
        case GLFW_DECORATED: return GLFW_FALSE;
        case GLFW_CONTEXT_VERSION_MAJOR: return window->contextMajor;
        case GLFW_CONTEXT_VERSION_MINOR: return window->contextMinor;
        default: return 0;
    }
}

void glfwSetWindowAttrib(GLFWwindow* /* window */, int /* attrib */, int /* value */) {}
void glfwSetWindowUserPointer(GLFWwindow* window, void* pointer) { if (window) window->userPointer = pointer; }
void* glfwGetWindowUserPointer(GLFWwindow* window) { return window ? window->userPointer : nullptr; }

void glfwMakeContextCurrent(GLFWwindow* window) {
    t_current_context = window;
    if (window && window->eglDisplay != EGL_NO_DISPLAY && window->eglSurface != EGL_NO_SURFACE && window->eglContext != EGL_NO_CONTEXT) {
        if (!eglMakeCurrent(window->eglDisplay, window->eglSurface, window->eglSurface, window->eglContext)) {
            GLOGW("eglMakeCurrent failed: 0x%x", eglGetError());
        } else {
            // Load libgl4es_114.so strictly on the game render thread with RTLD_LOCAL now that
            // our game EGL context is current and LIBGL_ES / LIBGL_GL env vars are active.
            ensure_renderer_loaded_on_render_thread();
        }
    } else if (window == nullptr) {
        GLFWwindow* active = g_active_window;
        if (active && active->eglDisplay != EGL_NO_DISPLAY) {
            eglMakeCurrent(active->eglDisplay, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
        }
    }
}

GLFWwindow* glfwGetCurrentContext(void) { return t_current_context; }

void glfwSwapBuffers(GLFWwindow* window) {
    if (!window || window->eglDisplay == EGL_NO_DISPLAY || window->eglSurface == EGL_NO_SURFACE) return;
    if (!eglSwapBuffers(window->eglDisplay, window->eglSurface)) {
        EGLint err = eglGetError();
        if (err == EGL_BAD_SURFACE || err == EGL_CONTEXT_LOST) {
            std::lock_guard<std::mutex> lock(glfw_mutex());
            recreate_egl_surface_if_needed(window);
        }
    }
}

void glfwSwapInterval(int interval) {
    GLFWwindow* win = t_current_context ? t_current_context : g_active_window;
    if (win && win->eglDisplay != EGL_NO_DISPLAY) {
        eglSwapInterval(win->eglDisplay, interval);
    }
}

int glfwExtensionSupported(const char* extension) {
    if (!extension) return GLFW_FALSE;
    ensure_renderer_loaded_on_render_thread();
    const GLubyte* rawExts = g_renderer_gl_get_string
        ? g_renderer_gl_get_string(GL_EXTENSIONS)
        : glGetString(GL_EXTENSIONS);
    const char* exts = reinterpret_cast<const char*>(rawExts);
    if (!exts) return GLFW_FALSE;
    return strstr(exts, extension) != nullptr ? GLFW_TRUE : GLFW_FALSE;
}

GLFWglproc glfwGetProcAddress(const char* procname) {
    if (!procname || procname[0] == '\0') return nullptr;
    ensure_renderer_loaded_on_render_thread();
    if (g_renderer_get_proc_address != nullptr) {
        void* sym = g_renderer_get_proc_address(procname);
        if (sym != nullptr) return reinterpret_cast<GLFWglproc>(sym);
    }
    if (g_renderer_local_handle != nullptr) {
        void* sym = dlsym(g_renderer_local_handle, procname);
        if (sym != nullptr) return reinterpret_cast<GLFWglproc>(sym);
    }
    auto eglSym = eglGetProcAddress(procname);
    if (eglSym != nullptr) return reinterpret_cast<GLFWglproc>(eglSym);
    void* globalSym = dlsym(RTLD_DEFAULT, procname);
    return reinterpret_cast<GLFWglproc>(globalSym);
}

void glfwPollEvents(void) {
    GLFWwindow* win = g_active_window;
    if (!win) return;

    ModdyInputEvent ev;
    while (moddy_bridge_poll_event(&ev)) {
        switch (ev.type) {
            case MODDY_EVENT_KEY: {
                if (ev.code >= 0 && ev.code <= GLFW_KEY_LAST) {
                    win->keys[ev.code] = static_cast<uint8_t>(ev.action);
                }
                if (win->keyCb) {
                    win->keyCb(win, ev.code, static_cast<int>(ev.x), ev.action, ev.mods);
                }
                break;
            }
            case MODDY_EVENT_CHAR: {
                if (win->charCb) win->charCb(win, static_cast<unsigned int>(ev.code));
                if (win->charModsCb) win->charModsCb(win, static_cast<unsigned int>(ev.code), ev.mods);
                break;
            }
            case MODDY_EVENT_MOUSE_BUTTON: {
                if (ev.code >= 0 && ev.code <= GLFW_MOUSE_BUTTON_LAST) {
                    win->mouseButtons[ev.code] = static_cast<uint8_t>(ev.action);
                }
                if (win->mouseButtonCb) {
                    win->mouseButtonCb(win, ev.code, ev.action, ev.mods);
                }
                break;
            }
            case MODDY_EVENT_CURSOR_POS: {
                win->cursorX = ev.x;
                win->cursorY = ev.y;
                if (win->cursorPosCb) {
                    win->cursorPosCb(win, win->cursorX, win->cursorY);
                }
                break;
            }
            case MODDY_EVENT_CURSOR_DELTA: {
                win->cursorX += ev.x;
                win->cursorY += ev.y;
                if (win->cursorPosCb) {
                    win->cursorPosCb(win, win->cursorX, win->cursorY);
                }
                break;
            }
            case MODDY_EVENT_SCROLL: {
                if (win->scrollCb) {
                    win->scrollCb(win, ev.x, ev.y);
                }
                break;
            }
            case MODDY_EVENT_SURFACE_RECREATED: {
                {
                    std::lock_guard<std::mutex> lock(glfw_mutex());
                    recreate_egl_surface_if_needed(win);
                }
                [[fallthrough]];
            }
            case MODDY_EVENT_SURFACE_RESIZE: {
                if (ev.code > 0 && ev.action > 0) {
                    win->width = ev.code;
                    win->height = ev.action;
                    g_primary_monitor.mode.width = ev.code;
                    g_primary_monitor.mode.height = ev.action;
                    if (win->sizeCb) win->sizeCb(win, win->width, win->height);
                    if (win->fbSizeCb) win->fbSizeCb(win, win->width, win->height);
                }
                break;
            }
            default:
                break;
        }
    }
}

void glfwWaitEvents(void) { glfwPollEvents(); }
void glfwWaitEventsTimeout(double /* timeout */) { glfwPollEvents(); }
void glfwPostEmptyEvent(void) {}

int glfwGetInputMode(GLFWwindow* window, int mode) {
    if (!window) return 0;
    switch (mode) {
        case GLFW_CURSOR: return window->cursorMode;
        case GLFW_STICKY_KEYS: return window->stickyKeys;
        case GLFW_STICKY_MOUSE_BUTTONS: return window->stickyMouseButtons;
        case GLFW_LOCK_KEY_MODS: return window->lockKeyMods;
        case GLFW_RAW_MOUSE_MOTION: return window->rawMouseMotion;
        default: return 0;
    }
}

void glfwSetInputMode(GLFWwindow* window, int mode, int value) {
    if (!window) return;
    switch (mode) {
        case GLFW_CURSOR:
            window->cursorMode = value;
            moddy_bridge_set_cursor_grabbed(value == GLFW_CURSOR_DISABLED ? 1 : 0);
            break;
        case GLFW_STICKY_KEYS: window->stickyKeys = value; break;
        case GLFW_STICKY_MOUSE_BUTTONS: window->stickyMouseButtons = value; break;
        case GLFW_LOCK_KEY_MODS: window->lockKeyMods = value; break;
        case GLFW_RAW_MOUSE_MOTION: window->rawMouseMotion = value; break;
        default: break;
    }
}

int glfwRawMouseMotionSupported(void) { return GLFW_TRUE; }
const char* glfwGetKeyName(int /* key */, int /* scancode */) { return nullptr; }
int glfwGetKeyScancode(int key) { return key; }

int glfwGetKey(GLFWwindow* window, int key) {
    if (!window || key < 0 || key > GLFW_KEY_LAST) return GLFW_RELEASE;
    return window->keys[key];
}

int glfwGetMouseButton(GLFWwindow* window, int button) {
    if (!window || button < 0 || button > GLFW_MOUSE_BUTTON_LAST) return GLFW_RELEASE;
    return window->mouseButtons[button];
}

void glfwGetCursorPos(GLFWwindow* window, double* xpos, double* ypos) {
    if (xpos) *xpos = window ? window->cursorX : 0.0;
    if (ypos) *ypos = window ? window->cursorY : 0.0;
}

void glfwSetCursorPos(GLFWwindow* window, double xpos, double ypos) {
    if (!window) return;
    window->cursorX = xpos;
    window->cursorY = ypos;
}

GLFWcursor* glfwCreateCursor(const GLFWimage* /* image */, int /* xhot */, int /* yhot */) { return new GLFWcursor{0}; }
GLFWcursor* glfwCreateStandardCursor(int shape) { return new GLFWcursor{shape}; }
void glfwDestroyCursor(GLFWcursor* cursor) { delete cursor; }
void glfwSetCursor(GLFWwindow* /* window */, GLFWcursor* /* cursor */) {}

void glfwSetClipboardString(GLFWwindow* /* window */, const char* string) {
    clipboard_storage() = string ? string : "";
}

const char* glfwGetClipboardString(GLFWwindow* /* window */) {
    return clipboard_storage().c_str();
}

double glfwGetTime(void) {
    uint64_t now = monotonic_ns();
    if (g_timer_origin_ns == 0) g_timer_origin_ns = now;
    return static_cast<double>(now - g_timer_origin_ns) / 1e9;
}

void glfwSetTime(double time) {
    uint64_t now = monotonic_ns();
    g_timer_origin_ns = now - static_cast<uint64_t>(time * 1e9);
}

uint64_t glfwGetTimerValue(void) { return monotonic_ns(); }
uint64_t glfwGetTimerFrequency(void) { return 1000000000ULL; }

GLFWwindowposfun glfwSetWindowPosCallback(GLFWwindow* w, GLFWwindowposfun cb) { auto p = w ? w->posCb : nullptr; if (w) w->posCb = cb; return p; }
GLFWwindowsizefun glfwSetWindowSizeCallback(GLFWwindow* w, GLFWwindowsizefun cb) { auto p = w ? w->sizeCb : nullptr; if (w) w->sizeCb = cb; return p; }
GLFWwindowclosefun glfwSetWindowCloseCallback(GLFWwindow* w, GLFWwindowclosefun cb) { auto p = w ? w->closeCb : nullptr; if (w) w->closeCb = cb; return p; }
GLFWwindowrefreshfun glfwSetWindowRefreshCallback(GLFWwindow* w, GLFWwindowrefreshfun cb) { auto p = w ? w->refreshCb : nullptr; if (w) w->refreshCb = cb; return p; }
GLFWwindowfocusfun glfwSetWindowFocusCallback(GLFWwindow* w, GLFWwindowfocusfun cb) { auto p = w ? w->focusCb : nullptr; if (w) w->focusCb = cb; return p; }
GLFWwindowiconifyfun glfwSetWindowIconifyCallback(GLFWwindow* w, GLFWwindowiconifyfun cb) { auto p = w ? w->iconifyCb : nullptr; if (w) w->iconifyCb = cb; return p; }
GLFWwindowmaximizefun glfwSetWindowMaximizeCallback(GLFWwindow* w, GLFWwindowmaximizefun cb) { auto p = w ? w->maximizeCb : nullptr; if (w) w->maximizeCb = cb; return p; }
GLFWframebuffersizefun glfwSetFramebufferSizeCallback(GLFWwindow* w, GLFWframebuffersizefun cb) { auto p = w ? w->fbSizeCb : nullptr; if (w) w->fbSizeCb = cb; return p; }
GLFWwindowcontentscalefun glfwSetWindowContentScaleCallback(GLFWwindow* w, GLFWwindowcontentscalefun cb) { auto p = w ? w->contentScaleCb : nullptr; if (w) w->contentScaleCb = cb; return p; }
GLFWkeyfun glfwSetKeyCallback(GLFWwindow* w, GLFWkeyfun cb) { auto p = w ? w->keyCb : nullptr; if (w) w->keyCb = cb; return p; }
GLFWcharfun glfwSetCharCallback(GLFWwindow* w, GLFWcharfun cb) { auto p = w ? w->charCb : nullptr; if (w) w->charCb = cb; return p; }
GLFWcharmodsfun glfwSetCharModsCallback(GLFWwindow* w, GLFWcharmodsfun cb) { auto p = w ? w->charModsCb : nullptr; if (w) w->charModsCb = cb; return p; }
GLFWmousebuttonfun glfwSetMouseButtonCallback(GLFWwindow* w, GLFWmousebuttonfun cb) { auto p = w ? w->mouseButtonCb : nullptr; if (w) w->mouseButtonCb = cb; return p; }
GLFWcursorposfun glfwSetCursorPosCallback(GLFWwindow* w, GLFWcursorposfun cb) { auto p = w ? w->cursorPosCb : nullptr; if (w) w->cursorPosCb = cb; return p; }
GLFWcursorenterfun glfwSetCursorEnterCallback(GLFWwindow* w, GLFWcursorenterfun cb) { auto p = w ? w->cursorEnterCb : nullptr; if (w) w->cursorEnterCb = cb; return p; }
GLFWscrollfun glfwSetScrollCallback(GLFWwindow* w, GLFWscrollfun cb) { auto p = w ? w->scrollCb : nullptr; if (w) w->scrollCb = cb; return p; }
GLFWdropfun glfwSetDropCallback(GLFWwindow* w, GLFWdropfun cb) { auto p = w ? w->dropCb : nullptr; if (w) w->dropCb = cb; return p; }
GLFWjoystickfun glfwSetJoystickCallback(GLFWjoystickfun cb) { auto p = g_joystick_cb; g_joystick_cb = cb; return p; }

int glfwJoystickPresent(int /* jid */) { return GLFW_FALSE; }
const float* glfwGetJoystickAxes(int /* jid */, int* count) { if (count) *count = 0; return nullptr; }
const unsigned char* glfwGetJoystickButtons(int /* jid */, int* count) { if (count) *count = 0; return nullptr; }
const unsigned char* glfwGetJoystickHats(int /* jid */, int* count) { if (count) *count = 0; return nullptr; }
const char* glfwGetJoystickName(int /* jid */) { return nullptr; }
const char* glfwGetJoystickGUID(int /* jid */) { return nullptr; }
int glfwJoystickIsGamepad(int /* jid */) { return GLFW_FALSE; }
int glfwUpdateGamepadMappings(const char* /* string */) { return GLFW_TRUE; }
const char* glfwGetGamepadName(int /* jid */) { return nullptr; }
int glfwGetGamepadState(int /* jid */, GLFWgamepadstate* /* state */) { return GLFW_FALSE; }
int glfwVulkanSupported(void) { return GLFW_FALSE; }
const char** glfwGetRequiredInstanceExtensions(uint32_t* count) { if (count) *count = 0; return nullptr; }

} // extern "C"
