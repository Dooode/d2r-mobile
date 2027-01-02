# AYN Thor: late frames come from one blocked core, and all fast cores avoid them

**Result.** The main thread is tied to CPU 7. AYN's own software at times reads the fan speed every 1.5 s (`cat sys/class/gpio5_pwm2/speed`, as root through `pservice`), and each reading keeps a core busy inside the kernel for 0.11 s. With only CPU 7 allowed, that costs a late frame at most readings. With cores 3 to 7 allowed, none.

Setup: build 15f402c (contains `android/late-frames` at 0c1bae1), Thor QCS8550, Adreno 740, Pulse off, screen 120 Hz, cap 60, 3D scale fixed at 0.75, camp at the spot where the character appears. Switched every 10 s within a run.

| Main thread may use | Late frames | Submit CPU per frame | Run |
|---|---|---|---|
| CPU 7 only, as shipped | 19 in 43 s | 6.75 ms | `pin-free` |
| every core | 4 in 45 s | 7.26 ms | `pin-free` |
| cores 3 to 7 | 0 in 44 s | 7.39 ms | `pin-f8` |
| every core | 1 in 46 s | 7.43 ms | `pin-f8` |
| CPU 7 only, no switching | 28 in 55 s | 6.83 ms | `plain-cpu7`, ended by the guard |

In these runs `bench.sh` repeated the reading itself (`FANREAD=1`), because AYN's doesn't always run. The first run had AYN's own: 26 late frames in 135 s, 22 of them waiting for the core, rhythm 1.52 s, strength 0.84.

- **Stepping aside for 120 ms was too little:** 9 late frames with it, 14 without, in about a minute each. It reacts after the first wait, and by then the frame is late.
- **Therefore now:** tied to CPU 7 as long as nothing disturbs, all fast cores for 30 s after a wait of over 2 ms, up to 4 minutes when it happens again. CPU 7 alone is 7% faster per frame, which a heavy fight may need. On by default, `DM_PIN_ASIDE=0` turns it off.
- **When AYN reads the fan speed:** seen from 14:26:48 or earlier until the screen went off at 14:32:18. Not seen before the owner used the quick settings, nor after the screen came back on, in fan modes 4, 5 and 6. Opening the quick settings by command didn't start it. What does is open.

**Vertex buffers in batches (360, `vbbatch`): no gain.** Submit CPU 6.97 ms with and without, difference 0.00 ± 0.02 ms; 2 late frames against 1. Stays off.

**The fix on the device** (build ec32ede, `aside-30s`, same reading every 1.5 s): 3 late frames in 75 s, one of them waiting for the core. Before: 28 in 55 s. It stepped aside 3 times. **Passed.**

**Pipeline table (357, `pipeways`): passed.** Submit CPU 7.28 instead of 7.66 ms, difference -0.30 ± 0.02 ms (4 to 5%). Draws that build their pipeline description anew: 39 instead of 380 per frame. Late frames 4 against 1, too few to say anything. Stays on.

**30 FPS when nobody plays (360, `DM_IDLE_SAVER=1`), camp:** 30.0 fps, hottest sensor 55 °C on average, against 61 °C in the run before it at 60 fps and 53 °C in `aside-30s`, which began on a rested device. So the gain in heat is not settled. How it feels on waking: the owner has to say. It starts only after the first input: in the main menu, untouched since the start, the game stays at 60 fps and 70 °C.

## Heat

The limit is 80 °C. Seven times a reading was above it, up to 84 °C, each for about a second and always on `cpu-1-9`. The guard reads once a second and stops the game at 80 °C, so it can't prevent a peak this short.

- Six of the seven came while the game started or a level loaded: one core gains almost 20 °C within a second. The seventh came after 57 s of standing still, tied to CPU 7.
- Standing in camp with the fan on full: 65 to 68 °C on average.
- AYN puts the fan back to Smart when a game opens, and Smart writes its own speed every 4 s. The guard now notices and takes it back.
- A start with the fan already on and below 45 °C is not enough: the guard stopped six of nine such starts, four of them at 81 °C or more.

The owner accepts peaks of about a second (2026-12-30). The three starts after that, on a device that had rested, had no peak at all. The guard now stops the game at 80 °C in two readings in a row, 77 °C in three, or a single 88 °C.

**The main menu is hotter than the camp.** Left alone at the character screen for 7 minutes (60 fps, 6.2 ms submit, 1,024 draws, fan on full), the Thor stood at 70 °C, then went to 81 °C and was stopped. Idle mode doesn't help there, because it waits for the first input. Worth changing if it becomes a setting. Don't leave the game in the menu between tests.
