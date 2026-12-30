---
name: perf-bench
description: Measure frame rate, GPU time and CPU time on a connected Android handheld and compare two builds or an engine switch on against off. Use before claiming that a change makes the game faster, and to judge performance pull requests.
---

# Measure performance

A number counts only when a single thing differs between the two runs.

Without the owner: `scripts/bench.sh auto <name> [sec] [target]` starts cool, enters the camp, records and closes the game. `scripts/bench.sh start [target]`, walk to the spot, `scripts/bench.sh record <name>`, and at the end `scripts/bench.sh clean` do the steps below. The owner walks the character; the script does the rest.

**Without the owner:** on a device where D2R Dev has no saves, the hero selection comes up by itself about 30 s after `start` and stands still. It is heavier than the camp and repeats to about 0.02 ms, so use it first for GPU changes. Wake the screen before (`adb shell input keyevent KEYCODE_WAKEUP`): the game doesn't start on a sleeping device.

## Temperature

The owner's limits: fan on above 65 °C, not over 80 °C at the hottest CPU or GPU sensor, except for a peak of about a second.

- `bench.sh` keeps `scripts/cool.sh` running from `start` to `clean`. For everything else (the owner plays, a trace, a loop of your own) start `scripts/cool.sh` in the background first, and `scripts/cool.sh stop` at the end.
- It sets the fan to full speed from 60 °C on and leaves it there, so both runs of a comparison are cooled alike. At 80 °C for two seconds, or 77 °C for three, it sends the game to the background, where it pauses. A run with a `STOP` line doesn't count: let the device cool below 50 °C, lower the load, repeat.
- It can switch the fan only on AYN devices. If it prints a line with `FAN`, ask the owner to switch the fan on by hand before going on. That is to be expected on the Retroid Pocket Duo, which hasn't been tried.
- Don't leave the device working with the screen off: AYN switches the fan off then.

## Setup, the same for both runs

- Same save, standing in the Act 1 camp near the fire without moving. Add a second scene with fighting for changes that affect CPU time.
- Same power mode on the handheld, screen refresh rate noted, not charging. Start both runs at about the same battery temperature: `adb shell dumpsys battery | grep temperature`.
- Fix the 3D resolution, otherwise the engine turns any gain into sharpness and the frame rate doesn't move:
  `printf 'DM_3D_SCALE=0.75\nDM_3D_SCALE_DYN=0\nDM_3D_SCALE_FLOOR=0.60\n' | adb shell "run-as com.xiaoboluo.d2r.dev sh -c 'cat > files/dm/android-debug.env'"`
- If both runs sit at the 60 fps cap, compare `GPU ms` and `submit CPU ms`, or raise the scale to 1.00.

## A switch the engine already has (best: one run, same temperature)

1. `echo 10 > files/dm/gfx-ab-toggle` and the target name `> files/dm/gfx-ab-target`, both through `run-as` as above. The engine then turns that optimization on and off every 10 seconds.
   Targets: `grep -oE 'ab_off\("[a-z]+"\)' dm/gfx/vulkan/engine/xbg_game.cpp | sort -u`
2. Restart the game, stand still for 90 seconds, pull `boot.log`.
3. `scripts/perf_report.py --ab boot.log`
4. For stutter instead of speed: `scripts/late_frames.py boot.log` counts late frames by cause and shows a rhythm that comes from outside the game.

## Two builds

1. Run A for 75 seconds, B for 75 seconds, then A again. Pull `boot.log` after each one.
2. `scripts/perf_report.py a1.log b.log a2.log`
3. If A and A again differ by as much as A and B do, the result is "no measurable difference".

## Report

Put the table in `docs/fork/perf/<date>-<topic>.md` with the device, driver version (`NVN caps` line in the log), scene, 3D scale, temperatures and the commit. Record failures as well, so nobody tries the same idea twice. Then remove the marker files and `android-debug.env`.

A change stays only if it helps one target device and doesn't hurt the other.
