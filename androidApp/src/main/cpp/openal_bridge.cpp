#include "openal_bridge.h"

#include <android/log.h>
#include <cstdlib>
#include <dlfcn.h>

#define LOG_TAG "ModdyOpenAL"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)

namespace {
void* g_openal_handle = nullptr;
} // namespace

extern "C" {

bool openal_bridge_init(const char* custom_openal_path) {
    // Prefer Android native low-latency audio backends (Oboe/AAudio, OpenSL ES)
    setenv("ALSOFT_DRIVERS", "oboe,opensl,null", 1);
    setenv("ALSOFT_LOGLEVEL", "1", 1);

    if (g_openal_handle != nullptr) return true;

    if (custom_openal_path != nullptr && custom_openal_path[0] != '\0') {
        g_openal_handle = dlopen(custom_openal_path, RTLD_NOW | RTLD_GLOBAL);
        if (g_openal_handle != nullptr) {
            LOGI("Loaded OpenAL Soft from %s", custom_openal_path);
            return true;
        }
        LOGW("Could not load OpenAL Soft at %s: %s", custom_openal_path, dlerror());
    }

    g_openal_handle = dlopen("libopenal.so", RTLD_NOW | RTLD_GLOBAL);
    if (g_openal_handle != nullptr) {
        LOGI("Loaded bundled libopenal.so");
        return true;
    }

    LOGW("OpenAL Soft (libopenal.so) not installed yet; game will run muted until installed in filesDir/natives/audio/libopenal.so");
    return false;
}

bool openal_bridge_is_loaded() {
    return g_openal_handle != nullptr;
}

void* openal_bridge_get_symbol(const char* name) {
    if (!g_openal_handle || !name) return nullptr;
    return dlsym(g_openal_handle, name);
}

} // extern "C"
