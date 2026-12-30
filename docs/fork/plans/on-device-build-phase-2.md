# Phase 2: the whole build in one folder

Part of [on-device-build.md](on-device-build.md), after [phase 1](on-device-build-phase-1.md). Paths under `dm/`.

**Question:** can the handheld build the complete pack, and is every file the same as the computer's?

**Yes, on the Thor since 2026-12-30: 7,074 of 7,074 files identical, in 7:13.** The same folder made for the Mac does it too, for 1.0.34 and for 1.0.35. The Duo has not been tried.

## What there is

| Part | What it does |
|---|---|
| `android/python/make_bundle.sh <android\|mac> <folder>` | Puts everything into one folder: 82 MB, no game content. About four minutes the first time |
| `android/python/build_runtime.sh` | Python 3.14 for Android with Pillow, numpy, lz4 and capstone, 71 MB |
| `android/python/files.txt` | The repository files a build reads, found by watching what it opens |
| `android/python/run.sh <game> <output> [threads]` | Starts the build. `dmsh_run --guard` watches the temperature: the build pauses from 68 °C until 62 °C, and ends, with everything it started, at 80 °C or when it stays at 77 °C |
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

## The Thor builds the same pack

AYN Thor Max (Snapdragon 8 Gen 2, Android 13), game 1.0.35, started over adb on 2026-12-30: **7,074 of 7,074 files identical to the computer's, in 7:13.** That settles the last doubt, whether Android's mathematics library and the NDK's compiler round the same way. It answers phase 1 too: all 6,927 shaders are the same.

| Step | Thor | Mac, same folder |
|---|---|---|
| Rewrite the game program | 0:50 | 0:16 |
| Pictures, tables, overlay | 1:56 | |
| Translate the shaders, 4 threads | 3:33 | 0:28 with 8 threads |
| Pack the shaders, 2 processes | 0:50 | |
| **All** | **7:13**, 1:50 of it pauses | 1:43 |

Peak memory of the shader step 263 MB. During the whole build about 450 MB less were free than before.

**Heat is the real limit, not speed.** It took four attempts, all with the fan at full speed:

| Attempt | Result |
|---|---|
| All cores, no pauses | 77 °C after 11 s, from one Python process on the fastest core. Stopped |
| Without the fastest core | Pictures done at 58 to 65 °C. Then four shader threads reached 80 °C in about 70 s. Stopped |
| Pause at 70 °C, go on at 64 °C | All shaders done. Then four packing processes started at once, and a sensor went from 55 to 82 °C within about a second. Stopped, but **2 °C over the owner's limit** |
| Pause at 68 °C, go on at 62 °C, two packing processes | Finished. Hottest reading 78 °C, 1,076 short pauses, 110 s together |

So `run.sh` leaves out the fastest core, `dmsh_run --guard` pauses the build and everything it has started, and packing uses half as many processes as there are threads. The stops at 77 and 80 °C are unchanged. **78 °C leaves little room.** Before players use this, try three threads.

**Not tried:** the Duo, game 1.0.34 on a handheld, the fan in AYN's own mode, the screen off, and other thread counts.

## Run it again

Ask before using a handheld. The test starts no app, only reads the game folder, and doesn't touch saves. It needs about 1.3 GB in `/data/local/tmp` (1.1 GB at the peak of a build and the bundle) and 10 minutes, with the handheld idle and charged. The Thor has game 1.0.35, the Duo 1.0.34. `scripts/cool.sh` (on `android/pr-349`) must run beside it for the fan, and the screen stays on. `stayon true` and not `usb`: the Thor calls the cable a charger.

```bash
T=$DM_ROOT/runs/build-thor; D=/data/local/tmp/d2r-build; GAME=<extracted game, same version as on the device>; DATA="<data folder on the device>"
dm/android/python/make_bundle.sh android "$T/bundle"
adb shell "getprop ro.product.model; df -h /data/local/tmp; dumpsys battery | grep -E 'level|temperature'; sha256sum '$DATA/build_manifest.psv'"; shasum -a 256 "$GAME/RomFS/data/build_manifest.psv"   # must be the same
adb shell "mkdir -p $D/game/ExeFS $D/game/RomFS && ln -s '$DATA' $D/game/RomFS/data"
adb push "$T/bundle" $D/
adb push "$GAME/ExeFS/main" "$GAME/ExeFS/sdk" $D/game/ExeFS/
adb shell "chmod -R u+rwX,go+rX $D/bundle && chmod 755 $D/bundle/python/python3 $D/bundle/shaders/dmsh_run"
AWAKE=$(adb shell settings get global stay_on_while_plugged_in); adb shell svc power stayon true
APP=dmsh_run FAN_AT=40 scripts/cool.sh 40 > "$T/cool.log" &
sleep 8; adb shell "cd $D && time sh bundle/run.sh game out 4" 2>&1 | tee "$T/run.log"
scripts/cool.sh stop; grep -E "STOP|hottest" "$T/cool.log" "$T/run.log"   # with a STOP the run doesn't count
adb shell "cd $D && bundle/python/python3 bundle/dm/tools/pack_list.py write out/android list.tsv" && adb pull $D/list.tsv "$T/"
python3 dm/tools/pack_list.py compare <list of the computer's pack> "$T/list.tsv"
adb shell settings put global stay_on_while_plugged_in "$AWAKE"
adb shell "rm $D/game/RomFS/data && rm -r $D"   # after pulling the files that differ. The link to the game data goes first, so the data can't be touched
adb shell ps -A -o USER,PID,TIME,ARGS | grep '^shell'
```

After a STOP, delete `$D/bundle/work` and `$D/out` for a clean start.

## For phase 3

- **Heat decides how long it takes.** The app needs the same pauses. Two things to find out first: whether an app may read the temperature sensors at all, as adb may, and how hot it gets with AYN's own fan mode, because the app can't count on a fan at full speed.
- In the app, programs may only start from its library folder. So `python3` and `dmsh_run` have to be packed as `lib*.so`, as Rakanishu does. `launcher.c` takes the folder of the runtime from `DM_PY_HOME` for that.
- The build copies files with their permissions. On shared storage Android may refuse that, so the app should build in its own storage.
- Licenses: `python/licenses/` holds the texts that have to come with the app.
