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
      CHECK(t - left >= 120 * MS && t - left < 140 * MS && frames == 7);   // back after 120 ms
      CHECK(!pin_aside_step(&p, t + 16 * MS, 0) && p.count == 1); }
    { pin_aside p = {0}; uint64_t t = 1000 * MS; CHECK(pin_aside_step(&p, t, 3 * MS));
      t += 120 * MS; CHECK(!pin_aside_step(&p, t, 8 * MS));            // a wait on the other cores is no reason to leave again
      CHECK(p.count == 1); }
    { // The Thor's command: every 1.52 s, core busy for 100 ms. Without stepping aside 6 or 7 frames each time meet it.
      pin_aside p = {0}; int hit = 0, aside = 0, n = 0;
      for (uint64_t t = 1000 * MS; t < 61000 * MS; t += 16667000, n++) {
          int busy = t % (1520 * MS) < 100 * MS, off = p.until && t < p.until;
          hit += busy && !off; aside += pin_aside_step(&p, t, busy && !off ? 12 * MS : 0); }
      CHECK(p.count >= 38 && p.count <= 41); CHECK(hit <= 41);         // one frame per command instead of six
      CHECK(aside * 100 / n < 10); }                                   // and over 90% of the time on the fastest core
    { // A stuck program on the core, for ten minutes: ever fewer tries, but it still comes back when the core is free.
      pin_aside p = {0}; int hit = 0; uint64_t t = 1000 * MS;
      for (; t < 601000 * MS; t += 16667000) { int off = p.until && t < p.until; hit += !off; pin_aside_step(&p, t, off ? 0 : 12 * MS); }
      CHECK(p.hold == PIN_ASIDE_MAX_NS && hit < 700);                  // under 2% of 36000 frames
      int back = 0; for (int i = 0; i < 300; i++, t += 16667000) back += !pin_aside_step(&p, t, 0);
      CHECK(back > 150);
      CHECK(pin_aside_step(&p, t, 5 * MS) && p.hold == PIN_ASIDE_NS); }   // the next time starts with the short stay again
    { unsigned thor[8] = {2016000, 2016000, 2016000, 2803200, 2803200, 2803200, 2803200, 3187200};
      CHECK(pin_aside_mask(thor, 8, 0x80) == 0x78);
      unsigned two[8] = {1800000, 1800000, 1800000, 1800000, 2400000, 2400000, 2400000, 2400000};
      CHECK(pin_aside_mask(two, 8, 0xf0) == 0 && pin_aside_mask(two, 8, 0x80) == 0x70);
      unsigned one[4] = {2000000, 2000000, 2000000, 2000000}; CHECK(pin_aside_mask(one, 4, 0) == 0);
      unsigned gap[4] = {1000000, 0, 2000000, 3000000}; CHECK(pin_aside_mask(gap, 4, 8) == 4); }
    { uint64_t w = 1, r = 1;
      CHECK(dm_sched_parse("8123456789 42000001 1977\n", &w, &r) && w == 42000001 && r == 1977);
      CHECK(!dm_sched_parse("", &w, &r) && !dm_sched_parse("12 34", &w, &r) && !dm_sched_parse("a b c", &w, &r) && !dm_sched_parse("1 -2 3", &w, &r));
      CHECK(w == 42000001 && r == 1977); }
    printf("%s pin policy: %d checks, %d failed\n", failed ? "FAIL" : "PASS", checks, failed);
    return failed != 0;
}
