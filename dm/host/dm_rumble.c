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
enum { LEAST = 40 };                      // of 255: below about this most motors do not turn
static const uint64_t OFF_NS = 25 * MS;   // zero must last this long: the zero before each value is not a stop
static const uint64_t RENEW_NS = 200 * MS;   // a start lasts 300 ms (DmActivity.RUMBLE_MS)
static const uint64_t LOST_NS = 200 * MS;    // no word from the game (option switched off, loading): stop
static const uint64_t TRY_NS = 180 * MS;     // the sample
static const int k_percent[] = { 0, 30, 60, 100 };   // by setting; today's strength is already the most a motor can do

static _Atomic int g_level, g_last;   // g_last: the last strength that was not zero
static _Atomic uint64_t g_off_since, g_heard, g_try_until;
static _Atomic int g_setting = 3, g_try;

static int known(int setting) { return setting < 0 ? 0 : setting > 3 ? 3 : setting; }
void dm_rumble_strength(int setting) { atomic_store(&g_setting, known(setting)); }
void dm_rumble_try(int setting) { atomic_store(&g_try, known(setting)); atomic_store(&g_try_until, now_ns() + TRY_NS); }
// Only what is above the least a motor needs gets smaller, so a weak rumble is still felt
static int scaled(int level, int setting) { const int p = k_percent[setting]; return !p ? 0 : level > LEAST ? LEAST + (level - LEAST) * p / 100 : level; }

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
    int level = (int)((LEAST + (255 - LEAST) * s) * (float)g / 100);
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

int dm_rumble_step(uint64_t now) {
    static int running;
    static uint64_t started;
    int level = atomic_load(&g_level);
    uint64_t heard = atomic_load(&g_heard), off = atomic_load(&g_off_since);
    if (now > heard && now - heard > LOST_NS) level = 0;
    else if (!level && off && (now < off || now - off < OFF_NS)) level = atomic_load(&g_last);   // between the zero and the value of one frame
    level = now < atomic_load(&g_try_until) ? scaled(255, atomic_load(&g_try)) : scaled(level, atomic_load(&g_setting));   // the sample feels like being hit
    if (!level) {
        if (!running) return DM_RUMBLE_KEEP;
        running = 0;
        return 0;
    }
    if (running && level < running + RISE && level > running - FALL && now - started < RENEW_NS) return DM_RUMBLE_KEEP;
    running = level; started = now;
    return level;
}
