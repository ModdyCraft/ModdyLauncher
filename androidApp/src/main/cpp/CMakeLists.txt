cmake_minimum_required(VERSION 3.22.1)
project(moddy_bridge LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_C_STANDARD 11)

find_library(log-lib log)
find_library(android-lib android)
find_library(egl-lib EGL)
find_library(glesv2-lib GLESv2)

# Core JNI + ANativeWindow + JLI_Launch + stdout/stderr pipe bridge
add_library(
    moddy_bridge
    SHARED
    moddy_bridge.cpp
)

target_include_directories(
    moddy_bridge
    PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}
)

target_link_libraries(
    moddy_bridge
    ${android-lib}
    ${log-lib}
    dl
)

# Android EGL + ANativeWindow GLFW 3.3 implementation for LWJGL 3
add_library(
    glfw
    SHARED
    moddy_glfw_android.cpp
)

target_include_directories(
    glfw
    PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}
)

target_link_libraries(
    glfw
    moddy_bridge
    ${egl-lib}
    ${glesv2-lib}
    ${android-lib}
    ${log-lib}
    dl
)
