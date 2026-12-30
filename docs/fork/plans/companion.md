# Second screen companion

**Wanted:** on the AYN Thor and the Retroid Pocket Duo, the second screen shows the live map, the belt, the ammunition and a town portal button, with the game's own art. A switch in the Custom tab turns it on and off.

**Verdict:** feasible. Belt, ammunition and portal are easy: the functions exist and can be called from any thread. The map is the hard part.

Draft, approved 2026-12-30: [companion-v2.html](../drafts/companion-v2.html). The first one is kept as [companion-v1.html](../drafts/companion-v1.html). Reference for the approach: [Peanuts Native](https://github.com/igawa6/peanuts-native) and its Diablo III companion. Both are GPL-3.0 and we are MIT, so no code or art comes from there.

## State, 2026-12-30

**The live map is built,** on branch `android/companion` (from `android/classic`), directly in its final version. Not on a device yet. It is off unless the file `files/dm/companion` exists; the switch in the Custom tab comes with the next pack.

| Part | State |
|---|---|
| Map in a picture of its own, sharp at the second screen's size | works in a running game on a Mac, with the Android graphics engine and two different drivers. Vulkan's checks report nothing new |
| Main screen free of the map, map key or touch map button shows it there too | works on the Mac: the map key in the touch and the controller layout, and the function behind the touch button |
| Map stays while the inventory is open, and after leaving and entering a game | works on the Mac |
| Window on the second screen: controller still works after a touch, Home and back five times, screen lost and back, title outside a game | works in the Android emulator, with test pictures instead of the game |
| Game 1.0.35 | the places were compared instruction by instruction; not run |
| Speed, heat, and the real second screens of the Thor and the Duo | open |
| Belt, ammunition, town portal, tap to fill, heading arrow of the over-the-shoulder camera | not started |

**Device test** (when the Thor is free, with `scripts/cool.sh` running):

1. Install the test build as D2R Dev, then `adb shell run-as com.xiaoboluo.d2r.dev touch files/dm/companion`, and start the game.
2. Lower screen: title in the main menu, the map after entering a game. Walk, open the inventory, use a waypoint, change the act, watch a cutscene.
3. Press the map key twice: the map comes to the main screen and leaves it again.
4. Touch the lower screen, then use the controller. Home and back five times. Screen off and on.
5. `boot.log`: lines with `companion`, no line with `【红】`.
6. Measure with `perf-bench`, with and without the file. Pass: see Tests below.

## How it behaves

- **Map:** takes most of the screen. One tap fills the screen and hides everything else, the next tap brings it back.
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
- **Actions that exist:** `dm_belt_use(column, 0)`, `dm_tp_request()`. With "Free Town Portal" off, `dm_item_use()` with the scroll or tome, not yet tried for this.
- **Potion kind:** `take_snap()` and `code_of()` in `dm_beltauto.c` know it already, but keep it to themselves.
- **Ammunition:** `dm_ammo.c` from upstream pull request 275, without its drawing on the skill buttons. Fix on the way in: offsets for 1.0.35 (`DA()`), a lock, and a clear difference between "no ranged weapon" and "ranged weapon, nothing left". With an empty quiver slot the weapon tells whether it is arrows or bolts. What the hand holds after the last throwing weapon is gone has to be tried on a device; the slot must stay then too.
- **Icons:** potion, scroll, tome, quiver and throwing weapon pictures go into the pack, chosen by the game's own `items.json`. The script for it exists in [Rakanishu](../RAKANISHU.md) (`dm/android/tools/gen_inv_pics.py`). They are 49 pixels in the Switch version, so they look slightly soft on the second screen.

## Steps

1. ~~Find how to recognize the map.~~ Done.
2. ~~Window on the second screen, behind a debug marker, and the final map in it.~~ Built, device test open.
3. **Belt, ammunition, portal** with drawn icons.
4. **Tap to fill.**
5. **One pack change:** icons, the Custom tab row, texts.
6. **Measure** with `perf-bench`, companion on and off.
7. **The Duo.**

Custom tab row, User Interface: "Second Screen", "Shows the map, belt, and town portal on the second screen." Hidden on devices with one screen. **It forces a new pack.**

## Challenges

- The second screen costs power and GPU time on a device we are trying to make faster. Off must cost nothing.
- Peanuts Native saw black windows after coming back from Home until something was drawn again: send the last picture again.
- Whether the interface picture is still intact at the moment of the copy.
- The Duo's second screen (size, how Android lists it) has not been read yet: `adb shell dumpsys display`.

## Tests

- Host tests: snapshot with a mixed column, empty column, belt of one to four rows, ammunition at zero, no ranged weapon, a bow only on the second weapon set, scroll and tome together, leaving a game.
- Device: drink every kind of potion, compare with the game's belt; throw and shoot until empty and refill; switch weapon sets while drinking; portal in town, in the field, at zero scrolls, dead; tap the map while fighting with the controller; 20 minutes of play; Home and back five times; `boot.log` has no errors.
- **Pass:** with the companion on, late frames don't increase and GPU time rises by less than 0.3 ms on the Thor. With it off, no measurable difference.
