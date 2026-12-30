"""The language row of the Custom page: six values in the order of dm_custom.h, each in its own language, with the restart hint in the language just chosen."""
from pathlib import Path
import re
import sys

root = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(root / 'ios/tools'))
import dm_i18n
import touch_layout as layout

out, _ = layout._custom_page('"name": "VideoOptionsPanel", "name": "OptionsTable"')
rows = {r[0]: r for r in dm_i18n.rows()}
NAMES = ('中文', 'English', 'Español', 'Русский', '한국어', 'Português')   # 0–5, as stored in sw_custom.txt and read by hle_fs.c
for i, name in enumerate(NAMES):
    assert set(rows['dmCustomLangV%d' % i][1:]) == {name}, 'a player who chose the wrong language must find their own: the same name in every language'
    assert len(set(rows['dmCustomLangHint%d' % i][1:])) == 1, i
assert 'dmCustomLangV%d' % len(NAMES) not in rows
assert '"states": [ %s ]' % ', '.join('"dmCustomLangV%d"' % i for i in range(len(NAMES))) in out
# Names and hint are drawn with the font that has all these letters; the page's own font has only the current language's
row = out[out.index('"name": "TouchCustom_lang"'):]; assert '"fontFace": "BlizzardGlobal"' in row[:row.index('} },\n')]
hint = out[out.index('"name": "TouchCustomLangHint"'):]; assert '"fontFace": "BlizzardGlobal"' in hint[:hint.index('\n')]
host = (root / 'host/dm_custom.c').read_text(encoding='utf-8')
assert re.search(r'\{ "lang", 0, %d, F_RESTART \}' % len(NAMES), host) and '"TouchCustomLangHint"' in host and '"dmCustomLangHint%d"' in host
print('PASS Custom page language row: %d names and restart hints, order and font' % len(NAMES))
