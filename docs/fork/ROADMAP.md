# Roadmap

Written 2026-12-30. Update the state column in the same commit as the work.

**Goal:** the classic Diablo II: Resurrected experience on Android handhelds, set up on the device, with a useful second screen where there is one. Custom features built by other contributors are there for players who turn them on; they are off at first.

## Updates, in order

| # | Update | Possible? | New pack? | State |
|---|---|---|---|---|
| 0 | [Save when the app is left, sound after coming back](plans/save-and-sound.md) | Yes. Faults in today's app | no | built 2026-12-30 on branch `android/save-and-sound`, all tests pass. Saving on leave works on the Thor, the sound part is open |
| 1 | [Orange trees](plans/orange-trees.md): fault or autumn? | Unknown until compared with a PC | no | needs a device |
| 2 | [Second screen companion](plans/companion.md) | Yes. The map is the hard part | built | [draft](drafts/companion-v2.html) approved 2026-12-30. Live map, belt, ammunition, portal, the switch in the Custom tab and the game's own pictures are built on branch `android/companion`, on by default, [device test open](plans/companion.md#state-2026-12-30) |
| 3 | [Launch screens, folder, SD card, saves](plans/launch-screens.md) | Yes | no, but the game's art on them comes with one | [draft](drafts/launcher-v2.html) approved 2026-12-30. First version built on branch `android/launch-screens`: folder search, launch screens in a drawn look, saves as ZIP. New title and look on 2026-12-30. Starts the game on the Thor, [rest of the device test](plans/launch-screens.md#state-2026-12-30) open |
| 4 | [Custom graphics drivers](plans/drivers.md) | Yes, most of it from Rakanishu. Correct picture unproven | no, its row is in the built pack | planned |
| 5 | [Cutscenes, then intro](plans/intro-and-cutscenes.md) | Yes, without the server check | for menu texts and the intro | built. Cutscenes play on the Thor. The intro is on branch `android/combined` and works on the Duo. Home during a film saves since `android/duo-fixes`, [fault 1](perf/2026-12-31-duo.md#faults-in-the-app), not merged yet |
| 6 | [Vibration strength](plans/vibration.md) | Yes, weaker than today | no, its row is in the built pack | built 2026-12-30 on branch `android/companion` (2a1d1c0), checked on a Mac and in the emulator, [feel on both devices open](plans/vibration.md#state-2026-12-30) |
| 7 | [Building game files on the device](plans/on-device-build.md) | Yes, ported from Rakanishu. Identical result unproven | no | screens approved 2026-12-30; phase 0 is meant for a session of its own, branch `android/on-device-build` |
| 8 | [GitHub page](github-page/README.md) and first release | – | – | text drafted, classic game first since 2026-12-30 |
| 9 | [Classic by default, extras by choice](plans/classic-by-default.md) | Yes. The storage extras can't be switched off | for three switches and the order of the preset | built 2026-12-30 on branch `android/classic`, checked in the running game on a Mac, [device test open](plans/classic-by-default.md#state-2026-12-30) |
| 10 | [Remove Russian](plans/remove-russian.md) from the language switcher, the app and the pack | Yes | yes | built 2026-12-30 on branch `android/classic` (ffc5f47), checked in the running game on a Mac, device test open |
| 11 | [Loading screen and second screen, round 2](plans/second-screen-round-2.md): map motion, sharp pictures, dark look, ranked list of improvements | Yes | for the sharp pictures and the game's gate | drafts of the [loading screen](drafts/loading-v1.html) and the [second screen](drafts/companion-v4.html) 2026-12-31. Lights out is the look outside a game, chosen by the owner. All that needs no new pack is built 2026-12-31 on branch `android/round-2`: loading screen, map motion, dark look, low life, level, tick. Sharp pictures, the game's gate and the original intro are built too, in one new pack (`ef00e725`), and [items at most 2.5 times as large as the game's own](plans/second-screen-round-2.md#item-size-and-numbers) (branch `android/item-size`). They are together on `android/combined` (24c94c3). [Tested on the Duo](perf/2026-12-31-duo.md) 2026-12-31: works; the three faults found there are fixed in `android/duo-fixes`, and `android/row-centered` (18c9ce48) on top of it has the items in the middle again with smaller numbers. Neither is merged. Not on the Thor yet. No skills there, [decided by the owner](plans/second-screen-round-2.md#no-skills-on-the-second-screen). Next: the inventory question |

**Start new work from `android/pr-349`.** It has the finished Custom tab and the framerate cap from upstream pull request 349, and is being tested on the Thor (2026-12-30). The change log is [CHANGES.md](CHANGES.md), speed work has its own [plan](SPEED-PLAN.md), measurements are in [perf/](perf/). What we reuse from D2R-Rakanishu, and why its engine isn't faster than ours: [RAKANISHU.md](RAKANISHU.md).

## One more pack, not four

A pack takes about 5 minutes to build and has to be copied to each device, about 7,000 files. So one pack brings everything at once, even if a feature comes later. **It is built,** on branch `android/companion` (556369f), for game 1.0.34 and 1.0.35, code `e635d4bf`. Both packs are on the Mac's internal disk, in `companion-root/pack` and `companion-root-1035/pack` of the work folder. They are not on a device yet, and the app before 556369f refuses them.

In it:

- the row Second Screen
- the row Vibration Strength, in use since 2a1d1c0
- the row Graphics Driver. The app hides it until it has the feature: the flag `F_LATER` in `dm/host/dm_custom.c`. Take the flag away when the feature works, and no new pack is needed
- the game's own pictures of potions, scrolls, tome, quivers and throwing weapons
- from `android/classic`: three rows for [classic by default](plans/classic-by-default.md) and [no Russian](plans/remove-russian.md)

Not in it:

- **Intro and Title Screen,** with the texts that `MOVIE_FFMPEG=1` restores. [This update](plans/intro-and-cutscenes.md) changes the game program, so it needs its own product code and its own pack in any case.
- **`android/launcher/`.** The launch screens have their own look now and use no game art.

**The next pack is built,** code `ef00e725` (e5d0f07): the sharp item pictures and the loading gate ([round 2](plans/second-screen-round-2.md)) together with the intro. One pack, not two. It runs on the Duo since 2026-12-31, not on the Thor yet.

**Before this pack is copied to the devices,** nobody should change what is listed in `dm/ios/tools/overlay_contract.py`, or it has to be built again. Never run two pack builds from one checkout at the same time: both write `dm/ios/Gen`, and one deletes the other's pictures.

## Working in parallel

One clone on the internal disk, one branch, one `DM_ROOT` and one set of files per session. Only one session uses the devices.

| Session | Branch | Files |
|---|---|---|
| Custom tab, frame rate, everything on the devices | `android/pr-349` | engine, Custom tab, `scripts/bench.sh` |
| Launch screens | `android/launch-screens`, after `android/save-and-sound` | `SaveTransfer.java`, `DmActivity.java`, `jni_android.c`, new launcher classes |
| Building on the device, phase 0 | `android/on-device-build` | `dm/tools/d2rm_android.py`, new scripts beside it |

`android/classic` (updates 9 and 10) contains all of these except the on-device build, merged for testing, and `android/companion` contains `android/classic`. Whoever changes the Custom tab or its texts next starts from `android/companion`. The on-device build must take over one new step of `d2rm_android.py` from there: `gen_item_pics.py`.

Good for a further session: steps 1 and 2 of [drivers.md](plans/drivers.md), once `android/pr-349` no longer changes the engine. Not in parallel: anything that changes the Custom tab or its texts, because it all goes into one pack.

## How each update is done

1. **Branch** `android/<topic>` from the last accepted state. One update per branch. While another session works in the main checkout, use a second one: `git worktree add`.
2. **Riskiest question first,** as the first step of each plan. If the answer is no, stop and write it down.
3. **A test that fails without the change** wherever the logic can run on a computer.
4. **`scripts/check.sh --apk`,** then the `verify` skill on both devices, then `perf-bench` for anything that draws or runs every frame.
5. **Regression pass** (below) on both devices.
6. **Write it down** in the same commit: [CHANGES.md](CHANGES.md), its table of test builds, the state above, and what turned out differently in the plan. Failed ideas too.
7. **Save the test build:** `scripts/test_build.py save` ([how](README.md#the-app-and-game-files-for-testing)).
8. **Hand off** with `scripts/handoff.sh`. Pushing happens on the other computer.

Every new feature gets a switch, and switched off it must cost nothing. That is also the way back if something goes wrong. **If it changes the original's rules or plays for the player, it is off for new players and names its author** ([why](plans/classic-by-default.md#a-rule-for-everything-new)).

## Regression pass

About 20 minutes per device. Keep `boot.log` and the screenshots.

- [ ] Installs over the last build. Existing characters are there, the pack isn't imported again
- [ ] Cold start to character selection in airplane mode, no connection message
- [ ] Load a character. Camp looks like the last screenshot: no black boxes, fire and grass present
- [ ] Five minutes of fighting: skills, potions, vibration, sound
- [ ] Inventory, stash, Trove, vendor: move, buy and sell one item
- [ ] Town portal there and back, waypoint to another act
- [ ] Touch only, then controller only
- [ ] Home and back, screen off and on
- [ ] Save and exit, load again: the item is where it was
- [ ] Save export, import into the other app
- [ ] `boot.log` of this start: no `VK_ERROR`, `DEVICE_LOST`, `【红】`, `FATAL`; the warm-up hit count is unchanged

## Risks that touch everything

| Risk | What we do |
|---|---|
| Saves damaged | Imports only add. Test in D2R Dev, never in the app with real saves. Export before every test |
| Two sessions work at once | One checkout and one device each. Ask before using a device someone else is testing on |
| Files on the project drive change after saving, seen once | Commit soon, and compare with what was written |
| Upstream stops | All its branches and pull requests are in this repository |
| License | We are MIT. Peanuts Native and its companions are GPL-3.0: ideas only. D2R-Rakanishu is MIT: code may be taken, with credit. FriBiDi in the on-device builder is LGPL: its own library, with source offered. FFmpeg is LGPL: decide before a public APK |
| Game content in public | No game art in the repository or the APK. `check.sh` and `shell_apk.sh` look for it |

## Decided by the owner

- The second drafts of the launch screens and the companion are right (2026-12-30). Build what they show.
- The launch screens show at every start, without a checkbox to skip them (2026-12-30).
- The app looks for the "Diablo 2 Mobile" folder by itself and asks only if it finds none or several.
- A save import never replaces an existing character.
- The ammunition slot stays at zero. Without a ranged weapon its space is used for something better.
- On two screens all controls are on the bottom one. Landscape only. Everything works by controller.
- Building on the device is an addition. Building on a computer stays.
- This fork stands for the classic game. Custom features of other contributors stay, and the player turns them on (2026-12-30).
- No Russian in the language switchers and in the compiled game files (2026-12-30).
- Outside a game the second screen shows the map frame and the empty slots in the dark, "Lights out" (2026-12-31).
- The second screen gets the sharp item pictures with larger numbers (2026-12-31).
- No skills on the second screen (2026-12-31).

## Decided by default, say so if you want it differently

- With the second screen on, the map leaves the main screen. The map key shows it there too.
- The town portal button follows the "Free Town Portal" switch: on, it is free; off, it uses a scroll.
- Reading `.nsp` files with keys stays out of the app.
- A bow on the second weapon set keeps the ammunition slot, so the potions don't move at a weapon switch.
- Building goes on if the player leaves the screen, although the screen asks to stay.
- Home screen widgets open the launch screen too.
- Players who already have the app keep their settings. Only a new player starts with the classic game.
- Greater Rift, Boss Rush, Elysium and the Kill Board share one switch, Endgame Modes, off at first.
- The larger stash, Trove, Pouch and Chronicle stash stay in every mode: items in them would become unreachable.
- Characters with Cyrillic names keep working. The app never deletes the Russian voice files from the player's folder.
