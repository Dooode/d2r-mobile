#!/usr/bin/env python3
"""Compare performance runs from the game's boot.log.

  scripts/perf_report.py a.log [b.log ...]   one column per run; with two or more, change against the first
  scripts/perf_report.py --ab run.log        one run recorded with gfx-ab-toggle: optimization on against off
  options: --skip N   windows dropped at the start (default 10, about 10 s at 60 fps: loading and warm-up)

The engine logs one "NVN PERF v=1" line per 60 frames. boot.log is appended to, so only the last start in it is read.
Medians hide stutter, so low_fps (the slowest 5% of windows) and long frames are shown beside them."""
import re, statistics, sys

FIELDS = [('fps', 'fps', 1), ('gpu_ms', 'GPU ms/frame', 2), ('submit_cpu_ms', 'submit CPU ms/frame', 2),
          ('present_cpu_ms', 'present CPU ms/frame', 2), ('passes', 'render passes', 1), ('draws', 'draws', 1)]
START = 'boot: 内部目录'
NUM = r'=(-?[0-9.]+)'


def windows(text):
    """Windows of the last start: dicts with the FIELDS, 'ab' (1 / 0 / None) and the number of long frames seen before the line."""
    text = text[max(0, text.rfind(START)):]
    out, long_frames = [], 0
    for line in text.splitlines():
        if '[长帧]' in line:
            long_frames += 1
        elif 'NVN PERF v=1 ' in line:
            head = line.split(' why=')[0]
            w = {k: float(m.group(1)) for k, _, _ in FIELDS if (m := re.search(r'(?<![a-z_])' + k + NUM, head))}
            w.update(ab=None, long=long_frames); long_frames = 0
            out.append(w)
        elif out and (m := re.search(r'NVN PERF setcache ab=([01])', line)):
            out[-1]['ab'] = int(m.group(1))
    return out


def summary(ws):
    if len(ws) < 5: raise SystemExit('only %d usable windows (60 frames each); record at least 60 seconds' % len(ws))
    r = {}
    for k, _, _ in FIELDS:
        v = [w[k] for w in ws if k in w and w[k] >= 0]   # gpu_ms is -1 when the driver returned no timestamps
        r[k] = statistics.median(v) if v else None
    fps = sorted(w['fps'] for w in ws)
    r['low'] = fps[max(0, len(fps) // 20 - 1)] if len(fps) >= 20 else fps[0]
    r['long'] = sum(w['long'] for w in ws); r['n'] = len(ws)
    return r


def table(names, runs):
    rows = [(label, k, d) for k, label, d in FIELDS]; rows.insert(1, ('slowest 5% fps', 'low', 1)); rows.append(('long frames', 'long', 0)); rows.append(('windows', 'n', 0))
    width = max(12, *(len(n) for n in names)) + 2
    print(' ' * 22 + ''.join(n.rjust(width) for n in names) + ('    change' if len(runs) > 1 else ''))
    for label, k, d in rows:
        cells = ['-' if r[k] is None else '%.*f' % (d, r[k]) for r in runs]; tail = ''
        if len(runs) > 1 and k != 'n':
            tail = '    ' + ', '.join('n/a' if r[k] is None or not runs[0][k] else '%+.1f%%' % (100 * (r[k] / runs[0][k] - 1)) for r in runs[1:])
        print(label.ljust(22) + ''.join(c.rjust(width) for c in cells) + tail)


def ab_delta(ws, k):
    """Mean on - off and its standard error over neighbouring phases; each phase loses its first window, which mixes both."""
    phases = []
    for w in ws:
        if w['ab'] is None or w.get(k, -1) < 0: continue
        if not phases or phases[-1][0] != w['ab']: phases.append((w['ab'], []))
        phases[-1][1].append(w[k])
    means = [(ab, statistics.mean(v[1:])) for ab, v in phases if len(v) >= 4]
    d = [(b[1] - a[1]) * (1 if b[0] else -1) for a, b in zip(means, means[1:]) if a[0] != b[0]]
    return (statistics.mean(d), statistics.stdev(d) / len(d) ** .5, len(d)) if len(d) >= 3 else None


def selftest():
    def line(fps, gpu, ab):
        return ('NVN PERF v=1 sync=1 frames=60 wall_ms=1000.0 fps=%.2f submit_cpu_ms=5.00 present_cpu_ms=1.00 gpu_ms=%.2f gpu_samples=2 submits=1.00 waits=0.00 '
                'ops=9.0 folded=1.0 passes=30.0 draws=900.0 dispatches=20.0 why=w1/p2 views=1 pipelines=5 passes=77 images=3\nNVN PERF setcache ab=%d hits=1.0\n' % (fps, gpu, ab))
    old = START + ' x\n' + line(1, 99, 1) * 30
    text = old + START + ' x\n' + ''.join('[长帧] 40 ms\n' * (i == 3) + line(60 if i % 2 else 50, 10 if i % 2 else 12, i % 2) for i in range(40))
    ws = windows(text)
    assert len(ws) == 40, 'an earlier start leaked in'
    assert ws[0]['passes'] == 30, 'read the pass-cache size, not the pass count'
    on, off = summary([w for w in ws if w['ab'] == 1]), summary([w for w in ws if w['ab'] == 0])
    assert (on['fps'], off['fps'], on['gpu_ms'], off['gpu_ms'], on['long']) == (60, 50, 10, 12, 1), (on, off)
    steps = windows(START + '\n' + ''.join(line(50, 10 if i // 10 % 2 else 12, i // 10 % 2) for i in range(80)))
    assert ab_delta(steps, 'gpu_ms') == (-2, 0, 7), ab_delta(steps, 'gpu_ms')
    none = windows(START + '\n' + line(60, -1, 1) * 6)
    assert summary(none)['gpu_ms'] is None, 'missing GPU time must not count as zero cost'
    print('perf_report selftest OK')


def main(a):
    if a == ['--selftest']: return selftest()
    skip = 10
    if '--skip' in a: i = a.index('--skip'); skip = int(a[i + 1]); del a[i:i + 2]
    ab = '--ab' in a
    if ab: a.remove('--ab')
    if not a or (ab and len(a) != 1) or a[0].startswith('-'): raise SystemExit(__doc__)
    runs = [windows(open(f, encoding='utf-8', errors='replace').read())[skip:] for f in a]
    if not ab: return table([f.rsplit('/', 1)[-1] for f in a], [summary(r) for r in runs])
    table(['off', 'on'], [summary([w for w in runs[0] if w['ab'] == v]) for v in (0, 1)])
    for k, label in ('gpu_ms', 'GPU'), ('submit_cpu_ms', 'submit CPU'):
        if r := ab_delta(runs[0], k): print('%s on - off: %+.2f +- %.2f ms (%d phase changes)' % (label, *r))


main(sys.argv[1:])
