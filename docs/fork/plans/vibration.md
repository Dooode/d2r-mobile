# Vibration strength

**State:** built 2026-12-30 (2a1d1c0), in `android/next`. The device plays a sample of each value while the player chooses. Open: how the four values feel on the Thor and the Duo.

**Wanted:** a setting that makes vibration weaker, and stronger where possible.

**Verdict:** possible. Amplitude is already sent to Android (1 to 255), and today's strongest hit is already 255, so the setting can only go **down** from today. "Strong" is today's level.

## Design

Custom tab, User Interface: **Vibration Strength**, OFF / LIGHT / MEDIUM / STRONG. One setting for combat and for valuable drops. "Loot Vibration" stays as its own switch.

| Value | Combat | Sent for: being hit / own hit / light damage / cast | Valuable drop |
|---|---|---|---|
| Off | none | – | none |
| Light | 30% | 104 / 78 / 58 / 56 | TICK |
| Medium | 60% | 169 / 117 / 76 / 72 | CLICK |
| Strong (default) | 100% | 255 / 169 / 100 / 93 | HEAVY_CLICK |

- Below 40 most motors don't turn, so only the part above it is scaled: `40 + (level - 40) * percent / 100`, on the value `dm_rumble_step` returns.
- On a motor without amplitude control the existing code already sends a shorter pulse instead. Lower levels shorten it further.
- Off is needed: the game's own Controller Vibration switch is hidden in touch mode, so touch players can't turn combat vibration off today.

The percentages are guesses, to be tuned by feel.

## Steps

1. **Ask the devices first:** `adb shell dumpsys vibrator_manager`, look for `AMPLITUDE_CONTROL`. Then `adb shell cmd vibrator_manager synced -f oneshot -a 300 60` and the same with `255`: do they feel different? If not, only pulse length matters there.
2. **Try levels without any build:** `DM_RUMBLE=40` in `files/dm/env` of D2R Dev, then restart.
3. Scale in `dm_rumble.c`, a new key `rumble` in `dm_custom.c` (with its own parse branch, or 2 and 3 load as 1), pass the value to `DmActivity.java` for drops.
4. The row in `touch_layout.py` and `ui_text.tsv`. **Forces a new pack**, so it goes in with the Custom tab. `test_touch_layout_options.py` demands that host and layout keys land together.

## Tests

- Extend `dm/host/tests/t_rumble.c`: levels rise with the setting, never 1 to 39, Off never starts, switching to Off during a rumble stops it once, Strong is identical to today.
- Both devices, each value: hit, cast, valuable drop; touch and controller; still set after a restart; an external controller.
