#!/usr/bin/env python3
"""The game's own gate for the app's loading screen (GateView.java), made from the player's files while the import pack is built.

  gen_gate_pics.py <RomFS> <output folder>     gate0.png (closed) to gate9.png (wide open)

The game shows these ten pictures while it loads an act. Around the picture there is a stone frame with a plate for text, which is cut off. They are stored
twice as large, because a good filter here looks better on a full screen than the quick one Android draws with. No network as for the items: on this painting it
takes away the grain and the hinges, and one picture would cost as much time as all items together.
"""
import os
import sys

DM = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..'))
sys.path.insert(0, os.path.join(DM, 'ios', 'tools'))

SPRITE = 'hd/global/ui/loading/loadingscreen_blank.sprite'
COUNT, SIZE, INSIDE, TIMES = 10, (800, 540), (54, 30, 746, 419), 2   # INSIDE: without the frame, close to 16:9
NAMES = tuple('gate%d.png' % i for i in range(COUNT))


def stage(romfs, out):
    import romfs_art
    from PIL import Image
    os.makedirs(out, exist_ok=True)
    for i, name in enumerate(NAMES):
        image = romfs_art.frame(romfs, SPRITE, i)
        if image.size != SIZE: raise SystemExit('gen_gate_pics: a picture of %dx%d, expected %dx%d' % (image.size + SIZE))
        image = image.crop(INSIDE).convert('RGB'); image.resize((image.width * TIMES, image.height * TIMES), Image.LANCZOS).save(os.path.join(out, name))
    print('gate pictures: %d' % COUNT)


if __name__ == '__main__':
    if len(sys.argv) != 3: sys.exit(__doc__)
    stage(sys.argv[1], sys.argv[2])
