// Which library the app's Vulkan calls go to. The functions themselves are generated: tools/gen_vk_table.py
#pragma once
#include <stddef.h>
#ifdef __cplusplus
extern "C" {
#endif
// Points every Vulkan function of the app at `library` (from dlopen). 0 = done. If the library lacks one of them, nothing changes, its
// name is in `missing`, and the result is -1. No other thread may be in a Vulkan call meanwhile: call it before vkCreateInstance, or
// after the instance is destroyed. When the app loads, the system's libvulkan.so is set.
int dm_vk_table_use(void *library, char *missing, size_t bytes);
#ifdef __cplusplus
}
#endif
