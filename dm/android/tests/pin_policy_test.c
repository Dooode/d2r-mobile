// When the main thread leaves its core and returns, and the reading of the kernel's per-thread wait figure.
#include "../pin_policy.h"
#include "../../host/dm_sched.h"
#include <stdio.h>
#define MS 1000000ull
static int checks, failed;
#define CHECK(c) do { checks++; if (!(c)) { failed++; printf("FAIL line %d: %s\n", __LINE__, #c); } } while (0)

int main(void) {
    { pin_aside p = {0}; uint64_t t = 5000 * MS;
      for (int i = 0; i < 600; i++, t += 16 * MS) CHECK(!pin_aside_step(&p, t, i % 7 ? 0 : 1 * MS));   // short waits are normal
      CHECK(p.count == 0);
      CHECK(pin_aside_step(&p, t, 9 * MS));                            // the core was taken: leave
      uint64_t left = t; int frames = 0;
      for (t += 16 * MS; pin_aside_step(&p, t, 0); t += 16 * MS) frames++;
      CHECK(t - left >= 30000 * MS && t - left < 30020 * MS && frames == 1874);   // back after 30 s
      CHECK(!pin_aside_step(&p, t + 16 * MS, 0) && p.count == 1); }
    { pin_aside p = {0}; uint64_t t = 1000 * MS; CHECK(pin_aside_step(&p, t, 3 * MS));
      t += 30000 * MS; CHECK(!pin_aside_step(&p, t, 8 * MS));          // a wait while away is no reason to leave again
      CHECK(p.count == 1); }
    { // The Thor's fan reading: every 1.52 s, core busy for 100 ms, for ten minutes. Tied to the core, 6 or 7 frames meet each one.
      pin_aside p = {0}; int hit = 0; uint64_t t = 1000 * MS;
      for (; t < 601000 * MS; t += 16667000) {
          int busy = t % (1520 * MS) < 100 * MS, off = p.until && t < p.until;
          hit += busy && !off; pin_aside_step(&p, t, busy && !off ? 12 * MS : 0); }
      CHECK(hit <= 6 && p.count == (unsigned)hit);                     // 30, 60, 120, 240 s: a handful of frames instead of 2600
      CHECK(p.hold == PIN_ASIDE_MAX_NS);
      // The readings stop: back on the fastest core at the next try, for good
      for (uint64_t e = t + 240000 * MS; t < e; t += 16667000) pin_aside_step(&p, t, 0);
      int back = 0; for (int i = 0; i < 6000; i++, t += 16667000) back += !pin_aside_step(&p, t, 0);
      CHECK(back == 6000);
      CHECK(pin_aside_step(&p, t, 5 * MS) && p.hold == PIN_ASIDE_NS); }   // the next time starts with the short stay again
    { unsigned thor[8] = {2016000, 2016000, 2016000, 2803200, 2803200, 2803200, 2803200, 3187200};
      CHECK(pin_aside_mask(thor, 8, 0x80) == 0xf8);
      unsigned two[8] = {1800000, 1800000, 1800000, 1800000, 2400000, 2400000, 2400000, 2400000};
      CHECK(pin_aside_mask(two, 8, 0xf0) == 0 && pin_aside_mask(two, 8, 0x80) == 0xf0);
      unsigned one[4] = {2000000, 2000000, 2000000, 2000000}; CHECK(pin_aside_mask(one, 4, 0) == 0);
      unsigned gap[4] = {1000000, 0, 2000000, 3000000}; CHECK(pin_aside_mask(gap, 4, 8) == 12); }
    { uint64_t w = 1, r = 1;
      CHECK(dm_sched_parse("8123456789 42000001 1977\n", &w, &r) && w == 42000001 && r == 1977);
      CHECK(!dm_sched_parse("", &w, &r) && !dm_sched_parse("12 34", &w, &r) && !dm_sched_parse("a b c", &w, &r) && !dm_sched_parse("1 -2 3", &w, &r));
      CHECK(w == 42000001 && r == 1977); }
    printf("%s pin policy: %d checks, %d failed\n", failed ? "FAIL" : "PASS", checks, failed);
    return failed != 0;
}
