#!/usr/bin/env python3
"""The front page and the setup guide, as GitHub will show them: looked at for this version of the app, no gaps, no dead links.
Until the first release they are drafts in docs/fork/github-page, and their links are checked as if they were in their final places.
  scripts/page_check.py [folder]    the folder is for the test of this script"""
import os, re, sys

ROOT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
DRAFT = "docs/fork/github-page/"
MARK = r"<!-- Looked at for app version ([\d.]+)\."
SITE = ("releases/latest", "issues/new/choose")   # pages of GitHub, not files

def read(p): return open(os.path.join(ROOT, p), encoding="utf-8").read()
def there(p): return os.path.exists(os.path.join(ROOT, p))
def slug(h): return re.sub(r"[^\w\- ]", "", h.lower()).strip().replace(" ", "-")

def main():
    pages = {"README.md": DRAFT + "README.md", "docs/SETUP.md": DRAFT + "SETUP.md"} if there(DRAFT + "README.md") else {p: p for p in ("README.md", "docs/SETUP.md")}
    bad = []
    version = re.search(r"versionName '([^']+)'", read("dm/android/app/build.gradle"))[1]
    mark = re.search(MARK, read(pages["README.md"]))
    if not mark or mark[1] != version:
        bad.append(f"{pages['README.md']}: looked at for version {mark[1] if mark else '?'}, the app is {version}. Steps: docs/fork/PUSHING.md, \"Every release\"")
    for final, file in pages.items():
        text = re.sub(r"<!--.*?-->", "", read(file), flags=re.S)
        if "TBD" in text: bad.append(f"{file}: still has a TBD")
        for src in re.findall(r'<img[^>]*src="([^"]+)"', text) + re.findall(r"!\[[^\]]*\]\(([^)]+)\)", text):
            if "/releases/download/assets/" not in src: bad.append(f"{file}: picture {src} isn't from the release \"assets\"")
        for link in re.findall(r"(?<!!)\[[^\]]*\]\(([^)\s]+)\)", re.sub(r"\[\*\*([^\]]*)\*\*\]", r"[\1]", text)):
            if link.startswith("http"): continue
            path, _, anchor = link.partition("#")
            if path.endswith(SITE):   # from the page of a file, /owner/repo/blob/branch/…, back to /owner/repo
                if path.count("../") != final.count("/") + 2: bad.append(f"{file}: {link} leads to the wrong place")
                continue
            goal = os.path.normpath(os.path.join(os.path.dirname(final), path)) if path else final
            goal = pages.get(goal, goal)
            if not there(goal): bad.append(f"{file}: {link} leads nowhere")
            elif anchor and anchor not in {slug(h) for h in re.findall(r"^#+ (.+)$", read(goal), flags=re.M)}: bad.append(f"{file}: {link}, no such heading")
    if "\n## Get started\n" not in read(pages["README.md"]): bad.append("README.md: the heading \"Get started\" is gone. The button Open Guide in the app leads to it")
    print("\n".join(bad) if bad else f"page: looked at for {version}, links are right")
    return bool(bad)

if __name__ == "__main__": sys.exit(main())
