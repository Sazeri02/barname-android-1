cmake_minimum_required(VERSION 3.22.1)
project(prism LANGUAGES CXX)

find_package(oboe REQUIRED CONFIG)

add_library(prism SHARED
        jni_bridge.cpp
        AudioEngine.cpp
        dsp/Synth.cpp)

target_include_directories(prism PRIVATE ${CMAKE_CURRENT_SOURCE_DIR})

# The DSP runs on the audio thread, so it is optimised even in debug builds.
target_compile_options(prism PRIVATE -O3 -Wall -Wextra)

target_link_libraries(prism PRIVATE oboe::oboe android log)

# Align to 16 KB pages, required for apps targeting Android 15+ devices.
target_link_options(prism PRIVATE "-Wl,-z,max-page-size=16384")
