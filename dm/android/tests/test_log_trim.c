// Trimming of boot.log at a start (log_trim.h): only a log above the limit, from the start of a line, and never losing the newest lines.
// Run: cc -w dm/android/tests/test_log_trim.c -o <outside the repository>
#define DM_LOG_MAX 4000
#define DM_LOG_KEEP 1000
#include "../log_trim.h"
#include <stdlib.h>

static int fails;
static void check(int ok, const char *what) { printf("%s %s\n", ok ? "PASS" : "FAIL", what); fails += !ok; }
static char dir[] = "/tmp/dm_log_trim.XXXXXX", path[64], part[72], text[65536];
static long put(int lines, int len) {   // numbered lines of len characters
    FILE *f = fopen(path, "wb"); long n = 0;
    for (int i = 0; i < lines; i++) n += fprintf(f, "%06d%*s\n", i, len - 7, "x");
    fclose(f); return n;
}
static long get(void) { FILE *f = fopen(path, "rb"); if (!f) return -1; long n = (long)fread(text, 1, sizeof text - 1, f); fclose(f); text[n] = 0; return n; }

int main(void) {
    if (!mkdtemp(dir)) return 1;
    snprintf(path, sizeof path, "%s/boot.log", dir); snprintf(part, sizeof part, "%s.part", path);
    check(dm_log_trim(path) == 0 && access(path, F_OK), "no log: nothing is created");
    put(40, 100);
    check(dm_log_trim(path) == 0 && get() == 4000, "at the limit: unchanged");
    put(41, 100);
    int r = dm_log_trim(path); long n = get();
    check(r == 1 && n > 0 && n <= DM_LOG_KEEP && n % 100 == 0, "above the limit: whole lines, no more than the kept size");
    check(atoi(text) == 41 - n / 100 && atoi(text + n - 100) == 40, "the newest lines are the ones kept");
    check(access(part, F_OK), "no temporary file left");
    FILE *f = fopen(path, "ab"); fputs("next start\n", f); fclose(f);
    check(get() == n + 11 && !strcmp(text + n, "next start\n"), "the next start appends after them");
    put(41, 100); mkdir(part, 0700);
    check(dm_log_trim(path) == -1 && get() == 4100, "can't write: the log is left as it was");
    rmdir(part); unlink(path); rmdir(dir);
    printf("test_log_trim: %d failed\n", fails);
    return fails != 0;
}
