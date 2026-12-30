# Phase 1: the shaders on the handheld

Part of [on-device-build.md](on-device-build.md). Paths under `dm/`, "Rakanishu" is D2R-Rakanishu 1.1.0 (MIT, N1v0k).

**Question:** does the handheld make the same 6,927 shader files as the computer, how long does it take, and how much memory?

**State on 2026-12-30:** everything is built, and the new code makes **6,927 of 6,927 identical files on the Mac and on the Thor**. The Thor's result comes from the whole build in [phase 2](on-device-build-phase-2.md#the-thor-builds-the-same-pack): 3:33 with 4 threads and pauses, 263 MB.

## What there is

| Part | What it does |
|---|---|
| `gfx/tools/dmsh_xlate_native/` | The translator as a library, one function call per shader. From Rakanishu, with our `third_party/ryujinx` and our `Program.cs` |
| `android/shaders/dmsh_shaders.cpp` | Translates, trims and checks shaders on several threads in one process. From Rakanishu, with our `third_party/spirv-tools` |
| `android/shaders/dmsh_run.cpp` | Test program for adb: reads one file with all jobs, writes the results, prints time and peak memory. **Ends itself at 80 °C, or when it stays at 77 °C**, and doesn't start without a temperature sensor. `android/tests/test_dmsh_run.py` tests that |
| `android/shaders/build_xlate.sh <android\|mac> <folder>` | Builds all of it, in about two minutes the first time. Result: `libdmsh_xlate.so` (3.3 MB), `dmsh_run` (2.6 MB) and the four query shaders |
| `gfx/tools/dmsh_vk.py --write-jobs`, `--finish` | Writes the jobs file, and makes the finished shader files from the results |

**No Python on the handheld in this phase.** The computer prepares the jobs and packs the results.

## The translator is built on the Mac

No Linux and no container needed. Microsoft doesn't promise this: its [notes for Android](https://github.com/dotnet/runtime/blob/main/src/coreclr/nativeaot/docs/android-bionic.md) name only Windows and Linux. With .NET SDK 10.0.403, the NDK 29.0.14206865 and the two switches from those notes it works, without a warning.

The script downloads the SDK (231 MB) and the packages into `$DM_ROOT/build/cache/xlate` and installs nothing. Both are pinned by SHA-512. Of the 65 packages, 61 have the digest Rakanishu wrote down too, the other four are the Mac versions of its four Linux packages. The script also checks that the library needs only what Android has, fits 16 KB pages, offers its two functions and names no folder of the computer.

If a later SDK breaks this, GitHub's build machine `ubuntu-24.04` is the way out: it has the same NDK, and Rakanishu's script runs there.

## Result on the Mac

All shaders of 1.0.34, which are the same as those of 1.0.35, on an M1 Pro with 8 threads:

| | |
|---|---|
| Compared with a pack from the computer | 6,927 of 6,927 the same, byte for byte |
| Time | 22 and 28 s in two runs, 6 s of it writing files. Preparing the jobs and packing the results in Python takes another 29 s on one thread. The computer's build needs 153 to 180 s for all of this, because it starts about 14,000 processes |
| Peak memory | 340 MB, 67 MB of it the jobs file |

**Two worries are settled by this.** The library has SPIRV-Tools v2026.3 and .NET 10.0.14, the computer's build uses v2026.5 and 11.0.1, and the results are the same. What still differs on a handheld would come from the handheld.

The four query shaders in a pack aren't part of this. The project wrote them itself, and they are compiled with another tool.

## The shaders alone on a handheld

**The gate is passed: 6,927 the same on the Thor,** in the whole build of [phase 2](on-device-build-phase-2.md). The commands here are for comparing thread counts. **Without `--guard` in front there are no pauses,** and on the Thor four threads reach 80 °C in about 70 s, so put it in front. The Duo is open.

Ask before using a handheld: another session or the owner may be on it. The test starts no app and touches neither the game folder nor any saves. It needs about 0.8 GB in `/data/local/tmp`. A whole build takes 5:30 on a phone with the Thor's chip, according to Rakanishu, so plan 5 minutes per run and 20 minutes in total, with the Thor idle and charged.

**Heat.** This is the hardest load the project has put on the handheld: all large cores, for minutes. The owner's limits are fan on above 65 °C and never over 80 °C. `scripts/cool.sh` (on `android/pr-349` since 2026-12-30) runs beside every test and switches the fan, but it can only stop an app. That is why `dmsh_run` reads the sensors and stops itself. The screen stays on, because the Thor turns the fan off with it.

```bash
T=$DM_ROOT/runs/shaders-thor; D=/data/local/tmp/dmsh; mkdir -p "$T"
dm/android/shaders/build_xlate.sh android "$T/bin"
MAIN=<game>/ExeFS/main python3 dm/gfx/tools/dmsh_vk.py --write-jobs "$DM_ROOT/build/cache/dm/dmsh" "$T/jobs.bin"
adb shell "getprop ro.product.model; df -h /data/local/tmp; dumpsys battery | grep -E 'level|temperature'; dumpsys thermalservice | grep -m1 Status"
adb shell mkdir -p $D
adb push "$T/bin/libdmsh_xlate.so" "$T/bin/dmsh_run" "$T/jobs.bin" $D/
AWAKE=$(adb shell settings get global stay_on_while_plugged_in); adb shell svc power stayon true
for n in 3 4; do
  APP=dmsh_run FAN_AT=40 scripts/cool.sh 15 > "$T/cool-$n.log" &
  adb shell "cd $D && rm -rf out && mkdir out && chmod 755 dmsh_run && ./dmsh_run --guard ./dmsh_run ./libdmsh_xlate.so jobs.bin out $n" | tee "$T/run-$n.log"
  scripts/cool.sh stop; grep -E "STOP|hottest" "$T/cool-$n.log"   # with a STOP in either log the run doesn't count
  rm -rf "$T/out-$n" && adb pull $D/out "$T/out-$n"
  python3 dm/gfx/tools/dmsh_vk.py --finish "$T/jobs.bin" "$T/out-$n" "$T/xgs-$n"
  python3 dm/gfx/tools/dmsh_vk.py --compare <computer's pack>/android/shaders "$T/xgs-$n"
done
adb shell settings put global stay_on_while_plugged_in "$AWAKE"
adb shell rm -r $D
adb shell ps -A -o USER,PID,TIME,ARGS | grep '^shell'
```

The compare step says for each difference whether the shader or the table in front of it differs, and reports the four query shaders as missing. The jobs and results contain game content. They stay in `$DM_ROOT` and are deleted from the handheld by the `rm -r $D` near the end.
