// The game's videos when something is wrong with them (hle_movie.c with webm.h): the game's decode thread and main thread as they talk to the
// video library, a small WebM made here, and a reader that fails in different ways. In place of Android's decoder stands one that only looks at
// the first bytes of a packet, so this runs on a computer. No game files needed.
#define DM_MOVIE_ANDROID 1
#include "dm/host/hle_movie.c"
#include "dm/android/webm.h"
#include <stdatomic.h>

// ---- the stand-in for movie_android.c ----
struct dm_movie_decode { dm_webm file; uint8_t *px; size_t bytes; };
static int slow_ms, late;   // how long one picture takes; every tenth picture comes together with the next one
void dm_movie_decode_close(dm_movie_decode *d) { if (d) { dm_webm_close(&d->file); free(d->px); free(d); } }
dm_movie_decode *dm_movie_decode_open(dm_movie_read read, void *o, dm_movie_info *info, char *error, size_t n) {
    dm_movie_decode *d = calloc(1, sizeof *d); int r = dm_webm_open(&d->file, read, o);
    if (r < 0) { snprintf(error, n, "not a WebM file with one VP8 track (%d)", r); dm_movie_decode_close(d); return NULL; }
    d->bytes = (size_t)d->file.width * d->file.height * 3 / 2; d->px = malloc(d->bytes); memset(d->px, 128, d->bytes);
    *info = (dm_movie_info){d->file.width, d->file.height, d->file.duration_us}; return d;
}
int dm_movie_decode_read(dm_movie_decode *d, const uint8_t **data, int *size, int64_t *pts) {
    int r = dm_webm_next(&d->file); if (r > 0) { *data = d->file.packet; *size = (int)d->file.size; *pts = d->file.pts_us; } return r;
}
int dm_movie_decode_send(dm_movie_decode *d, int eos, dm_movie_frame deliver, void *o) {
    if (eos) return 0;
    struct timespec t = {0, slow_ms * 1000000L}; nanosleep(&t, NULL);
    static int64_t held = -1; static int n;
    if (late && ++n % 10 == 0) { held = d->file.pts_us; return 0; }
    if (held >= 0) { int64_t t = held; held = -1; int r = deliver(o, d->px, d->bytes, t); if (r < 0) return r; }
    return memcmp(d->file.packet + 3, "\x9d\x01\x2a", 3) ? -4 : deliver(o, d->px, d->bytes, d->file.pts_us);
}
int dm_movie_decode_seek(dm_movie_decode *d, int64_t pts) { return dm_webm_seek(&d->file, pts); }

static int fails;
#define CHECK(c, ...) do { if (!(c)) { fails++; printf("FAIL line %d: %s: ", __LINE__, #c); printf(__VA_ARGS__); puts(""); } } while (0)

// ---- WebM with VP8 key frames ----
// A partition of zero bytes reads as "no" to every question of the format: no changes, flat blocks, no coefficients. That is a valid grey picture
static uint8_t file[1 << 20]; static size_t len;
static void put(const void *p, size_t n) { memcpy(file + len, p, n); len += n; }
static void num(uint64_t v, int n) { while (n--) file[len++] = (uint8_t)(v >> 8 * n); }
static void id(uint32_t v) { num(v, v > 0xffffff ? 4 : v > 0xffff ? 3 : v > 0xff ? 2 : 1); }
static void uint(uint32_t i, uint64_t v) { id(i); num(0x84, 1); num(v, 4); }
static void text(uint32_t i, const char *s) { id(i); num(0x80 | strlen(s), 1); put(s, strlen(s)); }
static size_t open_(uint32_t i) { id(i); num(0x10000000, 4); return len; }
static void close_(size_t at) { size_t n = len - at; for (int k = 0; k < 4; k++) file[at - 4 + k] = (uint8_t)((k ? 0 : 0x10) | n >> 8 * (3 - k)); }
enum { W = 160, H = 96, FPS = 30, FRAMES = 150 };
static size_t frame_at[FRAMES];
static void make(int seconds, int bad_from, int bad_to) {
    len = 0; size_t a = open_(0x1a45dfa3); text(0x4282, "webm"); uint(0x4287, 2); uint(0x4285, 2); close_(a);
    size_t seg = open_(0x18538067);
    a = open_(0x1549a966); uint(0x2ad7b1, 1000000); { double d = seconds * 1000.0; uint64_t v; memcpy(&v, &d, 8); id(0x4489); num(0x88, 1); num(v, 8); } close_(a);
    a = open_(0x1654ae6b); { size_t t = open_(0xae); uint(0xd7, 1); uint(0x73c5, 1); uint(0x83, 1); text(0x86, "V_VP8"); size_t v = open_(0xe0); uint(0xb0, W); uint(0xba, H); close_(v); close_(t); } close_(a);
    for (int f = 0; f < FRAMES; f += FPS) { size_t c = open_(0x1f43b675); uint(0xe7, (uint64_t)f * 1000 / FPS);
        for (int i = f; i < f + FPS; i++) { size_t b = open_(0xa3); num(0x81, 1); num((uint64_t)(i - f) * 1000 / FPS, 2); num(0x80, 1); frame_at[i] = len;
            const int first = 600; uint32_t tag = 0u | 1u << 4 | (uint32_t)first << 5; num(tag & 255, 1); num(tag >> 8 & 255, 1); num(tag >> 16 & 255, 1);
            num(i >= bad_from && i < bad_to ? 0x123456 : 0x9d012a, 3); num(W & 255, 1); num(W >> 8, 1); num(H & 255, 1); num(H >> 8, 1); memset(file + len, 0, 900); len += 900; close_(b); }
        close_(c); }
    close_(seg);
}

// ---- the game's reader ----
static int no_file, opened; static size_t ends_at, breaks_at;
static unsigned rd_open(void *s, const char *p, void **h) { (void)s; (void)p; *h = (void *)0x55; if (no_file) return 0; opened++; *h = &opened; return 1; }
static int64_t rd_read(void *s, void *h, int64_t off, void *d, size_t n) { (void)s; if (h != &opened) { fails++; puts("FAIL: read without a file"); }
    if ((size_t)off + n > breaks_at) return -1; if ((size_t)off >= ends_at) return 0; if (off + n > ends_at) n = ends_at - off; memcpy(d, file + off, n); return (int64_t)n; }
static void rd_close(void *s, void *h) { (void)s; if (h != &opened) { fails++; puts("FAIL: closed a file that was never open"); } opened--; }

// ---- the game's side: a decode thread that waits for "input" and "output", and a main thread that takes pictures by their time ----
static pthread_mutex_t ev_lock = PTHREAD_MUTEX_INITIALIZER; static pthread_cond_t ev_cv = PTHREAD_COND_INITIALIZER; static int ev[2], quit;   // auto-reset events, as in the game
static void sig(void *e) { pthread_mutex_lock(&ev_lock); *(int *)e = 1; pthread_cond_broadcast(&ev_cv); pthread_mutex_unlock(&ev_lock); }
void *guest_sym(const char *n) { return !strcmp(n, "_ZN2nn2os11SignalEventEPNS0_9EventTypeE") ? (void *)sig : NULL; }
static void frees(void *p, void *u) { (void)u; free(p); }
static void *ext[2], *dec[2]; static int repeats, rounds;
static struct { int idx; int64_t pts; unsigned flags; } q[64]; static int qh, qt; static pthread_mutex_t ql = PTHREAD_MUTEX_INITIALIZER;
static void *decode_thread(void *x) {
    for (;;) {
        pthread_mutex_lock(&ev_lock); while (!ev[0] && !ev[1] && !quit) pthread_cond_wait(&ev_cv, &ev_lock); int in = ev[0], out = ev[1]; ev[0] = ev[1] = 0; int over = quit; pthread_mutex_unlock(&ev_lock);
        if (over) return x;
        if (in) { int i, left; movie_input_index(dec, &i, &left); if (i >= 0) { mvbuf b; movie_input(dec, i, &b); int64_t t; int r = movie_read_packet(ext, &b), flags = 0;
            if (r == ST_EOS) { if (repeats) { rounds++; movie_seek(ext, 0); b.size = 0; } else flags = 4; }
            movie_time(ext, &t); movie_send(dec, i, b.off, b.size, t, flags); movie_advance(ext); } }
        if (out) { int i, left; int64_t t; unsigned f; if (movie_output_index(dec, &i, &t, &f, &left) == ST_OK) { pthread_mutex_lock(&ql); q[qt % 64].idx = i; q[qt % 64].pts = t; q[qt++ % 64].flags = f; pthread_mutex_unlock(&ql); } }
    }
}
typedef struct { int frames, ended, on_before, on, on_after, grey, sorted; double seconds, longest; int64_t last; } result;
static double wall(void) { struct timespec t; clock_gettime(CLOCK_MONOTONIC, &t); return t.tv_sec + t.tv_nsec / 1e9; }
static void pause_us(long us) { struct timespec t = { 0, us * 1000 }; nanosleep(&t, NULL); }
// Plays a video `speed` times as fast as its clock; `stop_after`: the player skips after so many pictures
static result play(const char *path, double speed, int stop_after, double limit) {
    result r = { .sorted = 1, .grey = 1, .last = -1 }; void *vt[5] = { NULL, NULL, rd_open, rd_read, rd_close }; void *reader[3] = { vt };
    memset(ext, 0, sizeof ext); memset(dec, 0, sizeof dec); ev[0] = ev[1] = quit = rounds = 0; qh = qt = 0; r.on_before = dm_movie_on();
    mv_SetAllocator(NULL, frees, NULL, NULL); mv_Extractor(ext, 0); if (movie_source(ext, reader, path)) { CHECK(0, "source"); return r; }
    int n = 0; movie_tracks(ext, &n); void *md = NULL; CHECK(n == 1 && movie_track(ext, 0, &md) == ST_OK, "%d tracks", n); movie_select(ext, 0); int w = 0, h = 0; mv_FindInt32(&md, "width", &w); mv_FindInt32(&md, "height", &h);
    mv_Decoder(dec, 2, 4, 1, 16); movie_configure(dec, md); mv_MediaDataD(&md); void *e[2] = { &ev[0], &ev[1] }; movie_events(dec, e);
    pthread_t t; pthread_create(&t, NULL, decode_thread, NULL); const double t0 = wall(); movie_start(dec);
    size_t cap = (size_t)w * h * 3 / 2; uint8_t *px = malloc(cap); CHECK(w > 0 && h > 0, "%dx%d", w, h);
    while (!r.ended && wall() - t0 < limit && !(stop_after && r.frames >= stop_after)) {
        const double before = wall(); r.on |= dm_movie_on(); pthread_mutex_lock(&ql); int have = qh != qt, i = q[qh % 64].idx; int64_t pts = q[qh % 64].pts; unsigned f = q[qh % 64].flags; pthread_mutex_unlock(&ql);
        if (have && pts <= (wall() - t0) * speed * 1e6) { qh++; void *m = NULL; int s = movie_format(dec, i, &m);
            if (f & 4) { r.ended = 1; CHECK(s == ST_EOS, "%d", s); } else { mvbuf b; mv_Buffer(&b); mv_BufSetData(&b, px, cap); CHECK(s == ST_OK && movie_output(dec, i, &b) == ST_OK, "picture %d", r.frames);
                r.frames++; if (pts <= r.last) r.sorted = 0; r.last = pts; if (abs(px[0] - 128) > 2 || px[cap - 1] != px[cap - 2]) r.grey = 0; }
            mv_MediaDataD(&m); movie_release_output(dec, i); if (wall() - before > r.longest) r.longest = wall() - before; }
        else pause_us(300);
    }
    r.seconds = wall() - t0; movie_stop(dec); r.on_after = dm_movie_on(); pthread_mutex_lock(&ev_lock); quit = 1; pthread_cond_broadcast(&ev_cv); pthread_mutex_unlock(&ev_lock); pthread_join(t, NULL);
    movie_release(dec); movie_release(ext); free(px); CHECK(opened == 0, "%d files left open", opened); CHECK(!r.on_before && !r.on_after && !dm_movie_on(), "still counted as playing"); CHECK((r.sorted || repeats) && r.grey, "order %d, picture %d", r.sorted, r.grey); return r;
}
static void whole(void) { no_file = 0; ends_at = breaks_at = (size_t)-1; make(5, 0, 0); ends_at = len; }

int main(void) {
    const double S = 10; result r;   // ten times as fast as the clock
    whole(); r = play("act2/Act02start.webm", S, 0, 5); CHECK(r.frames == FRAMES && r.ended && r.on && r.seconds > .49 && r.seconds < 1.5, "%d pictures, ended %d after %.2f s", r.frames, r.ended, r.seconds);
    // Skipped by the player
    whole(); r = play("act2/Act02start.webm", S, 20, 5); CHECK(r.frames == 20 && !r.ended && r.on, "%d", r.frames);
    // Not there; not a video; cut off in the first bytes: over after about 0.1 s, without a picture
    whole(); no_file = 1; r = play("act2/Act02start.webm", 1, 0, 5); CHECK(!r.frames && r.ended && r.seconds < .6, "%d pictures, ended %d after %.2f s", r.frames, r.ended, r.seconds);
    whole(); memset(file, 0, len); r = play("act2/Act02start.webm", 1, 0, 5); CHECK(!r.frames && r.ended && r.seconds < .6, "%d pictures, ended %d after %.2f s", r.frames, r.ended, r.seconds);
    whole(); ends_at = 100; r = play("act2/Act02start.webm", 1, 0, 5); CHECK(!r.frames && r.ended && r.seconds < .6, "%d pictures, ended %d after %.2f s", r.frames, r.ended, r.seconds);
    // Left out to save space: it opens, and there is nothing in it
    whole(); ends_at = 0; r = play("act2/Act02start.webm", 1, 0, 5); CHECK(!r.frames && r.ended && r.seconds < .6, "%d pictures, ended %d after %.2f s", r.frames, r.ended, r.seconds);
    whole(); breaks_at = 0; r = play("act2/Act02start.webm", 1, 0, 5); CHECK(!r.frames && r.ended && r.seconds < .6, "%d pictures, ended %d after %.2f s", r.frames, r.ended, r.seconds);
    // Half of the file is missing, or can't be read: the first half plays, then it is over at once
    whole(); ends_at = frame_at[60]; r = play("act2/Act02start.webm", 1, 0, 9); CHECK(r.frames >= 55 && r.frames <= 61 && r.ended && r.seconds < 2.8, "%d pictures, ended %d after %.2f s", r.frames, r.ended, r.seconds);
    whole(); breaks_at = frame_at[140]; r = play("act2/Act02start.webm", S, 0, 5); CHECK(r.frames >= 139 && r.frames <= 141 && r.ended && r.seconds < 1.2, "%d pictures, ended %d after %.2f s", r.frames, r.ended, r.seconds);
    // The decoder gives up at a damaged picture: over at once, after the pictures before it
    whole(); make(5, 20, 21); r = play("act2/Act02start.webm", 1, 0, 9); CHECK(r.frames == 20 && r.ended && r.seconds < 1.2, "%d pictures, ended %d after %.2f s", r.frames, r.ended, r.seconds);
    // A slow decoder doesn't hold up the game's main thread
    whole(); slow_ms = 60; r = play("act2/Act02start.webm", S, 20, 5); slow_ms = 0; CHECK(r.frames == 20 && r.longest < .03, "%d pictures, the main thread waited %.0f ms", r.frames, r.longest * 1e3);
    // Late pictures: some are lost, the film isn't
    whole(); late = 1; r = play("act2/Act02start.webm", S, 0, 5); late = 0; CHECK(r.frames >= FRAMES - 16 && r.ended && r.seconds > .49 && r.seconds < 1.5, "%d pictures, ended %d after %.2f s", r.frames, r.ended, r.seconds);
    // The credits repeat, and are not a cutscene. A broken one doesn't spin
    repeats = 1; whole(); r = play("creditsloop.webm", 1000, FRAMES * 2 + 5, 9); CHECK(r.frames == FRAMES * 2 + 5 && rounds >= 2 && !r.on && !r.ended, "%d pictures, %d rounds, on %d", r.frames, rounds, r.on);
    whole(); no_file = 1; r = play("creditsloop.webm", 1, 0, .55); CHECK(!r.frames && !r.ended && !r.on && rounds >= 3 && rounds <= 6, "%d rounds", rounds); repeats = 0;
    if (fails) return 1;
    puts("MOVIE OK: whole, skipped, missing, no video, cut off, left out, unreadable, damaged, slow, repeated");
    return 0;
}
