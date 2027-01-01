# Loading screen and second screen, round 2

**Wanted** (owner, 2026-12-31): a designed loading screen, sharp item pictures, a map that moves instead of jumping, a darker second screen outside a game, and a list of what else the second screen could do.

**Verdict:** all of it is possible. Most needs no new import pack. The sharp pictures and the game's own gate do.

**State, 2026-12-31:** step 1 of the [order](#order) is built on branch `android/round-2`, on top of 8c27643: the loading screen with the drawn gate, map motion, Lights out, and rows 1 to 4 and 6 to 8 of the ranked list. Same import pack. All checks pass; the real game ran with it in the Android emulator, on one and two screens, from the first copy to a tap on the map. What came out differently is [below](#what-was-built).

Step 2 is built too: the sharp pictures, the game's own gate and the original intro, in one new pack (`ef00e725`, commit e5d0f07), and on top of the sharp pictures a new [item size with larger numbers](#item-size-and-numbers) (branch `android/item-size`, 8ad32f3), which needs no other pack. All of it is together on the branch `android/combined`, 68bf35de.

**On the Duo everything of round 2 works** ([test of 2026-12-31](../perf/2026-12-31-duo.md)). The second screen costs 0.49 ms of GPU time there, more than the 0.3 ms allowed below; one run, to be repeated. **Not on the Thor yet.** The parts of the test are in `docs/fork/TEST-SESSION.md` of those branches.

Drafts: [loading-v1.html](../drafts/loading-v1.html), [companion-v3.html](../drafts/companion-v3.html) and, for item size and skills, [companion-v4.html](../drafts/companion-v4.html). The owner chose on 2026-12-31: B, Lights out, as the look outside a game; sharp pictures with larger numbers; no skills on the second screen. Before this: [companion.md](companion.md), [launch-screens.md](launch-screens.md).

## 1. Loading screen

**Today:** `DmActivity.ensureImported()` writes system text on black while 690 MB are copied. The permission page and every start error look the same. Between Play and the game's first picture there is only black.

**Proposal:** the gate from the game's own loading picture fills the screen. How far it is open is the progress.

| Situation | What the player sees |
|---|---|
| First start, files are copied | percentage, red bar, time left, "Only needed the first time. Keep the app open.", a tip every 8 seconds |
| Every start | "Starting the Game", no number, because the length isn't known. The gate follows the time of the last start and stays a little closed until the first picture is there. Then light fills the screen and fades into the game |
| Twice the usual time | one more line: the game is still loading |
| Not enough space, or another error | the gate is closed, one sentence says what is wrong and what helps, two buttons for touch and controller |
| Two screens | the picture on top, all text and buttons at the bottom |

**How:**

1. **Measure first.** Timestamps in `boot.log` for Play, library loaded, first picture, first picture that isn't black. How long a start takes was never measured, and neither was how many black pictures the game shows before its own. If a start takes under a second, only the fade is needed.
2. One `LoadingView`, from the `GateView` that the building screen has already. It lies over the game's surface and is removed after the fade, so it costs nothing while playing.
3. Copying, permission and errors use the same view. Free space is checked before copying, not after it fails.
4. Time left only after 3 seconds of copying, rounded, from the speed so far.
5. The game's gate: 10 pictures, 1920×1080. Keep two in memory, not ten (8 MB each). The pack isn't in the app yet during the first copy, so read them from the player's folder. If they aren't there, show the drawn gate, as in the draft.

## 2. Sharp item pictures

**Why they are soft:** the Switch version has 49 pixels per bag square, and there are no larger pictures in the game files. We enlarge them three times.

| Way | Result | Decision |
|---|---|---|
| A better filter | nearly what we have | no |
| A small sharpening network, when the pack is built | clean edges, the original's colours. Compare "Sharp" and "Today" in the draft | **recommended** |
| Pictures of the game's 3D potions | best possible | later. Their shape is packed in a format of the game's own that nobody here has read yet |
| Drawing or generating new ones | no longer the game's art | no |

**How:** `realesr-general-x4v3` from Real-ESRGAN: BSD-3-Clause, 1.2 million weights, about 2.4 MB in half precision. All 34 pictures take about 3 seconds on a Mac.

- Transparency goes through the network separately. Fill invisible pixels with their neighbours' colour first, or items get a dark rim.
- The network shifts colours a little. Put back the original's colours, blurred by 6 pixels, and keep only the network's edges.
- Cut everything outside the original's outline, made slightly larger. Otherwise a faint haze stays.
- The computer and the handheld must build the same bytes. So the network runs in our own small C code, 32 layers of one kind, without a library, and with the compiler's inexact floating point off. **Measure this on a handheld first:** if it takes more than a minute there, use fewer pictures or a smaller network.
- The same network makes the gate sharp. 10 pictures took 27 seconds on a Mac, so a handheld may do fewer and fade between them.

**Built 2026-12-31** (96f9a1b): the pictures are four times as large as the game's own. In the Android emulator the app built the same bytes as a Mac; the pictures took 13 of 244 seconds. Time and heat on a handheld are open.

### Item size and numbers

**Why:** the row stretched every item to the height of its slot, a super potion to 2.9 times the game's picture and a minor one to 3.4 times. That made them soft, and all potions equally tall. The sharp pictures are cut closer, so with the old rule they would even have grown.

| Largest scale | Super potion | Minor potion | Share of the slot (super) | |
|---|---|---|---|---|
| before | 134 px | 131 px | 73% | soft, numbers touch the items |
| **2.5** | 115 px | 97 px | 63% | **chosen**, with the sharp pictures |
| 2 | 92 px | 78 px | 50% | crisp even without them, but the slot looks half empty |
| 1.5 | 69 px | 58 px | 38% | the number dominates |

For comparison: in the game's own bar on the upper screen a minor potion fills 61% of its cell. It is 2.6 mm high there and 5.9 mm here.

**Changed by the owner the same day,** after a look at it: the items stand in the middle of their slots again, and the numbers are 54 pixels high again. Built in 18c9ce48, seen on the Duo, merged into `android/combined`. The size of the items stays.

**Built** in `CompanionRow.java`, the numbers are constants at its top:

- An item is at most 2.5 times as large as the game's own picture, 3 times in the larger slots without ammunition. Quiver, javelins and tome are at most 128 pixels high.
- The number is 54 pixels high, in the lower right corner, with a dark edge. One digit covers nothing; three digits touch the lower edge of a quiver, knives or axes. The version in 24c94c3 had 72 pixels and the item to the left of its number.
- The slots keep their 184 pixels, 11 mm. [Xbox guideline 107](https://learn.microsoft.com/en-us/gaming/accessibility/xbox-accessibility-guidelines/107) asks for 15 mm on phones, so they must not get smaller.
- The row must know how much larger the pack's pictures are than the game's (4). A test compares that with `sharpen.py`.

## 3. Map motion

**Why it feels rough:** a tap gives the map a new size. The drawing thread stops, all its pictures are made again, and the screen is black for a moment. Only the row below moves.

**Proposal:** the map picture always has the size of the whole screen, and the small view shows a part of it. Then nothing is made again, and everything can move together.

- **Tap** the map, or **drag** it or the grip on its edge. The row slides down while the map grows.
- Open in under 0.4 seconds, close in 0.3. A second tap in the middle turns it round without a jump, and a drag hands over its speed. This is a spring with one number for everything.
- The frame lights up when touched, before anything moves.
- **The slots never start a drag.** They act when touched, so a swipe from there would drink a potion.
- **The numbers stay on the whole-screen map,** small, to look at and not to tap. Today they are gone.
- Android's "Remove animations" switches at once.

**How:** `CompanionPresentation.place()` no longer changes the surface. It moves and clips it. The spring uses real time, not a fixed step, or it gets slow when pictures are late. **First question:** does Android move and clip a `SurfaceView` smoothly on the Thor's lower screen? If not, `xbg_companion.h` draws the crop itself. Check the cost: a larger map picture all the time.

## 4. Darker outside a game

**Today:** grey stone with cold blue light, a bright white title and a grey system font. It is the brightest thing in a dark room.

| Draft | Look | For and against |
|---|---|---|
| A, Embers | nearly black, a fire below the edge, the title like old metal. After 10 seconds title and text sink to 40% | closest to Diablo II's menus; protects the display. Needs a few pictures per second |
| **B, Lights out (chosen 2026-12-31)** | map frame and empty slots in the dark. They light up when a game starts | calm, nothing jumps, costs nothing. Looks a bit empty |

In both, the lower screen is black during a cutscene.

**How B works:** the window keeps map and row in place at all times, and only their light changes. Entering a game takes 0.35 seconds: frame, slots, pictures and numbers get bright, title and text fade out. Leaving is the same backwards. The empty row uses the layout of the last character, with or without ammunition, or the slots would jump at the start after all. This replaces `LogoView` on the second screen; the launch screens keep it. Nothing is drawn while it waits, so it costs nothing.

## 5. How good is the second screen?

Compared with the guidelines of Nielsen Norman Group ([motion](https://www.nngroup.com/articles/animation-duration/), [progress](https://www.nngroup.com/articles/progress-indicators/)), the [Game Accessibility Guidelines](https://gameaccessibilityguidelines.com/), Microsoft's Xbox and dual-screen guidelines, and Android's touch sizes.

| Good practice | Today | |
|---|---|---|
| Shows continuously what else needs a menu | the map is always there and leaves the main screen free | good |
| Tools near the thumbs, large targets | slots are 184 pixels, Android asks for 126 | good |
| Things stay where they are | columns keep their place, also when empty | good |
| Never takes control away | the controller works after a touch | good, to confirm on the Thor |
| Never colour alone | low ammunition is orange and has a number, zero has a text | good |
| Nothing essential only there | the game's own display stays | good |
| Each touch is answered | the slot reacts, but nothing is felt | weak |
| Changes are shown, not jumped | the map jumps and goes black | bad |
| Text large enough at arm's length | names 31 and numbers 44 pixels; Xbox asks for about 75 on this display | bad |
| Warns before it is too late | low life isn't shown | missing |
| Dark and quiet when not needed | bright and cold | bad |

The third draft had names at 36 and numbers at 54 pixels. 72 pixels, close to the guideline, were built and tried on 2026-12-31; the owner prefers 54. The names stay at 36: the slot can be told by its picture.

## 6. Improvements, ranked

Size: S is one file, M several, L an investigation first. None needs a new pack unless it says so.

| # | Improvement | Value | Size | Notes |
|---|---|---|---|---|
| 1 | Map motion, drag, numbers on the large map | high | M | section 3 |
| 2 | Larger numbers and names | high | S | numbers at 54 and names at 36 pixels, 72 was tried, [section 2](#item-size-and-numbers) |
| 3 | Low life or mana: the matching potion glows red or blue | high | S | life and mana are read already. A hint, it never drinks by itself |
| 4 | Dark screen outside a game, black in cutscenes | high | S | section 4 |
| 5 | Sharp pictures | high | M | section 2, **new pack** |
| 6 | A short tick in the hand for each touch | medium | S | follows Vibration Strength, off with it |
| 7 | Slots go dark while the character is dead | medium | S | known already |
| 8 | Level and a thin experience line on the map's edge | medium | S | known already. Since 2027-01-01 the line is off by default, wanted by the owner; the row Experience Bar in the Custom tab shows it. The level stays |
| 9 | Mark for unspent points and a new quest; a tap opens the page | medium | M | the numbers are known; opening the page from there is new |
| 10 | Clock and battery, small, in the map's corner | medium | S | the game hides Android's. With a switch |
| 11 | Mercenary: life, and a tap gives them a healing potion | medium | M | giving exists (`dm_belt_use_merc`), life must be found. Holding a potion can't do it: the touch has already drunk it |
| 12 | Heading arrow of the over-the-shoulder camera | medium | M | planned since the first round |
| 13 | **Inventory on the second screen,** the fight stays visible | very high | L | the game doesn't stop while the bag is open. Same trick as for the map: mark what the panel draws. Open: does it work for a panel, and can touches be sent to it? |
| 14 | Move and enlarge the map with two fingers | medium | L | enlarging our picture gets soft; the game would have to draw it larger |
| 15 | Portal and ammunition change sides | low | S | when somebody asks |

**Not recommended:** automatic drinking, a list of dropped items, monster immunities, run timers (not the classic game; at most an extra that is off at first).

### No skills on the second screen

**Decided by the owner on 2026-12-31,** after draft 4. What belongs there is needed rarely, needs no aim, and its state is worth a look. Potions, ammunition and the portal pass all three; attack skills pass none.

| Looked at | For | Against |
|---|---|---|
| The six cells of the game's bar | nothing new, they are on the upper screen and under the thumbs | 26% of the map's height; a tap takes the thumb off stick or buttons in a fight, and glass can't be felt |
| Both sets, only to look at | the set behind ZL becomes visible | 15% of the map's height, a look away from the fight, little use once the keys are known |
| Lasting spells only (armor, shield, war cries) | shows what has run out, one tap casts it again | not classic, covers a strip of the map. The app can read whether a spell is active, not how long it still lasts |

## Order

1. **Built. Without a new pack:** 1 to 4 and 6 to 8, and the loading screen with the drawn gate. One test build.
2. **Built. One new pack for everything that needs one:** sharp pictures, the gate, and the original intro with the Cinematics button from [intro-and-cutscenes.md](intro-and-cutscenes.md). Not three packs.
3. **One investigation:** 13. If the answer is no, write it down and stop.
4. 9 to 12 afterwards, each with its own draft if it changes the layout.

Start from the newest state of the combined branch `android/next` (8c27643 on 2026-12-31), once the owner has accepted it on the Thor. `DmActivity.java` and `CompanionPresentation.java` are in use there, so not in parallel with that session.

New texts go into `dm/i18n/android_text.tsv`, which needs no new pack.

## What was built

- **The game's first picture is known exactly,** no measuring of dark pixels. The game shows black with a small logo until its panel `MainMenuLoadingPanel` closes; the menu stands in the next picture. On the Mac the light came with the menu's first picture. A start took 11 s there, and about 3 to 11 s in old logs of the Thor.
- **If that message never comes,** the loading screen leaves a minute after the first black picture.
- **Copying counts files, too.** A pack has about 7,000 files, most of them tiny; by size alone the bar stood at 97% for a long time.
- **The map's picture does change its size,** other than planned in section 3: a full-size picture all the time would cost the device power for nothing. The view keeps its size and Android moves and scales it, so nothing goes black, and a sharp picture follows. In the running game on a Mac it came after at most 56 ms.
- **The map shows no area name** at the top right, so nothing is cut off on the Thor's narrower screen.
- **The library is loaded only when the gate is on the screen.** Loading keeps the app busy, and the player saw about two seconds of black in the emulator before.
- An error page after the game had already been on screen closed itself at once. Found in the emulator, fixed.

## Tests

- On the computer: the spring (time to open and close, turned round in the middle, late pictures), which potion glows, time left, network output equal on the Mac and in the emulator, byte for byte.
- On the Thor, with `scripts/cool.sh`: tap 20 times while fighting, no black picture (film the lower screen); drag slowly; drink while the map moves; reach low life; first start, start without space, start with a slow SD card.
- `perf-bench` with the map moving, the large map, and the second screen off. **Pass:** as in [companion.md](companion.md#tests): no more late frames, under 0.3 ms more GPU time, nothing when off.
- The Duo's second screen has 1280×960. The layout fits there, although the drafts show only the Thor's.

The drafts were tested in Chrome: opening reaches 98% after 0.37 to 0.38 seconds, closing after 0.31 to 0.33; turning round, dragging and drinking work; both drafts work without art. That says nothing about the Thor.

## Decisions for the owner

Decided on 2026-12-31: **B, Lights out**; sharp pictures with larger numbers; no skills on the second screen.

| Question | Recommendation |
|---|---|
| Numbers on the whole-screen map? | yes, built that way |
| Look at the inventory on the second screen? | yes, after the test on the Thor |
