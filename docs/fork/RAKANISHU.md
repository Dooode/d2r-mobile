# D2R-Rakanishu: what we reuse

[D2R-Rakanishu](https://github.com/N1v0k/D2R-Rakanishu) is another Android fork of the same project. Compared on 2026-12-30: its version 1.1.0 (2026-11-26, commit `b61dc1439c88`) with the upstream version it started from (2.3.4) and with our `android/pr-349`.

**Read, not run.** Nothing was built or measured. Its comments were removed, and its changes come as three large commits, so single changes can't be merged with Git. They have to be carried over by hand.

## Result

1. **Speed: nothing to take.** Our build is ahead.
2. **Building on the device: port it,** without the decryption.
3. **Graphics drivers: port the loading, checks and crash guard.**
4. **It pointed us to faults that our app still has.** The first plan now is to fix those.
5. **Launcher and second screen: no finished screens to reuse.** Controller navigation and item pictures, yes. Cutscenes, vibration strength and the orange trees: nothing.

## Speed

Rakanishu started from 2.3.4. It lacks the speed work upstream added afterwards: pull requests 334 to 336 and 338 to 344 (pipelines built in the background, less work per draw, shaders prepared in advance, smaller images in shared memory, steadier frame times, faster touch and sound). We have all of it, plus what we merged ourselves.

| Its change | For us |
|---|---|
| Adreno rules by device ID, inlining for more models, retry of skipped pipelines | Have it, from upstream. Ours is newer: 722 is known and its dispatch guard is on |
| Frame rate limit, frame rate display, screen frame rate request | Have a limit, from pull request 349 |
| 3D quality slider that takes effect at once | Have three levels and the automatic control |
| Output resolution slider, 720 lines up to the screen's own | Not a speed-up, but an option. Our output is 1600×900. Fewer lines could help the Duo; the 3D part already has its own scale. Measure before building anything |
| Paused game stops its waiting threads after 10 s in the background | Saves battery, not time. Optional, later |
| Shader translation | Ours is newer. Theirs lacks the fix for upstream issue 215 |

## What goes where

| Piece | Verdict | Plan |
|---|---|---|
| Pack builder: shader translation in one process, Python for Android, steps, journal, progress, install | port, adapt to both game versions | [on-device-build.md](plans/on-device-build.md) |
| `.nsp` reading with `prod.keys` | leave | decided |
| Driver loading, ZIP and file checks, crash guard, their tests | port, stricter guard | [drivers.md](plans/drivers.md) |
| Save when leaving the app, sound after coming back, log size | fix ours after their model | [save-and-sound.md](plans/save-and-sound.md) |
| Save import: check before changing anything, journal, record per stash, names without regard to case | port into our `SaveTransfer.java`, don't replace it | [launch-screens.md](plans/launch-screens.md) |
| `PadNav`, `MenuFocus`, `PadLegend`: controller navigation for Android views | copy, add the second screen | [launch-screens.md](plans/launch-screens.md) |
| `ExitLog`: why Android ended the app last time | copy | [drivers.md](plans/drivers.md) |
| `gen_inv_pics.py`: item pictures by the game's own list | copy | [companion.md](plans/companion.md) |
| `gameport.py`: finds what moved in a new game version | idea, for the next game update | – |

**Not planned:** its game extras (looks, combat simulation, monster book, gear search, achievements, splash damage, shrine stacking and more). Most reach into game memory at fixed 1.0.35 addresses.

## Rules for taking code

- **Only 1.0.35.** Java, Python and code without game addresses can move as is. Every game address must be translated back to 1.0.34, wrapped in `DA()`, and tested on both versions.
- **Credit.** It is MIT, but its license file names only jhaizhou. Name N1v0k and the version in every file we take, and in the notices.
- **Its third-party parts keep their licenses:** libadrenotools and linkernsbypass (BSD-2), Python and its packages, FriBiDi (LGPL-2.1+, with obligations at every release).
- **Take its tests along,** and check each piece again: we found gaps in the crash guard, in the journal and in the build cache.
