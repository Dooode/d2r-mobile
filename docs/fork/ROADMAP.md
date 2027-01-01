# Roadmap

Written 2026-12-30. Update the state column in the same commit as the work.

**Goal:** the best way to play Diablo II: Resurrected on two-screen Android handhelds: set up on the device, a useful second screen, and as close to the original as the player wants.

## Updates, in order

| # | Update | Possible? | New pack? | State |
|---|---|---|---|---|
| 0 | [Save when the app is left, sound after coming back](plans/save-and-sound.md) | Yes. Faults in today's app | no | built 2026-12-30 on branch `android/save-and-sound`, all tests pass, not on a device yet |
| 1 | [Orange trees](plans/orange-trees.md): fault or autumn? | Unknown until compared with a PC | no | needs a device |
| 2 | [Second screen companion](plans/companion.md) | Yes. The map is the hard part | for icons and the switch | [draft](drafts/companion-v2.html) approved 2026-12-30, not started |
| 3 | [Launch screens, folder, SD card, saves](plans/launch-screens.md) | Yes | no, but the game's art on them comes with one | [draft](drafts/launcher-v2.html) approved 2026-12-30. Started: safe save import is done on branch `android/launch-screens`, not on a device yet |
| 4 | [Custom graphics drivers](plans/drivers.md) | Yes, most of it from Rakanishu. Turnip 26.0.0 R8 is right and faster on the Thor, Gen8 V41 is right on the Odin, both tried on the Duo are wrong there | for the row in the Custom tab, which can wait | loader and menu are built, 2026-12-31, branch `android/driver-menu`. On the Thor since 2027-01-01, where the owner changes drivers with it, and on the Duo |
| 5 | [Cutscenes, then intro](plans/intro-and-cutscenes.md) | Yes, without the server check | for menu texts and the intro | built. Cutscenes play on the Thor. The intro is on branch `android/combined`, not on a device yet |
| 6 | [Vibration strength](plans/vibration.md) | Yes, weaker than today | for the row | planned |
| 7 | [Building game files on the device](plans/on-device-build.md) | Yes, ported from Rakanishu. Identical result unproven | no | screens approved 2026-12-30; phase 0 is meant for a session of its own, branch `android/on-device-build` |
| 8 | [GitHub page](github-page/README.md) and first release | – | – | text drafted |

**Start new work from `android/pr-349`.** It has the finished Custom tab and the framerate cap from upstream pull request 349, and is being tested on the Thor (2026-12-30). The change log is [CHANGES.md](CHANGES.md), speed work has its own [plan](SPEED-PLAN.md), measurements are in [perf/](perf/). What we reuse from D2R-Rakanishu, and why its engine isn't faster than ours: [RAKANISHU.md](RAKANISHU.md).

## Devices, in order

| # | Device | Graphics chip, screens | State | Next |
|---|---|---|---|---|
| 1 | AYN Thor Max | Adreno 740, two | main test device. Has `android/driver-menu` with Turnip 26.0.0 R8 | a heavy fight, a real change of act |
| 2 | Retroid Pocket Duo | Adreno 722, two | has `android/driver-menu` since 2027-01-01. Right with its own driver, wrong with Turnip Duo v5.1 and TurnipZ 0.5.0 | stays with its own driver; the rest of the [list](TEST-SESSION.md#retroid-pocket-duo-about-25-minutes) |
| 3 | AYN Odin 3 Max | Adreno 830, **one** | has `android/driver-menu` with Turnip Gen8 V41 since 2027-01-01: right, and 60 FPS in the owner's play ([figures](perf/2027-01-01-odin3.md)) | own driver and 120 FPS: starts by script get too hot, so the fast cores need a limit first ([list](TEST-SESSION.md#ayn-odin-3-max-about-45-minutes)) |

## One more pack, not four

A pack takes about 5 minutes to build and has to be copied to each device, about 7,000 files. The packs for the Custom tab are built, in `next/` of the project folder, and contain none of the following. Updates 2, 4, 5 and 6 would each force another one. So put everything into **one further pack**, even if the feature comes later:

- four rows: Second Screen, Vibration Strength, Graphics Driver, Intro and Title Screen
- potion, scroll, tome, quiver and throwing weapon pictures
- `android/launcher/`: logo videos, frames, buttons and fonts for the launch screens
- the texts that `MOVIE_FFMPEG=1` restores

The app must hide a row until its feature works. That has to be in place before the pack is built. Never run two pack builds from one checkout at the same time: both write `dm/ios/Gen`, and one deletes the other's pictures.

## Working in parallel

One clone on the internal disk, one branch, one `DM_ROOT` and one set of files per session. Only one session uses the devices.

| Session | Branch | Files |
|---|---|---|
| Custom tab, frame rate, everything on the devices | `android/pr-349` | engine, Custom tab, `scripts/bench.sh` |
| Launch screens | `android/launch-screens`, after `android/save-and-sound` | `SaveTransfer.java`, `DmActivity.java`, `jni_android.c`, new launcher classes |
| Building on the device, phase 0 | `android/on-device-build` | `dm/tools/d2rm_android.py`, new scripts beside it |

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

Every new feature gets a switch, and switched off it must cost nothing. That is also the way back if something goes wrong.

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

## Decided by default, say so if you want it differently

- The first companion needs the small map open on the main screen too. The final one doesn't.
- The town portal button follows the "Free Town Portal" switch: on, it is free; off, it uses a scroll.
- Reading `.nsp` files with keys stays out of the app.
- A bow on the second weapon set keeps the ammunition slot, so the potions don't move at a weapon switch.
- Building goes on if the player leaves the screen, although the screen asks to stay.
- Home screen widgets open the launch screen too.
