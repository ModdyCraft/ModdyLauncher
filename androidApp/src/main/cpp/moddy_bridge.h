#ifndef MODDY_BRIDGE_H
#define MODDY_BRIDGE_H

#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

typedef enum ModdyEventType {
    MODDY_EVENT_KEY = 1,
    MODDY_EVENT_CHAR = 2,
    MODDY_EVENT_MOUSE_BUTTON = 3,
    MODDY_EVENT_CURSOR_POS = 4,
    MODDY_EVENT_CURSOR_DELTA = 5,
    MODDY_EVENT_SCROLL = 6,
    MODDY_EVENT_SURFACE_RESIZE = 7,
    MODDY_EVENT_SURFACE_RECREATED = 8,
} ModdyEventType;

typedef struct ModdyInputEvent {
    int32_t type;
    int32_t code;
    int32_t action;
    int32_t mods;
    double x;
    double y;
} ModdyInputEvent;

// C ABI consumed by Android libglfw.so / LWJGL 3
void* moddy_bridge_get_native_window(void);
void* moddy_bridge_acquire_native_window(void);
void moddy_bridge_release_native_window(void* window);
int32_t moddy_bridge_get_surface_width(void);
int32_t moddy_bridge_get_surface_height(void);
void* moddy_bridge_get_renderer_handle(void);
const char* moddy_bridge_get_renderer_path(void);
int32_t moddy_bridge_poll_event(ModdyInputEvent* out_event);
void moddy_bridge_set_cursor_grabbed(int32_t grabbed);
void moddy_bridge_emit_log(const char* line);

#ifdef __cplusplus
}
#endif

#endif // MODDY_BRIDGE_H
