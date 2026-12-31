#!/usr/bin/env python3
"""Turns a folder of `make_bundle.sh android` into the parts an app needs to build the import pack itself:  app_parts.py <folder> <output folder>
Android starts only programs that came with the app in its library folder. So the two programs and Python's library go to jniLibs/, under names that
Android accepts there. Everything else is one ZIP in assets/, which PackParts.java unpacks. builder.id names its content.
The app gets them with `shell_apk.sh -PdmBuilder=<output folder>`. Without that, it is an app that can't build."""
import hashlib
import os
from pathlib import Path
import re
import shutil
import sys
import zipfile

PROGRAMS = {'shaders/dmsh_run': 'libdmsh_run.so', 'python/python3': 'libdmpython.so', 'python/libpython3.14.so': 'libpython3.14.so'}
LICENSES = {'ryujinx': 'dm/third_party/ryujinx/LICENSE.txt', 'spirv-tools': 'dm/third_party/spirv-tools/LICENSE', 'real-esrgan': 'dm/android/tools/sharpen/LICENSE'}   # build_runtime.sh has added those of the Python part
ROOT = Path(__file__).resolve().parents[3]


def main(bundle, out):
    missing = [p for p in (*PROGRAMS, 'run.sh', 'dm/PRODUCT', 'shaders/libdmsh_xlate.so', 'python/libdeswizzle.so', 'python/libsharpen.so') if not (bundle / p).is_file()]
    if missing: sys.exit('not a finished bundle for Android, it lacks ' + ', '.join(missing))
    files = {p.relative_to(bundle).as_posix(): p for p in bundle.rglob('*') if p.is_file() and p.relative_to(bundle).parts[0] in ('dm', 'python', 'shaders', 'run.sh')}
    files.update({'licenses/%s.txt' % n: ROOT / p for n, p in LICENSES.items()}, **{'licenses/dotnet.txt': bundle / 'shaders/LICENSE-dotnet.txt'})
    digest = hashlib.sha256()
    shutil.rmtree(out, ignore_errors=True); (out / 'assets').mkdir(parents=True); (out / 'jniLibs/arm64-v8a').mkdir(parents=True)
    with zipfile.ZipFile(out / 'assets/builder.zip', 'w', zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        for name, path in sorted(files.items()):
            data = path.read_bytes()
            folder = re.search(rb'/Users/[A-Za-z0-9._-]+|' + re.escape(os.fsencode(Path.home())), data)   # like shell_apk.sh. Not /home/runner: that is python.org's, in some of its modules
            if folder and not name.startswith('dm/'): sys.exit('%s names a folder of the computer it was made on: %s' % (name, folder[0].decode()))
            digest.update(b'%s\0%d\0' % (name.encode(), len(data))); digest.update(data)
            if name in PROGRAMS: (out / 'jniLibs/arm64-v8a' / PROGRAMS[name]).write_bytes(data)
            else: z.writestr(zipfile.ZipInfo(name, (1980, 1, 1, 0, 0, 0)), data, zipfile.ZIP_DEFLATED, 9)
    (out / 'builder.id').write_text(digest.hexdigest()[:16] + '\n')
    print('%s: %d files, ZIP %.1f MB, programs %.1f MB' % (digest.hexdigest()[:16], len(files), (out / 'assets/builder.zip').stat().st_size / 1e6,
                                                         sum(p.stat().st_size for p in (out / 'jniLibs/arm64-v8a').iterdir()) / 1e6))


if __name__ == '__main__':
    if len(sys.argv) != 3: sys.exit('usage: app_parts.py <folder of make_bundle.sh android> <output folder>')
    main(Path(os.path.abspath(sys.argv[1])), Path(os.path.abspath(sys.argv[2])))
