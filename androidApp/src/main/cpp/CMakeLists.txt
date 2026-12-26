cmake_minimum_required(VERSION 3.22.1)
project("moddy_bridge" LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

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

find_library(android-lib android)
find_library(log-lib log)
find_library(egl-lib EGL)
find_library(glesv2-lib GLESv2)

target_link_libraries(
    moddy_bridge
    ${android-lib}
    ${log-lib}
    ${egl-lib}
    ${glesv2-lib}
    dl
)
