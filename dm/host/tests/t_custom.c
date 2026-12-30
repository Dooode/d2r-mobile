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
const char *dm_save_commitdir(void) { return NULL; }
int dm_lang_group(void) { return group; }
const char *dm_str(uint8_t *b, const char *k) { (void)b; return k; }
int dm_stamina_original(void) { return 0; }
int dm_padmode_current(void) { return 0; }
uint64_t dm_padmode_page_keys(uint64_t m) { (void)m; return 0; }
uint64_t dm_padmode_page_held(void) { return 0; }
uint64_t dm_guest_frame(void) { return 0; }
void dm_ui_wheel_on(uint64_t w, int d) { (void)w; (void)d; }
uint32_t dm_ui_gen(void) { return 1; }
uint64_t dm_wref_get(dm_wref *r) { return r->w; }
int dm_ui_top_chk_on(void) { return 0; }
void dm_ui_top_chk(uint64_t r, const char *n, uint64_t g) { (void)r; (void)n; (void)g; }

static char dir[64], file[96];
static void put(const char *text) { FILE *f = fopen(file, "w"); fputs(text, f); fclose(f); }
static int has(const char *line) { char b[4096] = "\n"; FILE *f = fopen(file, "r"); if (!f) return 0; size_t n = fread(b + 1, 1, sizeof b - 2, f); b[n + 1] = 0; fclose(f); char want[80]; snprintf(want, sizeof want, "\n%s\n", line); return strstr(b, want) != NULL; }
static void boot(void) {   // as if the app had just been started
    for (int i = 0; i < NK; i++) { g_val[i] = 0; g_pend[i] = 0; g_here[i] = 1; } g_loaded = 0; g_mix_ok = 0; g_lang_explicit = g_voice_explicit = g_merc_explicit = -1; g_lang_test = g_voice_test = 0; dm_custom_init(dir); load_once(); }
static void press(const char *act) { dm_custom_on_uimsg("OptionsPanelMessage", act, ""); }
static int K(const char *k) { int i = key_index(k); if (i < 0) { fprintf(stderr, "no key %s\n", k); exit(1); } return i; }

int main(void) {
    snprintf(dir, sizeof dir, "/tmp/t_custom.%d", (int)getpid()); snprintf(file, sizeof file, "%s/sw_custom.txt", dir); char cmd[96]; snprintf(cmd, sizeof cmd, "mkdir -p %s", dir); if (system(cmd)) return 1;

    // No file: every row at its default, which is the "Enhanced" preset; unknown keys answer 1
    boot();
    for (int i = 0; i < NK; i++) CHECK(i == K_LANG || i == K_VOICE || dm_custom_get(k_row[i].key) == k_row[i].def);
    CHECK(preset_of() == PS_ALL && count_of(PRESET) == 2 && !dirty()); CHECK(dm_custom_get("no_such_key") == 1); CHECK(dm_custom_lang_explicit() == -1 && dm_custom_get("lang") == 1); CHECK(dm_fps_setting() == 60);
    CHECK(cam == 0 && q3d == 0 && scale == 1);

    // A file from before this page: its values keep their meaning, new rows get their defaults, bad lines are ignored, merc_pot=0 does not count without merc_pot_v2
    put("auto_mana=0\neco_fps=1\nq3d=1\ntouch_swap_above=1\nbright=9\ncam=2\nmerc_pot=0\nrubbish\nold_key=5\n"); boot();
    CHECK(!dm_custom_get("auto_mana") && dm_fps_setting() == 30 && dm_custom_get("q3d") == 1 && dm_custom_get("touch_swap_above") == 1 && dm_custom_get("bright") == 2 && dm_custom_get("cam") == 2 && dm_custom_get("merc_pot") == 1);
    CHECK(dm_custom_get("inf_stamina") && dm_custom_get("free_ident") && dm_custom_get("free_tp") && dm_custom_get("free_respec") && dm_custom_get("town_wp") && dm_custom_get("shop_refresh") && dm_custom_get("stash_sort"));
    CHECK(cam == 2 && q3d == 1); CHECK(preset_of() == PS_MIX);
    CHECK(shown(K("q3d")) == 0 && shown(K("eco_fps")) == 0);   // shown the other way round: "Dynamic Resolution" not ticked, "30 FPS" is the first value

    // Changes wait for Apply; Discard drops them
    change(K("free_tp"), 0); CHECK(dirty() && dm_custom_get("free_tp") == 1 && shown(K("free_tp")) == 0); press("CancelChanges"); CHECK(!dirty() && shown(K("free_tp")) == 1);
    change(K("free_tp"), 0); change(K("q3d"), 1); change(K("eco_fps"), 1); change(K("cam"), 1); press("AcceptChanges");
    CHECK(!dirty() && !dm_custom_get("free_tp") && dm_custom_get("q3d") == 0 && dm_fps_setting() == 60 && cam == 1 && q3d == 0);
    CHECK(has("free_tp=0") && has("q3d=0") && has("eco_fps=0") && has("cam=1") && has("auto_mana=0"));
    { char b[4096] = ""; FILE *f = fopen(file, "r"); b[fread(b, 1, sizeof b - 1, f)] = 0; fclose(f); CHECK(!strstr(b, "lang=") && !strstr(b, "merc_pot_v2") && !strstr(b, "preset")); }   // never chosen = not written
    boot(); CHECK(!dm_custom_get("free_tp") && !dm_custom_get("auto_mana") && dm_custom_get("cam") == 1);

    // Presets: the player's own mix stays available while looking at the others, and rows outside the presets do not move
    remember_mix(); CHECK(shown(PRESET) == PS_MIX && count_of(PRESET) == PS_N);
    change(PRESET, PS_NONE); CHECK(preset_of() == PS_NONE); for (int i = 0; i < NK; i++) if (k_row[i].flags & F_PRESET) CHECK(!shown(i)); CHECK(shown(K("cam")) == 1 && shown(K("bright")) == 2);
    change(PRESET, PS_ALL); CHECK(preset_of() == PS_ALL && shown(K("free_tp")) == 1);
    change(PRESET, PS_MIX); CHECK(preset_of() == PS_MIX && !shown(K("free_tp")) && !shown(K("auto_mana")) && shown(K("free_ident"))); CHECK(!dirty());
    change(PRESET, PS_NONE); change(K("town_wp"), 1); CHECK(preset_of() == PS_MIX); change(PRESET, PS_ALL); change(PRESET, PS_MIX); CHECK(shown(K("town_wp")) && !shown(K("free_ident")));   // a new mix replaces the old one
    // A row this page does not have (another platform, another language) must not keep "Original" from being recognized
    g_here[K("item_notes")] = 0; change(PRESET, PS_NONE); g_pend[K("item_notes")] = 1; CHECK(preset_of() == PS_NONE); g_here[K("item_notes")] = 1;

    // Default: everything but the languages
    group = DM_LG_EN; change(K_LANG, 3); press("ResetToDefaults"); CHECK(preset_of() == PS_ALL && shown(K("cam")) == 0 && shown(K_LANG) == 3);
    CHECK(waits_restart(K_LANG) && !waits_restart(K("free_tp")) && !waits_restart(K("inf_stamina"))); press("AcceptChanges"); CHECK(has("lang=3") && dm_custom_lang_explicit() == 3);
    change(K("inf_stamina"), 0); CHECK(waits_restart(K("inf_stamina"))); press("AcceptChanges"); CHECK(waits_restart(K("inf_stamina")) && has("inf_stamina=0"));   // still waiting after Apply
    change(K("inf_stamina"), 1); CHECK(!waits_restart(K("inf_stamina"))); press("CancelChanges");
    boot(); CHECK(!dm_custom_get("inf_stamina") && !waits_restart(K("inf_stamina")));   // restarted: in effect now

    // Turning the mercenary's potions off sticks from now on
    change(K("merc_pot"), 0); press("AcceptChanges"); CHECK(has("merc_pot_v2=0")); boot(); CHECK(!dm_custom_get("merc_pot"));

    snprintf(cmd, sizeof cmd, "rm -r %s", dir); if (system(cmd)) fails++;
    printf("%s t_custom: %d checks, %d failed\n", fails ? "FAIL" : "PASS", checks, fails); return fails != 0;
}
