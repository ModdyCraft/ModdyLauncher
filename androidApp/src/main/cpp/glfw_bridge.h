#pragma once

#include <cstdint>

#ifdef __cplusplus
extern "C" {
#endif

// Feed Android touch/overlay events into the thread-safe GLFW event queue.
void moddy_glfw_push_key(int key, int scancode, int action, int mods);
void moddy_glfw_push_char(unsigned int codepoint);
void moddy_glfw_push_cursor_pos(double xpos, double ypos);
void moddy_glfw_push_mouse_button(int button, int action, int mods);
void moddy_glfw_push_scroll(double xoffset, double yoffset);
void moddy_glfw_push_resize(int width, int height);
void moddy_glfw_request_close();

#ifdef __cplusplus
}
#endif
