# Updating from inside the app

**State, 2027-01-01:** planned by the owner for the release after the first one on GitHub. Checked on paper and with a small test app in emulators and on the Odin 3 Max, nothing of it is in the game's app. **The screens are drawn and approved by the owner.** Next: the test app on the Duo and the Thor.

**Wanted by the owner:** nobody should have to visit GitHub for a new version. At every launch the app looks whether there is a new release. If there is, it suggests the update right there, installs it, and starts again by itself when it is done.

**Verdict:** possible. It worked in emulators with Android 13 and 16 and on the Odin 3 Max with its own Android 15; the Duo and the Thor are still to be tried. The player has to allow two things once: installing apps, and for the restart by itself also "display over other apps". Without the second one the update works too, but ends on the home screen with a notification to tap.

## What was tried

A test app of 12 KB that replaces itself with a newer version, in emulators with plain Android 13 (the Thor's) and Android 16 (the Duo's), 2027-01-01, and on the Odin 3 Max with AYN's own Android 15 the same day. All three behaved the same; the third row was not tried on the Odin:

| The player has allowed | Update | Restart |
|---|---|---|
| nothing | Android asks, and sends the player to its settings | – |
| installing apps | **without a question** | **blocked by Android.** The home screen is there |
| installing apps, the result of the installation is meant to open the app | without a question | blocked |
| installing apps, and display over other apps | without a question | **yes, by itself, within a second of the installation** |

- **Two updates within about 30 seconds:** Android asks for the second one. Nobody will see that, except in tests.
- **Without the second permission the notification works:** it comes up by itself after the update, and a tap on it opens the app. Android asks once whether the app may show notifications.
- **On the Odin the notification did not come up,** because Do Not Disturb is on there. Android had it (importance high), but the player sees only the home screen, and a launcher in full screen hides the status bar too. So without the second permission the app says **"The app closes now. Open it again afterwards."** The notification is an extra. Decided by the owner the same day.
- **On the Odin the restart came 0.2 seconds after the installation,** twice out of two.
- **Android's pages on the Odin** have the same two names and the same build as plain Android. Its list for the second permission is long and sorted by name.
- **Not tried:** the Duo's and the Thor's own Android, an app of 44 MB, a tap on the notification on the Odin. Nothing is known yet about Google Play Protect.

## How it can work

1. **Look.** At every launch the start screen asks GitHub for one small file, `releases/latest/download/update.json`. It doesn't wait for the answer: Play works at once. No connection, no answer, a broken file: nothing is shown.
2. **Compare.** `update.json` names the version, the size and SHA-256 of the APK, the code of the game files it needs, and what is new in each language. The release script writes it. This way the app can say **before** the update whether the game files have to be built again, which takes minutes.
3. **Suggest.** See [the screens](#the-screens).
4. **Back up.** All saves go into a ZIP first, with the export that exists. An update keeps the saves anyway; this is for the day something goes wrong.
5. **Load** into the app's own folder, with progress. It can be stopped, and goes on after a break.
6. **Check** before Android gets it: size, SHA-256, our application ID, a higher version, the same signing key.
7. **Install** with Android's `PackageInstaller`, `USER_ACTION_NOT_REQUIRED`. The app ends here, Android stops it.
8. **Start again.** Android tells the new version that it replaced the old one (`MY_PACKAGE_REPLACED`). With the permission it opens the start screen, without it a notification: "Update finished. Tap to play."

**New permissions:** `INTERNET`, `REQUEST_INSTALL_PACKAGES`, `UPDATE_PACKAGES_WITHOUT_USER_ACTION`, `SYSTEM_ALERT_WINDOW`, `POST_NOTIFICATIONS`. Today the app has no network permission at all.

## The screens

Drawn in [update-v2.html](../drafts/update-v2.html), **approved by the owner 2027-01-01.** Version 2 differs from version 1 only in what it says to players who don't allow the restart. In the look of the launch screens, for one screen and two, touch and controller, in all five languages. Every row answers a question that was open.

| # | Screen | Decided |
|---|---|---|
| 1 | **Start, with a new version** | One line: "Diablo 2 Mobile 1.1 is here", with the button What's New. Play stays the first button and keeps the focus. Nothing waits for the answer from GitHub and nothing moves when it comes. An important update, for example for lost saves, is orange and can't be skipped |
| 2 | **What's New** | Three to five lines, then what happens to the game files and the characters, and the size. Update, Later, Skip This Version. **Later needs no timer:** it goes back, and the line is there at the next start too. Skip This Version removes the line until the version after |
| 3 | **Before the first update** | Both of Android's switches on one page, once. The second one is optional. The pictures of the switches have no words, so they fit every language and every device |
| 4 | **Updating** | A plain bar with three steps: copy of the characters, download, check and install. The gate stays the sign for the game itself. Stop works until Android installs |
| 5 | **After it** | No page of its own: the start screen with "Updated to 1.1", once. If the game files have to be built again, Build Game Files is there and Play waits |
| 6 | **Problems:** connection lost, no space, Android refused, wrong file | What happened, "Version 1.0 still works", Try Again. No answer from GitHub at the start is no problem: nothing is shown |
| 7 | **The game's main menu** | **Leave it out.** Every launch begins with the start screen, and a line there changes the game files, so that everybody has to build them again. The original has one on iPhones (`dm/host/dm_update.c`) |
| 8 | **Customize → Updates** | Customize is full, so Updates is a button beside Back with its own page: the version, Check Now, checking at every start (on at first), and the second switch |

**Found while drawing:**

- **The app's version and the game's version get mixed up.** The start screen already says "Version 1.0.35", which is the game. So the line for an update always says Diablo 2 Mobile.
- **Two kinds of players can't build the game files again just like that:** those whose Nintendo Switch files are no longer on the device, and those who built them on a computer. What's New tells them before the update, and the focus is on Later.
- **For the second switch Android shows a list of all apps,** and the player has to find the game in it. An app can't change that since Android 11 ([Google](https://developer.android.com/about/versions/11/privacy/permissions#system-alert-window-changes)).
- **The names of Android's switches** in the five languages are still to be compared with the devices.

Checked on a computer: 720 combinations of screen, situation, device and language, with nothing cut off or overlapping; the way through an update by controller only and by touch.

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

1. ~~HTML draft of the screens~~, drawn and approved 2027-01-01.
2. **The same small test app on the Duo and the Thor,** with the owner's OK for each. ~~Odin~~, done 2027-01-01. Does their Android restart it as the emulator did? **If one doesn't, the notification is the way there.**
3. **Does the game stay offline** with the permission? Before anything else is built.
4. The release script writes `update.json`; the rules for comparing, skipping and asking again, with tests on a computer.
5. Loading, checking, installing, starting again. Then the screens.
6. From an older test version to a newer one on all three devices.

## Tests

- On a computer: older, same and newer version; a broken or missing file; another key; a wrong SHA-256; a break in the middle; game files that do and don't fit; Later and Skip.
- On each device: an update with and without each of the two permissions, by touch and by controller only. Characters, settings, graphics drivers and built game files are still there. Without a connection the start is as fast as today.
- Once from the real GitHub page, with a pre-release that only a test version looks for.
