#   Copyright (C) 2026 LEIDOS.
#
#   Licensed under the Apache License, Version 2.0 (the "License");
#   you may not use this file except in compliance with the License.
#   You may obtain a copy of the License at
#
#       http://www.apache.org/licenses/LICENSE-2.0
#
#   Unless required by applicable law or agreed to in writing, software
#   distributed under the License is distributed on an "AS IS" BASIS,
#   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
#   See the License for the specific language governing permissions and
#   limitations under the License.

# CARMA build of libasnapplication.so.
#
# Same C API as the main build (../src/convert.c), but compiled against STOL's J2735 2024 library
# (stol-j2735-2024-carma), which adds the CARMA Traffic Control Request (TCR) and Traffic Control
# Message (TCM). The main build in ../CMakeLists.txt is not changed.
#
# Needs the stol-j2735-2024-carma-1 package from the STOL apt repository (installs to /opt/carma).
#
#   cmake -S carma -B build-carma
#   cmake --build build-carma
#   ctest --test-dir build-carma --output-on-failure
#   cmake --install build-carma --prefix <output folder>
#
# The output folder gets libasnapplication.so and the stol-j2735 library it needs, side by side.

# 3.22 so it builds on Ubuntu 22.04, the base of the CARMA Cloud image.
cmake_minimum_required(VERSION 3.22)
project(asnapplication_carma LANGUAGES C DESCRIPTION "libasnapplication.so with CARMA TCR and TCM")

# The stol-j2735 package installs its CMake files to <CARMA_OPT_DIR>/cmake.
set(CARMA_OPT_DIR "/opt/carma" CACHE PATH "Install folder of the stol-j2735 package")
find_package(stol-j2735-2024-carma CONFIG REQUIRED PATHS "${CARMA_OPT_DIR}/cmake" NO_DEFAULT_PATH)

set(STOL_TARGET ::stol-j2735-2024-carma)
get_target_property(STOL_INCLUDE_ROOT ${STOL_TARGET} INTERFACE_INCLUDE_DIRECTORIES)
set(STOL_INCLUDE "${STOL_INCLUDE_ROOT}/stol-j2735-2024-carma")
if(NOT EXISTS "${STOL_INCLUDE}/MessageFrame.h")
    message(FATAL_ERROR "MessageFrame.h not found in ${STOL_INCLUDE}")
endif()

# convert.c includes "../generated-files/2024/asn_application.h". Copy it into the build folder and
# point that path at the stol-j2735 headers, so it can't pick up the main build's generated files.
set(FFM_DIR "${CMAKE_CURRENT_BINARY_DIR}/ffm")
configure_file(../src/convert.c "${FFM_DIR}/src/convert.c" COPYONLY)
configure_file(../src/convert.h "${FFM_DIR}/src/convert.h" COPYONLY)
file(MAKE_DIRECTORY "${FFM_DIR}/generated-files")
file(CREATE_LINK "${STOL_INCLUDE}" "${FFM_DIR}/generated-files/2024" SYMBOLIC)

add_library(asnapplication SHARED
    "${FFM_DIR}/src/convert.c"
    pdu_collection.c
)
target_include_directories(asnapplication PRIVATE "${FFM_DIR}/src" "${STOL_INCLUDE}")
target_link_libraries(asnapplication PRIVATE ${STOL_TARGET})
target_link_options(asnapplication PRIVATE -Wl,--no-undefined)
# Find the stol-j2735 library in the same folder ($ORIGIN), in the build folder and after install.
set_target_properties(asnapplication PROPERTIES
    BUILD_WITH_INSTALL_RPATH ON
    INSTALL_RPATH "\$ORIGIN"
)
add_custom_command(TARGET asnapplication POST_BUILD
    COMMAND ${CMAKE_COMMAND} -E copy "$<TARGET_FILE:${STOL_TARGET}>" "$<TARGET_FILE_DIR:asnapplication>"
)

install(TARGETS asnapplication LIBRARY DESTINATION .)
install(FILES "$<TARGET_FILE:${STOL_TARGET}>" DESTINATION .)

# Tests: sample TCR and TCM, TCM sizes, and bad input.
enable_testing()
add_executable(convert_test test/convert_test.c)
target_include_directories(convert_test PRIVATE "${FFM_DIR}/src")
target_link_libraries(convert_test PRIVATE asnapplication)
add_test(NAME convert_test COMMAND convert_test "${CMAKE_CURRENT_SOURCE_DIR}/test/samples")
