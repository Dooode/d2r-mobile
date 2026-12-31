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
//
// It also reads the numbers for the row under the map: belt, ammunition, town portal (dm_companion_row.h has the rules). The game's main thread goes
// through the items the player carries ten times a second and leaves the result under a lock; the front end takes it from there.
#include "hle.h"
#include "dm_companion.h"
#include "dm_actions.h"
#include "dm_custom.h"
#include "dm_hud.h"
#include "dm_uiscreen.h"
#include "dm_companion_mark.h"
#include "dm_port.h"
#include <pthread.h>
#include <stdatomic.h>
#include <stdlib.h>
#include <time.h>

typedef struct { uint32_t *w; uint64_t n, cap; } ui_list;
typedef struct { uint64_t a, b, c, d; } ui_room;   // more than 16 bytes, so it is returned through x8, as the game's function expects
typedef void (*draw_fn)(uint64_t, uint64_t, uint64_t, uint64_t);

static _Atomic int g_on, g_main, g_covered, g_broken, g_screen;
static uint8_t *g_b;
static draw_fn g_draw;

void dm_companion_want(int on) {
#ifdef __ANDROID__
    void front_android_second_screen(int on); front_android_second_screen(on);   // the app opens or closes its window on the second screen, and that calls dm_companion_enable
#else
    (void)on;
#endif
}
void dm_companion_screen(int there) { atomic_store(&g_screen, there != 0); }
int dm_companion_has_screen(void) {
    static int test = -1; if (test < 0) { const char *e = getenv("DM_TEST_SECOND_SCREEN"); test = e && *e == '1'; }   // for a look at the Custom tab on a computer
    return test || atomic_load(&g_screen);
}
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

// The row. An item: +8 id, +0xc where (0 in a container, 1 worn, 2 in the belt), +0x10 data { +0x54 place on the body, +0x55 page, 0 = backpack,
// +0xb0 next item }, +0x38 position { +0x10 column, +0x14 row }. The same reading as in dm_actions.c
static pthread_mutex_t g_row_lock = PTHREAD_MUTEX_INITIALIZER;
static dm_row g_row; static int g_row_ok, g_row_free;   // under the lock

static int what_is(uint8_t *b, uint64_t it, uint32_t code, int worn) {
    // Row numbers of the game's itemtypes table. A type also covers the types below it: 44 the javelins only Amazons can use, 48 everything that is thrown
    static const struct { uint8_t type, what; } hand[] = { { 27, DM_ROW_BOW }, { 35, DM_ROW_CROSSBOW }, { 44, DM_ROW_JAVELIN }, { 42, DM_ROW_KNIFE }, { 43, DM_ROW_AXE }, { 48, DM_ROW_THROWN } };
    int (*is)(uint64_t, int) = (void *)(b + DA(0x574bc0));
    if (code == DM_CODE('t','b','k')) return DM_ROW_TOME;
    if (code == DM_CODE('t','s','c')) return DM_ROW_SCROLL;
    if (is(it, 5)) return DM_ROW_QUIVER;
    if (is(it, 6)) return DM_ROW_BOLTCASE;
    if (worn) for (unsigned i = 0; i < sizeof hand / sizeof *hand; i++) if (is(it, hand[i].type)) return hand[i].what;
    return worn && is(it, 45) ? DM_ROW_WEAPON : DM_ROW_OTHER;
}
static int read_items(uint8_t *b, dm_row_item *o, int room) {   // -1 = no player
    uint64_t pl = ((uint64_t (*)(uint32_t))(b + DA(0x45f9d0)))(*(uint32_t *)(b + DA(0x2d20e4c)));
    uint64_t inv = pl ? *(uint64_t *)(pl + 0x90) : 0; if (!inv || *(uint32_t *)inv != 0x01020304) return -1;
    int n = 0;
    for (uint64_t it = *(uint64_t *)(inv + 0x10), k = 0; it && k < 1024 && n < room; k++) {
        const uint64_t d = *(uint64_t *)(it + 0x10), at = *(uint64_t *)(it + 0x38); if (!d) break;
        const uint32_t in = *(uint32_t *)(it + 0xc); const int page = *(uint8_t *)(d + 0x55);
        const int where = in == 1 ? DM_WORN : in == 2 ? DM_IN_BELT : in == 0 && page == 0 ? DM_IN_BAG : DM_ELSEWHERE;
        if (where != DM_ELSEWHERE) {
            dm_row_item *i = &o[n++]; i->code = ((uint32_t (*)(uint64_t))(b + DA(0x570260)))(it); i->where = (uint8_t)where; i->loc = *(uint8_t *)(d + 0x54);
            i->what = (uint8_t)what_is(b, it, i->code, where == DM_WORN);
            i->cell = where == DM_IN_BELT && at ? *(int32_t *)(at + 0x10) + 4 * *(int32_t *)(at + 0x14) : -1;
            i->n = i->what == DM_ROW_TOME || i->what == DM_ROW_QUIVER || i->what == DM_ROW_BOLTCASE || i->what >= DM_ROW_JAVELIN ? ((int (*)(uint64_t, int, int))(b + DA(0x5b9290)))(it, 70, 0) : 0;   // 70 = quantity
        }
        it = *(uint64_t *)(d + 0xb0);
    }
    return n;
}
static void row_step(uint8_t *b, int log) {
    static dm_row_memory m; static dm_row_item items[256]; static uint64_t next;
    struct timespec ts; clock_gettime(CLOCK_MONOTONIC, &ts); const uint64_t now = (uint64_t)ts.tv_sec * 1000 + (uint64_t)ts.tv_nsec / 1000000;
    if (now < next) return;
    next = now + 100;
    const int n = dm_uiscreen_ingame() ? read_items(b, items, 256) : -1;
    static int life_low, mana_low;
    if (n < 0) { memset(&m, 0, sizeof m); life_low = mana_low = 0; }
    else {
        dm_hud_info h; dm_hud_get(&h);
        const dm_row_body body = { h.valid, h.dead, h.hp, h.hp_max, h.mp, h.mp_max, h.level, h.exp_permille };
        dm_row_step(&m, items, n); dm_row_add_body(&m.shown, &body, &life_low, &mana_low);
    }
    if (pthread_mutex_trylock(&g_row_lock)) return;   // the game never waits for the front end; the next reading is 100 ms away
    const int free_tp = dm_custom_get("free_tp") != 0, changed = g_row_ok != (n >= 0) || g_row_free != free_tp || memcmp(&g_row, &m.shown, sizeof g_row);
    g_row = m.shown; g_row_ok = n >= 0; g_row_free = free_tp;
    pthread_mutex_unlock(&g_row_lock);
    if (log && changed) { const dm_row *r = &m.shown; LOG("companion: row %s | belt %.4s x%d, %.4s x%d, %.4s x%d, %.4s x%d | ammunition %d: %d | portal %s%d%s | low: life %d, mana %d%s | level %d, %d/1000", n >= 0 ? "on" : "off",
        r->belt[0] ? (const char *)&r->belt[0] : "-", r->belt_n[0], r->belt[1] ? (const char *)&r->belt[1] : "-", r->belt_n[1], r->belt[2] ? (const char *)&r->belt[2] : "-", r->belt_n[2],
        r->belt[3] ? (const char *)&r->belt[3] : "-", r->belt_n[3], r->ammo, r->ammo_n, r->tome ? "tome " : "", r->portals, free_tp ? ", free" : "", r->life, r->mana, r->dead ? ", dead" : "", r->level, r->exp); }
}
int dm_companion_row(dm_row *out, int *free_tp) {
    pthread_mutex_lock(&g_row_lock); *out = g_row; *free_tp = g_row_free; const int ok = g_row_ok; pthread_mutex_unlock(&g_row_lock);
    return ok && dm_companion_on() && dm_uiscreen_ingame();
}

void dm_companion_step(uint8_t *b) {   // game main thread, every frame (dm_world.c)
    static int st, env;   // st: 0 not tried, 1 wrapped, -1 not possible
    // Test switch DM_COMPANION=1: as if a second screen were there; 2: and the map on the main screen too
    if (!env) { env = 1; const char *e = getenv("DM_COMPANION"); if (e && *e > '0') { env = 2; dm_companion_enable(1); dm_companion_set_main(*e == '2'); } }
    if (!dm_companion_on()) return;
    row_step(b, env == 2);
    if (st) return;
    uint64_t *slot = (uint64_t *)(b + DA(0x20c58a0) + 0x20);
    if (*slot != (uint64_t)(uintptr_t)(b + DA(0xc0dc48))) { st = -1; atomic_store(&g_broken, 1); dm_companion_enable(0); LOG("【红】companion: the map panel's Draw is not where it should be, no map on the second screen"); return; }
    g_b = b; g_draw = (draw_fn)(uintptr_t)*slot;
    *slot = (uint64_t)(uintptr_t)map_draw; st = 1;
    LOG("companion: map panel wrapped");
}
