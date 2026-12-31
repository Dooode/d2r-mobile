// Second screen companion, Android side: puts the map pictures of the Vulkan engine (dm/gfx/vulkan/engine/xbg_companion.h) into the surface of
// CompanionPresentation.java. One thread of its own, so neither the game nor the main screen ever waits for the second screen.
// The surface is filled by the CPU: a second swapchain would share the queue with the main screen (vulkan_present.cpp has one window and one queue).
#include <android/native_window_jni.h>
#include <pthread.h>
#include <stdatomic.h>
#include <string.h>
#include <sys/resource.h>
#include <unistd.h>
#include "dm_actions.h"
#include "dm_companion.h"
#include "dm_uiscreen.h"
#include "dm_movie.h"
#include "hle.h"
#include "../gfx/vulkan/engine/xbg_game.h"
void dm_tp_request(void);   // dm_freetp.c

static pthread_t g_thread; static int g_running;   // UI thread only
static _Atomic int g_stop, g_shown;                // g_shown: pictures since the surface came
static ANativeWindow *g_window; static uint32_t g_w, g_h;   // set before the thread starts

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
        if (width != g_w || height != g_h) { xbg_companion_give_back(); continue; }   // the last picture of the size before
        const int ok = post(w, p, width, height); xbg_companion_give_back();
        if (ok) { if (atomic_fetch_add(&g_shown, 1) == 0) LOG("companion: first map picture on the second screen, %ux%u", width, height); }
        else { if (failed++ < 3) LOG("【红】companion: could not write to the second screen's surface"); usleep(100000); }
    }
    return NULL;
}
JNIEXPORT void JNICALL Java_com_xiaoboluo_d2r_CompanionPresentation_nativeScreen(JNIEnv *env, jclass cls, jboolean there) { (void)env; (void)cls; dm_companion_screen(there); }
// surface = NULL: the second screen is gone
JNIEXPORT void JNICALL Java_com_xiaoboluo_d2r_CompanionPresentation_nativeSurface(JNIEnv *env, jclass cls, jobject surface, jint width, jint height) {
    (void)cls;
    if (g_running) { atomic_store(&g_stop, 1); xbg_companion_size(0, 0); pthread_join(g_thread, NULL); g_running = 0; ANativeWindow_release(g_window); g_window = NULL; }
    atomic_store(&g_shown, 0); atomic_store(&g_stop, 0);
    // Only another size, after a tap on the map: the companion stays on, or the map would jump to the main screen for a moment
    g_window = surface && width > 0 && height > 0 ? ANativeWindow_fromSurface(env, surface) : NULL; if (!g_window) { dm_companion_enable(0); return; }
    g_w = (uint32_t)width; g_h = (uint32_t)height;
    if (ANativeWindow_setBuffersGeometry(g_window, width, height, WINDOW_FORMAT_RGBX_8888) || pthread_create(&g_thread, NULL, run, g_window)) {
        LOG("【红】companion: no map on the second screen, its surface can't be written"); ANativeWindow_release(g_window); g_window = NULL; dm_companion_enable(0); return; }
    g_running = 1; xbg_companion_size((uint32_t)width, (uint32_t)height); dm_companion_enable(1);
    LOG("companion: second screen %dx%d", width, height);
}
// During a cutscene the second screen shows the title, as outside a game: no light beside the film, and a tap on the row would count as "any button"
static int in_game(void) { return dm_uiscreen_ingame() && !dm_movie_on(); }
// -1 = outside a game, otherwise the number of map pictures shown so far
JNIEXPORT jint JNICALL Java_com_xiaoboluo_d2r_CompanionPresentation_nativeState(JNIEnv *env, jclass cls) { (void)env; (void)cls; return in_game() ? atomic_load(&g_shown) : -1; }
// The row under the map: belt codes, how many in each column, ammunition kind and number, tome, number of portals, "Free Town Portal".
// False = not in a game, and the numbers stay as they are
JNIEXPORT jboolean JNICALL Java_com_xiaoboluo_d2r_CompanionPresentation_nativeRow(JNIEnv *env, jclass cls, jintArray out) {
    (void)cls; dm_row r; int free_tp; if (!dm_companion_row(&r, &free_tp)) return JNI_FALSE;
    const jint v[13] = { (jint)r.belt[0], (jint)r.belt[1], (jint)r.belt[2], (jint)r.belt[3], r.belt_n[0], r.belt_n[1], r.belt_n[2], r.belt_n[3], r.ammo, r.ammo_n, r.tome, r.portals, free_tp };
    (*env)->SetIntArrayRegion(env, out, 0, 13, v); return JNI_TRUE;
}
JNIEXPORT void JNICALL Java_com_xiaoboluo_d2r_CompanionPresentation_nativeDrink(JNIEnv *env, jclass cls, jint column) { (void)env; (void)cls; if (in_game()) dm_belt_use(column, 0); }
JNIEXPORT void JNICALL Java_com_xiaoboluo_d2r_CompanionPresentation_nativePortal(JNIEnv *env, jclass cls) { (void)env; (void)cls; if (in_game()) dm_tp_request(); }
