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

1. On github.com, open `jhaizhou-ops/d2r-mobile` and press **Fork**. Do this before upstream closes. If it is already gone, create an empty public repository named `d2r-mobile` instead, and in part 3 push `main` from the archive bundle first.
2. Clone the fork:
   ```bash
   git clone https://github.com/<user>/d2r-mobile.git
   ```
3. In the fork, open the **Actions** tab and enable workflows. GitHub turns them off in new forks.
4. Settings → Rules → New branch ruleset for `main`: require a pull request (0 approvals), require the status check `check` (it can be chosen after its first run), block force pushes.

If you sign in with a token instead of a browser or SSH, it needs the `workflow` permission, because the branch contains a CI file.

## 3. Each time

On the computer where the code is written:

```bash
scripts/handoff.sh <folder on the drive>
```

It runs every check and refuses to pack private files, private addresses or commits with the wrong identity. Then on the computer that pushes, inside the clone (the script prints these lines with the real names):

```bash
git fetch "<path to the bundle>" android/foundation:android/foundation
```
```bash
git push origin android/foundation
```

Open a pull request on GitHub. **GitHub suggests the original project as its target: change "base repository" to your fork.** When `check` is green, merge with "Create a merge commit", which keeps the original authors' commits.

CI has no game files, so it shows one SKIP line (host and shared touch tests). The handoff script has already run those.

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
