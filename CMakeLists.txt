cmake_minimum_required(VERSION 3.20)
project(osm2sync LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

if(NOT CMAKE_BUILD_TYPE)
    set(CMAKE_BUILD_TYPE Release CACHE STRING "Build type" FORCE)
endif()

add_compile_options(-Wall -Wextra -Wpedantic)

find_package(Threads REQUIRED)
find_package(ZLIB REQUIRED)
find_package(EXPAT REQUIRED)
find_package(BZip2 QUIET)
find_package(GTest REQUIRED)

include(FetchContent)

FetchContent_Declare(
    protozero
    GIT_REPOSITORY https://github.com/mapbox/protozero.git
    GIT_TAG        v1.7.1
    GIT_SHALLOW    TRUE
)
FetchContent_Declare(
    libosmium
    GIT_REPOSITORY https://github.com/osmcode/libosmium.git
    GIT_TAG        v2.20.0
    GIT_SHALLOW    TRUE
)
FetchContent_Declare(
    libdeflate
    GIT_REPOSITORY https://github.com/ebiggers/libdeflate.git
    GIT_TAG        v1.22
    GIT_SHALLOW    TRUE
)

set(LIBDEFLATE_BUILD_GZIP OFF CACHE BOOL "" FORCE)
set(LIBDEFLATE_BUILD_SHARED_LIB OFF CACHE BOOL "" FORCE)
set(LIBDEFLATE_BUILD_STATIC_LIB ON CACHE BOOL "" FORCE)
set(LIBDEFLATE_BUILD_TESTS OFF CACHE BOOL "" FORCE)

FetchContent_Populate(protozero)
FetchContent_Populate(libosmium)
FetchContent_MakeAvailable(libdeflate)

add_library(osm2sync_deps INTERFACE)
target_include_directories(osm2sync_deps INTERFACE
    ${CMAKE_CURRENT_SOURCE_DIR}/include
    ${protozero_SOURCE_DIR}/include
    ${libosmium_SOURCE_DIR}/include
)
target_link_libraries(osm2sync_deps INTERFACE
    libdeflate_static
    ZLIB::ZLIB
    EXPAT::EXPAT
    Threads::Threads
)
if(BZIP2_FOUND)
    target_link_libraries(osm2sync_deps INTERFACE BZip2::BZip2)
endif()

find_package(Python3 REQUIRED COMPONENTS Interpreter)
set(GENERATED_ISO_HEADER "${CMAKE_CURRENT_BINARY_DIR}/generated/iso_tables.hpp")
add_custom_command(
    OUTPUT "${GENERATED_ISO_HEADER}"
    COMMAND "${Python3_EXECUTABLE}" "${CMAKE_CURRENT_SOURCE_DIR}/scripts/gen_iso_tables.py"
            --out "${GENERATED_ISO_HEADER}"
    DEPENDS "${CMAKE_CURRENT_SOURCE_DIR}/scripts/gen_iso_tables.py"
            /usr/share/iso-codes/json/iso_3166-1.json
            /usr/share/iso-codes/json/iso_3166-2.json
    COMMENT "Generating ISO 3166-1/2 lookup tables"
)

# Core library (codecs, routing semantics, tile spiller)
add_library(osm2sync_core STATIC
    src/core/codec.cpp
    src/core/routing_semantics.cpp
    src/core/tile_spiller.cpp
    "${GENERATED_ISO_HEADER}"
)
target_include_directories(osm2sync_core PRIVATE "${CMAKE_CURRENT_BINARY_DIR}/generated")
target_link_libraries(osm2sync_core PUBLIC osm2sync_deps)

# OSM PBF reader + mmap node store + admin spatial index
add_library(osm2sync_osm STATIC
    src/osm/osm_reader.cpp
)
target_link_libraries(osm2sync_osm PUBLIC osm2sync_core)

# Minimap compiler
add_library(osm2sync_minimap STATIC
    src/minimap/minimap_compiler.cpp
)
target_link_libraries(osm2sync_minimap PUBLIC osm2sync_core)

# POI / TMDB compiler
add_library(osm2sync_poi STATIC
    src/poi/poi_compiler.cpp
)
target_link_libraries(osm2sync_poi PUBLIC osm2sync_core)

# LMORE & 5-level CH compiler
add_library(osm2sync_lmore STATIC
    src/lmore/lmore_compiler.cpp
)
target_link_libraries(osm2sync_lmore PUBLIC osm2sync_core)

# AC compiler
add_library(osm2sync_ac STATIC
    src/ac/ac_compiler.cpp
)
target_link_libraries(osm2sync_ac PUBLIC osm2sync_core)

# Packager + pipeline
add_library(osm2sync_card STATIC
    src/card/packager.cpp
    src/card/pipeline.cpp
)
target_link_libraries(osm2sync_card PUBLIC
    osm2sync_osm
    osm2sync_minimap
    osm2sync_poi
    osm2sync_lmore
    osm2sync_ac
)

# CLI executable
add_executable(osm2sync
    src/cli/main.cpp
)
target_link_libraries(osm2sync PRIVATE osm2sync_card)

# Unit tests
enable_testing()

function(add_osm2sync_test name src)
    add_executable(${name} ${src})
    target_link_libraries(${name} PRIVATE osm2sync_card GTest::gtest_main)
    add_test(NAME ${name} COMMAND ${name})
endfunction()

add_osm2sync_test(test_codec tests/test_codec.cpp)
add_osm2sync_test(test_osm_reader tests/test_osm_reader.cpp)
add_osm2sync_test(test_minimap tests/test_minimap.cpp)
add_osm2sync_test(test_poi tests/test_poi.cpp)
add_osm2sync_test(test_lmore tests/test_lmore.cpp)
add_osm2sync_test(test_ac tests/test_ac.cpp)
