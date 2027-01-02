# Second screen companion

**Wanted:** on the AYN Thor and the Retroid Pocket Duo, the second screen shows the live map, the belt, the ammunition and a town portal button, with the game's own art. A switch in the Custom tab turns it on and off.

**Verdict:** feasible. Belt, ammunition and portal are easy: the functions exist and can be called from any thread. The map is the hard part.

**Next:** [round 2](second-screen-round-2.md) with map motion, sharp pictures, a dark look and a ranked list of improvements, planned 2026-12-31.

Draft, approved 2026-12-30: [companion-v2.html](../drafts/companion-v2.html). The first one is kept as [companion-v1.html](../drafts/companion-v1.html). Reference for the approach: [Peanuts Native](https://github.com/igawa6/peanuts-native) and its Diablo III companion. Both are GPL-3.0 and we are MIT, so no code or art comes from there.

## State, 2026-12-30

**Everything but the heading arrow is built,** on branch `android/companion` (556369f, from `android/classic`), today part of `android/combined`. It works on the Thor (played by the owner, 2026-12-31) and on the Duo ([test](../perf/2026-12-31-duo.md)). Open: what it costs on the Thor; on the Duo 0.49 ms of GPU time in one run, more than the 0.3 ms allowed. The table below is from before those tests. It is on by default and has its switch in the Custom tab. App and import pack go together: see [the import pack](../ROADMAP.md#the-import-pack).

| Part | State |
|---|---|
| Map in a picture of its own, sharp at the second screen's size | works in a running game on a Mac, with the Android graphics engine and two different drivers. Vulkan's checks report nothing new |
| Main screen free of the map, map key or touch map button shows it there too | works on the Mac: the map key in the touch and the controller layout, and the function behind the touch button |
| Map stays while the inventory is open, and after leaving and entering a game | works on the Mac |
| Window on the second screen: controller still works after a touch, Home and back five times, screen lost and back, title outside a game | works in the Android emulator, with test pictures instead of the game |
| Game 1.0.35 | the places were compared instruction by instruction; not run |
| Belt, ammunition, town portal | the numbers were checked in the running game on the Mac: drinking, a bow and javelins and throwing knives down to zero, the next quiver from the bag, weapon sets, tome and scroll. Taps, both layouts, 1920×1080 and all languages in the emulator |
| Tap on the map to fill the screen | works in the emulator; the size change also in the running game on the Mac, over 20 times |
| Speed, heat, and the real second screen | measured on the Duo ([figures](../perf/2026-12-31-duo.md)): works, 0.49 ms more GPU time. Thor open |
| The switch in the Custom tab | works in the running game on the Mac, texts seen in all five languages. In the emulator it opens and closes the window at once, also when switched quickly; the row is only there with a second screen |
| The game's own pictures | in both packs, for all 27 items the belt can hold, the tome and six kinds of ammunition; seen in the emulator at the Thor's size |
| Heading arrow of the over-the-shoulder camera | not started |

Found while testing:

- After the last javelin the game leaves the hand empty, and nothing tells that there was one. So we remember it: the slot stays with a 0 until the character holds another weapon there. After a loading screen it is gone.
- The game takes the next quiver from the bag by itself, so the number counts all quivers in the bag, not the stash.
- With a throwing weapon in each hand the smaller number shows: it is the one that runs out.
- A slot reacts when the finger touches it, not when it leaves.
- The layout changes only after two seconds without a ranged weapon, so that no slot moves under the thumb while weapons are exchanged.

**Device test** (when the Thor is free, with `scripts/cool.sh` running):

1. Copy the new pack and install the test build as D2R Dev, then start the game. Turn Second Screen off and on in the Custom tab, Apply each time: the lower screen follows at once, and the map comes back to the main screen while it is off. The choice is still there after a restart.
2. Lower screen: title in the main menu, the map after entering a game. Walk, open the inventory, use a waypoint, change the act, watch a cutscene.
3. Press the map key twice: the map comes to the main screen and leaves it again.
4. Touch the lower screen, then use the controller. Home and back five times. Screen off and on.
5. Tap each potion while fighting with the controller, and compare the numbers with the game's belt. Portal: in town, in the field, with zero scrolls, and with Free Town Portal on.
6. Shoot and throw until nothing is left, then pick up more. Switch weapon sets.
7. Tap the map to fill the screen and back, a few times quickly: no black flash longer than a moment, no map on the main screen.
8. `boot.log`: lines with `companion`, no line with `【红】`.
9. Measure with `perf-bench`, switched on and off. Pass: see Tests below.

## How it behaves

- **Map:** takes most of the screen. One tap fills the screen and hides everything else, the next tap brings it back. The full-screen map has no border, because rounded screen corners cut it off (the owner on the Thor, 2027-01-01).
- **Belt:** four slots with the exact potion in front and how many are in that column. A tap drinks it. An empty column stays in place, so the slots never move under the thumb.
- **Ammunition:** arrows, bolts or throwing weapons. Orange when it runs low. **At zero the slot stays,** with a dark picture, an orange 0 and "No Arrows".
- **Without a ranged weapon there is no such slot.** The four potions and the portal grow by 20% and fill the row, so they are easier to hit. The portal stays at the right edge in both layouts.
- **The layout looks at both weapon sets.** A character with a bow on the second set keeps the slot. Otherwise the potions would jump under the thumb at every weapon switch.
- **Town portal:** the tome or scroll the character carries, with the number left. Grey at zero. With "Free Town Portal" on in the Custom tab it needs no scroll and shows no number.
- Outside a game: the logo and one line of text.

## The map

**Solved on 2026-12-30.** Among the engine's draw calls the map looks like any other part of the interface. In the game's own drawing list it doesn't: everything its map panel adds is the map. We wrap that one function and put an invisible mark before and after (`dm/host/dm_companion.c`). The engine draws what is between the marks again, into a picture of its own (`dm/gfx/vulkan/engine/xbg_companion.h`). So the first version in the table below was skipped.

The game has a single map mode, so small and full map never exist at the same time. With a second screen it is always the full one.

| Way | Result | Decision |
|---|---|---|
| Copy the small map's rectangle out of the game's interface picture | The game's own map, cheap. About 640×360 pixels, soft when enlarged, covered when a panel is open. The map must stay open on the main screen | Skipped |
| Send the map's draw calls to a picture of its own | Sharp at any size, and the map can leave the main screen | **Built** |
| Rebuild the map from game memory | Not the game's own map, and it breaks with each game version | No |

While a panel covers the map, the companion keeps the last good picture. The heading arrow of the over-the-shoulder camera is drawn by our Java code, so the companion has to draw it too.

## Design

- **`dm/host/dm_companion.c`** publishes one locked snapshot: potion code and count per column, ammunition, scrolls, in a game or not, map state. Only the game's own threads read game memory.
- **`CompanionPresentation.java`**, an Android `Presentation` with ordinary views, 10 to 15 updates per second for numbers, up to 30 for the map. No second swapchain: `vulkan_present.cpp` assumes one window and one queue, and a second one could hold up the main screen.
- **It must never take focus** (`FLAG_NOT_FOCUSABLE | FLAG_ALT_FOCUSABLE_IM`). Otherwise the game ignores the controller after a tap on the second screen, which Peanuts Native saw on the Thor.
- **Actions:** `dm_belt_use(column, 0)` and `dm_tp_request()`. With "Free Town Portal" off the second one uses the tome or a scroll by itself.
- **The rules for the row** are in `dm/host/dm_companion_row.h`, plain C with a test. `dm_companion.c` goes through the items the player carries ten times a second on the game's main thread. Nothing of upstream pull request 275 was taken over as code; it showed where the quantity is.
- **Start `DM_COMPANION=1`** on the Mac: every change of the numbers is a line in the log.
- **Icons:** potion, scroll, tome, quiver and throwing weapon pictures go into the pack, chosen by the game's own `items.json`: `dm/android/tools/gen_item_pics.py`, after the script in [Rakanishu](../RAKANISHU.md). They are 49 pixels wide in the Switch version. Since 2026-12-31 a small network makes them four times as large while the pack is built (`dm/android/tools/sharpen/`). The row draws them at most 2.5 times as large as the game's own, in the middle of the slot, with the number in its corner. A throwing weapon shows one picture for its kind, not the exact javelin.
- **No skills here (decided 2026-12-31):** attack skills need the buttons and an aim, the game's bar already shows them on the upper screen, and six cells would take a quarter of the map's height.

## Steps

1. ~~Find how to recognize the map.~~ Done.
2. ~~Window on the second screen, behind a debug marker, and the final map in it.~~ Built, device test open.
3. ~~Belt, ammunition, portal with drawn icons.~~ Built, device test open.
4. ~~Tap to fill.~~ Built, device test open.
5. ~~One pack change: icons, the Custom tab row, texts.~~ Built for both game versions, device test open.
6. **Measure** with `perf-bench`, companion on and off.
7. ~~The Duo.~~ Tested 2026-12-31.

Custom tab row, User Interface: "Second Screen", "Shows the map, belt, and town portal on the second screen." Hidden on devices with one screen. On by default: it shows what the game shows.

## Challenges

- The second screen costs power and GPU time on a device we are trying to make faster. Off must cost nothing.
- Peanuts Native saw black windows after coming back from Home until something was drawn again: send the last picture again.
- Whether the interface picture is still intact at the moment of the copy.
- The Duo's second screen has 1280×960 and is found without extra work.

## Tests

- Host tests: snapshot with a mixed column, empty column, belt of one to four rows, ammunition at zero, no ranged weapon, a bow only on the second weapon set, scroll and tome together, leaving a game.
- Device: drink every kind of potion, compare with the game's belt; throw and shoot until empty and refill; switch weapon sets while drinking; portal in town, in the field, at zero scrolls, dead; tap the map while fighting with the controller; 20 minutes of play; Home and back five times; `boot.log` has no errors.
- **Pass:** with the companion on, late frames don't increase and GPU time rises by less than 0.3 ms on the Thor. With it off, no measurable difference.
