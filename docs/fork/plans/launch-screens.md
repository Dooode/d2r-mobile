# Launch screens, game folder and saves

**Wanted:** the app opens with the burning logo and a Play button. From there the player gets the game files, builds them if needed, chooses a graphics driver, and exports or imports saves. By touch or controller, on one screen or two.

Draft, approved 2026-12-30: [launcher-v2.html](../drafts/launcher-v2.html). The first draft is kept as [setup-v1.html](../drafts/setup-v1.html). Details: [drivers.md](drivers.md), [on-device-build.md](on-device-build.md).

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
- **A TV on HDMI is a second display too.** The controls must not move there, so only a built-in second screen counts. How both devices report theirs has to be read first.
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

The app looks by itself and asks only when it finds none or several. The player's own choice comes first. Then, on internal storage and every SD card: `Download/Diablo 2 Mobile`, `Diablo 2 Mobile`, `Download/S2X/D2R Mobile`, `S2X/D2R Mobile`, and last `Download/data`.

Android's window can't select a storage's top level or `Download` itself, only folders inside. It returns `primary:…` or `<card id>:…`, which we turn into a real path. Anything else is refused with a clear message.

## Saves

- **Export:** `Saves export/D2R saves 2026-12-30 14-05-09.zip`, all characters, shared stash and settings. No colons, SD cards refuse them. Written under a temporary name first, so a half-written file never looks finished.
- **Import:** every ZIP or save in `Saves import`, through the code that exists (`SaveTransfer.importFrom`). It only adds: a character that already exists stays as it is, the shared stash is merged, and a failed import is undone. Imported files move to `Saves import done/<date>`.
- The old `export` and `save-import` triggers keep working.
- **The import has gaps today,** and an easy ZIP import makes them more likely. Found by reading, not tried. Fix them with the ZIP import, after the model of [Rakanishu's](../RAKANISHU.md) `SaveTransfer.java`, without replacing ours (its copy-instead-of-rename, PC folder layout and name repair stay):
  - A backup from another device, imported twice, can add its gold a second time and bring back items that were taken out of the stash. The first import copies the stash without a record, so the second one doesn't recognize it. Fix: one record per stash and vault, also for copied ones.
  - An import that Android ends halfway isn't completed or undone at the next start. Fix: a journal.
  - Damaged files are noticed only in the game. Fix: check all files before the first change.
  - "Zanna" and "zanna" count as two characters. Fix: compare without regard to case.

## Steps

1. **Try the unknowns on both devices** with an empty launcher: which display is the second one, touch there while the controller moves the focus above, where Android's folder window opens, and whether `logoloop.webm` plays without a gap.
2. **Folder search and check** as one tested Java class, for both kinds of folder. Clean up `link_romfs` first: after a change of folder, links to the old archives stay behind and could mix two game versions. It would also link macOS `._*.data` files from an SD card.
3. **Saves** as ZIP, both folders, and the import gaps named above. Today an empty import folder is renamed to `.rejected`; an empty one must simply stay.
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
