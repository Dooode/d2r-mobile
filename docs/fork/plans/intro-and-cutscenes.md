# Intro and cutscenes

**Wanted:** the original first start (logos, title screen with "Press A") and the cutscenes between acts. **Not wanted:** the server check after A. The game stays fully offline.

**Verdict:** all possible, and small. Do the cutscenes first: without a video decoder each logo is a 0.1 second blank.

## State

Everything is built. Steps 1 to 3 need no new pack. Steps 4 to 6 **need new game files**, the same ones as the sharp pictures (2026-12-31). `dm/PRODUCT` is unchanged.

### The original start (steps 4 to 6)

**What the player sees.** Two logos (24 and 10 seconds, one tap or A skips each), the title screen, main menu. The very first time the original asks three more things in between: brightness, picture size, help for colour blindness. After them it plays the opening film, seven minutes, hold to skip. This happens once, also for people who already play, because the start without intro never wrote down that it was done. Options → Custom → Original Intro turns it off and brings back the fast start; it is on by default and needs a restart.

**How it differs from the plan below:**

- **The game program in the pack stays as it is.** The app puts the original instruction back while it loads the program (`loader.c` `intro_apply`), and turns the three "online" stores into "offline". So the switch works without two programs, and no new product code is needed. All four instructions are compared first; if one is different, nothing is changed and the log says `【红】intro:`. The addresses are right for both game versions.
- **The three pages of the first start take a button only.** A tap on "Continue" counts as A (`dm_cursor.c`, `g_fe_first`).
- **They came back at every start.** The game remembers them in its settings, but writes those only after an online login. The app calls the game's own save function once, after the film.
- **The whole original main menu is back** with `MOVIE_FFMPEG=1`: Options, Cinematics, Credits, Exit. The Cinematics window gets the original close button, because the controller layout has none. "Exit Diablo II" ends the game and leads back to the app's start screen; before, it would have ended in an error page.
- **No row for the voices.** They follow the language, as before.
- **Tabs in the menu's Options.** They take no click. In a game the app selects the tapped tab itself; in the main menu only the Mac did. Now Android does, too (`touch_android.c` `fe_event_locked`).
- **Texts under the rows** must end before the checkbox. `test_touch_layout_options.py` counts their letters now; one Spanish line was too long as well.

**Seen** in the Android emulator with game version 1.0.35: the first start to its end by touch and by controller; by touch also later starts, the way into a game and back with Save and Exit (it returns to the menu, not to the title), Cinematics, Options, the switch, Exit and a new start. On a Mac with 1.0.34, by touch and controller. No connection box anywhere. In the controller's menu, "Online" can't be chosen and says "Cannot connect to server", as in the original without a network.

The app starts in touch mode, and the first press on a controller only switches the mode, as everywhere. So the first logo takes two presses.

**Open:** everything on a handheld, above all the sound of the logos and the time from the title to the menu. After the intro is switched off, the first start says once that it takes longer than usual, because the app has learned the shorter time to the logos.

**The gate.** While loading, the game shows ten pictures of an opening gate when an act starts. The pack has them without their stone frame, and the app's loading screen shows them instead of the drawn gate. The drawn one stays for the first build, when there is no pack yet, and behind error texts. Nothing of the game's art is in the app.

The recipe for the offline start is from upstream pull request 87 by SwonDev.

### Cutscenes (steps 1 to 3)

- **Step 1, with Android's decoder instead of FFmpeg.** `dm/android/movie_android.c` uses Android's own VP8 software decoder, so there is no LGPL library to ship. `dm/android/webm.h` reads the files. It read all 18 films of the player's files to the end: 1280×720, 30 pictures a second, one picture in every packet.
- **Step 2.** A film that can't be opened is skipped, and a damaged one ends at the damaged place, each with a log line that starts with `【红】VP8 movie:`. `dm/android/tests/test_movie.c` plays whole, missing, cut off, unreadable, damaged and slow films against the code. `DM_MOVIE_SKIP=1` skips all of them. `DM_MOVIE_DAMAGE=150` breaks packet 150 on its way to the decoder: Android's decoder stops there, and the film ended after 5.3 seconds, where the damage was.
- **Step 3.** During a film a finger on the screen counts as the A button. The game itself skips a film once A is held for 0.8 seconds, so touch and controller work the same way. After a tap the game shows its own "Hold Any Button to Skip"; the pack blanks that text, and `dm_padmode.c` leaves it alone. A finger that was already down when the film starts doesn't count. The touch controls are hidden, and the second screen shows the title and ignores taps.

Seen in the Android emulator, from the game's Cinematics window and inside a game: picture and colours right, subtitles, a short tap does nothing, holding the screen or A skips, and after Home and back the film goes on where it was. A 10-second film ended by itself after 10.3 seconds, and the game went on.

To start a film without finishing an act, put these two lines into `files/dm/env` of the debug app; it plays right after entering a game, with sound and subtitles. The camp's music goes on under it:

```
DM_UI_TAPS_AT=UnloadPanel:LoadScreenPanel
DM_DBG_FE_SEND=10:MoviePlayerMessage:Play:data/hd/global/video/act2/act02start.webm
```

(`DM_DBG_FE_SEND` with `ProgressionMessage:PlayVideo` crashes the game: that message needs more than a name.)

Open:

- **On a device:** a real change of act (does the camp's music stop?). Sound, subtitles, lips and skipping are right on the Thor, and the sound doesn't drift ([figures](../perf/2026-12-31-thor-play.md)).
- A player can [leave the films out](cutscenes-off.md) to save space. A film chosen under Cinematics then ends at once; the menu should say why.
- The decoder's pictures are copied once on the processor. If a film stutters or heats, look there first.

## Before

The app before the steps above.

- The game still asks for every video. The port answers "finished" after 0.1 seconds (`dm/host/hle_movie.c`, `MV_SKIP_NS`). A real decoder sits in the same file behind `DM_MOVIE_FFMPEG`; Android only lacks the FFmpeg libraries and the switch.
- The player's files already contain the videos: 18 WebM files (VP8, 1280×720), 2.2 GB, inside the archives the app needs anyway. Nothing more to copy.
- The logos and the title screen were removed on purpose: one changed branch at `0x8019ec` (`dm/tools/patch_nso.py:86-90`). An earlier attempt to keep them switched the game to online mode, hence the server check.
- Four layers keep the game offline: startup never sets online mode, the 30-day limit is patched out, `hle_net.c` reports no network, and `hle_account.c` knows one local user. The app had no internet permission then. Since 2027-01-01 it has one, for [updates](in-app-update.md); `dm/android/tests/test_network.py` checks that only the update's own file uses the network and that no library in the app has a network function.

## Steps, as planned

1. **FFmpeg for Android.** A build script like `dm/ios/tools/build_ffmpeg_ios.sh` (Matroska, VP8 and scaling only), about 15 lines in `CMakeLists.txt` and a Gradle property. Turn its `sdot`/`udot` code off, or `check_armv80.py` fails the build. No new pack.
2. **Never stop the game over a video.** Today a decode error calls `die()`. Fall back to the 0.1 second skip and write a log line.
3. **Touch.** Hide the stick and buttons during a video, tap to show "skip", hold to skip.
4. **Intro.** Take the recipe from upstream pull request 87: restore `0x8019ec` and turn three "online mode = 1" stores into 0 (`0x801bd8`, `0x801a20`, `0x8019c4`). Restoring only the first one brings the server check back. Map a tap on the title screen to A, and don't open character selection early.
5. **Custom tab:** "Original Intro" (planned as "Intro and Title Screen"), on or off, restart required. Off keeps today's fast start. The switch has to choose the code before the loader seals it, the same way the Custom tab plan does it for Unlimited Stamina.
6. **Pack:** build with `MOVIE_FFMPEG=1`. This restores the Cinematics menu, the voice option and the "hold to skip" text.

Step 4 as planned would change the game program and need a new `dm/PRODUCT`. It was built without that, see above.

## Challenges

- FFmpeg is LGPL. A public APK must come with its source and a way to relink. If that is too much, Android's own MediaCodec fits behind the same five functions, with more code and per-device pixel layouts.
- Sound and picture sync has not been checked on any phone. Upstream saw 60 fps on a Mac only.
- FFmpeg runs on the game's video thread, whose stack may be small.

## Tests

- Computer: `make -C dm/host/tests movie-real`, and pull request 87's test that all three paths leave online mode at 0.
- Both devices, **in airplane mode**: finish Act 1 and travel east. Picture, sound, sync, skip by touch and controller, Home and back, return to the game. The log shows `VP8 movie: … 1280×720`.
- Cold start in airplane mode: logos, title, A, character selection, and never a connection box. Again after Save and Exit, with and without saves, with the switch off.
- A guard in `scripts/check.sh`: only the update's own file uses the network, and no library has a network function (`test_network.py`). It was planned as "never the `INTERNET` permission", before updates inside the app.

The addresses were read in the program itself on 2026-12-31, for both game versions.
