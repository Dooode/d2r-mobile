# Upstream pull requests: decisions and reasons

Checked on 2026-12-29 against upstream `main` 13fe1ed, with 54 pull requests open. The code of each one stays available here as `upstream/pr/<number>`, even if upstream closes.

**How to read the evidence.** "Reviewer" is upstream's reviewer yyan160, who measured on a Redmi K50 Ultra (Adreno 730). "Author" is the pull request's author, on their own device. No speed has been measured on our two devices yet, so nobody's numbers here are proof for us. The owner confirmed 323 on the Duo.

**How we decide.** A fix goes in when the problem is real for our devices and the change is small enough to read in full. A speed change goes in only after it helps one of our devices and doesn't hurt the other. An extra waits until somebody wants it. Everything that only serves other platforms stays out.

## Merged

| PR | What it does | Why we took it | Watch for |
|---|---|---|---|
| 323 | Turns the dispatch-range guard on for the Adreno 722 with driver 0x8032 | Removes the black boxes on the Duo. Confirmed by the owner on the device | It applies to that model and driver only. After a driver update, check whether it is still on |
| 322 | Save export copies the folder when Android refuses to rename it | On a Samsung with Android 17 the rename was refused and the finished export was thrown away. Saves are the one thing a player can't get back | None |
| 326 | Import uses the exact character name and accepts a PC save folder as it is | A folder named `zanna` with `Zanna.d2s` inside was imported as a character that couldn't join a game, and one player's save ended up empty | It conflicted with 322 in `SaveTransferTest.java`; both sets of tests are kept. We also fixed renaming on disks that ignore case |
| 355 | The OK button in the name box works while a keyboard is still composing | Some keyboards hold a plain Latin name as unfinished text, so OK stayed disabled for a valid name | None |
| 362 | Touches survive inset changes, fast finger moves and edge gestures | Stops the stick or a button from going dead during play | As sent, a leaked touch ended as a finger lifted, which could drop, buy or sell a dragged item. We changed the three calls to cancel it |
| 369 | Game 1.0.35: Trove items can be taken out, and the 3D render scale works | The dynamic resolution our speed work depends on does nothing on 1.0.35 without it | The renderer offsets were tested only by the author, on HarmonyOS. No effect on 1.0.34 |
| 371 | Elysium mode: Hell act bosses drop the summoning statues again | Nothing else drops them, so the set could never be completed | Matters only in that mode. Not tested in the game |
| 361 | Boss Rush: no duplicate boss after walking away from one | The host looked bosses up by an ID that changes when their room goes inactive | Matters only in that mode. Not tested in the game |

## Partly taken, not accepted yet

| PR | What we took | What we changed | Left out |
|---|---|---|---|
| 349 | Framerate Cap with 30, 40, 60 and 120 FPS, and a dynamic 3D resolution that follows GPU time | GPU time is summed over all submits of a frame; the pull request averaged each submit, which reads too low. It lowers only when the GPU is busy for at least 80% of the frame: the pull request's rule went down to 60% on the Thor Max without the GPU being the brake ([figures](perf/2026-12-30-pr349-thor.md)). It raises more carefully after a failed try. Our defaults stay: 60 FPS and 85%, not the highest refresh rate and 100% | The USB installers and their release workflow, the private bundle and its build tools, the changes to `extract_game.py`, the fixed 900p profile, the debug diagnostics |
| 357 | Remembers many pipelines instead of the previous draw's | The table is written anew. As sent, every draw hashes about 400 bytes first, also the four of five that the comparison with the previous draw already answers; ours compares first. Its 64 sets of two lose entries when a scene has about a hundred pipelines; ours has 128 sets of four. Its CRC path never runs, because the app is built for ARMv8.0 | The stencil part changes every pipeline key, so warm-up lists stop matching. The gesture part: 362 does that. Command pools reset in the background: the Android app switches that on already. Readback from cached memory: the Thor already gets a cached type (6, flags 0xf), as the 730 did |
| 359 | Of the larger descriptor cache, only a faster hash | The hash works on four words at a time. The one in the pull request uses CRC instructions, which our ARMv8.0 build leaves out, so it would have run the old one | The table of 512 sets. On the Thor 1,050 of 1,570 lookups per frame already skip the search, and the other 520 have to build and hash their key with the table too. It saves only the search, and every new set empties the whole table. Benchmark with these numbers on a Mac, per frame: today 68 to 73 µs, table 81 to 89 µs with one new set per frame and 96 to 119 µs with four, today's lookup with the faster hash 38 to 40 µs. The Thor has 1.3 new sets per frame, and its submit takes 5,500 µs. This also explains the reviewer's result: 52% more hits, same time |
| 360 | 30 FPS when nobody plays, and vertex buffers bound in batches | The idle part is written anew. As sent, only a change of the input counts, but a stick or finger held still reports nothing: walking straight ahead for 5 s drops to 30 FPS. It also slept inside the present call, where the dynamic resolution takes the longer frames for overload, and it slowed loading screens. Ours uses the pacing of the Framerate Cap, pauses the dynamic resolution and waits for the first input | Waking in the middle of a frame: ours wakes with the next frame, up to 33 ms later. On by default: ours is off until it is measured |

349 is in the same import pack as the new Custom tab. Both stay only if they pass steps 2 and 3 of [SPEED-PLAN.md](SPEED-PLAN.md) on a device.

Vibration in combat (issue 328, asked for on a Pocket Duo) had no pull request. It is done here in `dm/host/dm_rumble.c`.

## Next: speed

352, 349, 360, 357 and 359, in that order, one at a time. 349 is built and holds 40 and 60 FPS on the Thor; a heavy fight and the Duo are still open. 360's batches of vertex buffers gain nothing on the Thor and stay off. 360 is built on `android/pr-360`, 357 on `android/pr-357` and what is left of 359 on `android/pr-359`, which contains all of them. None is on a device yet. The reasons, what to leave out and the pass mark for each are in [SPEED-PLAN.md](SPEED-PLAN.md).

**352, partly taken on branch `android/pr-352`, not merged.** Only the skipped loads. No gain on the Thor Max, waits for a measurement on the Duo.

**368 waits.** It lowers an idle Options menu to 10 fps and lowers the resolution when the device gets hot. The author measured about 65% less CPU time in that menu on a Samsung. The reviewer found that the idle mode never starts when the phone picks its performance mode, that the display request falls from 120 to 60 Hz, and that the memory check never runs. 360 covers the more useful idle case. Its heat handling is worth another look if the Thor Max throttles.

## Optional: documented, not planned

None of these is needed for speed or correctness. Each can be taken on its own later with the `port-pr` skill. "Conflict" is the state on 2026-12-29, after the merges above.

| PR | What it does | For | Against, or to do first | Merge |
|---|---|---|---|---|
| 297 | Gold markers on the minimap for chests, baskets and hidden stashes that are still closed | The best checked of the group: reviewed, and run on two phones | Gives information the original game hides. Whether a marker goes away after opening was checked on one phone only | Clean |
| 372 | Swaps X and Y on Microsoft controllers (ID 0x045e), so that buttons match the prompts | The prompts are wrong for these controllers today | Some handhelds report their built-in buttons as an Xbox controller. Check the ID on both devices with `adb shell dumpsys input`, or it may break what works. The author hasn't compiled the source as sent | Small conflict with our vibration code in `PadInput.java` |
| 273 | The touch stick reaches full speed in half the travel, on a square-root curve | Easier to turn around without lifting the thumb. Reviewed, tests pass | Little use when playing with buttons. Makes slow walking harder | Clean |
| 275 | Shows remaining arrows or throwing weapons on the skill buttons | Useful for an Amazon playing by touch; the game's own warning is hidden behind the buttons | Only drawn on touch buttons. Never run on a phone by the reviewer | Conflict in `dm_actions.c` |
| 276 | Storing a second copy of a unique or set item in the Chronicle keeps the better one | Saves comparing by hand. Off by default (`DM_VAULT_COMPARE=1`) | "Better" is the plain sum of all stats, which can pick the wrong item. It moves items, and the final version was never run on a device | Conflict in `dm_pouch.c` |
| 240 | Counts the mercenary's potion cooldown by time | Stops the mercenary from drinking a potion every second. Tested by the author on a device | One fix first: clear both cooldowns when a new game starts, or a leftover one can block a potion for up to 12 seconds | Conflict in `dm_actions.c` |

In-game graphics settings (issue 242, asked for on an AYN Odin) have no finished pull request. The Graphics section of the Custom tab has camera, brightness, 3D resolution and framerate; shadows and effects are not there.

## Rejected

| PR | Why |
|---|---|
| **351** | **Decided against, don't retry it as a whole.** It moves the game off the fastest CPU core to save power and locks the screen to 60 Hz. It doesn't compile as sent. With that fixed, the reviewer's phone fell from 60.0 to 51.8 fps, frames dropped went from 6 to 147, and CPU use rose from 133% to 164%. Both our devices exist to run fast, and the 60 Hz lock keeps a late frame on screen longer |
| 245 | Up to 64 personal and 99 shared stash pages. Changes the save layout, with five conflicts. One part is worth extracting some day: its fix for an item vanishing from the hand when a stash page turns |
| 234 | Makes chests keyless and removes consumable drops. That changes the game |
| 221, 239, 363, 365 | Foldable screens and safe areas. Neither device needs them |
| 311 | Adreno 6xx draft. We have no such device, and it isn't finished |
| 316 | Reads the player's own `.nsp` files on the phone. Only the first part of a pack builder, 3,300 lines, no use without the rest |
| 50, 61, 80, 82, 83, 104, 111, 164 | From October, 170 or more commits behind and in conflict. Mostly small touch fixes; look at one again if its problem shows up |
| 69, 70, 71 | Host and Metal renderer changes from October, in conflict. Android uses the Vulkan renderer |
| 131, 160, 228 | Android Auto entry, a recipe prototype, Portuguese option text. No use for us |
| iOS, macOS, tvOS, web and HarmonyOS pull requests | This fork is Android only |

## Already known not to help

From upstream's notes and reviews: `spirv-opt -O` on the shaders, turning Vulkan robustness off, and `DONT_CARE` color loads on every pass (−0.06 ± 0.10 ms on the 730). The game's heavy lighting shaders dominate GPU time.
