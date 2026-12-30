# Custom tab: plan

Status: built on 2026-12-30, checked on a Mac, installed on the AYN Thor the same day. **The owner reports that it works well on the Thor**, after a scrolling fault with the controller was fixed (36152ab). The left stick did nothing on this page; that is fixed too, not on a device yet. Not tried on the Duo yet. The approved draft is [custom-tab-draft.html](custom-tab-draft.html) (open in a browser; it can also show the old page and controller mode).

Goal: let players switch off what differs from the original game, and make the Custom tab look and work like the game's own option tabs.

## What was wrong before

| The old page | The game's own tabs |
|---|---|
| 19 rows under one heading, in the order they were added | Rows grouped under headings |
| Choices with 2, 3 or 6 values are stacks of checkboxes, up to 540 units high | A carousel (◄ value ►) in one row; a checkbox always means on or off |
| Checkbox rows have no description; conditions are squeezed into the label: "Item notes (Chinese/Spanish only, restart)" | Short label plus a separate description |
| Descriptions that exist use gray 99, contrast 3.2:1 | Note color 173/168/148 has 8:1 (WCAG AA asks for 4.5:1) |
| Only the 70-unit checkbox is drawn as the target | Same, but the game was not made for thumbs |
| On a controller, A steps through values and there is no way back | Left and right change a value |

The port removed the original's hover descriptions because touch has no hover and on a controller they covered other rows. So descriptions go under the label, always visible. Rows are already 180 units high; label and one line of description fit.

## Design rules

1. Six sections: Game Rules, Automation, Loot, User Interface, Graphics, Language.
2. Checkbox for on/off, carousel for a choice. Ticked always means "the addition is on".
3. Label: Title Case, a name, at most 1000 units wide. Same words as the game where it has them (Framerate Cap, Text Language).
4. Description: one sentence, says what happens when ticked, at most one line (1250 units; 1000 beside a carousel). On a carousel it follows the value shown.
5. "(restart required)" as the game writes it. After a change the line turns orange: "Takes effect after you restart the game."
6. The whole row is the touch target. Each carousel half is a target.
7. Controller, D-pad and left stick alike: up/down moves, left/right changes a value, A ticks or steps, holding repeats. The glow sits on the control, as on the other tabs.
8. A row that can do nothing is not shown: Skill Set Switch on a controller, Item Notes outside Chinese and Spanish, Second Screen on a device with one screen. Vibration Strength and Graphics Driver are in the pack and stay hidden until the app has them.
9. Gameplay Preset switches every row of the first three sections plus Automap Markers and Enemy Health Percentage. Changing one row makes it Custom; the player's own mix is kept while they look at the other presets. It follows the game's Graphic Presets.
10. New players start with the original game, every extra off; before 2026-12-30 it was the other way round. Players who already have the app keep what they had ([plan](../plans/classic-by-default.md)).

## How it was built

- **Page:** `_CUSTOM_PAGE` in `dm/ios/tools/touch_layout.py` holds the sections and rows, `_CUSTOM_CHOICES` the number of values. Touch and controller have separate layouts, so each leaves out rows it can't use. Carousels are the game's own `CarouselWidget`. Never run its layout call again after it was built: it leaves ghost text.
- **Host:** `dm/host/dm_custom.c`. Old keys keep their names in the settings file. `q3d` is shown inverted as Dynamic Resolution. The old `eco_fps=1` is read as `fps_cap=30`. The preset is worked out from the rows and not saved.
- **Texts:** `dm/i18n/ui_text.tsv`, all five languages, measured with the game's font at 30 points: every one fits its line. That table is the source now, not the draft.
- **Framerate Cap** has the four values of upstream pull request 349, see step 2 of [the speed plan](../SPEED-PLAN.md).

## What the new switches do when off

| Switch | Off |
|---|---|
| Unlimited Stamina | Running drains stamina, the stamina bar and the row on the stats page are back. The game program is changed while loading, so it needs a restart. With touch the character always runs, because the original's run button exists only in controller mode |
| Free Identify, Free Town Portal | A scroll or tome is needed. The automatic loot filter shows them again. A portal skill already given in a running game stays until you leave that game |
| Unlimited Respecs | Akara's original rule: one reset per difficulty after the Den of Evil |
| Start Near Waypoint | You arrive where the original puts you |
| Vendor Restock Button | The button is gone; leave and come back, as in the original |
| Auto-Sort Gems and Runes | They stay in the inventory until you move them |
| Endgame Modes | No gates in Harrogath after Baal, no Elysium choice for a new character, three tabs in the Chronicle, no message after a boss. Kills are still counted. Off from the next game on |
| Quick Restart Button | The button is gone from the pause menu |
| Runeword Helper | Holding a socketed item shows what the original shows |

## Checked, and still to check

First start on the Thor (game 1.0.35, over the build of the day before): the pack was imported, the character was there, and both warm-up lists were kept (410 pipelines, 13 compute). No Vulkan errors in the log.

Done on the Mac: `scripts/check.sh`; every new switch on and off in a running game; the page in all six languages of that time (Russian is gone since 2026-12-30).

To do on the Thor and the Duo:

1. Every new switch on and off, Unlimited Stamina after a restart.
2. The page by touch and by controller: scrolling, holding left or right, Apply, Discard, Default.
3. A settings file and a save made before the change.
4. Framerate Cap: is 120 offered on a 120 Hz screen, and is 60 really 60 on 90 and 144 Hz?

## Not switchable

The wider stash, extra pages, Pouch and Chronicle stash hold items the original has no place for. Greater Rift, Boss Rush, Elysium mode, Kill Board, Quick Restart and the runeword list have switches since 2026-12-30. Every extra, with its author: [FEATURES.md](../FEATURES.md).
