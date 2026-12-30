<!--
  Proposal for the front page of the fork. It replaces /README.md when everything it promises works.
  Before publishing: delete every line whose update has not passed its tests, add the pictures, check the links.
  Each promise names its update from docs/fork/ROADMAP.md in a comment.
-->

# D2R Mobile for Android handhelds

**Diablo II: Resurrected, running natively on your Android handheld. On two screens, if you have them.**

The game's own code runs directly on your device's processor, with graphics on Vulkan. No emulator, no streaming, no account, no internet connection. Bring your own copy of the game, and play it from the first town to the endgame.

<!-- picture: the game on the top screen of a Thor, the companion below -->

> **No game files here.** This project contains none, links to none and never will. You need your own copy of the Nintendo Switch version with the Reign of the Warlock expansion, version 1.0.34 or 1.0.35.

Built on [**d2r-mobile by jhaizhou-ops**](https://github.com/jhaizhou-ops/d2r-mobile). The engine, the touch controls and the endgame modes come from that project and its contributors. We took it to Android handhelds.

## What is different here

**A second screen that earns its place.** <!-- update: companion --> On the AYN Thor and the Retroid Pocket Duo, the live map, your belt, your arrows and a town portal move to the second screen. Tap a potion to drink it. Tap the map to fill the screen.

**Your choice of graphics driver.** <!-- update: drivers --> Use the driver that came with your device, or load a Turnip driver from a ZIP file. If it doesn't work, the game goes back to the system driver on its own.

**Set up on the device.** <!-- update: launch screens --> Pick your game folder on internal storage or an SD card, by touch or controller. Export and import your saves with one tap.

**No computer needed.** <!-- update: on-device build --> The app turns your own game files into what it needs, right on the handheld.

**Options that make sense.** <!-- update: Custom tab --> Everything that differs from the original game has its own switch, in the game's own menu. Play it enhanced, or exactly as it was.

**Closer to the original.** <!-- update: intro and cutscenes --> The logos, the title screen and the cutscenes between acts are back. The online check is not.

**Better by contribution.** Vibration you can feel and adjust, touches that don't get lost, safer save transfers, fixes for the Adreno 722: ideas and code from players and contributors. [Everyone's work is in the change log](docs/fork/CHANGES.md).

## Get started

You need an ARM64 device with Android 12 or later, Vulkan 1.1 and about 7 GB of free space. Developed and tested on the AYN Thor Max and the Retroid Pocket Duo.

1. Install the APK from the [releases page](../../releases).
2. Prepare your game files: [how to get them from your own console](docs/GAME_FILES.md), then [how to build them for Android](docs/ANDROID.md).
3. Copy them to `Download/Diablo 2 Mobile` on the device or its SD card.
4. Open the app, choose the folder, and press Play.

This app installs beside the original d2r-mobile and doesn't touch its saves. <!-- true only with its own application ID, see docs/fork/PUSHING.md, Releases -->

## Made with AI

Most of this fork's code and documentation was written with AI assistants, mainly Claude, under human direction. A person decides what gets built, tests it on real devices and answers for the result. If you find a mistake, please [open an issue](../../issues).

## Take part

Ideas, bug reports and pull requests are welcome. Start with [docs/fork/README.md](docs/fork/README.md): it has the build tools, the plans and the rules. Please never post game files, keys or links to them.

## Credits and license

[MIT License](LICENSE), like the original. Thanks to [jhaizhou-ops](https://github.com/jhaizhou-ops/d2r-mobile) and all its contributors; to [yyan160](https://github.com/yyan160), [moongrant](https://github.com/moongrant) and [biglawine](https://github.com/biglawine), whose fixes this fork includes; to [Peanuts Native](https://github.com/igawa6/peanuts-native) for showing what a second screen can do; and to [D2R-Rakanishu](https://github.com/N1v0k/D2R-Rakanishu) for the first build on a phone. <!-- keep the last two only if we used them -->

Diablo and Blizzard Entertainment are trademarks of Blizzard Entertainment, Inc. Nintendo Switch is a trademark of Nintendo. This is a fan project, not affiliated with or endorsed by either.
