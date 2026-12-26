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
constexpr jint kOpenJdkJniVersion18 = 0x00010008;        // JNI_VERSION_1_8 (accepted by OpenJDK 8..25)

// Android ART JavaVM used for callbacks back into Kotlin (NativeGameBridge).
JavaVM* g_art_vm = nullptr;
jclass g_bridge_class = nullptr;
jmethodID g_on_log_method = nullptr;
jmethodID g_on_cursor_grab_method = nullptr;
jmethodID g_on_jvm_exit_method = nullptr;

// Immortal heap-allocated synchronization primitives & containers so __cxa_finalize / atexit
// can NEVER destroy a mutex while RenderThread, GLFW, or OpenJDK threads are still alive.
std::mutex& window_mutex() {
    static auto* m = new std::mutex();
    return *m;
}

std::mutex& event_mutex() {
    static auto* m = new std::mutex();
    return *m;
}

std::queue<ModdyInputEvent>& event_queue() {
    static auto* q = new std::queue<ModdyInputEvent>();
    return *q;
}

std::mutex& renderer_mutex() {
    static auto* m = new std::mutex();
    return *m;
}

std::string& renderer_path_storage() {
    static auto* s = new std::string();
    return *s;
}

ANativeWindow* g_native_window = nullptr;
std::atomic<int32_t> g_surface_width{0};
std::atomic<int32_t> g_surface_height{0};
std::atomic<bool> g_terminate_on_exit_hook{false};
std::atomic<bool> g_exit_hook_fired{false};

using CreateJavaVmFn = jint (*)(JavaVM** pvm, void** penv, void* args);

void enqueue_event(const ModdyInputEvent& event) {
    std::lock_guard<std::mutex> lock(event_mutex());
    auto& q = event_queue();
    if (q.size() >= kMaxQueuedEvents) {
        q.pop();
    }
    q.push(event);
}

std::string jstring_to_utf8(JNIEnv* env, jstring value) {
    if (value == nullptr) return "";
    const char* chars = env->GetStringUTFChars(value, nullptr);
    if (chars == nullptr) return "";
    std::string result(chars);
    env->ReleaseStringUTFChars(value, chars);
    return result;
}

JNIEnv* get_or_attach_art_env(bool* did_attach) {
    *did_attach = false;
    if (g_art_vm == nullptr) return nullptr;
    JNIEnv* env = nullptr;
    jint status = g_art_vm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6);
    if (status == JNI_OK) return env;
    if (status == JNI_EDETACHED) {
        if (g_art_vm->AttachCurrentThread(&env, nullptr) == JNI_OK) {
            *did_attach = true;
            return env;
        }
    }
    return nullptr;
}

void notify_kotlin_jvm_exit(int32_t exitCode) {
    if (g_bridge_class == nullptr || g_on_jvm_exit_method == nullptr) return;
    bool didAttach = false;
    JNIEnv* env = get_or_attach_art_env(&didAttach);
    if (env == nullptr) return;
    env->CallStaticVoidMethod(g_bridge_class, g_on_jvm_exit_method, static_cast<jint>(exitCode));
    if (env->ExceptionCheck()) {
        env->ExceptionClear();
    }
    if (didAttach) {
        g_art_vm->DetachCurrentThread();
    }
}

void JNICALL hotspot_exit_hook(jint code) {
    if (g_exit_hook_fired.exchange(true)) {
        _exit(static_cast<int>(code));
    }
    std::string msg = std::string("[BRIDGE] OpenJDK invoked System.exit(") + std::to_string(code) + ")";
    moddy_bridge_emit_log(msg.c_str());
    notify_kotlin_jvm_exit(static_cast<int32_t>(code));
    fflush(stdout);
    fflush(stderr);
    // In the isolated :game process, use POSIX _exit() instead of C exit() so bionic does NOT
    // run __cxa_finalize destructors on live RenderThread/HWUI mutexes (preventing FORTIFY SIGABRT).
    if (g_terminate_on_exit_hook.load(std::memory_order_relaxed)) {
        usleep(50 * 1000); // Allow Binder Messenger MSG_EXITED to flush to main launcher process
        _exit(static_cast<int>(code));
    }
}

void JNICALL hotspot_abort_hook() {
    if (g_exit_hook_fired.exchange(true)) {
        _exit(134);
    }
    moddy_bridge_emit_log("[BRIDGE-ERROR] OpenJDK invoked JVM abort hook");
    notify_kotlin_jvm_exit(134);
    fflush(stdout);
    fflush(stderr);
    if (g_terminate_on_exit_hook.load(std::memory_order_relaxed)) {
        usleep(50 * 1000);
        _exit(134);
    }
}

void log_hotspot_exception(JNIEnv* env, const char* context) {
    if (env == nullptr || !env->ExceptionCheck()) return;
    jthrowable exc = env->ExceptionOccurred();
    env->ExceptionClear();
    if (exc == nullptr) return;

    std::string header = std::string("[BRIDGE-ERROR] Java exception during ") + context + ":";
    moddy_bridge_emit_log(header.c_str());

    // Format full stack trace using java.io.StringWriter + java.io.PrintWriter
    bool printedStack = false;
    jclass swCls = env->FindClass("java/io/StringWriter");
    jclass pwCls = env->FindClass("java/io/PrintWriter");
    jclass thrCls = env->FindClass("java/lang/Throwable");
    if (swCls != nullptr && pwCls != nullptr && thrCls != nullptr) {
        jmethodID swInit = env->GetMethodID(swCls, "<init>", "()V");
        jmethodID pwInit = env->GetMethodID(pwCls, "<init>", "(Ljava/io/Writer;)V");
        jmethodID printSt = env->GetMethodID(thrCls, "printStackTrace", "(Ljava/io/PrintWriter;)V");
        jmethodID swToStr = env->GetMethodID(swCls, "toString", "()Ljava/lang/String;");
        if (swInit && pwInit && printSt && swToStr) {
            jobject sw = env->NewObject(swCls, swInit);
            jobject pw = sw ? env->NewObject(pwCls, pwInit, sw) : nullptr;
            if (pw) {
                env->CallVoidMethod(exc, printSt, pw);
                if (!env->ExceptionCheck()) {
                    auto jTrace = static_cast<jstring>(env->CallObjectMethod(sw, swToStr));
                    if (jTrace != nullptr && !env->ExceptionCheck()) {
                        const char* utf = env->GetStringUTFChars(jTrace, nullptr);
                        if (utf != nullptr) {
                            std::string trace(utf);
                            env->ReleaseStringUTFChars(jTrace, utf);
                            size_t start = 0;
                            while (start < trace.size()) {
                                size_t nl = trace.find('\n', start);
                                std::string line = (nl == std::string::npos)
                                    ? trace.substr(start)
                                    : trace.substr(start, nl - start);
                                if (!line.empty() && line.back() == '\r') line.pop_back();
                                if (!line.empty()) {
                                    moddy_bridge_emit_log(line.c_str());
                                }
                                if (nl == std::string::npos) break;
                                start = nl + 1;
                            }
                            printedStack = true;
                        }
                        env->DeleteLocalRef(jTrace);
                    }
                }
                env->DeleteLocalRef(pw);
            }
            if (sw) env->DeleteLocalRef(sw);
        }
    }
    if (env->ExceptionCheck()) {
        env->ExceptionClear();
    }
    if (!printedStack && thrCls != nullptr) {
        jmethodID toStr = env->GetMethodID(thrCls, "toString", "()Ljava/lang/String;");
        if (toStr != nullptr) {
            auto jDesc = static_cast<jstring>(env->CallObjectMethod(exc, toStr));
            if (jDesc != nullptr && !env->ExceptionCheck()) {
                const char* utf = env->GetStringUTFChars(jDesc, nullptr);
                if (utf != nullptr) {
                    moddy_bridge_emit_log(utf);
                    env->ReleaseStringUTFChars(jDesc, utf);
                }
                env->DeleteLocalRef(jDesc);
            }
        }
        if (env->ExceptionCheck()) env->ExceptionClear();
    }

    if (swCls) env->DeleteLocalRef(swCls);
    if (pwCls) env->DeleteLocalRef(pwCls);
    if (thrCls) env->DeleteLocalRef(thrCls);
    env->DeleteLocalRef(exc);
}

void ensure_context_class_loader(JNIEnv* env) {
    jclass threadCls = env->FindClass("java/lang/Thread");
    jclass clCls = env->FindClass("java/lang/ClassLoader");
    if (threadCls != nullptr && clCls != nullptr) {
        jmethodID curThreadMid = env->GetStaticMethodID(threadCls, "currentThread", "()Ljava/lang/Thread;");
        jmethodID sysClMid = env->GetStaticMethodID(clCls, "getSystemClassLoader", "()Ljava/lang/ClassLoader;");
        jmethodID setCtxClMid = env->GetMethodID(threadCls, "setContextClassLoader", "(Ljava/lang/ClassLoader;)V");
        if (curThreadMid && sysClMid && setCtxClMid) {
            jobject threadObj = env->CallStaticObjectMethod(threadCls, curThreadMid);
            jobject sysCl = env->CallStaticObjectMethod(clCls, sysClMid);
            if (threadObj && sysCl && !env->ExceptionCheck()) {
                env->CallVoidMethod(threadObj, setCtxClMid, sysCl);
            }
            if (threadObj) env->DeleteLocalRef(threadObj);
            if (sysCl) env->DeleteLocalRef(sysCl);
        }
    }
    if (env->ExceptionCheck()) env->ExceptionClear();
    if (threadCls) env->DeleteLocalRef(threadCls);
    if (clCls) env->DeleteLocalRef(clCls);
}

jclass resolve_main_class(JNIEnv* env, const std::string& dotName) {
    std::string slashName = dotName;
    for (char& c : slashName) {
        if (c == '.') c = '/';
    }

    jclass cls = env->FindClass(slashName.c_str());
    if (cls != nullptr && !env->ExceptionCheck()) {
        return cls;
    }
    if (env->ExceptionCheck()) {
        env->ExceptionClear();
    }

    // Fallback via ClassLoader.getSystemClassLoader().loadClass(dotName)
    jclass clCls = env->FindClass("java/lang/ClassLoader");
    if (clCls != nullptr) {
        jmethodID sysClMid = env->GetStaticMethodID(clCls, "getSystemClassLoader", "()Ljava/lang/ClassLoader;");
        jmethodID loadClsMid = env->GetMethodID(clCls, "loadClass", "(Ljava/lang/String;)Ljava/lang/Class;");
        if (sysClMid && loadClsMid) {
            jobject sysCl = env->CallStaticObjectMethod(clCls, sysClMid);
            jstring jDotName = env->NewStringUTF(dotName.c_str());
            if (sysCl && jDotName) {
                cls = static_cast<jclass>(env->CallObjectMethod(sysCl, loadClsMid, jDotName));
            }
            if (jDotName) env->DeleteLocalRef(jDotName);
            if (sysCl) env->DeleteLocalRef(sysCl);
        }
        env->DeleteLocalRef(clCls);
    }
    return cls;
}

struct JvmThreadArgs {
    CreateJavaVmFn createJvmFn = nullptr;
    std::string mainClass;
    std::vector<std::string> jvmOptions;
    std::vector<std::string> gameArgs;
    bool installExitHooks = true;
    int exitCode = -1;
};

void* jni_launch_thread_entry(void* raw) {
    auto* args = static_cast<JvmThreadArgs*>(raw);

    std::vector<JavaVMOption> options;
    options.reserve(args->jvmOptions.size() + 2);
    for (auto& opt : args->jvmOptions) {
        JavaVMOption o{};
        o.optionString = const_cast<char*>(opt.c_str());
        o.extraInfo = nullptr;
        options.push_back(o);
    }
    if (args->installExitHooks) {
        JavaVMOption exitOpt{};
        exitOpt.optionString = const_cast<char*>("exit");
        exitOpt.extraInfo = reinterpret_cast<void*>(&hotspot_exit_hook);
        options.push_back(exitOpt);

        JavaVMOption abortOpt{};
        abortOpt.optionString = const_cast<char*>("abort");
        abortOpt.extraInfo = reinterpret_cast<void*>(&hotspot_abort_hook);
        options.push_back(abortOpt);
    }

    JavaVMInitArgs vmArgs{};
    vmArgs.version = kOpenJdkJniVersion18;
    vmArgs.nOptions = static_cast<jint>(options.size());
    vmArgs.options = options.data();
    vmArgs.ignoreUnrecognized = JNI_TRUE;

    JavaVM* hotspotVm = nullptr;
    JNIEnv* hotspotEnv = nullptr;
    jint createRes = args->createJvmFn(
        &hotspotVm,
        reinterpret_cast<void**>(&hotspotEnv),
        &vmArgs
    );
    if (createRes != JNI_OK || hotspotVm == nullptr || hotspotEnv == nullptr) {
        std::string msg = std::string("[BRIDGE-ERROR] JNI_CreateJavaVM failed with code ") + std::to_string(createRes);
        moddy_bridge_emit_log(msg.c_str());
        args->exitCode = static_cast<int>(createRes != 0 ? createRes : -20);
        return nullptr;
    }

    moddy_bridge_emit_log("[BRIDGE] OpenJDK JVM created in-process via JNI_CreateJavaVM");
    ensure_context_class_loader(hotspotEnv);

    jclass mainCls = resolve_main_class(hotspotEnv, args->mainClass);
    if (mainCls == nullptr || hotspotEnv->ExceptionCheck()) {
        log_hotspot_exception(hotspotEnv, ("loading main class " + args->mainClass).c_str());
        args->exitCode = -21;
        hotspotVm->DestroyJavaVM();
        return nullptr;
    }

    jmethodID mainMid = hotspotEnv->GetStaticMethodID(mainCls, "main", "([Ljava/lang/String;)V");
    if (mainMid == nullptr || hotspotEnv->ExceptionCheck()) {
        log_hotspot_exception(hotspotEnv, ("resolving main(String[]) on " + args->mainClass).c_str());
        hotspotEnv->DeleteLocalRef(mainCls);
        args->exitCode = -22;
        hotspotVm->DestroyJavaVM();
        return nullptr;
    }

    jclass stringCls = hotspotEnv->FindClass("java/lang/String");
    if (stringCls == nullptr) {
        moddy_bridge_emit_log("[BRIDGE-ERROR] Failed to resolve java/lang/String in HotSpot JVM");
        hotspotEnv->DeleteLocalRef(mainCls);
        args->exitCode = -23;
        hotspotVm->DestroyJavaVM();
        return nullptr;
    }

    jobjectArray jGameArgs = hotspotEnv->NewObjectArray(
        static_cast<jsize>(args->gameArgs.size()),
        stringCls,
        nullptr
    );
    for (size_t i = 0; i < args->gameArgs.size(); ++i) {
        jstring s = hotspotEnv->NewStringUTF(args->gameArgs[i].c_str());
        hotspotEnv->SetObjectArrayElement(jGameArgs, static_cast<jsize>(i), s);
        if (s != nullptr) hotspotEnv->DeleteLocalRef(s);
    }

    std::string launchMsg = "[BRIDGE] Invoking " + args->mainClass + ".main(" + std::to_string(args->gameArgs.size()) + " args)...";
    moddy_bridge_emit_log(launchMsg.c_str());

    hotspotEnv->CallStaticVoidMethod(mainCls, mainMid, jGameArgs);

    if (hotspotEnv->ExceptionCheck()) {
        log_hotspot_exception(hotspotEnv, (args->mainClass + ".main").c_str());
        args->exitCode = 1;
    } else {
        args->exitCode = 0;
    }

    hotspotEnv->DeleteLocalRef(jGameArgs);
    hotspotEnv->DeleteLocalRef(stringCls);
    hotspotEnv->DeleteLocalRef(mainCls);

    hotspotVm->DestroyJavaVM();
    return nullptr;
}

} // namespace

extern "C" {

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void* /* reserved */) {
    g_art_vm = vm;
    JNIEnv* env = nullptr;
    if (vm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6) != JNI_OK || env == nullptr) {
        return JNI_ERR;
    }
    jclass localClass = env->FindClass("com/moddy/moddylauncher/android/runtime/NativeGameBridge");
    if (localClass != nullptr) {
        g_bridge_class = static_cast<jclass>(env->NewGlobalRef(localClass));
        g_on_log_method = env->GetStaticMethodID(g_bridge_class, "onNativeLogLine", "(Ljava/lang/String;)V");
        g_on_cursor_grab_method = env->GetStaticMethodID(g_bridge_class, "onCursorGrabChanged", "(Z)V");
        g_on_jvm_exit_method = env->GetStaticMethodID(g_bridge_class, "onNativeJvmExit", "(I)V");
        env->DeleteLocalRef(localClass);
    }
    if (env->ExceptionCheck()) {
        env->ExceptionClear();
    }
    return JNI_VERSION_1_6;
}

void* moddy_bridge_get_native_window(void) {
    std::lock_guard<std::mutex> lock(window_mutex());
    return reinterpret_cast<void*>(g_native_window);
}

void* moddy_bridge_acquire_native_window(void) {
    std::lock_guard<std::mutex> lock(window_mutex());
    if (g_native_window != nullptr) {
        ANativeWindow_acquire(g_native_window);
    }
    return reinterpret_cast<void*>(g_native_window);
}

void moddy_bridge_release_native_window(void* window) {
    if (window != nullptr) {
        ANativeWindow_release(static_cast<ANativeWindow*>(window));
    }
}

int32_t moddy_bridge_get_surface_width(void) {
    return g_surface_width.load(std::memory_order_relaxed);
}

int32_t moddy_bridge_get_surface_height(void) {
    return g_surface_height.load(std::memory_order_relaxed);
}

void* moddy_bridge_get_renderer_handle(void) {
    // Renderer (libgl4es_114.so) is now lazily opened with RTLD_LOCAL strictly on the GLFW render
    // thread inside moddy_glfw_android.cpp so it never pollutes Android HWUI's RenderThread.
    return nullptr;
}

const char* moddy_bridge_get_renderer_path(void) {
    std::lock_guard<std::mutex> lock(renderer_mutex());
    const auto& stored = renderer_path_storage();
    return stored.empty() ? nullptr : stored.c_str();
}

int32_t moddy_bridge_poll_event(ModdyInputEvent* out_event) {
    if (out_event == nullptr) return 0;
    std::lock_guard<std::mutex> lock(event_mutex());
    auto& q = event_queue();
    if (q.empty()) return 0;
    *out_event = q.front();
    q.pop();
    return 1;
}

void moddy_bridge_set_cursor_grabbed(int32_t grabbed) {
    if (g_bridge_class == nullptr || g_on_cursor_grab_method == nullptr) return;
    bool didAttach = false;
    JNIEnv* env = get_or_attach_art_env(&didAttach);
    if (env == nullptr) return;
    env->CallStaticVoidMethod(g_bridge_class, g_on_cursor_grab_method, grabbed ? JNI_TRUE : JNI_FALSE);
    if (env->ExceptionCheck()) {
        env->ExceptionClear();
    }
    if (didAttach) {
        g_art_vm->DetachCurrentThread();
    }
}

void moddy_bridge_emit_log(const char* line) {
    if (line == nullptr) return;
    LOGI("%s", line);
    if (g_bridge_class == nullptr || g_on_log_method == nullptr) return;
    bool didAttach = false;
    JNIEnv* env = get_or_attach_art_env(&didAttach);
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
        g_art_vm->DetachCurrentThread();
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
    LOGI("Initializing ModdyBridge (nativeLibDir=%s, deferredRenderer=%s)", libDir.c_str(), rendererPath.c_str());

    // Preload libglfw.so globally if bundled next to libmoddy_bridge.so (no GL/EGL calls happen here)
    if (!libDir.empty()) {
        const std::string glfwPath = libDir + "/libglfw.so";
        void* glfwHandle = dlopen(glfwPath.c_str(), RTLD_GLOBAL | RTLD_LAZY);
        if (glfwHandle != nullptr) {
            LOGI("Preloaded Android GLFW bridge: %s", glfwPath.c_str());
        } else {
            LOGW("Optional preload of %s skipped: %s", glfwPath.c_str(), dlerror());
        }
    }

    // IMPORTANT: Do NOT dlopen libgl4es_114.so here!
    // Store the path only; moddy_glfw_android.cpp lazily opens it with RTLD_LOCAL strictly on
    // Minecraft's render thread after EGL context creation & LIBGL_ES=2 / LIBGL_GL=21 env setup.
    if (!rendererPath.empty()) {
        if (access(rendererPath.c_str(), R_OK) != 0) {
            std::string msg = std::string("[BRIDGE-ERROR] Renderer library not readable: ") + rendererPath;
            moddy_bridge_emit_log(msg.c_str());
            return JNI_FALSE;
        }
        std::lock_guard<std::mutex> lock(renderer_mutex());
        renderer_path_storage() = rendererPath;
        LOGI("Registered deferred OpenGL ES renderer for render-thread RTLD_LOCAL load: %s", rendererPath.c_str());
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
    ANativeWindow* oldWindow = nullptr;
    ANativeWindow* newWindow = surface != nullptr ? ANativeWindow_fromSurface(env, surface) : nullptr;
    bool wasAttached = false;
    {
        std::lock_guard<std::mutex> lock(window_mutex());
        wasAttached = (g_native_window != nullptr);
        oldWindow = g_native_window;
        g_native_window = newWindow;
    }
    if (oldWindow != nullptr) {
        ANativeWindow_release(oldWindow);
    }
    if (newWindow != nullptr) {
        g_surface_width.store(width, std::memory_order_relaxed);
        g_surface_height.store(height, std::memory_order_relaxed);
        LOGI("Attached ANativeWindow %p (%dx%d)", newWindow, width, height);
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
    ANativeWindow* oldWindow = nullptr;
    {
        std::lock_guard<std::mutex> lock(window_mutex());
        oldWindow = g_native_window;
        g_native_window = nullptr;
    }
    if (oldWindow != nullptr) {
        LOGI("Detaching ANativeWindow %p", oldWindow);
        ANativeWindow_release(oldWindow);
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
    jstring libJvmPath,
    jstring workDir,
    jstring mainClass,
    jobjectArray jvmOptions,
    jobjectArray gameArgs,
    jobjectArray envKeys,
    jobjectArray envValues,
    jboolean terminateOnExitHook
) {
    const std::string jvmPath = jstring_to_utf8(env, libJvmPath);
    const std::string cwdPath = jstring_to_utf8(env, workDir);
    const std::string mainClassName = jstring_to_utf8(env, mainClass);
    if (jvmPath.empty()) {
        moddy_bridge_emit_log("[BRIDGE-ERROR] libjvm.so path is empty");
        return -10;
    }
    if (mainClassName.empty()) {
        moddy_bridge_emit_log("[BRIDGE-ERROR] mainClass is empty");
        return -13;
    }

    g_terminate_on_exit_hook.store(terminateOnExitHook == JNI_TRUE, std::memory_order_relaxed);
    g_exit_hook_fired.store(false, std::memory_order_relaxed);

    // 1. Apply all environment variables BEFORE loading any runtime library or creating the JVM
    //    (ensures LIBGL_ES=2, LIBGL_GL=21, JAVA_HOME, etc. are visible before gl4es ever initializes).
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

    // 2. Preload libc++_shared.so globally first (required by Android bionic OpenJDK 17/21/25 libs)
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

    // 3. Preload JRE sibling libraries in strict topological dependency order so Android bionic
    //    resolves every DT_NEEDED symbol inside the app linker namespace without ever exec'ing bin/java.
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
            "/lib/client/libjvm.so",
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

        // Tier 3: Depends on libjava.so / libjvm.so / libnet.so / libawt.so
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

    // 4. Preload non-GL downloaded arm64-v8a LWJGL 3 + OpenAL runtime shared libraries.
    //    NEVER preload libgl4es_114.so here — it is opened lazily with RTLD_LOCAL on the render thread.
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

    // 5. Resolve JNI_CreateJavaVM directly from libjvm.so (purely in-process, zero bin/java execve!)
    void* jvmHandle = dlopen(jvmPath.c_str(), RTLD_NOW | RTLD_GLOBAL);
    if (jvmHandle == nullptr) {
        const char* err = dlerror();
        std::string msg = std::string("[BRIDGE-ERROR] dlopen(libjvm.so) failed: ") + (err ? err : "unknown");
        moddy_bridge_emit_log(msg.c_str());
        return -11;
    }

    auto createJavaVm = reinterpret_cast<CreateJavaVmFn>(dlsym(jvmHandle, "JNI_CreateJavaVM"));
    if (createJavaVm == nullptr) {
        const char* err = dlerror();
        std::string msg = std::string("[BRIDGE-ERROR] dlsym(JNI_CreateJavaVM) failed: ") + (err ? err : "unknown");
        moddy_bridge_emit_log(msg.c_str());
        return -12;
    }

    JvmThreadArgs threadArgs;
    threadArgs.createJvmFn = createJavaVm;
    threadArgs.mainClass = mainClassName;
    threadArgs.installExitHooks = (terminateOnExitHook == JNI_TRUE);

    const jsize optCount = jvmOptions != nullptr ? env->GetArrayLength(jvmOptions) : 0;
    threadArgs.jvmOptions.reserve(static_cast<size_t>(optCount));
    for (jsize i = 0; i < optCount; ++i) {
        auto optObj = static_cast<jstring>(env->GetObjectArrayElement(jvmOptions, i));
        std::string optStr = jstring_to_utf8(env, optObj);
        if (!optStr.empty()) {
            threadArgs.jvmOptions.push_back(std::move(optStr));
        }
        if (optObj != nullptr) env->DeleteLocalRef(optObj);
    }

    const jsize argCount = gameArgs != nullptr ? env->GetArrayLength(gameArgs) : 0;
    threadArgs.gameArgs.reserve(static_cast<size_t>(argCount));
    for (jsize i = 0; i < argCount; ++i) {
        auto argObj = static_cast<jstring>(env->GetObjectArrayElement(gameArgs, i));
        threadArgs.gameArgs.push_back(jstring_to_utf8(env, argObj));
        if (argObj != nullptr) env->DeleteLocalRef(argObj);
    }

    // 6. Redirect stdout/stderr into a pipe so Minecraft JVM logs stream live into the UI console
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

    LOGI(
        "Launching JNI_CreateJavaVM on 8 MiB pthread stack (mainClass=%s, vmOptions=%zu, gameArgs=%zu)",
        threadArgs.mainClass.c_str(),
        threadArgs.jvmOptions.size(),
        threadArgs.gameArgs.size()
    );
    pthread_t jvmThread;
    pthread_attr_t attr;
    pthread_attr_init(&attr);
    pthread_attr_setstacksize(&attr, kJvmThreadStackBytes);
    int rc = pthread_create(&jvmThread, &attr, jni_launch_thread_entry, &threadArgs);
    pthread_attr_destroy(&attr);
    if (rc == 0) {
        pthread_join(jvmThread, nullptr);
    } else {
        LOGW("pthread_create failed (%d), falling back to current thread", rc);
        jni_launch_thread_entry(&threadArgs);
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

    LOGI("JNI_CreateJavaVM session finished with exit code %d", threadArgs.exitCode);
    return threadArgs.exitCode;
}

} // extern "C"
