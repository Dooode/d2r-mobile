# Updating from inside the app

**State, 2027-01-01:** planned by the owner for the release after the first one on GitHub. Checked on paper and with a small test app in an emulator, nothing of it is in the game's app. **Next: an HTML draft of the screens, approved by the owner before any code.**

**Wanted by the owner:** nobody should have to visit GitHub for a new version. At every launch the app looks whether there is a new release. If there is, it suggests the update right there, installs it, and starts again by itself when it is done.

**Verdict:** possible. It worked in emulators with Android 13 and 16; the three devices themselves are still to be tried. The player has to allow two things once: installing apps, and for the restart by itself also "display over other apps". Without the second one the update works too, but ends on the home screen with a notification to tap.

## What was tried

A test app of 12 KB that replaces itself with a newer version, in emulators with plain Android 13 (the Thor's) and Android 16 (the Duo's), 2027-01-01. Both behaved the same:

| The player has allowed | Update | Restart |
|---|---|---|
| nothing | Android asks, and sends the player to its settings | – |
| installing apps | **without a question** | **blocked by Android.** The home screen is there |
| installing apps, the result of the installation is meant to open the app | without a question | blocked |
| installing apps, and display over other apps | without a question | **yes, by itself, within a second of the installation** |

- **Two updates within about 30 seconds:** Android asks for the second one. Nobody will see that, except in tests.
- **Not tried:** AYN's and Retroid's own Android, Android 15 (the Odin's), an app of 46 MB, Google Play Protect, the notification.

## How it can work

1. **Look.** At every launch the start screen asks GitHub for one small file, `releases/latest/download/update.json`. It doesn't wait for the answer: Play works at once. No connection, no answer, a broken file: nothing is shown.
2. **Compare.** `update.json` names the version, the size and SHA-256 of the APK, the code of the game files it needs, and what is new in each language. The release script writes it. This way the app can say **before** the update whether the game files have to be built again, which takes minutes.
3. **Suggest.** See [the screens](#the-screens-to-draw).
4. **Back up.** All saves go into a ZIP first, with the export that exists. An update keeps the saves anyway; this is for the day something goes wrong.
5. **Load** into the app's own folder, with progress. It can be stopped, and goes on after a break.
6. **Check** before Android gets it: size, SHA-256, our application ID, a higher version, the same signing key.
7. **Install** with Android's `PackageInstaller`, `USER_ACTION_NOT_REQUIRED`. The app ends here, Android stops it.
8. **Start again.** Android tells the new version that it replaced the old one (`MY_PACKAGE_REPLACED`). With the permission it opens the start screen, without it a notification: "Update finished. Tap to play."

**New permissions:** `INTERNET`, `REQUEST_INSTALL_PACKAGES`, `UPDATE_PACKAGES_WITHOUT_USER_ACTION`, `SYSTEM_ALERT_WINDOW`, `POST_NOTIFICATIONS`. Today the app has no network permission at all.

## The screens to draw

In HTML first, in the look of the launch screens: one screen and two screens, touch and controller, and the longest texts of all five languages.

| # | Screen | To decide with it |
|---|---|---|
| 1 | **Start, with a new version.** Play stays the first button, the update is beside it | How loud is it? Also for an update that fixes lost saves? |
| 2 | **What is new:** a few lines, the size, and "The game files have to be built again, about 7 minutes" when that is so. Update, Later, Skip This Version | When does Later ask again? |
| 3 | **Before the first update:** why Android will ask for two things, with a picture of each switch | Ask for both at once, or for the restart only after the first update? |
| 4 | **Loading and installing:** progress, Stop, then "The app closes and comes back by itself" | The game's gate again, or a plain bar? |
| 5 | **After it:** "Updated to 1.1", what is new, and Build Game Files if needed | |
| 6 | **When it fails:** connection lost, no space, Android refused, the file is wrong. The old version always still works | |
| 7 | **In the game's main menu:** one quiet line. The original project has one on iPhones (`dm/host/dm_update.c`), with its own places in the game files | Is it needed, when every launch begins with the start screen? |
| 8 | **Customize → Updates:** the version, Look Now, and a switch for looking at every launch | On at first, as the owner wants it |

**Never during play.** No window, no sound, no download while a character is in a world.

## Challenges

- **The first release can't do it yet.** Its players have to install the second one by hand, once. The page should say so then.
- **The signing key and the application ID of the first release are final.** Android takes an update only with the same key and the same ID. It is also the protection: whoever takes over the GitHub account, but not the key, can't put another app on anyone's device. So the key is never on GitHub.
- **Google's developer verification, in 2027 worldwide.** From then on, a device with Google's certificate neither installs **nor updates** an app whose developer isn't registered, unless its owner has switched on a special mode, which takes a day. Sideloaded apps aren't affected yet. Registering takes an identity check and 25 dollars; a free account without one is for 50 devices at most ([Google's answers](https://developer.android.com/developer-verification/guides/faq)). It concerns the first release too, so it is on [its list](github-page.md#before-the-first-release).
- **The game has to stay offline.** With `INTERNET` the whole app may use the network, not only the part that looks for updates. `hle_net.c` refuses every connection of the game; prove that it still does. The check planned in [intro-and-cutscenes.md](intro-and-cutscenes.md#tests), no `INTERNET` at all, becomes: no network code outside the update's own files.
- **"No internet connection" on the front page is then no longer true.** Say what happens instead: the game never goes online, the app asks GitHub for a new version, and that can be switched off. GitHub sees the address of the connection, as with every website. The app sends nothing else.
- **The release with the pictures, `assets`, must be marked as a pre-release.** Otherwise GitHub may take it for the latest one, and the app would look for the update there. So would the Download link on the front page.
- **A release can lack its APK.** The original's v2.3.9 has none. Then there is nothing to suggest.
- **Android raises its demands.** To install without a question, the app's target version has to follow: today's 36 is enough up to Android 17 at least. If Android asks anyway, its window comes up, and the update still works.

## Steps

1. **HTML draft** of the screens above. The owner approves it.
2. **The same small test app on the Thor, the Duo and the Odin,** with the owner's OK for each. Does their Android restart it as the emulator did? **If one doesn't, the notification is the way there.**
3. **Does the game stay offline** with the permission? Before anything else is built.
4. The release script writes `update.json`; the rules for comparing, skipping and asking again, with tests on a computer.
5. Loading, checking, installing, starting again. Then the screens.
6. From an older test version to a newer one on all three devices.

## Tests

- On a computer: older, same and newer version; a broken or missing file; another key; a wrong SHA-256; a break in the middle; game files that do and don't fit; Later and Skip.
- On each device: an update with and without each of the two permissions, by touch and by controller only. Characters, settings, graphics drivers and built game files are still there. Without a connection the start is as fast as today.
- Once from the real GitHub page, with a pre-release that only a test version looks for.
