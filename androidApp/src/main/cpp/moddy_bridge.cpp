#include "moddy_bridge.h"

#include <android/log.h>
#include <android/native_window.h>
#include <android/native_window_jni.h>
#include <dlfcn.h>
#include <errno.h>
#include <pthread.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>

#include <atomic>
#include <mutex>
#include <queue>
#include <string>
#include <thread>
#include <vector>

#define LOG_TAG "ModdyBridge"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

constexpr size_t kMaxQueuedEvents = 4096;
constexpr size_t kJvmThreadStackBytes = 8 * 1024 * 1024; // 8 MiB stack for OpenJDK + Minecraft

JavaVM* g_java_vm = nullptr;
jclass g_bridge_class = nullptr;
jmethodID g_on_log_method = nullptr;
jmethodID g_on_cursor_grab_method = nullptr;

std::mutex g_window_mutex;
ANativeWindow* g_native_window = nullptr;
std::atomic<int32_t> g_surface_width{0};
std::atomic<int32_t> g_surface_height{0};

std::mutex g_event_mutex;
std::queue<ModdyInputEvent> g_event_queue;

std::mutex g_renderer_mutex;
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

JNIEnv* get_or_attach_jni_env(bool* did_attach) {
    *did_attach = false;
    if (g_java_vm == nullptr) return nullptr;
    JNIEnv* env = nullptr;
    jint status = g_java_vm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6);
    if (status == JNI_OK) return env;
    if (status == JNI_EDETACHED) {
        if (g_java_vm->AttachCurrentThread(&env, nullptr) == JNI_OK) {
            *did_attach = true;
            return env;
        }
    }
    return nullptr;
}

struct JliThreadArgs {
    JliLaunchFn launchFn = nullptr;
    std::vector<std::string> ownedArgs;
    int exitCode = -1;
};

void* jli_launch_thread_entry(void* raw) {
    auto* args = static_cast<JliThreadArgs*>(raw);
    std::vector<char*> argv;
    argv.reserve(args->ownedArgs.size());
    for (auto& s : args->ownedArgs) {
        argv.push_back(const_cast<char*>(s.c_str()));
    }

    args->exitCode = args->launchFn(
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
    return nullptr;
}

} // namespace

extern "C" {

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void* /* reserved */) {
    g_java_vm = vm;
    JNIEnv* env = nullptr;
    if (vm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6) != JNI_OK || env == nullptr) {
        return JNI_ERR;
    }
    jclass localClass = env->FindClass("com/moddy/moddylauncher/android/runtime/NativeGameBridge");
    if (localClass != nullptr) {
        g_bridge_class = static_cast<jclass>(env->NewGlobalRef(localClass));
        g_on_log_method = env->GetStaticMethodID(g_bridge_class, "onNativeLogLine", "(Ljava/lang/String;)V");
        g_on_cursor_grab_method = env->GetStaticMethodID(g_bridge_class, "onCursorGrabChanged", "(Z)V");
        env->DeleteLocalRef(localClass);
    }
    if (env->ExceptionCheck()) {
        env->ExceptionClear();
    }
    return JNI_VERSION_1_6;
}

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

void* moddy_bridge_get_renderer_handle(void) {
    std::lock_guard<std::mutex> lock(g_renderer_mutex);
    return g_renderer_handle;
}

int32_t moddy_bridge_poll_event(ModdyInputEvent* out_event) {
    if (out_event == nullptr) return 0;
    std::lock_guard<std::mutex> lock(g_event_mutex);
    if (g_event_queue.empty()) return 0;
    *out_event = g_event_queue.front();
    g_event_queue.pop();
    return 1;
}

void moddy_bridge_set_cursor_grabbed(int32_t grabbed) {
    if (g_bridge_class == nullptr || g_on_cursor_grab_method == nullptr) return;
    bool didAttach = false;
    JNIEnv* env = get_or_attach_jni_env(&didAttach);
    if (env == nullptr) return;
    env->CallStaticVoidMethod(g_bridge_class, g_on_cursor_grab_method, grabbed ? JNI_TRUE : JNI_FALSE);
    if (env->ExceptionCheck()) {
        env->ExceptionClear();
    }
    if (didAttach) {
        g_java_vm->DetachCurrentThread();
    }
}

void moddy_bridge_emit_log(const char* line) {
    if (line == nullptr) return;
    LOGI("%s", line);
    if (g_bridge_class == nullptr || g_on_log_method == nullptr) return;
    bool didAttach = false;
    JNIEnv* env = get_or_attach_jni_env(&didAttach);
    if (env == nullptr) return;
    jstring jline = env->NewStringUTF(line);
    if (jline != nullptr) {
        env->CallStaticVoidMethod(g_bridge_class, g_on_log_method, jline);
        env->DeleteLocalRef(jline);
    }
    if (env->ExceptionCheck()) {
        env->ExceptionClear();
    }
    if (didAttach) {
        g_java_vm->DetachCurrentThread();
    }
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

    // Preload libglfw.so globally if bundled next to libmoddy_bridge.so
    if (!libDir.empty()) {
        const std::string glfwPath = libDir + "/libglfw.so";
        void* glfwHandle = dlopen(glfwPath.c_str(), RTLD_GLOBAL | RTLD_LAZY);
        if (glfwHandle != nullptr) {
            LOGI("Preloaded Android GLFW bridge: %s", glfwPath.c_str());
        } else {
            LOGW("Optional preload of %s skipped: %s", glfwPath.c_str(), dlerror());
        }
    }

    if (!rendererPath.empty()) {
        std::lock_guard<std::mutex> lock(g_renderer_mutex);
        if (g_renderer_handle != nullptr) {
            dlclose(g_renderer_handle);
            g_renderer_handle = nullptr;
        }
        g_renderer_handle = dlopen(rendererPath.c_str(), RTLD_GLOBAL | RTLD_NOW);
        if (g_renderer_handle == nullptr) {
            const char* err = dlerror();
            LOGW("Renderer library '%s' could not be loaded: %s", rendererPath.c_str(), err ? err : "unknown");
            std::string msg = std::string("[BRIDGE] Failed to dlopen renderer: ") + (err ? err : "unknown");
            moddy_bridge_emit_log(msg.c_str());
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
    const bool wasAttached = (g_native_window != nullptr);
    if (g_native_window != nullptr) {
        ANativeWindow_release(g_native_window);
        g_native_window = nullptr;
    }
    if (surface != nullptr) {
        g_native_window = ANativeWindow_fromSurface(env, surface);
        g_surface_width.store(width, std::memory_order_relaxed);
        g_surface_height.store(height, std::memory_order_relaxed);
        LOGI("Attached ANativeWindow %p (%dx%d)", g_native_window, width, height);
        enqueue_event(ModdyInputEvent{
            wasAttached ? MODDY_EVENT_SURFACE_RECREATED : MODDY_EVENT_SURFACE_RESIZE,
            width,
            height,
            0,
            0.0,
            0.0
        });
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

JNIEXPORT jint JNICALL
Java_com_moddy_moddylauncher_android_runtime_NativeGameBridge_nativeLaunchJvm(
    JNIEnv* env,
    jobject /* thiz */,
    jstring libJliPath,
    jstring workDir,
    jobjectArray jvmArgs,
    jobjectArray envKeys,
    jobjectArray envValues
) {
    const std::string jliPath = jstring_to_utf8(env, libJliPath);
    const std::string cwdPath = jstring_to_utf8(env, workDir);
    if (jliPath.empty()) {
        moddy_bridge_emit_log("[BRIDGE-ERROR] libjli.so path is empty");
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

    if (!cwdPath.empty()) {
        if (chdir(cwdPath.c_str()) != 0) {
            LOGW("chdir(%s) failed: %s", cwdPath.c_str(), strerror(errno));
        }
    }

    // 1. Preload libc++_shared.so globally first (required by Android bionic OpenJDK 17/21/25 libs)
    const char* nativeLibDirEnv = getenv("MODDY_NATIVE_LIB_DIR");
    void* cppSharedHandle = nullptr;
    if (nativeLibDirEnv != nullptr && nativeLibDirEnv[0] != '\0') {
        std::string cppSharedPath = std::string(nativeLibDirEnv) + "/libc++_shared.so";
        if (access(cppSharedPath.c_str(), R_OK) == 0) {
            cppSharedHandle = dlopen(cppSharedPath.c_str(), RTLD_GLOBAL | RTLD_NOW);
        }
    }
    if (cppSharedHandle == nullptr) {
        cppSharedHandle = dlopen("libc++_shared.so", RTLD_GLOBAL | RTLD_NOW);
    }
    if (cppSharedHandle != nullptr) {
        LOGI("Preloaded libc++_shared.so into global linker namespace");
    } else {
        const char* err = dlerror();
        LOGW("libc++_shared.so preload warning: %s", err ? err : "unknown");
    }

    // 2. Preload JRE sibling libraries in strict topological dependency order so Android bionic
    // resolves every DT_NEEDED symbol inside the app linker namespace without relying on post-startup LD_LIBRARY_PATH.
    auto preloadIfExists = [](const std::string& fullPath) -> void* {
        if (access(fullPath.c_str(), R_OK) != 0) return nullptr;
        void* h = dlopen(fullPath.c_str(), RTLD_GLOBAL | RTLD_LAZY);
        if (h == nullptr) {
            const char* err = dlerror();
            LOGW("Preload %s failed: %s", fullPath.c_str(), err ? err : "unknown");
        }
        return h;
    };

    const char* javaHomeEnv = getenv("JAVA_HOME");
    if (javaHomeEnv != nullptr && javaHomeEnv[0] != '\0') {
        const std::string jh(javaHomeEnv);
        // Tier 1: Zero sibling JRE deps (only libc++_shared.so + system libs)
        const char* jreTier1[] = {
            "/lib/server/libjsig.so",
            "/lib/libjsig.so",
            "/lib/aarch64/libjsig.so",
            "/lib/server/libjvm.so",
            "/lib/aarch64/server/libjvm.so",
            "/lib/libjli.so",
            "/lib/jli/libjli.so",
            "/lib/aarch64/jli/libjli.so",
            "/lib/libfreetype.so",
            "/lib/libmlib_image.so",
            "/lib/libsleef.so",
            "/lib/libsyslookup.so",
        };
        for (const char* rel : jreTier1) preloadIfExists(jh + rel);

        // Tier 2: Depends on libjvm.so
        const char* jreTier2[] = {
            "/lib/libverify.so",
            "/lib/aarch64/libverify.so",
            "/lib/libjava.so",
            "/lib/aarch64/libjava.so",
            "/lib/libjimage.so",
            "/lib/librmi.so",
        };
        for (const char* rel : jreTier2) preloadIfExists(jh + rel);

        // Tier 3: Depends on libjava.so / libjvm.so / libjli.so / libnet.so / libawt.so
        const char* jreTier3[] = {
            "/lib/libzip.so",
            "/lib/aarch64/libzip.so",
            "/lib/libnet.so",
            "/lib/aarch64/libnet.so",
            "/lib/libextnet.so",
            "/lib/libnio.so",
            "/lib/aarch64/libnio.so",
            "/lib/libmanagement.so",
            "/lib/libmanagement_ext.so",
            "/lib/libmanagement_agent.so",
            "/lib/libprefs.so",
            "/lib/libinstrument.so",
            "/lib/libawt.so",
            "/lib/aarch64/libawt.so",
            "/lib/libawt_headless.so",
            "/lib/aarch64/libawt_headless.so",
            "/lib/libawt_xawt.so",
            "/lib/libfontmanager.so",
            "/lib/liblcms.so",
            "/lib/libjavajpeg.so",
            "/lib/libjawt.so",
        };
        for (const char* rel : jreTier3) preloadIfExists(jh + rel);
    }

    // 3. Preload downloaded arm64-v8a LWJGL 3 + OpenAL runtime shared libraries
    const char* runtimeLibsDirEnv = getenv("MODDY_RUNTIME_LIBS_DIR");
    if (runtimeLibsDirEnv != nullptr && runtimeLibsDirEnv[0] != '\0') {
        const std::string rdir(runtimeLibsDirEnv);
        const char* rtLibs[] = {
            "/libfreetype.so",
            "/libopenal.so",
            "/liblwjgl.so",
            "/liblwjgl_opengl.so",
            "/liblwjgl_stb.so",
            "/liblwjgl_tinyfd.so",
            "/liblwjgl_nanovg.so",
            "/libjnidispatch.so",
        };
        for (const char* rel : rtLibs) preloadIfExists(rdir + rel);
    }

    void* jliHandle = dlopen(jliPath.c_str(), RTLD_NOW | RTLD_GLOBAL);
    if (jliHandle == nullptr) {
        const char* err = dlerror();
        std::string msg = std::string("[BRIDGE-ERROR] dlopen(libjli.so) failed: ") + (err ? err : "unknown");
        moddy_bridge_emit_log(msg.c_str());
        return -11;
    }

    auto jliLaunch = reinterpret_cast<JliLaunchFn>(dlsym(jliHandle, "JLI_Launch"));
    if (jliLaunch == nullptr) {
        const char* err = dlerror();
        std::string msg = std::string("[BRIDGE-ERROR] dlsym(JLI_Launch) failed: ") + (err ? err : "unknown");
        moddy_bridge_emit_log(msg.c_str());
        dlclose(jliHandle);
        return -12;
    }

    JliThreadArgs threadArgs;
    threadArgs.launchFn = jliLaunch;
    const jsize argCount = jvmArgs != nullptr ? env->GetArrayLength(jvmArgs) : 0;
    threadArgs.ownedArgs.reserve(static_cast<size_t>(argCount) + 1);
    threadArgs.ownedArgs.emplace_back("java");
    for (jsize i = 0; i < argCount; ++i) {
        auto argObj = static_cast<jstring>(env->GetObjectArrayElement(jvmArgs, i));
        threadArgs.ownedArgs.push_back(jstring_to_utf8(env, argObj));
        if (argObj != nullptr) env->DeleteLocalRef(argObj);
    }

    // Redirect stdout/stderr into a pipe so Minecraft JVM logs stream live into the UI console
    int pipeFds[2] = {-1, -1};
    int savedStdout = -1;
    int savedStderr = -1;
    std::thread logReaderThread;
    if (pipe(pipeFds) == 0) {
        savedStdout = dup(STDOUT_FILENO);
        savedStderr = dup(STDERR_FILENO);
        dup2(pipeFds[1], STDOUT_FILENO);
        dup2(pipeFds[1], STDERR_FILENO);
        setvbuf(stdout, nullptr, _IOLBF, 0);
        setvbuf(stderr, nullptr, _IONBF, 0);

        const int readFd = pipeFds[0];
        logReaderThread = std::thread([readFd]() {
            char buf[2048];
            std::string pending;
            while (true) {
                ssize_t n = read(readFd, buf, sizeof(buf));
                if (n <= 0) break;
                pending.append(buf, static_cast<size_t>(n));
                size_t nl;
                while ((nl = pending.find('\n')) != std::string::npos) {
                    std::string line = pending.substr(0, nl);
                    if (!line.empty() && line.back() == '\r') line.pop_back();
                    if (!line.empty()) {
                        moddy_bridge_emit_log(line.c_str());
                    }
                    pending.erase(0, nl + 1);
                }
            }
            if (!pending.empty()) {
                moddy_bridge_emit_log(pending.c_str());
            }
            close(readFd);
        });
    }

    LOGI("Launching JLI_Launch on 8 MiB pthread stack with %zu arguments", threadArgs.ownedArgs.size());
    pthread_t jvmThread;
    pthread_attr_t attr;
    pthread_attr_init(&attr);
    pthread_attr_setstacksize(&attr, kJvmThreadStackBytes);
    int rc = pthread_create(&jvmThread, &attr, jli_launch_thread_entry, &threadArgs);
    pthread_attr_destroy(&attr);
    if (rc == 0) {
        pthread_join(jvmThread, nullptr);
    } else {
        LOGW("pthread_create failed (%d), falling back to current thread", rc);
        jli_launch_thread_entry(&threadArgs);
    }

    // Flush and restore stdout/stderr so log reader exits cleanly
    fflush(stdout);
    fflush(stderr);
    if (savedStdout >= 0) {
        dup2(savedStdout, STDOUT_FILENO);
        close(savedStdout);
    }
    if (savedStderr >= 0) {
        dup2(savedStderr, STDERR_FILENO);
        close(savedStderr);
    }
    if (pipeFds[1] >= 0) {
        close(pipeFds[1]);
    }
    if (logReaderThread.joinable()) {
        logReaderThread.join();
    }

    LOGI("JLI_Launch returned with exit code %d", threadArgs.exitCode);
    return threadArgs.exitCode;
}

} // extern "C"
