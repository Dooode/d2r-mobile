# Building the game files on the device

**Wanted:** point the app at your own game files and let the handheld build what the computer builds today, with the same result.

**Verdict:** feasible. An MIT-licensed relative of this project, [D2R-Rakanishu](https://github.com/N1v0k/D2R-Rakanishu), already ships it. We port its builder and leave out its decryption, its page and its extra features. Peanuts Native also does it, but it is GPL-3.0 and this project is MIT: learn from it, copy nothing.

Screens: Game Files, Check and Building in [launcher-v2.html](../drafts/launcher-v2.html), described in [launch-screens.md](launch-screens.md). Building on a computer stays and is not replaced.

The open question is not whether it runs but whether the output is **identical**. Rakanishu doesn't answer it: its phone build compares only the number and names of the files, and its tests against a computer's pack run on a computer.

## What we take from Rakanishu

Read on 2026-12-30 in version 1.1.0, nothing run. Paths under `dm/`.

| Piece | Lines | How |
|---|---|---|
| `android/shaders/` (translator, SPIRV-Tools and packing in one process), `gfx/tools/dmsh_xlate_native/` | about 580 | copy |
| `android/python/` (Python 3.14 with the packages, for Android) | 630 | copy, with our list of scripts |
| `gfx/tools/dmsh_native.py`, `dmsh_vk.py`, `tools/pack_steps.py` and `.tsv` | about 1,340 | adapt: they know only game 1.0.35 |
| Java build core: steps, journal, progress, heat, space, lock | about 1,850 | nearly as is |
| `PackBuildService`, `PackInstall`, `PackGeneration` | 1,120 | adapt |
| `gfx/tools/dmsh_xlate/Program.cs` | 20 | write the same small change into ours |
| Translator sources (`third_party/ryujinx`) | | **keep ours.** Theirs lacks the fix for shaders that lost part of their code (upstream issue 215, Concentration aura) |
| `patch_nso.py`, `touch_layout.py`, `gen_romfs_overlay.py`, `d2rm_android.py` | | keep ours: both game versions, our Custom tab |
| `dump_reader.c`, `rd_crypto*`, `packbuild_jni.c`, `PackPick` and the classes around it | about 2,450 | leave: decryption |
| Build page, monster pictures, book, looks, simulation and their tools | about 8,300 | leave |

**Where it is cut:** `PackPython.steps()` takes two plain folders, `ExeFS` and `RomFS`, and everything after it works on those. Our own small class opens the folders in place of the `.nsp` reader. Their test build has such a path already (`StepsOnly.java`).

## What a build does

Times on an M1 Pro from an empty work folder, four builds on 2026-12-30: 4:41, 4:44, 4:51 and 5:26 minutes in total. The Mac was doing other things during the slowest one. The stages are from the two builds of 1.0.34.

| Stage | Time | Output | On Android |
|---|---|---|---|
| Rewrite the game program | 15 to 19 s | 67 MB | Python with capstone and lz4 |
| Art, tables, touch interface | 67 s | 19 MB | Python with Pillow and numpy |
| Unpack the shaders | 36 to 43 s | 120 MB, not in the pack | Python. Today each of the 162 files starts a process that reads the 31 MB file index again. One process would read it once |
| Compile the translator | 3 to 8 s | | not needed, it comes with the app |
| Translate 6,927 shaders | 153 to 180 s | 590 MB | The .NET translator as a native library, plus SPIRV-Tools, which our app already contains |

The computer starts about 14,000 processes for this. On Android everything for a shader has to happen inside one process, or it takes far too long.

## Input

Start with an **extracted dump** (`ExeFS` and `RomFS`). Rakanishu's player version doesn't take one: it asks for the base game and the update as `.nsp` files and for `prod.keys`, and only for game 1.0.35. We support 1.0.34 and 1.0.35. `RomFS/data` must be on the device to play anyway; the build additionally needs `main`, `sdk` (24 MB) and `build_manifest.psv`.

**Not planned: reading `.nsp` files with `prod.keys`.** The author of upstream pull request 316, which does this, advises against merging it for legal reasons and points to the Yuzu settlement. Decrypting stays outside the app unless the owner decides otherwise.

## What the player sees

1. **Check.** Program, game data, game version and free space, one line each. The build button stays off until all four are fine.
2. **Building.** The game's gate opens as the work advances, with the step, the percentage and the time left. The screen says: "Stay on this screen until the game files are built." It stays on by itself.
3. **Ready,** with a Play button, or **stopped,** with the reason and Try Again.

**Leaving anyway must not break anything.** The work runs in a foreground service and goes on. If Android ends it, finished parts are kept and Start offers "Continue". The text still asks to stay, because in the background Android may slow the work down or end it.

The time left comes from the device's own speed so far, not from a fixed table. Rakanishu shows only a percentage, so this is ours to write. The draft's five minutes are an example.

## Phases. Each one stops the work if its gate fails

| Phase | Gate |
|---|---|
| 0. Pin every tool version, write a list of all 7,074 files with SHA-256, and fix the cache fault below | Two clean builds on a computer match. **Passed 2026-12-30**, see below |
| 1. Only the shaders, on the Thor, started by adb, no app. Uses Rakanishu's translator build with our sources. **[Passed on the Thor](on-device-build-phase-1.md) 2026-12-30** | 6,927 of 6,927 identical. Time and peak memory written down |
| 2. Python part on the device | Files match. Pictures may differ only as files, not in pixels, and with a known cause. **[Passed on the Thor](on-device-build-phase-2.md) 2026-12-30: all 7,074 files identical, 7:13.** The Duo is open |
| 3. In the app: the screens above, resume, heat, free space | Survives leaving the screen, screen off, a kill and a full disk on both devices, and checks itself against the list. **[Built](on-device-build-phase-3.md) 2026-12-30, passed in an emulator** for both game versions. Both devices are open, and so is the list |

Phase 1 is cheap and settles the largest risk: shaders are 87% of the output.

## Phase 0: done 2026-12-30

**The gate is passed: every comparison came out identical, all 7,074 files.** There was no difference to explain. Nothing in the build depends on the time, the folder, the order of the work or the build before.

| Game | Compared | Same |
|---|---|---|
| 1.0.34 | two clean builds: each with its own clone, empty work folder and new Python | 7,074 of 7,074 |
| 1.0.34 | the first of them with the pack another session built at 01:25 that night, before these changes | 7,074 of 7,074 |
| 1.0.35 | a clean build with one in the work folder that had just built 1.0.34, the case of the cache fault | 7,074 of 7,074 |
| 1.0.35 | the clean build with the pack another session built at 01:25 | 7,074 of 7,074 |

All of them ran on the same Mac with the same tools. So this shows that the build repeats, not that every computer gives the same files. The first build ran before the last small change to the script, the other three with the final one. The packages of the translator came from the cache in the home folder. The lists are on the owner's Mac in `~/dm-work/work/on-device-build-root/lists/`, outside the repository because they are made from game files.

**The two game versions share all shaders.** Of the 7,074 files only 16 differ between 1.0.34 and 1.0.35: nine of the game program, seven of the touch interface, together about 70 MB. All 6,931 shader files are the same. So one shader list serves both versions in phase 1, and a handheld that goes from one version to the other could keep its shaders. On the Mac they take three of the five minutes.

**The tools:**

- `dm/tools/pack_tools.py` holds the pinned versions, the only place they are written down. Every build names what differs, at the start and at the end. It goes on, because other versions usually work.
- `dm/tools/pack_list.py write <pack> <list>` and `compare <a> <b>`. A list is 0.7 MB. Only the `MADE=` line is left out.

**The cache fault is fixed.** `d2rm_android.py` reused the rewritten program when `patch_nso.py` hadn't changed, and the unpacked shaders when there were 162 of them. It didn't look at the game files, so a work folder that had built 1.0.34 would have packed the old program for 1.0.35, without a word. Now a cached result counts only if everything it was made from is the same: the game program, or the file index of the game data, and the scripts and tables that read it. The index holds the MD5 of every file in the archives, and the scripts check it when they unpack. `check.sh` tests this. Rakanishu has the same fault.

Two more of the same kind were fixed with it: the translator wasn't compiled again after a change to its source, and the pictures weren't made again after a change of Pillow. The iOS script `d2rm_pack.py` still has the fault. This fork doesn't use it.

The pictures are now made in the work folder instead of `dm/ios/Gen`. The rule not to build two packs from one checkout at once stays: both still write `dm/ios/Sources/TouchArt` and compile the translator in the checkout.

**What the pins showed, for phase 2:**

- **The computer uses two zlibs.** Pictures are packed by zlib-ng 2.3.3, which is inside Pillow. The overlay archive is packed by Python's own zlib, on a Mac the 1.2.12 of macOS. Rakanishu's Python for Android has zlib 1.3 for both, and Pillow 12.1.1, FreeType 2.14.1 and numpy 2.4.4, all older than ours. Solved in phase 2 with our own runtime: the same Pillow, zlib-ng and FreeType as on the computer, and the original zlib 1.3.1, which packs like the one of macOS.
- **FriBiDi isn't used today.** Pillow lays out text without it unless it is installed on the computer, and here it isn't. So the handheld can do without it too, and the license question below goes away. On a computer that has FriBiDi the labels might differ. The build now says so.
- The computer's SPIRV-Tools are v2026.5, those in the app v2026.3. It doesn't matter for our shaders: both give the same bytes for all 6,927 (phase 1).

## Challenges

- **The builder's own parts:** Rakanishu's scripts need Linux x86_64. Ours build on the Mac, both the [translator](on-device-build-phase-1.md#the-translator-is-built-on-the-mac) and the [Python runtime](on-device-build-phase-2.md#python-for-android-needs-no-linux). No container needed.
- **Changes needed in what we take:** the journal deletes `*.part` files in the game folder, which isn't ours to clean; the first check of an unknown folder reads all 5.6 GB; when it builds from extracted files, only the page checks the space, not the service, so a resumed build isn't checked; repeated heat stops restart the art step from its beginning; a killed build waits until the page is opened again.
- **License.** FriBiDi (LGPL-2.1+) isn't in our runtime, because today's packs are made without it (phase 0). Ask for plain text layout in our three font calls with the next new pack, so that it stays that way on every computer too.

- **Pictures.** PNG bytes depend on the Pillow and zlib version, text labels on FreeType. The versions are pinned since phase 0. Two computers of different kinds, a Mac and a Windows PC for example, haven't been compared yet.
- **Android rules.** Programs may only start from the app's library folder, at most 32 child processes exist device-wide, long work needs a foreground service with a notification, limited to 6 hours a day.
- **Heat.** The largest open point. On the Thor the build must pause for a quarter of the time even with the fan at full speed ([measured](on-device-build-phase-2.md#the-thor-builds-the-same-pack)).
- **The Duo** is slower. No estimate until the build has run there. The Thor takes 7:13. Rakanishu's author reports 4:39 on a Snapdragon 8 Elite and about 5:30 on an 8 Gen 2 phone, the Thor's chip, but that build has other steps than ours.
- About 1.1 GB free space in addition to the game files. The app grows too: Python and the translator are inside it, about 80 MB unpacked by Rakanishu's own allowance.

## Acceptance

The device's file list equals the computer's for the same game version and source. The only allowed difference is the `MADE=` date in `pack_info.txt`. The app contains the expected list (hashes only, no game content), so every device can check itself. Then one full play session on a pack built on the device.
