#include "glfw_bridge.h"
#include "gl_bridge.h"

#include <android/log.h>
#include <atomic>
#include <chrono>
#include <cstring>
#include <deque>
#include <mutex>
#include <string>

#define LOG_TAG "ModdyGLFW"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

namespace {

struct GLFWwindow {
    int width = 1280;
    int height = 720;
    std::string title;
    std::atomic<bool> should_close{false};
    int cursor_mode = 0x00034001; // GLFW_CURSOR_NORMAL
    double cursor_x = 0.0;
    double cursor_y = 0.0;
};

struct GLFWmonitor {
    const char* name = "Android Display";
};

struct GLFWvidmode {
    int width;
    int height;
    int redBits;
    int greenBits;
    int blueBits;
    int refreshRate;
};

using GLFWerrorfun = void (*)(int, const char*);
using GLFWkeyfun = void (*)(GLFWwindow*, int, int, int, int);
using GLFWcharfun = void (*)(GLFWwindow*, unsigned int);
using GLFWcursorposfun = void (*)(GLFWwindow*, double, double);
using GLFWmousebuttonfun = void (*)(GLFWwindow*, int, int, int);
using GLFWscrollfun = void (*)(GLFWwindow*, double, double);
using GLFWframebuffersizefun = void (*)(GLFWwindow*, int, int);
using GLFWwindowsizefun = void (*)(GLFWwindow*, int, int);
using GLFWwindowfocusfun = void (*)(GLFWwindow*, int);
using GLFWwindowclosefun = void (*)(GLFWwindow*);

enum class InputEventType {
    KEY,
    CHAR,
    CURSOR_POS,
    MOUSE_BUTTON,
    SCROLL,
    RESIZE,
};

struct InputEvent {
    InputEventType type;
    int i1 = 0;
    int i2 = 0;
    int i3 = 0;
    int i4 = 0;
    unsigned int u1 = 0;
    double d1 = 0.0;
    double d2 = 0.0;
};

std::mutex g_glfw_mutex;
std::deque<InputEvent> g_event_queue;
GLFWwindow g_primary_window;
GLFWmonitor g_primary_monitor;
GLFWvidmode g_vidmode{1280, 720, 8, 8, 8, 60};
bool g_initialized = false;
auto g_start_time = std::chrono::steady_clock::now();

GLFWerrorfun g_error_cb = nullptr;
GLFWkeyfun g_key_cb = nullptr;
GLFWcharfun g_char_cb = nullptr;
GLFWcursorposfun g_cursor_pos_cb = nullptr;
GLFWmousebuttonfun g_mouse_button_cb = nullptr;
GLFWscrollfun g_scroll_cb = nullptr;
GLFWframebuffersizefun g_fb_size_cb = nullptr;
GLFWwindowsizefun g_win_size_cb = nullptr;
GLFWwindowfocusfun g_focus_cb = nullptr;
GLFWwindowclosefun g_close_cb = nullptr;

int g_key_states[512] = {0};
int g_mouse_states[16] = {0};

void push_event(const InputEvent& ev) {
    std::lock_guard<std::mutex> lock(g_glfw_mutex);
    if (g_event_queue.size() >= 1024) {
        g_event_queue.pop_front();
    }
    g_event_queue.push_back(ev);
}

} // namespace

extern "C" {

void moddy_glfw_push_key(int key, int scancode, int action, int mods) {
    if (key >= 0 && key < 512) g_key_states[key] = action;
    InputEvent ev{};
    ev.type = InputEventType::KEY;
    ev.i1 = key;
    ev.i2 = scancode;
    ev.i3 = action;
    ev.i4 = mods;
    push_event(ev);
}

void moddy_glfw_push_char(unsigned int codepoint) {
    InputEvent ev{};
    ev.type = InputEventType::CHAR;
    ev.u1 = codepoint;
    push_event(ev);
}

void moddy_glfw_push_cursor_pos(double xpos, double ypos) {
    g_primary_window.cursor_x = xpos;
    g_primary_window.cursor_y = ypos;
    InputEvent ev{};
    ev.type = InputEventType::CURSOR_POS;
    ev.d1 = xpos;
    ev.d2 = ypos;
    push_event(ev);
}

void moddy_glfw_push_mouse_button(int button, int action, int mods) {
    if (button >= 0 && button < 16) g_mouse_states[button] = action;
    InputEvent ev{};
    ev.type = InputEventType::MOUSE_BUTTON;
    ev.i1 = button;
    ev.i2 = action;
    ev.i3 = mods;
    push_event(ev);
}

void moddy_glfw_push_scroll(double xoffset, double yoffset) {
    InputEvent ev{};
    ev.type = InputEventType::SCROLL;
    ev.d1 = xoffset;
    ev.d2 = yoffset;
    push_event(ev);
}

void moddy_glfw_push_resize(int width, int height) {
    g_primary_window.width = width;
    g_primary_window.height = height;
    g_vidmode.width = width;
    g_vidmode.height = height;
    InputEvent ev{};
    ev.type = InputEventType::RESIZE;
    ev.i1 = width;
    ev.i2 = height;
    push_event(ev);
}

void moddy_glfw_request_close() {
    g_primary_window.should_close.store(true);
}

// ---- Standard LWJGL3 GLFW C ABI symbols ----

int glfwInit(void) {
    g_initialized = true;
    g_start_time = std::chrono::steady_clock::now();
    g_primary_window.should_close.store(false);
    int32_t w = 1280, h = 720;
    gl_bridge_get_size(&w, &h);
    g_primary_window.width = w;
    g_primary_window.height = h;
    g_vidmode.width = w;
    g_vidmode.height = h;
    LOGI("glfwInit() -> Android surface %dx%d", w, h);
    return 1;
}

void glfwTerminate(void) {
    g_initialized = false;
    gl_bridge_make_current(false);
    LOGI("glfwTerminate()");
}

void glfwGetVersion(int* major, int* minor, int* rev) {
    if (major) *major = 3;
    if (minor) *minor = 4;
    if (rev) *rev = 0;
}

const char* glfwGetVersionString(void) {
    return "3.4.0 ModdyLauncher Android EGL/NDK Bridge";
}

int glfwGetError(const char** description) {
    if (description) *description = nullptr;
    return 0;
}

GLFWerrorfun glfwSetErrorCallback(GLFWerrorfun cb) {
    GLFWerrorfun prev = g_error_cb;
    g_error_cb = cb;
    return prev;
}

void glfwDefaultWindowHints(void) {}
void glfwWindowHint(int, int) {}
void glfwWindowHintString(int, const char*) {}

GLFWwindow* glfwCreateWindow(int width, int height, const char* title, GLFWmonitor*, GLFWwindow*) {
    int32_t sw = width, sh = height;
    gl_bridge_get_size(&sw, &sh);
    g_primary_window.width = sw > 0 ? sw : width;
    g_primary_window.height = sh > 0 ? sh : height;
    g_primary_window.title = title ? title : "Minecraft";
    g_primary_window.should_close.store(false);
    LOGI("glfwCreateWindow('%s', %dx%d)", g_primary_window.title.c_str(), g_primary_window.width, g_primary_window.height);
    return &g_primary_window;
}

void glfwDestroyWindow(GLFWwindow*) {
    gl_bridge_make_current(false);
}

int glfwWindowShouldClose(GLFWwindow* window) {
    return (window ? window : &g_primary_window)->should_close.load() ? 1 : 0;
}

void glfwSetWindowShouldClose(GLFWwindow* window, int value) {
    (window ? window : &g_primary_window)->should_close.store(value != 0);
}

void glfwSetWindowTitle(GLFWwindow* window, const char* title) {
    if (window && title) window->title = title;
}

void glfwGetWindowSize(GLFWwindow* window, int* width, int* height) {
    GLFWwindow* w = window ? window : &g_primary_window;
    if (width) *width = w->width;
    if (height) *height = w->height;
}

void glfwGetFramebufferSize(GLFWwindow* window, int* width, int* height) {
    glfwGetWindowSize(window, width, height);
}

void glfwSetWindowSize(GLFWwindow*, int, int) {}
void glfwSetWindowPos(GLFWwindow*, int, int) {}
void glfwGetWindowPos(GLFWwindow*, int* xpos, int* ypos) {
    if (xpos) *xpos = 0;
    if (ypos) *ypos = 0;
}
void glfwShowWindow(GLFWwindow*) {}
void glfwHideWindow(GLFWwindow*) {}
void glfwFocusWindow(GLFWwindow*) {}

void glfwMakeContextCurrent(GLFWwindow* window) {
    gl_bridge_make_current(window != nullptr);
}

GLFWwindow* glfwGetCurrentContext(void) {
    return &g_primary_window;
}

void glfwSwapBuffers(GLFWwindow*) {
    gl_bridge_swap_buffers();
}

void glfwSwapInterval(int interval) {
    gl_bridge_swap_interval(interval);
}

void* glfwGetProcAddress(const char* procname) {
    return gl_bridge_get_proc_address(procname);
}

void glfwPollEvents(void) {
    std::deque<InputEvent> local;
    {
        std::lock_guard<std::mutex> lock(g_glfw_mutex);
        local.swap(g_event_queue);
    }
    for (const auto& ev : local) {
        switch (ev.type) {
            case InputEventType::KEY:
                if (g_key_cb) g_key_cb(&g_primary_window, ev.i1, ev.i2, ev.i3, ev.i4);
                break;
            case InputEventType::CHAR:
                if (g_char_cb) g_char_cb(&g_primary_window, ev.u1);
                break;
            case InputEventType::CURSOR_POS:
                if (g_cursor_pos_cb) g_cursor_pos_cb(&g_primary_window, ev.d1, ev.d2);
                break;
            case InputEventType::MOUSE_BUTTON:
                if (g_mouse_button_cb) g_mouse_button_cb(&g_primary_window, ev.i1, ev.i2, ev.i3);
                break;
            case InputEventType::SCROLL:
                if (g_scroll_cb) g_scroll_cb(&g_primary_window, ev.d1, ev.d2);
                break;
            case InputEventType::RESIZE:
                if (g_fb_size_cb) g_fb_size_cb(&g_primary_window, ev.i1, ev.i2);
                if (g_win_size_cb) g_win_size_cb(&g_primary_window, ev.i1, ev.i2);
                break;
        }
    }
}

void glfwWaitEvents(void) {
    glfwPollEvents();
}

void glfwWaitEventsTimeout(double) {
    glfwPollEvents();
}

double glfwGetTime(void) {
    auto now = std::chrono::steady_clock::now();
    return std::chrono::duration<double>(now - g_start_time).count();
}

void glfwSetTime(double) {}

int glfwGetKey(GLFWwindow*, int key) {
    return (key >= 0 && key < 512) ? g_key_states[key] : 0;
}

int glfwGetMouseButton(GLFWwindow*, int button) {
    return (button >= 0 && button < 16) ? g_mouse_states[button] : 0;
}

void glfwGetCursorPos(GLFWwindow* window, double* xpos, double* ypos) {
    GLFWwindow* w = window ? window : &g_primary_window;
    if (xpos) *xpos = w->cursor_x;
    if (ypos) *ypos = w->cursor_y;
}

void glfwSetCursorPos(GLFWwindow* window, double xpos, double ypos) {
    GLFWwindow* w = window ? window : &g_primary_window;
    w->cursor_x = xpos;
    w->cursor_y = ypos;
}

void glfwSetInputMode(GLFWwindow* window, int mode, int value) {
    if (window && mode == 0x00033001) { // GLFW_CURSOR
        window->cursor_mode = value;
    }
}

int glfwGetInputMode(GLFWwindow* window, int mode) {
    if (window && mode == 0x00033001) return window->cursor_mode;
    return 0;
}

GLFWkeyfun glfwSetKeyCallback(GLFWwindow*, GLFWkeyfun cb) {
    auto prev = g_key_cb; g_key_cb = cb; return prev;
}
GLFWcharfun glfwSetCharCallback(GLFWwindow*, GLFWcharfun cb) {
    auto prev = g_char_cb; g_char_cb = cb; return prev;
}
GLFWcursorposfun glfwSetCursorPosCallback(GLFWwindow*, GLFWcursorposfun cb) {
    auto prev = g_cursor_pos_cb; g_cursor_pos_cb = cb; return prev;
}
GLFWmousebuttonfun glfwSetMouseButtonCallback(GLFWwindow*, GLFWmousebuttonfun cb) {
    auto prev = g_mouse_button_cb; g_mouse_button_cb = cb; return prev;
}
GLFWscrollfun glfwSetScrollCallback(GLFWwindow*, GLFWscrollfun cb) {
    auto prev = g_scroll_cb; g_scroll_cb = cb; return prev;
}
GLFWframebuffersizefun glfwSetFramebufferSizeCallback(GLFWwindow*, GLFWframebuffersizefun cb) {
    auto prev = g_fb_size_cb; g_fb_size_cb = cb; return prev;
}
GLFWwindowsizefun glfwSetWindowSizeCallback(GLFWwindow*, GLFWwindowsizefun cb) {
    auto prev = g_win_size_cb; g_win_size_cb = cb; return prev;
}
GLFWwindowfocusfun glfwSetWindowFocusCallback(GLFWwindow*, GLFWwindowfocusfun cb) {
    auto prev = g_focus_cb; g_focus_cb = cb; return prev;
}
GLFWwindowclosefun glfwSetWindowCloseCallback(GLFWwindow*, GLFWwindowclosefun cb) {
    auto prev = g_close_cb; g_close_cb = cb; return prev;
}

GLFWmonitor* glfwGetPrimaryMonitor(void) {
    return &g_primary_monitor;
}

GLFWmonitor** glfwGetMonitors(int* count) {
    static GLFWmonitor* monitors[1] = {&g_primary_monitor};
    if (count) *count = 1;
    return monitors;
}

const GLFWvidmode* glfwGetVideoMode(GLFWmonitor*) {
    return &g_vidmode;
}

const GLFWvidmode* glfwGetVideoModes(GLFWmonitor*, int* count) {
    if (count) *count = 1;
    return &g_vidmode;
}

int glfwRawMouseMotionSupported(void) {
    return 0;
}

} // extern "C"
