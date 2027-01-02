// The left stick as the D-pad on our own pages in controller mode (dm_padstick.h). The expected values follow from the rules in words, not from the code:
// half way out makes a direction, back within a third ends it, the stronger axis counts, and the game never sees the stick while the page has it.
#include <stdio.h>
#include "../dm_padstick.h"
static int checks, fails;
#define CHECK(c, ...) do { checks++; if (!(c)) { fails++; printf("  ✗ "); printf(__VA_ARGS__); printf("\n"); } } while (0)
static dm_padstick p; static int gx, gy;   // what the game gets
static uint64_t push(int claimed, int x, int y) { int32_t a = x * 32767 / 100, b = y * 32767 / 100; uint64_t d = dm_padstick_step(&p, claimed, &a, &b); gx = a; gy = b; return d; }   // in percent
int main(void) {
    static const struct { int x, y; uint64_t want; } r[] = { { 0, 100, DM_BTN_UP }, { 0, -100, DM_BTN_DOWN }, { -100, 0, DM_BTN_LEFT }, { 100, 0, DM_BTN_RIGHT },
        { 40, 80, DM_BTN_UP }, { -40, -80, DM_BTN_DOWN }, { -80, 40, DM_BTN_LEFT }, { 80, -40, DM_BTN_RIGHT }, { 0, 40, 0 }, { 40, 40, 0 } };
    for (unsigned i = 0; i < sizeof r / sizeof *r; i++) { p = (dm_padstick){0}; push(1, 0, 0);
        CHECK(push(1, r[i].x, r[i].y) == r[i].want, "push %d, %d", r[i].x, r[i].y); CHECK(!gx && !gy, "the game sees the push %d, %d", r[i].x, r[i].y); }
    p = (dm_padstick){0}; push(1, 0, 0);   // one push, held and let go: one direction all the way, then none, also when the stick swings past the center
    CHECK(!push(1, 0, -30) && push(1, 0, -70) == DM_BTN_DOWN && push(1, 0, -100) == DM_BTN_DOWN && push(1, 0, -45) == DM_BTN_DOWN, "a push stays down until it is back within a third");
    CHECK(!push(1, 0, -25) && !push(1, 0, 30) && !push(1, 0, 0), "letting go gives no second direction");
    push(1, 0, 100);   // an unsteady thumb near the diagonal does not alternate; a real turn changes over without passing the center
    CHECK(push(1, 75, 70) == DM_BTN_UP && push(1, 70, 75) == DM_BTN_UP && push(1, 80, 60) == DM_BTN_UP, "near the diagonal the direction stays");
    CHECK(push(1, 95, 30) == DM_BTN_RIGHT && push(1, 75, 80) == DM_BTN_RIGHT && push(1, 30, 95) == DM_BTN_UP, "a turn changes the direction");
    CHECK(push(1, 0, -100) == DM_BTN_DOWN, "straight to the other side");
    p = (dm_padstick){0};   // without a page the game gets every value unchanged
    CHECK(!push(0, 0, 100) && gx == 0 && gy == 32767, "no page: up"); CHECK(!push(0, -20, 7) && gx == -6553 && gy == 2293, "no page: a small push");
    push(0, 0, 100); CHECK(!push(1, 0, 100) && !gy, "pushed before the page opened: neither the page nor the game gets it"); CHECK(!push(1, 0, 60), "still the same push");
    CHECK(!push(1, 0, 10) && push(1, 0, 100) == DM_BTN_UP, "the next push counts");
    CHECK(!push(0, 0, 100) && !gy && !push(0, 0, 20) && !gy, "the page closed with the stick pushed: the game waits for the center");
    push(0, 0, 0); CHECK(!push(0, 0, 100) && gy == 32767, "after the center the game has the stick again");
    printf("t_padstick: %d checks, %d failed\n", checks, fails); return fails != 0;
}
