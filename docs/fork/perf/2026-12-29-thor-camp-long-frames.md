# AYN Thor Max, camp: a steady 60 fps on average, but 1 to 2 long frames per second

**Result.** At the camp fire the Thor holds 60 fps with GPU time to spare (12.3 ms per frame at 3D scale 0.75). Still, 99 frames in 80 s were late: median 28.8 ms, worst 77.7 ms. In those frames neither the GPU (about 13 ms) nor the render thread's own work (about 7 ms) was slow. Upstream counted 9 in 180 s of camp on a Redmi K50 Ultra.

**One proven cause.** The render thread is tied to a single core, CPU 7 (`pin_update` in `dm/android/vulkan_present.cpp`). Every 1.5 s AYN's settings app (`com.odin.settings`) runs a `cat` through the root helper `pservice` that takes 106 ms of CPU time. Whenever it lands on CPU 7, the render thread waits up to 18 ms, although every other core is idle for more than 80% of the time. The long frames repeat with the same 1.5 s period.

From one 8 s system trace (`atrace sched`) at the fire, with 19 long frames:

| | |
|---|---|
| Render thread ready but waiting for CPU 7 (waits over 1 ms) | 33 times, 344 ms in total |
| CPU 7 held by that `cat` | 198 ms |
| CPU 7 held by our own other threads | 126 ms |
| Long frames with a wait of over 4 ms behind the `cat` | 8 of 19 |
| Long frames without such a wait: cause unknown | 11 of 19 |

The Pulse app was running too. It calls the same helper more often, but none of the long commands came from it.

**Why it is tied to one core.** Upstream did it for the Redmi, whose scheduler never used its fastest core: 40.2 to 44.3 fps there. It was never measured on this chip.

## PR 352 in this scene

No gain: GPU on − off +0.18 ± 0.11 ms, 33 of 55 passes skip their loads. Noisier than the hero selection, because at the 60 fps cap the GPU clock moves between 475 and 680 MHz.

## Conditions

QCS8550, Adreno 740, driver 0x802a4035, Android 13, build bb90667 (engine as 89046af), game 1.0.35, 3D scale fixed at 0.75, performance mode 0, on mains power, battery 30 °C, Pulse running.

**Update, 2026-12-30:** the same rhythm explains about three quarters of the bursts in later runs at 60 fps, and there is a way to step aside to test ([figures](2026-12-30-late-frames-thor.md)).

## Not measured yet

Testing was paused before these. The engine needs no change for them:

1. `scripts/bench.sh start pin`: tied to CPU 7 against left to Android, alternating in one run.
2. `PIN=f8 scripts/bench.sh start pin`: any of the fast cores 3 to 7 against left to Android.
3. The same scene with Pulse force-stopped, to see whether it adds anything.
4. A fight, and everything on the Pocket Duo.

Compare the long frames per run, not only fps: the average is 60 either way. If 1 or 2 clearly wins, make it the default for this chip only.
