// Test program for the shader part of the on-device build: runs a file of jobs through dmsh_shaders.cpp and says how long it took and how much
// memory it needed. Used over adb and on a Mac, never part of the app. Plan: docs/fork/plans/on-device-build-phase-1.md.
//   dmsh_run <translator library> <jobs file> <output folder> <threads>
// The jobs come from `dmsh_vk.py --write-jobs`, and `dmsh_vk.py --finish` makes shader bundles of the results (<key>.spv and <key>.res.json).
// Jobs file: "DMSHJOB1", count; per job stage, JSON length, code length, 16 characters key, JSON, code. Numbers are 32 bits, little endian.
// Owner's limit for tests on a handheld: never over 80 C. scripts/cool.sh drives the fan, but it can only stop an app, so this program ends itself.
#include <chrono>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <fstream>
#include <iterator>
#include <string>
#include <sys/resource.h>
#include <thread>
#include <unistd.h>
#include <vector>
#include "dmsh_shaders.h"

#ifndef DMSH_THERMAL   // dm/android/tests/test_dmsh_run.py sets its own folder
#define DMSH_THERMAL "/sys/class/thermal"
#ifndef __ANDROID__
#define DMSH_SENSOR_OPTIONAL
#endif
#endif

namespace {
constexpr int STOP_AT = 77, LIMIT = 80;   // the hottest sensor can jump several degrees in a second
using Clock = std::chrono::steady_clock;

double since(Clock::time_point t) { return std::chrono::duration<double>(Clock::now() - t).count(); }

std::vector<std::string> sensors() {
  std::vector<std::string> r;
  for (int i = 0; i < 200; i++) {
    std::string d = DMSH_THERMAL "/thermal_zone" + std::to_string(i), kind;
    if (std::ifstream(d + "/type") >> kind && (kind.rfind("cpu", 0) == 0 || kind.rfind("gpu", 0) == 0 || kind.rfind("ddr", 0) == 0)) r.push_back(d + "/temp");
  }
  return r;
}

int hottest(const std::vector<std::string> &zones) {
  int top = 0;
  for (auto &z : zones) { int v = 0; if (std::ifstream(z) >> v && v > top && v < 150000) top = v; }
  return top / 1000;
}

void guard(std::vector<std::string> zones, Clock::time_point start) {
  for (int n = 0, last = 0;; n++) {
    int h = hottest(zones);
    if (h == 0 || h >= LIMIT || (h >= STOP_AT && last >= STOP_AT)) {
      std::printf("STOP: %s%d C after %.0f s, this run doesn't count\n", h ? "" : "no temperature reading, ", h, since(start));
      std::fflush(stdout);
      _exit(3);
    }
    if (n % 20 == 0) { std::printf("%.0f s: %d C\n", since(start), h); std::fflush(stdout); }
    last = h;
    std::this_thread::sleep_for(std::chrono::milliseconds(250));
  }
}

double peak_mb() {
  rusage u{};
  getrusage(RUSAGE_SELF, &u);
#ifdef __APPLE__
  return u.ru_maxrss / 1e6;
#else
  return u.ru_maxrss / 1e3;
#endif
}

bool save(const std::string &path, const void *data, size_t size) {
  FILE *f = std::fopen(path.c_str(), "wb");
  if (!f) return false;
  bool ok = std::fwrite(data, 1, size, f) == size;
  return std::fclose(f) == 0 && ok;
}
}

int main(int argc, char **argv) {
  if (argc != 5) { std::fprintf(stderr, "usage: dmsh_run <translator library> <jobs file> <output folder> <threads>\n"); return 2; }
  const std::string out = argv[3];
  const int threads = std::atoi(argv[4]);
  std::ifstream f(argv[2], std::ios::binary);
  const std::vector<char> data((std::istreambuf_iterator<char>(f)), std::istreambuf_iterator<char>());
  size_t at = 8;
  auto number = [&]() -> uint32_t {
    uint32_t v = 0;
    if (data.size() - at < 4) { std::fprintf(stderr, "the jobs file is cut off\n"); std::exit(2); }
    std::memcpy(&v, &data[at], 4);
    at += 4;
    return v;
  };
  if (data.size() < 12 || std::memcmp(data.data(), "DMSHJOB1", 8) != 0) { std::fprintf(stderr, "not a jobs file: %s\n", argv[2]); return 2; }
  const uint32_t count = number();

  const auto start = Clock::now();
  auto zones = sensors();
#ifndef DMSH_SENSOR_OPTIONAL
  if (zones.empty() || hottest(zones) == 0) { std::fprintf(stderr, "no temperature sensor can be read, not running without one\n"); return 4; }
#endif
  if (!zones.empty()) std::thread(guard, zones, start).detach();
  char err[512] = "";
  dmsh_pool *pool = dmsh_pool_open(argv[1], threads, err, sizeof err);
  if (!pool) { std::fprintf(stderr, "%s\n", err); return 2; }

  std::vector<std::string> keys;
  uint32_t good = 0, bad = 0, waiting = 0;
  double writing = 0;
  while (keys.size() < count || waiting) {
    // A few jobs per thread at a time, so that the results don't pile up in memory
    while (keys.size() < count && waiting < static_cast<uint32_t>(threads) * 8) {
      const uint32_t stage = number(), json = number(), code = number();
      if (data.size() - at < 16 + static_cast<size_t>(json) + code) { std::fprintf(stderr, "the jobs file is cut off\n"); return 2; }
      const char *p = &data[at];
      if (dmsh_pool_submit(pool, static_cast<int64_t>(keys.size()), static_cast<int>(stage), p + 16, json, reinterpret_cast<const uint8_t *>(p + 16 + json), code)) {
        std::fprintf(stderr, "a job was refused\n");
        return 2;
      }
      keys.emplace_back(p, 16);
      at += 16 + static_cast<size_t>(json) + code;
      waiting++;
    }
    dmsh_result r{};
    if (dmsh_pool_next(pool, &r) != 1) { std::fprintf(stderr, "%u jobs got lost\n", waiting); return 2; }
    waiting--;
    const std::string &key = keys[static_cast<size_t>(r.tag)];
    const auto t = Clock::now();
    if (r.status != DMSH_OK) { bad++; std::fprintf(stderr, "%s: step %d failed: %s\n", key.c_str(), r.status, r.err ? r.err : "?"); }
    else if (!save(out + "/" + key + ".spv", r.spv, r.spv_len) || !save(out + "/" + key + ".res.json", r.res, r.res_len)) { std::fprintf(stderr, "can't write to %s\n", out.c_str()); return 2; }
    else good++;
    writing += since(t);
    dmsh_result_free(&r);
  }
  dmsh_pool_close(pool);
  std::printf("%u shaders, %u failed, %.1f s with %d threads (%.1f s of it writing files), peak memory %.0f MB\n", good, bad, since(start), threads, writing, peak_mb());
  return bad ? 1 : 0;
}
