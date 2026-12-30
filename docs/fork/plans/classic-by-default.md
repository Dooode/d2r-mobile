# Classic by default, extras by choice

**Wanted by the owner, 2026-12-30:** this fork stands for the classic Diablo II: Resurrected experience. The custom features other contributors have built stay available, and the player turns them on.

**Verdict:** possible. The switches exist since the new Custom tab. What is missing: the defaults are the wrong way round, and a few extras have no switch.

**In one sentence, for every page and text:** *The classic game on your handheld. Extras from the community are there when you want them.*

## State, 2026-12-30

Built on branch `android/classic` (66de122): steps 1 to 4. Step 5, the page, stays a draft until the first release. Step 6 needs a drawing first.

| | |
|---|---|
| Seen in the running game on a Mac | first start without saves gives the classic game and writes the file; both pause menus with and without Quick Restart and Deposit; three or four tabs in the Chronicle, also with the controller; mode page with and without Elysium; Custom page; runeword list; switching the preset during a game |
| Tests only | an earlier version's player keeps the extras; importing saves into an empty app starts classic |
| Code read only | gates in Harrogath: no character here has completed Hell |
| Open | everything on a device, and the hour side by side with a PC or Switch |

Different from the plan:

- "Deposit" in the controller's pause menu ignored its switch. It follows it now.
- Switching Endgame Modes on works at once in a running game. Off works from the next game on, because a rift may be open.
- Importing saves into a freshly installed app gives the classic game, although characters are there then: the app writes the settings file before the import.
- When the Chronicle opens, its fourth tab is there for one frame before it goes.

## Today and then

| | Today | Then |
|---|---|---|
| New player | Gameplay Preset is ENHANCED: 19 rule changes and helpers are on | ORIGINAL: all off |
| Dark Area Brightness | BRIGHTEST, up to 4x | ORIGINAL |
| Order in the preset row | ENHANCED, ORIGINAL, CUSTOM | ORIGINAL, ENHANCED, CUSTOM |
| Button "Default" on the page | turns everything on | turns everything off |
| Greater Rift, Boss Rush, Elysium, Kill Board, Quick Restart, Runeword list | always there | own switches, off |
| Player who already has the app | – | nothing changes |

D2R Dev on the Thor already runs with all 19 off (settings file read on 2026-12-30), so the owner's own game is the first test of this.

**Not touched:** touch controls and the layout for fingers, controller support, frame rate, 3D resolution, saves, language, fixes. They bring the game to the handheld and don't change it.

## Extras that show up even with ORIGINAL

| Extra | What a player notices today | New switch, section Game Rules |
|---|---|---|
| Greater Rift | a red portal in Harrogath after Baal in Hell | **Endgame Modes** |
| Boss Rush | a second gate in Harrogath after Baal | **Endgame Modes** |
| Elysium | a checkbox when creating a character | **Endgame Modes** |
| Kill Board | a fourth tab in the Chronicle, and a message after each boss | **Endgame Modes** |
| Quick Restart | a button in the pause menu | **Quick Restart** |
| Runeword list | a long press on an item with sockets | **Runeword Helper** |

- Endgame Modes is one switch, because the four belong together. It works from the next game on.
- An Elysium character stays one, and earned rift rewards stay. The switch only hides the ways in.
- **The storage stays in every mode:** 14 columns, 5 personal and 5 shared pages, Trove, Pouch, Chronicle stash. Items in there have no place in the original stash, so an off switch could make them unreachable. The Custom tab and the GitHub page say so openly. Possible later: a switch that works only while all of it is empty.

## Existing players keep their game

A changed default must never change a running game by itself.

- Classic applies only when there is **no settings file and no character**.
- No file, but characters: the old defaults are written into the file once.
- A file without some of the keys: a missing key means the old default, as today.
- `merc_pot` has its own rule in `load_once` (`merc_pot_v2`) and needs the same treatment.

## Steps

1. **Defaults** in `dm/host/dm_custom.c`, with the rule above. No pack needed.
2. **Three switches:** `endgame`, `quick_restart`, `runeword`. In the host: `dm_rift.c`, `dm_bossrush.c`, `dm_elysium.c`, `dm_runeword.c`, and hiding the button, the tab and the checkbox. `dm_kills.c` is part of the pack's code, so that change waits for the pack.
3. **Page:** three rows, the new order of the preset, its two descriptions. In `touch_layout.py` and `ui_text.tsv`, so it goes into the [one further pack](../ROADMAP.md#one-more-pack-not-four).
4. **`docs/fork/FEATURES.md`:** every extra with what it does, its switch, its default and **who built it**, with a link to the pull request. From [PR-TRIAGE.md](../PR-TRIAGE.md), [CHANGES.md](../CHANGES.md) and upstream's README. Git alone isn't enough: upstream often commits contributions under its own name.
5. **GitHub page:** the classic game first, then the extras as a list with names. [Draft](../github-page/README.md) changed on 2026-12-30.
6. **Launch screens, Customize:** a row "Gameplay" with Original and Enhanced, so nobody has to look for the extras. Needs a drawing first, because the approved draft doesn't have it.

## A rule for everything new

Whatever changes the original's rules, or plays part of the game for the player, gets a switch, is **off** for new players, and names its author. This also holds for pull requests we take over.

What this means for the other plans:

| Plan | Default |
|---|---|
| [Second screen companion](companion.md) | on: it shows what the game shows. Its town portal button follows Free Town Portal, so it uses a scroll |
| [Cutscenes and intro](intro-and-cutscenes.md) | on: they are part of the original |
| [Vibration](vibration.md) | on: the original has it too |
| [Drivers](drivers.md) | system driver |

## Tests

- `dm_custom.c`: no file and no character gives ORIGINAL, no file with a character gives ENHANCED and writes the file, a file without the new keys keeps the old behavior, saved choices stay.
- Endgame Modes off: no gate in Harrogath after Baal, no checkbox, three tabs in the Chronicle, no message after a boss. Turned on again: everything is back, with the old counts.
- An Elysium character made before keeps its drops with the switch off.
- Side by side with the unchanged game on a PC or Switch, ORIGINAL, one hour from a new character to the Den of Evil: note every difference that isn't in the "Not touched" list. That list decides whether we may write "classic" on the front page.
- Both devices: a first start with an empty app, and an update over an app with characters.
