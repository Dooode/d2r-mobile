#!/usr/bin/env python3
"""The game's own item pictures for the row on the second screen (CompanionRow.java), made from the player's files while the import pack is built.

  gen_item_pics.py <RomFS> <output folder>     one PNG per item code: hp5.png, tbk.png, aqv.png ...

Which picture belongs to an item code says the game's own list, hd/items/items.json. The idea and the way through that list come from gen_inv_pics.py of
D2R-Rakanishu by N1v0k (MIT, docs/fork/RAKANISHU.md).
The Switch files have 49 pixels per bag square, and the row shows 130 to 190. A small network makes them four times as large, with clean edges (sharpen/).
"""
import json
import os
import sys

DM = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..'))
sys.path[:0] = [os.path.join(DM, 'ios', 'tools'), os.path.join(DM, 'android', 'tools', 'sharpen')]

# Everything the belt can hold (Beltable in itemtypes.txt), and the tome. The third line are old potions, which the game no longer gives
BELT = ('hp1', 'hp2', 'hp3', 'hp4', 'hp5', 'mp1', 'mp2', 'mp3', 'mp4', 'mp5', 'rvs', 'rvl', 'vps', 'yps', 'wms',
        'tsc', 'isc', 'elx', '0sc', 'tbk',
        'hpo', 'hpf', 'mpo', 'mpf', 'rps', 'rpl', 'bps', 'bpl')
# One picture for each kind of ammunition (dm_companion_row.h): arrows, bolts, javelins, throwing knives, throwing axes, thrown potions
AMMO = ('aqv', 'cqv', 'jav', 'tkf', 'tax', 'opl')
CODES = BELT + AMMO


def assets(read):
    out = {}
    for entry in json.loads(read('hd/items/items.json').decode('utf-8-sig')):
        for code, item in entry.items():
            if item.get('asset'): out[code] = item['asset'].lower()
    return out


def sprite_paths(lines):
    """{'potion/healing_potion2': path in the package}, from the lines of build_manifest.psv."""
    out = {}; head = 'data/hd/global/ui/items/'
    for line in lines:
        f = line.rstrip('\n').split('|')
        path = f[9].split(':', 1)[-1] if len(f) >= 11 else ''
        if path.lower().startswith(head) and path.lower().endswith('.sprite'):
            kind, _, name = path[len(head):-len('.sprite')].lower().partition('/')
            if kind in ('misc', 'weapon', 'armor') and name: out[name] = path
    return out


def picture(image):
    """Cut to what is drawn, then sharpened."""
    import sharpen
    x, y, right, bottom = image.getbbox(); image = sharpen.sharpen(image.crop((x - 2, y - 2, right + 2, bottom + 2)))
    return image.crop(image.getbbox())


def stage(romfs, out):
    import concurrent.futures
    import romfs_art, sharpen
    with open(os.path.join(romfs, 'data', 'build_manifest.psv'), encoding='utf-8') as f: paths = sprite_paths(f)
    names = assets(lambda path: romfs_art.read(romfs, path)); os.makedirs(out, exist_ok=True); same = {}   # same: a picture and the codes that show it. Some old potions share one
    for code in CODES:
        path = paths.get(names.get(code, ''))
        if not path: raise SystemExit('gen_item_pics: the game files have no picture for item %s' % code)
        same.setdefault(path, []).append(code)
    images = [romfs_art.frame(romfs, path) for path in same]; sharpen.library(); sharpen.weights()   # once, before the threads
    with concurrent.futures.ThreadPoolExecutor(int(os.environ.get('J') or 4)) as pool:               # J: how many threads a handheld may use (run.sh)
        for codes, image in zip(same.values(), pool.map(picture, images)):
            for code in codes: image.save(os.path.join(out, code + '.png'))
    print('item pictures: %d, %d different ones' % (len(CODES), len(same)))


if __name__ == '__main__':
    if len(sys.argv) != 3: sys.exit(__doc__)
    stage(sys.argv[1], sys.argv[2])
