# Phase 2: the whole build in one folder

Part of [on-device-build.md](on-device-build.md), after [phase 1](on-device-build-phase-1.md). Paths under `dm/`.

**Question:** can the handheld build the complete pack, and is every file the same as the computer's?

**State on 2026-12-30:** the folder for the handheld is ready. Its twin for the Mac, with the same sources and versions, makes **7,074 of 7,074 identical files, for 1.0.34 and for 1.0.35**. Nothing has run on a handheld yet.

## What there is

| Part | What it does |
|---|---|
| `android/python/make_bundle.sh <android\|mac> <folder>` | Puts everything into one folder: 82 MB, no game content. About four minutes the first time |
| `android/python/build_runtime.sh` | Python 3.14 for Android with Pillow, numpy, lz4 and capstone, 71 MB |
| `android/python/files.txt` | The repository files a build reads, found by watching what it opens |
| `android/python/run.sh <game> <output> [threads]` | Starts the build. `dmsh_run --guard` watches the temperature of the whole build and ends it, with everything it started, at 80 °C or when it stays at 77 °C |
| `tools/d2rm_android.py --native <folder>` | The normal build script, but shaders go through the library from phase 1. `--without-shaders` leaves them out |

**There is one build script for the computer and the handheld,** not two that have to be kept alike. Rakanishu has its own steps for the phone.

**The computer's build gets faster too.** With `--native` a pack takes 1:43 to 1:52 on an M1 Pro. Without it, it takes 3:35 when everything reusable is there, and took about 5 minutes in a new work folder. The files are the same, and `--native` needs neither the .NET SDK nor SPIRV-Tools. Unpacking the shaders takes one second instead of about 40 in every build, because one process now reads all 162 files. Without the switch everything else is as before.

## Python for Android needs no Linux

python.org publishes Python for Android ready to use, and numpy does since 2.6.0. The rest is plain C and builds with the NDK on the Mac in under a minute. All downloads are pinned by SHA-256.

Only what the pack needs is in it: its pictures are PNG and DDS and its fonts TrueType, so Pillow gets zlib-ng and FreeType and nothing else. Rakanishu's runtime also has HarfBuzz, FriBiDi, WebP and JPEG. **Without FriBiDi the LGPL question is gone.**

## Which versions decide the bytes

| | Computer | Handheld | Result |
|---|---|---|---|
| Python | 3.12.16 | 3.14.10 (3.14.5 on the Mac) | same files |
| numpy | 2.5.5 | 2.6.0 | same files |
| Pillow, zlib-ng, FreeType | 13.0.0, 2.3.3, 2.14.3 | the same, compiled by us | same pictures |
| zlib, for the two overlay archives | 1.2.12 of macOS | original 1.3.1 | all 1,805 packed blocks the same |

Android's own zlib is a fork, so the runtime doesn't use it for packing. Neither side has to move: this was the open question from phase 0.

The Mac version of the runtime hides the modules Python lacks on Android (`like_android.py`), several processes sharing work for example. A script that needs one fails on the Mac already.

**What only a handheld can show:** whether Android's mathematics library and the NDK's compiler round the same way in the pictures, how long it takes, how much memory it needs, and how hot it gets.

## Still to do: the handheld

This one run answers phase 1 as well. The separate commands there are needed only if shaders differ, or to compare 4 and 6 threads.

Ask before using a handheld. The test starts no app, only reads the game folder, and doesn't touch saves. It needs about 1.3 GB in `/data/local/tmp` (1.1 GB at the peak of a build, measured on the Mac, and the bundle) and 20 minutes, with the Thor idle and charged. The Thor has game 1.0.35, the Duo 1.0.34. `scripts/cool.sh` (on `android/pr-349`) must run beside it for the fan, and the screen stays on.

```bash
T=$DM_ROOT/runs/build-thor; D=/data/local/tmp/d2r-build; GAME=<extracted game, same version as on the device>; DATA="<data folder on the device>"
dm/android/python/make_bundle.sh android "$T/bundle"
adb shell "getprop ro.product.model; df -h /data/local/tmp; dumpsys battery | grep -E 'level|temperature'"
adb shell "mkdir -p $D/game/ExeFS $D/game/RomFS && ln -s '$DATA' $D/game/RomFS/data && ls -l $D/game/RomFS/data/build_manifest.psv"
adb push "$T/bundle" $D/
adb push "$GAME/ExeFS/main" "$GAME/ExeFS/sdk" $D/game/ExeFS/
AWAKE=$(adb shell settings get global stay_on_while_plugged_in); adb shell svc power stayon usb
APP=dmsh_run scripts/cool.sh 30 > "$T/cool.log" &
adb shell "cd $D && chmod -R u+rwX,go+rX bundle && chmod 755 bundle/python/python3 bundle/shaders/dmsh_run && time sh bundle/run.sh game out 4" 2>&1 | tee "$T/run.log"
scripts/cool.sh stop; grep -E "STOP|hottest" "$T/cool.log" "$T/run.log"   # with a STOP the run doesn't count
adb shell "cd $D && bundle/python/python3 bundle/dm/tools/pack_list.py write out/android list.tsv" && adb pull $D/list.tsv "$T/"
python3 dm/tools/pack_list.py compare <list of the computer's pack> "$T/list.tsv"
adb shell settings put global stay_on_while_plugged_in "$AWAKE"
adb shell "rm $D/game/RomFS/data && rm -r $D"   # after pulling the files that differ. The link to the game data goes first, so the data can't be touched
adb shell ps -A -o USER,PID,TIME,ARGS | grep '^shell'
```

**Gate:** all 7,074 the same. If pictures differ, pull them and compare their pixels: they may differ only as files, with a known cause.

## For phase 3

- In the app, programs may only start from its library folder. So `python3` and `dmsh_run` have to be packed as `lib*.so`, as Rakanishu does. `launcher.c` takes the folder of the runtime from `DM_PY_HOME` for that.
- The build copies files with their permissions. On shared storage Android may refuse that, so the app should build in its own storage.
- Licenses: `python/licenses/` holds the texts that have to come with the app.
