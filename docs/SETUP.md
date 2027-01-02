<!-- The words in bold are the app's own, from dm/i18n/android_text.tsv. What to look at with every release: docs/fork/PUSHING.md, "Every release" -->

# Setup guide

From your own copy of the game to the first town, on the handheld alone.

- [What you need](#what-you-need)
- [Install and build](#install-and-build)
- [Build on a computer instead](#build-on-a-computer-instead)
- [Graphics driver](#graphics-driver)
- [Saves](#saves)
- [Updates](#updates)
- [When something goes wrong](#when-something-goes-wrong)

## What you need

- A device with a 64-bit ARM processor, Android 12 or later and Vulkan 1.1
- About 10 GB of free space for both folders and what the app builds. Leaving out the cutscenes saves 1.2 to 2.1 GB of it later
- Your own Nintendo Switch version of the game with the Reign of the Warlock expansion, version **1.0.34** or **1.0.35**, extracted to two folders. [How to get them from your console](GAME_FILES.md)

| Folder | What has to be in it |
|---|---|
| `ExeFS` | `main` and `sdk` |
| `RomFS/data` | the [18 archives](GAME_FILES.md#the-game-resource-folder-that-goes-on-the-phone), `build_manifest.psv` and `.build.config` |

Computers often hide `.build.config`, because its name starts with a dot. Make sure it is copied too.

## Install and build

1. On the handheld, create the folder `Download/Diablo 2 Mobile`, on internal storage or on the SD card. Copy `ExeFS` and `RomFS` into it.
2. Download the APK from the [releases page](../../../releases/latest) and open it. Android may ask you to allow installing unknown apps.
3. Open the app. Choose **Get Game Files**, and **Choose Folder** under **Nintendo Switch Files**. The app asks for access to your storage first: choose **Continue**, allow it on Android's page, and go back to the app.
4. The app finds the folder in `Download` by itself and checks it. If your folder is somewhere else, show it in the window that opens.
5. Connect the charger and choose **Build Game Files**. It takes several minutes, 7 on the AYN Thor Max. The app pauses by itself when the device gets hot, and continues where it was after a stop.
6. When it says **Game Files Ready**, press Play.

Keep `RomFS`: the game reads from it while you play.

**Short of space?** The app needs only the files in the table above, and no others from `RomFS`. That way about 7 GB are enough. Customize → **Cutscenes** → **Leave Out** deletes the story films from the game files on this device. To get them back, you have to copy the game data again.

## Build on a computer instead

It gives the same result, and needs a Mac, or a Windows or Linux computer with a few tools. [The guide for computers](ANDROID.md) describes it up to the finished folder `android`. Then copy two folders to `Download/Diablo 2 Mobile`: `android`, and `data` from your `RomFS`.

## Graphics driver

Android devices with an Adreno chip can use [Turnip](https://docs.mesa3d.org/drivers/freedreno.html), an open-source driver, instead of the one they came with. It can be faster or correct errors in the picture. It can also be worse, so start with your device's own.

1. Download a Turnip driver for your chip, as a ZIP file. Only use sources you trust: a driver runs with all the rights of the app.
2. In the app, open Customize → **Graphics Driver** → **Change**, then **Add ZIP File**. It is in use from the next start.
3. To go back, choose **This Device's Own Driver** on the same page.

Up to four drivers can be there side by side. If one can't be loaded or crashes at the start, the app uses the device's own and tells you. It can't notice wrong colors or missing things: if the picture looks wrong, go back or try another version.

| Device | Chip | Works | Doesn't |
|---|---|---|---|
| AYN Thor Max | Adreno 740 | 26.0.0 R8: 7% less work for the graphics chip, 16% less for the processor than with its own, measured in camp | 27.0.0-R2: wrong colors |
| Retroid Pocket Duo | Adreno 722 | none so far; its own driver is right | Duo v5.1: black areas in the camp and outside. TurnipZ 0.5.0: scrambled picture |
| AYN Odin 3 Max | Adreno 830 | Gen8 V41: 60 fps, nothing wrong in about 11 minutes of play. Not compared with its own driver | |

Tried another one? [Tell us](../../../issues/new/choose) the device, the driver's version and what you saw.

## Saves

Leaving the app saves the game: Home, recent apps or screen off.

- **Export:** Customize → **Export Saves** puts all characters and the shared stash into one ZIP file, in the folder `Saves export` beside your game files.
- **Import:** put that ZIP file, a character's folder or the save folder from a PC into `Saves import`, then choose Customize → **Import Saves**. New characters are added. Those already on the device stay as they are.

**Uninstalling the app deletes its saves.** Export them first, and copy the ZIP file to another device.

## Updates

When there is a new version, the start screen says so. **What's New** shows what changed and whether the game files have to be built again. Nothing is downloaded until you choose **Update**.

1. **Before the first update** Android wants two switches turned on. **Install** is needed. **Reopen** is optional: with it the app opens again by itself after the update, without it you open it yourself. If Android calls **Reopen** a restricted setting: Android's Settings → Apps → D2R Mobile → the menu with three dots → **Allow restricted settings**.
2. The app saves a copy of all characters in `Saves export`, downloads the new version, checks it and installs it. You can stop at any time; it continues later where it stopped.
3. Your saves, settings and graphics drivers stay. If the game files have to be built again, the app offers it.

**Later** asks again at the next start, **Skip This Version** only when the version after it is out. Under Customize → **Updates** you can look by hand, or turn off **Check at Every Start**. Then the app never goes online by itself.

**By hand:** install the new APK from the [download page](../../../releases/latest) over the old one.

## When something goes wrong

| The app says | What to do |
|---|---|
| **Game files not found** | Is the SD card inserted? Was the folder moved or renamed? |
| **Game files are incomplete** | Choose **Show Details**. It names what is missing; copy that again |
| **.build.config is missing** | Your computer hid the file. Copy it into `RomFS/data` |
| **Not supported. The app needs 1.0.34 or 1.0.35.** | Use the game files of one of these versions |
| **Game files don't match** | They come from two versions of the game. Copy both folders from the same one |
| **Game files need an update** | Build them again. Your saves stay |
| **Building Stopped** | The reason is below it. **Try Again** continues where possible |
| **The connection was lost.** | **Try Again** continues the download where it stopped |
| **Android didn't install the update.** | **Try Again** shows the two switches. Or install the new version by hand |
| **The added driver didn't work** | You can play with the device's own. **Change Driver** opens the list |

Something else? In the game, open the pause menu and choose **Share Diagnostics**. Attach the file to a [report](../../../issues/new/choose). It holds no saves, account or location, but it does have the names of your characters. Look it over before you post it. Please never post game files, keys or links to them.
