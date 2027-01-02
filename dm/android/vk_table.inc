// The part of the generated vk_table.c that is the same for every table: filling it. Included at its end (tools/gen_vk_table.py)
#include <dlfcn.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

int dm_vk_table_use(void *library, char *missing, size_t bytes) {
    PFN_vkVoidFunction found[COUNT];
    for (int i = 0; i < COUNT; i++) {
        found[i] = (PFN_vkVoidFunction)dlsym(library, names[i]);
        if (!found[i]) { if (missing && bytes) snprintf(missing, bytes, "%s", names[i]); return -1; }
    }
    memcpy(table, found, sizeof table);
    return 0;
}

// As if the app were linked against it: there from the start, and without it the app can't run
__attribute__((constructor)) static void use_system(void) {
    void *system = dlopen("libvulkan.so", RTLD_NOW | RTLD_LOCAL);
    char missing[64] = "";
    if (system && !dm_vk_table_use(system, missing, sizeof missing)) return;
    fprintf(stderr, "Vulkan: %s\n", system ? missing : dlerror());
    abort();
}
