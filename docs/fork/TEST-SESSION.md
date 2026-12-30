# Test session: everything built and not yet measured

One install covers it all: the app from `android/late-frames`, with the import pack that is already on the device. New things are off or behind a switch, so without the lines below it plays like the build before. The most promising parts come first; stop anywhere.

The assistant runs the commands, the owner walks the character and plays. `bench.sh` starts the temperature guard by itself (fan from 60 °C, the game is paused at 77 °C). Before parts 4 to 6, start `scripts/cool.sh` by hand.

## AYN Thor Max, about 30 minutes

Before: battery over 50%, not charging, Pulse off, screen at 120 Hz, Framerate Cap 60. Camp, near the fire, standing still.

| # | What | Commands | Time | Passes when |
|---|---|---|---|---|
| 1 | **Stepping aside from a busy core** ([why](perf/2026-12-30-late-frames-thor.md)) | `scripts/bench.sh start aside`, then `record aside 120` | 4 min | clearly fewer late frames while it is on, and the 1.52 s rhythm is weaker |
| 2 | **Other choices of cores** | `start pin` and `record pin 120`, then `PIN=f8 scripts/bench.sh start pin` and `record pin-f8 120` | 8 min | the fewest late frames of 1 and 2 becomes the default for this chip |
| 3 | **Faster pipeline lookup** (357), **vertex buffers in batches** (360) | `start pipeways` and `record pipeways 90`, `start vbbatch` and `record vbbatch 90` | 7 min | less submit CPU time by more than its error; `misses` in the `pipememo` line near 0; warm-up hits as before |
| 4 | **30 FPS when nobody plays** (360) | line `DM_IDLE_SAVER=1` in `files/dm/env`, restart; 90 s without a touch, then walk | 4 min | no hitch in the first step, cooler or less GPU load. Take the line out afterwards |
| 5 | **Left stick in the menus** | none: Custom tab, kill board, rift page | 3 min | up and down select, left and right change, the character stands still meanwhile |
| 6 | **A heavy fight** with Dynamic Resolution (349) | none; again with `DM_3D_SCALE_FAST=0` for the old controller | 6 min | fewer than 1% late frames, a picture the owner accepts |

While part 1 records, look once at what AYN's command reads (it only lists processes):

```bash
adb shell 'for i in 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15 16 17 18 19 20; do ps -A -o USER,ARGS | grep -E "^root +cat "; sleep 0.1; done'
```

**The guard can hide the effect.** From 60 °C on it takes the fan out of the Smart mode. If the rhythm is gone in every run, compare one run below 60 °C in Smart mode with one in Sport mode. If only Smart has the rhythm, the cure is a fan setting and not our code.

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
