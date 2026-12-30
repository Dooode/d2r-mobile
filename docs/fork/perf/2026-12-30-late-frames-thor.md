# AYN Thor Max: most late frames follow a timer outside the game

> **Settled the same day:** the command reads the fan speed, and all fast cores avoid the late frames ([figures](2026-12-30-thor-cores.md)).

**Result.** At 60 fps on the clean device, about three quarters of the bursts of late frames come in a rhythm of 1.52 s. In 84% of the late frames neither the renderer nor the GPU was slow. The rhythm fits the command that AYN's settings app starts every 1.5 s, which in the [trace of 29 December](2026-12-29-thor-camp-long-frames.md) kept CPU 7 busy while our main thread, tied to CPU 7, waited for it. So the steps that make the renderer faster (357, 359) can't remove these late frames. Stepping aside might.

Not proven yet: that it is this command in these runs too. The log couldn't tell waiting for a core from sleeping. Builds from today on can.

## The figures

From the owner's runs of 2026-12-30, 02:31 to 02:39, build 36152ab, Framerate Cap 60, camp and Blood Moor. Evaluated with `scripts/late_frames.py`, loading screens left out.

| | Pulse off | Pulse on |
|---|---|---|
| Time, frames | 80 s, 4,800 | 85 s, 5,100 |
| Late frames, in bursts | 156 in 70 | 59 in 39 |
| Neither renderer nor GPU nor uploads slow | 84% | 81% |
| Strongest rhythm | 1.52 s, strength 0.64 (chance reaches 0.33) | 1.52 s, strength 0.74 (chance reaches 0.44) |
| Bursts beyond an even spread | 77% | 79% |

In a normal frame the main thread needs 9 to 12 ms of CPU time and the GPU about 12 ms, of 16.7. There is room. The late frames are 30 ms long in the middle.

## Why a higher priority doesn't help

In the trace our main thread has priority 110 and the command (`cat`, started as root by AYN's helper `pservice`) 120, so ours goes first. Still the command held the core for up to 18.3 ms without a break, 80 to 106 ms per start, over half of that on CPU 7. It works inside the kernel, where it can't be interrupted. A thread that may run only on that core has to wait, while the others are idle.

## What the app can do now

- **Stepping aside,** off until it is measured: when the main thread waited over 2 ms for its core within one frame, it goes to the other fast cores for 120 ms, then comes back. `dm/android/pin_policy.h`. In a simulation of the Thor's command one frame per start is hit instead of six, and the thread stays on the fastest core over 90% of the time. The risk: the other cores are slower, so frames there may be late for that reason.
- **The late-frame line in `boot.log`** says how long the main thread ran, waited for a core, slept and was paced, and on which core it was. Every 300 frames there is a summary.
- **`scripts/late_frames.py`** counts late frames by cause and looks for a rhythm. `scripts/bench.sh record` adds it to the report.

How to measure it: [test session](../TEST-SESSION.md), parts 1 and 2.

## Open

- What the command reads, and what for. If it belongs to the Smart fan mode, another fan mode removes the cause without any code of ours.
- The other quarter of the bursts.
