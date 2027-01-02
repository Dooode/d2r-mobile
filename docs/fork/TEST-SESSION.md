# Test sessions: everything built and not yet measured

**Two sessions, in this order.** [The new app](#the-new-app-about-50-minutes) is one install from `android/next`, which has everything built until 2026-12-30: launch screens, building the game files, classic rules, second screen, vibration, cutscenes, and the speed work below. It needs a new import pack. The speed parts after it need nothing more.

The assistant runs the commands, the owner walks the character and plays. `bench.sh` starts the temperature guard by itself (fan from 60 °C, the game is paused when it stays at 77 to 80 °C). Before parts 4 to 6, start `scripts/cool.sh` by hand.

## The new app, about 50 minutes

On the Thor first, then the same on the Duo. Stop anywhere. **Thor, 2026-12-31:** parts 2, 4 and 8 passed ([figures](perf/2026-12-31-thor-play.md)). Part 7 too: the table costs nothing ([figures](perf/2026-12-31-thor-driver-table.md)). Part 10 too ([figures](perf/2026-12-31-thor-turnip.md)). Open there: 1, 3, 5, 6, and a real change of act.

Before: battery over 50%. Use D2R Dev. **Export the saves there first:** Customize, Export.

| # | What | How | Time | Passes when |
|---|---|---|---|---|
| 1 | **The app builds its game files** ([plan](plans/on-device-build-phase-3.md)) | `ExeFS` and `RomFS` in `Download/Diablo 2 Mobile`, open the app, Build Game Files. `scripts/cool.sh` runs beside it. Screen off for a minute, then on | 7 min on the Thor with four threads ([phase 2](plans/on-device-build-phase-2.md)); two threads take longer | it ends with "ready" and the game starts. Note the time, the hottest sensor, whether it paused by itself, and whether an app may read the sensors at all. Then compare the pack with the one from the computer |
| 2 | **Second screen** ([plan](plans/companion.md)) | enter a game, walk, open the inventory, drink from the lower screen in a fight, shoot until nothing is left, tap the map twice, Home and back | 8 min | the map follows, the numbers are the game's, the controller still works after a touch, no flash longer than a moment |
| 3 | **Second Screen off and on** in Options → Custom, with `bench.sh` in camp for each | `record screen-on 60`, `record screen-off 60` | 4 min | the frame rate holds with it on; the difference in GPU time and heat goes into `perf/` |
| 4 | **Vibration Strength** ([plan](plans/vibration.md)) | the same fight with Strong, Medium, Light, Off; a valuable drop with Loot Vibration on | 4 min | each value plays a sample while choosing; four different strengths, Light can still be felt, Off is off |
| 5 | **Classic rules** | a new character with everything as it is: no button, gate or helper that the original lacks. Then Custom, preset ENHANCED: they are there | 5 min | nothing extra is in the way, and existing characters load |
| 6 | **Saves** | get an item, Home at once, end the app, start again. Bluetooth sound off and on during play | 4 min | the item is there once, the sound comes back |
| 7 | **The table for graphics drivers** ([plan](plans/drivers.md)) | two apps, with and without it, `bench.sh auto` for 60 s each, in the order with, without, without, with. Needs nobody at the device | 7 min | submit CPU time within its error. Only then custom drivers go on |
| 8 | **Cutscenes** ([plan](plans/intro-and-cutscenes.md), with the two lines that start one) | the Act 2 film from the camp: listen, watch the lips and subtitles, tap, Home and back, then hold the screen; again with A held, and with other buttons | 4 min | sound and picture stay together to the end, no stutter, both ways skip, the character hasn't moved, the lower screen shows the title |
| 9 | **Leaving out the cutscenes** ([plan](plans/cutscenes-off.md)). Last, because the films are gone afterwards | note the free space in Android's settings; Customize, Cutscenes, Leave Out; look again; start the Act 2 film with the two lines | 2 min | about 1.2 GB more free space, the game starts, and it goes on at once where the film was |
| 10 | **A Turnip driver** ([plan](plans/drivers.md), "Try a driver over adb"). Needs a build with the loader and a ZIP for the Adreno 740 or 722. **Passed on the Thor on 2026-12-31** with Turnip 26.0.0 R8, which is still chosen in D2R Dev; open on the Duo. `bench.sh auto` first, then a look at the same spots as before | the menu, camp, a fight, a dungeon; then back to the device's own driver and the same again | 10 min per driver | no black blocks, white squares or missing grass. Frame rate, GPU and submit time against the device's own go into `perf/` |

**In a second app, `android/round-2`** (same pack, installs over the first one):

| # | What | How | Time | Passes when |
|---|---|---|---|---|
| 10 | **Loading screen** ([plan](plans/second-screen-round-2.md)) | start the game three times, once with the lower screen's Home pressed meanwhile; then `boot.log`, the lines "start:" | 3 min | the gate opens, light fades into the menu, no black in between, nothing is left over the game. The times go into `perf/` |
| 11 | **Map motion** | in a fight tap the map 20 times, drag it slowly, turn round in the middle, drink while it moves. `bench.sh record map-tap 60` | 5 min | smooth, never black, no potion drunk by a drag, late frames as without tapping |
| 12 | **Low life, death, level** | let monsters hit; drink; die once in the D2R Dev game; gain experience | 4 min | the right potion glows and stops after drinking, the slots go dark and come back, the line grows |
| 13 | **Dark look and tick** | main menu, enter and leave a game, the Act 2 film; Vibration Strength Off, then Light | 3 min | nothing jumps, black during the film, one tick for each touch, none with Off. |

**In a third app, `android/combined`** (`android/sharp-pictures` and `android/item-size` together). It needs new game files, so do part 1 with it, or copy a pack from the computer whose code begins with `ef00e725`:

| # | What | How | Time | Passes when |
|---|---|---|---|---|
| 14 | **Sharp item pictures** | part 1 with this app; then look at belt, arrows and town portal in camp | 8 min | the build takes at most a minute longer than before and gets no hotter; the bottles have clean edges at arm's length |
| 15 | **Item size and numbers** | same app: belt, a bow, then a character without a ranged weapon; shoot and drink | 3 min | numbers are easy to read at arm's length, also a three-digit one on a quiver; potions are easy to tell apart; the pictures stand in the middle |
| 16 | **The original start** ([plan](plans/intro-and-cutscenes.md)), in airplane mode | first start after installing: watch the first logo, tap the second away, tap the title, the three pages, hold to skip the film. Exit Diablo II, start again: tap, tap, tap. Then the same with the controller only (the first press only switches from touch). At last Custom, Original Intro off, start again | 8 min | never a connection box; sound and picture of the logos together; the three pages only once; Exit closes the game without an error; off = straight to the menu |
| 17 | **The game's gate** | watch it while starting, on both screens | 1 min | the pictures blend without a jump and are sharp enough; the logo follows without black in between |
| 18 | **Cinematics** in the main menu | open, close with X and with B, play the opening film, hold to skip; Options, tap every tab | 2 min | as on a PC |

**In a fourth app, `android/driver-menu`**: the third one with the driver loader, so do parts 14 to 18 with it as well. Same new game files (`ef00e725`):

| # | What | How | Time | Passes when |
|---|---|---|---|---|
| 19 | **The driver menu** ([plan](plans/drivers.md)). Installed on the Thor since 2027-01-01, with its game files | Choosing between two Turnip drivers worked for the owner on the Thor (26.0.0 R8 is right, 27.0.0-R2 shows wrong colours). Left: Customize, Change: go back to the device's own, play a minute, choose Turnip again, play; add a Turnip ZIP from Download with the controller only; remove one | 5 min | each choice is used at the next start (`boot.log`, "NVN driver"), Android's file window can be used on this device, all of it is readable on the lower screen |
| 20 | **Enlarged map without a border** on the second screen. **Passed on the Thor, 2027-01-01**; left: the Duo | in a game tap the map, look at all four corners, tap again; then leave the game with the map enlarged | 1 min | no border and nothing cut off at the corners; with the row under it, the map has its border again |

**In the app `android/combined`** since 2027-01-01. It contains all four above, so every part can be done with it. It needs new game files (`b95ea86f`): part 1 builds them on the device, or copy them from the computer:

| # | What | How | Time | Passes when |
|---|---|---|---|---|
| 21 | **Experience Bar** | look at the lower screen in a game; Options, Custom, User Interface, Experience Bar on, Apply; look again, also with the map enlarged; off again | 1 min | no bar at first, also with the settings of an earlier app; it comes and goes at once; "Level" stays where it is |

**In the app of `android/driver-menu` with the options tabs**, since 2027-01-01. It contains all of the above and needs new game files again (`0ef78518`):

| # | What | How | Time | Passes when |
|---|---|---|---|---|
| 22 | **Options tabs**. **Passed with the controller on the Duo and, for the titles, on the Odin, 2027-01-01**; left: by touch, the Thor | with a controller: Options, go through all four tabs; then the same by touch | 1 min | every title is whole and on one line; with the controller the line is under each section title, not through the text below; a tap opens the tab it is on |

For the apps of parts 1 to 13, part 1 can be left out with a pack from the computer; its code has to begin with `e635d4bf`.

## AYN Thor Max, about 30 minutes

Before: battery over 50%, not charging, screen at 120 Hz, Framerate Cap 60. Camp, near the fire, standing still.

| # | What | Commands | Time | Passes when |
|---|---|---|---|---|
| 1 | ~~All fast cores after a blocked core~~ | passed: 3 late frames in 75 s | | |
| 2 | ~~Other choices of cores~~ | done: cores 3 to 7 had no late frames | | |
| 3 | ~~Faster pipeline lookup (357), vertex buffers in batches (360)~~ | 357 passed, batches gain nothing | | |
| 4 | **30 FPS when nobody plays** (360) | line `DM_IDLE_SAVER=1` in `files/dm/env`, restart; 10 s without a touch, then walk | 1 min | no hitch in the first step. On 2026-12-31 the owner played with it: fine. It holds 30 FPS in camp; take the line out afterwards |
| 5 | **Left stick in the menus** | none: Custom tab, kill board, rift page | 3 min | up and down select, left and right change, the character stands still meanwhile |
| 6 | **A heavy fight** with Dynamic Resolution (349) | none; again with `DM_3D_SCALE_FAST=0` for the old controller | 6 min | fewer than 1% late frames, a picture the owner accepts |

**Heat.** Loading a level pushes one core over 80 °C for about a second ([figures](perf/2026-12-30-thor-cores.md)). The owner accepts such peaks since 2026-12-30.

## Retroid Pocket Duo, about 25 minutes

The combined build was tested there on 2026-12-31, without the owner; what is left is a part for ears and hands (sound, vibration), a real change of act, a heavy fight, and most of the speed plan below. The import pack `ef00e725` is on it. **Since 2027-01-01 it has `android/driver-menu` (51a5df0e), and the owner tests it alone:** parts 14 to 20 above, then point 7. `cool.sh` switches its fan, although it prints an error.

1. ~~Refresh rates of the screen.~~ 60 and 120 Hz, on both screens. So 40 FPS works, 45 doesn't.
2. Baseline without a target: `scripts/bench.sh start`, `record base 90`, in camp. The GPU's share and the submit time decide what matters there.
3. `start noload` and `record noload 90` (352). Needs a build of `android/pr-352`, which is not in this app. Only if the baseline shows the GPU as the limit.
4. `start aside`, `start pipeways`, as above.
5. One line in `boot.log`: `NVN arena chunk cached=0 … flags=`. Without 0x8 in the flags, try `DM_GFX_READBACK_CACHED=1`.
6. Play: no black boxes, a fight at Framerate Cap 40 or 30.
7. **Done 2027-01-01:** the own driver is right, `Turnip-Duo-v5.1.zip` draws a tent in the camp black ([table](plans/drivers.md)). `TurnipZ-0.5.0.zip` scrambles the whole screen. The Duo stays with its own driver. Originally: first the device's own driver, then `Turnip-Duo-v5.1.zip` from its Download folder (made for this device). Look at the top of the camp for black boxes: our workaround for them only works with Qualcomm's driver. Not 26.0.0 R8, which doesn't know the Adreno 722, and not `Turnip-8Gen3-Peanuts-…-2648b2059f.zip` first: it is the same Mesa state as 27.0.0-R2, which shows wrong colours on the Thor.

## AYN Odin 3 Max, about 45 minutes

**State 2027-01-01** ([results](perf/2027-01-01-odin3.md)): points 1 and 2 passed, 6 for the launch screens. Point 5 passed for the picture, by the owner's eye, and for 60 FPS. **Open:** 3, 4, the comparison in 5, 7. Before any start by script, limit the fast cores (Pulse): three starts were stopped at 92 to 103 °C. For 120 FPS, set Android's screen to 120 Hz first.

One 1920x1080 screen at 60 or 120 Hz, Adreno 830, 16 GB, Android 15. Install `android/driver-menu` as D2R Dev, with game files whose code begins with `ef00e725`, copied from the computer or built on the device (then note the time).

| # | What | How | Time | Passes when |
|---|---|---|---|---|
| 1 | **What it is** | first start, read `boot.log`: device name and ID, driver version, Android, refresh rates | 3 min | the engine knows it as an 8xx and its dispatch check is on |
| 2 | **Fan and temperature guard**, before anything heavy | `scripts/cool.sh`; it writes to the Thor's fan, which may have another path here | 3 min | the fan starts at 60 °C. Otherwise the owner switches it on by hand |
| 3 | **Picture with its own driver** | main menu with a character, camp, a fight, a dungeon | 8 min | no black squares. Upstream saw small ones flash in the camp on an Adreno 830 (OnePlus 13) |
| 4 | **Speed with its own driver** | `bench.sh` in camp, Framerate Cap 60, then 120 | 6 min | figures for both; fewer than 1% late frames at 60 |
| 5 | **Turnip** | a build for the Adreno 8xx ("Gen8"), chosen with the owner; same places and figures as points 3 and 4, in the order own, Turnip, Turnip, own | 12 min | right and faster. On an Adreno 840 it was much slower than the device's own driver ([plan](plans/drivers.md)) |
| 6 | **One screen** | launch screens by touch and by controller, the game with touch buttons and with the sticks | 5 min | everything fits, no row Second Screen in the Custom tab, no picture of a second screen anywhere |
| 7 | **Ears and hands** | cutscene, vibration, Home and back, screen off and on, save and load | 5 min | as on the Thor |

## Afterwards

`scripts/bench.sh clean`, `scripts/cool.sh stop`, and check that nothing of ours still runs: `adb shell ps -A -o USER,PID,TIME,ARGS | grep '^shell'`. Results go to `docs/fork/perf/`. What passes becomes the default or a setting; what doesn't is taken out again.
