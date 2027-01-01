# Phase 3: the build inside the app

Part of [on-device-build.md](on-device-build.md), after [phase 2](on-device-build-phase-2.md). Paths under `dm/android/`, unless they begin with `dm/`.

**Question:** can a player choose the extracted game, press one button, and get the same pack as from the computer, also after a stop?

**Yes, in an Android 13 emulator on 2026-12-30: 7,099 of 7,099 files identical, for game 1.0.34 and for 1.0.35.** No handheld has done it yet. The emulator says nothing about heat or time.

## What the player sees

1. **Start** says "Game files can be built" when it finds a folder with `ExeFS` and `RomFS`, in the usual places or where the player chose one.
2. **The check** lists program, data, version and free space. Build Game Files is there when all four are fine. The cutscenes can be [left out](cutscenes-off.md) here, which frees 1.2 GB.
3. **Building:** a gate opens as the work advances, with step, percentage and time left. With two screens the gate is on the upper one. Stop asks first.
4. **Game Files Ready** with Play, or the reason why it stopped: no space, files gone, or something else.

After a stop, Start says "Building isn't finished" and at how many percent it continues.

**A folder built this way needs no `android` folder.** The pack is only inside the app, and the archives are read from `RomFS/data`. An app update that needs new game files offers to build again.

## How it works

| Part | What it does |
|---|---|
| `python/make_bundle.sh app <folder>` | The folder from phase 2, and from it the parts for the app (`app_parts.py`) |
| `tools/shell_apk.sh -PdmBuilder=<folder>/parts` | Builds the app with them: 43 MB instead of 39. **Without the switch the app can't build and doesn't mention it** |
| `PackParts.java` | Unpacks them once. Android starts programs only from the app's own library folder, so the three programs are packed as `lib*.so`, and links lead there |
| `PackJob.java` | Runs the build, stores its state, and moves the result into the app at the end |
| `PackProgress.java` | Percentage and time left. It starts with the Thor's times and corrects them with what it measures |
| `PackService.java` | Keeps the build alive with the screen off or in another app |
| `shaders/dmsh_run.cpp --app` | Watches the heat and takes "pause" and "go on" from the app. When the app is gone, all programs end |
| `dm/tools/d2rm_android.py --for-app` | The normal build script. It leaves a mark after each step and continues after the last one. Shaders continue one by one |

**What counts as the same build:** the game files, every script and the translator. When one of them changes, or a step failed, the next build starts from nothing.

**The old pack stays usable until the new one is complete.** The move at the end can be interrupted at any point and is finished later.

## What the tests found

- **The first stop of the very first build threw everything away.** `gen_assets.py` writes 13 files between the scripts, and the check for "the same build" counted them. The build on the Mac had the same fault. Fixed, with a test.
- After an error, Start offered to continue at the old percentage, although an error means starting again. Fixed, with a test.
- A half-copied folder of 1.0.35 was called 1.0.34, because the first archives are the same in both. The program decides now.

## Heat

Android has its own heat warning. At "severe" the build pauses until the warning is down to "light". That comes late, so `dmsh_run` also reads the sensors, as in phase 2, **if an app may**. In the emulator it may not. Then the app uses two threads instead of four.

## Checked

| | Result |
|---|---|
| Mac, same steps as the app, 1.0.34, six stops, by closing and by killing | identical |
| Mac, 1.0.35, in one go | identical |
| Emulator, 1.0.34, one stop | 7,099 of 7,099 identical |
| Emulator, 1.0.35, the first minutes with the screen off, app killed in the middle | 7,099 of 7,099 identical |
| Emulator: Stop, Home, screen off, force stop, app process killed, storage full, simulated heat warning, second screen added and removed | as described above. After the app is killed, all programs end within 0.3 s |
| The game, started with Play from the pack the app had built, 1.0.35 | up to the choice of class |
| Building with one and two screens, the check in five languages | looked at |
| Space | 1.15 GB at the peak, tools included. The app asks for 1.5 GB |

## Checked on the Thor Max

2027-01-01, game 1.0.35, test app from the release code 79a1ba8d, both game folders copied whole to `Download/Diablo 2 Mobile` on internal storage, charger connected:

| | |
|---|---|
| Time | 7 minutes 4 seconds. The app said 7 at the start, and the percentage ran evenly |
| Result | all 7,108 files the same as in the pack made on the Mac |
| Heat | 73 C at most, with the fan at full speed from 60 C on by `scripts/cool.sh`. No pause and no stop |
| Temperature sensors | the app may read them (`sensors true`) |
| The game with these files | logos, character list, camp with both screens, Home; no error in the log. One reading of 83 C while the camp loaded |

## Not checked, needs a handheld

- Whether an app may read the temperature sensors on the Duo. The log line `dm-pack: build from …, sensors true` tells.
- Heat with AYN's own fan mode, as a player has it, and with two and four threads. `scripts/cool.sh` must run beside it, as in every test. Since 2027-01-01 it stays for the whole build, and when it gets too hot it closes the app at once, because a build doesn't pause in the background; the build goes on from its last step. If two threads are cool enough and not much slower, always use two.
- Reading the game files from an SD card, and how long it takes on the Duo.
- Stop, screen off and a killed app on a handheld. In the emulator all of that works.

## On a handheld

```bash
dm/android/python/make_bundle.sh app "$DM_ROOT/app-builder"
bash dm/android/tools/shell_apk.sh -PdmAppId=com.xiaoboluo.d2r.dev -PdmBuilder="$DM_ROOT/app-builder/parts"
```

Install it beside the real app, copy `ExeFS` and `RomFS` into `Download/Diablo 2 Mobile`, start `scripts/cool.sh`, open the app and build. Compare the result with the computer's pack: `adb exec-out "run-as com.xiaoboluo.d2r.dev sh -c 'cd files/dm && tar cf - out overlay overlay_variants shaders derived.tsv pack_info.txt'"`, unpack it, then `python3 dm/tools/pack_list.py compare <computer's pack> <that folder>`. On the Thor the test app would need its own 5.2 GB, or a folder with `ExeFS`, and `RomFS/data` moved there.

## The game runs in an Android emulator

Found on the way, and useful for other tests: an emulator with the image `system-images;android-33;default;arm64-v8a`, 6 GB of memory, six cores and `-gpu auto` runs the real game on an Apple silicon Mac. It draws in software (llvmpipe), about 3.5 FPS, and needs a bit more than a minute to the choice of class. Good for menus, saves and "does it start". It says nothing about speed or about Adreno.

## Open for later

- **Android 13 shows no message in its list while it builds,** because the app doesn't ask for that permission. The build runs all the same.
- The result isn't compared with anything on the device. A list of hashes for each game version could come with the app and prove the pack there.
