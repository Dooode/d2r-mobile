// The main thread is tied to the fastest core (pin_update in vulkan_present.cpp). When something else holds that core, the thread
// can only wait, however idle the others are. On the AYN Thor Max, AYN's own software at times reads the fan speed every 1.5 s, and
// each reading keeps a core busy inside the kernel for 0.1 s: 19 late frames in 43 s on the one core, none in 44 s with all fast cores
// allowed (docs/fork/perf/2026-12-30-thor-cores.md). But the one core is 7% faster per frame. So: tied while nothing disturbs, all fast
// cores for a while after a disturbance. Pure logic; test: dm/android/tests/pin_policy_test.c.
#pragma once
#include <stdint.h>

#define PIN_BLOCKED_NS   2000000ull       // waited this long for the core within one frame: it is taken
#define PIN_ASIDE_NS     30000000000ull   // long enough to skip about 20 readings; leaving for one at a time still made each cost a frame
#define PIN_ASIDE_MAX_NS 240000000000ull  // a core that is taken every time we come back is tried less and less often
#define PIN_SOON_NS      5000000000ull    // blocked again this soon after coming back counts as "still taken": over three readings

typedef struct { uint64_t until, back, hold; unsigned count; } pin_aside;
// Once per frame. waited: time the thread waited for a core in the last frame. Returns 1 while it may use every fast core.
static inline int pin_aside_step(pin_aside *p, uint64_t now, uint64_t waited) {
    if (p->until) {
        if (now < p->until) return 1;
        p->until = 0; p->back = now; return 0;   // the wait just reported was not on the one core
    }
    if (waited < PIN_BLOCKED_NS) return 0;
    if (p->back && now - p->back < PIN_SOON_NS && p->hold) { p->hold *= 2; if (p->hold > PIN_ASIDE_MAX_NS) p->hold = PIN_ASIDE_MAX_NS; }
    else p->hold = PIN_ASIDE_NS;
    p->until = now + p->hold; p->count++;
    return 1;
}
// The cores to use meanwhile: all but the slowest kind, the pinned one included, so Android can pick whichever is free.
// khz[c] = top clock of core c, 0 = no such core. 0: nowhere else to go (the fast ones are all pinned already).
static inline unsigned pin_aside_mask(const unsigned *khz, int n, unsigned pinned) {
    unsigned low = ~0u, m = 0;
    for (int c = 0; c < n; c++) if (khz[c] && khz[c] < low) low = khz[c];
    for (int c = 0; c < n; c++) if (khz[c] > low) m |= 1u << c;
    return m & ~pinned ? m | pinned : 0;
}
