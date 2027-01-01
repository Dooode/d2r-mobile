# Continue this project from any computer

Start here. This page says where things are, what you need, and what comes next.

| Question | Page |
|---|---|
| What is planned, in which order, and what is the state? | [ROADMAP.md](ROADMAP.md), with one plan per update in [plans/](plans/) |
| What did we change compared with the original? | [CHANGES.md](CHANGES.md) |
| Which extras are there, who built them, and why are they off? | [FEATURES.md](FEATURES.md) |
| Which upstream pull requests did we take or refuse, and why? | [PR-TRIAGE.md](PR-TRIAGE.md) |
| How do we make it faster? | [SPEED-PLAN.md](SPEED-PLAN.md) |
| What do we reuse from the sister project D2R-Rakanishu? | [RAKANISHU.md](RAKANISHU.md) |
| How does a change get to GitHub? | [PUSHING.md](PUSHING.md) |
| How will the screens look? | [drafts/](drafts/), every version is kept |
| What does the GitHub page say, and what is missing for the first release? | [plans/github-page.md](plans/github-page.md), with links to the page and the setup guide |
| What has to be done with every release? | [PUSHING.md](PUSHING.md#every-release) |
| Rules that must not be broken | [CLAUDE.md](../../CLAUDE.md) |

## What you need

**Not in the repository, and never to be added:** your game files, made from your own copy ([GAME_FILES.md](../GAME_FILES.md)), and anything built from them.

Versions on the Mac where the current app and packs were built:

| Tool | Version | Install on a Mac |
|---|---|---|
| JDK | 17 | `brew install openjdk@17` |
| Android SDK, build tools, CMake | 36, 36.0.0, 3.31.6 | `sdkmanager 'platforms;android-36' 'build-tools;36.0.0' 'cmake;3.31.6' platform-tools` |
| Android NDK | 29.0.14206865 | `sdkmanager 'ndk;29.0.14206865'` |
| Gradle | 9.8.1 | unpack to `$DM_ROOT/tools/gradle-9.8.1` |
| Python | 3.12 | `brew install python@3.12` |
| Pillow, numpy, lz4, capstone, unicorn | 13.0.0, 2.5.5, 4.4.5, 5.0.9, 2.1.4 | `pip install` into `$DM_ROOT/build/cache/dm/venv` |
| .NET SDK | 11.0.101 (10 is what the project names) | `brew install dotnet` |
| SPIRV-Tools, shaderc | 2026.5, 2026.5-rc1 | `brew install spirv-tools shaderc` |
| Vulkan headers, clang | any recent | `brew install vulkan-headers`, `xcode-select --install` |

Disk: 9 GB for the files of one game version, 3 GB for tools and caches, 0.7 GB per pack. The scripts have only run on a Mac. On Linux, `dm/android/docker/` builds the app; the rest is untested there.

## Set up a new computer

1. Clone the repository onto a disk formatted for that computer. On exFAT, Git breaks.
2. Put the game files where [GAME_FILES.md](../GAME_FILES.md) says, below `~/dm-work`. For a second game version use a second workspace, for example `DM_ROOT=~/dm-work-1035`.
3. `source scripts/env.sh && dm_env_missing` lists what is missing, with the command to install it.
4. Start from the branch that [ROADMAP.md](ROADMAP.md) names. `scripts/check.sh` runs every test, in about a minute. A SKIP line names what could not be checked.
5. Read [ROADMAP.md](ROADMAP.md), pick the next update, and work on a branch `android/<topic>`.

## The app and game files for testing

The project folder outside the repository always holds one app and the packs that fit it:

```
apk/D2R-Dev.apk                       the app
apk/LATEST.txt                        commit, date, checksum, what was tested
apk/previous/                         the one before
import-pack/game-1.0.34/android       pack for each game version
import-pack/game-1.0.35/android
next/                                 app and packs waiting for a device test
drafts/                               screen drafts with the game's art, and pictures of them
```

Do they fit each other, and the current source?

```bash
python3 scripts/test_build.py status <project folder>
```

After a change has run on a device, replace the app. The script refuses one that no pack fits:

```bash
python3 scripts/test_build.py save <project folder> "<device: what was tested, result>"
```

When a change needs new packs, build both, then save:

```bash
python3 dm/tools/d2rm_android.py $DM_ROOT/data/switch/3.3.94012/Update <output folder>
```

A pack for the wrong game version closes the game at once, without a message. Which version a device has: `build-name` in `data/.build.config`, 94012 for 1.0.34 and 95035 for 1.0.35.
