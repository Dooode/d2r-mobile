---
name: verify
description: Prove that a change works in the running game on a connected Android handheld. Use after changing native code, graphics, touch, saves or the Android shell, or when asked whether something really works.
---

# Verify on a device

`scripts/check.sh --apk` comes first. It proves the code builds and the logic holds, not that the game runs.

1. `adb devices` must show one device. With none, stop here and report "checks pass, not run on a device".
2. Install beside the real app: `adb install -r "$DM_ROOT/build/android_shell/D2RMobile-android.apk"`. The package is `com.xiaoboluo.d2r.dev`. If the install fails with a signature mismatch, stop and tell the owner: the only way past it is an uninstall, and that deletes the saves.
3. First run only: the owner allows "All files access", and the app imports the pack from `Download/S2X/D2R Mobile/`.
4. Start `scripts/cool.sh` in the background (fan and temperature limits, see the `perf-bench` skill; `scripts/cool.sh stop` at the end). Then start the app: `adb shell am start -n com.xiaoboluo.d2r.dev/com.xiaoboluo.d2r.DmActivity`
5. Ask the owner to reach the scene the change affects. The game can't be driven reliably over adb.
6. Collect proof into a new folder under `$DM_ROOT/runs/`:
   - `adb exec-out run-as com.xiaoboluo.d2r.dev cat files/dm/boot.log > boot.log`
   - `adb exec-out screencap -p > screen.png`, then look at it
7. Read the last start in `boot.log` (from the last `boot: 内部目录`). Look for `VK_ERROR`, `DEVICE_LOST`, `【红】` and `FATAL`.

Report what was on screen, what the log said, and which device and driver it was. List what you did not try.

After a graphics change, compare screenshots of the same spot before and after. Black blocks, white squares for fire and smoke, and missing grass are the known failure signs on Adreno.
