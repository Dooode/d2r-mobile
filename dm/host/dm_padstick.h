// The left stick as the D-pad, for our own pages in controller mode (used by dm_padmode.c, test: t_padstick.c). The original menus listen to both,
// and our pages only take buttons over, so without this a push of the stick goes to the original menu, which does not know our controls.
#pragma once
#include <stdint.h>
#include "dm_input.h"
enum { DM_STICK_PUSH = 16384, DM_STICK_BACK = 11000 };   // of 32767: half way out makes a direction, back within a third ends it (a released stick swings past the center)
typedef struct { uint64_t dir; int claimed, wait, ours; } dm_padstick;
// One sample. claimed: the page on screen takes all four directions. Returns the direction button; x and y become 0 while the game must not see the stick
static inline uint64_t dm_padstick_step(dm_padstick *p, int claimed, int32_t *x, int32_t *y) {
    int64_t ax = *x < 0 ? -(int64_t)*x : *x, ay = *y < 0 ? -(int64_t)*y : *y, most = ax > ay ? ax : ay;
    if (claimed && !p->claimed && most >= DM_STICK_PUSH) p->wait = 1;   // pushed since before the page opened: it must not change anything there
    if (most < DM_STICK_BACK) p->wait = 0;
    p->claimed = claimed;
    if (!claimed || p->wait || most < DM_STICK_BACK) p->dir = 0;
    else if (p->dir || most >= DM_STICK_PUSH) {   // the stronger axis counts; a direction stays until the other axis is one and a half times as strong
        int vertical = p->dir & (DM_BTN_UP | DM_BTN_DOWN) ? ax * 2 <= ay * 3 : p->dir ? ay * 2 > ax * 3 : ay > ax;
        p->dir = vertical ? *y > 0 ? DM_BTN_UP : DM_BTN_DOWN : *x > 0 ? DM_BTN_RIGHT : DM_BTN_LEFT; }
    p->ours = most && (claimed || p->ours);   // after the page has closed, the game gets the stick once it was centered
    if (p->ours) *x = *y = 0;
    return p->dir;
}
