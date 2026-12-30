#!/usr/bin/env python3
"""d2rm_android.py must not reuse a cached step for other game files or other sources. And --native and --without-shaders need no tools for shaders.
Runs the real main() with stand-ins for the programs it starts, for the caches up to the shader translation: by then both have been used."""
import contextlib
import io
import os
from pathlib import Path
import shutil
import sys
import tempfile
import types
import unittest
from unittest import mock

TOOLS = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(TOOLS))
import d2rm_android as pack  # noqa: E402


class Reached(Exception):
    """The build got to the shader translation."""


class PackCacheTest(unittest.TestCase):
    def setUp(self):
        t = tempfile.TemporaryDirectory(); self.addCleanup(t.cleanup)
        self.t = Path(t.name); self.dm = self.t / 'dm'; self.root = self.t / 'work'
        # A copy of the sources the caches depend on, so the test can change them
        for f in ('PRODUCT', 'tools/patch_nso.py', 'tools/port_addr.py', 'tools/dmx.py', 'tools/unpack_shaders.py', 'host/dm_port_1035.h', 'gfx/tools/dmsh_xlate/Program.cs'):
            (self.dm / f).parent.mkdir(parents=True, exist_ok=True); shutil.copyfile(TOOLS.parent / f, self.dm / f)
        (self.dm / 'third_party/ryujinx').mkdir(parents=True); (self.dm / 'third_party/ryujinx/A.cs').write_text('a')
        self.game('old'); self.game('new')
        self.started = []

    def game(self, name, main=None):
        g = self.t / name
        for f, body in (('ExeFS/main', main or 'main of ' + name), ('ExeFS/sdk', 'sdk'), ('RomFS/data/build_manifest.psv', 'manifest of ' + name)):
            (g / f).parent.mkdir(parents=True, exist_ok=True); (g / f).write_text(body)

    def fake_run(self, cmd, env=None, **_):
        script = os.path.basename(cmd[1]) if len(cmd) > 1 else ''
        if cmd[0] == 'dotnet':
            self.started.append('translator'); out = Path(cmd[cmd.index('-o') + 1]); out.mkdir(parents=True, exist_ok=True)
            (out / 'dmsh_xlate').write_text((self.dm / 'third_party/ryujinx/A.cs').read_text())
        elif script == 'patch_nso.py':
            src, out, module = Path(cmd[2]), Path(cmd[3]), cmd[4]; self.started.append('program ' + module)
            if src.read_text() == 'broken': raise SystemExit('rewriting failed')
            (out / (module + '.patched.bin')).write_text('rewritten ' + src.read_text()); (out / (module + '.gates.tsv')).write_text('')
            (out / 'build_src.sha256').write_text(pack.hashlib.sha256(Path(cmd[1]).read_bytes()).hexdigest() + '  patch_nso.py\n')
        elif script == 'unpack_shaders.py':
            self.started.append('shaders')
            for i in range(162): (Path(cmd[3]) / ('%03d.bin' % i)).write_text('shader of ' + (Path(cmd[2]) / 'build_manifest.psv').read_text())
        elif script == 'gen_romfs_overlay.py':
            Path(cmd[3]).mkdir(); (Path(cmd[3]) / 'overlay.manifest').write_text('')
        elif os.path.basename(cmd[0]) == 'dmsh_run':
            self.started.append('dmsh_run'); (Path(cmd[3]) / 'a.spv').write_text(Path(cmd[1]).read_text()); return '0 s: 40 C\n1 shaders, 0 failed\n'
        elif script == 'dmsh_vk.py' and cmd[2] == '--write-jobs':
            Path(cmd[4]).write_text('jobs of ' + env['MAIN'])
        elif script == 'dmsh_vk.py' and cmd[2] == '--finish':
            Path(cmd[5]).mkdir(exist_ok=True); part, parts = cmd[6].split('/')
            (Path(cmd[5]) / (part + '.xgs')).write_text((Path(cmd[4]) / 'a.spv').read_text() + ' of ' + parts)
        elif script == 'dmsh_vk.py':
            self.shaders = {p.read_text() for p in Path(cmd[2]).iterdir()}; self.xlate = Path(env['XLATE']).read_text(); raise Reached
        return ''

    def build(self, game, *options):
        """What a build of this game folder would put into the pack: (program, shader sources). With options: the names in the finished pack"""
        self.started.clear(); dm = str(self.dm); asked = []
        def data(_, derived, *__): Path(derived).write_text(''); return (0,) * 5
        stubs = {'shell_stubs': types.SimpleNamespace(data=data), 'stage_touch_assets': types.SimpleNamespace(stage=lambda *_: None)}
        with mock.patch.multiple(pack, HERE=dm + '/tools', DM=dm, IOS=dm + '/ios', GT=dm + '/gfx/tools', ROOT=str(self.root), run=self.fake_run,
                                 check_env=lambda _, __, tools: asked.append(tools) or 'dotnet', report_tools=lambda *_: [], create=True), \
             mock.patch.object(pack.subprocess, 'run', lambda *_, **__: types.SimpleNamespace(stdout=b'11')), contextlib.redirect_stdout(io.StringIO()), \
             mock.patch.dict(sys.modules, stubs), mock.patch.object(sys, 'argv', ['d2rm_android.py', *options, str(self.t / game), str(self.t / 'out')]), \
             mock.patch.object(sys, 'path', list(sys.path)):
            if options: pack.main()
            else:
                with self.assertRaises(Reached): pack.main()
        self.assertEqual(asked, [not options], 'tools for shaders are needed only without the options')
        if options: made = self.t / 'out/android'; return {str(p.relative_to(made)) for p in made.rglob('*') if p.is_file()}
        out = self.root / 'build/pack/android/out'
        self.packed = sorted(p.name for p in out.iterdir())
        return (out / 'main.patched.bin').read_text(), self.shaders

    def test_other_game_files_are_not_served_from_the_cache(self):
        self.assertEqual(self.build('old'), ('rewritten main of old', {'shader of manifest of old'}))
        self.assertEqual(self.build('new'), ('rewritten main of new', {'shader of manifest of new'}))
        self.assertEqual(self.build('old'), ('rewritten main of old', {'shader of manifest of old'}))

    def test_same_inputs_are_reused(self):
        self.build('old'); self.assertEqual(self.started, ['program main', 'program sdk', 'shaders', 'translator'])
        self.build('old'); self.assertEqual(self.started, [])

    def test_changed_sources_redo_their_step(self):
        for source, steps in (('tools/patch_nso.py', ['program main', 'program sdk']), ('tools/port_addr.py', ['program main', 'program sdk']),
                              ('host/dm_port_1035.h', ['program main', 'program sdk']), ('tools/dmx.py', ['shaders']), ('tools/unpack_shaders.py', ['shaders']),
                              ('gfx/tools/dmsh_xlate/Program.cs', ['translator']), ('third_party/ryujinx/A.cs', ['translator'])):
            self.build('old')
            with open(self.dm / source, 'a') as f: f.write('\n')
            self.build('old'); self.assertEqual(self.started, steps, source)

    def test_a_failed_step_is_not_taken_for_a_finished_one(self):
        self.build('old'); self.game('bad', main='broken')
        with self.assertRaises(SystemExit): self.build('bad')
        self.assertEqual(self.build('old')[0], 'rewritten main of old')

    def test_without_shaders(self):
        made = self.build('old', '--without-shaders')
        self.assertIn('out/main.patched.bin', made); self.assertIn('overlay/overlay.manifest', made)
        self.assertFalse([f for f in made if f.startswith('shaders')]); self.assertEqual(self.started, ['program main', 'program sdk'])

    def test_native(self):
        parts = self.t / 'parts'; (parts / 'queries').mkdir(parents=True)
        for f in ('dmsh_run', 'libdmsh_xlate.so') + tuple('queries/q%d.xgs' % i for i in range(3)): (parts / f).write_text('native')
        with contextlib.redirect_stdout(io.StringIO()), self.assertRaises(SystemExit) as e: self.build('old', '--native', str(parts))
        self.assertIn('not a complete output folder', str(e.exception))
        (parts / 'queries/q3.xgs').write_text('query')
        with mock.patch.dict(os.environ, J='6'): made = self.build('old', '--native', str(parts))
        self.assertEqual({f for f in made if f.startswith('shaders')}, {'shaders/%s.xgs' % n for n in ('0', '1', '2', 'q0', 'q1', 'q2', 'q3')})
        self.assertEqual(self.started, ['program main', 'program sdk', 'shaders', 'dmsh_run'])
        self.assertEqual((self.t / 'out/android/shaders/2.xgs').read_text(), 'native of 3')

    def test_the_cache_key_stays_out_of_the_pack(self):
        self.build('old')
        self.assertEqual(self.packed, ['build_src.sha256', 'main.gates.tsv', 'main.patched.bin', 'sdk.gates.tsv', 'sdk.patched.bin'])


if __name__ == '__main__':
    unittest.main(warnings='ignore')
