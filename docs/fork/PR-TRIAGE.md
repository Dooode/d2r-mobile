# Upstream pull requests: what is worth taking

Checked on 2026-12-29 against upstream `main` 13fe1ed. 54 pull requests were open; the 26 that affect Android were merged one at a time as a trial. "Reviewer" is upstream's reviewer yyan160, who measured on a Redmi K50 Ultra (Adreno 730). No speed has been measured on our two devices yet; the owner confirmed 323 on the Duo.

The Duo's Adreno 722 is most likely limited by its GPU, so GPU time and a steady lower frame rate matter most there. The Thor Max should mostly reach 60 fps, so for it heat and battery matter more. The first baseline run has to confirm both.

## Step 0: baseline

Before taking any performance pull request, run `perf-bench` on both devices with the current branch, in camp and in a fight. Without that, no later number means anything.

## Batch 1: fixes, take now

All of these were merged together on top of 323 as a trial, 326 apart: they build and pass every check.

| PR | What it does | Evidence | On the way in |
|---|---|---|---|
| 323 | Removes the black boxes on the Duo | Confirmed by the owner on the Duo | **Taken**, merge de9f534 |
| 369 | Game 1.0.35: Trove items can be taken out, 3D render scale works | Trove offsets checked by the reviewer; the renderer offsets only by the author, on HarmonyOS | Matters only for a 1.0.35 pack. Test the 3D scale on a device |
| 362 | Stops lost touches | Sound fix, reviewed | Its three `nativeEvent(2, …)` calls must become `(3, …)`. As written, a leaked drag can drop, buy or sell an item |
| 322 | Save export and import fixes | Tested by the author | None |
| 326 | More save import fixes | Tested by the author | Conflicts with 322, only in `SaveTransferTest.java`; keep both sets of tests |
| 355 | OK button in the name box | Tested by the author | None |
| 371 | Elysium mode: Hell act bosses drop the summoning statues again, which nothing else drops | Read in full, not tested in the game | Matters only in that mode |
| 361 | Boss Rush: no duplicate bosses after walking away from one | Read in full, not tested in the game | Matters only in that mode |

## Batch 2: speed, one at a time, measured on both devices

| Order | PR | What it does | Evidence | On the way in |
|---|---|---|---|---|
| 1 | 352 | Skips loads on cleared passes, fewer occlusion queries, narrower barriers | Author: 0.4 to 0.5 ms less GPU time on Adreno 750. Reviewer: no change on the 730 | Take the barrier part separately and last: it can corrupt the picture |
| 2 | 349 | 3D resolution follows the chosen frame rate; 30, 40, 60 and 120 fps options | An earlier version ran on a Retroid Pocket Flip 2; the current one and 120 Hz are untested | 48 files. Take the resolution and frame-rate parts, leave the USB installers. Overlaps 369. Likely the biggest gain for the Duo: a steady 40 or 30 |
| 3 | 360 | Drops to 30 fps after 5 seconds without input; batches vertex buffers | Author: about half the CPU load when idle. Not reviewed | Make the idle limit a setting. Battery and heat, not frame rate |
| 4 | 357 | Remembers pipelines, resets pools in the background, cached readback | Author: 16 to 20% less submit CPU time on Adreno 840. Reviewer: no change on the 730 | **Leave out the stencil `DONT_CARE` part.** It changes every pipeline key: warm-up hits fell from 73 to 7 |
| 5 | 359 | Descriptor cache | Author: 0.3 to 0.5 ms. Reviewer: correct, no change on the 730 | Only if CPU time is the limit |
| later | 368 | 10 fps in an idle menu, reacts to heat | Large idle savings on a Samsung | The reviewer found three defects: idle never starts in the phone's performance mode, the 120 Hz request is lowered, the memory check never runs |

## Batch 3: experience, your taste

| PR | What it does | Note |
|---|---|---|
| 372 | Swaps X and Y for Microsoft pads (0x045e) | Check first which ID the handhelds' built-in pads report, or it may swap them wrongly |
| 273 | Touch stick reaches full speed in half the travel | Reviewed, tests pass. Little use when you play with buttons |
| 297 | Chest markers on the minimap | Reviewed, checked on two phones |
| 275 | Ammunition count | One conflict |
| 276 | Chronicle item comparison, off by default | One conflict |
| 240 | Mercenary potion cooldown | One conflict and one edge case to fix |

Requests in upstream issues that suit handhelds and have no finished pull request: vibration in combat (issue 328, done here in `dm/host/dm_rumble.c`) and in-game graphics settings (issue 242, asked for on an AYN Odin). The settings screen in 349 would be the start for the second.

## Not taking

| PR | Why |
|---|---|
| 351 | CPU scheduling and 60 Hz lock. Doesn't compile as sent, and the reviewer's phone fell from 60.0 to 51.8 fps. Its 1:1 `vkCmdCopyImage` idea may be worth trying alone |
| 245 | 64 or 99 stash pages: five conflicts and save risk. Its fix for a held item vanishing is worth extracting |
| 234 | Changes gameplay |
| 221, 363, 365, 239 | Foldable layouts and safe areas; neither device needs them |
| 311 | Adreno 6xx draft |
| 316 | Reads the player's own `.nsp` files on the phone: only the first part of a pack builder, 3,300 lines, no use without the rest |
| 50, 61, 80, 82, 83, 104, 111, 164 | October pull requests, 170 or more commits behind and in conflict. Mostly small touch fixes; look at one again if its problem shows up |
| All iOS, macOS, tvOS and HarmonyOS pull requests | Android only |

## Already known not to help

From upstream's notes: `spirv-opt -O` on the shaders, and turning Vulkan robustness off. The game's heavy lighting shaders dominate GPU time.
