cmake_minimum_required(VERSION 3.31)
project(timerroot_adb_pairing LANGUAGES C CXX)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
add_compile_options(-Werror=format -fdata-sections -ffunction-sections -fno-exceptions -fno-rtti -fno-threadsafe-statics)
find_package(boringssl REQUIRED CONFIG)

add_executable(libshizuku.so
    starter.cpp
    android.cpp
    misc.cpp
    selinux.cpp
    cgroup.cpp
)
target_link_libraries(libshizuku.so log)

add_library(adb SHARED
    adb_pairing.cpp
    misc.cpp
)
target_link_libraries(adb log boringssl::crypto_static)
