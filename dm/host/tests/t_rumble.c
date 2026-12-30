// Combat vibration (dm_rumble.c): replays what the game sends, with the lengths and strengths of its own settings files, at 60 fps.
#include "../dm_rumble.h"
#include <stdio.h>
#include <stdlib.h>
#include <math.h>

static uint64_t clock_ns = 1000000000ull; static int setting = 3;
uint64_t now_ns(void) { return clock_ns; }
static int fails;
#define CHECK(c, ...) do { if (!(c)) { fails++; printf("FAIL line %d: %s  ", __LINE__, #c); printf(__VA_ARGS__); puts(""); } } while (0)
static const uint64_t FRAME = 16666667;

typedef struct { int starts, stops, first, last, peak; double stop_ms; } result;

// The game's sender (main+0x1b64dd0)
static void game_send(float low, float high) {
    float v[4] = { 0, 0, 0, 0 };
    if (low > 0 || high > 0) { v[0] = 1; v[1] = low * 30; v[2] = 1; v[3] = high * 60; }
    dm_rumble_send(v);
}
static void look(result *r, uint64_t t0) {
    int a = dm_rumble_step(clock_ns, setting);
    if (a > 0) { r->starts++; if (!r->first) r->first = a; r->last = a; if (a > r->peak) r->peak = a; }
    if (a == 0) { r->stops++; r->stop_ms = (double)(clock_ns - t0) / 1e6; }
}
// One rumble with the game's envelope (main+0xdfc540), then half a second of the zeros it sends when idle. `between`: the frame's reading
// happens between the zero and the value of the same frame
static result play(float len, float fade, float low, float high, int between) {
    result r = { 0 }; uint64_t t0 = clock_ns;
    for (int f = 0; f < (int)((len + fade + .5f) * 60); f++) {
        float t = f / 60.f, k = t < len ? 1 : t < len + fade ? 1 - (t - len) / fade : 0;
        game_send(0, 0);
        if (between) look(&r, t0);
        clock_ns += 20000;
        game_send(low * k, high * k);
        if (!between) look(&r, t0);
        clock_ns += FRAME - 20000;
    }
    return r;
}

int main(void) {
    for (int between = 0; between < 2; between++) {
        result hit = play(.10f, 0, 0, 1, between), hurt = play(.15f, .2f, 1, 0, between), light = play(.12f, .2f, .28f, 0, between),
               cast = play(.10f, .10f, .25f, .2f, between), hover = play(.005f, 0, .02f, .02f, between);
        CHECK(hit.starts == 1 && hit.stops == 1, "%d starts %d stops", hit.starts, hit.stops);
        CHECK(hit.stop_ms > 90 && hit.stop_ms < 170, "stopped after %.0f ms", hit.stop_ms);
        CHECK(hurt.first == 255 && hurt.stops == 1 && hurt.starts >= 3 && hurt.starts <= 7, "first %d, %d starts, %d stops", hurt.first, hurt.starts, hurt.stops);
        CHECK(hurt.last < 130, "the fade-out is not followed: last start %d", hurt.last);
        CHECK(hurt.peak > hit.peak && hit.peak > light.peak && light.peak > cast.peak && cast.peak >= 40, "%d %d %d %d", hurt.peak, hit.peak, light.peak, cast.peak);
        CHECK(light.starts <= 3 && cast.starts <= 3, "%d %d", light.starts, cast.starts);
        CHECK(!hover.starts && !hover.stops, "%d", hover.starts);
    }
    // A long rumble is renewed before its 300 ms start runs out, and not on every frame
    result held = play(2, 0, .5f, 0, 0);
    CHECK(held.starts >= 7 && held.starts <= 11 && held.stops == 1, "%d starts %d stops", held.starts, held.stops);
    // Being hit during a cast takes over at once
    { result r = { 0 }; game_send(.25f, .2f); look(&r, 0); clock_ns += FRAME; game_send(1, 0); look(&r, 0); CHECK(r.starts == 2 && r.last == 255, "%d %d", r.starts, r.last); }
    // The option is switched off in the middle of a rumble: the game goes silent, the motor must stop, once
    { result r = { 0 }; for (int f = 0; f < 60; f++) { clock_ns += FRAME; look(&r, clock_ns); } CHECK(r.stops == 1 && r.starts <= 1, "%d stops %d starts", r.stops, r.starts); }
    // Values the game never sends must not start the motor or go out of range
    { result r = { 0 }; float bad[4] = { 1, NAN, 1, NAN }; clock_ns += FRAME; dm_rumble_send(bad); look(&r, 0); CHECK(!r.starts, "NaN started it");
      float big[4] = { 1, 1e9f, 1, 1e9f }; clock_ns += FRAME; dm_rumble_send(big); look(&r, 0); CHECK(r.first == 255, "%d", r.first); }
    // Vibration Strength. Strong is what the checks above saw. Weaker settings keep the order of the rumbles and their timing, and stay where a motor turns
    { static const int want[4][4] = { { 0, 0, 0, 0 }, { 104, 78, 58, 55 }, { 169, 117, 76, 71 }, { 255, 169, 100, 93 } }; result full[4], quiet = { 0 };
      for (int f = 0; f < 30; f++) { clock_ns += FRAME; look(&quiet, 0); }   // the motor still runs from the check above
      for (setting = 3; setting >= 0; setting--) {
        result r[4] = { play(.15f, .2f, 1, 0, 0), play(.10f, 0, 0, 1, 0), play(.12f, .2f, .28f, 0, 0), play(.10f, .10f, .25f, .2f, 0) };
        for (int i = 0; i < 4; i++) {
            if (setting == 3) full[i] = r[i];
            CHECK(r[i].peak == want[setting][i], "setting %d, rumble %d: %d instead of %d", setting, i, r[i].peak, want[setting][i]);
            if (setting) CHECK(r[i].last >= 40 && r[i].starts == full[i].starts && r[i].stops == 1 && fabs(r[i].stop_ms - full[i].stop_ms) < .01, "setting %d, rumble %d: last %d, %d starts, stop after %.0f", setting, i, r[i].last, r[i].starts, r[i].stop_ms);
            else CHECK(!r[i].starts && !r[i].stops, "off, but %d starts and %d stops", r[i].starts, r[i].stops); } } }
    // Changed while the motor runs: weaker at the next renewal, off at once and only once, and back on
    { result r = { 0 }; setting = 3; int f = 0;
      for (; f < 6; f++) { game_send(1, 0); look(&r, 0); clock_ns += FRAME; } CHECK(r.last == 255, "%d", r.last);
      for (setting = 1; f < 24; f++) { game_send(1, 0); look(&r, 0); clock_ns += FRAME; } CHECK(r.last == 104 && !r.stops, "%d, %d stops", r.last, r.stops);
      for (setting = 0; f < 60; f++) { game_send(1, 0); look(&r, 0); clock_ns += FRAME; } CHECK(r.stops == 1 && r.last == 104, "%d stops, last %d", r.stops, r.last);
      setting = 2; game_send(1, 0); look(&r, 0); CHECK(r.last == 169, "%d", r.last); setting = 3; }
    if (fails) return 1;
    puts("RUMBLE OK: hits, damage, casts, fade-out, long rumble, switched off, bad values, the four strengths");
    return 0;
}
