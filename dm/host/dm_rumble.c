// Turns the rumble the game sends every frame into few, well-timed motor commands.
//
// What the game does (1.0.34 main+0xdfc604 and +0x1b64dd0): skills, hits and damage queue a rumble with a length, a fade-out and two
// strengths (low and high motor), taken from controllersettings.json and controllerskillsettings.json. While its "Controller Vibration"
// option is on, a worker thread calls SendVibrationValue twice per frame: first with zero, then with the current strength, which is zero
// too when nothing is running. It keeps both amplitudes at 1 and puts the strengths into the frequencies: low * 30 and high * 60.
//
// A phone motor is started for a duration and each start costs a call into the system, so it is only started again when the strength
// changes clearly or the last start is about to run out.
#include "dm_rumble.h"
#include "dm.h"
#include <stdatomic.h>
#include <stdlib.h>

#define MS 1000000ull
enum { FALL = 48, RISE = 16 };            // change in strength that is worth a new start
enum { WEAKEST = 40 };                    // of 255: below about this, most motors do not turn
static const uint64_t OFF_NS = 25 * MS;   // zero must last this long: the zero before each value is not a stop
static const uint64_t RENEW_NS = 200 * MS;   // a start lasts 300 ms (DmActivity.RUMBLE_MS)
static const uint64_t LOST_NS = 200 * MS;    // no word from the game (option switched off, loading): stop

static _Atomic int g_level, g_last;   // g_last: the last strength that was not zero
static _Atomic uint64_t g_off_since, g_heard;

static float unit(float x) { return x > 0 ? (x < 1 ? x : 1) : 0; }   // NaN gives 0

static int level_of(const float v[4]) {
    // DM_RUMBLE = strength in percent, 0 = off (files/dm/env)
    static _Atomic int gain = -1;
    int g = atomic_load(&gain);
    if (g < 0) { const char *e = getenv("DM_RUMBLE"); g = e ? atoi(e) : 100; g = g < 0 ? 0 : g > 300 ? 300 : g; atomic_store(&gain, g); }
    float low = v[0] > 0 ? unit(v[1] / 30) : 0, high = v[2] > 0 ? unit(v[3] / 60) : 0;
    // One motor stands in for two. The high motor of a controller is the light one: your own hits (high 1.0) stay below being hit (low 1.0).
    float s = high * 0.6f > low ? high * 0.6f : low;
    if (!g || s < 0.05f) return 0;   // moving over items asks for 0.02, which no phone motor can do
    int level = (int)((WEAKEST + (255 - WEAKEST) * s) * (float)g / 100);
    return level < 1 ? 1 : level > 255 ? 255 : level;
}

void dm_rumble_send(const float value[4]) {
    int level = level_of(value);
    uint64_t now = now_ns();
    // Before the level, so that a reader never pairs 0 with an old time. After a long silence the old strength is history, not the start of this pair
    if (!level && atomic_load(&g_level)) atomic_store(&g_off_since, now - atomic_load(&g_heard) < LOST_NS ? now : 0);
    if (level) atomic_store(&g_last, level);
    atomic_store(&g_level, level);
    atomic_store(&g_heard, now);
}

// "Vibration Strength". Strong is what the game asks for, and its strongest hit is already all a motor can do, so the setting only goes down from there.
// Only the part above WEAKEST gets smaller, or light hits would not be felt at all
static int scaled(int level, int setting) {
    static const int percent[] = { 0, 30, 60, 100 };
    return level <= WEAKEST || setting > 2 ? level : WEAKEST + (level - WEAKEST) * percent[setting] / 100;
}

int dm_rumble_step(uint64_t now, int setting) {
    static int running;
    static uint64_t started;
    int level = atomic_load(&g_level);
    uint64_t heard = atomic_load(&g_heard), off = atomic_load(&g_off_since);
    if (now > heard && now - heard > LOST_NS) level = 0;
    else if (!level && off && (now < off || now - off < OFF_NS)) level = atomic_load(&g_last);   // between the zero and the value of one frame
    if (!level || setting <= 0) {
        if (!running) return DM_RUMBLE_KEEP;
        running = 0;
        return 0;
    }
    if (running && level < running + RISE && level > running - FALL && now - started < RENEW_NS) return DM_RUMBLE_KEEP;
    running = level; started = now;   // as the game asked for it, so that the setting does not change when a new start is worth it
    return scaled(level, setting);
}
