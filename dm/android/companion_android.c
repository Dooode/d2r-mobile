// Second screen companion, Android side: puts the map pictures of the Vulkan engine (dm/gfx/vulkan/engine/xbg_companion.h) into the surface of
// CompanionPresentation.java. One thread of its own, so neither the game nor the main screen ever waits for the second screen.
// The surface is filled by the CPU: a second swapchain would share the queue with the main screen (vulkan_present.cpp has one window and one queue).
#include <android/native_window_jni.h>
#include <pthread.h>
#include <stdatomic.h>
#include <string.h>
#include <sys/resource.h>
#include <unistd.h>
#include "dm_companion.h"
#include "dm_uiscreen.h"
#include "hle.h"
#include "../gfx/vulkan/engine/xbg_game.h"

static pthread_t g_thread; static int g_running;   // UI thread only
static _Atomic int g_stop, g_shown;                // g_shown: pictures since the surface came
static ANativeWindow *g_window;

static int post(ANativeWindow *w, const uint8_t *from, uint32_t width, uint32_t height) {
    ANativeWindow_Buffer b;
    if (ANativeWindow_lock(w, &b, NULL)) return 0;
    const int ok = b.format == WINDOW_FORMAT_RGBX_8888 && b.width == (int32_t)width && b.height == (int32_t)height && b.stride >= b.width;
    if (ok) for (uint32_t y = 0; y < height; y++) memcpy((uint8_t *)b.bits + (size_t)y * (size_t)b.stride * 4, from + (size_t)y * width * 4, (size_t)width * 4);
    return !ANativeWindow_unlockAndPost(w) && ok;
}
static void *run(void *arg) {
    ANativeWindow *w = arg; unsigned failed = 0;
    pthread_setname_np(pthread_self(), "dm-companion"); setpriority(PRIO_PROCESS, (id_t)gettid(), 4);   // below the game's threads
    while (!atomic_load(&g_stop)) {
        uint32_t width, height; const void *p = xbg_companion_take(200, &width, &height);
        if (!p) continue;
        const int ok = post(w, p, width, height); xbg_companion_give_back();
        if (ok) { if (atomic_fetch_add(&g_shown, 1) == 0) LOG("companion: first map picture on the second screen, %ux%u", width, height); }
        else { if (failed++ < 3) LOG("【红】companion: could not write to the second screen's surface"); usleep(100000); }
    }
    return NULL;
}
// surface = NULL: the second screen is gone
JNIEXPORT void JNICALL Java_com_xiaoboluo_d2r_CompanionPresentation_nativeSurface(JNIEnv *env, jclass cls, jobject surface, jint width, jint height) {
    (void)cls;
    if (g_running) { atomic_store(&g_stop, 1); xbg_companion_size(0, 0); pthread_join(g_thread, NULL); g_running = 0; ANativeWindow_release(g_window); g_window = NULL; }
    dm_companion_enable(0); atomic_store(&g_shown, 0); atomic_store(&g_stop, 0);
    if (!surface || width <= 0 || height <= 0) return;
    g_window = ANativeWindow_fromSurface(env, surface); if (!g_window) return;
    if (ANativeWindow_setBuffersGeometry(g_window, width, height, WINDOW_FORMAT_RGBX_8888) || pthread_create(&g_thread, NULL, run, g_window)) {
        LOG("【红】companion: no map on the second screen, its surface can't be written"); ANativeWindow_release(g_window); g_window = NULL; return; }
    g_running = 1; xbg_companion_size((uint32_t)width, (uint32_t)height); dm_companion_enable(1);
    LOG("companion: second screen %dx%d", width, height);
}
// -1 = outside a game, otherwise the number of map pictures shown so far
JNIEXPORT jint JNICALL Java_com_xiaoboluo_d2r_CompanionPresentation_nativeState(JNIEnv *env, jclass cls) { (void)env; (void)cls; return dm_uiscreen_ingame() ? atomic_load(&g_shown) : -1; }
