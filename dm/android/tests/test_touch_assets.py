"""用自造小文件验证安卓导入资源合同，不读游戏内容。
Validate Android imported-asset contracts with synthetic tiny files, without game content.
"""
import importlib.util
import json
from pathlib import Path
import re
import tempfile
import unittest

TOOLS = Path(__file__).resolve().parents[1] / 'tools'


def load(name):
    spec = importlib.util.spec_from_file_location(name, TOOLS / (name + '.py'))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


stage = load('stage_touch_assets')
pics = load('gen_item_pics')
gate_pics = load('gen_gate_pics')
strings = load('gen_strings')


class AssetContract(unittest.TestCase):
    def test_complete_payload_and_tamper(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp); native = root / 'art'; hud = root / 'hud'; items = root / 'items'; gate = root / 'gate'; overlay = root / 'overlay'
            native.mkdir(); hud.mkdir(); items.mkdir(); gate.mkdir(); (overlay / 'data').mkdir(parents=True)
            for name in [f'dm_native_skill_{i}.png' for i in range(9)] + ['dm_native_circle.png', 'dm_native_map.png', 'dm_native_menu.png']:
                (native / name).write_bytes(b'synthetic-art')
            # 技能钮的银色剪影 sil_*（gen_hud_v4.py 出）也是 HUD 必备件 | The skill buttons' silver silhouettes sil_* (from gen_hud_v4.py) are required HUD files too
            for name in ['base_full.png', 'lvl_0.png', 'lvl_1.png', 'lvl_d0.png', 'lvl_d1.png', 'slot.png', 'glyph.png'] + [f'diff_{i}.png' for i in range(1, 9)] + [f'sil_dm_native_skill_{i}.png' for i in range(9)]:
                (hud / name).write_bytes(b'synthetic-hud')
            ui = {key: {'glyphs': {'0': {'file': 'glyph.png'}}} for key in ('lv', 'badge', 'vital')}
            for group in ui.values():
                group['glyphs'][' '] = {'file': None, 'adv': 7}
            (hud / 'ui.json').write_text(json.dumps(ui), encoding='utf-8')
            for name in ('ctrl_touch', 'touch_strings.tsv', 'data/.build.config', 'data/test.data'):
                (overlay / name).write_bytes(b'synthetic-overlay')
            for code in pics.CODES:
                (items / (code + '.png')).write_bytes(b'synthetic-item')
            for name in gate_pics.NAMES:
                (gate / name).write_bytes(b'synthetic-gate')
            (hud / 'glyph.png').unlink()
            with self.assertRaisesRegex(ValueError, 'missing or unsafe HUD asset'):
                stage.stage(native, hud, items, gate, overlay)
            self.assertFalse((overlay / 'touchart').exists())
            (hud / 'glyph.png').write_bytes(b'synthetic-hud')
            (items / 'tbk.png').unlink()
            with self.assertRaisesRegex(ValueError, 'missing or unsafe item picture: tbk'):
                stage.stage(native, hud, items, gate, overlay)
            self.assertFalse((overlay / 'touchart').exists())
            (items / 'tbk.png').write_bytes(b'synthetic-item')
            (gate / 'gate9.png').unlink()
            with self.assertRaisesRegex(ValueError, 'missing or unsafe gate picture: gate9'):
                stage.stage(native, hud, items, gate, overlay)
            self.assertFalse((overlay / 'touchart').exists())
            (gate / 'gate9.png').write_bytes(b'synthetic-gate')
            stage.stage(native, hud, items, gate, overlay)
            fingerprint = stage.overlay_contract.source_fingerprint(Path(__file__).resolve().parents[3])
            entries = stage.overlay_contract.verify_manifest(overlay, fingerprint)
            self.assertIn('touchart/dm_native_skill_8.png', entries)
            self.assertIn('hud_v4_ui/glyph.png', entries)
            self.assertIn('itemart/hp5.png', entries)
            self.assertIn('gateart/gate0.png', entries)
            self.assertIn('hud_v4_ui/sil_dm_native_skill_8.png', entries)
            # 技能钮底座取自仓库（ControlArt/dm_mobile_socket.png），同样进 manifest | The skill-button socket comes from the repository (ControlArt/dm_mobile_socket.png) and is in the manifest too
            self.assertIn('touchart/dm_mobile_socket.png', entries)
            (overlay / 'hud_v4_ui/sil_dm_native_skill_0.png').unlink()
            with self.assertRaises(stage.overlay_contract.ContractError):
                stage.overlay_contract.verify_manifest(overlay, fingerprint)
            (overlay / 'hud_v4_ui/sil_dm_native_skill_0.png').write_bytes(b'synthetic-hud')
            stage.overlay_contract.verify_manifest(overlay, fingerprint)
            (overlay / 'touchart/dm_native_skill_8.png').write_bytes(b'changed')
            with self.assertRaises(stage.overlay_contract.ContractError):
                stage.overlay_contract.verify_manifest(overlay, fingerprint)

    def test_item_pictures(self):
        """From an item code to its picture, and the codes the row asks for (CompanionRow.java) are all made."""
        items = json.dumps([{'hp1': {'asset': 'potion/Lesser_Healing_Potion'}}, {'xyz': {}}]).encode('utf-8-sig')
        self.assertEqual(pics.assets({'hd/items/items.json': items}.__getitem__), {'hp1': 'potion/lesser_healing_potion'})
        line = '|'.join(['x'] * 9 + ['data:data/hd/global/UI/items/misc/potion/Lesser_Healing_Potion.sprite', 'x'])
        self.assertEqual(pics.sprite_paths([line, 'short|line', line.replace('.sprite', '.json'), line.replace('/misc/', '/other/')]),
                         {'potion/lesser_healing_potion': 'data/hd/global/UI/items/misc/potion/Lesser_Healing_Potion.sprite'})
        self.assertEqual(len(set(pics.CODES)), len(pics.CODES))
        row = (TOOLS.parent / 'app/src/main/java/com/xiaoboluo/d2r/CompanionRow.java').read_text(encoding='utf-8')
        kinds = re.search(r'String\[\] AMMO = \{ "", (.*?) \}', row)[1]
        self.assertEqual(tuple(re.findall(r'"([a-z0-9]+)"', kinds)), pics.AMMO)
        for code in re.findall(r'\? "([a-z0-9]{3})" : "([a-z0-9]{3})"', row)[0]:
            self.assertIn(code, pics.CODES)
        times = re.search(r'^WIDE, LAYERS, PAD, TIMES = .*, (\d+)$', (TOOLS / 'sharpen/sharpen.py').read_text(encoding='utf-8'), re.M)[1]
        self.assertEqual(re.search(r' TIMES = (\d+), MOST', row)[1], times)   # the row limits how much a picture is enlarged, so it must know how large the files are

    def test_gate_pictures(self):
        """The app counts on as many pictures as are made, and on their form."""
        view = (TOOLS.parent / 'app/src/main/java/com/xiaoboluo/d2r/GateView.java').read_text(encoding='utf-8')
        self.assertEqual(int(re.search(r'int PICTURES = (\d+)', view)[1]), gate_pics.COUNT)
        self.assertEqual(gate_pics.NAMES[0], 'gate0.png')
        x, y, right, bottom = gate_pics.INSIDE; self.assertAlmostEqual((right - x) / (bottom - y), 16 / 9, delta=.01)
        self.assertTrue(0 < x < right < gate_pics.SIZE[0] and 0 < y < bottom < gate_pics.SIZE[1])

    def test_hud_strings_available_in_all_languages(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp); strings.generate(root)
            for folder in ('values', 'values-zh', 'values-pt'):
                text = (root / folder / 'strings.xml').read_text(encoding='utf-8')
                # 资源名保留表里的大小写（代码里是 R.string.dmHudLife） | Resource names keep the table's case (the code uses R.string.dmHudLife)
                for key in ('dmHudLife', 'dmHudMana', 'dmTcCancel', 'dmAndroidHudLevel'):
                    self.assertIn('name="' + key + '"', text)
                self.assertIn('formatted="false"', text)
            # 葡语不是英文的副本：HUD 与触屏按钮都得是表里的 ptBR 列 | Portuguese is not a copy of English: HUD and touch labels use the table's ptBR column
            pt = (root / 'values-pt' / 'strings.xml').read_text(encoding='utf-8')
            self.assertIn('>Vida: %d / %d<', pt)
            self.assertIn('>Mana: %d / %d<', pt)
            self.assertIn('>Nv. %d · %d%%<', pt)


if __name__ == '__main__':
    unittest.main()
