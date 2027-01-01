# GitHub page and first release

**State, 2027-01-01:** the front page, a setup guide for players and the form for reporting a problem are written and approved by the owner. Nothing is published. What is left is the [list for the first release](#before-the-first-release).

**Wanted by the owner:** a good page that isn't too long, built the way comparable projects do it, and kept up to date with every release.

| What | Draft | Final place |
|---|---|---|
| Front page | [github-page/README.md](../github-page/README.md) | `README.md` |
| Setup guide for players | [github-page/SETUP.md](../github-page/SETUP.md) | `docs/SETUP.md` |
| Form for problems | [problem.yml](../../../.github/ISSUE_TEMPLATE/problem.yml), with a link to the original project for iPhone, Mac and HarmonyOS | the same |

The links in both drafts start from their final places, so they are dead in the drafts. `scripts/page_check.py` checks them as if the files were there already.

## Decided

- **About 800 words, nine parts:** top, bring your own game, what you get, devices, get started, extras, questions and known problems, take part, credits and legal. A visitor learns from the first screen what it is, whether it runs on their device, and where to get it. Everything longer is on a linked page. For comparison: DevilutionX has about 530 words, Ship of Harkinian 740, the original d2r-mobile 8,000 with its install steps more than halfway down.
- **Only finished features are on the page** (owner). What isn't proven on a device is left out or named as open.
- **Published only when graphics drivers work on all three of the owner's devices** (owner): AYN Thor Max, Retroid Pocket Duo, AYN Odin 3 Max. Results are in the table of [drivers.md](drivers.md).
- **The name is "D2R Mobile for Android handhelds",** although the app's start screen says "Diablo 2 Mobile": Diablo is Blizzard's trademark and stays out of the project's name.
- **The classic game first.** Extras get one paragraph and the link to [FEATURES.md](../FEATURES.md), where each one names its author.
- **How AI was used is said openly,** in two sentences. Two similar projects, Zelda 64: Recompiled and Unleashed Recompiled, put a position against AI near their top, so some visitors will look for ours.
- **Pictures are never in the repository,** because they show the game. They are files of a release named `assets`, as in the original project.
- **"Get started" keeps its name:** the button Open Guide in the app leads to `#get-started`.
- **The form asks nine things.** The diagnostics file answers some of them too, but there is none when the game doesn't start. It holds the names of the player's characters, so the form and the guide say that.

## Before the first release

Each line has to be true on that day. Otherwise the sentence comes off the page.

**The app**

- [ ] Graphics driver: adding one, using it, removing it and going back to the device's own works on all three devices. **The Duo has no Turnip that draws everything right so far,** it is right with its own driver. The owner decides whether that is enough
- [ ] Building game files: done once by the app itself on each device. So far it ran in an emulator only
- [ ] "The classic game": [compared side by side](classic-by-default.md) with a PC or a Switch
- [ ] The game played from an SD card
- [ ] Its own application ID, so that it installs beside d2r-mobile, and a signing key with a backup ([why](../PUSHING.md#releases))
- [ ] The licences of everything inside the app
- [ ] Google's developer verification: does the owner register the app? In 2027 it becomes necessary worldwide for installing **and updating** on devices with Google's certificate ([what it means](in-app-update.md#challenges)). Look on each device whether it has one: Play Store, Settings, About

**The page**

- [ ] Three pictures in a release named `assets`, **marked as a pre-release**, or GitHub may take it for the latest one and the Download link leads there: `two-screens.jpg`, `touch.jpg`, `graphics-driver.jpg`. Test characters only, no name of a real one
- [ ] The original front page moves to `docs/UPSTREAM.md`, so that iPhone, Mac and HarmonyOS readers still find it. `LEGACY_DEVICES.md`, `MAC.md` and `OLDER_SYSTEMS.md` link to its list of devices. `README.es.md` and `README.zh-CN.md` describe the original too: link them from there
- [ ] The two drafts move to their final places, and the folder `docs/fork/github-page` goes away
- [ ] Issues are on: Settings, General, Features. New forks have them off
- [ ] The short description and the topics of the repository are set, on the right side of its page
- [ ] After pushing: every link, every picture and the form, opened once on GitHub

## With every release after that

The steps are in [PUSHING.md](../PUSHING.md#every-release). `scripts/check.sh` fails when the app has a new version and the page hasn't been looked at for it.
