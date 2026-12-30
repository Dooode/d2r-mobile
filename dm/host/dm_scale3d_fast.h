// Dynamic 3D resolution, the fast controller: aims at the chosen framerate cap and uses the GPU's time per frame. From upstream pull request 349, reworked.
// Pure functions: hle_oe.c feeds them every frame, the unit test (t_scale3d_fast.c) feeds them sequences. Level 0 = the configured scale, higher = lower resolution.
//   Lower  the average frame interval of the last 350 ms is more than 5% over the cap's period and the GPU is what takes the time: go straight to the level whose predicted GPU time
//          is at most 90% of the period. Without GPU times: one level at a time. "The GPU is what takes the time" = it is busy for at least 80% of the average frame. Below that the CPU
//          is the brake or the GPU runs at a low clock: fewer pixels then only let the clock fall further. Seen on an Adreno 740: from 85% down to 60% the GPU time stayed at 15 ms while
//          the clock sat at 295 of 680 MHz, and the framerate fell.
//   Raise  on the cap for 1.25 s and the predicted GPU time of the higher level fits: at most two levels at once. Taken back within 5 s: the next wait is twice as long, up to 20 s, so
//          the picture does not pump. Also one level after 30 s on the cap without that headroom (longer in the same way): a GPU with little to do lowers its clock, and then its
//          time per frame looks full.
//          Off the cap: one level when the GPU would still be busy for at most 75% of the frame. More pixels cost nothing there, and they keep the clock up.
//   The prediction lets the whole GPU time grow with the number of pixels. In truth a part of it is fixed, so raising is on the careful side.
//   After a change nothing is judged until the new size is in use, and then until GPU times of that size arrive (at most 0.5 s).
#pragma once
#include <stdint.h>
#include <string.h>

#define S3F_WINDOW_MS 350.0
#define S3F_RAISE_MS 1250.0
#define S3F_RAISE_MAX_MS 20000.0
#define S3F_PROBE_MS 30000.0
#define S3F_BUSY 0.80        // the GPU's share of a frame from which it counts as the brake
#define S3F_IDLE 0.75        // the share it may reach at the higher level when the CPU is the brake; below S3F_BUSY, so that the raise is not taken back at once
#define S3F_BREAK_MS 250.0   // a longer interval is a stop (loading, a system dialog), not a slow frame
typedef struct {
    int level, max_level; const float *scale;   // scale[0 .. max_level]
    double period_ms, gpu_ms;                   // gpu_ms <= 0: unknown
    double iv[64], sum, capped; unsigned first, n;   // the last 350 ms. capped: every interval counts at most 1.5 periods, so that one stall does not look like a slow scene
    double good_ms, on_cap_ms, raise_ms; uint64_t raised_at, gpu_wait_until; int applying, wait_gpu;
} s3f_ctl;

static inline double s3f_cap_iv(const s3f_ctl *c, double iv) { double m = c->period_ms * 1.5; return iv < m ? iv : m; }
static inline void s3f_clear(s3f_ctl *c) { c->sum = c->capped = c->good_ms = 0; c->first = c->n = 0; }
static inline void s3f_reset(s3f_ctl *c, int level) { c->level = level; s3f_clear(c); c->on_cap_ms = 0; c->raise_ms = S3F_RAISE_MS; c->raised_at = 0; c->applying = c->wait_gpu = 0; }
static inline void s3f_applied(s3f_ctl *c, uint64_t now) { c->applying = 0; c->wait_gpu = 1; c->gpu_wait_until = now + 500000000ull; s3f_clear(c); }   // the 3D targets have the new size
static inline double s3f_predict(const s3f_ctl *c, int lv) { double r = c->scale[lv] / c->scale[c->level]; return c->gpu_ms * r * r; }
static inline int s3f_go(s3f_ctl *c, int lv, uint64_t now) {
    if (lv > c->level && c->raised_at) { c->raise_ms = now - c->raised_at < 5000000000ull ? c->raise_ms * 2 : S3F_RAISE_MS; if (c->raise_ms > S3F_RAISE_MAX_MS) c->raise_ms = S3F_RAISE_MAX_MS; }
    c->raised_at = lv < c->level ? now : 0; c->level = lv; c->applying = 1; c->on_cap_ms = 0; s3f_clear(c); return lv; }
static inline int s3f_step(s3f_ctl *c, double iv, uint64_t now) {   // one frame; returns the level
    if (iv <= 0 || c->applying || c->max_level <= 0) return c->level;
    if (iv > S3F_BREAK_MS) { s3f_clear(c); return c->level; }
    if (c->wait_gpu) { if (c->gpu_ms > 0 || now >= c->gpu_wait_until) c->wait_gpu = 0; return c->level; }
    while (c->n == 64 || (c->n > 1 && c->sum - c->iv[c->first] >= S3F_WINDOW_MS)) { c->sum -= c->iv[c->first]; c->capped -= s3f_cap_iv(c, c->iv[c->first]); c->first = (c->first + 1) % 64; c->n--; }
    c->iv[(c->first + c->n++) % 64] = iv; c->sum += iv; c->capped += s3f_cap_iv(c, iv);
    if (c->sum < S3F_WINDOW_MS || c->n < 4) return c->level;
    double per = c->period_ms, avg = c->capped / c->n, frame = c->sum / c->n;
    if (avg > per * 1.05 && c->level < c->max_level && !(c->gpu_ms > 0 && c->gpu_ms < frame * S3F_BUSY)) {
        int lv = c->level;
        if (c->gpu_ms > 0) while (lv < c->max_level && s3f_predict(c, lv) > per * 0.90) lv++;
        else { unsigned slow = 0; for (unsigned i = 0; i < c->n; i++) slow += c->iv[(c->first + i) % 64] > per * 1.10; if (avg > per * 1.10 && slow * 5 >= c->n * 3) lv++; }
        if (lv > c->level) return s3f_go(c, lv, now); }
    if (avg > per * 1.02) {
        if (!c->level || !(c->gpu_ms > 0) || s3f_predict(c, c->level - 1) > frame * S3F_IDLE) { c->good_ms = 0; return c->level; }
        return (c->good_ms += iv) < c->raise_ms ? c->level : s3f_go(c, c->level - 1, now); }
    c->good_ms += iv; c->on_cap_ms += iv; if (!c->level) return 0;
    int lv = c->level - 1;
    if (!(c->gpu_ms > 0) || s3f_predict(c, lv) <= per * 0.90) {
        if (c->good_ms < c->raise_ms) return c->level;
        if (c->gpu_ms > 0 && lv > 0 && s3f_predict(c, lv - 1) <= per * 0.90) lv--;
        return s3f_go(c, lv, now); }
    c->good_ms = 0;
    return c->on_cap_ms >= S3F_PROBE_MS * c->raise_ms / S3F_RAISE_MS ? s3f_go(c, lv, now) : c->level;
}
