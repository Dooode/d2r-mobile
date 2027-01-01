"""The Custom options page (touch_layout.py _custom_page) and the host that drives it (dm_custom.c): same keys, same number of values, rows that exist per build, no overlaps."""
import importlib
import json
import os
from pathlib import Path
import re
import sys

root = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(root / 'ios/tools'))
VARS = ('MOVIE_FFMPEG', 'DM_OVERLAY_NO_ICLOUD', 'DM_OVERLAY_MAC')
for v in VARS: os.environ.pop(v, None)
import touch_layout as layout
import dm_i18n

ORIGINAL = '"name": "VideoOptionsPanel", "name": "OptionsTable"'
table = {row[0] for row in dm_i18n.rows()}
# A description is one line and ends before the row's checkbox or arrows. Letters that fit, from texts measured with the game's font
FITS = {'zh': (30, 24), 'ko': (34, 29), 'latin': (60, 48)}   # row with a checkbox, row with arrows
def too_long(key, arrows):
    zh, en, es, mx, pt, ko = [r for r in dm_i18n.rows() if r[0] == key][0][1:7]
    return [t for t, kind in ((zh, 'zh'), (ko, 'ko'), (en, 'latin'), (es, 'latin'), (mx, 'latin'), (pt, 'latin')) if len(t or '') > FITS[kind][arrows]]
host_src = (root / 'host/dm_custom.c').read_text(encoding='utf-8')


def build(pad=False, **env):
    """The page of one build: (module, page text, widgets by name)."""
    for v in VARS: os.environ.pop(v, None)
    os.environ.update(env); mod = importlib.reload(layout)
    out = mod.pad_custom_page(ORIGINAL) if pad else mod._custom_page(ORIGINAL)[0]
    page = json.loads(re.sub(r',\s*([}\]])', r'\1', out)); nodes = {}
    def walk(node):
        if isinstance(node, dict):
            if node.get('name', 'Divider') != 'Divider':   # the line under a section title: one per title
                assert node['name'] not in nodes, node['name']
                nodes[node['name']] = node
            for child in node.values(): walk(child)
        elif isinstance(node, list):
            for child in node: walk(child)
    walk(page)
    return mod, out, nodes


def host_rows(voice):
    """k_row[] of dm_custom.c as the compiler sees it: {key: (default, number of values, flags)}."""
    src = re.search(r'\bk_row\[\] = \{\n(.*?)\n\};', host_src, re.S)[1]
    src = re.sub(r'#if VOICE_ROW\n(.*?)#endif\n', (lambda m: m[1]) if voice else '', src, flags=re.S)
    return {k: (int(d), int(n), f) for k, d, n, f in re.findall(r'\{ "([a-z0-9_]+)", (\d+), (\d+), ([A-Z_| 0]+) \}', re.sub(r'//.*', '', src))}


def check(name, gone, pad=False, voice=False, **env):
    mod, out, nodes = build(pad, **env); host = host_rows(voice)
    keys = [k for _, ks in mod._CUSTOM_PAGE for k in ks]
    assert len(keys) == len(set(keys)) and set(keys) - {'preset'} - ({'voice'} if not voice else set()) == set(host), (name, set(keys) ^ set(host))
    shown = [k for k in keys if 'TouchCustom_' + k in nodes]
    assert set(keys) - set(shown) == set(gone), (name, set(keys) - set(shown))
    # Order and spacing: rows and section titles take 180 each, from the first title down to the end of the area
    y = 180
    for i, (sec, ks) in enumerate(mod._CUSTOM_PAGE):
        title = nodes['TouchCustom' + sec]; assert title['fields']['text'] == '@dmCustom' + sec
        if i: assert title['fields']['rect']['y'] == y, (name, sec); y += 180
        for k in ks:
            if k not in shown: assert not [n for n in nodes if n.startswith('TouchCustom_%s' % k) and n[len('TouchCustom_' + k):] in ('', '_Text', '_Desc', '_Prev', '_Next')], (name, k); continue
            ctl, text, desc = nodes['TouchCustom_' + k], nodes['TouchCustom_%s_Text' % k], nodes['TouchCustom_%s_Desc' % k]
            n = 3 if k == 'preset' else host[k][1]; vals = mod._LANG_VALUES if k == 'lang' else range(n); assert len(vals) == n; r = ctl['fields']['rect']; tk = mod._custom_key(k)
            assert text['fields']['text'] == '@' + tk and tk in table, (name, k)
            for t in (text, desc):
                q = t['fields']['rect']; assert y <= q['y'] and q['y'] + q['height'] <= y + 180, (name, k, q)
                assert q['x'] + q['width'] <= r['x'], (name, k, 'the text runs into the control')
            assert text['fields']['rect']['y'] + text['fields']['rect']['height'] <= desc['fields']['rect']['y'], (name, k)
            assert y < r['y'] and r['y'] + r['height'] < y + 180, (name, k, r)
            if n:   # ◄ value ►: the two halves of the row are its buttons
                assert ctl['type'] == 'CarouselWidget' and ctl['fields']['states'] == ['%sV%d' % (tk, j) for j in vals], (name, k)
                want = ['%sV%d' % (tk, j) for j in vals] + ([tk + 'Desc'] if k in ('lang', 'voice', 'driver') else ['%sD%d' % (tk, j) for j in range(n)])
                assert not [t for t in want if t not in table], (name, k)
                assert not [t for w in want if not w.startswith(tk + 'V') for t in too_long(w, 1)], (name, k)
                p, q = nodes['TouchCustom_%s_Prev' % k]['fields'], nodes['TouchCustom_%s_Next' % k]['fields']
                assert p['onClickMessage'].endswith(':Left:TouchCustom_' + k) and q['onClickMessage'].endswith(':Right:TouchCustom_' + k), (name, k)
                assert p['rect']['y'] == q['rect']['y'] == y and p['rect']['height'] == q['rect']['height'] == 180 and p['rect']['x'] + p['rect']['width'] == q['rect']['x'], (name, k)
            else:   # checkbox: a tap anywhere in the row counts, and only in this row
                m = ctl['fields']['hitMargin']; assert ctl['type'] == 'ToggleButtonWidget' and tk + 'Desc' in table, (name, k)
                assert not too_long(tk + 'Desc', 0), (name, k, too_long(tk + 'Desc', 0))
                assert r['x'] - m['left'] == 0 and r['y'] - m['top'] >= y and r['y'] + r['height'] + m['bottom'] <= y + 180, (name, k)
            y += 180
    assert nodes['TouchCustomRows']['fields']['rect']['height'] == y, (name, y)
    # Nothing waits off screen below: that would lengthen the scroll range
    for n in nodes.values():
        q = n.get('fields', {}).get('rect')
        if isinstance(q, dict): assert q.get('y', 0) < y or n['name'] == 'TouchCustomRows', (name, n['name'])
    refs = set(re.findall(r'"@(dm[A-Za-z0-9_]+)"', out))   # a missing text shows as "missing string" in the game
    assert refs and not refs - table, (name, sorted(refs - table))
    return len(shown)


count = check('Android', ('icloud', 'voice'), DM_OVERLAY_NO_ICLOUD='1')
check('Android, controller', ('icloud', 'voice', 'touch_swap_above'), pad=True, DM_OVERLAY_NO_ICLOUD='1')
check('Android, movies', ('icloud', 'voice'), DM_OVERLAY_NO_ICLOUD='1', MOVIE_FFMPEG='1')
check('iOS, movies', ('inf_stamina', 'intro', 'second_screen', 'xp_bar', 'rumble', 'driver'), voice=True, MOVIE_FFMPEG='1')
ANDROID = ('inf_stamina', 'intro', 'second_screen', 'xp_bar', 'rumble', 'driver')
check('iOS', ANDROID + ('voice',))
check('Mac', ANDROID + ('scale3d', 'voice'), DM_OVERLAY_MAC='1')
for v in VARS: os.environ.pop(v, None)

# The tab row, for touch and for the controller. A tab holds about 250 units. In the game's font at 36 points a Latin letter takes 29 at most on average ("Gameplay": 232), a
# Chinese character 47, a Korean one 43, so: 8 letters, 5 characters
TABS = """{ "type": "TabBarWidget", "name": "OptionsTabs", "fields": {
                "tabCount": 5,
                "inactiveFrames": [ 1, 1, 1, 1, 1 ],
                "activeFrames": [ 0, 0, 0, 0, 0 ],
                "textStrings": [ "@OptionsMenuVideo", "@Audio", "@Gameplay", "@GameSettingsTab", "@Controls" ],
                "tabMessages": [
                    "SettingsPanelMessage:CheckChanges:VideoOptionsPanel",
                    "SettingsPanelMessage:CheckChanges:SoundOptionsPanel",
                    "SettingsPanelMessage:CheckChanges:GameplayOptionsPanel",
                    "SettingsPanelMessage:CheckChanges:OnlineGameOptionsPanel",
                    "SettingsPanelMessage:CheckChanges:KeyBindingMenu",
                ],
} }"""
LEGEND = '{ "type": "ButtonLegendWidget", "name": "Legend", "fields": { "rect": { "x": 0, "y": 0 } } }'
def tabs(text):
    bar = json.loads(re.sub(r',\s*([}\]])', r'\1', text)); return [n for n in (bar if isinstance(bar, list) else [bar]) if n['name'] == 'OptionsTabs'][0]['fields']
touch, pad = tabs(layout._settings_tabs('[' + TABS + ',\n' + LEGEND + ']')[0]), tabs(layout.pad_settings(TABS))
assert touch['textStrings'] == ['@Audio', '@dmTabGameplay', '@dmTabGameSettings', '@dmTabCustom'] and pad['textStrings'] == ['@dmTabCustom', '@Audio', '@dmTabGameplay', '@dmTabGameSettings', '@Controls']
for bar in (touch, pad):
    n = bar['tabCount']; assert n == len(bar['textStrings']) == len(bar['tabMessages']) == len(bar['activeFrames']) == len(bar['inactiveFrames'])
    assert bar['textStyle']['pointSize'] == 36 and 'tabSize' not in bar   # a wider tab moves the title off its picture
for key in ('dmTabGameplay', 'dmTabGameSettings', 'dmTabCustom'):
    zh, en, es, mx, pt, ko = [r for r in dm_i18n.rows() if r[0] == key][0][1:7]
    assert len(zh) <= 5 and len(ko) <= 5 and all(len(t or '') <= 8 for t in (en, es, mx, pt)), key

# The line under a section title: y 150 from the font profile is for 180-unit rows, the controller's pages keep the original 100 (there it would cross the next row's text)
page = '"rowHeight": "$OptionsTableRowHeight", "children": [ { "name": "Divider", "fields": { "rect": "$OptionsDividerRect" } } ]'
assert '"OptionsDividerRect": { "x": 0, "y": 150 }' in layout.BIG_FONT[1] and '"rect": { "x": 0, "y": 90 }' in layout._pad_divider('x', page) and '$OptionsDividerRect' not in layout._pad_divider('x', page)

host = host_rows(False)
assert [host[k][0] for k in ('touch_swap_above', 'bright', 'scale3d', 'cam', 'fps_cap', 'q3d')] == [0, 0, 1, 0, 2, 0]
assert [host[k][0] for k in ('second_screen', 'xp_bar', 'intro', 'rumble', 'driver')] == [1, 0, 1, 3, 0]
assert {k for k, v in host.items() if 'F_LATER' in v[2]} == {'driver'}, 'rows of the pack whose feature is not in the app yet'
assert all(d == 0 for k, (d, n, f) in host.items() if 'F_PRESET' in f), 'the preset "Original" is the default: every extra is off'
for sec, ks in layout._CUSTOM_PAGE[:3]:   # what the preset row promises: the first three sections, plus the two rows named in its description
    for k in ks: assert k == 'preset' or 'F_PRESET' in host[k][2], k
assert {k for k, v in host.items() if 'F_PRESET' in v[2]} == {k for _, ks in layout._CUSTOM_PAGE[:3] for k in ks} - {'preset'} | {'map_mark', 'boss_pct'}
print('PASS Custom page: %d rows on Android; keys, value counts, texts, touch areas and spacing agree with the host in 6 builds' % count)
