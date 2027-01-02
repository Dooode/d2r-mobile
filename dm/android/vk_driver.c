// See vk_driver.h
#include "vk_driver.h"
#include "vk_table.h"
#include <dlfcn.h>
#include <fcntl.h>
#include <limits.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>

#define LOG(...) fprintf(stderr, "vk driver: " __VA_ARGS__)
static char g_dir[600], g_library[80], g_hooks[600], g_notes[600], g_failed[300];
static int g_custom, g_left; static uint64_t g_draws;   // g_left: frames until the driver counts as working; g_draws: up to the last frame

static int note_path(char *path, size_t bytes, const char *name) { int n = snprintf(path, bytes, "%s/%s", g_notes, name); return n > 0 && (size_t)n < bytes; }

static void sync_notes(void) { int d = open(g_notes, O_RDONLY | O_DIRECTORY | O_CLOEXEC); if (d >= 0) { fsync(d); close(d); } }

// On the disk before it returns: the next thing may be a crash, or a frozen device that gets switched off
static int write_note(const char *name, const char *text) {
    char path[700], fresh[700];
    if (!note_path(path, sizeof path, name) || !note_path(fresh, sizeof fresh, "note.tmp")) return 0;
    int fd = open(fresh, O_WRONLY | O_CREAT | O_TRUNC | O_CLOEXEC, 0600); if (fd < 0) return 0;
    size_t n = strlen(text); int ok = write(fd, text, n) == (ssize_t)n && !fsync(fd);
    close(fd);
    if (!ok || rename(fresh, path)) { unlink(fresh); return 0; }
    sync_notes(); return 1;
}
static void remove_note(const char *name) { char path[700]; if (note_path(path, sizeof path, name) && !unlink(path)) sync_notes(); }

static int keep(char *to, size_t bytes, const char *from) { int n = snprintf(to, bytes, "%s", from ? from : ""); return n > 0 && (size_t)n < bytes; }

void dm_vk_driver_choose(const char *dir, const char *library, const char *hooks, const char *notes, const char *failed) {
    keep(g_failed, sizeof g_failed, failed);
    if (!keep(g_dir, sizeof g_dir, dir) || !keep(g_library, sizeof g_library, library) || !keep(g_hooks, sizeof g_hooks, hooks) || !keep(g_notes, sizeof g_notes, notes)) {
        LOG("the driver's folders are missing or too long\n"); g_library[0] = 0;
    }
}

int dm_vk_driver_open(void) {
    if (!g_library[0]) return 0;
    if (g_failed[0]) { LOG("%s/%s failed earlier (%s), so the system's driver is used\n", g_dir, g_library, g_failed); return 0; }
    // Without the note a crash would go unnoticed, and the app would crash at every start
    char text[32]; snprintf(text, sizeof text, "%d\n", getpid());
    if (!write_note("trying", text)) { LOG("can't write to %s, so the system's driver is used\n", g_notes); return 0; }
    LOG("loading %s/%s\n", g_dir, g_library);
    g_custom = 1; g_left = DM_VK_DRIVER_FRAMES; g_draws = 0;
    void *loader = dlopen("libdm_driverload.so", RTLD_NOW | RTLD_LOCAL);
    void *(*load)(const char *, const char *, const char *) = loader ? (void *(*)(const char *, const char *, const char *))dlsym(loader, "dm_driverload_open") : NULL;
    if (!load) { dm_vk_driver_give_up(loader ? "libdm_driverload.so lacks its function" : dlerror()); return 0; }
    char dir[sizeof g_dir + 1], missing[80], why[120];
    snprintf(dir, sizeof dir, "%s/", g_dir);
    void *vulkan = load(g_hooks, dir, g_library);
    if (!vulkan) { dm_vk_driver_give_up("this Android doesn't let the loader in"); return 0; }
    if (dm_vk_table_use(vulkan, missing, sizeof missing)) { snprintf(why, sizeof why, "it lacks %s", missing); dm_vk_driver_give_up(why); return 0; }
    return 1;
}

static int loaded(void) {
    char dir[PATH_MAX], want[PATH_MAX + 100], line[PATH_MAX + 200]; int hit = 0;
    if (!realpath(g_dir, dir)) return 0;
    snprintf(want, sizeof want, "%s/%s", dir, g_library);
    FILE *maps = fopen("/proc/self/maps", "re"); if (!maps) return 0;
    while (!hit && fgets(line, sizeof line, maps)) {
        char *path = strchr(line, '/'); if (!path) continue;
        path[strcspn(path, "\n")] = 0; hit = !strcmp(path, want);
    }
    fclose(maps); return hit;
}

const char *dm_vk_driver_problem(void) { return g_custom && !loaded() ? "Android could not load the library" : NULL; }

void dm_vk_driver_give_up(const char *reason) {
    if (!g_custom) return;
    g_custom = 0;
    LOG("%s failed (%s), using the system's\n", g_library, reason);
    char text[300], missing[80] = ""; snprintf(text, sizeof text - 1, "%s", reason);
    text[strcspn(text, "\r\n")] = 0; strcat(text, "\n");
    if (write_note("failed", text)) remove_note("trying");   // if not, `trying` stays and says it at the next start
    void *system = dlopen("libvulkan.so", RTLD_NOW | RTLD_LOCAL);
    if (!system || dm_vk_table_use(system, missing, sizeof missing)) { LOG("the system's driver is gone: %s\n", system ? missing : dlerror()); abort(); }
}

void dm_vk_driver_frame(uint64_t draws) {
    if (!g_custom || !g_left) return;
    uint64_t drawn = draws - g_draws; g_draws = draws;
    if (drawn < DM_VK_DRIVER_DRAWS || --g_left) return;
    remove_note("trying");
    LOG("%s works: %d frames of the 3D scene\n", g_library, DM_VK_DRIVER_FRAMES);
}
