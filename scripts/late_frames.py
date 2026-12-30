#!/usr/bin/env python3
"""Why frames were late, from the game's boot.log.

  scripts/late_frames.py run.log [run2.log ...]     options: --from FRAME --to FRAME

Counts the late frames by cause, and looks for a rhythm in seconds: something outside the game that runs on a timer shows up
as a period, the game's own work hardly ever does. Late frames less than four frames apart count as one burst.
Builds since 2026-12-30 also log how long the main thread ran, waited for a core and slept; older logs show 'not known'."""
import cmath, collections, math, re, statistics, sys

LINE = re.compile(r'\[长帧\] 帧 (\d+)（([\d.]+) s）整帧 ([\d.]+) ms，提交\+出图 ([\d.]+) ms，GPU (-?[\d.]+) ms；新建管线 \d+ 条 \+ 着色器库 \d+ 个共 ([\d.]+) ms；上传贴图 首传 \d+ 张 \+ 重传 \d+ 次 [\d.]+ MB / ([\d.]+) ms')
MAIN = re.compile(r'main thread ran (-?[\d.]+), waited for a core ([\d.]+), slept ([\d.]+), paced ([\d.]+) ms')
FRAME = 1000 / 60


def read(text, first=0, last=float('inf')):
    out = []
    for l in text.splitlines():
        m = LINE.search(l)
        if not m or not first <= int(m[1]) <= last or '整帧不长' in l or '不可见' in l: continue   # only the GPU was long / hidden behind a loading screen
        r = dict(zip(('frame', 'at', 'whole', 'submit', 'gpu', 'build', 'upload'), map(float, m.groups())))
        if n := MAIN.search(l): r.update(zip(('ran', 'waited', 'slept', 'paced'), map(float, n.groups())))
        out.append(r)
    return out


def cause(r):
    over = r['whole'] - FRAME
    if r['build'] > over / 2: return 'pipelines or shaders built'
    if r['upload'] > over / 2: return 'textures uploaded'
    if r['gpu'] > FRAME: return 'GPU needed over a frame'
    if 'waited' in r:   # first: a thread without a core makes the submit look long too
        if r['waited'] > over / 2: return 'main thread waited for a core'
        if r['submit'] > FRAME: return 'renderer needed over a frame'
        if r['ran'] > FRAME: return 'game computed over a frame'
        return 'main thread slept (other threads, storage)'
    return 'renderer needed over a frame' if r['submit'] > FRAME else 'not the renderer, not known'


def rhythm(times, low=0.25, high=6.0):
    """Strongest period in seconds, its strength (0 to 1), the level that chance reaches, and the share of bursts beyond an even spread.

    A period of T also looks regular at T/2 and T/3, but not at 2T, so of those that explain about as much the longest wins."""
    n = len(times)
    if n < 20: return None
    span = times[-1] - times[0]; score = []; p = low
    while p < min(high, span / 8):
        score.append((abs(sum(cmath.exp(2j * math.pi * t / p) for t in times)) / n, p)); p += p * p / span / 6   # fine enough that phase never slips
    best = max(score)[0]; fold = []
    for s, q in score:
        if s < 0.5 * best: continue
        h = collections.Counter(int(t / q % 1 * 12) for t in times); c = sorted(h.get(k, 0) for k in range(12))
        fold.append((q, s, n - sum(c[:6]) * 2))   # what is left above the level of the six quietest twelfths
    most = max(f[2] for f in fold); top = max(q for q, s, e in fold if e >= 0.85 * most)
    q, s, extra = max((f for f in fold if f[0] > 0.97 * top), key=lambda f: f[1])
    return q, s, math.sqrt(math.log(len(score)) / n), max(0, extra) / n


def report(name, rows):
    if not rows: return '%s: no late frames' % name
    bursts = [r for i, r in enumerate(rows) if i == 0 or r['frame'] - rows[i - 1]['frame'] > 3]
    o = ['%s: %d late frames in %d bursts, %.0f s; median %.1f ms, longest %.1f ms' % (name, len(rows), len(bursts), rows[-1]['at'] - rows[0]['at'], statistics.median(r['whole'] for r in rows), max(r['whole'] for r in rows))]
    groups = collections.defaultdict(list)
    for r in rows: groups[cause(r)].append(r['whole'])
    for k, v in sorted(groups.items(), key=lambda x: -len(x[1])): o.append('  %-44s %4d  %3.0f%%  median %.1f ms' % (k, len(v), 100 * len(v) / len(rows), statistics.median(v)))
    known = [r for r in rows if 'waited' in r]
    if known: o.append('  on average: ran %.1f, waited for a core %.1f, slept %.1f, paced %.1f ms' % tuple(statistics.mean(r[k] for r in known) for k in ('ran', 'waited', 'slept', 'paced')))
    m = rhythm([r['at'] for r in bursts])
    if not m: o.append('  rhythm: too few bursts to tell')
    elif m[1] < 1.3 * m[2]: o.append('  rhythm: none (strongest %.2f at %.2f s, chance reaches %.2f)' % (m[1], m[0], m[2]))
    else: o.append('  rhythm: every %.2f s, strength %.2f (chance reaches %.2f), about %.0f%% of the bursts' % (m[0], m[1], m[2], 100 * m[3]))
    return '\n'.join(o)


def selftest():
    import random
    rnd = random.Random(3)
    def line(f, t, whole, submit=5.0, gpu=12.0, build=0.0, upload=0.0, main='', tail=''):
        return '[dm] [长帧] 帧 %d（%.2f s）整帧 %.1f ms，提交+出图 %.1f ms，GPU %.1f ms；新建管线 0 条 + 着色器库 0 个共 %.1f ms；上传贴图 首传 0 张 + 重传 3 次 0.2 MB / %.1f ms%s%s；读取画面 已撤' % (f, t, whole, submit, gpu, build, upload, main, tail)
    core = '; main thread ran 9.0, waited for a core 14.0, slept 5.0, paced 0.0 ms, put on a core 9 times, last on 7'
    timer = [100 + i * 1.52 + rnd.uniform(0, .15) for i in range(80)]; other = [100 + rnd.uniform(0, 121) for _ in range(40)]
    text = '\n'.join(line(int(t * 60), t, 28.0, main=core) for t in sorted(timer + other))
    rows = read(text); q, s, noise, share = rhythm([r['at'] for r in rows])
    assert len(rows) == 120 and abs(q - 1.52) < .02 and s > 1.3 * noise and .5 < share < .8, (q, s, noise, share)
    assert cause(rows[0]) == 'main thread waited for a core' and 'every 1.52 s' in report('x', rows)
    even = sorted(100 + rnd.uniform(0, 121) for _ in range(120)); q, s, noise, share = rhythm(even); assert s < 1.3 * noise, (s, noise)
    one = lambda *a, **k: cause(read(line(9, 1.0, *a, **k))[0])
    assert one(28.0) == 'not the renderer, not known' and one(40.0, submit=20.0) == 'renderer needed over a frame' and one(40.0, gpu=21.0) == 'GPU needed over a frame'
    assert one(60.0, build=30.0) == 'pipelines or shaders built' and one(30.0, upload=9.0) == 'textures uploaded'
    assert one(30.0, main=core.replace('14.0', '1.0')).startswith('main thread slept') and one(30.0, main=core.replace('9.0', '25.0').replace('14.0', '1.0')) == 'game computed over a frame'
    assert not read(line(9, 1.0, 12.0, tail='；整帧不长，GPU 长')) and not read(line(9, 1.0, 90.0, tail='；接读取画面，不可见')) and not read(line(9, 1.0, 30.0), first=10)
    print('late_frames selftest: PASS')


if __name__ == '__main__':
    a = sys.argv[1:]
    if a == ['--selftest']: selftest(); sys.exit()
    lim = {'--from': 0, '--to': float('inf')}
    for k in lim:
        if k in a: i = a.index(k); lim[k] = float(a[i + 1]); del a[i:i + 2]
    if not a: sys.exit(__doc__)
    for f in a: print(report(f, read(open(f, encoding='utf-8', errors='replace').read(), lim['--from'], lim['--to'])))
