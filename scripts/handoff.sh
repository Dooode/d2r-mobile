#!/bin/bash
# Pack finished commits into one file for the computer that pushes: scripts/handoff.sh <folder>
# It refuses when: something is uncommitted, a commit carries the wrong identity, a private path or address is in the
# changes, a private file was ever added, or any check fails or is skipped. Nothing is uploaded.
set -eu
cd "$(dirname "$0")/.."
stop() { echo "handoff stopped: $*" >&2; exit 1; }
[ $# = 1 ] && [ -d "$1" ] || stop "give an existing folder, for example on the drive you carry over"
out=$1; branch=$(git branch --show-current)
[ -n "$branch" ] && [ "$branch" != main ] || stop "switch to a work branch (not main)"
[ -z "$(git status --porcelain)" ] || stop "commit or set aside your changes first"
[ ! -e "$(git rev-parse --git-path MERGE_HEAD)" ] || stop "a merge is unfinished"

# Commits made here: everything on this branch that upstream (its branches and pull requests) or the fork doesn't have.
ours=(HEAD --not --remotes)
[ -n "$(git rev-list -1 "${ours[@]}")" ] || stop "no new commits on $branch"
me=$(git config --local user.email || true)
case $me in *@users.noreply.github.com) ;; *) stop "set the public identity for this repository first (docs/fork/PUSHING.md, part 1)" ;; esac
wrong=$(git log --format='%h %ce %s' "${ours[@]}" | awk -v me="$me" '$2 != me')
[ -z "$wrong" ] || stop "these commits were not made with $me:
$wrong"
global=$(git config --global user.email || true)
if [ -n "$global" ] && [ "$global" != "$me" ]; then
  [ -z "$(git log --format='%ae' "${ours[@]}" | grep -Fx -- "$global" || true)" ] || stop "a commit's author is this computer's default address, not the public one"
  ! git log -p -c --format=%B "${ours[@]}" | grep -qF -- "$global" || stop "this computer's default address appears in a change or message"
fi
! git log -p -c --format=%B "${ours[@]}" | grep -v '^ *-' | grep -qF -- "$HOME/" || stop "a path from this computer ($HOME/) appears in a change or message"
private=$(git log --diff-filter=A --name-only --format= "${ours[@]}" | grep -iE '\.(keys|nsp|xci|nca|nso|d2s|d2i|apk|aab|keystore|jks|p12|xgs|data)$' || true)
[ -z "$private" ] || stop "private files were added at some point in these commits:
$private"

scripts/check.sh --strict
[ -z "$(git status --porcelain)" ] || stop "the checks changed tracked files"

file=$out/d2r-mobile-$(echo "$branch" | tr / -)-$(git rev-parse --short HEAD).bundle
git bundle create --quiet "$file" "refs/heads/$branch"
git bundle verify --quiet "$file"
# Read on the other computer, by a person or by the assistant that pushes (docs/fork/PUSHING.md)
printf 'BUNDLE=%s\nBRANCH=%s\nCOMMIT=%s\n' "$(basename "$file")" "$branch" "$(git rev-parse HEAD)" > "$out/LATEST.txt"
echo
git log --oneline "${ours[@]}" | head -20
echo
echo "Ready: $file (described in LATEST.txt)"
echo "On the other computer, in its clone of the fork (docs/fork/PUSHING.md, part 3):"
echo "  git fetch \"<path to>/$(basename "$file")\" $branch:$branch"
echo "  git push origin $branch"
