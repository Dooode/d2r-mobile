#!/usr/bin/env python3
"""dm/android/shaders/dmsh_run.cpp without the translator: reading the jobs file, and above all that it stops by itself when the handheld gets hot.
A stand-in for dmsh_shaders.cpp hands every job back unchanged after a while, and the temperatures come from files."""
import json
import os
from pathlib import Path
import struct
import subprocess
import tempfile
import threading
import time
import unittest

SHADERS = Path(__file__).resolve().parents[1] / "shaders"
STAND_IN = r'''
#include "dmsh_shaders.h"
#include <cstdlib>
#include <cstring>
#include <deque>
#include <unistd.h>
struct dmsh_pool { std::deque<dmsh_result> jobs; };
static void *copy(const void *p, size_t n) { void *r = malloc(n + 1); memcpy(r, p, n); return r; }
dmsh_pool *dmsh_pool_open(const char *, int, char *, size_t) { return new dmsh_pool; }
int dmsh_pool_submit(dmsh_pool *p, int64_t tag, int stage, const char *json, size_t nj, const uint8_t *code, size_t nc) {
  dmsh_result r{};
  r.tag = tag; r.status = stage == 9 ? DMSH_TRANSLATE : DMSH_OK;
  r.spv = (uint8_t *)copy(code, nc); r.spv_len = nc; r.res = (char *)copy(json, nj); r.res_len = nj;
  p->jobs.push_back(r);
  return 0;
}
int dmsh_pool_next(dmsh_pool *p, dmsh_result *r) {
  if (p->jobs.empty()) return 0;
  usleep(atoi(getenv("JOB_US")));
  *r = p->jobs.back(); p->jobs.pop_back();   // not in order, like the real one
  return 1;
}
void dmsh_result_free(dmsh_result *r) { free(r->spv); free(r->res); }
void dmsh_pool_close(dmsh_pool *p) { delete p; }
'''


def jobs_file(count, bad=()):
    d = b"DMSHJOB1" + struct.pack("<I", count)
    for i in range(count):
        j, code = json.dumps({"key": "%016x" % i}).encode(), bytes([i % 256]) * (i % 7)
        d += struct.pack("<3I", 9 if i in bad else 4, len(j), len(code)) + b"%016x" % i + j + code
    return d


class RunTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.tmp = tempfile.TemporaryDirectory()
        cls.dir = Path(cls.tmp.name)
        cls.heat = cls.dir / "thermal"
        (cls.dir / "stand_in.cpp").write_text(STAND_IN)
        subprocess.run(["clang++", "-std=c++17", "-O1", "-Wall", "-Wextra", "-pthread", '-DDMSH_THERMAL="%s"' % cls.heat, "-I", SHADERS,
                        SHADERS / "dmsh_run.cpp", cls.dir / "stand_in.cpp", "-o", cls.dir / "run"], check=True)

    @classmethod
    def tearDownClass(cls):
        cls.tmp.cleanup()

    def setUp(self):
        for i, (kind, value) in enumerate((("battery", 99000), ("cpu-1-0", 50000), ("gpuss-0", 45000), ("cpu-broken", 200000))):
            self.zone(i, value, kind)

    def zone(self, i, value, kind=None):
        d = self.heat / ("thermal_zone%d" % i)
        d.mkdir(parents=True, exist_ok=True)
        if kind:
            (d / "type").write_text(kind + "\n")
        t = d / "temp.new"   # replaced in one go, so that the program never reads an empty file
        t.write_text("%d\n" % value)
        os.replace(t, d / "temp")

    def run_jobs(self, data, us=0, later=None):
        out = Path(tempfile.mkdtemp(dir=self.dir))
        (out / "jobs.bin").write_bytes(data)
        if later:
            threading.Timer(0.6, later).start()
        start = time.monotonic()
        r = subprocess.run([self.dir / "run", "unused", out / "jobs.bin", out, "4"], env={**os.environ, "JOB_US": str(us)}, capture_output=True, text=True, timeout=30)
        return r, out, time.monotonic() - start

    def test_all_jobs_come_back(self):
        r, out, _ = self.run_jobs(jobs_file(500))
        self.assertEqual(r.returncode, 0, r.stderr)
        self.assertIn("500 shaders, 0 failed", r.stdout)
        for i in range(500):
            self.assertEqual((out / ("%016x.spv" % i)).read_bytes(), bytes([i % 256]) * (i % 7))
            self.assertEqual(json.loads((out / ("%016x.res.json" % i)).read_text()), {"key": "%016x" % i})

    def test_failed_shader_is_named(self):
        r, out, _ = self.run_jobs(jobs_file(20, bad={7}))
        self.assertEqual(r.returncode, 1)
        self.assertIn("%016x" % 7, r.stderr)
        self.assertFalse((out / ("%016x.spv" % 7)).exists())

    def test_damaged_jobs_file(self):
        good = jobs_file(20)
        for data in (b"", b"something else", good[:-1], good[:200], good[:12]):
            self.assertEqual(self.run_jobs(data)[0].returncode, 2)

    def test_stops_at_the_limit(self):
        r, _, t = self.run_jobs(jobs_file(500), 20000, lambda: self.zone(1, 80000))
        self.assertEqual(r.returncode, 3, r.stdout + r.stderr)
        self.assertIn("STOP: 80 C", r.stdout)
        self.assertLess(t, 3)

    def test_stops_when_it_stays_hot(self):
        r, _, t = self.run_jobs(jobs_file(500), 20000, lambda: self.zone(2, 77000))
        self.assertEqual(r.returncode, 3, r.stdout + r.stderr)
        self.assertLess(t, 3)

    def test_goes_on_below_the_limit(self):
        r, _, _ = self.run_jobs(jobs_file(100), 20000, lambda: self.zone(1, 76900))
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)

    def guarded(self, script, later=None):
        if later:
            threading.Timer(0.6, later).start()
        start = time.monotonic()
        r = subprocess.run([self.dir / "run", "--guard", "/bin/sh", "-c", script], capture_output=True, text=True, timeout=30)
        return r, time.monotonic() - start

    def test_guard_passes_the_result_on(self):
        r, _ = self.guarded("echo made; exit 5")
        self.assertEqual(r.returncode, 5)
        self.assertIn("made", r.stdout)
        self.assertIn("hottest 50 C", r.stdout)

    def test_guard_pauses_everything_until_it_is_cool(self):
        count = self.dir / "count"
        count.write_text("")
        seen = []
        def later():
            for heat in (68000, 63000, 62000):
                self.zone(1, heat)
                time.sleep(0.3)   # the guard looks every 0.1 s
                seen.append(len(count.read_text()))
                time.sleep(0.4)
                seen.append(len(count.read_text()))
        r, _ = self.guarded("(for i in $(seq 60); do printf x >> '%s'; sleep 0.05; done) & wait" % count, later)
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
        self.assertGreater(seen[0], 0)
        self.assertEqual(seen[0], seen[3], "it went on while it was hot")
        self.assertGreater(seen[5], seen[3])
        self.assertEqual(len(count.read_text()), 60)
        self.assertIn("1 pauses", r.stdout)

    def test_guard_ends_a_paused_program(self):
        def later():
            self.zone(1, 72000)
            time.sleep(0.5)
            self.zone(1, 80000)
        r, t = self.guarded("sleep 20", later)
        self.assertEqual(r.returncode, 3, r.stdout + r.stderr)
        self.assertLess(t, 3)

    def test_guard_ends_everything_when_it_gets_hot(self):
        mark = self.dir / "still_running"
        mark.unlink(missing_ok=True)
        r, t = self.guarded("(sleep 2; touch '%s') & sleep 20" % mark, lambda: self.zone(1, 81000))
        self.assertEqual(r.returncode, 3, r.stdout + r.stderr)
        self.assertLess(t, 2)
        time.sleep(max(0, 2.6 - t))
        self.assertFalse(mark.exists(), "a program started by the guarded one went on")

    def test_guard_ends_everything_when_it_is_ended(self):
        mark = self.dir / "still_running"
        mark.unlink(missing_ok=True)
        p = subprocess.Popen([self.dir / "run", "--guard", "/bin/sh", "-c", "(sleep 1.5; touch '%s') & sleep 20" % mark], stdout=subprocess.DEVNULL)
        time.sleep(0.7)
        p.terminate()
        self.assertEqual(p.wait(5), 3)
        time.sleep(1.2)
        self.assertFalse(mark.exists())

    def test_no_reading(self):
        for i in (1, 2):
            self.zone(i, 0)
        self.assertEqual(self.run_jobs(jobs_file(5))[0].returncode, 4)
        self.assertEqual(self.guarded("exit 0")[0].returncode, 4)
        self.zone(1, 50000)
        r, _, _ = self.run_jobs(jobs_file(500), 20000, lambda: self.zone(1, 0))
        self.assertEqual(r.returncode, 3, "a sensor that stops answering has to end the run")


if __name__ == "__main__":
    unittest.main()
