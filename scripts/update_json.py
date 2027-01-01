#!/usr/bin/env python3
"""update.json: what the app on a player's device reads on GitHub to know about a new version (UpdateInfo.java).

  update_json.py            prints it for this checkout, still without the APK's size and SHA-256. shell_apk.sh puts it beside the unsigned APK,
                            and sign_release.sh fills them in once the APK is signed
  update_json.py --check    only looks whether dm/android/news.json fits the version in build.gradle

dm/android/news.json holds what the player reads under What's New: one to five short lines in each of the five languages. For an update that nobody
should put off, also "important": one line in each language that says why. Such an update can't be skipped.
"""
import json, re, subprocess, sys
from pathlib import Path

DM = Path(__file__).resolve().parents[1] / "dm"
LANGUAGES = ("en", "zh", "es", "pt", "ko")


def stop(why): raise SystemExit(f"update_json: {why}")


def read():
    gradle = (DM / "android/app/build.gradle").read_text(encoding="utf-8")
    version, code = re.search(r"^        versionName '(\d+\.\d+\.\d+)'$", gradle, re.M)[1], int(re.search(r"^        versionCode (\d+)$", gradle, re.M)[1])
    a, b, c = map(int, version.split("."))
    if code != a * 10000 + b * 100 + c: stop(f"versionName {version} and versionCode {code} in build.gradle don't belong together")
    news = json.loads((DM / "android/news.json").read_text(encoding="utf-8"))
    if news.get("version") != version: stop(f"dm/android/news.json is about {news.get('version')}, but this is {version}. Write what is new")
    if set(news) - {"version", "news", "important"} or set(news["news"]) != set(LANGUAGES): stop(f"news.json needs version and news in {', '.join(LANGUAGES)}")
    for lang, lines in news["news"].items():
        if not 1 <= len(lines) <= 5 or len(lines) != len(news["news"]["en"]): stop(f"news.json, {lang}: one to five lines, as many as in English")
    texts = [(k, t) for k, v in news["news"].items() for t in v]
    if "important" in news:
        if set(news["important"]) != set(LANGUAGES): stop("news.json: important needs all five languages")
        texts += news["important"].items()
    for lang, t in texts:
        if not isinstance(t, str) or t != " ".join(t.split()) or not 3 <= len(t) <= 90: stop(f"news.json, {lang}: 3 to 90 characters in one line: {t!r}")
    return version, code, news


version, code, news = read()
if sys.argv[1:] == ["--check"]: print(f"news.json fits {version}"); sys.exit()
files = (DM / "PRODUCT").read_text(encoding="utf-8").splitlines()[0].strip() + " " + subprocess.run([sys.executable, str(DM / "ios/tools/overlay_contract.py")], capture_output=True, text=True, check=True).stdout.strip()
out = {"format": 1, "version": version, "code": code, "size": 0, "sha256": "", "files": files}
if "important" in news: out["important"] = {k: news["important"][k] for k in LANGUAGES}
print(json.dumps({**out, "news": {k: news["news"][k] for k in LANGUAGES}}, ensure_ascii=False, indent=2))
