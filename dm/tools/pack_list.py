#!/usr/bin/env python3
"""List every file of a finished import pack with its SHA-256, and compare two packs. A list holds hashes, sizes and names, no game content.

  pack_list.py write <pack folder> <list file>      the pack folder is the one with pack_info.txt in it
  pack_list.py compare <a> <b>                      each a pack folder or a list; exit code 0 when they are the same, 1 when not

Only the MADE= line of pack_info.txt, the time of the build, is left out. Everything else counts, files that don't belong there too.
The list: a line "D2RM_PACK_LIST_V1 <files> <bytes>", then "<sha256> <bytes> <path>" for each file, sorted by path."""
import collections, hashlib, os, re, sys

MAGIC = 'D2RM_PACK_LIST_V1'
SHOWN = 20   # differences printed per kind


def digest(path, name):
    """(SHA-256, size) of one file, without the build time in pack_info.txt"""
    h, size = hashlib.sha256(), 0
    with open(path, 'rb') as f:
        if name == 'pack_info.txt':
            data = re.sub(rb'^MADE=.*\n?', b'', f.read(), flags=re.M); return hashlib.sha256(data).hexdigest(), len(data)
        for block in iter(lambda: f.read(1 << 20), b''): h.update(block); size += len(block)
    return h.hexdigest(), size


def scan(pack):
    """Path -> (SHA-256, size) for every file of a pack folder"""
    if not os.path.isfile(os.path.join(pack, 'pack_info.txt')): sys.exit('not a finished pack, pack_info.txt is missing: %s' % pack)
    r = {}
    for folder, _, files in os.walk(pack):
        for f in files:
            p = os.path.join(folder, f); name = os.path.relpath(p, pack).replace(os.sep, '/')
            if os.path.islink(p): sys.exit('a pack holds no links: %s' % name)
            r[name] = digest(p, name)
    return r


def text(entries):
    return '%s %d %d\n' % (MAGIC, len(entries), sum(s for _, s in entries.values())) + ''.join('%s %d %s\n' % (*entries[n], n) for n in sorted(entries))


def read(path):
    with open(path, encoding='utf-8') as f: lines = f.read().splitlines()
    head = lines[0].split() if lines else []
    if head[:1] != [MAGIC]: sys.exit('not a pack list: %s' % path)
    r = {}
    for line in lines[1:]:
        m = re.fullmatch(r'([0-9a-f]{64}) (\d+) (.+)', line)
        if not m or m.group(3) in r: sys.exit('damaged pack list %s: %s' % (path, line[:120]))
        r[m.group(3)] = (m.group(1), int(m.group(2)))
    if head[1:] != [str(len(r)), str(sum(s for _, s in r.values()))]: sys.exit('incomplete pack list: %s' % path)
    return r


def load(path): return scan(path) if os.path.isdir(path) else read(path)


def compare(a, b):
    """Print what differs between two lists; True when nothing does"""
    kinds = (('different', sorted(n for n in a if n in b and a[n] != b[n])), ('only in the first', sorted(set(a) - set(b))), ('only in the second', sorted(set(b) - set(a))))
    print('%d files in the first, %d in the second, %d the same' % (len(a), len(b), sum(a[n] == b.get(n) for n in a)))
    for kind, names in kinds:
        if not names: continue
        where = collections.Counter(os.path.dirname(n) or '.' for n in names)
        print('%s: %d (%s)' % (kind, len(names), ', '.join('%s %d' % x for x in sorted(where.items()))))
        for n in names[:SHOWN]: print('  %s%s' % (n, '  %d -> %d bytes' % (a[n][1], b[n][1]) if kind == 'different' else ''))
        if len(names) > SHOWN: print('  ... and %d more' % (len(names) - SHOWN))
    return not any(names for _, names in kinds)


def main():
    args = sys.argv[1:]
    if len(args) != 3 or args[0] not in ('write', 'compare'): sys.exit(__doc__)
    if args[0] == 'compare':
        same = compare(load(args[1]), load(args[2])); print('identical' if same else 'NOT identical'); return not same
    entries = scan(args[1])
    with open(args[2] + '.part', 'w', encoding='utf-8', newline='\n') as f: f.write(text(entries))
    os.replace(args[2] + '.part', args[2]); print('%d files, %d bytes: %s' % (len(entries), sum(s for _, s in entries.values()), args[2]))


if __name__ == '__main__': sys.exit(main())
