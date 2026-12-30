#!/usr/bin/env python3
"""The game's own item pictures for the row on the second screen (CompanionRow.java), made from the player's files while the import pack is built.

  gen_item_pics.py <RomFS> <output folder>     one PNG per item code: hp5.png, tbk.png, aqv.png ...

Which picture belongs to an item code says the game's own list, hd/items/items.json. The idea and the way through that list come from gen_inv_pics.py of
D2R-Rakanishu by N1v0k (MIT, docs/fork/RAKANISHU.md).
The Switch files have 49 pixels per bag square, and the row shows about 130, so the pictures are enlarged here once, with a better filter than Android has.
"""
import json
import os
import sys

DM = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..'))
sys.path.insert(0, os.path.join(DM, 'ios', 'tools'))

# Everything the belt can hold (Beltable in itemtypes.txt), and the tome. The third line are old potions, which the game no longer gives
BELT = ('hp1', 'hp2', 'hp3', 'hp4', 'hp5', 'mp1', 'mp2', 'mp3', 'mp4', 'mp5', 'rvs', 'rvl', 'vps', 'yps', 'wms',
        'tsc', 'isc', 'elx', '0sc', 'tbk',
        'hpo', 'hpf', 'mpo', 'mpf', 'rps', 'rpl', 'bps', 'bpl')
# One picture for each kind of ammunition (dm_companion_row.h): arrows, bolts, javelins, throwing knives, throwing axes, thrown potions
AMMO = ('aqv', 'cqv', 'jav', 'tkf', 'tax', 'opl')
CODES = BELT + AMMO
ENLARGE = 3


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
    """Cut to what is drawn, then enlarged. Colors are multiplied by the opacity first, or the invisible pixels around the item would give it a dark rim."""
    from PIL import Image
    image = image.crop(image.getbbox())
    return image.convert('RGBa').resize((image.width * ENLARGE, image.height * ENLARGE), Image.LANCZOS).convert('RGBA')


def stage(romfs, out):
    import romfs_art
    with open(os.path.join(romfs, 'data', 'build_manifest.psv'), encoding='utf-8') as f: paths = sprite_paths(f)
    names = assets(lambda path: romfs_art.read(romfs, path)); os.makedirs(out, exist_ok=True)
    for code in CODES:
        path = paths.get(names.get(code, ''))
        if not path: raise SystemExit('gen_item_pics: the game files have no picture for item %s' % code)
        picture(romfs_art.frame(romfs, path)).save(os.path.join(out, code + '.png'))
    print('item pictures: %d' % len(CODES))


if __name__ == '__main__':
    if len(sys.argv) != 3: sys.exit(__doc__)
    stage(sys.argv[1], sys.argv[2])
