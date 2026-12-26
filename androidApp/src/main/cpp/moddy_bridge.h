#ifndef MODDY_LAUNCHER_BRIDGE_H
#define MODDY_LAUNCHER_BRIDGE_H

#include <jni.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

/**
 * Native bridge event ring-buffer types consumed by an LWJGL/GLFW Android stub
 * (e.g., PojavLauncher / AngelAura / custom glfwstub.so).
 */
enum ModdyInputEventType : int32_t {
    MODDY_EVENT_KEY = 1,
    MODDY_EVENT_CHAR = 2,
    MODDY_EVENT_MOUSE_BUTTON = 3,
    MODDY_EVENT_CURSOR_POS = 4,
    MODDY_EVENT_CURSOR_DELTA = 5,
    MODDY_EVENT_SCROLL = 6,
    MODDY_EVENT_SURFACE_RESIZE = 7,
};

struct ModdyInputEvent {
    int32_t type;
    int32_t i1;
    int32_t i2;
    int32_t i3;
    double d1;
    double d2;
};

/**
 * C ABI exports for external LWJGL/GLFW Android stubs to poll the active ANativeWindow
 * and queued input events from the Kotlin GameActivity without extra JNI hops.
 */
void* moddy_bridge_get_native_window(void);
int32_t moddy_bridge_get_surface_width(void);
int32_t moddy_bridge_get_surface_height(void);
int32_t moddy_bridge_poll_event(struct ModdyInputEvent* out_event);

#ifdef __cplusplus
}
#endif

#endif // MODDY_LAUNCHER_BRIDGE_H
