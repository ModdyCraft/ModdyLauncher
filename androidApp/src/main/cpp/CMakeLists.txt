cmake_minimum_required(VERSION 3.22.1)
project(moddy_android_native LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

find_library(LOG_LIB log REQUIRED)
find_library(ANDROID_LIB android REQUIRED)
find_library(EGL_LIB EGL REQUIRED)
find_library(GLESV3_LIB GLESv3 REQUIRED)
find_library(DL_LIB dl REQUIRED)

# 1. Modular Graphics Renderer Bridge (GL4ES / Zink-Turnip / EGL + ANativeWindow)
add_library(moddy_gl_bridge SHARED
    gl_bridge.cpp
)
target_include_directories(moddy_gl_bridge PUBLIC ${CMAKE_CURRENT_SOURCE_DIR})
target_link_libraries(moddy_gl_bridge
    ${ANDROID_LIB}
    ${EGL_LIB}
    ${GLESV3_LIB}
    ${DL_LIB}
    ${LOG_LIB}
)

# 2. LWJGL3-compatible GLFW Window & Input Bridge (Touch/Overlay -> GLFW callbacks)
add_library(moddy_glfw SHARED
    glfw_bridge.cpp
)
target_include_directories(moddy_glfw PUBLIC ${CMAKE_CURRENT_SOURCE_DIR})
target_link_libraries(moddy_glfw
    moddy_gl_bridge
    ${ANDROID_LIB}
    ${LOG_LIB}
)

# 3. Audio Bridge (OpenAL Soft / AAudio / OpenSL ES)
add_library(moddy_openal_bridge SHARED
    openal_bridge.cpp
)
target_include_directories(moddy_openal_bridge PUBLIC ${CMAKE_CURRENT_SOURCE_DIR})
target_link_libraries(moddy_openal_bridge
    ${DL_LIB}
    ${LOG_LIB}
)

# 4. JVM Embedded Launcher & JNI Bridge (dlopen libjvm.so -> JNI_CreateJavaVM)
add_library(moddy_jni_bridge SHARED
    jvm_launcher.cpp
)
target_include_directories(moddy_jni_bridge PUBLIC ${CMAKE_CURRENT_SOURCE_DIR})
target_link_libraries(moddy_jni_bridge
    moddy_gl_bridge
    moddy_glfw
    moddy_openal_bridge
    ${ANDROID_LIB}
    ${DL_LIB}
    ${LOG_LIB}
)
