// The settings logic of the Custom page (dm_custom.c): defaults, the settings file, presets, inverted rows, Apply / Discard / Default, restart notes.
// The page's widgets and the game are not involved; those are checked by running the game (docs/fork/custom-tab/PLAN.md).
#include "../dm_custom.c"
#include <unistd.h>

module_t g_mod[MAX_MOD];
int g_nmod;
static int checks, fails, cam = -1, q3d = -1, scale = -1, group = DM_LG_EN;
#define CHECK(c) do { checks++; if (!(c)) { fails++; fprintf(stderr, "FAIL line %d: %s\n", __LINE__, #c); } } while (0)

void dm_3d_scale_level_set(int v) { scale = v; }
void dm_cam_set_mode(int v) { cam = v; }
void dm_3d_quality_mode_set(int v) { q3d = v; }
static int second = -1, has_second;
void dm_companion_want(int v) { second = v; }
int dm_companion_has_screen(void) { return has_second; }
static int rumble = -1, tried = -1;
void dm_rumble_strength(int v) { rumble = v; }
void dm_rumble_try(int v) { tried = v; }
const char *dm_save_commitdir(void) { return NULL; }
int dm_lang_group(void) { return group; }
const char *dm_str(uint8_t *b, const char *k) { (void)b; return k; }
int dm_stamina_original(void) { return 0; }
static int pad, wheels, range; static uint64_t key, frame; static uint8_t w_root[0x100], w_area[0x100], w_view[0x100], w_rows[0x100];   // controller mode; the page's widgets, as far as the scrolling reads them
int dm_padmode_current(void) { return pad; }
uint64_t dm_padmode_page_keys(uint64_t m) { uint64_t k = key & m; key = 0; return k; }
uint64_t dm_padmode_page_held(void) { return 0; }
uint64_t dm_guest_frame(void) { return frame; }
void dm_ui_wheel_on(uint64_t w, int d) { int32_t *y = (int32_t *)(w_view + 0x74); CHECK(w == (uint64_t)w_area); wheels++; *y += d * 100; if (*y > 0) *y = 0; if (*y < -range) *y = -range; }   // one notch = 100 units, stops at both ends
static int page(uint64_t k, int fresh) { key = k; wheels = 0; for (int i = 0; i < 400; i++, frame++) controller((uint64_t)w_root, (uint64_t)w_root, (uint64_t)w_rows, fresh && !i); return -*(int32_t *)(w_view + 0x74); }   // how far it is scrolled 400 frames later
uint32_t dm_ui_gen(void) { return 1; }
uint64_t dm_wref_get(dm_wref *r) { return r->w; }
static double refresh = 60;
double front_display_refresh(char *name, size_t n) { (void)name; (void)n; return refresh; }
int dm_ui_top_chk_on(void) { return 0; }
void dm_ui_top_chk(uint64_t r, const char *n, uint64_t g) { (void)r; (void)n; (void)g; }

static char dir[64], file[96];
static void put(const char *text) { FILE *f = fopen(file, "w"); fputs(text, f); fclose(f); }
static int has(const char *line) { char b[4096] = "\n"; FILE *f = fopen(file, "r"); if (!f) return 0; size_t n = fread(b + 1, 1, sizeof b - 2, f); b[n + 1] = 0; fclose(f); char want[80]; snprintf(want, sizeof want, "\n%s\n", line); return strstr(b, want) != NULL; }
static void boot(void) {   // as if the app had just been started
    for (int i = 0; i < NK; i++) { g_val[i] = 0; g_pend[i] = 0; g_here[i] = 1; } g_loaded = 0; g_mix_ok = 0; g_lang_explicit = g_voice_explicit = g_merc_explicit = -1; g_lang_test = g_voice_test = 0; g_classic = 0; dm_custom_init(dir); load_once(); }
static void character(int there) { char d[96], f[128]; snprintf(d, sizeof d, "%s/save/Hero", dir); snprintf(f, sizeof f, "%s/Hero.d2s", d); if (there) { mkdir(d, 0755); FILE *h = fopen(f, "w"); if (h) fclose(h); } else { unlink(f); rmdir(d); } }
static int extras(int on) { for (int i = 0; i < NK; i++) if (k_row[i].flags & F_PRESET && dm_custom_get(k_row[i].key) != on) return 0; return 1; }
static void press(const char *act) { dm_custom_on_uimsg("OptionsPanelMessage", act, ""); }
static int K(const char *k) { int i = key_index(k); if (i < 0) { fprintf(stderr, "no key %s\n", k); exit(1); } return i; }

int main(void) {
    snprintf(dir, sizeof dir, "/tmp/t_custom.%d", (int)getpid()); snprintf(file, sizeof file, "%s/sw_custom.txt", dir); char cmd[96]; snprintf(cmd, sizeof cmd, "mkdir -p %s/save", dir); if (system(cmd)) return 1;

    // No settings file. Where the saves are is not known yet: answer as before, write nothing, and ask again later
    unsetenv("DM_SAVE"); boot(); CHECK(!g_loaded && extras(1) && dm_custom_get("bright") == 2 && access(file, F_OK));
    // A character: somebody who played with the extras on. They stay on, also when the character is gone at the next start
    { char sv[96]; snprintf(sv, sizeof sv, "%s/save", dir); setenv("DM_SAVE", sv, 1); }
    character(1); CHECK(g_loaded == 0 && extras(1) && g_loaded == 1); CHECK(dm_custom_get("bright") == 2 && preset_of() == PS_ALL && has("free_tp=1") && has("bright=2") && !has("classic=1") && !has("merc_pot_v2=1"));
    character(0); boot(); CHECK(extras(1) && dm_custom_get("bright") == 2);
    // The switches that came with the classic default are on for them too, and "Default" is the classic game for everybody
    put("free_tp=0\n"); boot(); CHECK(!dm_custom_get("free_tp") && dm_custom_get("endgame") && dm_custom_get("quick_restart") && dm_custom_get("runeword") && dm_custom_get("merc_pot"));
    press("ResetToDefaults"); press("AcceptChanges"); CHECK(extras(0) && preset_of() == PS_NONE && has("merc_pot_v2=0") && !has("classic=1")); boot(); CHECK(extras(0) && dm_custom_get("bright") == 0);
    // Saves that were imported before the first start: SaveTransfer.java wrote "classic=1" first
    character(1); put("classic=1\n"); boot(); CHECK(extras(0) && dm_custom_get("bright") == 0); change(K("merc_pot"), 1); press("AcceptChanges"); CHECK(has("classic=1") && has("merc_pot_v2=1")); boot(); CHECK(dm_custom_get("merc_pot") == 1 && dm_custom_get("free_tp") == 0);
    // A file that is there but cannot be read is not replaced (nothing to see as root)
    put("free_tp=0\n"); chmod(file, 0); if (access(file, R_OK)) { boot(); CHECK(extras(1)); chmod(file, 0600); CHECK(has("free_tp=0") && !has("free_tp=1")); } chmod(file, 0600); unlink(file); character(0);

    // Nobody has played yet: every row at its default, which is the "Original" preset, and the first character does not change that; unknown keys answer 1
    boot(); CHECK(has("classic=1") && has("free_tp=0")); character(1); boot(); character(0); CHECK(extras(0));
    for (int i = 0; i < NK; i++) CHECK(i == K_LANG || i == K_VOICE || dm_custom_get(k_row[i].key) == k_row[i].def);
    CHECK(preset_of() == PS_NONE && !offered(PRESET, PS_MIX) && !dirty()); CHECK(dm_custom_get("no_such_key") == 1); CHECK(dm_custom_lang_explicit() == -1 && dm_custom_get("lang") == 1); CHECK(dm_fps_setting() == 60);
    CHECK(cam == 0 && q3d == 0 && scale == 1);

    // The second screen: on unless the player turns it off, handed on at once, and no row without such a screen. It is no extra, so the presets leave it alone
    CHECK(second == 1 && left_out(K("second_screen"))); has_second = 1; CHECK(!left_out(K("second_screen"))); has_second = 0;
    change(K("second_screen"), 0); CHECK(second == 1); press("AcceptChanges"); CHECK(second == 0 && has("second_screen=0") && preset_of() == PS_NONE); second = -1; boot(); CHECK(!dm_custom_get("second_screen") && second == 0);
    change(PRESET, PS_ALL); CHECK(!shown(K("second_screen"))); press("CancelChanges"); press("ResetToDefaults"); press("AcceptChanges"); CHECK(second == 1 && has("second_screen=1"));
    // Its experience bar: off for everybody until the player wants it, also with an earlier version's file; no row without such a screen, and no extra either
    CHECK(!dm_custom_get("xp_bar") && left_out(K("xp_bar"))); has_second = 1; CHECK(!left_out(K("xp_bar"))); has_second = 0;
    change(K("xp_bar"), 1); press("AcceptChanges"); CHECK(has("xp_bar=1") && preset_of() == PS_NONE); boot(); CHECK(dm_custom_get("xp_bar") == 1); press("ResetToDefaults"); press("AcceptChanges"); CHECK(has("xp_bar=0"));
    { char was[4096]; FILE *o = fopen(file, "r"); size_t z = fread(was, 1, sizeof was - 1, o); was[z] = 0; fclose(o); put("free_tp=1\n"); boot(); CHECK(!dm_custom_get("xp_bar") && dm_custom_get("free_tp")); put(was); boot(); CHECK(extras(0)); }
    // Rows the pack has before the app can do it: never shown, never written
    CHECK(left_out(K("driver")) && !left_out(K("free_tp")) && !has("driver=0") && dm_custom_get("driver") == 0);
    // Vibration: strong as before, a sample while choosing, in effect after Apply, all four values come back from the file
    CHECK(rumble == 3 && tried == -1 && !left_out(K("rumble"))); change(K("rumble"), 1); CHECK(tried == 1 && rumble == 3); press("CancelChanges"); CHECK(dm_custom_get("rumble") == 3);
    for (int v = 0; v < 4; v++) { change(K("rumble"), v); press("AcceptChanges"); rumble = -1; boot(); CHECK(dm_custom_get("rumble") == v && rumble == v); }
    CHECK(left_out(K("item_notes"))); group = DM_LG_ES; CHECK(!left_out(K("item_notes"))); group = DM_LG_EN;

    // A file from before this page: its values keep their meaning, new rows get their defaults, bad lines are ignored, merc_pot=0 does not count without merc_pot_v2
    put("auto_mana=0\neco_fps=1\nq3d=1\ntouch_swap_above=1\nbright=9\ncam=2\nmerc_pot=0\nrubbish\nold_key=5\n"); boot();
    CHECK(!dm_custom_get("auto_mana") && dm_fps_setting() == 30 && dm_custom_get("q3d") == 1 && dm_custom_get("touch_swap_above") == 1 && dm_custom_get("bright") == 2 && dm_custom_get("cam") == 2 && dm_custom_get("merc_pot") == 1);
    CHECK(dm_custom_get("inf_stamina") && dm_custom_get("free_ident") && dm_custom_get("free_tp") && dm_custom_get("free_respec") && dm_custom_get("town_wp") && dm_custom_get("shop_refresh") && dm_custom_get("stash_sort"));
    CHECK(cam == 2 && q3d == 1); CHECK(preset_of() == PS_MIX);
    CHECK(shown(K("q3d")) == 0 && shown(K("fps_cap")) == FPS_30);   // shown the other way round: "Dynamic Resolution" not ticked. "Power saver" is 30 FPS now

    // Changes wait for Apply; Discard drops them
    change(K("free_tp"), 0); CHECK(dirty() && dm_custom_get("free_tp") == 1 && shown(K("free_tp")) == 0); press("CancelChanges"); CHECK(!dirty() && shown(K("free_tp")) == 1);
    change(K("free_tp"), 0); change(K("q3d"), 1); change(K("fps_cap"), FPS_60); change(K("cam"), 1); press("AcceptChanges");
    CHECK(!dirty() && !dm_custom_get("free_tp") && dm_custom_get("q3d") == 0 && dm_fps_setting() == 60 && cam == 1 && q3d == 0);
    CHECK(has("free_tp=0") && has("q3d=0") && has("fps_cap=60") && has("cam=1") && has("auto_mana=0"));
    { char b[4096] = ""; FILE *f = fopen(file, "r"); b[fread(b, 1, sizeof b - 1, f)] = 0; fclose(f); CHECK(!strstr(b, "lang=") && !strstr(b, "merc_pot_v2") && !strstr(b, "preset")); }   // never chosen = not written
    boot(); CHECK(!dm_custom_get("free_tp") && !dm_custom_get("auto_mana") && dm_custom_get("cam") == 1);

    // Framerate cap: written as frames per second; 120 is offered and used only while the screen runs at 120 Hz, and is not lost meanwhile
    { int i = K("fps_cap"); CHECK(shown(i) == FPS_60 && step_to(i, 1) == FPS_30 && step_to(i, -1) == FPS_40); refresh = 119.88; CHECK(step_to(i, 1) == FPS_120);
      change(i, FPS_120); press("AcceptChanges"); CHECK(dm_fps_setting() == 120 && has("fps_cap=120")); refresh = 60; CHECK(dm_fps_setting() == 60 && shown(i) == FPS_60 && !dirty()); boot(); CHECK(dm_fps_setting() == 60); refresh = 120; CHECK(dm_fps_setting() == 120);
      change(i, FPS_40); press("AcceptChanges"); refresh = 60; boot(); CHECK(dm_fps_setting() == 40 && has("fps_cap=40"));
      static const struct { const char *text; int fps; } old[] = { { "eco_fps=0\n", 60 }, { "eco_fps=1\n", 30 }, { "eco_fps=1\nfps_cap=60\n", 60 }, { "fps_cap=40\neco_fps=1\n", 40 }, { "fps_cap=45\n", 60 }, { "fps_cap=40junk\n", 60 }, { "fps_cap=\n", 60 }, { "eco_fps=1\nfps_cap=7\n", 30 } };
      for (int k = 0; k < 8; k++) { put(old[k].text); boot(); CHECK(dm_fps_setting() == old[k].fps); }
      put("free_tp=0\nauto_mana=0\ncam=1\n"); boot(); }

    // Presets: the player's own mix stays available while looking at the others, and rows outside the presets do not move
    remember_mix(); CHECK(shown(PRESET) == PS_MIX && offered(PRESET, PS_MIX));
    change(PRESET, PS_NONE); CHECK(preset_of() == PS_NONE); for (int i = 0; i < NK; i++) if (k_row[i].flags & F_PRESET) CHECK(!shown(i)); CHECK(shown(K("cam")) == 1 && shown(K("bright")) == 2);
    change(PRESET, PS_ALL); CHECK(preset_of() == PS_ALL && shown(K("free_tp")) == 1);
    change(PRESET, PS_MIX); CHECK(preset_of() == PS_MIX && !shown(K("free_tp")) && !shown(K("auto_mana")) && shown(K("free_ident"))); CHECK(!dirty());
    change(PRESET, PS_NONE); change(K("town_wp"), 1); CHECK(preset_of() == PS_MIX); change(PRESET, PS_ALL); change(PRESET, PS_MIX); CHECK(shown(K("town_wp")) && !shown(K("free_ident")));   // a new mix replaces the old one
    // A row this page does not have (another platform, another language) must not keep "Original" from being recognized
    g_here[K("item_notes")] = 0; change(PRESET, PS_NONE); g_pend[K("item_notes")] = 1; CHECK(preset_of() == PS_NONE); g_here[K("item_notes")] = 1;

    // Controller: the page scrolls only as far as the selected row needs, and then stays. The scroll area's own rect is 0x0 in the game, the inner view has the visible height
    { *(uint64_t *)(w_rows + 0x30) = (uint64_t)w_view; *(uint64_t *)(w_view + 0x30) = (uint64_t)w_area; *(int32_t *)(w_view + 0x7c) = 1284; pad = 1; g_n = 0;
      for (int i = 0; i <= NK; i++) { g_rw.y[g_n] = 180 + 180 * g_n; g_rw.head[g_n] = g_n % 10 == 0; g_order[g_n] = g_n; g_here[g_n] = 1; g_n++; } range = 180 + 180 * g_n - 1284 - 24;   // the last row ends 24 units below the end of the range
      CHECK(page(0, 1) == 0 && !wheels); for (int i = 1; i < 6; i++) CHECK(page(DM_BTN_DOWN, 0) == 0 && !wheels && g_sel == i);
      for (int i = 6; i < g_n; i++) { int off = page(DM_BTN_DOWN, 0); CHECK(g_sel == i && wheels <= 4 && off <= g_rw.y[i] && (g_rw.y[i] + 180 <= off + 1284 || off == range)); }
      CHECK(page(DM_BTN_DOWN, 0) == range); for (int i = g_n - 2; i >= 0; i--) { int off = page(DM_BTN_UP, 0); CHECK(g_sel == i && off <= g_rw.y[i] - (g_rw.head[i] ? 180 : 0) && g_rw.y[i] + 180 <= off + 1284 + 24); } CHECK(page(0, 0) == 0);
      *(int32_t *)(w_view + 0x7c) = 0; CHECK(page(0, 1) == 0 && !wheels); pad = 0; }   // height unknown: leave the page alone

    // Default: everything but the languages
    group = DM_LG_EN; change(K_LANG, 3); press("ResetToDefaults"); CHECK(preset_of() == PS_NONE && shown(K("cam")) == 0 && shown(K_LANG) == 3 && now(K_LANG) == 4);   // fourth on the page, stored as 4
    CHECK(waits_restart(K_LANG) && !waits_restart(K("free_tp")) && waits_restart(K("inf_stamina"))); press("AcceptChanges"); CHECK(has("lang=4") && dm_custom_lang_explicit() == 4);
    CHECK(waits_restart(K("inf_stamina")) && has("inf_stamina=0"));   // still waiting after Apply
    change(K("inf_stamina"), 1); CHECK(!waits_restart(K("inf_stamina"))); press("CancelChanges");
    boot(); CHECK(!dm_custom_get("inf_stamina") && !waits_restart(K("inf_stamina")));   // restarted: in effect now

    // Languages: 3 was Russian. A saved 3 is English, the numbers of the others stay, and the arrows go 中文, English, Español, 한국어, Português
    { static const int kept[][2] = { { 0, 0 }, { 1, 1 }, { 2, 2 }, { 3, 1 }, { 4, 4 }, { 5, 5 } }; for (int k = 0; k < 6; k++) { char t[16]; snprintf(t, sizeof t, "lang=%d\n", kept[k][0]); put(t); boot(); CHECK(dm_custom_lang_explicit() == kept[k][1] && dm_custom_get("lang") == kept[k][1]); }
      put("lang=6\n"); boot(); CHECK(dm_custom_lang_explicit() == -1);
      static const int row[] = { 0, 1, 2, 4, 5, 0 }; put("lang=0\n"); boot(); for (int k = 0; k < 6; k++) { CHECK(now(K_LANG) == row[k]); change(K_LANG, step_to(K_LANG, 1)); } press("CancelChanges");
      static const int g[][2] = { { DM_LG_ZH, 0 }, { DM_LG_EN, 1 }, { DM_LG_ES, 2 }, { DM_LG_MX, 2 }, { DM_LG_KO, 4 }, { DM_LG_PT, 5 } }; put("cam=0\n"); boot(); for (int k = 0; k < 6; k++) { group = g[k][0]; CHECK(lang_running() == g[k][1] && valid(K_LANG, lang_running())); } group = DM_LG_EN;
      put("free_tp=1\n"); boot(); }

    // Turning the mercenary's potions off sticks from now on
    change(K("merc_pot"), 0); press("AcceptChanges"); CHECK(has("merc_pot_v2=0")); boot(); CHECK(!dm_custom_get("merc_pot"));

    snprintf(cmd, sizeof cmd, "rm -r %s", dir); if (system(cmd)) fails++;
    printf("%s t_custom: %d checks, %d failed\n", fails ? "FAIL" : "PASS", checks, fails); return fails != 0;
}
