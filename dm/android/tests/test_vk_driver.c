// vk_driver.c with a made-up system: when the notes are written and removed, and which library the Vulkan calls go to
#include <assert.h>
#include <dlfcn.h>
#include <fcntl.h>
#include <limits.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <unistd.h>
static char root[PATH_MAX], maps[PATH_MAX];
static int system_vulkan, own_vulkan, loader, loads; static void *load_result, *calls_go_to; static const char *lacks;
static int exists(const char *name) { char p[PATH_MAX + 50]; snprintf(p, sizeof p, "%s/notes/%s", root, name); return !access(p, F_OK); }
static const char *text(const char *name) {
    static char b[400]; char p[PATH_MAX + 50]; snprintf(p, sizeof p, "%s/notes/%s", root, name);
    FILE *f = fopen(p, "r"); assert(f); b[fread(b, 1, sizeof b - 1, f)] = 0; fclose(f); return b;
}
static void *fake_load(const char *hooks, const char *dir, const char *library) {
    loads++; assert(!strcmp(hooks, "/hooks") && dir[strlen(dir) - 1] == '/' && !strcmp(library, "vulkan.x.so"));
    assert(exists("trying") && atoi(text("trying")) == getpid());   // before the driver gets a chance to crash
    return load_result;
}
static void *fake_dlopen(const char *name, int how) { (void)how; return !strcmp(name, "libvulkan.so") ? (void *)&system_vulkan : !strcmp(name, "libdm_driverload.so") ? (void *)&loader : NULL; }
static void *fake_dlsym(void *library, const char *name) { assert(library == &loader && !strcmp(name, "dm_driverload_open")); return (void *)fake_load; }
static FILE *fake_fopen(const char *path, const char *how) { return fopen(strcmp(path, "/proc/self/maps") ? path : maps, how); }
int dm_vk_table_use(void *library, char *missing, size_t bytes) {
    if (library == &own_vulkan && lacks) { snprintf(missing, bytes, "%s", lacks); return -1; }
    calls_go_to = library; return 0;
}
#define dlopen fake_dlopen
#define dlsym fake_dlsym
#define fopen fake_fopen
#include "../vk_driver.c"
#undef fopen

static uint64_t all;   // draws since the engine started
static void frame(int draws) { dm_vk_driver_frame(all += draws); }
static void choose(const char *failed) {
    all = 0;
    char dir[PATH_MAX + 20], notes[PATH_MAX + 20], p[PATH_MAX + 50];
    for (const char *const *n = (const char *const[]){"trying", "failed", NULL}; *n; n++) { snprintf(p, sizeof p, "%s/notes/%s", root, *n); unlink(p); }
    snprintf(dir, sizeof dir, "%s/driver", root); snprintf(notes, sizeof notes, "%s/notes", root);
    loads = 0; load_result = &own_vulkan; lacks = NULL; calls_go_to = &system_vulkan;
    dm_vk_driver_choose(dir, "vulkan.x.so", "/hooks", notes, failed);
}
static void map(const char *library) { FILE *f = fopen(maps, "w"); assert(f); fprintf(f, "7000-8000 r-xp 00000000 fe:01 1   /system/lib64/libc.so\n8000-9000 rw-p 0 0 0\n9000-a000 r-xp 0 fe:01 2      %s/driver/%s\n", root, library); fclose(f); }

int main(void) {
    char t[] = "/tmp/dm-vk-driver.XXXXXX", p[PATH_MAX + 50]; assert(mkdtemp(t) && realpath(t, root));
    snprintf(maps, sizeof maps, "%s/maps", root);
    snprintf(p, sizeof p, "%s/notes", root); assert(!mkdir(p, 0700)); snprintf(p, sizeof p, "%s/driver", root); assert(!mkdir(p, 0700));
    calls_go_to = &system_vulkan;
    assert(!dm_vk_driver_open() && !dm_vk_driver_problem()); frame(900); dm_vk_driver_give_up("x");   // nothing chosen
    assert(calls_go_to == &system_vulkan && !exists("trying") && !exists("failed"));

    choose(NULL); map("vulkan.x.so");   // a good one
    assert(dm_vk_driver_open() == 1 && calls_go_to == &own_vulkan && !dm_vk_driver_problem());
    frame(0);
    for (int i = 1; i < DM_VK_DRIVER_FRAMES; i++) { frame(900); frame(107); }   // the logo between them doesn't count
    assert(exists("trying")); frame(900); assert(!exists("trying") && !exists("failed")); frame(900);

    choose(NULL); map("vulkan.other.so");   // Android's loader took the device's driver without a word
    assert(dm_vk_driver_open() == 1 && dm_vk_driver_problem()); dm_vk_driver_give_up("two\nlines");
    assert(calls_go_to == &system_vulkan && !exists("trying") && !strcmp(text("failed"), "two\n") && !dm_vk_driver_problem());
    for (int i = 0; i <= DM_VK_DRIVER_FRAMES; i++) frame(900);
    assert(exists("failed"));

    choose(NULL); load_result = NULL; assert(!dm_vk_driver_open() && loads == 1 && calls_go_to == &system_vulkan && exists("failed") && !exists("trying"));
    choose(NULL); lacks = "vkCmdDraw"; assert(!dm_vk_driver_open() && calls_go_to == &system_vulkan && !strcmp(text("failed"), "it lacks vkCmdDraw\n"));
    choose(NULL); assert(dm_vk_driver_open() == 1); memset(p, 'x', sizeof p); p[sizeof p - 1] = 0; dm_vk_driver_give_up(p); assert(strlen(text("failed")) == 299);
    choose("it crashed"); assert(!dm_vk_driver_open() && !loads && !exists("trying"));   // failed at an earlier start
    choose(NULL); snprintf(p, sizeof p, "%s/notes", root); assert(!rmdir(p)); assert(!dm_vk_driver_open() && !loads && calls_go_to == &system_vulkan);   // no note, no driver
    unlink(maps); snprintf(p, sizeof p, "%s/driver", root); rmdir(p); rmdir(root);
    puts("vk_driver ok"); return 0;
}
