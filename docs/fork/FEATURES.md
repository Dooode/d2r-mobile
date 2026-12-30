# Extras, and who built them

**The classic game on your handheld. Extras from the community are there when you want them.**

A new player starts with the original game: every extra on this page is off. Turn them on in the game under **Options → Custom**, one by one, or all rule changes and helpers at once with **Gameplay Preset → ENHANCED**. Back to **ORIGINAL** turns them off again.

- **You already played an earlier version?** Nothing changes for you: extras that were on stay on.
- **You reinstalled the app?** It starts as the original game, also when you then import your saves. Your characters keep everything they have.

Unless the last column says otherwise, an extra was built by [jhaizhou-ops](https://github.com/jhaizhou-ops), the author of [d2r-mobile](https://github.com/jhaizhou-ops/d2r-mobile). Most of the switches were added here.

## Game rules

| Extra | What it does | Built by |
|---|---|---|
| **Endgame Modes** | One switch for the four below. Turned off, the ways in disappear with the next game; an Elysium character stays one, and earned rewards stay | |
| – Greater Rift | 100 levels against the clock, through a red portal in Harrogath once Hell is completed. Rewards are skill and stat points and mercenary equipment | jhaizhou-ops, with reports and diagnosis by Joe Hu |
| – Boss Rush | 12 stages of bosses, once Hell is completed | jhaizhou-ops; no duplicate boss: [yyan160, 361](https://github.com/jhaizhou-ops/d2r-mobile/pull/361) |
| – Elysium | A choice when you create a character: many more Unique and Set items and runes | jhaizhou-ops; summoning statues drop again: [yyan160, 371](https://github.com/jhaizhou-ops/d2r-mobile/pull/371) |
| – Kill Board | A fourth tab in the Chronicle with kills, times and drops of every boss, and a message after each boss | jhaizhou-ops |
| **Unlimited Stamina** | Running never drains stamina. After a restart | jhaizhou-ops |
| **Free Identify** | No scroll or tome needed | jhaizhou-ops |
| **Free Town Portal** | No scroll or tome needed | jhaizhou-ops; fix: [vertanom, 196](https://github.com/jhaizhou-ops/d2r-mobile/pull/196) |
| **Unlimited Respecs** | Akara resets stats and skills as often as you like | jhaizhou-ops |
| **Start Near Waypoint** | Every game starts beside the town's waypoint | jhaizhou-ops |
| **Vendor Restock Button** | New stock without leaving the shop | jhaizhou-ops |
| **Quick Restart Button** | Saves and starts a new game from the pause menu | jhaizhou-ops |
| **Runeword Helper** | Hold a socketed item to see the runewords it can become, and make one | jhaizhou-ops |

## Automation

| Extra | What it does | Built by |
|---|---|---|
| **Auto-Drink Potions** | Healing below 50% Life, rejuvenation below 30%, mana below 30% | jhaizhou-ops |
| **Auto-Heal Mercenary** | The same for your mercenary's Life | jhaizhou-ops |
| **Auto-Fill Belt** | Potions from the ground and the inventory | jhaizhou-ops |
| **Auto-Pickup Gems and Runes** | Into the Pouch, runes up to Ko. What is in the Pouch moves to the stash when you open it, also after you turn this off | jhaizhou-ops; full stacks are left alone: [yyan160, 272](https://github.com/jhaizhou-ops/d2r-mobile/pull/272) |
| **Auto-Sort Gems and Runes** | Into the Trove tab of the stash | jhaizhou-ops |
| **Auto-Recast Buffs** | Renews expired buffs when you stand still | jhaizhou-ops |

## Loot

| Extra | What it does | Built by |
|---|---|---|
| **Auto-Filter Loot** | Turns the game's own loot filter on from Nightmare. Your own rules always win | jhaizhou-ops, [319](https://github.com/jhaizhou-ops/d2r-mobile/pull/319) |
| **Loot Light Beams** | A beam and a sound for valuable drops | jhaizhou-ops |
| **Loot Vibration** | For valuable drops | jhaizhou-ops; on Android: [yyan160, 290](https://github.com/jhaizhou-ops/d2r-mobile/pull/290) |
| **Deposit Button** | Stores gems, runes, Unique and Set items in one step. In the inventory, and in the pause menu with a controller | jhaizhou-ops |
| **Item Notes** | Notes and classic names on items. Only in Chinese and Spanish, after a restart | jhaizhou-ops |

## On the screen

| Extra | What it does | Built by |
|---|---|---|
| **Automap Markers** | Exits, waypoints and quest goals | jhaizhou-ops |
| **Enemy Health Percentage** | Life as a number beside the health bar | jhaizhou-ops; switch: [yyan160, 312](https://github.com/jhaizhou-ops/d2r-mobile/pull/312) |
| **Camera View** | Over the shoulder or first person, experimental. Not part of the preset | jhaizhou-ops and [yyan160, 165](https://github.com/jhaizhou-ops/d2r-mobile/pull/165), [185](https://github.com/jhaizhou-ops/d2r-mobile/pull/185) and [315](https://github.com/jhaizhou-ops/d2r-mobile/pull/315) |
| **Dark Area Brightness** | Dungeons and nights up to 2x or 4x brighter. Not part of the preset | after [vickwv, 112](https://github.com/jhaizhou-ops/d2r-mobile/pull/112); three levels: [yyan160, 206](https://github.com/jhaizhou-ops/d2r-mobile/pull/206) |

## Always there, and not in the original

- **More storage.** The stash is 14 columns wide, with 5 personal and 5 shared pages, the Trove, the Pouch and a Chronicle stash with a place for every Unique and Set item. It has no switch: the original has no place for what is in there, so turning it off could put your items out of reach. By jhaizhou-ops, with fixes by [vertanom, 152](https://github.com/jhaizhou-ops/d2r-mobile/pull/152), [n2ray, 158](https://github.com/jhaizhou-ops/d2r-mobile/pull/158) and [rhotov, 200](https://github.com/jhaizhou-ops/d2r-mobile/pull/200).
- **What brings the game to a handheld:** touch controls, controller layouts, frame rate and resolution settings, vibration in combat with a strength you choose, saving when you leave the app, export and import of saves.

## For everything new

Whatever changes the original's rules, or plays part of the game for the player, gets a switch, is off for new players, and names its author on this page. That also holds for pull requests we take over: [PR-TRIAGE.md](PR-TRIAGE.md).
