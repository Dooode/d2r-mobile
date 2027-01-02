// The shader part of the on-device build: runs a file of jobs through dmsh_shaders.cpp and says how long it took and how much memory it needed.
// Shaders that are already in the output folder are left out, so a stopped run goes on. Plans: docs/fork/plans/on-device-build-phase-1.md and -3.md.
//   dmsh_run <translator library> <jobs file> <output folder> <threads>
//   dmsh_run --guard <program> [arguments]     only the heat guard: runs another program, lets it and everything it has started pause from 68 C until
//                                              62 C, and ends all of it at the limit
//   dmsh_run --app <program> [arguments]       the same for the app, which sends letters: p = pause, g = go on. When the app is gone, everything ends.
//                                              An app may not be allowed to read the sensors: then only the letters count. At the limit the program
//                                              stays paused instead of being ended. Lines for the app: "@paused" and "@running"
// The jobs come from `dmsh_vk.py --write-jobs`, and `dmsh_vk.py --finish` makes shader bundles of the results (<key>.spv and <key>.res.json).
// Jobs file: "DMSHJOB1", count; per job stage, JSON length, code length, 16 characters key, JSON, code. Numbers are 32 bits, little endian.
// Owner's limit for tests on a handheld: never over 80 C. scripts/cool.sh drives the fan, but it can only stop an app, so this program ends itself.
#include <chrono>
#include <csignal>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <deque>
#include <fstream>
#include <iterator>
#include <poll.h>
#include <string>
#include <sys/resource.h>
#include <sys/stat.h>
#include <sys/wait.h>
#include <thread>
#include <unistd.h>
#include <vector>
#ifdef __linux__
#include <sys/prctl.h>
#endif
#include "dmsh_shaders.h"

#ifndef DMSH_THERMAL   // dm/android/tests/test_dmsh_run.py sets its own folder
#define DMSH_THERMAL "/sys/class/thermal"
#ifndef __ANDROID__
#define DMSH_SENSOR_OPTIONAL
#endif
#endif

namespace {
constexpr int STOP_AT = 77, LIMIT = 80;   // the hottest sensor can jump several degrees in a second
constexpr int PAUSE_AT = 68, GO_ON_AT = 62;   // four busy cores took the Thor from 56 to 80 C in a minute and a half, with the fan at full speed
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

int hottest(const std::vector<std::string> &zones, size_t *which = nullptr) {
  int top = 0;
  for (size_t i = 0; i < zones.size(); i++) {
    int v = 0;
    if (std::ifstream(zones[i]) >> v && v > top && v < 150000) { top = v; if (which) *which = i; }
  }
  return top / 1000;
}

// Watches the sensors. check() says why the work has to stop, or nothing
struct Watch {
  std::vector<std::string> zones = sensors();
  Clock::time_point start = Clock::now(), shown = start;
  int last = 0, top = 0, most = 0;
  std::deque<std::string> history;   // what led to a stop: the last readings with the name of the hottest sensor

  bool usable() const { return !zones.empty() && hottest(zones) > 0; }
  std::string check() {
    size_t which = 0;
    const int h = hottest(zones, &which);
    const bool stop = h == 0 || h >= LIMIT || (h >= STOP_AT && last >= STOP_AT);
    const bool first = top == 0;
    last = h;
    top = h > top ? h : top;
    most = h > most ? h : most;
    char line[120];
    std::string kind;
    std::ifstream(zones[which].substr(0, zones[which].rfind('/')) + "/type") >> kind;
    std::snprintf(line, sizeof line, " %.1f s %d C %s", since(start), h, kind.c_str());
    history.push_back(line);
    if (history.size() > 15) history.pop_front();
    if (stop) {
      std::snprintf(line, sizeof line, "STOP: %s%d C after %.0f s, this run doesn't count", h ? "" : "no temperature reading, ", h, since(start));
      std::string all = line;
      for (auto &x : history) all += "\n " + x;
      return all;
    }
    if (first || since(shown) >= 5) { shown = Clock::now(); std::printf("%.0f s: %d C, at most %d C\n", since(start), h, most); std::fflush(stdout); most = 0; }
    return "";
  }
};

void guard(Watch w) {
  for (;; std::this_thread::sleep_for(std::chrono::milliseconds(250))) {
    const std::string why = w.check();
    if (why.empty()) continue;
    std::printf("%s\n", why.c_str());
    std::fflush(stdout);
    _exit(3);
  }
}

pid_t child = 0;
void end_child(int) {   // Ctrl-C or a lost connection: leave nothing running
  kill(-child, SIGKILL);
  _exit(3);
}

void end_with_parent() {   // when the guard itself is ended by force
#ifdef __linux__
  prctl(PR_SET_PDEATHSIG, SIGKILL);
#endif
}

// The app's letters. false = the app is gone
bool letters(bool &pause) {
  pollfd p{0, POLLIN, 0};
  while (poll(&p, 1, 0) > 0) {
    char c = 0;
    if (read(0, &c, 1) != 1) return false;
    if (c == 'p' || c == 'g') pause = c == 'p';
  }
  return true;
}

int run_guarded(char **command, Watch w, bool watch, bool app) {
  child = fork();
  if (child < 0) { std::perror("fork"); return 2; }
  if (child == 0) {
    setpgid(0, 0);
    end_with_parent();
    if (app) {
      setenv("DMSH_GUARDED", "1", 1);
      if (!std::freopen("/dev/null", "r", stdin)) _exit(127);   // the letters are for the guard
    }
    execvp(command[0], command);
    std::perror(command[0]);
    _exit(127);
  }
  setpgid(child, child);   // here too, so that it is done whichever of the two runs first
  for (int s : {SIGINT, SIGTERM, SIGHUP, SIGPIPE}) std::signal(s, end_child);
  double paused = 0;
  int pauses = 0;
  bool resting = false, hot = false, asked = false;
  Clock::time_point rest;
  for (int status = 0;; std::this_thread::sleep_for(std::chrono::milliseconds(100))) {
    if (waitpid(child, &status, WNOHANG) == child) {
      if (watch) std::printf("ended after %.0f s, hottest %d C, %d pauses, together %.0f s\n", since(w.start), w.top, pauses, paused);
      return WIFEXITED(status) ? WEXITSTATUS(status) : 1;
    }
    std::string why;
    if (app && !letters(asked)) why = "the app is gone";
    else if (watch) {
      why = w.check();
      if (app && !why.empty()) {
        if (w.last == 0) { watch = hot = false; std::printf("no temperature reading any more\n"); std::fflush(stdout); }
        why.clear();
      }
      if (watch) hot = w.last >= PAUSE_AT || (hot && w.last > GO_ON_AT);
    }
    if (why.empty()) {
      const bool wanted = hot || asked;
      if (wanted) kill(-child, SIGSTOP);   // again every time: on a Mac, a program that was just being started can miss it
      if (wanted == resting) continue;
      if (!wanted) kill(-child, SIGCONT);
      if (wanted) { rest = Clock::now(); pauses++; } else paused += since(rest);
      resting = wanted;
      if (app) { std::printf(wanted ? "@paused\n" : "@running\n"); std::fflush(stdout); }
      continue;
    }
    kill(-child, SIGKILL);
    waitpid(child, &status, 0);
    std::printf("%s\n", why.c_str());
    return 3;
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

bool there(const std::string &path) {
  struct stat s;
  return stat(path.c_str(), &s) == 0 && s.st_size > 0;
}

bool save(const std::string &path, const void *data, size_t size) {
  FILE *f = std::fopen(path.c_str(), "wb");
  if (!f) return false;
  bool ok = std::fwrite(data, 1, size, f) == size;
  return std::fclose(f) == 0 && ok;
}
}

int main(int argc, char **argv) {
  Watch watch;
  if (argc >= 3 && std::strcmp(argv[1], "--app") == 0) return run_guarded(argv + 2, watch, watch.usable(), true);
  const bool inside = std::getenv("DMSH_GUARDED");   // started by a program that runs under --app: that one watches
  if (inside) end_with_parent();
#ifdef DMSH_SENSOR_OPTIONAL
  const bool guarded = !inside && !watch.zones.empty();
#else
  const bool guarded = !inside;
  if (guarded && !watch.usable()) { std::fprintf(stderr, "no temperature sensor can be read, not running without one\n"); return 4; }
#endif
  if (argc >= 3 && std::strcmp(argv[1], "--guard") == 0) return run_guarded(argv + 2, watch, guarded, false);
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
  if (guarded) std::thread(guard, watch).detach();
  char err[512] = "";
  dmsh_pool *pool = dmsh_pool_open(argv[1], threads, err, sizeof err);
  if (!pool) { std::fprintf(stderr, "%s\n", err); return 2; }

  std::vector<std::string> keys;
  uint32_t good = 0, bad = 0, waiting = 0, had = 0;
  double writing = 0;
  while (keys.size() < count || waiting) {
    // A few jobs per thread at a time, so that the results don't pile up in memory
    while (keys.size() < count && waiting < static_cast<uint32_t>(threads) * 8) {
      const uint32_t stage = number(), json = number(), code = number();
      if (data.size() - at < 16 + static_cast<size_t>(json) + code) { std::fprintf(stderr, "the jobs file is cut off\n"); return 2; }
      const char *p = &data[at];
      const std::string made = out + "/" + std::string(p, 16);
      if (there(made + ".spv") && there(made + ".res.json")) {   // from a run that was stopped
        keys.emplace_back(p, 16);
        at += 16 + static_cast<size_t>(json) + code;
        had++;
        continue;
      }
      if (dmsh_pool_submit(pool, static_cast<int64_t>(keys.size()), static_cast<int>(stage), p + 16, json, reinterpret_cast<const uint8_t *>(p + 16 + json), code)) {
        std::fprintf(stderr, "a job was refused\n");
        return 2;
      }
      keys.emplace_back(p, 16);
      at += 16 + static_cast<size_t>(json) + code;
      waiting++;
    }
    if (!waiting) break;
    dmsh_result r{};
    if (dmsh_pool_next(pool, &r) != 1) { std::fprintf(stderr, "%u jobs got lost\n", waiting); return 2; }
    waiting--;
    const std::string &key = keys[static_cast<size_t>(r.tag)];
    const auto t = Clock::now();
    if (r.status != DMSH_OK) { bad++; std::fprintf(stderr, "%s: step %d failed: %s\n", key.c_str(), r.status, r.err ? r.err : "?"); }
    // The .res.json comes last and in one go: with it, both files are complete
    else if (!save(out + "/" + key + ".spv", r.spv, r.spv_len) || !save(out + "/" + key + ".part", r.res, r.res_len) ||
             std::rename((out + "/" + key + ".part").c_str(), (out + "/" + key + ".res.json").c_str())) { std::fprintf(stderr, "can't write to %s\n", out.c_str()); return 2; }
    else good++;
    writing += since(t);
    dmsh_result_free(&r);
  }
  dmsh_pool_close(pool);
  if (had) std::printf("%u shaders were there already\n", had);
  std::printf("%u shaders, %u failed, %.1f s with %d threads (%.1f s of it writing files), peak memory %.0f MB\n", good, bad, since(start), threads, writing, peak_mb());
  return bad ? 1 : 0;
}
