# Screen drafts

Open the files in a browser. The bar on top switches between situations. Nothing here is game code. Every version is kept.

| Draft | Shows | Plan |
|---|---|---|
| [launcher-v2.html](launcher-v2.html), **approved 2026-12-30** | Start, Game Files, Building and Customize, on one screen, the Thor and the Duo | [launch-screens.md](../plans/launch-screens.md), [on-device-build.md](../plans/on-device-build.md) |
| [companion-v2.html](companion-v2.html), **approved 2026-12-30** | second screen while playing | [companion.md](../plans/companion.md) |
| [loading-v1.html](loading-v1.html), waits for the owner | loading screen: first start, every start, errors, one screen and two | [second-screen-round-2.md](../plans/second-screen-round-2.md) |
| [companion-v3.html](companion-v3.html), **Lights out chosen 2026-12-31** | second screen: map motion, sharp pictures, two dark looks outside a game | [second-screen-round-2.md](../plans/second-screen-round-2.md) |
| [companion-v4.html](companion-v4.html), **sharp pictures with larger numbers chosen, skills declined, 2026-12-31** | second screen: item sizes compared, three ideas for skill cells. The app moves each item further left of its number than the draft | [second-screen-round-2.md](../plans/second-screen-round-2.md#item-size-and-numbers) |
| [update-v2.html](update-v2.html), **approved 2027-01-01** | updating from inside the app: all eight screens in every situation, one screen and two, five languages. Can be clicked through from the new version to the finished update | [in-app-update.md](../plans/in-app-update.md#the-screens) |
| [update-v1.html](update-v1.html) | the same, but it counts on the notification when the restart isn't allowed | replaced by update-v2 |
| [setup-v1.html](setup-v1.html) | first idea: one setup page | replaced by launcher-v2 |
| [companion-v1.html](companion-v1.html) | first idea: empty space without ammunition | replaced by companion-v2 |

**What changed in version 2**

- One setup page became three screens: Start with the animated logo and Play, Game Files, Customize. They show at every start.
- Nintendo Switch files and pre-built files are two separate ways, each with its own check. Building has its own screen.
- On two screens all controls are on the bottom one. Everything works by controller: arrows, Enter for A, Escape for B, P for +, or a real controller.
- The ammunition slot stays at zero. Without a ranged weapon the potions and the portal are 20% larger.

A link can open a state: `launcher-v2.html#dev=thor&at=missing`, `#page=build&p=0.55&fast=1` (`fast` stops all motion), `companion-v2.html#hero=none`, `loading-v1.html#dev=thor&at=copy&look=drawn&p=0.4&play=1`, `companion-v3.html#at=menu&idle=lights` (`idle` is `ember`, `lights` or `old`; `t=0.5&hold=1` stops the map half way), `companion-v4.html#view=screen&cap=2.5&num=72&skills=no` (`skills` is `no`, `six`, `both` or `buff`), `update-v2.html#dev=thor&lang=es&at=news&v=again&pad=1` (`pad=1` shows what a controller has selected, `re=0` is without the second switch).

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
| `gate0.jpg` to `gate9.jpg` | the ten frames of `gate.jpg` without their border, sharpened and enlarged to 1920×1080 |
| `hp1-hd.png` and so on, `hp1-now.png` and so on | the potions, scrolls and quivers, sharpened, and as the app shows them today |
| `hp1-new.png` and so on | the same, as the app's own pack builder makes them (`dm/android/tools/gen_item_pics.py`) |
| `sk-….png` | `Spells/<class>/…SkillIcon`, 60 frames of 65 pixels, 68 apart |
| `gamebar` | the game's bar, cut from a screenshot of the Thor |
| `alegreya_sans_bold.ttf`, `alegreya_sans_medium.ttf` | not from the game: the app's own font, `dm/android/app/src/main/res/font/` |
| `menu.jpg` | a picture of the game's main menu |
| `padA`, `padB`, `padStart` | `controller/controllerbuttons/switch/buttonright`, `buttonbottom`, `buttonstart` |
| `unit0` to `unit7` | `automap/units`, 8 frames of 34 pixels, 36 apart |
| `map` | `automap/act5town/tiles`, 6 frames of 360 pixels, 364 apart, 3 per row |
| `LogoAnim.webm`, `logoloop.webm` | `hd/global/video/` |
| `Formal436BT.ttf`, `ExocetBlizzardOT-Medium.otf` | `hd/ui/fonts/` |

The sharpened pictures are made by `up.py` and `gate.py`, which are in `drafts/tools/` of the owner's copy together with the network and the browser test `drive.mjs`. How they work: [second-screen-round-2.md](../plans/second-screen-round-2.md#2-sharp-item-pictures).
