# Launch screens, game folder and saves

**Wanted:** the app opens with the burning logo and a Play button. From there the player gets the game files, builds them if needed, chooses a graphics driver, and exports or imports saves. By touch or controller, on one screen or two.

**Next:** a [loading screen](second-screen-round-2.md#1-loading-screen) between Play and the game, planned 2026-12-31.

Draft, approved 2026-12-30: [launcher-v2.html](../drafts/launcher-v2.html). The first draft is kept as [setup-v1.html](../drafts/setup-v1.html). Details: [drivers.md](drivers.md), [on-device-build.md](on-device-build.md).

## State, 2026-12-30

Branch `android/launch-screens`. All tests pass, and every page was looked at in an Android emulator with stand-in files.

**On the AYN Thor since 13:55, as 15f402c since 14:02,** in a test build together with save and sound and `android/late-frames`. Seen there: the logo on the upper screen and the controls on the lower one, version 1.0.35 found and ready 0.24 s after the start, one press of A starts the game with the saved character. Home and the icon bring the running game back. The rest of the list below is open.

**Look:** the owner asked for the style of Blizzard's Diablo II site instead of the draft's fire: "DIABLO 2" in white, "MOBILE" in grey, on dark stone. Our own letters come from `dm/android/tools/gen_title.py`, the text is Alegreya Sans, which that site uses too. The site's heading font is Blizzard's and can't be in a public repository.

| Works | Not built yet |
|---|---|
| Start with every message about the game files, Play, Customize | Game art. Everything is drawn |
| Search in four places on every storage, an own folder, the question when several are ready | An own folder list, in case Android's window can't be used with a controller |
| Check: 18 archives, `.build.config`, built files, game version, app version | Nintendo Switch files and building. They are recognized, and the page says to build on a computer |
| Export and import of saves | Driver row |
| Touch, direction pad, left stick, + for Play | A page for the import of built files. It is still a line of text |
| Two screens, on the Thor | A message when the SD card is taken out during play |

**First test on a device,** about 20 minutes. Use D2R Dev. The first step saves what is there.

1. Open the app. Customize, Export. The row names the ZIP.
2. Where are the controls? Done on the Thor, open on the Duo. If a two-screen device shows everything on one screen, `adb logcat -s dm-launch` names each display and why it wasn't used.
3. Move with the direction pad, then the left stick. A selects, B goes back, + starts. Touch something: the frame disappears. Press a direction: it returns.
4. Play. No white flash, the characters are there, the built files aren't copied again.
5. Home, then the icon: the running game returns. The same from a widget.
6. Put the exported ZIP into `Saves import`, then Import. It says that nothing is new.
7. Customize, Show Details, Other Folder: can Android's window be used with a controller, and on which screen does it open?
8. With HDMI: the controls stay on the device.

## The three screens

| Screen | What it does |
|---|---|
| **Start** | Animated logo, Play, Customize, and one message: are the game files ready? If not, Play is off and the message has the button that solves it |
| **Game Files** | Two ways, side by side. **Nintendo Switch files** are the source: checked, then built on this device. **Pre-built files** come from a computer: checked, then used |
| **Customize** | Graphics driver, save export and import, change of game files |

They show at every start. There is no checkbox to skip them.

| Situation | Message on Start | Button | Play |
|---|---|---|---|
| Ready | Game files ready, with version and place | – | on |
| First start | Game files needed | Get Game Files | off |
| Folder gone, SD card out | Game files not found | Get Game Files | off |
| App is newer than the files | Game files need an update | Update Files | off |
| Files of two game versions, or incomplete | Game files don't match, or are incomplete | Show Details | off |
| Several folders are ready | Several game folders found | Choose | off, until one is chosen |
| Building was interrupted | Building isn't finished | Continue | off |
| Custom driver failed | The custom driver didn't work | Change Driver | on, with the system driver |

## Source files or pre-built files

The app looks at the content, not at the button that was pressed. A pre-built folder chosen as source is recognized and can be used at once; a source folder chosen as pre-built leads to building.

| | Nintendo Switch files | Pre-built files |
|---|---|---|
| Recognized by | `ExeFS/main`, `ExeFS/sdk`, `RomFS/data` with `build_manifest.psv` | `android/pack_info.txt`, `android/out`, `shaders`, `overlay`, and `data` |
| Checked | program, all archives, game version, free space | built files, all archives, game version, made for this app version |
| Then | Build Game Files | Use These Files |

Each check has its own line and says what to do when it fails. Building on a computer stays as it is; this is an addition.

## One screen, two screens

- **One screen:** the controls lie over the logo.
- **Two screens:** logo, and while building the opening gate, on the top screen. Everything to read or press is on the bottom screen.
- Landscape only (`sensorLandscape`). The draft has the real sizes of the Thor. The Duo's second screen is assumed to be 1920×1080 until we read it.
- **A TV on HDMI is a second display too.** The controls must not move there, so only the handheld's own second screen counts. Android can draw only on displays with `FLAG_PRESENTATION`, and stock Android sets that flag for plugged-in displays, not for built-in ones. So a lower screen may call itself external. The app decides by shape first: the Thor's 1240×1080 is nearly square, no TV is. Read on 2026-12-30: display 4, "Screen-2", built-in, with `FLAG_PRESENTATION`, 60 and 120 Hz. **The Duo's, if it is 1920×1080 as we assume, has the shape of a TV** and counts only if Android calls it built-in. If it doesn't, the Duo shows one screen until we have read its values.
- Text on the lower screens is larger than on the main screen: the Thor's has about 420 pixels per inch.

## Controller

The direction pad or left stick moves, A selects, B goes back, + is Play. Left and right change a value. In a list the whole row can be tapped.

- **One focus for both screens,** kept by the launcher itself. Controller keys always arrive at the main window; the bottom window never takes focus, the same rule as for the [companion](companion.md).
- Every screen starts on its main button. While building, B asks first, and "Keep Building" is preselected.
- The button help hides after a touch and returns with the next controller key.
- The draft also accepts a controller connected to the computer.
- Code: `PadNav`, `MenuFocus` and `PadLegend` from [Rakanishu](../RAKANISHU.md), with their tests. They are plain Android views and need no running game. One focus across two screens is ours to add. Rakanishu has no start screen we could use.

## Look

Each part comes from a place in the game, read from the player's own files:

| Part | Taken from |
|---|---|
| Logo: lights up once, then burns on | `LogoAnim.webm` and `logoloop.webm`, VP8 at 1280×720, about 13 MB. Android can play the format without FFmpeg |
| Play and Customize | main menu, `frontend_buttonlarge` and the ornament between them |
| Bottom screen, Start | pause menu, `escapeoptionsbg` and its buttons |
| The two doors on Game Files | frames of the Cinematics window |
| Building | loading screen: the gate opens as the work advances, percentage where the game writes "Loading", red bar |
| Fonts, help symbols | the game's own |

Also looked at: the official site, for color and mood (black, dark stone, gold, fire only on the logo). Nothing from it is used.

**The very first start can't look like this.** No game file is on the device yet, and the app must not contain any. That one time everything is drawn: glowing title, sparks, stone frames, a free font. The game's art replaces it as soon as a folder has been checked, and the app keeps its own copy, so it stays when the SD card is out.

- **From source files:** the builder reads these pictures first, in a few seconds.
- **From pre-built files:** the computer build puts them into the pack as `android/launcher/`, about 20 MB. Older packs don't have it and keep the drawn look, so nobody is forced to rebuild. The code for it goes into a new file: `romfs_art.py` is part of the pack fingerprint, `d2rm_android.py` isn't.

With Android's animations turned off, the logo stands still.

## Decisions

- **A new `LaunchActivity` in front of `DmActivity`, in its own process.** Nothing native loads before Play, because the driver must be chosen first and the game can start only once per process. With its own process, video and pictures leave memory when the game starts.
- Home screen widgets open the launch screen too, no longer the game directly.
- **Its texts go into a new file, `dm/i18n/android_text.tsv`,** in every language of the game. `ui_text.tsv` is part of the pack fingerprint: one changed word there makes every player rebuild their pack.
- **File access** is asked for when the player first chooses a folder, not at the start. Android opens its own page for it.
- **Folder choice** uses Android's own window. If it can't be used by controller, or only opens on the top screen, the launcher gets its own simple folder list. It may read all files anyway.
- **Rename to `Download/Diablo 2 Mobile`.** The old `S2X/D2R Mobile` is still found, and the app never moves a player's files.

```
Diablo 2 Mobile/
  android/        built game files (can be deleted after the import)
  data/           game archives
  Drivers/        graphics drivers as ZIP
  Saves export/   created by the app
  Saves import/   created by the app
```

## Finding the folder

The app looks by itself and asks only when it finds none or several. The player's own choice comes first. Then, on every storage, internal first: `Download/Diablo 2 Mobile`, `Diablo 2 Mobile`, `Download/S2X/D2R Mobile`, `S2X/D2R Mobile`, and last `Download/data`.

**`.build.config` must be in `data`.** Computers hide it because of the dot, so it is easily left out. The game then stops with an error page, so the check names it. **The product code alone doesn't say whether built files fit:** the app also compares the code of the touch pictures' sources, the first line of `overlay.manifest`. The check does the same.

Android's window can't select a storage's top level or `Download` itself, only folders inside. It returns `primary:…` or `<card id>:…`, which we turn into a real path. Anything else is refused with a clear message.

## Saves

- **Export:** `Saves export/D2R saves 2026-12-30 14-05-09.zip`, all characters, shared stash and settings. No colons, SD cards refuse them. Written under a temporary name first, so a half-written file never looks finished.
- **Import:** every ZIP or save in `Saves import`, through the code that exists (`SaveTransfer.importFrom`). It only adds: a character that already exists stays as it is, the shared stash is merged, and a failed import is undone. Imported files move to `Saves import done/<date>`.
- The old `export` and `save-import` triggers keep working.
- **The import itself is safe since 2026-12-30** (tests only, not on a device yet):
  - Every stash and Chronicle that came in is remembered by its contents (`files/save-transfer-ledger`), so the same backup never adds gold or items twice. An export carries that record along.
  - A journal (`files/save-transfer-journal`) lets the next start finish an import that Android ended.
  - Files are checked before the first change. "Zanna" and "zanna" are one character. A Mac's `._` files are ignored.
- **Still open:** a backup can contain stash items that its phone had not handed out yet (`_cloudinbox`). They are not imported, today as before, and nobody is told. Rakanishu takes them over (`takeOverInbox`, about 80 lines).

## Steps

1. **Try the unknowns on both devices** with an empty launcher: which display is the second one, touch there while the controller moves the focus above, where Android's folder window opens, and whether `logoloop.webm` plays without a gap.
2. **Folder search and check** as one tested Java class, for both kinds of folder. Clean up `link_romfs` first: after a change of folder, links to the old archives stay behind and could mix two game versions. It would also link macOS `._*.data` files from an SD card.
3. **Saves** as ZIP and both folders. The import gaps are closed (2026-12-30). Today an empty import folder is renamed to `.rejected`; an empty one must simply stay.
4. **Start, Game Files (pre-built only) and Customize** in the drawn look, one screen, touch and controller.
5. **Two screens.**
6. **Game art:** `android/launcher/` in the pack, then the animated logo.
7. **Rename** in the code, `d2rm_android.py`, the docs and the `verify` skill.
8. Driver rows with [drivers.md](drivers.md), building with [on-device-build.md](on-device-build.md). Until then the app doesn't show them.

No step forces a new pack. Step 6 only shows with one.

## Challenges

- **Every start costs one more tap.** The buttons must work from the first moment, while the logo is still lighting up. Goal: Play can be pressed within one second.
- Between Play and the first picture of the game both screens must not flash white or show the home screen.
- Loading from an SD card is slower. How much is unmeasured; measure start and act change on the same card, internal against SD.
- An SD card can be removed during play. The game must stop with a message, not hang.
- Import is the only step that can damage saves. That is why it only adds.

## Tests

- Java tests: the same backup twice, with items moved in between; an import ended after every single step; a damaged file of each kind; two names that differ only in case.
- Java tests: every row of both tables above, search order, folder window results, ZIP there and back, empty folder, broken ZIP, a ZIP with `../` paths, old triggers.
- Device, each once by touch only and once by controller only: fresh install to playing; every message on Start; wrong folder kind; Home and back on every screen; screen off and on.
- Old folder; SD card in exFAT; card removed; permission denied, then allowed; start from a widget; HDMI connected; an existing pack still starts.
- Export, import into D2R Dev, load the character, compare stash and equipment.
