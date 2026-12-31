#include "gl_bridge.h"
#include "glfw_bridge.h"
#include "openal_bridge.h"

#include <android/log.h>
#include <android/native_window_jni.h>
#include <dlfcn.h>
#include <jni.h>
#include <unistd.h>

#include <algorithm>
#include <atomic>
#include <cstring>
#include <string>
#include <thread>
#include <vector>

#define LOG_TAG "ModdyJVMLauncher"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

// Standard HotSpot JNI_CreateJavaVM signature from OpenJDK jni.h
struct OpenJdkVMOption {
    char* optionString;
    void* extraInfo;
};

struct OpenJdkVMInitArgs {
    jint version;
    jint nOptions;
    OpenJdkVMOption* options;
    jboolean ignoreUnrecognized;
};

using JNI_CreateJavaVM_Fn = jint (*)(JavaVM** pvm, void** penv, void* args);

std::atomic<bool> g_log_pipe_running{false};
int g_stdout_pipe[2] = {-1, -1};

void start_stdio_redirect_to_logcat() {
    if (g_log_pipe_running.exchange(true)) return;
    if (pipe(g_stdout_pipe) != 0) return;

    dup2(g_stdout_pipe[1], STDOUT_FILENO);
    dup2(g_stdout_pipe[1], STDERR_FILENO);

    std::thread([]() {
        char buf[2048];
        while (g_log_pipe_running.load()) {
            ssize_t n = read(g_stdout_pipe[0], buf, sizeof(buf) - 1);
            if (n <= 0) break;
            buf[n] = '\0';
            __android_log_print(ANDROID_LOG_INFO, "MinecraftJVM", "%s", buf);
        }
    }).detach();
}

std::string jstring_to_std(JNIEnv* env, jstring jstr) {
    if (!jstr) return {};
    const char* chars = env->GetStringUTFChars(jstr, nullptr);
    std::string out(chars ? chars : "");
    if (chars) env->ReleaseStringUTFChars(jstr, chars);
    return out;
}

std::vector<std::string> jstring_array_to_vec(JNIEnv* env, jobjectArray arr) {
    std::vector<std::string> result;
    if (!arr) return result;
    jsize len = env->GetArrayLength(arr);
    result.reserve(static_cast<size_t>(len));
    for (jsize i = 0; i < len; ++i) {
        auto* elem = static_cast<jstring>(env->GetObjectArrayElement(arr, i));
        result.push_back(jstring_to_std(env, elem));
        if (elem) env->DeleteLocalRef(elem);
    }
    return result;
}

} // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_moddy_moddylauncher_android_game_NativeMinecraftBridge_nativeConfigureRenderer(
    JNIEnv* env, jobject, jstring jBackendId, jstring jCustomLibPath) {
    std::string backend = jstring_to_std(env, jBackendId);
    std::string libPath = jstring_to_std(env, jCustomLibPath);
    return gl_bridge_configure(backend.c_str(), libPath.c_str()) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_moddy_moddylauncher_android_game_NativeMinecraftBridge_nativeInitAudio(
    JNIEnv* env, jobject, jstring jOpenAlPath) {
    std::string path = jstring_to_std(env, jOpenAlPath);
    return openal_bridge_init(path.c_str()) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_moddy_moddylauncher_android_game_NativeMinecraftBridge_nativeSetSurface(
    JNIEnv* env, jobject, jobject surface, jint width, jint height) {
    if (!surface) {
        gl_bridge_destroy_window();
        return JNI_FALSE;
    }
    ANativeWindow* window = ANativeWindow_fromSurface(env, surface);
    if (!window) {
        LOGE("ANativeWindow_fromSurface returned null");
        return JNI_FALSE;
    }
    bool ok = gl_bridge_set_window(window, width, height);
    ANativeWindow_release(window); // gl_bridge acquired its own ref
    if (ok) {
        moddy_glfw_push_resize(width, height);
    }
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_moddy_moddylauncher_android_game_NativeMinecraftBridge_nativeDestroySurface(
    JNIEnv*, jobject) {
    gl_bridge_destroy_window();
}

JNIEXPORT jstring JNICALL
Java_com_moddy_moddylauncher_android_game_NativeMinecraftBridge_nativeGetActiveRenderer(
    JNIEnv* env, jobject) {
    return env->NewStringUTF(gl_bridge_active_backend());
}

JNIEXPORT void JNICALL
Java_com_moddy_moddylauncher_android_game_NativeMinecraftBridge_nativeSendKey(
    JNIEnv*, jobject, jint key, jint scancode, jint action, jint mods) {
    moddy_glfw_push_key(key, scancode, action, mods);
}

JNIEXPORT void JNICALL
Java_com_moddy_moddylauncher_android_game_NativeMinecraftBridge_nativeSendChar(
    JNIEnv*, jobject, jint codepoint) {
    moddy_glfw_push_char(static_cast<unsigned int>(codepoint));
}

JNIEXPORT void JNICALL
Java_com_moddy_moddylauncher_android_game_NativeMinecraftBridge_nativeSendCursorPos(
    JNIEnv*, jobject, jdouble xpos, jdouble ypos) {
    moddy_glfw_push_cursor_pos(xpos, ypos);
}

JNIEXPORT void JNICALL
Java_com_moddy_moddylauncher_android_game_NativeMinecraftBridge_nativeSendMouseButton(
    JNIEnv*, jobject, jint button, jint action, jint mods) {
    moddy_glfw_push_mouse_button(button, action, mods);
}

JNIEXPORT void JNICALL
Java_com_moddy_moddylauncher_android_game_NativeMinecraftBridge_nativeSendScroll(
    JNIEnv*, jobject, jdouble xoffset, jdouble yoffset) {
    moddy_glfw_push_scroll(xoffset, yoffset);
}

JNIEXPORT void JNICALL
Java_com_moddy_moddylauncher_android_game_NativeMinecraftBridge_nativeRequestShutdown(
    JNIEnv*, jobject) {
    moddy_glfw_request_close();
}

/**
 * Loads ARM64 OpenJDK `libjvm.so` via `dlopen`, creates an embedded HotSpot JVM using
 * `JNI_CreateJavaVM`, and invokes Minecraft's `main(String[] args)` inside the `:game` process.
 */
JNIEXPORT jint JNICALL
Java_com_moddy_moddylauncher_android_game_NativeMinecraftBridge_nativeLaunchJvm(
    JNIEnv* env,
    jobject,
    jstring jLibJvmPath,
    jstring jLibJliPath,
    jstring jMainClass,
    jobjectArray jJvmArgs,
    jobjectArray jGameArgs) {
    start_stdio_redirect_to_logcat();

    const std::string libJvmPath = jstring_to_std(env, jLibJvmPath);
    const std::string libJliPath = jstring_to_std(env, jLibJliPath);
    const std::string mainClassDot = jstring_to_std(env, jMainClass);
    const std::vector<std::string> jvmArgs = jstring_array_to_vec(env, jJvmArgs);
    const std::vector<std::string> gameArgs = jstring_array_to_vec(env, jGameArgs);

    LOGI("Loading OpenJDK runtime: %s", libJvmPath.c_str());

    if (!libJliPath.empty()) {
        void* jliHandle = dlopen(libJliPath.c_str(), RTLD_NOW | RTLD_GLOBAL);
        if (!jliHandle) {
            LOGI("Optional libjli.so preload skipped (%s): %s", libJliPath.c_str(), dlerror());
        }
    }

    void* jvmHandle = dlopen(libJvmPath.c_str(), RTLD_NOW | RTLD_GLOBAL);
    if (!jvmHandle) {
        LOGE("dlopen(libjvm.so) failed for %s: %s", libJvmPath.c_str(), dlerror());
        return -101;
    }

    auto createJvm = reinterpret_cast<JNI_CreateJavaVM_Fn>(dlsym(jvmHandle, "JNI_CreateJavaVM"));
    if (!createJvm) {
        LOGE("dlsym(JNI_CreateJavaVM) failed: %s", dlerror());
        return -102;
    }

    std::vector<OpenJdkVMOption> options;
    options.reserve(jvmArgs.size());
    for (const auto& arg : jvmArgs) {
        OpenJdkVMOption opt{};
        opt.optionString = const_cast<char*>(arg.c_str());
        opt.extraInfo = nullptr;
        options.push_back(opt);
    }

    OpenJdkVMInitArgs vmInitArgs{};
    vmInitArgs.version = JNI_VERSION_1_6;
    vmInitArgs.nOptions = static_cast<jint>(options.size());
    vmInitArgs.options = options.data();
    vmInitArgs.ignoreUnrecognized = JNI_TRUE;

    JavaVM* hotspotVm = nullptr;
    JNIEnv* hotspotEnv = nullptr;
    jint createRes = createJvm(&hotspotVm, reinterpret_cast<void**>(&hotspotEnv), &vmInitArgs);
    if (createRes != JNI_OK || !hotspotVm || !hotspotEnv) {
        LOGE("JNI_CreateJavaVM failed with code %d", createRes);
        return createRes != 0 ? createRes : -103;
    }

    LOGI("HotSpot ARM64 JVM created via JNI_CreateJavaVM (%zu JVM options)", options.size());

    std::string mainClassSlash = mainClassDot;
    std::replace(mainClassSlash.begin(), mainClassSlash.end(), '.', '/');

    jclass mainCls = hotspotEnv->FindClass(mainClassSlash.c_str());
    if (!mainCls) {
        LOGE("FindClass('%s') failed", mainClassSlash.c_str());
        if (hotspotEnv->ExceptionCheck()) {
            hotspotEnv->ExceptionDescribe();
            hotspotEnv->ExceptionClear();
        }
        hotspotVm->DestroyJavaVM();
        return -104;
    }

    jmethodID mainMethod = hotspotEnv->GetStaticMethodID(mainCls, "main", "([Ljava/lang/String;)V");
    if (!mainMethod) {
        LOGE("GetStaticMethodID(main) failed on %s", mainClassSlash.c_str());
        hotspotVm->DestroyJavaVM();
        return -105;
    }

    jclass stringCls = hotspotEnv->FindClass("java/lang/String");
    jobjectArray mcArgs = hotspotEnv->NewObjectArray(static_cast<jsize>(gameArgs.size()), stringCls, nullptr);
    for (size_t i = 0; i < gameArgs.size(); ++i) {
        jstring s = hotspotEnv->NewStringUTF(gameArgs[i].c_str());
        hotspotEnv->SetObjectArrayElement(mcArgs, static_cast<jsize>(i), s);
        hotspotEnv->DeleteLocalRef(s);
    }

    LOGI("Invoking %s.main(%zu args)...", mainClassDot.c_str(), gameArgs.size());
    hotspotEnv->CallStaticVoidMethod(mainCls, mainMethod, mcArgs);

    jint exitCode = 0;
    if (hotspotEnv->ExceptionCheck()) {
        LOGE("Uncaught Java exception in Minecraft main()");
        hotspotEnv->ExceptionDescribe();
        hotspotEnv->ExceptionClear();
        exitCode = 1;
    }

    hotspotVm->DestroyJavaVM();
    LOGI("HotSpot ARM64 JVM terminated with exitCode=%d", exitCode);
    return exitCode;
}

} // extern "C"
