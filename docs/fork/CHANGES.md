# Change log against the original

Everything this fork changed compared with [jhaizhou-ops/d2r-mobile](https://github.com/jhaizhou-ops/d2r-mobile), newest first. Base: upstream `main` at `13fe1ed`, after its release v2.3.9.

**Add an entry in the same commit as the change:** what a player notices, who made it, and whether it ran on a device. For the raw list: `git log --first-parent 13fe1ed..HEAD`.

## Not released yet

| Date | Change | From | Checked |
|---|---|---|---|
| 2026-12-30 | New look of the launch screens, after the headings of Blizzard's Diablo II site: "DIABLO 2" in white and "MOBILE" in grey, on dark stone with drifting ash instead of fire. The letters are our own drawing (`dm/android/tools/gen_title.py`), no letter comes from the game's font. All text is in Alegreya Sans and a little larger. Same import pack | fork, asked for by the owner | tests; in an Android emulator in English, Russian and Chinese |
| 2026-12-30 | Launch screens, first version ([plan](plans/launch-screens.md)). The app opens with Play, the state of the game files, and Customize with export and import of saves. A check page says what is missing or doesn't match. By touch and by controller; on a handheld with two screens the logo is on the upper one and all controls are on the lower one. They run in a process of their own that ends when the game has started. The app's own Android texts now come in Spanish, Russian and Korean too. An icon placed on the home screen may have to be placed again. Same import pack | fork; controller navigation from [D2R-Rakanishu](https://github.com/N1v0k/D2R-Rakanishu) (MIT), N1v0k | tests; every page in an Android emulator, with one and two screens, in five languages, with empty stand-in files. The game itself can't run there, and no real device was used yet |
| 2026-12-30 | The app finds the game files by itself: in `Download/Diablo 2 Mobile` or `Diablo 2 Mobile` on the internal storage or an SD card, in the earlier places, or in a folder the player chooses. With several of them it asks once. Before the start it checks all 18 archives, the hidden `.build.config`, and that the built files belong to the same game version and to this app version. Until now a half-copied archive or files of two game versions crashed the game without a message. Links to archives of an earlier folder no longer stay. Same import pack | fork | tests; on an emulator with stand-in files, a virtual SD card included; not on a device yet |
| 2026-12-30 | For the coming launch screens: saves can be exported as one ZIP and imported from ZIPs. Every file in a ZIP is checked before anything is used, and of several backups of one phone only the newest brings its shared stash. | fork | tests, with a break after every single step; not on a device yet |
| 2026-12-30 | Save import is safer. The same backup imported twice no longer adds its gold and stash items again. An import that Android ends halfway is finished at the next start. A damaged file stops the import before anything changes, and the message names it. "zanna" no longer comes in beside "Zanna". The hidden `._` files a Mac puts on SD cards are ignored; before, they became broken characters. Same import pack | fork; journal and ledger after [D2R-Rakanishu](https://github.com/N1v0k/D2R-Rakanishu) (MIT), N1v0k | tests, with a break after every single step; not on a device yet |
| 2026-12-30 | Custom tab with a controller: the page no longer scrolls up and down by itself after opening, and holding up or down keeps the selected row in view. With a controller and by touch, the ticks are there at once instead of one frame late. Same import pack | fork, found by the owner on the Thor | tests, frame by frame on a Mac; works on the Thor, reported by the owner |
| 2026-12-30 | Dynamic Resolution no longer lowers the picture when the GPU isn't the brake. The first version did | fork | ran on the Thor, but the measurement was disturbed and has to be repeated ([figures](perf/2026-12-30-pr349-thor.md)) |
| 2026-12-30 | Framerate Cap with 30, 40, 60 and 120 FPS replaces Power Saver. 60 stays the default, a saved Power Saver becomes 30, 120 needs a 120 Hz screen. On 90 and 144 Hz screens 60 now means 60 | upstream PR 349, LoVisH, reworked | tests, on a Mac; 40 and 60 on the Thor, measurement disturbed |
| 2026-12-30 | Dynamic Resolution follows the time the GPU needs instead of late frames alone, and reacts in about 350 ms | upstream PR 349, LoVisH, reworked | ran on the Thor, measurement disturbed |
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
| 2026-12-30 | `scripts/check.sh` also tests the folder search, the save lock, the links to the archives, and the controller navigation: 46 parts. Texts of the launch screens are in `dm/i18n/android_text.tsv`: unlike `ui_text.tsv`, a change there needs no new import pack |
| 2026-12-30 | `scripts/check.sh` also runs the two frame pacing tests: 41 parts |
| 2026-12-29 | `scripts/bench.sh` takes one measurement on a connected device, `scripts/perf_report.py` prints the difference with its standard error |

## Tried, not in the app

| Date | What | Result |
|---|---|---|
| 2026-12-29 | Skipping picture loads that get overwritten (upstream PR 352), branch `android/pr-352` | No gain on the Thor, waits for the Duo ([figures](perf/2026-12-29-pr352-thor.md)) |
| 2026-12-29 | Late frames in camp on the Thor | One cause found: the render thread is tied to one CPU core that AYN's settings app also uses. Not changed yet ([figures](perf/2026-12-29-thor-camp-long-frames.md)) |

## Test builds

App and pack belong together. "Fingerprint" is the first line of the pack's `overlay/overlay.manifest`; the app refuses a pack with another one.

| Date | Code | Fingerprint | State |
|---|---|---|---|
| 2026-12-30 | 36152ab | dc72f599 | Custom tab scrolling fix and resolution fix. Same packs as the row below. On the Thor since 02:11 |
| 2026-12-30 | 6345005 | dc72f599 | Custom tab, Framerate Cap. On the Thor from 01:32 to 02:11, with the 1.0.35 pack |
| 2026-12-29 | bb90667, branch `android/pr-352` | ff59cdd6 | Played on the Thor until 2026-12-30, 01:32 |
| 2026-12-29 | f50c19a | ff59cdd6 | In the project folder, `apk/` and `import-pack/` |

Reasons for taking or refusing each upstream pull request: [PR-TRIAGE.md](PR-TRIAGE.md). Speed work: [SPEED-PLAN.md](SPEED-PLAN.md), measurements in [perf/](perf/).
