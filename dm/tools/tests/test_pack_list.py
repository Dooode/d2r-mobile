#!/usr/bin/env python3
"""pack_list.py finds every kind of difference between two packs and ignores only the build time; pack_tools.py names a tool with another version."""
import contextlib
import io
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
import unittest.mock

TOOLS = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(TOOLS))
import pack_list  # noqa: E402
import pack_tools  # noqa: E402

FILES = {'pack_info.txt': b'PRODUCT=1-r1\nTARGET=android\nMADE=2026-01-01T00:00:00\n', 'derived.tsv': b'a\n', 'out/main.patched.bin': b'\0' * 3000000, 'shaders/0a.xgs': b'x'}


class PackListTest(unittest.TestCase):
    def setUp(self):
        t = tempfile.TemporaryDirectory(); self.addCleanup(t.cleanup); self.t = Path(t.name)

    def pack(self, name, **changed):
        for f, body in {**FILES, **{k.replace('__', '/').replace('_dot_', '.'): v for k, v in changed.items()}}.items():
            if body is not None: (self.t / name / f).parent.mkdir(parents=True, exist_ok=True); (self.t / name / f).write_bytes(body)
        return str(self.t / name)

    def tool(self, *args):
        r = subprocess.run([sys.executable, str(TOOLS / 'pack_list.py'), *args], capture_output=True, text=True); return r.returncode, r.stdout + r.stderr

    def same(self, a, b): return self.tool('compare', a, b)[0] == 0

    def test_only_the_build_time_is_ignored(self):
        a = self.pack('a')
        self.assertTrue(self.same(a, self.pack('later', pack_info_dot_txt=FILES['pack_info.txt'].replace(b'2026-01-01', b'2027-02-02'))))
        for name, change in (('seed', dict(pack_info_dot_txt=FILES['pack_info.txt'] + b'WARM_SEED=1\n')), ('content', dict(derived_dot_tsv=b'b\n')),
                             ('missing', dict(derived_dot_tsv=None)), ('extra', dict(shaders__0b_dot_xgs=b''))):
            with self.subTest(name): self.assertFalse(self.same(a, self.pack(name, **change)))

    def test_a_list_stands_for_its_pack(self):
        a = self.pack('a'); listing = str(self.t / 'a.tsv')
        self.assertEqual(self.tool('write', a, listing)[0], 0)
        self.assertTrue(self.same(listing, a)); self.assertEqual(pack_list.read(listing), pack_list.scan(a))
        self.assertNotIn('MADE', Path(listing).read_text())
        code, text = self.tool('compare', listing, self.pack('b', shaders__0a_dot_xgs=b'y')); self.assertEqual(code, 1); self.assertIn('shaders/0a.xgs', text)

    def test_a_damaged_list_or_a_half_pack_is_an_error(self):
        a = self.pack('a'); listing = self.t / 'a.tsv'; self.tool('write', a, str(listing)); lines = listing.read_text().splitlines(True)
        for text in (''.join(lines[:-1]), ''.join(lines[1:]), ''.join(lines) + 'rubbish\n', ''):
            listing.write_text(text); self.assertNotIn(self.tool('compare', str(listing), a)[0], (0,))
            with self.assertRaises(SystemExit): pack_list.read(listing)
        with self.assertRaises(SystemExit): pack_list.scan(self.pack('half', pack_info_dot_txt=None))


class PackToolsTest(unittest.TestCase):
    def test_another_version_is_named(self):
        self.assertEqual(pack_tools.differences(dict(pack_tools.PINS)), [])
        self.assertEqual(pack_tools.differences({**pack_tools.PINS, 'pillow': '1.0'}), ['pillow 1.0, pinned ' + pack_tools.PINS['pillow']])

    def test_every_pin_is_looked_up(self):
        self.assertEqual(set(pack_tools.found()), set(pack_tools.PINS))
        self.assertEqual(set(pack_tools.PINS) - set(pack_tools.found(dotnet=False)), {'dotnet-sdk', 'dotnet-runtime'})

    def test_versions_are_read_from_what_the_tools_print(self):
        self.assertEqual(pack_tools.newest_runtime('Microsoft.AspNetCore.App 11.0.9 [/x]\nMicrosoft.NETCore.App 9.0.12 [/x]\nMicrosoft.NETCore.App 10.0.2 [/x]\n'), '10.0.2')
        self.assertEqual(pack_tools.first(r'^glslang v?(\S+)', 'shaderc v2026.5 x\nglslang 11.1.0-1\n'), '11.1.0-1')
        self.assertEqual(pack_tools.first('nothing', 'x'), pack_tools.MISSING)

    def test_pip_line_holds_the_pins(self):
        out = io.StringIO()
        with contextlib.redirect_stdout(out), unittest.mock.patch.object(sys, 'argv', ['pack_tools.py', '--pip']): pack_tools.main()
        self.assertEqual(out.getvalue().split(), ['%s==%s' % (n, pack_tools.PINS[n]) for n in pack_tools.PIP])


if __name__ == '__main__':
    unittest.main(warnings='ignore')
