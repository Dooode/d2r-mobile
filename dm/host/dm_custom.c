// "Custom" settings: switches for what this port adds to the game. Interface: dm_custom.h. Design and texts: docs/fork/custom-tab/PLAN.md.
// Storage: sw_custom.txt next to the save directory (on iOS in Documents), one "key=value" per line. A key that is not in the file has its default; unknown lines are skipped.
// Defaults: the classic game, every extra off (docs/fork/plans/classic-by-default.md). Before that they were on, and players who have a character keep them: see first_start and old_def.
// It is separate from the game's own settings save, so nothing depends on that file's format. Apply / Discard / Default follow the original option pages.
// Page: the options panel's "Custom" tab, built by _custom_page in dm/ios/tools/touch_layout.py. A change only records a pending value; "Apply" makes it take effect and saves it.
#include "dm_custom.h"
#include "dm_port.h"
#include "dm_widget.h"
#include "dm_cursor.h"
#include "hle.h"
#include "dm_input.h"
#include "dm_i18n.h"
#include "dm_fps_options.h"
#include "dm_has_character.h"
#include "dm_companion.h"
#include "dm_rumble.h"
#include <stdatomic.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <errno.h>

// Voice language exists only in builds that decode the movies (Makefile MOVIE_FFMPEG=1); touch_layout.py leaves its row out of the other builds the same way
#ifdef DM_MOVIE_FFMPEG
#define VOICE_ROW 1
#else
#define VOICE_ROW 0
#endif
// One line per setting. n = number of values of a ◄ ► row, 0 = on/off. The order only matters for K_LANG / K_VOICE; the page has its own order (touch_layout.py _CUSTOM_PAGE).
enum { F_PRESET = 1,     // an extra, switched by Gameplay Preset: off by default
       F_RESTART = 2,    // takes effect at the next start
       F_INVERT = 4,     // the page shows it the other way round than it is stored, so that old settings files keep their meaning
       F_LATER = 8 };    // the import pack has the row already, so that the feature needs no new pack when it comes. Until then the row is not shown and not saved
static const struct { const char *key; uint8_t def, n, flags; } k_row[] = {
    { "lang", 0, 5, F_RESTART },          // k_lang; see dm_custom_lang_explicit: the default is the language the game runs in
#if VOICE_ROW
    { "voice", 1, 2, F_RESTART },
#endif
    { "auto_mana", 0, 0, F_PRESET }, { "merc_pot", 0, 0, F_PRESET }, { "drop_light", 0, 0, F_PRESET }, { "map_mark", 0, 0, F_PRESET },
    { "item_notes", 0, 0, F_PRESET | F_RESTART }, { "icloud", 1, 0, F_RESTART },
    { "pot_pick", 0, 0, F_PRESET }, { "drop_haptic", 0, 0, F_PRESET }, { "gem_pick", 0, 0, F_PRESET }, { "store_btn", 0, 0, F_PRESET },
    { "fps_cap", 2, 4, 0 },               // 30, 40, 60, 120 (dm_fps_options.h); the file has the frames per second; "eco_fps=1" from before means 30
    { "q3d", 0, 0, F_INVERT },            // stored 0 = lowers the 3D resolution when the frame rate drops ("Dynamic Resolution" ticked), 1 = never
    { "loot_filter", 0, 0, F_PRESET }, { "auto_buff", 0, 0, F_PRESET },
    { "touch_swap_above", 0, 2, 0 },      // 0 left of the portal button, 1 above the skills
    { "cam", 0, 3, 0 },                   // 0 original, 1 over the shoulder, 2 first person (dm_cam.c)
    { "bright", 0, 3, 0 },                // 0 original, 1 up to 2x, 2 up to 4x (dm_bright.c reads it every frame)
    { "scale3d", 1, 3, 0 },               // 0 = 60%, 1 = the platform's default (85% on Android), 2 = 100% (hle_oe.c)
    { "boss_pct", 0, 0, F_PRESET },
    { "inf_stamina", 0, 0, F_PRESET | F_RESTART },   // loader.c stamina_apply
    { "free_ident", 0, 0, F_PRESET },     // dm_cursor.c
    { "free_tp", 0, 0, F_PRESET },        // dm_freetp.c
    { "free_respec", 0, 0, F_PRESET },    // dm_respec.c
    { "town_wp", 0, 0, F_PRESET },        // dm_townwp.c
    { "shop_refresh", 0, 0, F_PRESET },   // dm_shoprefresh.c
    { "stash_sort", 0, 0, F_PRESET },     // dm_pouch.c
    { "endgame", 0, 0, F_PRESET },        // Greater Rift (dm_rift.c), Boss Rush (dm_bossrush.c), Elysium characters (dm_cursor.c), Kill Board (dm_kills.c)
    { "quick_restart", 0, 0, F_PRESET },  // the pause menu's button: dm_extras_ui_pump below, dm_cursor.c
    { "runeword", 0, 0, F_PRESET },       // the list of runewords an item can become (dm_runeword.c)
    { "second_screen", 1, 0, 0 },         // map, belt and portal on a second screen (dm_companion.c). On: it shows what the game shows
    { "xp_bar", 0, 0, 0 },                // the experience bar on the second screen's map (companion_android.c)
    { "intro", 1, 0, F_RESTART },         // logos and title screen at the start (loader.c intro_apply)
    { "rumble", 3, 4, 0 },                // vibration strength, combat and loot: 0 off, 1 light, 2 medium, 3 strong (dm_rumble.c, touch_android.c)
    { "driver", 0, 2, F_RESTART | F_LATER },   // 0 the device's graphics driver, 1 the player's own (docs/fork/plans/drivers.md)
};
// The languages in the order of the page, as stored: 0 Chinese, 1 English, 2 Spanish, 4 Korean, 5 Portuguese (touch_layout.py _LANG_VALUES). 3 was Russian, which this fork no longer has:
// a saved 3 is read as English, and the others keep their numbers because players' files have them
static const uint8_t k_lang[] = { 0, 1, 2, 4, 5 };
#define NK (int)(sizeof k_row / sizeof *k_row)
#define K_LANG 0
#define K_VOICE (VOICE_ROW ? 1 : -1)
// 40 and 120 FPS need a renderer that keeps any rate (Android's), 120 also a screen that is running at it: a saved 120 counts as 60 until then
#ifndef FPS_ALL
#ifdef __ANDROID__
#define FPS_ALL 1
#else
#define FPS_ALL 0
#endif
#endif
double front_display_refresh(char *name, size_t n);
static int fps_ok(int v) { return v == FPS_30 || v == FPS_60 || (FPS_ALL && (v == FPS_40 || front_display_refresh(NULL, 0) >= 119)); }
static int fps_now(int v) { return fps_ok(v) ? v : FPS_60; }
#define PRESET NK           // the "Gameplay Preset" row: worked out from the other rows, never stored
enum { PS_NONE, PS_ALL, PS_MIX, PS_N };   // "Original", "Enhanced", "Custom": dmCustomPresetV<n>

void dm_3d_scale_level_set(int level);
void dm_cam_set_mode(int m);
void dm_3d_quality_mode_set(int mode);
const char *dm_save_commitdir(void);

static _Atomic int g_val[NK];    // in effect
static _Atomic int g_pend[NK];   // changed on the page, not applied yet; -1 = no change
static int g_boot[NK];           // what this run started with: a restart row that differs says so
static _Atomic int g_loaded;
static _Atomic int g_repaint;    // after Default / Discard: draw the page again instead of reading the controls
// The values below are what the settings file says, -1 = never written. merc_pot was off by default once and old files write every key, so an old "merc_pot=0" does not tell
// "turned off by the player" from "never touched": merc_pot_v2 is written only after the player changed the row under the new default, and wins over merc_pot.
static _Atomic int g_lang_explicit = -1, g_voice_explicit = -1, g_merc_explicit = -1;
static int g_lang_test, g_voice_test;   // set by DM_TEST_LANG / DM_TEST_VOICE: not written back to the file

static _Atomic int g_classic;   // the file has "classic=1": what it does not mention is off. Without that line it is from a time when the extras were on by default

static int key_index(const char *k) { if (k) for (int i = 0; i < NK; i++) if (!strcmp(k, k_row[i].key)) return i; return -1; }
static int lang_running(void) { int g = dm_lang_group(); return g == DM_LG_ZH ? 0 : g == DM_LG_ES || g == DM_LG_MX ? 2 : g == DM_LG_KO ? 4 : g == DM_LG_PT ? 5 : 1; }
static int voice_running(void) { return lang_running() != 0; }
static int is_fps(int i) { return i != PRESET && !strcmp(k_row[i].key, "fps_cap"); }
static int lang_at(int stored) { for (int j = 0; j < (int)sizeof k_lang; j++) if (k_lang[j] == stored) return j; return -1; }
static int valid(int i, int v) { return i == K_LANG ? lang_at(v) >= 0 : v >= 0 && v < (k_row[i].n ? k_row[i].n : 2); }

static char g_dir[1024];   // given at startup by the shell: some settings are needed before the save is mounted
void dm_custom_init(const char *dir) { if (dir) strlcpy(g_dir, dir, sizeof g_dir); }
static int file_path(char *p, size_t n) {
    if (g_dir[0]) { snprintf(p, n, "%s/sw_custom.txt", g_dir); return 1; }
    const char *c = dm_save_commitdir(); if (!c) c = getenv("DM_SAVE");   // the loader asks for stamina before the save is mounted; DM_SAVE is the same directory
    if (!c || !*c) return 0; snprintf(p, n, "%s/../sw_custom.txt", c); return 1; }

// The defaults before the classic ones: for files without "classic=1", and for as long as it is not known where the settings are
static int old_def(int i) { return k_row[i].flags & F_PRESET ? 1 : !strcmp(k_row[i].key, "bright") ? 2 : k_row[i].def; }
// No settings file. Someone who has a character played with the extras on, and keeps them; everybody else starts with the classic game. 1 = classic, 0 = as before, -1 = the saves' place is not
// known yet. The answer is written to the file at once, or the first character would change it. An import of saves into a new app writes "classic=1" first (SaveTransfer.java)
static int first_start(void) { const char *c = dm_save_commitdir(); if (!c) c = getenv("DM_SAVE"); return !c || !*c ? -1 : !dm_has_character(c, 0); }

// Hand a value to the parts that do not ask dm_custom_get by themselves
static void apply_value(int i, int v) {
    const char *k = k_row[i].key;
    if (!strcmp(k, "cam")) dm_cam_set_mode(v);
    else if (!strcmp(k, "q3d")) dm_3d_quality_mode_set(v);
    else if (!strcmp(k, "scale3d")) dm_3d_scale_level_set(v);
    else if (!strcmp(k, "second_screen")) dm_companion_want(v);
    else if (!strcmp(k, "rumble")) dm_rumble_strength(v);
}
static void save(void);
static void load_once(void) {
    if (atomic_load(&g_loaded)) return;
    char p[1100]; if (!file_path(p, sizeof p)) return;   // no directory yet: answer with the defaults for now
    int v[NK], lang = -1, voice = -1, merc = -1, eco = 0, cap = 0, classic = 0; for (int i = 0; i < NK; i++) v[i] = -1;
    FILE *f = fopen(p, "r"); char ln[128]; int none = !f && errno == ENOENT; if (none && (classic = first_start()) < 0) return;
    while (f && fgets(ln, sizeof ln, f)) { char *eq = strchr(ln, '='); if (!eq) continue; *eq = 0; int x = atoi(eq + 1), i = key_index(ln);
        if (!strcmp(ln, "merc_pot_v2")) merc = x != 0; else if (!strcmp(ln, "eco_fps")) eco = x != 0; else if (!strcmp(ln, "classic")) classic = x != 0;
        if (i < 0) continue; if (is_fps(i)) x = dm_fps_index_parse(eq + 1); else if (!k_row[i].n) x = x != 0; else if (i == K_LANG && x == 3) x = 1; if (!valid(i, x)) continue;
        v[i] = x; if (is_fps(i)) cap = 1; if (i == K_LANG) lang = x; else if (i == K_VOICE) voice = x; }
    if (f) fclose(f);
    for (int i = 0; i < NK; i++) if (v[i] < 0) v[i] = classic ? k_row[i].def : old_def(i);
    { const char *t = getenv("DM_TEST_LANG"); if (t && *t >= '0' && valid(K_LANG, *t - '0')) { lang = v[K_LANG] = *t - '0'; g_lang_test = 1; LOG("custom: DM_TEST_LANG=%d, not saved", lang); } }
    if (VOICE_ROW) { const char *t = getenv("DM_TEST_VOICE"); if (t && (*t == '0' || *t == '1')) { voice = v[1] = *t - '0'; g_voice_test = 1; LOG("custom: DM_TEST_VOICE=%d, not saved", voice); } }
    if (lang < 0) v[K_LANG] = lang_running();
    if (VOICE_ROW && voice < 0) v[1] = voice_running();
    if (merc >= 0) v[key_index("merc_pot")] = merc; else if (!classic) v[key_index("merc_pot")] = 1;
    if (eco && !cap) v[key_index("fps_cap")] = FPS_30;
    atomic_store(&g_lang_explicit, lang); atomic_store(&g_voice_explicit, voice); atomic_store(&g_merc_explicit, merc); atomic_store(&g_classic, classic);
    for (int i = 0; i < NK; i++) { atomic_store(&g_val[i], v[i]); atomic_store(&g_pend[i], -1); g_boot[i] = v[i]; apply_value(i, v[i]); }
    if (!atomic_exchange(&g_loaded, 1)) { char s[768]; int n = 0; for (int i = 0; i < NK && n < (int)sizeof s; i++) n += snprintf(s + n, sizeof s - n, " %s=%d", k_row[i].key, v[i]);
        LOG("custom: loaded %s%s%s:%s", p, !none ? classic ? " (classic)" : "" : classic ? " (no file, no character: the classic game)" : " (no file, but a character: the extras stay on)", lang < 0 ? " (language never chosen)" : "", s);
        if (none) save(); }
}
int dm_custom_get(const char *key) {
    load_once(); int i = key_index(key); if (i < 0) return 1;
    return atomic_load(&g_loaded) ? atomic_load(&g_val[i]) : old_def(i);
}
int dm_custom_lang_explicit(void) { load_once(); return atomic_load(&g_loaded) ? atomic_load(&g_lang_explicit) : -1; }
int dm_custom_voice_explicit(void) { load_once(); return atomic_load(&g_loaded) ? atomic_load(&g_voice_explicit) : -1; }
int dm_fps_setting(void) { return dm_fps_from_index(fps_now(dm_custom_get("fps_cap"))); }   // read every frame by the graphics layer
static void save(void) {
    char p[1100], t[1120]; if (!file_path(p, sizeof p)) { LOG("【红】custom: no save directory, settings not saved"); return; }
    snprintf(t, sizeof t, "%s.tmp", p); FILE *f = fopen(t, "w"); int ok = f != NULL;
    if (ok && atomic_load(&g_classic)) ok = fprintf(f, "classic=1\n") > 0;
    for (int i = 0; ok && i < NK; i++) {
        if (k_row[i].flags & F_LATER) continue;
        if (i == K_LANG && (atomic_load(&g_lang_explicit) < 0 || g_lang_test)) continue;
        if (i == K_VOICE && (atomic_load(&g_voice_explicit) < 0 || g_voice_test)) continue;
        int v = atomic_load(&g_val[i]); ok = fprintf(f, "%s=%d\n", k_row[i].key, is_fps(i) ? dm_fps_from_index(v) : v) > 0; }
    if (ok && atomic_load(&g_merc_explicit) >= 0) ok = fprintf(f, "merc_pot_v2=%d\n", atomic_load(&g_merc_explicit)) > 0;
    if (f) ok = fclose(f) == 0 && ok;
    if (ok) ok = rename(t, p) == 0;   // write aside, then rename: being killed halfway does not leave half a file
    LOG("custom: saved%s", ok ? "" : " 【红】failed");
}

// ---- The page's values. "Shown" is what the control displays: 0 / 1, or the index of the value between the arrows
static int to_shown(int i, int v) { return i == K_LANG ? lang_at(v) : k_row[i].flags & F_INVERT ? 1 - v : v; }
static int to_stored(int i, int s) { return i == K_LANG ? k_lang[s] : k_row[i].flags & F_INVERT ? 1 - s : s; }
static int now(int i) { int p = atomic_load(&g_pend[i]); return p >= 0 ? p : atomic_load(&g_val[i]); }
static int g_here[NK + 1];               // rows the page has
static int g_mix[NK], g_mix_ok;          // the player's own mix of preset rows, kept while they look at the other presets
static int preset_of(void) {             // rows the page does not have do not count: the player could not see why it is not "Original"
    int on = 0, off = 0; for (int i = 0; i < NK; i++) if (g_here[i] && k_row[i].flags & F_PRESET) { if (now(i)) on++; else off++; }
    return !on ? PS_NONE : !off ? PS_ALL : PS_MIX; }
static void remember_mix(void) { if (preset_of() == PS_MIX) { for (int i = 0; i < NK; i++) g_mix[i] = now(i); g_mix_ok = 1; } }
static int shown(int i) { return i == PRESET ? preset_of() : is_fps(i) ? fps_now(now(i)) : to_shown(i, now(i)); }
static int count_of(int i) { return i == PRESET ? PS_N : k_row[i].n; }
static int offered(int i, int v) { return i == PRESET ? v != PS_MIX || g_mix_ok : !is_fps(i) || fps_ok(v); }   // the arrows skip the others. "Custom" is offered once the player has a mix
static int step_to(int i, int d) { int n = count_of(i), v = shown(i); do v = (v + d + n) % n; while (!offered(i, v)); return v; }
static void change(int i, int to) {      // the player set row i to the shown value `to`
    if (i == PRESET) for (int k = 0; k < NK; k++) { if (k_row[k].flags & F_PRESET) atomic_store(&g_pend[k], to == PS_MIX ? g_mix[k] : to == PS_ALL); }
    else { atomic_store(&g_pend[i], to_stored(i, to)); if (k_row[i].flags & F_PRESET) remember_mix(); if (!strcmp(k_row[i].key, "rumble")) dm_rumble_try(to); }
    LOG("custom: %s -> %d (not applied yet)", i == PRESET ? "preset" : k_row[i].key, i == PRESET ? to : to_stored(i, to));
}
static int waits_restart(int i) {
    if (i == PRESET || !(k_row[i].flags & F_RESTART)) return 0;
    if (i == K_LANG) return now(i) != lang_running();
    return now(i) != (i == K_VOICE && atomic_load(&g_voice_explicit) < 0 ? voice_running() : g_boot[i]); }
static int dirty(void) { for (int i = 0; i < NK; i++) if (now(i) != atomic_load(&g_val[i])) return 1; return 0; }

static int g_opening;                    // the page's OpenPanel was sent, its widgets are not filled yet
void dm_custom_on_uimsg(const char *cat, const char *act, const char *arg) {
    if (!cat || !act) return;
    if (!strcmp(cat, "PanelManager") && !strcmp(act, "OpenPanel") && arg && !strcmp(arg, "VideoOptionsPanel")) g_opening = 1;
    if (strcmp(cat, "OptionsPanelMessage")) return;
    load_once();
    if (!strcmp(act, "AcceptChanges")) { int ch = 0;
        for (int i = 0; i < NK; i++) { int v = atomic_exchange(&g_pend[i], -1); if (v < 0 || v == atomic_load(&g_val[i])) continue;
            atomic_store(&g_val[i], v); ch = 1; apply_value(i, v);
            if (i == K_LANG) atomic_store(&g_lang_explicit, v); else if (i == K_VOICE) atomic_store(&g_voice_explicit, v); else if (!strcmp(k_row[i].key, "merc_pot")) atomic_store(&g_merc_explicit, v);
            LOG("custom: %s = %d applied%s", k_row[i].key, v, k_row[i].flags & F_RESTART ? " (from the next start)" : ""); }
        if (ch) save(); }
    else if (!strcmp(act, "CancelChanges")) { for (int i = 0; i < NK; i++) atomic_store(&g_pend[i], -1); atomic_store(&g_repaint, 1); }
    else if (!strcmp(act, "ResetToDefaults")) { for (int i = 0; i < NK; i++) if (i != K_LANG && i != K_VOICE) atomic_store(&g_pend[i], k_row[i].def); atomic_store(&g_repaint, 1); }   // Default leaves the languages alone
}

// ---- The page's widgets
static uint8_t *main_base(void) { static uint8_t *b; if (!b) for (int i = 0; i < g_nmod; i++) if (!strcmp(g_mod[i].name, "main")) b = (uint8_t *)g_mod[i].base; return b; }
static uint64_t find_w(uint64_t w, const char *name, int dep) {   // name +8, child widgets +0x58, count +0x60
    if (!w || dep > 14) return 0; const char *nm = (const char *)*(uint64_t *)(w + 8); if (nm && !strcmp(nm, name)) return w;
    uint64_t ch = *(uint64_t *)(w + 0x58), n = *(uint64_t *)(w + 0x60); if (!ch || n > 256) return 0;
    for (uint64_t i = 0; i < n; i++) { uint64_t r = find_w(*(uint64_t *)(ch + 8 * i), name, dep + 1); if (r) return r; }
    return 0;
}
static int is_named(uint64_t w, const char *name) { const char *nm = *(const char **)(uintptr_t)(w + 8); return nm && !strcmp(nm, name); }
static uint64_t above(uint64_t w, const char *name) { for (int k = 0; k < 14 && (w = *(uint64_t *)(w + 0x30)); k++) if (is_named(w, name)) return w; return 0; }   // parent +0x30
DM_WIDGET_RED_DEF
#define RECT(w) ((int32_t *)(uintptr_t)((w) + 0x70))   // x, y, width, height
#define OFFSCREEN 99999                                // only x: a far-away y would enlarge the scroll range
static void relayout(uint64_t w) { if (!dm_widget_is(main_base(), w, DM_VT_CAROUSEL)) ((void (*)(uint64_t))*(uint64_t *)(*(uint64_t *)w + 0x10))(w); }   // a carousel builds its text and arrows in this call: again = a second set on top
static void move_to(uint64_t w, int x, int y) { int32_t *r = RECT(w); if (r[0] != x || r[1] != y) { r[0] = x; r[1] = y; relayout(w); } }
// Checkbox: +0xa88 ticked; +0x6e8 the frames for normal / pressed / hover / disabled; +0x610 the frame drawn now
static int box_get(uint64_t w) { return *(uint8_t *)(w + 0xa88) != 0; }
static void box_set(uint64_t w, int on) {
    static const int32_t fr[2][4] = { { 0, 1, 3, 2 }, { 4, 5, 6, -1 } };
    *(uint8_t *)(w + 0xa88) = on != 0; memcpy((void *)(w + 0x6e8), fr[on != 0], sizeof fr[0]); *(int32_t *)(w + 0x610) = fr[on != 0][0]; }
// Carousel (vtable main+0x20b7c28): +0x7d8 one byte per value, 0 = skipped by the arrows; +0x7ec the index shown; main+0xab0c84 sets the index and the text (it refuses a skipped value)
static int car_get(uint64_t w) { return *(int32_t *)(w + 0x7ec); }
static void car_set(uint64_t w, int i, int v) {
    if (i == PRESET || is_fps(i)) for (int k = 0; k < count_of(i); k++) *(uint8_t *)(w + 0x7d8 + k) = offered(i, k) != 0;
    if (car_get(w) != v) ((void (*)(uint64_t, int))(main_base() + DA(0xab0c84)))(w, v); }
static void text_set(uint64_t w, const char *s, int restart) {   // string +0x88, length +0x90, color +0xbc; the colors are the layout's FontColorDarkGrayGold / FontColorOrange
    static const int32_t col[2][3] = { { 173, 168, 148 }, { 255, 168, 0 } };
    uint8_t *b = main_base(); if (!s || !DM_WIDGET_OK(b, w, DM_VT_TEXT, "custom page")) return;
    ((void (*)(uint64_t, const char *, uint64_t))(b + DA(0x136e5c)))(w + 0x88, s, strlen(s)); memcpy((void *)(w + 0xbc), col[restart != 0], sizeof col[0]); ((void (*)(uint64_t))(b + DA(0xadc434)))(w); }

static struct { uint32_t ui_gen; uint64_t desc[NK + 1], ctl[NK + 1]; int y[NK + 1], head[NK + 1]; } g_rw;   // valid for one frame, and only while the widgets are the same (ui_gen). head: first row of its section
static int g_order[NK + 1], g_n;                                              // rows from top to bottom
static void collect(uint64_t rows) {
    memset(&g_rw, 0, sizeof g_rw); g_rw.ui_gen = dm_ui_gen(); memset(g_here, 0, sizeof g_here); g_n = 0; int head = 1;
    uint64_t ch = *(uint64_t *)(rows + 0x58), n = *(uint64_t *)(rows + 0x60); if (!ch || n > 256) return;
    for (uint64_t j = 0; j < n; j++) { uint64_t w = *(uint64_t *)(ch + 8 * j); const char *nm = w ? *(const char **)(uintptr_t)(w + 8) : NULL; if (!nm) continue;
        if (!strncmp(nm, "TouchCustomSec", 14)) head = 1;
        if (strncmp(nm, "TouchCustom_", 12)) continue; nm += 12;
        for (int i = 0; i <= NK; i++) { const char *k = i == PRESET ? "preset" : k_row[i].key; size_t l = strlen(k); if (strncmp(nm, k, l)) continue; const char *s = nm + l;
            if (!strcmp(s, "_Text")) { if (RECT(w)[0] >= OFFSCREEN) break; g_rw.y[i] = RECT(w)[1] - 24; g_rw.head[i] = head; head = 0; g_order[g_n++] = i; g_here[i] = 1; }   // 24: _custom_row
            else if (!strcmp(s, "_Desc")) g_rw.desc[i] = w;
            else if (!*s && dm_widget_is(main_base(), w, i == PRESET || k_row[i].n ? DM_VT_CAROUSEL : DM_VT_TOGGLE)) g_rw.ctl[i] = w;
            else continue;
            break; } }
}
// Rows that would do nothing here
static int left_out(int i) {
    if (k_row[i].flags & F_LATER) return 1;
    if (!strcmp(k_row[i].key, "second_screen") || !strcmp(k_row[i].key, "xp_bar")) return !dm_companion_has_screen();
    if (!strcmp(k_row[i].key, "item_notes")) { int g = dm_lang_group(); return g != DM_LG_ZH && g != DM_LG_ES && g != DM_LG_MX; }   // the notes exist only in these languages (annot_strings.py)
    return 0; }
// Take a row out of the open page and move what is below it up. Once per page: the row is then off screen and collect() skips it
static void drop_row(uint64_t rows, int i) {
    if (!g_here[i]) return; int y = g_rw.y[i];
    uint64_t ch = *(uint64_t *)(rows + 0x58), n = *(uint64_t *)(rows + 0x60); if (!ch || n > 256) return;
    for (uint64_t j = 0; j < n; j++) { uint64_t w = *(uint64_t *)(ch + 8 * j); int32_t *r = w ? RECT(w) : NULL; if (!r || r[1] < y) continue; if (r[1] < y + 180) move_to(w, OFFSCREEN, y); else move_to(w, r[0], r[1] - 180); }
    RECT(rows)[3] -= 180; relayout(rows); LOG("custom: row %s left out", k_row[i].key); collect(rows);
}
static void paint(uint64_t sp, int fresh) {
    static int said[NK + 1]; if (g_rw.ui_gen != dm_ui_gen()) return;
    for (int j = 0; j < g_n; j++) { int i = g_order[j], v = shown(i), rs = waits_restart(i); uint64_t ctl = g_rw.ctl[i], desc = g_rw.desc[i]; if (!ctl) continue;
        if (i != PRESET && !k_row[i].n) { if (fresh || box_get(ctl) != v) box_set(ctl, v); } else car_set(ctl, i, v);
        int st = v | rs << 8; if (!desc || (!fresh && said[i] == st)) continue; said[i] = st;
        char k[64], *o = k; o += snprintf(k, sizeof k, "dmCustom"); const char *s = i == PRESET ? "preset" : k_row[i].key;   // dmCustom<Key>...: touch_layout.py _custom_key
        for (int up = 1; *s; s++) { if (*s == '_') up = 1; else { *o++ = up && *s >= 'a' && *s <= 'z' ? *s - 32 : *s; up = 0; } }
        if (i == PRESET || (k_row[i].n && !(k_row[i].flags & F_RESTART))) snprintf(o, k + sizeof k - o, "D%d", v); else snprintf(o, k + sizeof k - o, "Desc");
        uint64_t hint = i == K_LANG ? find_w(sp, "TouchCustomLangHint", 0) : 0;
        if (hint) { char h[32]; snprintf(h, sizeof h, "dmCustomLangHint%d", now(i)); text_set(hint, rs ? dm_str(main_base(), h) : "", 1); text_set(desc, rs ? "" : dm_str(main_base(), k), 0); }   // said in the language just chosen
        else text_set(desc, dm_str(main_base(), rs ? "dmCustomRestart" : k), rs); }
}
static void click_sound(void) { uint8_t *b = main_base(); ((void (*)(int, uint64_t, int, int, int))(b + DA(0x35f120)))(((int (*)(const char *))(b + DA(0x34e280)))("cursor_menu_select_hd"), 0, 0, 0, 0); }
// Wheel notches (100 units each) until top..bot is inside the visible part: > 0 = back up, < 0 = further down, 0 = it is inside, or can never fit
static int notches(int off, int height, int top, int bot) { return height < bot - top ? 0 : top < off ? (off - top + 99) / 100 : bot > off + height ? -((bot - off - height + 99) / 100) : 0; }
static int g_sel;   // controller mode: the selected row
static void glow_at(uint64_t rows, int on) {   // the glow of the other option tabs, on the selected control. The pictures are 630x86 and 96x96, centered on it
    int car = count_of(g_sel) != 0; uint64_t c = g_rw.ctl[g_sel], g[2] = { find_w(rows, "TouchCustomGlowBox", 0), find_w(rows, "TouchCustomGlowCar", 0) };
    for (int k = 0; k < 2; k++) if (g[k]) { if (on && c && k == car) move_to(g[k], RECT(c)[0] - (car ? 17 : 15), RECT(c)[1] - (car ? 7 : 15)); else move_to(g[k], OFFSCREEN, 0); } }
// Controller mode: the original focus only knows the rows of its own table. Up / down select a row, left / right change a value, A ticks or steps; holding a direction repeats.
// The selected control gets the glow of the other option tabs, and the original scroll area is sent wheel events until the row is inside it
static void controller(uint64_t root, uint64_t sp, uint64_t rows, int fresh) {
    int dm_padmode_current(void); uint64_t dm_padmode_page_keys(uint64_t), dm_padmode_page_held(void), dm_guest_frame(void); void dm_ui_wheel_on(uint64_t, int);
    static int reveal, last_off, last_dir, stuck; static uint64_t next_rep, wheel_at; int pad = dm_padmode_current(), glow = pad; uint64_t f = dm_guest_frame();
    if (fresh || !g_here[g_sel]) { g_sel = g_order[0]; reveal = 1; last_dir = 0; }
    { uint64_t cm = find_w(root, "ConfirmationModal", 1); if (cm && *(uint8_t *)(cm + 0x50)) pad = 0; }   // "Apply or discard?" is open: it gets all buttons
    if (pad) { const uint64_t dirs = DM_BTN_UP | DM_BTN_DOWN | DM_BTN_LEFT | DM_BTN_RIGHT; uint64_t ev = dm_padmode_page_keys(dirs | DM_BTN_A), held = dm_padmode_page_held() & dirs;
        if (ev & dirs || !held) next_rep = f + 24; else if (f >= next_rep) { ev |= held; next_rep = f + 6; }
        int d = ev & DM_BTN_DOWN ? 1 : ev & DM_BTN_UP ? -1 : 0, at = 0; for (int j = 0; j < g_n; j++) if (g_order[j] == g_sel) at = j;
        if (d && at + d >= 0 && at + d < g_n) { g_sel = g_order[at + d]; reveal = 1; last_dir = 0; }
        else if (!d) { int n = count_of(g_sel), side = ev & DM_BTN_LEFT ? -1 : ev & (DM_BTN_RIGHT | DM_BTN_A) ? 1 : 0;
            if (n ? side : (int)(ev & DM_BTN_A)) { change(g_sel, n ? step_to(g_sel, side) : !shown(g_sel)); click_sound(); } } }
    glow_at(rows, glow);
    if (!pad || !reveal || f < wheel_at) return;
    // Scrolled by = minus the y of the inner view (the parent of the rows); its height is the visible height. Its parent is the scroll area, whose own rect stays 0x0. All of it is only read
    uint64_t view = *(uint64_t *)(rows + 0x30), sv = view ? *(uint64_t *)(view + 0x30) : 0; if (!sv) return;
    int off = -RECT(view)[1], n = notches(off, RECT(view)[3], g_rw.y[g_sel] - (g_rw.head[g_sel] ? 180 : 0), g_rw.y[g_sel] + 180), dir = (n > 0) - (n < 0);   // a section's first row brings its title along
    stuck = dir && dir == last_dir && off == last_off ? stuck + 1 : 0;
    if (!dir || dir == -last_dir || stuck >= 2) { reveal = 0; stuck = 0; return; }   // inside, past it, or at the end of the range: more wheel events would rock the page, or scroll the one behind it on iPhone
    last_off = off; last_dir = dir;
    wheel_at = f + 4; dm_ui_wheel_on(sv, n);   // all in one event, or the page falls behind while a direction is held
}
static int values_ready(void) {
    load_once(); if (!atomic_load(&g_loaded)) return 0;
    if (atomic_load(&g_lang_explicit) < 0) atomic_store(&g_val[K_LANG], lang_running());   // never chosen: the language the game runs in (not known yet when the file was read)
    if (VOICE_ROW && atomic_load(&g_voice_explicit) < 0) atomic_store(&g_val[1], voice_running());
    return 1; }
// The game makes the page, lays it out and draws it between two calls of the pump, so the first picture would show empty boxes and the ticks would pop in one frame later.
// The layout sets every text once more (dm_textbox.c calls here), from top to bottom, with the arrows of the language row last: fill the page then. The language control itself is still being laid out and waits for the pump
void dm_custom_ui_text(unsigned long long w) {
    if (!g_opening || !w || !is_named(w, "TouchCustom_lang_Next")) return;
    uint64_t rows = above(w, "TouchCustomRows"), view = rows ? *(uint64_t *)(rows + 0x30) : 0, sp = rows ? above(rows, "VideoOptionsPanel") : 0;
    if (!sp || !is_named(view, "View") || !main_base() || !values_ready()) return;   // without the inner view the page is still being made
    int dm_padmode_current(void); g_opening = 0; collect(rows); if (!g_n) return;
    remember_mix(); g_sel = g_order[0]; g_rw.ctl[K_LANG] = 0; paint(sp, 1); if (dm_padmode_current()) glow_at(rows, 1);
}
void dm_custom_ui_pump(unsigned long long root) {   // game main thread, every frame
    static dm_wref page; if (!root || !main_base()) return;
    uint64_t sp = dm_ui_top(root, "VideoOptionsPanel"), rows = sp && *(uint8_t *)(sp + 0x50) ? find_w(sp, "TouchCustomRows", 0) : 0;
    if (!rows) { if (page.w) for (int i = 0; i < NK; i++) atomic_store(&g_pend[i], -1); page.w = 0; return; }   // left without Apply: the changes are dropped, as on the original pages
    if (!values_ready()) return;
    g_opening = 0; int fresh = dm_wref_get(&page) != rows; if (fresh) dm_wref_set(&page, rows);
    collect(rows); if (!g_n) return;
    if (fresh) for (int i = 0; i < NK; i++) if (left_out(i)) drop_row(rows, i);
    if (atomic_exchange(&g_repaint, 0) || fresh) { fresh = 1; remember_mix(); }
    else for (int j = 0; j < g_n; j++) { int i = g_order[j]; uint64_t w = g_rw.ctl[i]; if (!w || !*(uint8_t *)(w + 0x50)) continue;   // the player touched a control: it changed by itself
        int v = i != PRESET && !k_row[i].n ? box_get(w) : car_get(w); if (v != shown(i)) { change(i, v); break; } }   // one per frame: a preset changes other rows, whose controls are only drawn again below
    controller(root, sp, rows, fresh);
    paint(sp, fresh);
    // "Apply" / "Discard" light up: every option page's per-frame update main+0xae5f28 passes its own +0x1a0 "has unapplied changes" on to the settings panel. The panel does not know our
    // rows, so write it here; only when the vtable really has that function, which confirms the meaning of +0x1a0
    static uint64_t vt_ok_for; static int vt_ok; if (vt_ok_for != *(uint64_t *)sp) { vt_ok_for = *(uint64_t *)sp; vt_ok = 0;
        for (int k = 0; k < 96 && !vt_ok; k++) vt_ok = *(uint64_t *)(vt_ok_for + 8 * k) == (uint64_t)main_base() + DA(0xae5f28);
        if (!vt_ok) LOG("【红】custom: the borrowed page's vtable has no main+0xae5f28, Apply stays gray (did the game version change?)"); }
    if (vt_ok && *(uint8_t *)(sp + 0x1a0) != dirty()) *(uint8_t *)(sp + 0x1a0) = (uint8_t)dirty();
}

// ---------- the stamina display, for "Unlimited Stamina" off ----------
// The layouts keep it 100000 to the right of its place (touch_layout.py _char_no_stamina, gen_hud_v4.py); a page made anew starts from the layout, so this runs every frame.
int dm_stamina_original(void);
#define FAR_RIGHT 100000
static int bring_back(uint64_t w) { if (!w || RECT(w)[0] < FAR_RIGHT / 2) return 0; move_to(w, RECT(w)[0] - FAR_RIGHT, RECT(w)[1]); return 1; }
void dm_stamina_ui_pump(unsigned long long root) {
    int dm_padmode_current(void); if (!root || !main_base() || !dm_stamina_original()) return;
    uint64_t hud = dm_ui_top(root, "HUDPanel"), page = dm_ui_top(root, "CharacterStatsPanel");
    // The original run switch: 0 = walks. Only controller mode has its button (left stick), so touch always runs, and with a controller every game starts running, as it does with unlimited stamina
    static int in_game; if (hud && (!in_game || !dm_padmode_current())) *(int32_t *)(main_base() + DA(0x2d20e54)) = 1; in_game = hud != 0;
    if (hud) { bring_back(find_w(hud, "StaminaBarBack", 0)); bring_back(find_w(hud, "StaminaBar", 0)); }   // the controller HUD has its own bar, already in place
    if (!page || !bring_back(find_w(page, "Row06", 0))) return;
    static const char *const stamina[] = { "Divider06", "Divider07", "StaminaTitle", "MaxStamina", "CurrentStamina" }, *const life[] = { "Row07", "Divider08", "Divider09", "HPTitle", "MaxHP", "CurrentHP" };
    for (int i = 0; i < 5; i++) bring_back(find_w(page, stamina[i], 0));
    for (int i = 0; i < 6; i++) { uint64_t w = find_w(page, life[i], 0); if (w) move_to(w, RECT(w)[0], RECT(w)[1] + 106); }
}

// ---------- what "Quick Restart", "Deposit Button" and "Endgame Modes" add to the original pages ----------
// The layouts have it FAR_RIGHT of its place (touch_layout.py _pause_no_help and _BLISS), so the classic game never shows it, not even for one frame. A page made anew starts from the layout
void dm_extras_ui_pump(unsigned long long root) {
    if (!root || !main_base()) return;
    static const char *const menu[] = { "PauseLayoutGarden", "PauseLayout" }, *const extra[] = { "TouchRestart", "TouchPadStore" }, *const key[] = { "quick_restart", "store_btn" };
    for (int k = 0; k < 4; k++) {
        uint64_t p = dm_custom_get(key[k & 1]) ? dm_ui_top(root, menu[k >> 1]) : 0, r = p ? find_w(p, extra[k & 1], 0) : 0; if (!bring_back(r)) continue;
        // Make room for it. The controller menu's cursor rests on "Options", so there the rows above "Quick Restart" move up and those below "Deposit" move down; the touch menu opens in the middle
        int pad = find_w(p, "TouchPadDiff", 0) != 0, up = !pad ? 75 : k & 1 ? 0 : 125, down = !pad ? 75 : k & 1 ? 125 : 0, at = RECT(r)[1];
        static const char *const row[] = { "Settings", "Exit", "LootFilter", "Chronicle", "MessageLog", "TouchPadDiff", "TouchPadDiffTxt" };   // "Options" lies between the two: one of them never moves the other
        for (int i = 0; i < 7; i++) { uint64_t w = find_w(p, row[i], 0); if (w) move_to(w, RECT(w)[0], RECT(w)[1] + (RECT(w)[1] < at + !(k & 1) ? -up : down)); } }
    uint64_t mode = dm_custom_get("endgame") ? dm_ui_top(root, "CharacterOptionsPanel") : 0;   // creating a character: the Elysium row
    static const char *const elysium[] = { "TouchBliss", "TouchBlissTitle", "TouchBlissDesc", "TouchBlissKey" };
    if (mode && bring_back(find_w(mode, elysium[0], 0))) for (int i = 1; i < 4; i++) bring_back(find_w(mode, elysium[i], 0));
}
