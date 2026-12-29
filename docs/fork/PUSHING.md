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

## Releases, later

Nobody but upstream has upstream's signing key, so an APK from this fork can never update an installed upstream app, and uninstalling that app deletes its saves. Before the first release, give the fork its own application ID (`-PdmAppId=`), so that both can be installed and saves can move through export and import. Create the signing key once and back it up: losing it puts your own players in the same position.
