// romfs_link.h: which files are linked, and that nothing of an earlier folder stays
#include "../romfs_link.h"
#include <errno.h>
#include <stdlib.h>

static char base[1024]; static int fails;
#define CHECK(x) do { if (!(x)) { printf("FAIL line %d: %s\n", __LINE__, #x); fails++; } } while (0)
static char *at(const char *p) { static char b[4][1200]; static int i; i = (i + 1) % 4; snprintf(b[i], sizeof b[i], "%s/%s", base, p); return b[i]; }
static void put(const char *p, const char *text) { FILE *f = fopen(at(p), "w"); if (!f) { perror(p); exit(1); } fputs(text, f); fclose(f); }
static int is(const char *p, const char *text) { char b[64] = ""; FILE *f = fopen(at(p), "r"); if (!f) return 0; fgets(b, sizeof b, f); fclose(f); return !strcmp(b, text); }
static int there(const char *p) { struct stat st; return !lstat(at(p), &st); }

int main(void) {
    snprintf(base, sizeof base, "%s/dm-link.XXXXXX", getenv("TMPDIR") ? getenv("TMPDIR") : "/tmp"); if (!mkdtemp(base)) return 1;
    for (int i = 0; i < 3; i++) mkdir(at((const char *[]){"old", "new", "dst"}[i]), 0700);
    put("old/00-1.data", "old"); put("old/09-1.data", "old"); put("old/00-1.data.holes", "old"); put("old/.build.config", "old");
    put("new/00-1.data", "new"); put("new/build.config", "new"); put("new/._00-1.data", "mac"); put("new/._.build.config", "mac"); put("new/readme.txt", "x"); put("new/.data", "x");
    put("dst/own.data", "a file, not a link");
    CHECK(romfs_link(at("old"), at("dst")) == 4 && is("dst/00-1.data", "old") && is("dst/09-1.data", "old") && is("dst/.build.config", "old"));
    CHECK(romfs_link(at("new"), at("dst")) == 2 && is("dst/00-1.data", "new") && is("dst/.build.config", "new"));
    CHECK(!there("dst/09-1.data") && !there("dst/00-1.data.holes"));                    // of the old folder
    CHECK(!there("dst/._00-1.data") && !there("dst/._.build.config") && !there("dst/readme.txt") && !there("dst/.data"));
    CHECK(is("dst/own.data", "a file, not a link") && is("old/09-1.data", "old"));      // only links are removed, never what they point to
    CHECK(romfs_link(at("gone"), at("dst")) == -1 && errno == ENOENT && is("dst/00-1.data", "new"));   // an SD card that is out changes nothing
    char cmd[1300]; snprintf(cmd, sizeof cmd, "rm -rf '%s'", base); system(cmd);
    printf(fails ? "%d failed\n" : "romfs_link: ok\n", fails); return fails != 0;
}
