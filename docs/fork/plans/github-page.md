# GitHub page and first release

**State, 2027-01-01:** everything for the first release, 2.4.0, is on the branch `android/release-2.4.0`: the pages in their final places, the application ID, the licences, the version. The owner publishes it from another computer with a local model. What is left is the [list for the first release](#before-the-first-release).

**Wanted by the owner:** a good page that isn't too long, built the way comparable projects do it, and kept up to date with every release.

| What | File |
|---|---|
| Front page | [README.md](../../../README.md) |
| Setup guide for players | [docs/SETUP.md](../../SETUP.md) |
| Form for problems | [problem.yml](../../../.github/ISSUE_TEMPLATE/problem.yml), with a link to the original project for iPhone, Mac and HarmonyOS |
| The original's front page | [docs/UPSTREAM.md](../../UPSTREAM.md) |

`scripts/page_check.py` checks the links of the first two.

## Decided

- **About 800 words, nine parts:** top, bring your own game, what you get, devices, get started, extras, questions and known problems, take part, credits and legal. A visitor learns from the first screen what it is, whether it runs on their device, and where to get it. Everything longer is on a linked page. For comparison: DevilutionX has about 530 words, Ship of Harkinian 740, the original d2r-mobile 8,000 with its install steps more than halfway down.
- **Only finished features are on the page** (owner). What isn't proven on a device is left out or named as open.
- **Published only when graphics drivers work on all three of the owner's devices** (owner): AYN Thor Max, Retroid Pocket Duo, AYN Odin 3 Max. Results are in the table of [drivers.md](drivers.md). On 2027-01-01 the owner decided that the Duo with its own driver is enough, because the page says so.
- **The name is "D2R Mobile for Android handhelds",** although the app's start screen says "Diablo 2 Mobile": Diablo is Blizzard's trademark and stays out of the project's name.
- **The classic game first.** Extras get one paragraph and the link to [FEATURES.md](../FEATURES.md), where each one names its author.
- **How AI was used is said openly,** in two sentences. Two similar projects, Zelda 64: Recompiled and Unleashed Recompiled, put a position against AI near their top, so some visitors will look for ours.
- **Pictures are never in the repository,** because they show the game. They are files of a release named `assets`, as in the original project.
- **"Get started" keeps its name:** the button Open Guide in the app leads to `#get-started`.
- **The form asks nine things.** The diagnostics file answers some of them too, but there is none when the game doesn't start. It holds the names of the player's characters, so the form and the guide say that.

## Before the first release

Each line has to be true on that day. Otherwise the sentence comes off the page.

**The app**

- [x] Graphics driver: right with a Turnip on the Thor and the Odin, and with its own driver on the Duo. Enough for the owner
- [x] **Building game files: done once by the app itself on a device.** On the Thor Max on 2027-01-01, game 1.0.35: 7 minutes 4 seconds, every file the same as on the Mac, and the game starts with them ([figures](on-device-build-phase-3.md#checked-on-the-thor-max)). The app as players get it did the same in an emulator only
- [ ] "The classic game": [compared side by side](classic-by-default.md) with a PC or a Switch
- [ ] The game played from an SD card
- [x] Its own application ID: `io.github.dooode.d2rmobile`
- [x] [Updates from inside the app](in-app-update.md): on the Thor and in an emulator, from a test server. The release needs its file `update.json`; the first update from the real page comes with the second release
- [ ] The signing key, made by the owner on the computer that publishes, with two backups ([why](../PUSHING.md#releases))
- [x] The licences of everything inside the app: `res/raw/notices.txt`, written by `gen_notices.py`, and the texts in `builder.zip`. Open since the original project: nobody knows who wrote the seven changes that let the game run offline, or under which licence ([DERIVED.md](../../DERIVED.md))
- [ ] Google's developer verification: does the owner register the app? In 2027 it becomes necessary worldwide for installing **and updating** on devices with Google's certificate ([what it means](in-app-update.md#challenges)). Look on each device whether it has one: Play Store, Settings, About

**The page**

- [ ] Three pictures in a release named `assets`, **marked as a pre-release**, or GitHub may take it for the latest one and the Download link leads there: `two-screens.jpg`, `touch.jpg`, `graphics-driver.jpg`. Test characters only, no name of a real one
- [x] The original front page is `docs/UPSTREAM.md`, the two drafts are in their final places
- [ ] Issues are on: Settings, General, Features. New forks have them off
- [ ] The short description and the topics of the repository are set, on the right side of its page
- [ ] After pushing: every link, every picture and the form, opened once on GitHub

## With every release after that

The steps are in [PUSHING.md](../PUSHING.md#every-release). `scripts/check.sh` fails when the app has a new version and the page hasn't been looked at for it.
