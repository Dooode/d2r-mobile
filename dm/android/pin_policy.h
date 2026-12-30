// The main thread is tied to the fastest core (pin_update in vulkan_present.cpp). When something else holds that core, the thread
// can only wait, however idle the others are. On the AYN Thor Max the settings app starts a command every 1.5 s that keeps a core
// busy inside the kernel for up to 18 ms at a time, 80 to 106 ms in all, and two thirds of the late frames at 60 fps fall into
// its rhythm (docs/fork/perf/2026-12-30-late-frames-thor.md). This decides when to step aside to the other fast cores and when to
// come back. Pure logic; test: dm/android/tests/pin_policy_test.c.
#pragma once
#include <stdint.h>

#define PIN_BLOCKED_NS   2000000ull      // waited this long for the core within one frame: it is taken
#define PIN_ASIDE_NS     120000000ull    // stay away about as long as that command runs
#define PIN_ASIDE_MAX_NS 1920000000ull   // a core that is taken every time we come back (a stuck program) is tried less and less often
#define PIN_SOON_NS      100000000ull    // blocked again this soon after coming back counts as "still taken"

typedef struct { uint64_t until, back, hold; unsigned count; } pin_aside;
// Once per frame. waited: time the thread waited for a core in the last frame. Returns 1 while it should stay off its core.
static inline int pin_aside_step(pin_aside *p, uint64_t now, uint64_t waited) {
    if (p->until) {
        if (now < p->until) return 1;
        p->until = 0; p->back = now; return 0;   // the wait just reported was on the other cores
    }
    if (waited < PIN_BLOCKED_NS) return 0;
    if (p->back && now - p->back < PIN_SOON_NS && p->hold) { p->hold *= 2; if (p->hold > PIN_ASIDE_MAX_NS) p->hold = PIN_ASIDE_MAX_NS; }
    else p->hold = PIN_ASIDE_NS;
    p->until = now + p->hold; p->count++;
    return 1;
}
// The cores to use meanwhile: all that are neither pinned nor of the slowest kind. khz[c] = top clock of core c, 0 = no such core.
static inline unsigned pin_aside_mask(const unsigned *khz, int n, unsigned pinned) {
    unsigned low = ~0u, m = 0;
    for (int c = 0; c < n; c++) if (khz[c] && khz[c] < low) low = khz[c];
    for (int c = 0; c < n; c++) if (khz[c] > low && !(pinned >> c & 1)) m |= 1u << c;
    return m;   // 0: nowhere to go (two kinds of cores, the fast ones all pinned)
}
