"""The language row of the Custom page: five values, each in its own language, and no Russian, with the restart hint in the language just chosen."""
from pathlib import Path
import re
import sys

root = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(root / 'ios/tools'))
import dm_i18n
import touch_layout as layout

out, _ = layout._custom_page('"name": "VideoOptionsPanel", "name": "OptionsTable"')
rows = {r[0]: r for r in dm_i18n.rows()}
NAMES = {0: '中文', 1: 'English', 2: 'Español', 4: '한국어', 5: 'Português'}   # as stored in sw_custom.txt and read by hle_fs.c. 3 was Russian: the others keep their numbers
for i, name in NAMES.items():
    assert set(rows['dmCustomLangV%d' % i][1:]) == {name}, 'a player who chose the wrong language must find their own: the same name in every language'
    assert len(set(rows['dmCustomLangHint%d' % i][1:])) == 1, i
assert {k for k in rows if re.fullmatch(r'dmCustomLang(V|Hint)\d', k)} == {'dmCustomLang%s%d' % (t, i) for t in ('V', 'Hint') for i in NAMES}
assert not dm_i18n.CYRILLIC.search(out + ''.join(''.join(r) for r in rows.values()))
assert '"states": [ %s ]' % ', '.join('"dmCustomLangV%d"' % i for i in NAMES) in out
# Names and hint are drawn with the font that has all these letters; the page's own font has only the current language's
row = out[out.index('"name": "TouchCustom_lang"'):]; assert '"fontFace": "BlizzardGlobal"' in row[:row.index('} },\n')]
hint = out[out.index('"name": "TouchCustomLangHint"'):]; assert '"fontFace": "BlizzardGlobal"' in hint[:hint.index('\n')]
host = (root / 'host/dm_custom.c').read_text(encoding='utf-8')
assert 'k_lang[] = { %s };' % ', '.join(map(str, NAMES)) in host, 'the page and the host disagree on the languages'
assert re.search(r'\{ "lang", 0, %d, F_RESTART \}' % len(NAMES), host) and '"TouchCustomLangHint"' in host and '"dmCustomLangHint%d"' in host
# Every text file of the pack goes through this
src = '[\n  { "id": 1, "Key": "a", "enUS": "Say \\"hi\\"", "deDE": "x", "ruRU": "Привет",\n    "zhCN": "你好" },\n  { "id": 2, "Key": "b", "enUS": "", "ruRU": "да" }\n]'
assert dm_i18n.english_for_russian(src) == src.replace('Привет', 'Say \\"hi\\"').replace('да', '')
print('PASS Custom page language row: %d names and restart hints, order and font' % len(NAMES))
