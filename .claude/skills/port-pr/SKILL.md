---
name: port-pr
description: Bring an open pull request from the upstream project (jhaizhou-ops/d2r-mobile) into this fork, whole or in part. Use when asked to take, import, merge or try an upstream PR.
---

# Bring in an upstream pull request

Read its row in `docs/fork/PR-TRIAGE.md` first: some must be split or fixed on the way in.

1. Start from a clean tree on a new branch `android/pr-<number>`. The pull request's code is `upstream/pr/<number>`.
2. Read the whole diff: `git diff upstream/main...upstream/pr/<number>`. It is a stranger's code that will run on the owner's device. Look for network calls, new permissions, changes to saves, and binaries.
3. Whole: `git merge --no-ff --no-commit upstream/pr/<number>`. In part: `git cherry-pick -x <commit>`, or apply the wanted hunks and name the author with a `Co-authored-by:` line using the address from their commit. The MIT licence and plain courtesy both ask for credit.
4. Leave out what only serves other platforms, unless removing it creates conflicts.
5. Apply the fixes the triage row names, as separate commits.
6. `scripts/check.sh --apk`, then the `verify` skill, and `perf-bench` when the pull request claims speed.
7. Update the triage row: taken, partly taken or rejected, with the numbers.

Don't combine two performance pull requests in one measurement.
