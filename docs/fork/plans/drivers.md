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
- **Custom tab:** a row "Graphics Driver" opens a list of the ZIP files in `Diablo 2 Mobile/Drivers`. It takes effect at the next start. The page comes from the pack and can't list files itself. **This row forces a new pack.**
- **A bad driver can't lock the player out.** Loading fails: the system driver starts at once. The game crashes: a marker written before loading is still there at the next start, so the system driver is used and the start screen says so. The marker goes away after 300 frames. One such start is enough: Rakanishu waits for two, and doesn't count a start that the player ended, so a frozen picture never blocks the driver there. Ours counts every start that ends before 300 frames, except when Android closed the app for memory. Loading also counts as failed when `vkCreateDevice` fails.
- **Separate caches per driver** for finished pipelines and for the lists of pipelines that crashed a driver (`gfx-pipe-skip`, `-suspect`, `-inflight`). Rakanishu shares them, so effects that crash one driver stay hidden on the other. The warm-up list is shared.

## State

Steps 1 to 3 were built on 2026-12-30 on branch `android/drivers`. Nothing changes for the device's own driver: same workarounds, same file names. **Step 3 costs nothing on the Thor** ([figures](../perf/2026-12-31-thor-driver-table.md)). Next: the same on the Duo, then step 4.

- The engine asks for the driver ID and writes it to the log: `NVN driver id=… name=… info=…`. With Turnip none of Qualcomm's workarounds is on by default; the marker files still work.
- Turnip gets `vk-pipeline-cache-turnip.bin`, and crash lists named after its build, so an effect that crashes one version is tried again with the next. The warm-up list is shared.
- `DM_GFX_DRIVER_ID=18` pretends Turnip, for tests. On the Thor's own driver that turns on the shader rewrites it can't take, so it will crash there.
- **Step 3 is done differently from Rakanishu.** There each function looks itself up at its first call and then reads a few atomic counters at every call. Ours are jumps through a table that is filled once (`vk_table.h`, `gen_vk_table.py`). That is a load and a jump, the same as the linker's own stub for a function in another library, so it should cost nothing. The machine code shows it for all 117 functions the engine calls; the Thor confirms it. A library that lacks one of them is refused by name before anything uses it.
- **Checked:** `adreno_policy_test.cpp` and `test_vk_table.py`; the menu and a fight in an Android emulator through the table. There, a pipeline that crashed the pretended Turnip twice was skipped with it and still drawn with the other driver. No Turnip driver has run yet.

## Steps

1. Give the driver ID to the policy, with test cases for Turnip on 722 and 740. Nothing changes for today's players.
2. Caches per driver.
3. The forwarders alone, with the system driver, and measure them with `perf-bench`. **Stop here if they cost frame time on either device.**
4. Take the rest of the loader, the ZIP checks and the guard, with the changes above. The licence texts go to `res/raw`.
5. Rows on the Customize screen, then the Custom tab row with the next pack.

What to take from Rakanishu 1.1.0 (paths under `dm/`):

| Piece | Lines | How |
|---|---|---|
| `driverload.c`, `third_party/adrenotools/` | about 10, library 3,200 | copy. Its loader and forwarders are replaced by our table |
| `android/vk_driver.c`, `.h` | 220 | copy, and pass the driver ID on to the policy |
| `DriverZip`, `DriverElf`, `DriverGuard`, `DriverLibrary` `.java` | about 1,020 | copy, with our guard rules |
| `DriverStore.java` | 608 | adapt: it needs classes we don't have |
| Hooks in `vulkan_present.cpp`, `jni_android.c`, `DmActivity.java`, `CMakeLists.txt`, `build.gradle` | about 100 | write into our versions by hand |
| `ExitLog.java`: why Android ended the app last time | 54 | copy, for the guard |
| Its loader and driver tests, `tools/check_driver_libs.py` | about 1,200 | copy |
| `DriverPage.java`, `driver.xml`, `xbg_adreno_policy.h` | | leave: its own design, and our policy file is newer |

## Challenges

- Whether Turnip draws this game correctly on 722 and 740 is unknown until it runs. Try it by hand after step 4, before building any interface. **If both look wrong or are slower, stop there and offer it as experimental.**
- Turnip 27.0.0-R3 is reported broken on Adreno 7xx. Keep a list of versions we tested.
- Finding the private linker function depends on Android's internals. A future Android can break it; then the system driver is used.
- A driver runs with all of the app's rights. The checks look at its form only, so the screen says to use drivers from a source you trust.
- Whether the Duo needs the dispatch guard with Turnip is open. Today's rule compares Qualcomm's version numbers, so with Turnip it would be off. Compare the camp screen with it on and off.

## Tests

- `adreno_policy_test.cpp` for each driver and model.
- Both devices: a good driver, a damaged ZIP, a driver for another GPU, a forced crash, then back to system. The log names the driver each time.
- The `perf-bench` skill, system against Turnip, camp and fight. Screenshots of the same spots.
