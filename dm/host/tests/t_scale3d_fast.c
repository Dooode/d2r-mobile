// The fast 3D resolution controller (dm_scale3d_fast.h), fed with frame intervals and GPU times. Expected levels are worked out by hand from the rules at the top of that file.
// Many cases come from upstream pull request 349.
#include "../dm_scale3d_fast.h"
#include <stdio.h>
static int checks, fails;
#define CHECK(c, s) do { checks++; if (!(c)) { fails++; printf("FAIL line %d: %s (level %d)\n", __LINE__, s, c_.level); } } while (0)
static const float scale100[] = { 1.0f, .95f, .90f, .85f, .80f, .75f, .70f, .65f, .60f }, scale85[] = { .85f, .80f, .75f, .70f, .65f, .60f };
static s3f_ctl c_; static uint64_t t;
#define SEC 1000000000ull
static void start(int fps, int level, double gpu, const float *scale, int max) { c_ = (s3f_ctl){ .max_level = max, .scale = scale, .period_ms = 1000.0 / fps, .gpu_ms = gpu }; s3f_reset(&c_, level); t += 100 * SEC; }
static int run(double sec, double iv) { double ms = 0; int lv = c_.level; while (ms < sec * 1000) { ms += iv; t += (uint64_t)(iv * 1e6); lv = s3f_step(&c_, iv, t); } return lv; }
static double until_change(double iv) { double ms = 0; int lv = c_.level; while (c_.level == lv && ms < 6e5) { run(0.001, iv); ms += iv; } return ms / 1000; }   // seconds until the level changes
static void applied(double gpu) { s3f_applied(&c_, t); c_.gpu_ms = gpu; }   // the new size is in use, and its GPU times are there

int main(void) {
    // On the cap nothing moves, at every cap, also when frames come unevenly (40 FPS on a 60 Hz screen)
    static const int caps[] = { 30, 40, 60, 120 };
    for (int i = 0; i < 4; i++) { start(caps[i], 0, 0.95e3 / caps[i], scale100, 8); CHECK(run(20, 1000.0 / caps[i]) == 0, "on the cap"); }
    start(40, 0, 24, scale100, 8); for (int i = 0; i < 400; i++) run(0, 0), run(0.001, i % 2 ? 1000.0 / 30 : 1000.0 / 60); CHECK(c_.level == 0, "40 FPS on 60 Hz: 33 / 17 ms in turn is on the cap");

    // Too much for the GPU: within half a second, straight to the level that fits 90% of the period (gpu * r^2)
    start(30, 0, 50, scale100, 8); CHECK(run(0.3, 43.5) == 0 && run(0.2, 43.5) == 5, "50 ms at 30 FPS: 0.75^2 * 50 = 28 <= 30");
    CHECK(run(5, 43.5) == 5, "nothing is judged until the new size is in use");
    applied(-1); CHECK(run(0.4, 43.5) == 5, "nor on frames whose GPU time is not known yet"); c_.gpu_ms = 25; CHECK(run(1, 33.34) == 5, "then the new GPU time counts");
    start(60, 0, 30, scale100, 8); CHECK(run(0.5, 30) == 6, "30 ms at 60 FPS: 0.70^2 * 30 = 14.7 <= 15");
    start(120, 0, 10, scale85, 5); CHECK(run(0.5, 10) == 3, "10 ms at 120 FPS from 85%: (0.70 / 0.85)^2 * 10 = 6.8 <= 7.5");
    start(30, 7, 42, scale100, 8); CHECK(run(0.5, 43.5) == 8, "the lowest level is the end"); applied(40); CHECK(run(5, 43.5) == 8, "and stays");

    // Not the GPU's fault: a lower resolution would not help
    start(30, 0, 15, scale100, 8); CHECK(run(10, 43.5) == 0, "GPU at 45% of the period: the CPU is the brake");
    start(30, 0, 25, scale100, 8); CHECK(run(10, 43.5) == 0, "GPU time already fits");
    start(60, 0, 15.2, scale85, 5); CHECK(run(10, 33) == 0, "AYN Thor, hero selection: 15.2 ms of a 33 ms frame, the GPU at 295 of 680 MHz"); CHECK(run(10, 22) == 0, "also at 69% of the frame");
    start(60, 0, 21.7, scale85, 5); CHECK(run(0.5, 22) == 3, "the same device at full clock, 99% busy: (0.70 / 0.85)^2 * 21.7 = 14.7 <= 15");
    start(60, 0, 15.5, scale100, 8); run(2, 16.67); run(0.001, 120); CHECK(run(2, 16.67) == 0, "one stall of 120 ms is not a slow scene");
    start(60, 0, 15.5, scale100, 8); run(2, 16.67); run(0.001, 900); CHECK(run(2, 16.67) == 0, "nor is a stop of 900 ms");

    // GPU time unknown: one level at a time, and only when most frames are late
    start(30, 0, -1, scale100, 8); CHECK(run(0.5, 43.5) == 1, "one level"); applied(-1); CHECK(run(0.45, 43.5) == 1 && run(0.5, 43.5) == 2, "the next after the wait for GPU times");
    start(60, 0, -1, scale100, 8); run(2, 16.67); run(0.001, 100); CHECK(run(2, 16.67) == 0, "one slow frame");
    start(60, 3, -1, scale100, 8); CHECK(run(1.4, 16.67) == 3 && run(0.4, 16.67) == 2, "raising after 1.25 s on the cap");

    // Raising: the higher level's GPU time must fit, two levels at most
    start(60, 4, 6, scale100, 8); CHECK(run(1.4, 16.67) == 4 && run(0.4, 16.67) == 2, "a lot of room: two levels");
    start(60, 3, 13.2, scale100, 8); CHECK(run(1.8, 16.67) == 2, "13.2 ms at 85%: 14.8 at 90%, 16.5 at 95%: one level");
    start(60, 3, 14, scale100, 8); CHECK(run(29, 16.67) == 3, "14 ms at 85% would be 15.7 at 90%: not raised");
    CHECK(run(2, 16.67) == 2, "after 30 s it is tried all the same: an idle GPU clocks down, its time then looks full");

    // The CPU is the brake: the resolution comes back, one level at a time, as long as the GPU stays below 75% of the frame
    start(60, 5, 17, scale85, 5); CHECK(run(1.4, 28) == 5 && run(0.4, 28) == 4, "17 ms at 60%: 20 at 65%, 71% of 28 ms");
    start(60, 5, 17, scale85, 5); CHECK(run(10, 26) == 5, "77% of 26 ms is too much");
    start(60, 1, 20, scale85, 5); CHECK(run(10, 26) == 1, "77% busy: neither lower nor higher");

    // Taken back within 5 s: the next wait doubles, up to 20 s. A raise that lasted resets it
    start(60, 3, 10, scale100, 8); run(1.8, 16.67); CHECK(c_.level == 1, "raised"); applied(18); CHECK(run(0.6, 18.2) == 3, "taken back: (0.85 / 0.95)^2 * 18 = 14.4 <= 15"); CHECK(c_.raise_ms == 2500, "wait doubled");
    applied(6); CHECK(run(2.4, 16.67) == 3 && run(0.6, 16.67) == 1, "raised after 2.5 s"); applied(20); run(0.6, 20); CHECK(c_.raise_ms == 5000, "doubled again");
    for (int i = 0; i < 4; i++) { applied(5); double w = until_change(16.67), want = i == 0 ? 5 : i == 1 ? 10 : 20; CHECK(w > want && w < want + 0.6, "waits 5, 10, 20, 20 s"); applied(25); until_change(25); } CHECK(c_.raise_ms == S3F_RAISE_MAX_MS, "never more than 20 s");
    applied(5); until_change(16.67); CHECK(c_.applying, "raised"); applied(12); run(6, 16.67); c_.gpu_ms = 25; run(1, 25); CHECK(c_.raise_ms == S3F_RAISE_MS, "it lasted: back to 1.25 s");

    // A loading screen clears the window; the level stays
    start(60, 2, 20, scale100, 8); run(0.3, 25); s3f_clear(&c_); CHECK(run(0.3, 25) == 2, "the time before the loading screen does not count");
    // One level only (60% is chosen on the page): nothing to do
    start(60, 0, 40, scale100 + 8, 0); CHECK(run(5, 40) == 0, "no lower level");
    printf("%s t_scale3d_fast: %d checks, %d failed\n", fails ? "FAIL" : "PASS", checks, fails); return fails != 0;
}
