# Phase 1: the shaders on the Thor

Part of [on-device-build.md](on-device-build.md). Prepared on 2026-12-30, **on paper only: nothing here is built or run.** Paths under `dm/`, "Rakanishu" is D2R-Rakanishu 1.1.0 (MIT, N1v0k).

**Question:** does the handheld make the same 6,927 shader files as the computer, how long does it take, and how much memory?

## What is needed

| Part | From | Where it can be built |
|---|---|---|
| `libdmsh_xlate.so`, the translator as an Android library | Rakanishu's `gfx/tools/dmsh_xlate_native/` (92 lines) and `android/shaders/build_xlate.sh`, with **our** `third_party/ryujinx` and our `Program.cs`, split like theirs so that one shader can be translated by a function call | Linux x86_64. Perhaps this Mac, see below |
| `libdmsh_shaders.so`, trims and checks each shader and spreads the work over threads | Rakanishu's `android/shaders/dmsh_shaders.cpp` (300 lines) with our `third_party/spirv-tools` | this Mac, with the NDK we already have |
| `dmsh_run`, a small command line program that feeds the two | to write, about 120 lines of C++: reads one file with all jobs, writes the results, prints time and peak memory, and **ends itself at 77 °C** | this Mac |
| Two options for `gfx/tools/dmsh_vk.py`: write the jobs to one file, and finish the results that came back | to write. The script is not in the overlay contract, so existing packs stay valid | – |

**No Python on the handheld in this phase.** The computer prepares the jobs and packs the results. The Python runtime is the large Linux build (about 1.5 GB of work space) and can wait for phase 2.

## Where to build the translator

It needs the .NET SDK 10.0.403 (240 MB to download), the Android NDK r29 for Linux (784 MB; the Mac version takes 3.1 GB unpacked) and about 80 MB of NuGet packages. No game files.

| Place | For | Against |
|---|---|---|
| **This Mac, without a container** | The NDK is here. Only the SDK and the packages are missing, and they fit into the work folder without installing anything | Microsoft doesn't support building for another system. Its [notes for Android](https://github.com/dotnet/runtime/blob/main/src/coreclr/nativeaot/docs/android-bionic.md) use the same two switches as Rakanishu but name only Windows and Linux. Untried. The script needs small changes: `flock`, `strtonum` and the NDK's Linux folder don't exist here |
| **GitHub's build machine**, `ubuntu-24.04` | Free for public repositories: 4 cores, 16 GB memory, 14 GB disk. NDK 29.0.14206865 is already on it, the SDK comes with `actions/setup-dotnet`. Everybody can check how the file was made | The owner has to push the workflow, download the file and bring it here |
| Container on this Mac | Everything stays here | Has to be installed, and the NDK exists for x86_64 Linux only, so it runs emulated |

**Recommended:** try this Mac first. If the publish step fails, use GitHub's machine. The finished file stays outside the repository, with its SHA-256 and the hash of its sources in the notes.

The gate compares the shaders, not the library. So it doesn't matter for the result where the library was built.

## Known differences that can break the gate

- **SPIRV-Tools.** The computer trims with v2026.5 from Homebrew, the copy in our repository is v2026.3. If their results differ, build the computer's `spirv-opt` from our copy. Don't update the copy for this: the app uses it for its own shader changes.
- **.NET.** The computer runs the translator on .NET 11.0.1, the library contains 10.0.14.

Both can be tested without a handheld: build the two libraries for macOS, which .NET supports, and run all 6,927 shaders through them. Do this first. What still differs on the Thor afterwards comes from the Thor.

## Order

1. Take over the files, with credit to N1v0k and the version 1.1.0 in each. Write `dmsh_run` and the two options.
2. Mac: build for macOS, compare all shaders with a pack from the computer. 1.0.34 or 1.0.35 doesn't matter, their shaders are the same. **Gate: 6,927 the same.**
3. Build the translator for Android, the other two parts with the NDK.
4. Thor, below. **Gate: 6,927 the same.** Write down time, memory and heat for 4 and 6 threads.
5. The Duo, same commands.

## Commands for the Thor

Ask before using it: another session or the owner may be on it. The test starts no app and touches neither the game folder nor any saves. It needs about 0.8 GB in `/data/local/tmp`. A whole build takes 5:30 on a phone with the same chip, according to Rakanishu, so plan 5 minutes per run.

**Heat.** This is the hardest load the project has put on the handheld: all large cores, for minutes. The owner's limits are fan on above 65 °C and never over 80 °C. `scripts/cool.sh` (on `android/pr-349` since 2026-12-30) runs beside every test and switches the fan. But it can only stop an app, not a program started by adb. That is why `dmsh_run` has to read the same sensors and stop itself. The screen stays on, because the Thor turns the fan off with it.

The names below are the ones step 1 will create.

```bash
T=$DM_ROOT/runs/shaders-thor; D=/data/local/tmp/dmsh; mkdir -p "$T"
python3 dm/gfx/tools/dmsh_vk.py --write-jobs "$DM_ROOT/build/cache/dm/dmsh" "$T/jobs.bin"   # MAIN=<game>/ExeFS/main
adb shell "getprop ro.product.model; df -h /data/local/tmp; dumpsys battery | grep -E 'level|temperature'; dumpsys thermalservice | grep -m1 Status"
adb shell mkdir -p $D
adb push libdmsh_xlate.so libdmsh_shaders.so dmsh_run "$T/jobs.bin" $D/
AWAKE=$(adb shell settings get global stay_on_while_plugged_in); adb shell svc power stayon usb
for n in 4 6; do
  APP=dmsh_run scripts/cool.sh 15 > "$T/cool-$n.log" &
  adb shell "cd $D && rm -rf out && mkdir out && chmod 755 dmsh_run && LD_LIBRARY_PATH=. ./dmsh_run ./libdmsh_xlate.so jobs.bin out $n" | tee "$T/run-$n.log"
  scripts/cool.sh stop; grep -E "STOP|hottest" "$T/cool-$n.log"   # with a STOP the run doesn't count
  rm -rf "$T/out-$n" && adb pull $D/out "$T/out-$n"
  python3 dm/gfx/tools/dmsh_vk.py --finish "$T/jobs.bin" "$T/out-$n" "$T/xgs-$n"
  python3 dm/gfx/tools/dmsh_vk.py --compare <computer's pack>/android/shaders "$T/xgs-$n"
done
adb shell settings put global stay_on_while_plugged_in "$AWAKE"
adb shell rm -r $D
adb shell ps -A -o USER,PID,TIME,ARGS | grep '^shell'
```

The compare step says for each difference whether the shader or the table in front of it differs. It also reports the four query shaders as missing: the project wrote them itself, they are compiled on the computer and are not part of this test.

The jobs and results contain game content. They stay in `$DM_ROOT` and are deleted from the handheld by the `rm -r $D` near the end.

## Needed from the owner

1. Where to build the translator. For this Mac: the go-ahead to download the .NET SDK 10.0.403 and the packages into the work folder. For GitHub: one push and one download.
2. About 20 minutes with the Thor, idle and charged.
