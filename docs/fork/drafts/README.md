# Screen drafts

Open the files in a browser. The bar on top switches between situations. Nothing here is game code. Every version is kept.

| Draft | Shows | Plan |
|---|---|---|
| [launcher-v2.html](launcher-v2.html), **approved 2026-12-30** | Start, Game Files, Building and Customize, on one screen, the Thor and the Duo | [launch-screens.md](../plans/launch-screens.md), [on-device-build.md](../plans/on-device-build.md) |
| [companion-v2.html](companion-v2.html), **approved 2026-12-30** | second screen while playing | [companion.md](../plans/companion.md) |
| [setup-v1.html](setup-v1.html) | first idea: one setup page | replaced by launcher-v2 |
| [companion-v1.html](companion-v1.html) | first idea: empty space without ammunition | replaced by companion-v2 |

**What changed in version 2**

- One setup page became three screens: Start with the animated logo and Play, Game Files, Customize. They show at every start.
- Nintendo Switch files and pre-built files are two separate ways, each with its own check. Building has its own screen.
- On two screens all controls are on the bottom one. Everything works by controller: arrows, Enter for A, Escape for B, P for +, or a real controller.
- The ammunition slot stays at zero. Without a ranged weapon the potions and the portal are 20% larger.

A link can open a state: `launcher-v2.html#dev=thor&at=missing`, `#page=build&p=0.55&fast=1` (`fast` stops all motion), `companion-v2.html#hero=none`.

## The game's art

**It is not in the repository,** because the repository is public. Without it the drafts use simple drawings. For the launch screens that is also what players see on their very first start.

To see the real art, copy the files into a folder outside the repository, with a folder `art` beside them. The owner's copy is `drafts/` in the project folder; its `renders/` has pictures of every screen. `art` holds pictures read from your own game files with `dm/ios/tools/romfs_art.py`:

| File in `art/` | Game path below `hd/global/ui/` |
|---|---|
| `hp1` to `hp5`, `mp1` to `mp5`, `rvs`, `rvl` | `items/misc/potion/`, names from the game's `hd/items/items.json` |
| `tbk`, `tsc`, `aqv`, `cqv`, `jav` | `items/misc/book/town_portal_book`, `scroll/town_portal_scroll`, `quiver/arrows`, `quiver/bolts`, `items/weapon/javelin/javelin` |
| `belt`, `panel`, `logo` | `panel/hud_02/belt_popped_row`, `controller/panel/options/panel_options_bg`, `frontend/hd/final/frontend_logo` |
| `btn0` to `btn3` | `frontend/hd/final/frontend_buttonmed`, 4 frames of 235 pixels, 241 apart |
| `lbtn0` to `lbtn3`, `divider` | `frontend/hd/final/frontend_buttonlarge`, 4 frames of 304 pixels; `frontend_divider` |
| `pbtn0` to `pbtn3`, `pause` | `controller/panel/escapemenu/escapeoptions_button`, 4 frames of 330 pixels; `escapeoptionsbg` |
| `card`, `dark`, `modal`, `stone` | `frontend/hd/final/cinematics/cinematicsbg`, `frontend/hd/final/frontend_difficultymodal`, `panel/modals/modal_no_title_bg`, `controller/frontend/mainmenu/console_selectedcharacter_card_bg` |
| `gate.jpg`, `bar`, `barframe` | `loading/loadingscreen_blank`, 10 frames of 800 pixels, 804 apart, saved 800 apart; `loadingbar`, `loadingbar_border` |
| `padA`, `padB`, `padStart` | `controller/controllerbuttons/switch/buttonright`, `buttonbottom`, `buttonstart` |
| `unit0` to `unit7` | `automap/units`, 8 frames of 34 pixels, 36 apart |
| `map` | `automap/act5town/tiles`, 6 frames of 360 pixels, 364 apart, 3 per row |
| `LogoAnim.webm`, `logoloop.webm` | `hd/global/video/` |
| `Formal436BT.ttf`, `ExocetBlizzardOT-Medium.otf` | `hd/ui/fonts/` |
