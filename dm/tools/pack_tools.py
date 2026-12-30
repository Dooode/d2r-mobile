#!/usr/bin/env python3
"""The tools an import pack is made with, and the versions this fork builds with. PINS is the only place they are written down.

Other versions usually work, but some files may then differ from everyone else's: pictures come from Pillow and the zlib-ng and FreeType inside it, the
overlay archive from Python's own zlib, the shader bundles from .NET, glslang and SPIRV-Tools. d2rm_android.py compares at every build and names what differs.

  pack_tools.py         compare this computer with the pinned versions; exit code 1 when something differs
  pack_tools.py --pip   print the Python packages for pip: "$DM_PYTHON" -m pip install $(python3 dm/tools/pack_tools.py --pip)"""
import importlib.metadata, os, platform, re, shutil, subprocess, sys, zlib

PINS = {
    'python': '3.12.16',
    'zlib': '1.2.12',              # Python's own; on a Mac it belongs to macOS
    'pillow': '13.0.0',
    'pillow-zlib-ng': '2.3.3',
    'pillow-freetype': '2.14.3',
    'pillow-raqm': 'none',         # Pillow switches to Raqm for text as soon as FriBiDi is installed, and labels may then look different
    'numpy': '2.5.5',
    'lz4': '4.4.5',
    'capstone': '5.0.9',
    'unicorn': '2.1.4',            # not used for a pack, but by the checks of the rewritten program
    'dotnet-sdk': '11.0.101',
    'dotnet-runtime': '11.0.1',
    'shaderc': '2026.5-rc1',
    'glslang': '11.1.0-1690-gd1af4663',
    'spirv-tools': '2026.5',
}
PIP = ('pillow', 'numpy', 'lz4', 'capstone', 'unicorn')
MISSING = 'missing'


def output(*cmd):
    try: return subprocess.run(cmd, stdout=subprocess.PIPE, stderr=subprocess.STDOUT).stdout.decode('utf-8', 'replace')
    except OSError: return ''


def first(pattern, text):
    m = re.search(pattern, text, re.M)
    return m.group(1) if m else MISSING


def package(name):
    try: return importlib.metadata.version(name)
    except importlib.metadata.PackageNotFoundError: return MISSING


def pillow_parts():
    try: from PIL import features
    except ImportError: return dict.fromkeys(('pillow-zlib-ng', 'pillow-freetype', 'pillow-raqm'), MISSING)
    return {'pillow-zlib-ng': features.version('zlib_ng') or 'none', 'pillow-freetype': features.version('freetype2') or 'none',
            'pillow-raqm': (features.version('raqm') or 'unknown') if features.check('raqm') else 'none'}


def newest_runtime(text):
    found = re.findall(r'^Microsoft\.NETCore\.App (\S+)', text, re.M)
    return max(found, key=lambda v: [int(x) for x in re.findall(r'\d+', v)]) if found else MISSING


def find_glslc():
    """The glslc that pack_builtin_queries.py will use."""
    sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'gfx', 'tools')); import pack_builtin_queries
    try: return pack_builtin_queries.find_glslc(None)
    except SystemExit: return None


def found(dotnet=True, shaders=True):
    """Name -> version on this computer. dotnet=False leaves .NET out, for builds with a finished translator. shaders=False leaves out everything for shaders."""
    r = {'python': platform.python_version(), 'zlib': zlib.ZLIB_RUNTIME_VERSION, **{n: package(n) for n in PIP}, **pillow_parts()}
    if not shaders: return r
    glslc = find_glslc(); shaderc = output(glslc, '--version') if glslc else ''
    r = {**r, 'shaderc': first(r'^shaderc v?(\S+)', shaderc), 'glslang': first(r'^glslang v?(\S+)', shaderc),
         'spirv-tools': first(r'^SPIRV-Tools v?(\S+)', output(os.environ.get('SPIRV_OPT') or 'spirv-opt', '--version'))}
    if dotnet:
        exe = shutil.which('dotnet') or os.path.expanduser('~/.dotnet/dotnet')
        r['dotnet-sdk'] = output(exe, '--version').strip() or MISSING
        r['dotnet-runtime'] = newest_runtime(output(exe, '--list-runtimes'))
    return r


def differences(have):
    return ['%s %s, pinned %s' % (n, have[n], PINS[n]) for n in PINS if n in have and have[n] != PINS[n]]


def main():
    if sys.argv[1:] == ['--pip']: print(' '.join('%s==%s' % (n, PINS[n]) for n in PIP)); return 0
    if sys.argv[1:]: sys.exit(__doc__)
    have = found(); bad = differences(have)
    for n in PINS: print('%-16s %-24s %s' % (n, have[n], 'ok' if have[n] == PINS[n] else 'pinned: ' + PINS[n]))
    print('all %d as pinned' % len(PINS) if not bad else '%d of %d differ' % (len(bad), len(PINS)))
    return bool(bad)


if __name__ == '__main__': sys.exit(main())
