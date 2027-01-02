// The game's own controller rumble, passed on to a vibration motor (upstream issue 328). See dm_rumble.c.
#pragma once
#include <stdint.h>
enum { DM_RUMBLE_KEEP = -1 };
void dm_rumble_send(const float value[4]);   // nn::hid::VibrationValue from the game; any thread
void dm_rumble_strength(int setting);        // "Vibration Strength" in the Custom tab: 0 off, 1 light, 2 medium, 3 strong; any thread
void dm_rumble_try(int setting);             // a short sample of a setting while the player chooses; any thread
int dm_rumble_step(uint64_t now);            // once per frame, one thread: DM_RUMBLE_KEEP, 0 = stop, 1..255 = run the motor at this strength
