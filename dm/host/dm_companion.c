// Second screen companion, host side: the live map.
//
// The game draws its map as part of the interface, so the map is hard to tell from the rest once it has become draw calls. In the game's own drawing
// list it is easy: everything the AutoMap panel adds while its Draw function runs is the map. This file wraps that one function and puts a mark before
// and after its entries (dm_companion_mark.h). The Vulkan engine finds the marks and draws what is between them into a picture of its own.
//
// How the game does it (1.0.34, from the disassembly; DA() and DF_RENDER() give the places in 1.0.35, compared instruction by instruction):
//   main+0x20c58a0  function table of the AutoMap panel; slot +0x20 = Draw, main+0xc0dc48(panel)
//   main+0x31e0848  -> renderer; +0x25f98 = the interface list { words, count, capacity }, one list, filled by the game thread and read by the render thread
//   main+0x860874   (list, position, count) makes room for count words, as the game's own drawing functions do
// Off (the default) costs one check of a variable per frame, and the game's function table stays as it is.
#include "hle.h"
#include "dm_companion.h"
#include "dm_companion_mark.h"
#include "dm_port.h"
#include <stdatomic.h>
#include <stdlib.h>

typedef struct { uint32_t *w; uint64_t n, cap; } ui_list;
typedef struct { uint64_t a, b, c, d; } ui_room;   // more than 16 bytes, so it is returned through x8, as the game's function expects
typedef void (*draw_fn)(uint64_t, uint64_t, uint64_t, uint64_t);

static _Atomic int g_on, g_main, g_covered, g_broken;
static uint8_t *g_b;
static draw_fn g_draw;

void dm_companion_enable(int on) { atomic_store(&g_on, on != 0 && !atomic_load(&g_broken)); }
int dm_companion_on(void) { return atomic_load_explicit(&g_on, memory_order_relaxed); }
int dm_companion_main(void) { return atomic_load(&g_main); }
void dm_companion_set_main(int on) { atomic_store(&g_main, on != 0); }
void dm_companion_covered(int on) { atomic_store(&g_covered, on != 0); }
int dm_companion_main_now(void) { return atomic_load(&g_main) && !atomic_load(&g_covered); }

static ui_list *list_now(void) {
    uint64_t r = *(uint64_t *)(g_b + DA(0x31e0848));
    return r ? (ui_list *)(uintptr_t)(r + DF_RENDER(0x25f98)) : NULL;
}
static void mark(ui_list *l, int kind, const float rect[4]) {
    uint64_t at = l->n;
    ((ui_room (*)(ui_list *, uint32_t *, uint64_t))(g_b + DA(0x860874)))(l, l->w + at, DM_MARK_WORDS);
    dm_mark_write(l->w + at, kind, rect);
}
static void map_draw(uint64_t panel, uint64_t x1, uint64_t x2, uint64_t x3) {   // game thread, in place of the AutoMap panel's Draw
    static const float whole[4] = { 0, 0, 1, 1 };
    ui_list *l = dm_companion_on() ? list_now() : NULL;
    if (l) mark(l, dm_companion_main_now() ? DM_MARK_MAP : DM_MARK_MAP_ONLY, whole);
    g_draw(panel, x1, x2, x3);
    if (l) mark(l, DM_MARK_END, whole);
}

void dm_companion_step(uint8_t *b) {   // game main thread, every frame (dm_world.c)
    static int st, env;   // st: 0 not tried, 1 wrapped, -1 not possible
    // Test switch DM_COMPANION=1: as if a second screen were there; 2: and the map on the main screen too
    if (!env) { env = 1; const char *e = getenv("DM_COMPANION"); if (e && *e > '0') { dm_companion_enable(1); dm_companion_set_main(*e == '2'); } }
    if (!dm_companion_on() || st) return;
    uint64_t *slot = (uint64_t *)(b + DA(0x20c58a0) + 0x20);
    if (*slot != (uint64_t)(uintptr_t)(b + DA(0xc0dc48))) { st = -1; atomic_store(&g_broken, 1); dm_companion_enable(0); LOG("【红】companion: the map panel's Draw is not where it should be, no map on the second screen"); return; }
    g_b = b; g_draw = (draw_fn)(uintptr_t)*slot;
    *slot = (uint64_t)(uintptr_t)map_draw; st = 1;
    LOG("companion: map panel wrapped");
}
