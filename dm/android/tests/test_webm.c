// The WebM reader of the cutscenes (webm.h) on small files built here: every way a file can store its pictures, and damaged ones. No game data.
#include "dm/android/webm.h"
#include <stdio.h>
#include <math.h>

static int failed;
#define CHECK(x) do { if (!(x)) { printf("FAIL line %d: %s\n", __LINE__, #x); failed = 1; } } while (0)

typedef struct { uint8_t b[4096]; size_t n; } buf;
static void put(buf *o, const void *p, size_t n) { memcpy(o->b + o->n, p, n); o->n += n; }
static void byte(buf *o, int v) { o->b[o->n++] = (uint8_t)v; }
static void id(buf *o, uint32_t v) { for (int s = 24; s >= 0; s -= 8) if (v >> s) byte(o, v >> s & 255); }
static void size8(buf *o, uint64_t n) { byte(o, 1); for (int s = 48; s >= 0; s -= 8) byte(o, n >> s & 255); }   // the long form that writers leave room for
static void el(buf *o, uint32_t what, const void *p, size_t n) { id(o, what); if (n < 127) byte(o, 0x80 | (int)n); else size8(o, n); put(o, p, n); }
static void num(buf *o, uint32_t what, uint64_t v) { uint8_t b[8]; for (int i = 0; i < 8; i++) b[i] = v >> (56 - 8 * i) & 255; el(o, what, b, 8); }
static void block(buf *o, uint32_t what, int track, int at, int flags, const char *data) {
    buf b = {0}; byte(&b, 0x80 | track); byte(&b, at >> 8 & 255); byte(&b, at & 255); byte(&b, flags); put(&b, data, strlen(data)); el(o, what, b.b, b.n);
}

enum { UNKNOWN_SIZES = 1, WIDE_FLOAT = 2, OTHER_CODEC = 4, ODD_WIDTH = 8, LACED = 16, NO_DURATION = 32 };
// Three clusters at 0, 1000 and 2000 ms. Pictures: k0 k1 | p2 (in a BlockGroup) | p3; between them sound and elements the reader doesn't know
static buf file(int how) {
    buf info = {0}, video = {0}, entry = {0}, sound = {0}, tracks = {0}, seg = {0}, out = {0};
    num(&info, 0x2AD7B1, 1000000);
    if (!(how & NO_DURATION)) {
        double d = 2500; float f = 2500; uint8_t b[8]; uint64_t v; uint32_t w; memcpy(&v, &d, 8); memcpy(&w, &f, 4);
        int n = how & WIDE_FLOAT ? 8 : 4; for (int i = 0; i < n; i++) b[i] = (n == 8 ? v >> (56 - 8 * i) : w >> (24 - 8 * i)) & 255;
        el(&info, 0x4489, b, n);
    }
    num(&video, 0xB0, how & ODD_WIDTH ? 1279 : 1280); num(&video, 0xBA, 720);
    num(&sound, 0xD7, 1); num(&sound, 0x83, 2); el(&sound, 0x86, "A_VORBIS", 8);
    num(&entry, 0xD7, 2); num(&entry, 0x83, 1); el(&entry, 0x86, how & OTHER_CODEC ? "V_VP9" : "V_VP8", 5); el(&entry, 0xE0, video.b, video.n);
    el(&tracks, 0xAE, sound.b, sound.n); el(&tracks, 0xAE, entry.b, entry.n);
    el(&seg, 0xEC, "\0\0\0", 3); el(&seg, 0x1549A966, info.b, info.n); el(&seg, 0x1654AE6B, tracks.b, tracks.n);
    for (int c = 0; c < 3; c++) {
        buf cl = {0}; num(&cl, 0xE7, 1000 * c);
        block(&cl, 0xA3, 1, 0, 0x80, "sound");
        if (c == 0) { block(&cl, 0xA3, 2, 0, how & LACED ? 0x82 : 0x80, "\x10k0"); block(&cl, 0xA3, 2, 40, 0, "\x10k1"); }
        if (c == 1) { buf g = {0}; block(&g, 0xA1, 2, -40, 0, "\x11p2"); num(&g, 0x9B, 40); el(&cl, 0xA0, g.b, g.n); }
        if (c == 2) block(&cl, 0xA3, 2, 300, 0, "\x11p3");
        id(&seg, 0x1F43B675); if (how & UNKNOWN_SIZES) size8(&seg, (1ull << 56) - 1); else size8(&seg, cl.n); put(&seg, cl.b, cl.n);
    }
    el(&out, 0x1A45DFA3, "\x42\x82\x84webm", 7);
    id(&out, 0x18538067); size8(&out, how & UNKNOWN_SIZES ? (1ull << 56) - 1 : seg.n); put(&out, seg.b, seg.n);
    return out;
}

static buf disk; static size_t chunk = SIZE_MAX; static int broken;
static int64_t rd(void *o, int64_t at, void *p, size_t n) {
    (void)o; if (broken) return -5;
    if (at < 0 || (size_t)at >= disk.n) return 0;
    if (n > disk.n - (size_t)at) n = disk.n - (size_t)at;
    if (n > chunk && chunk >= 12) n = chunk;
    memcpy(p, disk.b + at, n); return (int64_t)n;
}

static void pictures(dm_webm *w, int from) {
    static const char *name[] = {"\x10k0", "\x10k1", "\x11p2", "\x11p3"}; static const int64_t ms[] = {0, 40, 960, 2300};
    for (int i = from; i < 4; i++) {
        CHECK(dm_webm_next(w) == 1); CHECK(w->size == 3 && !memcmp(w->packet, name[i], 3)); CHECK(w->pts_us == ms[i] * 1000); CHECK(w->key == (i < 2));
    }
    CHECK(dm_webm_next(w) == 0); CHECK(dm_webm_next(w) == 0);
}
static int opened(int how) { dm_webm w; disk = file(how); int r = dm_webm_open(&w, rd, NULL); dm_webm_close(&w); return r; }

int main(void) {
    for (int how = 0; how < 4; how++) for (int c = 0; c < 2; c++) {
        dm_webm w; disk = file(how); chunk = c ? 13 : SIZE_MAX;
        CHECK(dm_webm_open(&w, rd, NULL) == 1); CHECK(w.width == 1280 && w.height == 720 && w.duration_us == 2500000 && w.track == 2);
        pictures(&w, 0);
        CHECK(dm_webm_seek(&w, 0) == 1); pictures(&w, 0);                            // what a repeating video does
        if (!(how & UNKNOWN_SIZES)) { CHECK(dm_webm_seek(&w, 1500000) == 1); pictures(&w, 2); CHECK(dm_webm_seek(&w, 9000000) == 1); pictures(&w, 3); }
        broken = 1; CHECK(dm_webm_seek(&w, 0) == 1 && dm_webm_next(&w) == DM_WEBM_READ); broken = 0;
        dm_webm_close(&w);
    }
    chunk = SIZE_MAX;
    CHECK(opened(OTHER_CODEC) == DM_WEBM_CODEC); CHECK(opened(ODD_WIDTH) == DM_WEBM_CODEC); CHECK(opened(NO_DURATION) == DM_WEBM_BAD);
    { dm_webm w; disk = file(LACED); CHECK(dm_webm_open(&w, rd, NULL) == 1); CHECK(dm_webm_next(&w) == DM_WEBM_BAD); dm_webm_close(&w); }
    // Damage: cut after every byte, and every byte changed in turn. It may end early or report an error, never read outside or run for ever
    const buf good = file(0);
    for (size_t i = 0; i < 2 * good.n; i++) {
        dm_webm w; disk = good; if (i < good.n) disk.n = i; else disk.b[i - good.n] ^= 0xff;
        int r = dm_webm_open(&w, rd, NULL), n = 0;
        while (r > 0 && n < 1000 && (r = dm_webm_next(&w)) > 0) n++;
        CHECK(n < 1000); CHECK(r <= 0); dm_webm_close(&w);
    }
    puts(failed ? "FAIL" : "PASS"); return failed;
}
