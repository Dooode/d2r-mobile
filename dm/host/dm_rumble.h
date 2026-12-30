// The game's own controller rumble, passed on to a vibration motor (upstream issue 328). See dm_rumble.c.
#pragma once
#include <stdint.h>
enum { DM_RUMBLE_KEEP = -1 };
void dm_rumble_send(const float value[4]);   // nn::hid::VibrationValue from the game; any thread
// Once per frame, one thread. setting = "Vibration Strength" of the Custom tab: 0 off, 1 light, 2 medium, 3 strong. Returns DM_RUMBLE_KEEP, 0 = stop, or 1..255 = run the
// motor at this strength
int dm_rumble_step(uint64_t now, int setting);
