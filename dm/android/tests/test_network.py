#!/usr/bin/env python3
"""The game never goes online. Only UpdateLoad.java may, and only the launch screens may use it.

Since the app can update itself, it has Android's INTERNET permission, which counts for all of it. This looks after the promise on the front page:
in the sources (always), and in every native library of a finished APK:  test_network.py --apk <APK>
"""
import os, re, subprocess, sys, tempfile, zipfile
from glob import glob
from pathlib import Path

DM = Path(__file__).resolve().parents[2]
JAVA = DM / "android/app/src/main/java/com/xiaoboluo/d2r"
# Everything in Java and Android that can open a connection. android.net.Uri is only an address
NET = re.compile(r"java\.net\.|javax\.net\.|java\.nio\.channels\.\w*(?:Socket|Datagram)|android\.net\.(?!Uri\b)|android\.webkit|\w*(?:URLConnection|DownloadManager|WebView|HttpClient|MediaPlayer)\b|\b\w*Socket\b|\bnew URL\b")
# The functions of the C library that do. A library without them can't
CALLS = {"socket", "socketpair", "connect", "bind", "listen", "accept", "accept4", "send", "sendto", "sendmsg", "sendmmsg", "recv", "recvfrom", "recvmsg", "recvmmsg", "getaddrinfo", "gethostbyname", "gethostbyname2",
         "gethostbyname_r", "gethostbyaddr", "android_getaddrinfofornetwork", "android_res_nquery", "res_query", "res_search"}
bad = []


def check(ok, what):
    print(("ok   " if ok else "FAIL ") + what)
    if not ok: bad.append(what)


def code(path):   # without comments
    return re.sub(r"(?<!:)//[^\n]*|/\*.*?\*/", "", path.read_text(encoding="utf-8"), flags=re.S)


def sources():
    files = {p.name: code(p) for p in JAVA.rglob("*.java")}
    users = sorted(n for n, t in files.items() if NET.search(t))
    check(users == ["UpdateLoad.java"], f"one file goes online: {users}")
    users = sorted(n for n, t in files.items() if re.search(r"\bUpdateLoad\b", t) and n != "UpdateLoad.java")
    check(users == ["UpdateJob.java", "UpdateService.java", "Updates.java"], f"used by: {users}")
    users = sorted(n for n, t in files.items() if re.search(r"\b(?:Updates|UpdateJob|UpdateService)\b", t) and not n.startswith("Update"))
    check(users == ["LaunchActivity.java", "LaunchPages.java"], f"and that only by the launch screens: {users}")
    manifest = (DM / "android/app/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
    parts = re.findall(r'<(?:service|receiver|activity)\b[^>]*android:name="\.((?:Update|Launch)[\w$]*)"[^>]*>', manifest)
    own = [n for n in parts if re.search(r'android:name="\.' + re.escape(n) + r'"[^>]*android:process=":launch"', manifest)]
    check(len(parts) == 4 and own == parts, f"in a process of their own, which ends when the game has started: {own}")
    check('android:usesCleartextTraffic="false"' in manifest, "nothing without encryption")
    host = (DM / "host/hle_net.c").read_text(encoding="utf-8")
    for name in ("Socket", "Connect", "Send", "RecvFrom", "GetAddrInfo"):
        check(re.search(rf"_ZN2nn6socket\d+{name}E", host) is not None, f"the game's own {name} is refused (hle_net.c)")
    check(re.search(r"IsNetworkAvailableEv[^\n]*return 0;", host) is not None, "and the game is told that there is no network")


def apk(path):
    tools = sorted(glob(os.path.join(os.environ.get("ANDROID_HOME", ""), "ndk/*/toolchains/llvm/prebuilt/*/bin/llvm-nm")))
    if not tools: raise SystemExit("test_network: llvm-nm not found in ANDROID_HOME, the libraries of the APK were not checked")
    with tempfile.TemporaryDirectory() as d, zipfile.ZipFile(path) as z:
        libs = [n for n in z.namelist() if n.endswith(".so")]
        check("lib/arm64-v8a/libdm.so" in libs, f"{len(libs)} libraries in the APK")
        for n in libs:
            out = subprocess.run([tools[-1], "-D", "--undefined-only", z.extract(n, d)], capture_output=True, text=True, check=True).stdout
            names = {line.split()[-1].split("@")[0] for line in out.splitlines() if line.strip()}
            check(len(names) > 2 and not names & CALLS, f"{os.path.basename(n)}: {len(names)} functions from outside, for the network: {sorted(names & CALLS)}")


sources()
if sys.argv[1:2] == ["--apk"]: apk(sys.argv[2])
sys.exit(bool(bad))
