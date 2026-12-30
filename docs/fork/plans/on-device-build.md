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

Times on an M1 Pro, 4:44 minutes in total.

| Stage | Time | Output | On Android |
|---|---|---|---|
| Rewrite the game program | 15 s | 67 MB | Python with capstone and lz4 |
| Art, tables, touch interface | 68 s | 19 MB | Python with Pillow and numpy |
| Unpack and translate 6,927 shaders | 196 s | 590 MB | The .NET translator as a native library, plus SPIRV-Tools, which our app already contains |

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
| 0. Pin every tool version, write a list of all 7,074 files with SHA-256, and fix the cache fault below | Two clean builds on a computer match |
| 1. Only the shaders, on the Thor, started by adb, no app. Uses Rakanishu's translator build with our sources | 6,927 of 6,927 identical. Time and peak memory written down |
| 2. Python part on the device | Files match. Pictures may differ only as files, not in pixels, and with a known cause |
| 3. In the app: the screens above, resume, heat, free space | Survives leaving the screen, screen off, a kill and a full disk on both devices, and checks itself against the list |

Phase 1 is cheap and settles the largest risk: shaders are 87% of the output.

**Cache fault in today's computer build.** `d2rm_android.py` reuses the rewritten program when `patch_nso.py` hasn't changed, and the unpacked shaders when there are 162 of them. It doesn't look at the game files. Building 1.0.35 in a workspace that has built 1.0.34 would silently give the old program. Our packs are not affected: each version has its own workspace, and their programs differ (compared 2026-12-30). Fix: put the game file's SHA-256 and that of `port_addr.py` and `dm_port_1035.h` into the key. Rakanishu has the same fault.

## Challenges

- **The builder's own parts must be built on Linux x86_64** (Python runtime and translator). The scripts don't check this and stop halfway on a Mac. We need a container or GitHub's build machines, about 1.5 GB of work space, and the finished files kept outside the repository with their checksums.
- **Changes needed in what we take:** the journal deletes `*.part` files in the game folder, which isn't ours to clean; the first check of an unknown folder reads all 5.6 GB; when it builds from extracted files, only the page checks the space, not the service, so a resumed build isn't checked; repeated heat stops restart the art step from its beginning; a killed build waits until the page is opened again.
- **License.** Pillow brings FriBiDi (LGPL-2.1+): it must stay a separate library, with its license text and source offered with every release. Try plain text layout in our three font calls first; if the labels stay identical, FriBiDi can go.

- **Pictures.** PNG bytes depend on the Pillow and zlib version, text labels on FreeType. Today the versions are not pinned at all, so even two computers can differ. Phase 0 is useful without the rest.
- **Android rules.** Programs may only start from the app's library folder, at most 32 child processes exist device-wide, long work needs a foreground service with a notification, limited to 6 hours a day.
- **Heat.** Pause at Android's "severe" level.
- **The Duo** is slower. No estimate until phase 1 has run there. For the Thor we expect 4 to 7 minutes. Rakanishu's author reports 4:39 on a Snapdragon 8 Elite and about 5:30 on an 8 Gen 2 phone, the Thor's chip, but that build has other steps than ours.
- About 1.1 GB free space in addition to the game files. The app grows too: Python and the translator are inside it, about 80 MB unpacked by Rakanishu's own allowance.

## Acceptance

The device's file list equals the computer's for the same game version and source. The only allowed difference is the `MADE=` date in `pack_info.txt`. The app contains the expected list (hashes only, no game content), so every device can check itself. Then one full play session on a pack built on the device.
