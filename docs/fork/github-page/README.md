<!--
  Front page of the fork. It replaces /README.md on the day of the first release, so its links start from there.

  BEFORE PUBLISHING. Every line below has to be true on that day, on the AYN Thor Max, the Retroid Pocket Duo
  and the AYN Odin 3 Max. Otherwise take the sentence out.

  [ ] Graphics driver: adding, using, removing and going back to the device's own works on all three.
      Fill in the Turnip column. No "TBD" may be left on this page and in docs/SETUP.md
  [ ] Building game files on the device: done once by the app itself on each device. Until then it ran only in an emulator
  [ ] "The classic game": compared side by side with a PC or Switch (docs/fork/plans/classic-by-default.md)
  [ ] SD card: played from one
  [ ] The Odin has one screen: launch screens and game checked there. Fill in its frame rate
  [ ] Installs beside d2r-mobile: the release has its own application ID (docs/fork/PUSHING.md, Releases)
  [ ] Pictures: upload them to a release named "assets", like the original project. They show the game, so they
      never go into the repository. Names: two-screens.jpg, touch.jpg, graphics-driver.jpg
  [ ] SETUP.md from this folder moves to docs/SETUP.md
  [ ] The original front page moves to docs/UPSTREAM.md, so that iPhone, Mac and HarmonyOS readers still find it.
      LEGACY_DEVICES.md, MAC.md and OLDER_SYSTEMS.md link to its list of devices. README.es.md and README.zh-CN.md
      describe the original too: link them from there
  [ ] The form for problems (.github/ISSUE_TEMPLATE/problem.yml) opens, and its link to docs/SETUP.md on main works.
      Issues are off in a new fork: Settings, General, Features, Issues
  [ ] Keep the heading "Get started": the button Open Guide in the app leads to it

  Then delete this comment.
-->

# D2R Mobile for Android handhelds

**Diablo II: Resurrected, running natively on your handheld. With a live map and your belt on the second screen, if it has one.**

[**Download**](../../releases/latest) · [Setup guide](docs/SETUP.md) · [Report a problem](../../issues/new/choose)

<p align="center">
  <img src="https://github.com/Dooode/d2r-mobile/releases/download/assets/two-screens.jpg" width="70%" alt="The Rogue Encampment on the upper screen; the map, four belt slots and Town Portal on the lower one">
</p>

The game's own code runs directly on your device's processor. No emulator, no streaming, no account, no internet connection. This is a fork of [d2r-mobile by jhaizhou-ops](https://github.com/jhaizhou-ops/d2r-mobile), made for Android handhelds.

> **Bring your own game.** There are no game files here and no links to any. You need your own copy of the Nintendo Switch version with the Reign of the Warlock expansion, version 1.0.34 or 1.0.35.

## What you get

- **The classic game.** You start with the original rules. Every extra is off until you turn it on.
- **A second screen.** The map follows you, with your belt, ammunition and Town Portal below it. Tap a potion to drink it. Tap the map to enlarge it.
- **Your choice of graphics driver.** Use the driver that came with your device, or add a Turnip driver from a ZIP file. If it can't be loaded or crashes at the start, the app goes back to the device's own.
- **Setup on the handheld.** The app finds your game files on internal storage or an SD card, checks them and builds what it needs.
- **Touch and controller.** Change between them at any time.
- **Saves that move with you.** Leaving the app saves the game. Export all characters as one ZIP file and import them on another device.

<p align="center">
  <img src="https://github.com/Dooode/d2r-mobile/releases/download/assets/touch.jpg" width="49%" alt="Touch controls: skill buttons on the right, the belt at the bottom">
  <img src="https://github.com/Dooode/d2r-mobile/releases/download/assets/graphics-driver.jpg" width="49%" alt="The page Graphics Driver with the device's own driver and an added Turnip driver">
</p>

## Devices

| Tested on | Screens | Frame rate | Turnip driver that works |
|---|---|---|---|
| **AYN Thor Max** | 2 | 60 fps | 26.0.0 R8 |
| **Retroid Pocket Duo** | 2 | 50 to 57 fps in camp | TBD |
| **AYN Odin 3 Max** | 1 | TBD | TBD |

Other devices may work too. They need a 64-bit ARM processor, Android 12 or later, Vulkan 1.1 and about 7 GB of free space.

## Get started

1. **Get your game files** from your own console: the folders `ExeFS` and `RomFS`. [Here is how](docs/GAME_FILES.md).
2. **Copy both folders** to `Download/Diablo 2 Mobile` on the device or its SD card.
3. **Install the app** from the [download page](../../releases/latest), open it and allow file access.
4. **Choose Build Game Files.** It takes several minutes, and only some updates need it again. Then press Play.

The [setup guide](docs/SETUP.md) has the details, and also shows how to build the files on a computer.

## Extras, if you want them

Contributors have added Greater Rifts, Boss Rush, automatic potions, a loot filter, free Town Portals and more. You find it all under **Options → Custom**. One thing always differs from the original: the stash is larger.

[Every extra, and who built it](docs/fork/FEATURES.md)

## Questions and known problems

**Are my saves safe?** Updates keep them. **Uninstalling the app deletes them**, so export them first under Customize → Export Saves.

**Can I bring saves from d2r-mobile or a PC?** Yes. Importing adds characters and never replaces one. This app installs beside d2r-mobile and leaves its saves alone.

**Which graphics driver should I use?** Start with your device's own. Try Turnip if you see errors in the picture or want more headroom. Versions differ a lot: on the Thor Max, 26.0.0 R8 works well and 27.0.0-R2 shows wrong colors. [More about drivers](docs/SETUP.md#graphics-driver)

**Does it get hot?** It can, in long fights. Turn the fan up, or set Framerate Cap to 40 or 30.

**Can I play online?** No. There is no multiplayer.

## Take part

**Found a problem?** Choose Share Diagnostics in the pause menu and attach the file to your [report](../../issues/new/choose). Please never post game files, keys or links to them.

**Want to help or build it yourself?** Start with the [guide for contributors](docs/fork/README.md). What changed so far is in the [change log](docs/fork/CHANGES.md).

**Made with AI.** Most of this fork's code and documentation was written with AI assistants, mainly Claude. A person decides what gets built, tests it on real devices and answers for the result.

## Credits and legal

The engine, the touch controls and most extras: [jhaizhou-ops](https://github.com/jhaizhou-ops/d2r-mobile) and contributors. Android version: [yyan160](https://github.com/yyan160), on graphics work by [biglawine](https://github.com/biglawine). Parts of the driver loader and the builder: [D2R-Rakanishu](https://github.com/N1v0k/D2R-Rakanishu) by N1v0k and [libadrenotools](https://github.com/bylaws/libadrenotools) by Billy Laws. Idea for the second screen: [Peanuts Native](https://github.com/igawa6/peanuts-native). Everyone else is named in the [change log](docs/fork/CHANGES.md).

[MIT License](LICENSE). Third-party code keeps [its own licenses](docs/DEPENDENCIES.md).

This is a fan project, not affiliated with or endorsed by Blizzard Entertainment or Nintendo. Diablo and Blizzard Entertainment are trademarks of Blizzard Entertainment, Inc. Nintendo Switch is a trademark of Nintendo.
