# Roadmap

Written 2026-12-30, state of 2027-01-01. Update the state column in the same commit as the work.

**Goal:** the classic Diablo II: Resurrected experience on Android handhelds, set up on the device, with a useful second screen where there is one. Custom features built by other contributors are there for players who turn them on; they are off at first.

## Updates, in order

| # | Update | New pack? | Built | On a handheld | Open |
|---|---|---|---|---|---|
| 0 | [Save when the app is left, sound after coming back](plans/save-and-sound.md) | no | yes | saving works on both, also during a film | sound after Bluetooth goes away and comes back |
| 1 | [Orange trees](plans/orange-trees.md): fault or autumn? | no | – | – | the same spot on a PC or a Switch, by the owner |
| 2 | [Second screen companion](plans/companion.md) | in the pack | yes, but for the heading arrow | works on both | its cost: 0.49 ms of GPU time on the Duo in one run, 0.3 allowed; the Thor is not measured |
| 3 | [Launch screens, folder, SD card, saves](plans/launch-screens.md) | no | yes | starts on both; export and import on the Duo | SD card, folder choice with a controller |
| 4 | [Custom graphics drivers](plans/drivers.md) | no | yes, with a page under Customize | Thor: Turnip 26.0.0 R8 is right and needs 7% less GPU time, 27.0.0-R2 shows wrong colours. Odin 3 Max: Gen8 V41 is right. Duo: both tried are wrong, its own driver is right | adding one with a controller only |
| 5 | [Cutscenes, then intro](plans/intro-and-cutscenes.md) | in the pack | yes | both work on the Duo, cutscenes also on the Thor | parts 16 to 18 on the Thor, a real change of act |
| 6 | [Vibration strength](plans/vibration.md) | in the pack | yes | Thor | how it feels on the Duo |
| 7 | [Building game files on the device](plans/on-device-build-phase-3.md) ([plan](plans/on-device-build.md)) | no | yes, identical to the computer's in an emulator | Thor, 2027-01-01: 7 minutes, 73 C, identical too | the Duo, an SD card, heat without the full fan |
| 8 | [GitHub page and first release](plans/github-page.md) | no | version 2.4.0 on `android/release-2.4.0`, 2027-01-01: pages, application ID, licences, signing script | – | [what the first release needs](plans/github-page.md#before-the-first-release) |
| 9 | [Classic by default, extras by choice](plans/classic-by-default.md) | in the pack | yes | no | part 5: a new character; comparison with the original |
| 10 | [Remove Russian](plans/remove-russian.md) from the language switcher, the app and the pack | in the pack | yes | nobody looked | a look at the language list |
| 11 | [Loading screen and second screen, round 2](plans/second-screen-round-2.md) | in the pack | rows 1 to 8 of its 15 improvements, the loading screen, the game's gate | all of it on the Duo ([test](perf/2026-12-31-duo.md)) | parts 11 to 17 and 20 on the Thor; the inventory question (row 13); then rows 9 to 12 |
| 12 | [Updating from inside the app](plans/in-app-update.md): looks for a new release at every launch, installs it, starts again | no | no, planned for the release after the first one | no; a small test app did it in emulators | [screens](drafts/update-v1.html) approved; the test app on all three devices |

Beyond the list: [leaving out the cutscenes](plans/cutscenes-off.md) to save space, [fewer stutters on the Thor](perf/2026-12-30-thor-cores.md), and three faults found on the Duo and fixed.

**State on 2027-01-01: ten of the first twelve are built and together on one branch. Testing and the release are behind.** All parts of the test are in [TEST-SESSION.md](TEST-SESSION.md). No full regression pass (below) is on record for either device.

**Start new work from `android/release-2.4.0`,** which is `android/driver-menu` and the first release. `android/driver-menu` contains `android/combined` up to 4a7372c9 and with it the work of all other branches and this plan, and on top the options tabs (pack `0ef78518`) and the driver results from the Odin and the Duo. Only upstream pull request 352 (`android/pr-352`) is apart, it waits for a measurement on the Duo. The change log is [CHANGES.md](CHANGES.md), speed work has its own [plan](SPEED-PLAN.md), measurements are in [perf/](perf/). What we reuse from D2R-Rakanishu, and why its engine isn't faster than ours: [RAKANISHU.md](RAKANISHU.md).

## Devices, in order

| # | Device | Graphics chip, screens | State | Next |
|---|---|---|---|---|
| 1 | AYN Thor Max | Adreno 740, two | main test device. Has `android/driver-menu` with Turnip 26.0.0 R8 | a heavy fight, a real change of act |
| 2 | Retroid Pocket Duo | Adreno 722, two | has `android/driver-menu` 604aa7ea with the options tabs since 2027-01-01. Right with its own driver, wrong with Turnip Duo v5.1 and TurnipZ 0.5.0 | stays with its own driver; the rest of the [list](TEST-SESSION.md#retroid-pocket-duo-about-25-minutes) |
| 3 | AYN Odin 3 Max | Adreno 830, **one** | has `android/driver-menu` with Turnip Gen8 V41 since 2027-01-01, now with the options tabs: right, and 60 FPS in the owner's play ([figures](perf/2027-01-01-odin3.md)) | own driver and 120 FPS: starts by script get too hot, so the fast cores need a limit first ([list](TEST-SESSION.md#ayn-odin-3-max-about-45-minutes)) |

## Next, proposed

1. One session on the Thor with the owner, about 45 minutes: parts 1, 3, 5, 6, 14 to 21, and a heavy fight. The newest app needs new game files, and part 1 builds them on the Thor.
2. The Duo: sound, vibration, a heavy fight; then measure 352, because the GPU is the limit there.
3. The first release (update 8): building the game files once on a device, then the owner signs and publishes from another computer. [What is left](plans/github-page.md#before-the-first-release).
4. The inventory question of round 2.
5. **After the first release, wanted by the owner:** [updating from inside the app](plans/in-app-update.md) (update 12). Its screens are drawn in HTML and approved. Next is the small test app on all three devices.

## The import pack

**Today's pack has the code `0ef78518`,** for game 1.0.34 and 1.0.35. It came with the options tabs on 2027-01-01 and is on the Duo and the Odin since that day; the Thor has `ef00e725`, for apps up to ceca3c3f. Against both earlier packs only seven files differ: `pack_info.txt`, and `overlay.manifest`, `data/00-00000007.data` and `data/.build.config` in `overlay` and in `overlay_variants/item_notes`. In it: the tab titles and section lines of the options, all rows of the Custom tab, the sharp item pictures, the game's gate, the original intro with the Cinematics menu, and no Russian. The row Graphics Driver is in it but hidden (`F_LATER` in `dm/host/dm_custom.c`).

A pack takes about 5 minutes to build and has to be copied to each device, about 7,000 files. So changes that need one are collected. **Nobody should change what is listed in `dm/ios/tools/overlay_contract.py` without need,** or it has to be built again. Never run two pack builds from one checkout at the same time: both write `dm/ios/Gen`, and one deletes the other's pictures.

## Working in parallel

One clone on the internal disk, one branch, one `DM_ROOT` and one set of files per session. Only one session uses a device, and it says so to the others. Not in parallel: anything that changes the Custom tab, its texts or the item pictures, because it all goes into one pack.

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
- The second screen gets the sharp item pictures, at most 2.5 times as large as the game's own, in the middle of their slots. Larger numbers were tried and taken back (2026-12-31).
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
