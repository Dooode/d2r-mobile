#!/usr/bin/env python3
"""No Russian in anything we ship (docs/fork/plans/remove-russian.md). The source tables keep their Russian column for upstream merges, so this looks at what is made from them.
  no_russian.py                 the text header of the engine and the generated texts of the app
  no_russian.py --apk FILE      the languages of the APK, its program and its text resources
  no_russian.py --pack DIR      every text inside an import pack (or one of its overlay folders)
Cyrillic letters in character names are fine: they are the player's, and no file here has any."""
import argparse
import glob
import os
import re
import subprocess
import sys
import tempfile
import zipfile
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
WORD = re.compile(rb'(?:[\xd0-\xd3][\x80-\xbf]){3,}')      # three letters in UTF-8: any word
LONG = re.compile(rb'(?:[\xd0-\xd3][\x80-\xbf]){6,}')      # in program code, where three such pairs also come up by chance
WIDE = re.compile(rb'(?:[\x00-\xff]\x04){6,}')              # the same in UTF-16, as Android's resource table may store it
bad = []


def look(name, data, pattern=WORD):
    m = pattern.search(data)
    if m: bad.append('%s: %r' % (name, m[0][:60].decode('utf-8', 'replace')))


def source():
    look('dm/host/dm_i18n_tab.h', (ROOT / 'dm/host/dm_i18n_tab.h').read_bytes())
    with tempfile.TemporaryDirectory() as t:
        subprocess.run([sys.executable, ROOT / 'dm/android/tools/gen_strings.py', '--output', t], check=True)
        files = sorted(Path(t).rglob('*.xml'))
        if len(files) < 6: bad.append('gen_strings.py made only %d languages' % len(files))
        for f in files:
            look(f'{f.parent.name}/{f.name}', f.read_bytes())
            if f.parent.name.startswith('values-ru'): bad.append('the app has ' + f.parent.name)
    print('texts of the app: %d languages' % len(files))


def apk(path):
    with zipfile.ZipFile(path) as z:
        libs = [n for n in z.namelist() if n.endswith('.so')]
        for n in z.namelist():
            if n.endswith(('.so', '.dex')): look(n, z.read(n), LONG)
            elif n.endswith(('.arsc', '.xml', '.json', '.txt')): d = z.read(n); look(n, d); look(n, d, WIDE)
    if not libs: bad.append('no program in ' + str(path))
    tools = sorted(glob.glob(os.path.join(os.environ.get('ANDROID_HOME', ''), 'build-tools/*/aapt2')))
    if not tools: raise SystemExit('no_russian: aapt2 not found in ANDROID_HOME, the languages of the APK were not checked')
    out = subprocess.run([tools[-1], 'dump', 'badging', path], check=True, capture_output=True, text=True).stdout
    langs = re.findall(r"'([^']*)'", re.search(r'^locales:(.*)$', out, re.M)[1])
    if any(l.split('-')[0] == 'ru' for l in langs): bad.append('the APK offers ' + ', '.join(langs))
    print('languages of the APK:', ', '.join(langs))


def streams(data):
    """The packed pieces of one of the game's data archives. Every zlib stream starts with 78 01 / 5e / 9c / da."""
    at = 0
    for m in re.finditer(rb'\x78[\x01\x5e\x9c\xda]', data):
        if m.start() < at: continue
        d = zlib.decompressobj()
        try: out = d.decompress(data[m.start():])
        except zlib.error: continue
        if len(out) < 64: continue
        at = len(data) - len(d.unused_data); yield out


def pack(path):
    n = texts = 0
    for f in sorted(p for p in Path(path).rglob('*') if p.is_file()):
        rel = str(f.relative_to(path))
        if f.suffix == '.data':
            rest = b''
            for s in streams(f.read_bytes()):
                n += 1; look(rel, rest + s, LONG); rest = s[-64:]      # a file is cut into pieces, a word may sit on the cut
                texts += s.count(b'"ruRU"')
        elif f.suffix in ('.tsv', '.json', '.txt', '.psv', ''): look(rel, f.read_bytes())
    if not texts: bad.append('no text files found in %s: is it a pack?' % path)
    print('%d packed pieces, %d texts with a Russian column' % (n, texts))


p = argparse.ArgumentParser(); p.add_argument('--apk'); p.add_argument('--pack'); a = p.parse_args()
if a.apk: apk(a.apk)
if a.pack: pack(a.pack)
if not a.apk and not a.pack: source()
if bad: raise SystemExit('Russian found:\n  ' + '\n  '.join(bad[:40]))
print('no Russian')
