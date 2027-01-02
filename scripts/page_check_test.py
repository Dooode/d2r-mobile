#!/usr/bin/env python3
"""page_check.py finds each fault it is for. Works on a small copy, before and after the first release."""
import os, shutil, subprocess, sys, tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
PAGE = '<!-- Looked at for app version 1.2.0. -->\n# Name\n[Get](../../releases/latest) [Guide](docs/SETUP.md#saves)\n<img src="https://github.com/a/b/releases/download/assets/x.jpg">\n## Get started\n'
GUIDE = "# Guide\n## Saves\n[Form](../../../issues/new/choose) [Top](#guide)\n"

def run(page=PAGE, guide=GUIDE, version="1.2.0", published=False):
    d = tempfile.mkdtemp()
    try:
        files = {"dm/android/app/build.gradle": f"versionName '{version}'\n"}
        files.update({"README.md": page, "docs/SETUP.md": guide} if published else {"README.md": "# The original\n", "docs/fork/github-page/README.md": page, "docs/fork/github-page/SETUP.md": guide})
        for p, t in files.items():
            os.makedirs(os.path.dirname(os.path.join(d, p)), exist_ok=True); open(os.path.join(d, p), "w").write(t)
        r = subprocess.run([sys.executable, os.path.join(HERE, "page_check.py"), d], capture_output=True, text=True)
        assert r.returncode in (0, 1) and not r.stderr, r.stderr
        return r.stdout if r.returncode else ""
    finally: shutil.rmtree(d)

for published in (False, True):
    assert run(published=published) == ""
    for want, kw in {
        "the app is 1.3.0": dict(version="1.3.0"),
        "version ?": dict(page=PAGE.split("\n", 1)[1]),
        "TBD": dict(guide=GUIDE + "| TBD |\n"),
        "leads nowhere": dict(page=PAGE + "[x](docs/GONE.md)\n"),
        "no such heading": dict(page=PAGE.replace("#saves", "#save")),
        "wrong place": dict(guide=GUIDE.replace("../../../", "../../")),
        "isn't from the release": dict(page=PAGE + '<img src="docs/x.jpg">\n'),
        "Get started": dict(page=PAGE.replace("Get started", "Install")),
    }.items():
        out = run(published=published, **kw)
        assert want in out and out.count("\n") == 1, (published, want, out)
print("page_check: every fault found, before and after the first release")
