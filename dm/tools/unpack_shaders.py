#!/usr/bin/env python3
"""Takes the 162 shader files out of the game's archives, for d2rm_android.py:  unpack_shaders.py <RomFS/data> <output directory>
dmx.py does the reading and checks the MD5 of every file. All in one process, because dmx.py reads the 31 MB file index again at each start."""
import fnmatch, os, sys

data, out = sys.argv[1:]
os.environ['DMX_ROOT'] = data; import dmx   # it takes the folder from the environment when it is imported

for entry in dmx.index().values():
    if fnmatch.fnmatch(entry[9].lower(), 'data:data/hd/shaders/*.bin'):
        with open(os.path.join(out, os.path.basename(entry[9])), 'wb') as f: f.write(dmx.read_row(entry))
