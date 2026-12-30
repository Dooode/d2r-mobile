#!/usr/bin/env python3
"""Keep one working app and its matching game files ready for the test devices.

  scripts/test_build.py status <folder>                     Do the app and the packs there fit each other, and this source? Changes nothing.
  scripts/test_build.py save <folder> "<tested on, result>"  Put the last built APK there. Run it only after the build has run on a device.

<folder> holds apk/D2R-Dev.apk and import-pack/game-<version>/android, as described in docs/fork/README.md.
"save" keeps the app it replaces in apk/previous/ and writes apk/LATEST.txt. It refuses an app that no pack in the folder fits.
"""
import datetime, hashlib, os, pathlib, shutil, subprocess, sys, zipfile

REPO = pathlib.Path(__file__).resolve().parent.parent
sys.path.insert(0, str(REPO / "dm/ios/tools")); sys.dont_write_bytecode = True
import overlay_contract

git = lambda *a: subprocess.run(["git", "-C", str(REPO), *a], capture_output=True, text=True, check=True).stdout.strip()


def packs(folder):
    """version -> (product code, source fingerprint) of every pack in the folder"""
    found = {}
    for info in sorted(folder.glob("import-pack/game-*/android/pack_info.txt")):
        fields = dict(line.split("=", 1) for line in info.read_text().splitlines() if "=" in line)
        found[info.parent.parent.name.removeprefix("game-")] = (fields.get("PRODUCT"), (info.parent / "overlay/overlay.manifest").open().readline().split()[1])
    return found


def fits(apk, pack):
    """The app compares both values at start: the product code in Java, the source fingerprint in the native library."""
    product, source = pack; app = zipfile.ZipFile(apk)
    java = b"".join(app.read(name) for name in app.namelist() if name.endswith(".dex"))
    return bool(product and source) and product.encode() in java and source.encode() in app.read("lib/arm64-v8a/libdm.so")


def report(folder, apk):
    good = [version for version, pack in packs(folder).items() if fits(apk, pack)]
    for version in packs(folder):
        print(f"  pack for game {version}: {'fits the app' if version in good else 'DOES NOT FIT the app, build it again'}")
    return good


def main():
    if len(sys.argv) < 3 or sys.argv[1] not in ("status", "save") or (sys.argv[1] == "save") != (len(sys.argv) == 4):
        sys.exit(__doc__)
    folder = pathlib.Path(sys.argv[2]); target = folder / "apk/D2R-Dev.apk"; note = folder / "apk/LATEST.txt"
    if not packs(folder):
        sys.exit(f"no import packs in {folder}/import-pack")
    if sys.argv[1] == "status":
        print(note.read_text() if note.exists() else "no LATEST.txt: it is not recorded which commit this app was built from", end="\n")
        good = report(folder, target)
        source = (REPO / "dm/PRODUCT").read_text().strip(), overlay_contract.source_fingerprint(REPO)
        stale = [version for version, pack in packs(folder).items() if pack != source]
        print("  this source needs new packs for: " + ", ".join(stale) if stale else "  an app built from this source can use these packs")
        sys.exit(0 if len(good) == len(packs(folder)) else 1)
    if git("status", "--porcelain"):
        sys.exit("commit your changes first, so that LATEST.txt can name the exact source")
    built = pathlib.Path(os.environ.get("DM_ROOT", pathlib.Path.home() / "dm-work")) / "build/android_shell/D2RMobile-android.apk"
    if not built.exists():
        sys.exit(f"no APK at {built}: run scripts/check.sh --apk")
    if not report(folder, built):
        sys.exit("no pack fits this app: build the packs first, so that the folder always holds a working pair")
    if target.exists():
        (folder / "apk/previous").mkdir(exist_ok=True); shutil.move(target, folder / "apk/previous/D2R-Dev.apk")
        if note.exists(): shutil.move(note, folder / "apk/previous/LATEST.txt")
    target.parent.mkdir(exist_ok=True); shutil.copyfile(built, target)
    note.write_text(f"commit   {git('rev-parse', 'HEAD')} ({git('branch', '--show-current')})\nsaved    {datetime.datetime.now():%Y-%m-%d %H:%M}\n"
                    f"sha256   {hashlib.sha256(target.read_bytes()).hexdigest()}\npacks    {', '.join(packs(folder))}\ntested   {sys.argv[3]}\n")
    print(note.read_text(), end="")


main()
