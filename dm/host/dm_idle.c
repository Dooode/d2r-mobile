// 30 fps while nobody plays, against heat and for the battery. Off unless DM_IDLE_SAVER=1 (files/dm/env): it becomes a row of the Custom tab
// if it proves itself on a device (docs/fork/SPEED-PLAN.md, step 3), because a row needs a new import pack. The idea is from upstream pull request 360.
// There, only a change of the input counted. But a stick or a finger that is held still reports nothing: whoever walked straight ahead for 5 s played on at 30 fps. So what is held counts too.
// The frame rate goes through the pacing of the framerate cap (hle_nvn.c present_auto_hz), and the dynamic 3D resolution pauses meanwhile (hle_oe.c dm_3d_scale_feed).
#include "dm_idle.h"
#include "hle.h"
#include <stdatomic.h>
#include <stdlib.h>
#define IDLE_NS 5000000000ull
int dm_loadscreen_up(void);
static _Atomic uint64_t g_last;   // the last time anything was held, changed or let go. 0 = no input yet: the start of the app runs at full speed
static _Atomic unsigned g_held;   // one bit per source
static _Atomic int g_on = -1;
void dm_idle_input(int from, int held) {
    unsigned bit = 1u << from; if (!held && !(atomic_load(&g_held) & bit)) return;   // the touch layer reports "no finger" over and over
    atomic_store(&g_last, now_ns());   // before the bit: a stick let go after 10 s must not look idle in between
    if (held) atomic_fetch_or(&g_held, bit); else atomic_fetch_and(&g_held, ~bit); }
int dm_idle(void) {
    static _Atomic int was; if (atomic_load(&g_on) < 0) { const char *e = getenv("DM_IDLE_SAVER"); atomic_store(&g_on, e && *e == '1'); }
    if (!atomic_load(&g_on)) return 0;
    uint64_t last = atomic_load(&g_last), now = now_ns(); int idle = 0;
    if (last && dm_loadscreen_up()) atomic_store(&g_last, now);   // loading takes its time in frames, and the 5 s begin after it
    else idle = last && !atomic_load(&g_held) && now > last && now - last >= IDLE_NS;
    if (atomic_exchange(&was, idle) != idle) LOG("idle: %s", idle ? "nobody plays, 30 fps" : "input, full speed");
    return idle; }
