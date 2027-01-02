#!/bin/bash
# Everything a device needs to build the import pack from the player's game files, in one folder:  make_bundle.sh <android|mac|app> <folder>
# python/ from build_runtime.sh, shaders/ from ../shaders/build_xlate.sh, dm/ with the scripts in files.txt, and run.sh, which starts the build.
# No game content in it. "app" makes the android folder, as <folder>/bundle, and from it <folder>/parts for an app that builds the pack itself:
# shell_apk.sh -PdmBuilder=<folder>/parts. "mac" is for trying the same thing on this computer. How to use it on a handheld: docs/fork/plans/on-device-build-phase-2.md
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/../../.."; source scripts/env.sh
KIND=${1:-}; OUT=${2:-}
case $KIND in android|mac|app) ;; *) OUT= ;; esac
[ -n "$OUT" ] || { echo "usage: make_bundle.sh <android|mac|app> <folder>"; exit 2; }
if [ "$KIND" = app ]; then dm/android/python/make_bundle.sh android "$OUT/bundle"; exec "${DM_PYTHON:-python3}" dm/android/python/app_parts.py "$OUT/bundle" "$OUT/parts"; fi
HERE=dm/android/python; mkdir -p "$OUT"
$HERE/build_runtime.sh "$KIND" "$OUT/python"
dm/android/shaders/build_xlate.sh "$KIND" "$OUT/shaders"
rm -rf "${OUT:?}/dm"
while read -r p; do
  case $p in ""|\#*) continue ;; esac
  found=$(git ls-files -co --exclude-standard -- "$p"); [ -n "$found" ] || { echo "files.txt: nothing at $p"; exit 1; }
  while read -r f; do mkdir -p "$OUT/${f%/*}"; cp "$f" "$OUT/$f"; done <<< "$found"
done < $HERE/files.txt
cp $HERE/run.sh "$OUT/"
du -sh "$OUT" | cut -f1
