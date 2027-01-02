# D2R Mobile, Android fork

This fork of jhaizhou-ops/d2r-mobile ships Android only. The aim is the best performance and app experience on two Snapdragon handhelds: the Retroid Pocket Duo (Adreno 722) and the AYN Thor Max.

## Commands

- `scripts/check.sh` runs every test, in about a minute. Run it before calling a change done. `--apk` also builds the debug APK. A SKIP line means that part was not checked, so say so.
- `source scripts/env.sh && bash dm/android/tools/shell_apk.sh -PdmAppId=com.xiaoboluo.d2r.dev` builds only the APK, into `$DM_ROOT/build/android_shell/`. The `.dev` ID installs beside the real app, which keeps the player's saves out of reach of test builds.

## Rules, and why

- Don't delete or tidy `dm/ios`. The Android build compiles its touch code and runs its generators. Other platforms' code stays until the open upstream pull requests we want are in, because removing it makes each of them conflict.
- Keep `dm/PRODUCT` unchanged unless the import pack's contents change. The app refuses a pack with a different code, and rebuilding and copying one takes the player a long time.
- Don't change a pipeline's state or key without checking warm-up. A changed key makes every saved warm-up list useless, and the first fights stutter again.
- Turn a GPU workaround on per model and driver in `xbg_adreno_policy.h`, never for a whole family. The dispatch guard fixes the 722 and turns the 730's picture black.
- After every `adb shell` loop or trace, check that nothing of yours still runs on the device: `adb shell ps -A -o USER,PID,TIME,ARGS | grep '^shell'`. A stuck `tr` once took the render thread's core for five hours and spoiled a night's figures.
- Nothing runs on a handheld for a test without `scripts/cool.sh` beside it, also when the owner plays. The owner's limits: fan on above 65 °C, not over 80 °C except for a peak of about a second, as when a level loads. `scripts/bench.sh` starts it by itself. AYN turns the fan off with the screen, whatever the temperature: with the screen off, the Thor once reached 95 °C.
- A performance claim needs numbers from a device: same scene, same build otherwise, fixed 3D scale. Use the `perf-bench` skill. Desktop runs and upstream's numbers for other phones don't count as proof.
- Game files, keys, saves and anything generated from them stay outside the repository, in `$DM_ROOT`. The repository is public.
- Player-visible text goes in `dm/i18n/ui_text.tsv` with both languages, then regenerate with `python3 dm/ios/tools/dm_i18n.py --header > dm/host/dm_i18n_tab.h`.
- New comments and docs are in English only. Leave the existing Chinese ones, so that upstream pull requests still merge.
- Keep the repository on a Mac-formatted disk. On exFAT, macOS adds `._` files inside `.git`, and `git gc` fails.
- Edit and build in a clone on the computer's internal disk, then fetch into the repository on the external drive and compare the files. That drive once replaced the end of a saved file with old data, without an error.
- Don't build two import packs from one checkout at the same time. Both write `dm/ios/Gen`, and one deletes the other's pictures. Use a second clone.
- Every release on GitHub updates the front page and the setup guide in the same pull request as the new version number, by the steps in `docs/fork/PUSHING.md`, "Every release". For most players the page is all they read: it must not promise what the release lacks, or leave out what it brings. Only what ran on a device goes on it. `scripts/check.sh` fails when the version changed and the page wasn't looked at.
- Never push from this checkout. The owner pushes from another computer, from a bundle made by `scripts/handoff.sh`.

## Where to look

- Setting up another computer, the test app and its packs: `docs/fork/README.md`
- What is planned, in which order, and how an update is tested: `docs/fork/ROADMAP.md`, one plan each in `docs/fork/plans/`
- What we changed against upstream: `docs/fork/CHANGES.md`. Add an entry in the same commit as a change
- Measurements on our devices, failed ideas included: `docs/fork/perf/`. What still has to be measured, in one session: `docs/fork/TEST-SESSION.md`
- The front page, the setup guide, the form for problems, and what the first release still needs: `docs/fork/plans/github-page.md`
- Decisions on upstream pull requests: `docs/fork/PR-TRIAGE.md`. What to do next, and how to judge it: `docs/fork/SPEED-PLAN.md`
- Upstream's Android measurements, including ideas that failed: `docs/android-notes/`. Search there before trying an optimization.
- How the port works: `dm/README.md`, `dm/android/README.md`
