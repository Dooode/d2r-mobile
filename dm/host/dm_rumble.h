// The game's own controller rumble, passed on to a vibration motor (upstream issue 328). See dm_rumble.c.
#pragma once
#include <stdint.h>
enum { DM_RUMBLE_KEEP = -1 };
void dm_rumble_send(const float value[4]);   // nn::hid::VibrationValue from the game; any thread
int dm_rumble_step(uint64_t now);            // once per frame, one thread: DM_RUMBLE_KEEP, 0 = stop, 1..255 = run the motor at this strength
