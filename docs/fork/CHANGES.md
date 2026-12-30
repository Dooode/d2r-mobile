# Change log against the original

Everything this fork changed compared with [jhaizhou-ops/d2r-mobile](https://github.com/jhaizhou-ops/d2r-mobile), newest first. Base: upstream `main` at `13fe1ed`, after its release v2.3.9.

**Add an entry in the same commit as the change:** what a player notices, who made it, and whether it ran on a device. For the raw list: `git log --first-parent 13fe1ed..HEAD`.

## Not released yet

| Date | Change | From | Checked |
|---|---|---|---|
| 2026-12-30 | The classic game first. A new player starts with the original rules and brightness; every extra is off and waits under Options → Custom. New there: Endgame Modes (Greater Rift, Boss Rush, Elysium, Kill Board), Quick Restart Button and Runeword Helper, which had no switch before. "Deposit" in the controller's pause menu now follows its switch. The preset row starts with ORIGINAL, and "Default" sets it. **Players who already have the app keep their extras**; a fresh install that imports saves starts classic. The larger stash stays in every mode. **Needs a new import pack**, the same one as the row below | fork, wanted by the owner ([plan](plans/classic-by-default.md)); every extra and who built it: [FEATURES.md](FEATURES.md) | tests; in a running game on a Mac: first start, both pause menus, Chronicle, mode page, Custom page, runeword list, switching during a game. Rift and Boss Rush gates only by reading the code, no such character here. Not on a device yet |
| 2026-12-30 | No Russian any more: not in Text Language, not in the texts of the app, not in the import pack. Five languages stay. A device set to Russian starts in English, and so does a game that was in Russian. Names typed in Cyrillic still work. **Needs a new import pack** | fork, wanted by the owner ([plan](plans/remove-russian.md)) | tests, among them a new one that looks for Russian in the app and in a pack; not on a device yet |
| 2026-12-30 | On the Thor, a command of AYN's own settings app blocks the core the game runs on every 1.5 seconds. The game can now move to other cores for that moment, against small stutters at 60 FPS. **Off, for a test only:** `DM_PIN_ASIDE=1` | fork ([figures](perf/2026-12-30-late-frames-thor.md)) | tests and a simulation; not on a device yet |
| 2026-12-30 | 30 FPS after 5 seconds without input, full speed again with the next input, against heat and for the battery. **Off, for a test only:** `DM_IDLE_SAVER=1`. Holding the stick or a finger still counts as playing | idea from upstream PR 360, moon; written anew | tests; not on a device yet |
| 2026-12-30 | The left stick works in the Custom tab, like the D-pad: up and down select, left and right change a value, holding repeats. Also on the kill board and the rift page, which had the same fault. Same import pack | fork, found by the owner on the Thor | tests; on a Mac the Custom tab gives the same pictures as with the D-pad. Not on a device yet, kill board and rift page not tried |
| 2026-12-30 | New look of the launch screens, after the headings of Blizzard's Diablo II site: "DIABLO 2" in white and "MOBILE" in grey, on dark stone with drifting ash instead of fire. The letters are our own drawing (`dm/android/tools/gen_title.py`), no letter comes from the game's font. All text is in Alegreya Sans and a little larger. Same import pack | fork, asked for by the owner | tests; in an Android emulator in English, Russian and Chinese |
| 2026-12-30 | Launch screens, first version ([plan](plans/launch-screens.md)). The app opens with Play, the state of the game files, and Customize with export and import of saves. A check page says what is missing or doesn't match. By touch and by controller; on a handheld with two screens the logo is on the upper one and all controls are on the lower one. They run in a process of their own that ends when the game has started. The app's own Android texts now come in Spanish, Russian and Korean too. An icon placed on the home screen may have to be placed again. Same import pack | fork; controller navigation from [D2R-Rakanishu](https://github.com/N1v0k/D2R-Rakanishu) (MIT), N1v0k | tests; every page in an Android emulator, with one and two screens, in five languages, with empty stand-in files. The game itself can't run there, and no real device was used yet |
| 2026-12-30 | The app finds the game files by itself: in `Download/Diablo 2 Mobile` or `Diablo 2 Mobile` on the internal storage or an SD card, in the earlier places, or in a folder the player chooses. With several of them it asks once. Before the start it checks all 18 archives, the hidden `.build.config`, and that the built files belong to the same game version and to this app version. Until now a half-copied archive or files of two game versions crashed the game without a message. Links to archives of an earlier folder no longer stay. Same import pack | fork | tests; on an emulator with stand-in files, a virtual SD card included; not on a device yet |
| 2026-12-30 | For the coming launch screens: saves can be exported as one ZIP and imported from ZIPs. Every file in a ZIP is checked before anything is used, and of several backups of one phone only the newest brings its shared stash. | fork | tests, with a break after every single step; not on a device yet |
| 2026-12-30 | Save import is safer. The same backup imported twice no longer adds its gold and stash items again. An import that Android ends halfway is finished at the next start. A damaged file stops the import before anything changes, and the message names it. "zanna" no longer comes in beside "Zanna". The hidden `._` files a Mac puts on SD cards are ignored; before, they became broken characters. Same import pack | fork; journal and ledger after [D2R-Rakanishu](https://github.com/N1v0k/D2R-Rakanishu) (MIT), N1v0k | tests, with a break after every single step; not on a device yet |
| 2026-12-30 | Custom tab with a controller: the page no longer scrolls up and down by itself after opening, and holding up or down keeps the selected row in view. With a controller and by touch, the ticks are there at once instead of one frame late. Same import pack | fork, found by the owner on the Thor | tests, frame by frame on a Mac; works on the Thor, reported by the owner |
| 2026-12-30 | Dynamic Resolution no longer lowers the picture when the GPU isn't the brake. The first version did | fork | on the Thor: 85% throughout, at 40 and at 60 FPS ([figures](perf/2026-12-30-pr349-thor.md)) |
| 2026-12-30 | Framerate Cap with 30, 40, 60 and 120 FPS replaces Power Saver. 60 stays the default, a saved Power Saver becomes 30, 120 needs a 120 Hz screen. On 90 and 144 Hz screens 60 now means 60 | upstream PR 349, LoVisH, reworked | tests, on a Mac; 40 and 60 hold on the Thor ([figures](perf/2026-12-30-pr349-thor.md)) |
| 2026-12-30 | Dynamic Resolution follows the time the GPU needs instead of late frames alone, and reacts in about 350 ms | upstream PR 349, LoVisH, reworked | on the Thor it had nothing to do in the runs so far; needs a heavy scene |
| 2026-12-30 | The game is saved when you leave the app: Home, recent apps, screen off. Before, only the game's own save every 5 minutes counted, so up to 5 minutes could be lost when Android closed the app in the background. Also with the pause menu open. In the main menu there is nothing to save, and leaving takes no extra time. Same import pack | fork, after how the iOS version does it | tests. On the Thor the first version waited 5 seconds in the main menu after a game, corrected; leaving during a game not tested there yet |
| 2026-12-30 | Sound comes back by itself after the output was lost, for example when Bluetooth disconnects: the app keeps trying for about 20 seconds, and again at every return. Before, it could stay silent until a restart | fork; test and idea from [D2R-Rakanishu](https://github.com/N1v0k/D2R-Rakanishu) (MIT), N1v0k | tests with a simulated sound output; not on a device yet |
| 2026-12-30 | The first press on the direction pad after coming back is no longer lost, on controllers that report it as an axis. `boot.log` is cut to its last 12 MB when it is above 24 MB | fork | log: test; direction pad: only by reading the code |
| 2026-12-30 | Seven switches for what differs from the original: Unlimited Stamina, Free Identify, Free Town Portal, Unlimited Respecs, Start Near Waypoint, Vendor Restock Button, Auto-Sort Gems and Runes. All on by default. Gameplay Preset sets every rule change and helper at once | fork | each one on and off in a running game on a Mac; the owner is testing on the Thor |
| 2026-12-30 | Custom tab rebuilt in the game's own style: six sections, a description under every name, ◄ ► for choices, whole rows to tap, left and right on a controller. Rows that would do nothing are hidden. **Needs a new import pack** ([plan](custom-tab/PLAN.md)) | fork | on a Mac in six languages; works on the Thor, reported by the owner |
| 2026-12-30 | No stray "Default / Return" text under the buttons of the options page in the main menu | fork | on a Mac |
| 2026-12-29 | Test builds are named D2R Dev and install beside the real app | fork | on the Thor |
| 2026-12-29 | Vibration in combat: casting, hitting and being hit | fork, asked for in upstream issue 328 | works on a device, reported by the owner |
| 2026-12-29 | Black boxes on the Retroid Pocket Duo (Adreno 722) are gone | upstream PR 323, yyan160 | on the Duo |
| 2026-12-29 | Touches no longer get lost during fast moves or at the screen edge. Changed here: a lost touch is cancelled, so a dragged item can't be dropped or sold | upstream PR 362, moongrant | tests |
| 2026-12-29 | Save export works where Android refuses to rename a folder | upstream PR 322, yyan160 | tests |
| 2026-12-29 | Save import keeps exact character names and accepts a PC save folder. Added here: names that differ only in upper and lower case | upstream PR 326, yyan160 | tests |
| 2026-12-29 | Game 1.0.35: items can be taken out of the Trove, and 3D resolution works | upstream PR 369, biglawine | tests |
| 2026-12-29 | OK in the name box works with every keyboard | upstream PR 355, yyan160 | tests |
| 2026-12-29 | Boss Rush: no duplicate boss after walking away | upstream PR 361, yyan160 | tests only, not played |
| 2026-12-29 | Elysium: Hell act bosses drop the summoning statues again | upstream PR 371, yyan160 | tests only, not played |
| 2026-12-29 | Android only: one test command, build environment, handoff to the computer that pushes, instructions for AI assistants | fork | in use |

## For developers

| Date | Change |
|---|---|
| 2026-12-30 | A late frame in `boot.log` says whether the main thread computed, waited for a core or slept. `scripts/late_frames.py` counts the causes and finds a rhythm; `bench.sh record` prints it. `bench.sh start aside` compares stepping aside with staying. [One test session](TEST-SESSION.md) for everything not measured yet. `scripts/check.sh`: 45 parts |
| 2026-12-30 | The descriptor lookup hashes four words at a time (all that is left of upstream PR 359, moon). Under 1% of the submit time by a calculation on a Mac, too little to see on a device |
| 2026-12-30 | A draw finds its pipeline again among the last 512 instead of only the previous draw's (idea from upstream PR 357, moon; the table is written anew and has its own test). Nothing to see for a player; the gain is not measured yet, A/B target `pipeways`. `scripts/check.sh`: 43 parts |
| 2026-12-30 | Vertex buffers that change together are bound in one call (upstream PR 360, moon). Nothing to see for a player; the gain is not measured yet, A/B target `vbbatch` |
| 2026-12-30 | `scripts/cool.sh` keeps a handheld cool during tests: fan at full speed from 60 °C on, the game to the background at 77 °C, closed if that doesn't help. `scripts/bench.sh` starts it by itself and writes the temperatures into its report. Fan switched on and back on the Thor; the stop is only tested with invented readings. `scripts/check.sh`: 42 parts |
| 2026-12-30 | `scripts/check.sh` also tests the folder search, the save lock, the links to the archives, and the controller navigation: 46 parts. Texts of the launch screens are in `dm/i18n/android_text.tsv`: unlike `ui_text.tsv`, a change there needs no new import pack |
| 2026-12-30 | Roadmap with one plan per update, approved drafts of the launch screens and the second screen, a start page for new computers, and `scripts/test_build.py`, which keeps a matching app and packs ([roadmap](ROADMAP.md)) |
| 2026-12-30 | Import pack: a work folder that has built one game version no longer hands its old program and shaders to a pack for the other. Same for a changed translator or Pillow. The pack itself is unchanged, no new one is needed ([phase 0](plans/on-device-build.md#phase-0-done-2026-12-30)) |
| 2026-12-30 | A folder with everything a handheld needs to build the import pack, made by `dm/android/python/make_bundle.sh`. **The Thor builds the 1.0.35 pack with it in 7:13, all 7,074 files identical to the computer's.** The build pauses when the handheld gets warm. Started over adb, not part of the app yet; not tried on the Duo. [Plan](plans/on-device-build-phase-2.md) |
| 2026-12-30 | Import pack on a Mac with an Apple chip: `d2rm_android.py --native <folder of build_xlate.sh>` takes 1:43 to 1:52. Without it a build takes 3:35 when everything reusable is there, and about 5 minutes in a new work folder. Same files, without the .NET SDK and SPIRV-Tools. Every build unpacks the shaders in a second instead of 40 |
| 2026-12-30 | Preparation for building the import pack on the device: `dm/android/shaders/` translates all shaders in one process, for Android and for comparing on a Mac. On the Mac and on the Thor all 6,927 are identical to the pack's. Not part of the app yet. After D2R-Rakanishu 1.1.0 by N1v0k. [Plan](plans/on-device-build-phase-1.md) |
| 2026-12-30 | Import pack: tool versions are pinned in `dm/tools/pack_tools.py`, and the build names what differs. `dm/tools/pack_list.py` lists a pack's files with SHA-256 and compares two packs. Two clean builds are identical, for 1.0.34 and for 1.0.35 |
| 2026-12-30 | `scripts/check.sh` also tests the pack cache, the pack list, the file list of the bundle and the heat stop of the shader test program: 45 parts |
| 2026-12-30 | `scripts/check.sh` also runs the two frame pacing tests: 41 parts |
| 2026-12-29 | `scripts/bench.sh` takes one measurement on a connected device, `scripts/perf_report.py` prints the difference with its standard error |

## Tried, not in the app

| Date | What | Result |
|---|---|---|
| 2026-12-29 | Skipping picture loads that get overwritten (upstream PR 352), branch `android/pr-352` | No gain on the Thor, waits for the Duo ([figures](perf/2026-12-29-pr352-thor.md)) |
| 2026-12-30 | A table of 512 descriptor sets in front of the lookup (upstream PR 359) | Not faster than today's lookup in a benchmark on a Mac, slower as soon as a new set comes in ([reasons](PR-TRIAGE.md)) |
| 2026-12-29 | Late frames in camp on the Thor | One cause found: the render thread is tied to one CPU core that AYN's settings app also uses. Not changed yet ([figures](perf/2026-12-29-thor-camp-long-frames.md)) |

## Test builds

App and pack belong together. "Fingerprint" is the first line of the pack's `overlay/overlay.manifest`; the app refuses a pack with another one.

| Date | Code | Fingerprint | State |
|---|---|---|---|
| 2026-12-30 | 66de122, branch `android/classic` | 58e4b7f7 | No Russian and the classic game first, on top of 15f402c (launch screens, save and sound, late frames). Own packs for 1.0.34 and 1.0.35. Not in the project folder and not on a device yet |
| 2026-12-30 | 0c1bae1, branch `android/late-frames` | dc72f599 | Contains 6d5e4da, plus the pipeline table (357), the faster hash (359), causes in the late-frame log, and stepping aside from a busy core (off). Same packs. In the project folder, not on a device yet |
| 2026-12-30 | 6d5e4da, branch `android/pr-360` | dc72f599 | Contains c1678a7, plus the 30 FPS idle test switch (off) and vertex buffer batching. Same packs. In the project folder, not on a device yet |
| 2026-12-30 | c1678a7 | dc72f599 | Left stick in the Custom tab. Same packs as below. In the project folder, not on a device yet |
| 2026-12-30 | 36152ab | dc72f599 | Custom tab scrolling fix and resolution fix. Same packs as the row below. On the Thor since 02:11 |
| 2026-12-30 | 6345005 | dc72f599 | Custom tab, Framerate Cap. On the Thor from 01:32 to 02:11, with the 1.0.35 pack |
| 2026-12-29 | bb90667, branch `android/pr-352` | ff59cdd6 | Played on the Thor until 2026-12-30, 01:32 |
| 2026-12-29 | f50c19a | ff59cdd6 | In the project folder, `apk/` and `import-pack/` |

Reasons for taking or refusing each upstream pull request: [PR-TRIAGE.md](PR-TRIAGE.md). Speed work: [SPEED-PLAN.md](SPEED-PLAN.md), measurements in [perf/](perf/).
