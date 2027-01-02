# Vibration strength

**State:** built 2026-12-30 (2a1d1c0), in `android/next`. The device plays a sample of each value while the player chooses. Open: how the four values feel on the Thor and the Duo.

**Wanted:** a setting that makes vibration weaker, and stronger where possible.

**Verdict:** possible. Amplitude is already sent to Android (1 to 255), and today's strongest hit is already 255, so the setting can only go **down** from today. "Strong" is today's level.

## State, 2026-12-30

**Built** on branch `android/companion` (2a1d1c0), with the pack that exists already (`e635d4bf`). Beyond the plan: the device plays a 0.2 s sample of each value while the player chooses, as strong as being hit.

Checked: tests; the row in the running game on a Mac in five languages (changed, applied, discarded, kept after a restart); in the Android emulator every strength arrives at the system's vibrator as planned (104, 169, 255; TICK, CLICK, HEAVY_CLICK; nothing when off).

**Open, needs both devices and a hand:**

- [ ] Steps 1 and 2 below: does each motor have amplitude control, and are the levels told apart?
- [ ] Is LIGHT still felt in combat? If not, raise the second number of `k_percent` in `dm/host/dm_rumble.c` (30). MEDIUM is the third (60). No new pack for either.
- [ ] Is the drop click for LIGHT and MEDIUM noticeable? An earlier attempt with lighter clicks was hard to feel, which is why every drop used the strongest one so far.
- [ ] The rest of the list under Tests

## Design

Custom tab, User Interface: **Vibration Strength**, OFF / LIGHT / MEDIUM / STRONG. One setting for combat and for valuable drops. "Loot Vibration" stays as its own switch.

| Value | Combat | Sent for: being hit / own hit / light damage / cast | Valuable drop |
|---|---|---|---|
| Off | none | – | none |
| Light | 30% | 104 / 78 / 58 / 55 | TICK |
| Medium | 60% | 169 / 117 / 76 / 71 | CLICK |
| Strong (default) | 100% | 255 / 169 / 100 / 93 | HEAVY_CLICK |

- Below 40 most motors don't turn, so only the part above it is scaled: `40 + (level - 40) * percent / 100`, on the value `dm_rumble_step` returns.
- On a motor without amplitude control the existing code already sends a shorter pulse instead. Lower levels shorten it further.
- Off is needed: the game's own Controller Vibration switch is hidden in touch mode, so touch players can't turn combat vibration off today.

The percentages are guesses, to be tuned by feel.

## Steps

1. **Ask the devices first:** `adb shell dumpsys vibrator_manager`, look for `AMPLITUDE_CONTROL`. Then `adb shell cmd vibrator_manager synced -f oneshot -a 300 60` and the same with `255`: do they feel different? If not, only pulse length matters there.
2. **Try levels without any build:** `DM_RUMBLE=40` in `files/dm/env` of D2R Dev, then restart.
3. ~~Scale in `dm_rumble.c`, a new key `rumble` in `dm_custom.c`, pass the value to `DmActivity.java` for drops.~~ Done (2a1d1c0).
4. ~~The row in `touch_layout.py` and `ui_text.tsv`.~~ Done on `android/companion` (556369f), key `rumble`, 0 to 3, default 3. It is in the pack, and shown since step 3.

## Tests

- Extend `dm/host/tests/t_rumble.c`: levels rise with the setting, never 1 to 39, Off never starts, switching to Off during a rumble stops it once, Strong is identical to today.
- Both devices, each value: hit, cast, valuable drop; touch and controller; still set after a restart; an external controller.
