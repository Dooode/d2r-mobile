# Speed plan

Goal: a steady frame rate on the Retroid Pocket Duo and the AYN Thor Max. Steady matters more than high: 40 fps without drops plays better than 50 to 60.

**What we expect, to be confirmed by step 0.** The Duo's Adreno 722 is most likely limited by its GPU, so GPU time and a chosen lower frame rate matter most there. The Thor Max should mostly reach 60 fps, so for it heat and battery matter more.

## Rules for every step

1. One pull request per branch, `android/pr-<number>`, started from the last accepted state. Never two in one measurement.
2. Measure with the `perf-bench` skill: camp and a fight, fixed 3D scale, both devices, order A, B, A.
3. Keep it when it helps one device by more than A and A differ from each other, and doesn't hurt the other. The reviewer's single runs differed by about 0.4 ms GPU without a cause, so a gain below that needs more runs.
4. No new visual fault: compare screenshots of the same spot.
5. Warm-up still works: the hit count in `boot.log` stays where it was.
6. Write the result into `docs/fork/perf/`, also when it fails, and update [PR-TRIAGE.md](PR-TRIAGE.md).

## Step 0: baseline

Both devices, current branch, camp and a fight, at 60 fps with the scale fixed at 0.75, then once with the normal dynamic scale. Write down driver versions, temperatures and whether GPU or CPU time is the larger one. This decides how much steps 1 to 5 can bring. If the Duo turns out to be limited by its CPU, do step 5 before step 1.

## Step 1: 352, less work per frame for the GPU

- **What:** skips loading old picture data in 33 of 54 render passes, stops 49 unused occlusion queries per frame, narrows barriers, hashes faster.
- **Why first:** it cuts GPU time without touching picture quality, merges cleanly, and the Duo is short of exactly that.
- **Evidence:** author, 0.4 to 0.5 ms less GPU time on an Adreno 750. Reviewer, no change on a 730. The 722 has less memory bandwidth, so skipped loads may count for more.
- **Take in two parts:** first the loads, the queries and the hashing. Then, separately, the narrower barriers: a barrier that is too narrow corrupts the picture only sometimes and only on some drivers.
- **Switch off:** `gfx-noload=0`.
- **Pass:** at least 0.4 ms less GPU time on the Duo, no fault in 15 minutes of play.

## Step 2: 349, resolution that follows a chosen frame rate

- **What:** frame rate options of 30, 40, 60 and 120, and a dynamic 3D resolution that aims at the chosen one and reacts before frames are late.
- **Why:** probably the biggest gain for the Duo, because a steady 40 becomes possible. Also gives the Thor Max its 120 Hz option.
- **Evidence:** the author ran an earlier version on a Retroid Pocket Flip 2. The current version and 120 Hz are untested, and there are no measured numbers.
- **Take:** the frame rate options, the resolution controller and their tests. **Leave out:** the USB installers, the private bundle, the installer release workflow and the changes to `extract_game.py`, which are about half of its 48 files.
- **State:** built on 2026-12-30 on `android/pr-349`, together with the new Custom tab because both change the import pack. Tested on the Mac only: with slow frames injected, the scale went from 0.85 down to 0.70 and back up. **No speed measured yet.** What differs from the pull request is in [PR-TRIAGE.md](PR-TRIAGE.md).
- **Compare old and new:** put `DM_3D_SCALE_FAST=0` into `files/dm/env` and restart for the old controller, remove the line for the new one. Same app, same pack. The log line `3D 渲染比例` in `boot.log` shows each change and how long it took.
- **120 FPS** is offered only while the screen runs at 120 Hz or more. On 90 and 144 Hz screens, 60 now means 60; before, it was 90 and 72.
- **40 fps** divides evenly into 120 Hz but not into 60 Hz. Check each screen's refresh rates first (`adb shell dumpsys display | grep fps`); on a 60 Hz screen, 40 will judder and 30 is the steady choice.
- **Pass:** at a chosen 40 or 30 on the Duo, a fight with fewer than 1% late frames, and a picture the owner accepts.

## Step 3: 360, 30 fps when nobody plays

- **What:** 30 fps after five seconds without input, back to full speed on the next input. Also binds vertex buffers in batches.
- **Why:** battery and heat, mostly for the Thor Max. A cooler device throttles later.
- **Evidence:** author, 49% less CPU time when idle on an Adreno 840. Not reviewed by anyone.
- **Change on the way in:** make it a setting, because standing still while watching a fight counts as idle too. Test the buffer batching apart from it: that is a speed change of its own.
- **Pass:** no visible hitch on waking, and lower power in camp.

## Step 4: 357, less CPU work per frame

- **What:** remembers 128 pipelines instead of one, resets command pools in the background, reads results from cached memory.
- **Evidence:** author, lookups found in memory rose from 71% to 98%, 16 to 20% less submit time on an Adreno 840. Reviewer, no change on a 730.
- **Leave out the stencil `DONT_CARE` part.** It changes the key of every pipeline, so no saved warm-up list matches any more: hits fell from 73 to 7, and 104 pipelines were built during play instead of 2. That is the stutter this project worked to remove. It also gains nothing on the GPU.
- **Leave out its edge gesture part too:** 362 already does that, and it is where the conflict is.
- **Pass:** less submit CPU time on either device, warm-up hits unchanged.

## Step 5: 359, a larger descriptor cache

- **What:** keeps 512 descriptor sets at hand instead of one.
- **Evidence:** author, 0.3 to 0.5 ms less CPU time. Reviewer, the cache works (52% more hits) but time didn't change.
- **Why last:** a small gain, and only where the CPU is the limit. The code was reviewed as correct, so it is low risk.
- **Pass:** a measurable gain in a fight on either device. Otherwise leave it out: code that brings nothing still has to be maintained.

## After the five

Look at what still costs most in `boot.log`, and search `docs/android-notes/` before trying anything: many ideas were already measured there. 351 stays out.
