# Speed plan

Goal: a steady frame rate on the Retroid Pocket Duo and the AYN Thor Max. Steady matters more than high: 40 fps without drops plays better than 50 to 60.

**What we know so far.** The Thor Max is limited by its GPU in heavy scenes: about 49 fps at 3D scale 0.75 with the GPU at full clock, while the CPU needs only 7 ms per frame ([figures](perf/2026-12-29-pr352-thor.md)). In the camp and the Blood Moor it holds 60 fps with 12 ms of GPU time, so 60 is the setting for the Thor. So GPU time and resolution decide in the heavy scenes. On the Duo's smaller Adreno 722 they decide in the camp already: about 50 fps at 0.75, 16.9 ms of GPU time, 84% of the frame ([figures](perf/2026-12-31-duo.md)). A fight hasn't been measured there.

## Rules for every step

1. One pull request per branch, `android/pr-<number>`, started from the last accepted state. Never two in one measurement.
2. Measure with the `perf-bench` skill (`scripts/bench.sh`): camp and a fight, fixed 3D scale, both devices, order A, B, A.
3. Keep it when it helps one device by more than A and A differ from each other, and doesn't hurt the other. The reviewer's single runs differed by about 0.4 ms GPU without a cause, so a gain below that needs more runs.
4. No new visual fault: compare screenshots of the same spot.
5. GPU milliseconds follow the GPU's clock. Look at the GPU's share of the frame too: below about 80% the GPU is not the brake, and work saved there only lowers the clock.
6. Warm-up still works: the hit count in `boot.log` stays where it was.
7. Write the result into `docs/fork/perf/`, also when it fails, and update [PR-TRIAGE.md](PR-TRIAGE.md).

## Step 0: baseline

Both devices, current branch, camp and a fight, at 60 fps with the scale fixed at 0.75, then once with the normal dynamic scale. Write down driver versions, temperatures and whether GPU or CPU time is the larger one. This decides how much steps 1 to 5 can bring. If the Duo turns out to be limited by its CPU, do step 5 before step 1.

## Found on the way: late frames from a busy core

**This now looks like the biggest gain left on the Thor.** At 60 fps about three quarters of the bursts of late frames follow a timer of 1.52 s, and in 84% of the late frames neither the renderer nor the GPU was slow ([figures](perf/2026-12-30-late-frames-thor.md)). It fits a command of AYN's settings app that blocks the one core our main thread is tied to; a [trace](perf/2026-12-29-thor-camp-long-frames.md) had shown that for 8 of 19 late frames.

- **State:** solved on the Thor on 2026-12-30: 3 late frames in 75 s with the fix, 28 in 55 s without ([figures](perf/2026-12-30-thor-cores.md)). On `android/late-frames`, on by default. Open: the CPU time in a heavy fight, and the Duo.
- **Measure:** A/B targets `aside` and `pin`, parts 1 and 2 of the [test session](TEST-SESSION.md). Count late frames, not fps: the average is 60 either way.
- **Pass:** clearly fewer late frames, and a weaker rhythm in `scripts/late_frames.py`. Then it becomes the default for chips where it was measured.

## Step 1: 352, skip loading picture data that gets overwritten

- **Taken** (branch `android/pr-352`): when a full clear or a proven full-screen first draw starts a render pass, the GPU no longer loads the old contents first. Pipeline keys don't change, so warm-up lists stay valid.
- **Fixed on the way in:** the pull request could test a draw against vertex buffers left over from an earlier one, when a new query pool ended the pass between the check and the draw.
- **Evidence:** author, 33 of 54 passes and 0.4 to 0.5 ms less GPU time on an Adreno 750. Upstream on a 730, 13 passes and −0.19 ± 0.27 ms. The Duo's 722 has less memory bandwidth, so the skipped loads may count for more there.
- **Thor Max, 2026-12-29:** no gain. Hero selection +0.05 ± 0.02 ms ([figures](perf/2026-12-29-pr352-thor.md)), camp +0.18 ± 0.11 ms. The branch waits for the Duo: no gain there either means it is dropped.
- **Measure:** A/B target `noload`, one build. **Switch off:** `gfx-noload` containing `0`.
- **Pass:** at least 0.4 ms less GPU time on the Duo, no fault in 15 minutes of play.

Left out, with the reason:

| Part | Why not |
|---|---|
| Narrower render-pass dependencies | They are part of every pipeline key, so every saved warm-up list stops matching. Same flaw as the stencil part of 357; the upstream review didn't mention it |
| No occlusion queries unless the game reads them | On the Adreno 730 this made the GPU 1.75 ms per frame **slower** ([measured upstream](../android-notes/2026-10-21-night-merge.md)). On the Thor Max 0.44 ± 0.01 ms slower. Switch `occ` measures it on the Duo |
| Narrower barriers | On the 730, dropping the barriers entirely gained nothing measurable ([figures](../android-notes/2026-10-20-probes-touch.md)), and a barrier that is too narrow corrupts the picture only sometimes |
| Dropping an unused depth attachment | Changes the keys of the affected pipelines. Upstream puts all such passes at 0.12 ms per frame together |
| Copying texel buffers without checking them | Two bugs: the stored hash goes stale after such a copy, so later changes can be missed, and only one of the two frame slots ever checks again |
| Faster hash (CRC32C) | Correct and twice as fast, but all hashing costs about 0.1 ms per frame. Take it if the baseline shows more |

## Step 2: 349, resolution that follows a chosen frame rate

- **What:** frame rate options of 30, 40, 60 and 120, and a dynamic 3D resolution that aims at the chosen one and reacts before frames are late.
- **Why:** probably the biggest gain for the Duo, because a steady 40 becomes possible. Also gives the Thor Max its 120 Hz option.
- **Evidence:** the author ran an earlier version on a Retroid Pocket Flip 2. The current version and 120 Hz are untested, and there are no measured numbers.
- **Take:** the frame rate options, the resolution controller and their tests. **Leave out:** the USB installers, the private bundle, the installer release workflow and the changes to `extract_game.py`, which are about half of its 48 files.
- **State:** built on 2026-12-30 on `android/pr-349`, together with the new Custom tab because both change the import pack. On the Thor it holds 40 and 60 FPS at 85% in the camp and the Blood Moor ([figures](perf/2026-12-30-pr349-thor.md)). Open: a heavy fight, old against new controller, the Duo, and whether Pulse is what makes 60 steadier. What differs from the pull request is in [PR-TRIAGE.md](PR-TRIAGE.md).
- **Compare old and new:** put `DM_3D_SCALE_FAST=0` into `files/dm/env` and restart for the old controller, remove the line for the new one. Same app, same pack. The log line `3D 渲染比例` in `boot.log` shows each change and how long it took.
- **120 FPS** is offered only while the screen runs at 120 Hz or more. On 90 and 144 Hz screens, 60 now means 60; before, it was 90 and 72.
- **40 fps** divides evenly into 120 Hz but not into 60 Hz. Check each screen's refresh rates first (`adb shell dumpsys display | grep fps`); on a 60 Hz screen, 40 will judder and 30 is the steady choice.
- **Pass:** at a chosen 40 or 30 on the Duo, a fight with fewer than 1% late frames, and a picture the owner accepts.

## Step 3: 360, 30 fps when nobody plays

- **What:** 30 fps after five seconds without input, back to full speed on the next input. Also binds vertex buffers in batches.
- **Why:** battery and heat, mostly for the Thor Max. A cooler device throttles later.
- **Evidence:** author, 49% less CPU time when idle on an Adreno 840. Not reviewed by anyone.
- **State:** built on 2026-12-30 on `android/pr-360`, which starts from `android/pr-349`. The idle part is written anew, because the pull request also dropped to 30 fps while walking with the stick held still ([what differs](PR-TRIAGE.md)). Same import pack.
- **It becomes a setting if it passes,** because standing still while watching a fight counts as idle too. The row in the Custom tab needs a new import pack, so it waits for the result.
- **Measure idle:** camp, 90 s without touching anything, once with the line `DM_IDLE_SAVER=1` in `files/dm/env` and a restart, once without. Compare the GPU's share, the temperatures in the report, and the feel of the first step after a pause. `boot.log` says `idle: nobody plays` and `idle: input`. It starts to count after the first input.
- **Measure batching apart from it:** A/B target `vbbatch`, one build, idle switched off. It can only save submit CPU time. **Measured on the Thor on 2026-12-30: no gain** (0.00 ± 0.02 ms, [figures](perf/2026-12-30-thor-cores.md)). Stays off.
- **Pass:** idle: no visible hitch on waking, and a cooler device in camp. Batching: less submit CPU time by more than its error. Otherwise it goes out again.

## Step 4: 357, less CPU work per frame

- **What:** a draw finds its pipeline among the last 512 instead of only the previous draw's.
- **Why:** on the Thor about 280 of 1,530 draws per frame miss today, and each miss builds the whole pipeline description and a key from it.
- **Evidence:** author, lookups found in memory rose from 71% to 98%, 16 to 20% less submit time on an Adreno 840, for all parts together. Reviewer, no change on a 730.
- **State:** built on 2026-12-30 on `android/pr-357`, which starts from `android/pr-360`. The table is written anew ([what differs](PR-TRIAGE.md)). Same import pack, same pipeline keys.
- **Measure:** A/B target `pipeways`, one build. `NVN PERF pipememo` in `boot.log` shows `misses` (should fall from about 280 to nearly none) and `older` (hits the single entry would have missed).
- **On the Duo,** look at the line `NVN arena chunk cached=0 memoryType=… flags=…` once. If `flags` lacks 0x8, readback memory is not cached there, and `DM_GFX_READBACK_CACHED=1` in `files/dm/env` is worth a run.
- **Left out:** the stencil `DONT_CARE` part. It changes the key of every pipeline, so no saved warm-up list matches any more: hits fell from 73 to 7, and 104 pipelines were built during play instead of 2. That is the stutter this project worked to remove. It also gains nothing on the GPU.
- **Pass:** less submit CPU time on either device by more than its error, warm-up hits unchanged. **Passed on the Thor on 2026-12-30:** -0.30 ± 0.02 ms, 39 misses instead of 380 ([figures](perf/2026-12-30-thor-cores.md)).

## Step 5: 359, a larger descriptor cache

- **Decided without a device, on 2026-12-30:** the table of 512 descriptor sets stays out. In a benchmark with the Thor's own counts it is not faster than today's lookup, and slower once new sets come in ([figures and reasons](PR-TRIAGE.md)).
- **Taken:** a faster hash for the same lookup, on `android/pr-359`. It saves about 0.03 ms of a 5.5 ms submit on a Mac. A run on a device can't resolve that, so there is nothing to measure, only to play.

## After the five

Looked at on 2026-12-30, with the Thor's log at 60 fps: the renderer needs 5 to 6 ms of CPU time per frame, the main thread 9 to 12 ms with it, the GPU about 12 ms, of 16.7. **On the Thor no part of the renderer is worth more work before the late frames are solved** (see "Found on the way"). For a heavy fight and for the Duo this is open until they are measured, all in one [test session](TEST-SESSION.md).

Search `docs/android-notes/` before trying anything: many ideas were already measured there. 351 stays out. D2R-Rakanishu was compared on 2026-12-30 and has no speed change that we lack ([RAKANISHU.md](RAKANISHU.md#speed)).
