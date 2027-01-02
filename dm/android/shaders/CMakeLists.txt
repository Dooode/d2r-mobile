# dmsh_run, the test program of the on-device shader build (docs/fork/plans/on-device-build-phase-1.md). Not part of the app. Built by build_xlate.sh.
cmake_minimum_required(VERSION 3.22)
project(dmsh_run CXX)
add_subdirectory(${CMAKE_CURRENT_SOURCE_DIR}/../../third_party/spirv-tools ${CMAKE_CURRENT_BINARY_DIR}/spirv-tools)
find_package(Threads REQUIRED)
add_executable(dmsh_run dmsh_run.cpp dmsh_shaders.cpp)
target_link_libraries(dmsh_run PRIVATE dm_spirv_opt Threads::Threads ${CMAKE_DL_LIBS})
target_compile_options(dmsh_run PRIVATE -O2 -g0 -Wall -Wextra)
