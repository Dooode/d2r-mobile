# Test session: everything built and not yet measured

One install covers it all: the app from `android/late-frames`, with the import pack that is already on the device. New things are off or behind a switch, so without the lines below it plays like the build before. The most promising parts come first; stop anywhere.

The assistant runs the commands, the owner walks the character and plays. `bench.sh` starts the temperature guard by itself (fan from 60 °C, the game is paused at 77 °C). Before parts 4 to 6, start `scripts/cool.sh` by hand.

## AYN Thor Max, about 30 minutes

Before: battery over 50%, not charging, screen at 120 Hz, Framerate Cap 60. Camp, near the fire, standing still.

| # | What | Commands | Time | Passes when |
|---|---|---|---|---|
| 1 | **All fast cores after a blocked core** ([why](perf/2026-12-30-thor-cores.md)) | `FANREAD=1 scripts/bench.sh auto aside-30s 75`, needs a build after 0c1bae1 | 2 min | at most 3 late frames (28 in 55 s before) |
| 2 | ~~Other choices of cores~~ | done: cores 3 to 7 had no late frames | | |
| 3 | **Faster pipeline lookup** (357). Vertex buffers in batches: done, no gain | `scripts/bench.sh auto pipeways 75 pipeways` | 2 min | less submit CPU time by more than its error; `misses` in the `pipememo` line near 0; warm-up hits as before |
| 4 | **30 FPS when nobody plays** (360) | line `DM_IDLE_SAVER=1` in `files/dm/env`, restart; 90 s without a touch, then walk | 4 min | no hitch in the first step, cooler or less GPU load. Take the line out afterwards |
| 5 | **Left stick in the menus** | none: Custom tab, kill board, rift page | 3 min | up and down select, left and right change, the character stands still meanwhile |
| 6 | **A heavy fight** with Dynamic Resolution (349) | none; again with `DM_3D_SCALE_FAST=0` for the old controller | 6 min | fewer than 1% late frames, a picture the owner accepts |

**Heat first.** With Pulse off, loading a level pushes one core over the 80 °C limit for about a second ([figures](perf/2026-12-30-thor-cores.md)). Limit the clock with Pulse, or ask the owner whether such peaks are fine, before anything here runs again.

## Retroid Pocket Duo, about 25 minutes

Nothing of the speed plan has been measured there, and it is the device with less to spare. It needs the import pack first. `cool.sh` may not be able to switch its fan: then switch it on by hand.

1. Refresh rates of the screen. 40 FPS needs 120 Hz, 45 would need 90 Hz.
2. Baseline without a target: `scripts/bench.sh start`, `record base 90`, in camp. The GPU's share and the submit time decide what matters there.
3. `start noload` and `record noload 90` (352). Needs a build of `android/pr-352`, which is not in this app. Only if the baseline shows the GPU as the limit.
4. `start aside`, `start pipeways`, as above.
5. One line in `boot.log`: `NVN arena chunk cached=0 … flags=`. Without 0x8 in the flags, try `DM_GFX_READBACK_CACHED=1`.
6. Play: no black boxes, a fight at Framerate Cap 40 or 30.

## Afterwards

`scripts/bench.sh clean`, `scripts/cool.sh stop`, and check that nothing of ours still runs: `adb shell ps -A -o USER,PID,TIME,ARGS | grep '^shell'`. Results go to `docs/fork/perf/`. What passes becomes the default or a setting; what doesn't is taken out again.
