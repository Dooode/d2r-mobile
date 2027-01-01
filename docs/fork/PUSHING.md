# From this checkout to GitHub

Code is written on one computer and pushed from another. Commits travel as one bundle file, on a drive. Replace `<user>` with your GitHub user name.

## 1. Once, on the computer where the code is written

Your public identity, for this repository only. The address is on github.com under Settings → Emails, "Keep my email addresses private".

```bash
git config user.name "<user>"
```
```bash
git config user.email "<number>+<user>@users.noreply.github.com"
```

## 2. Once, on the computer that pushes

1. On github.com, Settings → Emails: turn on "Keep my email addresses private" and "Block command line pushes that expose my email". Without the first, merging on GitHub puts your private address into the public history.
2. Install Git and the GitHub CLI, then sign in. The `workflow` permission is needed because the branch contains a CI file:
   ```bash
   gh auth login --hostname github.com --git-protocol https --web --scopes workflow
   ```
3. Fork, then clone your fork. Do this before upstream closes:
   ```bash
   gh repo fork jhaizhou-ops/d2r-mobile --clone=false --default-branch-only
   ```
   ```bash
   git clone https://github.com/<user>/d2r-mobile.git
   ```
   If upstream is already gone, create an empty public repository named `d2r-mobile`, clone it, and push `main` from the archive bundle first.

## 3. Each time

On the computer where the code is written:

```bash
scripts/handoff.sh <folder on the drive>
```

It runs every check and refuses to pack private files, private addresses or commits with the wrong identity. It writes the bundle and `LATEST.txt`, which names the bundle, the branch and the commit. On the computer that pushes, inside the clone:

```bash
git fetch "<path to the bundle>" <branch>:<branch>
```

Check that `git rev-parse <branch>` prints the commit from `LATEST.txt`, then:

```bash
git push origin <branch>
```
```bash
gh pr create --repo <user>/d2r-mobile --base main --head <branch>
```

**Always name your own repository with `--repo`.** Without it, and on the website, GitHub suggests the original project as the target.

When `check` is green:

```bash
gh pr merge <number> --repo <user>/d2r-mobile --merge
```

Never squash or rebase: that removes the original authors' commits. CI has no game files, so it shows one SKIP line (host and shared touch tests). The handoff script has already run those.

If no check starts, open the **Actions** tab of the fork and enable workflows. GitHub turns them off in new forks. Then close and reopen the pull request.

After the first merge: Settings → Rules → New branch ruleset for `main`: require a pull request (0 approvals), require the status check `check`, block force pushes.

## 4. Afterwards, on the computer where the code is written

Once:

```bash
git remote add origin https://github.com/<user>/d2r-mobile.git
```
```bash
git remote set-url --push origin DISABLED-push-from-the-other-computer
```

After each merge: `git fetch origin`, then start the next branch from `origin/main`.

## Releases

**The first one** has a [list of its own](plans/github-page.md#before-the-first-release).

**Application ID and signing key never change.** Android takes an update only with the same ID and the same key. The ID is `io.github.dooode.d2rmobile`, chosen by the owner on 2027-01-01 and the default in `build.gradle`. It differs from the original's `com.xiaoboluo.d2r`, because nobody but upstream has upstream's key: so both apps install side by side, and saves move through export and import.

**The key is only on the owner's own computer,** the one that publishes, in `~/d2r-signing`. It is made once, by `scripts/sign_release.sh`, at the first release. Back up the folder in two other places, and the password too. Without them nobody can ever update the app again. It is never in the repository, on GitHub, or in a chat with an assistant.

### Every release

**The front page and the setup guide are updated with every release,** in the same pull request as the new version number. Not before, or they promise what nobody can download. Not after, or players install something the page doesn't describe.

1. **Version.** Raise `versionName` and `versionCode` in `dm/android/app/build.gradle`. From now on `scripts/check.sh` fails at `page` until step 5, and at `news` until step 2.
2. **What is new?** Read the rows of [CHANGES.md](CHANGES.md) since the last release. Keep what a player notices, and of that only what ran on a device. **Write the three to five most important points into `dm/android/news.json`,** in all five languages, one line each. The app shows them under What's New before it updates. `important` is only for something like lost saves: the line turns orange and can't be skipped.
3. **Go through the pages:**

   | Part | Look at |
   |---|---|
   | What you get | Does a new feature belong here? There are six points: for a new one, join or drop another. Is every old one still true? |
   | Devices | New devices, frame rates from `perf/`, the graphics driver that works. The same in the setup guide's table of drivers |
   | Bring your own game, Get started | Game versions, free space, folder names, the words on the buttons |
   | Extras | New ones go into [FEATURES.md](FEATURES.md), with their author |
   | Questions and known problems | What did players ask since the last release? Take out what is fixed, add what is known and open |
   | Credits | New code from others, and its license |
   | Setup guide | Every word in bold is the app's own text: compare with `dm/i18n/android_text.tsv`. Does this release need the game files built again? |
   | Form for problems | Game versions, and whether the questions still fit |

4. **Pictures.** If a screen in them has changed, take new ones and replace the files in the release `assets`. Test characters only.
5. **Say that you looked:** put the new version into the first line of the page. The page stays at about 800 words.
6. `scripts/check.sh --strict --apk`, then the [handoff](#3-each-time) as always. **The app goes with it, unsigned:** `dm/android/python/make_bundle.sh app <folder>`, then `dm/android/tools/shell_apk.sh unsigned -PdmBuilder=<folder>/parts`. Put it into the handoff folder as `D2RMobile-android-unsigned.apk`, with `update.in.json` from the same place, `scripts/sign_release.sh`, `apksigner.jar` from the Android build tools, the release notes and the pictures. `RELEASE-WITH-QWEN.md` in that folder has the remaining steps for the owner and a small local model, one prompt per step; change the version number in it. On the other computer **the owner** signs it, and installs that very file on a device before it is published:
   ```bash
   handoff/sign_release.sh handoff/D2RMobile-android-unsigned.apk handoff/apksigner.jar
   ```
   It also writes `update.json`, with the size and checksum of the signed app.
7. **The release on GitHub** has three files: the APK, always under the same name, its `.sha256`, and `update.json`. **The tag is `v` and the version,** for example `v2.4.0`. It isn't marked as a pre-release: only then does `releases/latest` find it. The app looks for its updates in exactly these places ([how](plans/in-app-update.md#how-it-is-built)), so a release without `update.json` reaches nobody who has the app. The release `assets` with the pictures stays a pre-release. **Release notes:** the same points as in step 2, what to do about the game files, and the devices it was tested on.
8. **After publishing,** open the page on GitHub once: links, pictures, download, form. **Then update once from inside the app,** from the version before.

A release without anything new for players still needs steps 1, 5 and 8.
