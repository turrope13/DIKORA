cmake_minimum_required(VERSION 3.22.1)

project("dikora_llama_jni" VERSION 1.0.0 LANGUAGES C CXX)

set(CMAKE_C_STANDARD 11)
set(CMAKE_C_STANDARD_REQUIRED TRUE)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED TRUE)

# Target Android ABI optimizations (Standard ARM64 baseline for maximum device compatibility)
if(DEFINED ANDROID_ABI)
    if(ANDROID_ABI STREQUAL "arm64-v8a")
        set(CMAKE_C_FLAGS "${CMAKE_C_FLAGS} -O3")
        set(CMAKE_CXX_FLAGS "${CMAKE_CXX_FLAGS} -O3")
    elseif(ANDROID_ABI STREQUAL "x86_64")
        set(CMAKE_C_FLAGS "${CMAKE_C_FLAGS} -O3")
        set(CMAKE_CXX_FLAGS "${CMAKE_CXX_FLAGS} -O3")
    endif()
endif()

# llama.cpp build options when embedded
set(LLAMA_BUILD_TESTS OFF CACHE BOOL "Build tests" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "Build examples" FORCE)
set(LLAMA_BUILD_SERVER OFF CACHE BOOL "Build server" FORCE)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "Build shared libs" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "Disable -march=native" FORCE)

# DIKORA ships one JNI library. Link the NDK runtimes into it so they inherit
# the same ELF page alignment as the application code.
if(ANDROID)
    execute_process(
        COMMAND "${CMAKE_CXX_COMPILER}" "--target=${CMAKE_CXX_COMPILER_TARGET}" --print-file-name=libomp.a
        OUTPUT_VARIABLE DIKORA_OPENMP_ARCHIVE
        OUTPUT_STRIP_TRAILING_WHITESPACE
        COMMAND_ERROR_IS_FATAL ANY
    )
    if(NOT EXISTS "${DIKORA_OPENMP_ARCHIVE}")
        message(FATAL_ERROR "The NDK static OpenMP runtime could not be located")
    endif()
    set(OpenMP_omp_LIBRARY "${DIKORA_OPENMP_ARCHIVE}" CACHE FILEPATH "Android OpenMP runtime" FORCE)
endif()

# Upstream llama.cpp commit: c07d437bbd417f42b122e767ad42b3298767dca0 (release b4445)
if(EXISTS "${CMAKE_CURRENT_SOURCE_DIR}/llama.cpp/CMakeLists.txt")
    add_subdirectory("${CMAKE_CURRENT_SOURCE_DIR}/llama.cpp" llama_build EXCLUDE_FROM_ALL)
    set(LLAMA_INCLUDE_DIRS
        "${CMAKE_CURRENT_SOURCE_DIR}/llama.cpp/include"
        "${CMAKE_CURRENT_SOURCE_DIR}/llama.cpp/ggml/include"
    )
else()
    include(FetchContent)
    FetchContent_Declare(
        llama_cpp_upstream
        GIT_REPOSITORY https://github.com/ggml-org/llama.cpp.git
        GIT_TAG c07d437bbd417f42b122e767ad42b3298767dca0
    )
    FetchContent_MakeAvailable(llama_cpp_upstream)
    set(LLAMA_INCLUDE_DIRS
        "${llama_cpp_upstream_SOURCE_DIR}/include"
        "${llama_cpp_upstream_SOURCE_DIR}/ggml/include"
    )
endif()

add_library(dikora_llama_jni SHARED
    llama_jni.cpp
)

target_include_directories(dikora_llama_jni PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}
    ${LLAMA_INCLUDE_DIRS}
)

if(ANDROID)
    target_link_options(dikora_llama_jni PRIVATE "LINKER:-z,max-page-size=16384" "LINKER:--exclude-libs,ALL")
    find_library(log-lib log)
    find_library(android-lib android)
    target_link_libraries(dikora_llama_jni PRIVATE
        llama
        ggml
        ${log-lib}
        ${android-lib}
    )
else()
    target_link_libraries(dikora_llama_jni PRIVATE
        llama
        ggml
    )
endif()
