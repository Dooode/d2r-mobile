// 30 fps while nobody plays (dm_idle.c), with an invented clock. The rule in words: 5 s without anything held or moved, never before the first input, never while loading.
#include "../dm_idle.c"
#include <stdio.h>
module_t g_mod[MAX_MOD]; int g_nmod;
static uint64_t t = 1000000000ull; static int loading, checks, fails;
uint64_t now_ns(void) { return t; }
int dm_loadscreen_up(void) { return loading; }
#define CHECK(c, s) do { checks++; if (!(c)) { fails++; printf("  ✗ %s\n", s); } } while (0)
static int after(double s) { int r = 0; for (int i = 0; i < (int)(s * 60 + 0.5); i++) { t += 16666667; dm_idle_input(DM_IDLE_TOUCH, 0); r |= dm_idle(); } return r; }   // frame by frame, the touch layer reporting "no finger" each time: idle at any moment?
int main(void) {
    unsetenv("DM_IDLE_SAVER"); dm_idle_input(DM_IDLE_PAD, 1); dm_idle_input(DM_IDLE_PAD, 0); CHECK(!after(20), "not switched on: never"); g_on = -1; g_last = 0; setenv("DM_IDLE_SAVER", "1", 1);
    CHECK(!after(60), "no input yet: the start of the app is not slowed down");
    dm_idle_input(DM_IDLE_PAD, 1); dm_idle_input(DM_IDLE_PAD, 0); CHECK(!after(4.9), "less than 5 s after a button"); CHECK(after(0.2), "5 s after a button");
    dm_idle_input(DM_IDLE_PAD, 1); CHECK(!dm_idle(), "a button ends it at once"); CHECK(!after(30), "a stick held still for 30 s is playing");
    dm_idle_input(DM_IDLE_PAD, 0); CHECK(!after(4.9), "the 5 s begin when it is let go"); CHECK(after(0.2), "and then it is idle");
    t += 1; dm_idle_input(DM_IDLE_TOUCH, 1); { int r = 0; for (int i = 0; i < 1200; i++) { t += 16666667; r |= dm_idle(); } CHECK(!r, "a finger resting on the screen is playing"); }
    dm_idle_input(DM_IDLE_PAD, 1); dm_idle_input(DM_IDLE_TOUCH, 0); CHECK(!after(10), "finger lifted, stick still out"); dm_idle_input(DM_IDLE_PAD, 0);
    CHECK(after(6), "idle again"); loading = 1; CHECK(!after(20), "a loading screen runs at full speed"); loading = 0; CHECK(!after(4.9), "and the 5 s begin after it"); CHECK(after(0.2), "then idle");
    printf("t_idle: %d checks, %d failed\n", checks, fails); return fails != 0; }
