# Custom graphics drivers

**Wanted:** the player chooses between the device's own driver and a Turnip driver from a ZIP file, on the Customize screen before the game starts and in the Custom tab. Players asked upstream for the same (issue 292).

**Verdict:** possible. The loading, the ZIP checks and the crash guard come from [D2R-Rakanishu](../RAKANISHU.md) (MIT). The engine must also learn which driver it runs on, and Rakanishu doesn't do that. System stays the default.

## Findings

- The engine creates its Vulkan instance in one place (`dm/android/vulkan_present.cpp:432`), but it is linked against the system's `libvulkan` (`dm/gfx/vulkan/CMakeLists.txt:14`). So **every** Vulkan call must be routed, not only that one. Rakanishu generates a forwarder for each function (`gen_vk_shim.py`, `vk_loader.c`).
- Those forwarders are used with the system driver too: one more function call and a few atomic reads per Vulkan call, for every player. Nobody has measured the cost.
- [libadrenotools](https://github.com/bylaws/libadrenotools) (BSD-2) loads the driver. Rakanishu has a cut-down copy with three safety changes. Peanuts Native is GPL-3.0: approach only.
- **Turnip on the Thor would draw wrongly today.** `xbg_adreno_policy.h` looks at the vendor, model and version, and Turnip reports the same vendor as Qualcomm. On the Adreno 740 it would switch off a shader rewrite that Turnip needs, because its groups are up to 128 wide.
- Rakanishu records no test of a real driver by GPU and version. Its README says only that a newer driver removed flickering stripes on the author's phone.
- Mesa supports both of our models. Peanuts Native reports 60 fps on a Pocket Duo with Turnip, in another game.
- Turnip is not automatically faster: on an Adreno 840 Peanuts Native measured 20 to 29 fps against 44 with the system driver. For the Duo, where upstream needed a workaround for black boxes, it may help.

## Design

- **Customize screen:** SYSTEM or CUSTOM, and with CUSTOM a ZIP file picked in Android's own file picker. It is checked (size, file count, names, `meta.json`) and unpacked to app storage, because Android refuses to load a driver from shared storage.
- **Custom tab:** a row "Graphics Driver" with SYSTEM and CUSTOM, because the page comes from the pack and can't list files itself. The choice among several drivers is on the Customize screen. The row is in the pack already (key `driver`, 0 or 1) and hidden: take `F_LATER` away in `dm_custom.c` to show it, no new pack is needed. It takes effect at the next start. A hidden row isn't saved either.
- **A bad driver can't lock the player out.** Loading fails: the system driver starts at once. The game crashes: a note written before loading is still there at the next start, so the system driver is used and the start screen says so. The note goes away after 300 frames of the 3D scene. One such start is enough: Rakanishu waits for two, and doesn't count a start that the player ended, so a frozen picture never blocks the driver there. Ours counts every start that ends before 300 frames, except when Android closed the app for memory. Loading also counts as failed when `vkCreateDevice` fails.
- **Separate caches per driver** for finished pipelines and for the lists of pipelines that crashed a driver (`gfx-pipe-skip`, `-suspect`, `-inflight`). Rakanishu shares them, so effects that crash one driver stay hidden on the other. The warm-up list is shared.

## State

Steps 1 to 3 were built on 2026-12-30 on branch `android/drivers`. Nothing changes for the device's own driver: same workarounds, same file names. **Step 3 costs nothing on the Thor** ([figures](../perf/2026-12-31-thor-driver-table.md)); the Duo is still to be measured. Step 4 was built on 2026-12-31 on branch `android/driver-loader`. **A Turnip driver draws the camp correctly on the Thor and needs less time than the Thor's own** ([figures](../perf/2026-12-31-thor-turnip.md)). The owner played with it on 2026-12-31, a fight and a dungeon included: "All looks right". **The menu of step 5 was built the same day** on branch `android/driver-menu`, which also holds the combined test app (`android/combined`, 68bf35de). **Next: the owner tries the driver page on the Thor (part 19 of the [test session](../TEST-SESSION.md)), then the Duo.**

- The engine asks for the driver ID and writes it to the log: `NVN driver id=… name=… info=…`. With Turnip none of Qualcomm's workarounds is on by default; the marker files still work.
- Turnip gets `vk-pipeline-cache-turnip.bin`, and crash lists named after its build, so an effect that crashes one version is tried again with the next. The warm-up list is shared.
- `DM_GFX_DRIVER_ID=18` pretends Turnip, for tests. On the Thor's own driver that turns on the shader rewrites it can't take, so it will crash there.
- **Step 3 is done differently from Rakanishu.** There each function looks itself up at its first call and then reads a few atomic counters at every call. Ours are jumps through a table that is filled once (`vk_table.h`, `gen_vk_table.py`). That is a load and a jump, the same as the linker's own stub for a function in another library, so it should cost nothing. The machine code shows it for all 117 functions the engine calls; the Thor confirms it. A library that lacks one of them is refused by name before anything uses it.
- **Checked:** `adreno_policy_test.cpp` and `test_vk_table.py`; the menu and a fight in an Android emulator through the table. There, a pipeline that crashed the pretended Turnip twice was skipped with it and still drawn with the other driver.

### The loader (step 4)

| File | What it does |
|---|---|
| `Drivers.java` | keeps the drivers and the notes in `files/drivers`, and decides at each start whether the chosen driver may be loaded |
| `DriverZip.java`, `DriverElf.java` | check a ZIP and its libraries before anything of them is used. From Rakanishu |
| `vk_driver.c` | writes the note, loads the driver, points the table at it; goes back to the system's driver if anything of the start fails, up to the finished graphics start |
| `driverload.c`, `third_party/adrenotools/` | libadrenotools, in three libraries of their own. Nothing of them is in the process without a chosen driver |

- **Android's loader takes the system driver without a word** when it can't load the other one. So the app looks into its own memory map whether the chosen file is really there.
- **Only frames with 300 or more draws count.** The logo while the game loads shows more than 300 frames by itself, with about 107 draws each. With them, a driver that crashes in the menu would have passed. The menu has over 900.
- The note is one file, `trying`, with the process ID. `failed` keeps the reason. Choosing the driver again removes both.
- **Rakanishu's copy of libadrenotools crashes on the Thor** before it loads anything; ours is fixed. It no longer took the branch protection off the page with the system function that it calls ([details](../../../dm/third_party/adrenotools/README.md)). Rakanishu's own loader should therefore fail on such devices.
- Left out compared with Rakanishu: a second chance after the first crash, its own `TU_DEBUG` setting (a line in `files/dm/env` does it).

### The menu (step 5)

Customize starts with the row "Graphics Driver". "Change" opens a page with the device's own driver and up to four added ones, each with Use and Remove, and "Add ZIP File" below. Android's file window opens in Download. A driver is in use as soon as it is added.

- **A list instead of the draft's switch SYSTEM / CUSTOM:** two versions of Turnip can stay side by side, which is how players find the one that works.
- **After a failure the start screen says so at once**, not one start later: "The added driver didn't work", with the button Change Driver. Play works meanwhile, with the device's own. On the page the driver then has "Try Again". When the game crashes within about two seconds after Play, Android closes the start screen with it and shows the home screen; the message is there when the app is opened again.
- A ZIP that can't be used gets one of two answers: it holds no driver, or the driver doesn't fit this device or its Android version. The exact reason is in Android's log (`dm-launch`).
- The row shows only on Qualcomm chips, and in test builds everywhere. The page can't tell a Turnip for the Adreno 740 from one for the 830: that shows at the start, and the guard catches it.
- **The original intro counts as loading.** Logos, title and the first-start pages have 111 to 216 draws per frame, below the guard's 300. Whoever closes the app there gets "didn't work", although nothing is wrong. "Try Again" solves it.
- Code: `LaunchPages.drivers()`, `LaunchActivity` (Graphics drivers), `Drivers.java`. Texts: `dmDriver…` in `android_text.tsv`, so no new pack.

**Try a driver over adb** (D2R Dev only). Put the ZIP on the device and start the app; it is checked, chosen and deleted from there:

```bash
adb push turnip.zip /data/local/tmp/new.zip
adb shell "run-as com.xiaoboluo.d2r.dev mkdir -p files/drivers"
adb shell "run-as com.xiaoboluo.d2r.dev cp /data/local/tmp/new.zip files/drivers/new.zip"
```

`boot.log` then has `vk driver: loading …`, `NVN driver id=18 …` for Turnip, and in the menu `vk driver: … works: 300 frames of the 3D scene`. Back to the system's driver: remove `files/drivers/chosen`.

**Checked on 2026-12-31:**

| What | Emulator (Android 13) | AYN Thor |
|---|---|---|
| Its own driver, renamed and loaded from a ZIP | menu, works | camp, 30 s: 60 fps, GPU 13.4 ms, submit 6.9 ms, the same as [without the loader](../perf/2026-12-31-thor-driver-table.md) |
| A driver that crashes while loading | the next start uses the system's | the same |
| Libraries left packed in the APK (a build without `-PdmBuilder`) | works | |
| A driver that needs a missing library; one without a device; a damaged ZIP | the system's driver in the same start; the damaged ZIP is refused and changes nothing | |
| The game ended by hand while loading | counts as a failure | |

**Turnip versions tried:**

| Version | Device | Result |
|---|---|---|
| 26.0.0 R8 (K11MCH1), Mesa 26.0.0-devel git-5ac41be677 | AYN Thor, Adreno 740 | camp: same picture as the own driver, GPU 7% and main thread 16% less per frame. Fight and dungeon: right, by the owner's eye. On 2027-01-01 also right in the main menu, where 27.0.0-R2 isn't |
| 27.0.0-R2 (StevenMXZ), Mesa 27.0.0-devel git-2648b2059f | AYN Thor, Adreno 740 | **wrong colours**: in the main menu the character's cap is covered with blue and green squares, the rest looks right. It passes the guard, and the log has no error. Seen by the owner on 2027-01-01. **It is this driver:** with 26.0.0 R8 in the same app the cap is right, by the owner's eye, and so it is in the emulator (llvmpipe, Mesa's software renderer) |
| Gen8 V41, patched (StevenMXZ), Mesa 27.0.0-devel git-da3f9ea9b1 | AYN Odin 3 Max, Adreno 830 | right in menus, camp, moor and den, by the owner's eye on 2027-01-01, 60 FPS at the cap. Not compared with the own driver ([figures](../perf/2027-01-01-odin3.md)) |
| Duo v5.1 (vauzi, sherft2607), Mesa 27.0.0-devel git-74920caaa0 | Retroid Pocket Duo, Adreno 722 | **wrong**: the cloth of a tent in the camp is pure black, and the owner saw more black areas outside, 2027-01-01. Ropes, posts and crates at the same place are lit as they should be, so it is one kind of surface, not the black tiles of upstream issue 320. The dispatch check doesn't help: it was on (`gfx-dispatch-guard` = 1) when the picture was taken. No error in the log, and it passes the guard. The device's own driver is right, by the owner's eye |
| TurnipZ 0.5.0 (alexsanz0902), Mesa 27.0.0-devel git-052b2a04bc | Retroid Pocket Duo, Adreno 722 | **unusable**: the whole main screen is coloured stripes, nothing can be made out, 2027-01-01. It looks as if the picture is read in another memory layout than it was written in; not looked into. The second screen, which Android draws, is right. 60 FPS, no error in the log, and it passes the guard |

**The menu, checked in the emulator on 2026-12-31:** choosing, adding and removing by touch, moving around by controller, one and two screens, English and Spanish; a ZIP without a driver is refused, a fifth driver too; an added driver reaches the original main menu and passes the guard; a crashing one leads to the message.

**On the Thor, 2027-01-01:** the app with the menu is installed as D2R Dev. Turnip loads in it, through the logos, title and first-start pages up to the opening film. The game closed there, before the menu, gave "The added driver didn't work" on the lower screen, as described above. The owner then added 27.0.0-R2 on the driver page and removed 26.0.0 R8, and the game ran with it: the page works there. Open there: Android's file window by controller.

**Which chips a ZIP is for,** by the names inside the driver (2027-01-01): 26.0.0 R8 knows the Adreno 740 and 830, not the Duo's 722. Turnip Duo v5.1, TurnipZ 0.5.0 and Peanuts' 27.0.0-devel name all three. A name is no proof that it works. Peanuts' build is the same Mesa state (2648b2059f) as 27.0.0-R2 with its wrong colours, plus patches.

**The guard can't see wrong colours.** It only notices a driver that stops the game. Before a driver is recommended, look at the main menu with a character, the camp, a fight and a dungeon. Others report a flickering second screen on the same device with 27.0.0-R3 (issue 13 of the StevenMXZ driver repository), so leave that one out.

Not tried: other acts, long play with Turnip, Turnip on the Duo, anything on the Duo, a start that Android ended for memory (only the rule has a test), Android 14 and later.

## Steps

1. Give the driver ID to the policy, with test cases for Turnip on 722 and 740. Nothing changes for today's players.
2. Caches per driver.
3. The forwarders alone, with the system driver, and measure them with `perf-bench`. **Stop here if they cost frame time on either device.**
4. ~~Take the rest of the loader, the ZIP checks and the guard, with the changes above. The licence texts go to `res/raw`.~~ Built.
5. ~~Rows on the Customize screen~~, built. Then the Custom tab row, if at all: it would only repeat what Customize does, and it takes effect at the next start anyway.

Not used from Rakanishu 1.1.0: `DriverLibrary.java`, `DriverStore.java` and `DriverPage.java`. Our page uses `Drivers.java`.

## Challenges

- Turnip draws the places seen so far correctly on the 740 and the 830. On the 722 both versions tried are wrong, Duo v5.1 and TurnipZ 0.5.0: the Duo stays with its own driver.
- Turnip 27.0.0-R3 is reported broken on Adreno 7xx. Add every version we try to the list above.
- Finding the private linker function depends on Android's internals. A future Android can break it; then the system driver is used.
- A driver runs with all of the app's rights. The checks look at its form only, so the screen says to use drivers from a source you trust.
- Whether the Duo needs the dispatch check with Turnip is still open. Today's rule compares Qualcomm's version numbers, so with Turnip it is off. Six pictures of the camp with it off and six with it on showed no black tiles, and it doesn't cure the black tent. So the rule stays as it is.
- To find the surface that Duo v5.1 draws black: stand at the tent and switch off one shader rewrite per start (`gfx-nan-minmax`, `gfx-quad-derivatives`, `gfx-warp32`, `gfx-ldc-fold`, `gfx-forward-temps` = 0), then Mesa's own switches through `files/dm/env` (`TU_DEBUG=nolrz`, `sysmem`, `noubwc`). Only worth it if Turnip turns out faster there: in two short runs in the camp, 15.3 and 15.4 ms of GPU time per frame, not compared with the own driver.

## Tests

- `adreno_policy_test.cpp` for each driver and model.
- Both devices: a good driver, a damaged ZIP, a driver for another GPU, a forced crash, then back to system. The log names the driver each time.
- The `perf-bench` skill, system against Turnip, camp and fight. Screenshots of the same spots.
