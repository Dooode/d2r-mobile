# The compiled parts of the Python runtime for the pack build, see build_runtime.sh. SRC holds the unpacked sources, PY_INCLUDE the headers of Python 3.14,
# PY_LIB its library (Android only), SUFFIX the ending of extension modules. Everything lands in the build folder under site-packages/.
cmake_minimum_required(VERSION 3.22)
project(pack_python C)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)
set(CMAKE_C_VISIBILITY_PRESET hidden)
set(DM ${CMAKE_CURRENT_SOURCE_DIR}/../..)
set(SITE ${CMAKE_BINARY_DIR}/site-packages)

# Pillow's two libraries: zlib-ng in the version and mode of Pillow's own packages, because it decides the bytes of every PNG file, and FreeType.
# Pillow's packages have more (JPEG, WebP, TIFF, HarfBuzz, ...), but the pack's pictures are PNG and DDS, and the fonts are plain TrueType
set(BUILD_SHARED_LIBS OFF)
foreach(o ZLIB_COMPAT FT_DISABLE_ZLIB FT_DISABLE_BZIP2 FT_DISABLE_PNG FT_DISABLE_HARFBUZZ FT_DISABLE_BROTLI)
  set(${o} ON CACHE BOOL "" FORCE)
endforeach()
foreach(o BUILD_TESTING WITH_GTEST WITH_GZFILEOP)
  set(${o} OFF CACHE BOOL "" FORCE)
endforeach()
add_subdirectory(${SRC}/zlib-ng zlib-ng EXCLUDE_FROM_ALL)
add_subdirectory(${SRC}/freetype freetype EXCLUDE_FROM_ALL)

function(python_module name)   # name with dots, then sources, INCLUDE folders, DEFINE and LIBS
  cmake_parse_arguments(A "" "" "LIBS;INCLUDE;DEFINE" ${ARGN})
  string(REGEX REPLACE "^(.*)\\.([^.]*)$" "\\1;\\2" parts ".${name}")
  list(GET parts 0 package)
  list(GET parts 1 file)
  string(REPLACE "." "/" package "${package}")
  string(REPLACE "." "_" target "py_${name}")
  add_library(${target} MODULE ${A_UNPARSED_ARGUMENTS})
  target_include_directories(${target} PRIVATE ${A_INCLUDE} ${PY_INCLUDE})
  target_compile_definitions(${target} PRIVATE ${A_DEFINE})
  set_target_properties(${target} PROPERTIES PREFIX "" OUTPUT_NAME "${file}" SUFFIX "${SUFFIX}" LIBRARY_OUTPUT_DIRECTORY "${SITE}${package}")
  if(APPLE)
    target_link_options(${target} PRIVATE -undefined dynamic_lookup)
  else()
    target_link_libraries(${target} PRIVATE ${PY_LIB} m)
    target_link_options(${target} PRIVATE -Wl,--exclude-libs,ALL -Wl,--no-undefined)   # two zlibs in one process: neither may see the other
  endif()
  target_link_libraries(${target} PRIVATE ${A_LIBS})
endfunction()

file(GLOB imaging ${SRC}/pillow/src/libImaging/*.c)
set(P ${SRC}/pillow/src)
python_module(PIL._imaging ${P}/_imaging.c ${P}/decode.c ${P}/encode.c ${P}/map.c ${P}/display.c ${P}/outline.c ${P}/path.c ${imaging}
              INCLUDE ${P} ${P}/libImaging DEFINE HAVE_LIBZ PILLOW_VERSION="${PILLOW}" LIBS zlib-ng)
python_module(PIL._imagingft ${P}/_imagingft.c ${P}/libImaging/Mode.c INCLUDE ${P} ${P}/libImaging DEFINE PILLOW_VERSION="${PILLOW}" LIBS freetype)
python_module(PIL._imagingmath ${P}/_imagingmath.c ${P}/libImaging/Mode.c INCLUDE ${P} ${P}/libImaging DEFINE PILLOW_VERSION="${PILLOW}")
python_module(PIL._imagingmorph ${P}/_imagingmorph.c INCLUDE ${P} ${P}/libImaging DEFINE PILLOW_VERSION="${PILLOW}")

# Python's own zlib module, with the original zlib. It packs the overlay archives. Android's zlib is a fork; the one in macOS packs like the original
file(GLOB zlib ${SRC}/zlib/*.c)
list(FILTER zlib EXCLUDE REGEX "/gz[a-z]*\\.c$")
python_module(zlib ${SRC}/python/Modules/zlibmodule.c ${zlib} INCLUDE ${SRC}/zlib ${PY_INCLUDE}/internal DEFINE Py_BUILD_CORE_MODULE HAVE_UNISTD_H HAVE_STDARG_H)

set(L ${SRC}/lz4)
python_module(lz4._version ${L}/lz4/_version.c ${L}/lz4libs/lz4.c INCLUDE ${L}/lz4libs)
python_module(lz4.block._block ${L}/lz4/block/_block.c ${L}/lz4libs/lz4.c ${L}/lz4libs/lz4hc.c INCLUDE ${L}/lz4libs)

# Only ARM64: the pack build disassembles nothing else
file(GLOB capstone ${SRC}/capstone/src/*.c ${SRC}/capstone/src/arch/AArch64/*.c)
add_library(capstone SHARED ${capstone})
target_include_directories(capstone PRIVATE ${SRC}/capstone/src/include)
target_compile_definitions(capstone PRIVATE CAPSTONE_HAS_ARM64 CAPSTONE_USE_SYS_DYN_MEM CAPSTONE_SHARED)
set_target_properties(capstone PROPERTIES C_VISIBILITY_PRESET default LIBRARY_OUTPUT_DIRECTORY ${SITE}/capstone/lib)

# The project's texture code, which the picture scripts otherwise compile with clang while they run (DM_DESWIZZLE_LIB)
add_library(deswizzle SHARED ${DM}/gfx/tex/nvn_deswizzle.c ${DM}/gfx/nvn/nvn_tex.c)
target_include_directories(deswizzle PRIVATE ${DM}/gfx/nvn ${DM}/gfx/tex)
set_target_properties(deswizzle PROPERTIES C_VISIBILITY_PRESET default)

# The network for the item pictures (DM_SHARPEN_LIB). Without fused multiply-add, or the handheld's pictures differ from a computer's
add_library(sharpen SHARED ${DM}/android/tools/sharpen/sharpen.c)
target_compile_options(sharpen PRIVATE -ffp-contract=off)

if(NOT APPLE)
  add_executable(python3 launcher.c)
  target_include_directories(python3 PRIVATE ${PY_INCLUDE})
  target_link_libraries(python3 PRIVATE ${PY_LIB})
  target_link_options(python3 PRIVATE -Wl,-rpath,$ORIGIN)
  set_target_properties(python3 PROPERTIES SKIP_BUILD_RPATH ON)
endif()
