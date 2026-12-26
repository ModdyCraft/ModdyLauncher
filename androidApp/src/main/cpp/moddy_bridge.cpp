#include "moddy_bridge.h"

#include <android/log.h>
#include <android/native_window.h>
#include <android/native_window_jni.h>
#include <dlfcn.h>
#include <stdlib.h>
#include <string.h>

#include <atomic>
#include <mutex>
#include <queue>
#include <string>
#include <vector>

#define LOG_TAG "ModdyBridge"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

constexpr size_t kMaxQueuedEvents = 2048;

std::mutex g_window_mutex;
ANativeWindow* g_native_window = nullptr;
std::atomic<int32_t> g_surface_width{0};
std::atomic<int32_t> g_surface_height{0};

std::mutex g_event_mutex;
std::queue<ModdyInputEvent> g_event_queue;

void* g_renderer_handle = nullptr;

using JliLaunchFn = int (*)(
    int argc,
    char** argv,
    int jargc,
    const char** jargv,
    int appclassc,
    const char** appclassv,
    const char* fullversion,
    const char* dotversion,
    const char* pname,
    const char* lname,
    jboolean javaargs,
    jboolean cpwildcard,
    jboolean javaw,
    jint ergo
);

void enqueue_event(const ModdyInputEvent& event) {
    std::lock_guard<std::mutex> lock(g_event_mutex);
    if (g_event_queue.size() >= kMaxQueuedEvents) {
        g_event_queue.pop();
    }
    g_event_queue.push(event);
}

std::string jstring_to_utf8(JNIEnv* env, jstring value) {
    if (value == nullptr) return "";
    const char* chars = env->GetStringUTFChars(value, nullptr);
    if (chars == nullptr) return "";
    std::string result(chars);
    env->ReleaseStringUTFChars(value, chars);
    return result;
}

} // namespace

extern "C" {

void* moddy_bridge_get_native_window(void) {
    std::lock_guard<std::mutex> lock(g_window_mutex);
    return reinterpret_cast<void*>(g_native_window);
}

int32_t moddy_bridge_get_surface_width(void) {
    return g_surface_width.load(std::memory_order_relaxed);
}

int32_t moddy_bridge_get_surface_height(void) {
    return g_surface_height.load(std::memory_order_relaxed);
}

int32_t moddy_bridge_poll_event(ModdyInputEvent* out_event) {
    if (out_event == nullptr) return 0;
    std::lock_guard<std::mutex> lock(g_event_mutex);
    if (g_event_queue.empty()) return 0;
    *out_event = g_event_queue.front();
    g_event_queue.pop();
    return 1;
}

JNIEXPORT jboolean JNICALL
Java_com_moddy_moddylauncher_android_runtime_NativeGameBridge_nativeInitBridge(
    JNIEnv* env,
    jobject /* thiz */,
    jstring rendererLibPath,
    jstring nativeLibDir
) {
    const std::string rendererPath = jstring_to_utf8(env, rendererLibPath);
    const std::string libDir = jstring_to_utf8(env, nativeLibDir);
    LOGI("Initializing ModdyBridge (nativeLibDir=%s, renderer=%s)", libDir.c_str(), rendererPath.c_str());

    if (!rendererPath.empty()) {
        if (g_renderer_handle != nullptr) {
            dlclose(g_renderer_handle);
            g_renderer_handle = nullptr;
        }
        g_renderer_handle = dlopen(rendererPath.c_str(), RTLD_GLOBAL | RTLD_NOW);
        if (g_renderer_handle == nullptr) {
            LOGW("Renderer library '%s' could not be loaded: %s", rendererPath.c_str(), dlerror());
            return JNI_FALSE;
        }
        LOGI("Loaded OpenGL ES translation library: %s", rendererPath.c_str());
    }
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_com_moddy_moddylauncher_android_runtime_NativeGameBridge_nativeAttachSurface(
    JNIEnv* env,
    jobject /* thiz */,
    jobject surface,
    jint width,
    jint height
) {
    std::lock_guard<std::mutex> lock(g_window_mutex);
    if (g_native_window != nullptr) {
        ANativeWindow_release(g_native_window);
        g_native_window = nullptr;
    }
    if (surface != nullptr) {
        g_native_window = ANativeWindow_fromSurface(env, surface);
        g_surface_width.store(width, std::memory_order_relaxed);
        g_surface_height.store(height, std::memory_order_relaxed);
        LOGI("Attached ANativeWindow %p (%dx%d)", g_native_window, width, height);
        enqueue_event(ModdyInputEvent{MODDY_EVENT_SURFACE_RESIZE, width, height, 0, 0.0, 0.0});
    }
}

JNIEXPORT void JNICALL
Java_com_moddy_moddylauncher_android_runtime_NativeGameBridge_nativeResizeSurface(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jint width,
    jint height
) {
    g_surface_width.store(width, std::memory_order_relaxed);
    g_surface_height.store(height, std::memory_order_relaxed);
    enqueue_event(ModdyInputEvent{MODDY_EVENT_SURFACE_RESIZE, width, height, 0, 0.0, 0.0});
}

JNIEXPORT void JNICALL
Java_com_moddy_moddylauncher_android_runtime_NativeGameBridge_nativeDetachSurface(
    JNIEnv* /* env */,
    jobject /* thiz */
) {
    std::lock_guard<std::mutex> lock(g_window_mutex);
    if (g_native_window != nullptr) {
        LOGI("Detaching ANativeWindow %p", g_native_window);
        ANativeWindow_release(g_native_window);
        g_native_window = nullptr;
    }
    g_surface_width.store(0, std::memory_order_relaxed);
    g_surface_height.store(0, std::memory_order_relaxed);
}

JNIEXPORT void JNICALL
Java_com_moddy_moddylauncher_android_runtime_NativeGameBridge_nativeSendKeyEvent(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jint glfwKey,
    jint scancode,
    jint action,
    jint mods
) {
    enqueue_event(ModdyInputEvent{MODDY_EVENT_KEY, glfwKey, action, mods, static_cast<double>(scancode), 0.0});
}

JNIEXPORT void JNICALL
Java_com_moddy_moddylauncher_android_runtime_NativeGameBridge_nativeSendCharEvent(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jint codepoint
) {
    enqueue_event(ModdyInputEvent{MODDY_EVENT_CHAR, codepoint, 0, 0, 0.0, 0.0});
}

JNIEXPORT void JNICALL
Java_com_moddy_moddylauncher_android_runtime_NativeGameBridge_nativeSendMouseButton(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jint button,
    jint action,
    jint mods
) {
    enqueue_event(ModdyInputEvent{MODDY_EVENT_MOUSE_BUTTON, button, action, mods, 0.0, 0.0});
}

JNIEXPORT void JNICALL
Java_com_moddy_moddylauncher_android_runtime_NativeGameBridge_nativeSendCursorPos(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jdouble x,
    jdouble y
) {
    enqueue_event(ModdyInputEvent{MODDY_EVENT_CURSOR_POS, 0, 0, 0, x, y});
}

JNIEXPORT void JNICALL
Java_com_moddy_moddylauncher_android_runtime_NativeGameBridge_nativeSendCursorDelta(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jdouble dx,
    jdouble dy
) {
    enqueue_event(ModdyInputEvent{MODDY_EVENT_CURSOR_DELTA, 0, 0, 0, dx, dy});
}

JNIEXPORT void JNICALL
Java_com_moddy_moddylauncher_android_runtime_NativeGameBridge_nativeSendScroll(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jdouble xOffset,
    jdouble yOffset
) {
    enqueue_event(ModdyInputEvent{MODDY_EVENT_SCROLL, 0, 0, 0, xOffset, yOffset});
}

/**
 * Loads an Android-built OpenJDK `libjli.so` via dlopen and invokes `JLI_Launch`
 * inside the current process with the prepared Minecraft JVM arguments.
 *
 * Requires an Android bionic-compiled arm64-v8a JRE extracted into app-internal
 * storage (`filesDir/.ModdyLauncher/jre/<major>-jre`) and matching LWJGL/GL4ES
 * native libraries on LD_LIBRARY_PATH.
 */
JNIEXPORT jint JNICALL
Java_com_moddy_moddylauncher_android_runtime_NativeGameBridge_nativeLaunchJvm(
    JNIEnv* env,
    jobject /* thiz */,
    jstring libJliPath,
    jobjectArray jvmArgs,
    jobjectArray envKeys,
    jobjectArray envValues
) {
    const std::string jliPath = jstring_to_utf8(env, libJliPath);
    if (jliPath.empty()) {
        LOGE("nativeLaunchJvm failed: libjli.so path is empty");
        return -10;
    }

    if (envKeys != nullptr && envValues != nullptr) {
        const jsize envCount = env->GetArrayLength(envKeys);
        for (jsize i = 0; i < envCount; ++i) {
            auto k = static_cast<jstring>(env->GetObjectArrayElement(envKeys, i));
            auto v = static_cast<jstring>(env->GetObjectArrayElement(envValues, i));
            const std::string key = jstring_to_utf8(env, k);
            const std::string val = jstring_to_utf8(env, v);
            if (!key.empty()) {
                setenv(key.c_str(), val.c_str(), 1);
            }
            if (k != nullptr) env->DeleteLocalRef(k);
            if (v != nullptr) env->DeleteLocalRef(v);
        }
    }

    void* jliHandle = dlopen(jliPath.c_str(), RTLD_LAZY | RTLD_GLOBAL);
    if (jliHandle == nullptr) {
        LOGE("dlopen(%s) failed: %s", jliPath.c_str(), dlerror());
        return -11;
    }

    auto jliLaunch = reinterpret_cast<JliLaunchFn>(dlsym(jliHandle, "JLI_Launch"));
    if (jliLaunch == nullptr) {
        LOGE("dlsym(JLI_Launch) failed: %s", dlerror());
        dlclose(jliHandle);
        return -12;
    }

    const jsize argCount = jvmArgs != nullptr ? env->GetArrayLength(jvmArgs) : 0;
    std::vector<std::string> ownedArgs;
    ownedArgs.reserve(static_cast<size_t>(argCount) + 1);
    ownedArgs.emplace_back("java");
    for (jsize i = 0; i < argCount; ++i) {
        auto argObj = static_cast<jstring>(env->GetObjectArrayElement(jvmArgs, i));
        ownedArgs.push_back(jstring_to_utf8(env, argObj));
        if (argObj != nullptr) env->DeleteLocalRef(argObj);
    }

    std::vector<char*> argv;
    argv.reserve(ownedArgs.size());
    for (auto& s : ownedArgs) {
        argv.push_back(const_cast<char*>(s.c_str()));
    }

    LOGI("Invoking JLI_Launch with %zu arguments from %s", argv.size(), jliPath.c_str());
    const int exitCode = jliLaunch(
        static_cast<int>(argv.size()),
        argv.data(),
        0,
        nullptr,
        0,
        nullptr,
        "1.8.0-internal",
        "1.8",
        "java",
        "openjdk",
        JNI_FALSE,
        JNI_FALSE,
        JNI_FALSE,
        0
    );
    LOGI("JLI_Launch returned with exit code %d", exitCode);
    return exitCode;
}

} // extern "C"
