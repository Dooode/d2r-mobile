#!/usr/bin/env python3
"""Run the recipe of `make -C dm/host/tests run` with its commands side by side: about 40 s instead of 65.

The Makefile stays the one list of host tests. Its prerequisites are built first, then every recipe line runs on its own
(each test makes its own temporary directory). Fails if any line fails, or if fewer lines were found than there are test programs."""
import re, subprocess, sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

DIR = Path(__file__).resolve().parents[1] / 'dm/host/tests'


def make(*a): return subprocess.run(['make', *a], cwd=DIR, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)


rule = re.search(r'^run: (.*)$', make('-pnq', 'run').stdout, re.M)
if not rule: sys.exit('host_tests: no `run` rule in the Makefile')
needs = sorted(set(rule.group(1).split()))
for _ in range(2): built = make('-j6', *needs)   # twice: the first run in a fresh clone also generates headers, which some programs need rebuilding for
if built.returncode: sys.exit(built.stdout[-3000:])
plan = subprocess.run(['make', '-n', 'run'], cwd=DIR, capture_output=True, text=True, check=True).stdout
lines = [l for l in plan.splitlines() if l.strip()]
programs = [n for n in needs if not n.endswith('.bin')]
unused = [p for p in programs if not re.search(re.escape(p) + r'(?![\w.])', plan)]
if unused or any(' -o build/' in l for l in lines): sys.exit('host_tests: cannot read the recipe (%s)' % unused)


def go(line):
    r = subprocess.run(['/bin/sh', '-c', line], cwd=DIR, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
    return line, r.returncode, r.stdout.decode('utf-8', 'replace')


with ThreadPoolExecutor(8) as pool: results = list(pool.map(go, lines))
failed = [r for r in results if r[1]]
for line, code, out in failed: print('FAILED (%d): %s\n%s' % (code, line, out[-1500:]))
print('host tests: %d commands, %d failed' % (len(results), len(failed)))
sys.exit(bool(failed))
