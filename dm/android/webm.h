// Reads the video track of a WebM file, packet by packet. Small on purpose: the game's cutscenes have one VP8 track and no lacing, and
// their sound comes from other files. The caller gives a function that reads bytes at an offset (0 = end, negative = error); it is only
// called from inside these functions, because the game's own file reader must run on the game's thread.
#pragma once
#include <stdint.h>
#include <stdlib.h>
#include <string.h>

typedef struct {
    int64_t (*read)(void *, int64_t, void *, size_t);
    void *opaque;
    int64_t at, first;            // the next element; the first cluster
    uint64_t scale, track;        // nanoseconds for one tick; number of the video track
    int64_t cluster, duration_us; // time of the current cluster in ticks
    int width, height;
    uint8_t *packet; size_t size, room;
    int64_t pts_us; int key;
} dm_webm;

enum { DM_WEBM_BAD = -1000, DM_WEBM_READ = -1001, DM_WEBM_CODEC = -1002, DM_WEBM_MEMORY = -1003 };
#define DM_WEBM_UNKNOWN UINT64_MAX

// A number of the file format: its length in bytes, or 0. An ID keeps the marker bit, a size loses it
static inline int webm_number(const uint8_t *p, size_t n, int id, uint64_t *out) {
    if (!n || !p[0]) return 0;
    int len = __builtin_clz((unsigned)p[0]) - 23;
    if ((size_t)len > n) return 0;
    uint64_t v = id ? p[0] : p[0] & (0xffu >> len);
    int ones = !id && v == (0xffu >> len);
    for (int i = 1; i < len; i++) { v = v << 8 | p[i]; ones &= p[i] == 0xff; }
    *out = ones ? DM_WEBM_UNKNOWN : v;
    return len;
}
static inline uint64_t webm_uint(const uint8_t *p, uint64_t n) { uint64_t v = 0; for (uint64_t i = 0; i < n && i < 8; i++) v = v << 8 | p[i]; return v; }
static inline double webm_float(const uint8_t *p, uint64_t n) {
    uint64_t v = webm_uint(p, n); double d = 0; float f; uint32_t w = (uint32_t)v;
    if (n == 8) memcpy(&d, &v, 8); else if (n == 4) { memcpy(&f, &w, 4); d = f; }
    return d;
}
// The next element inside memory. 1 = found, 0 = end, negative = damaged
static inline int webm_child(const uint8_t *p, uint64_t n, uint64_t *at, uint64_t *id, const uint8_t **body, uint64_t *size) {
    if (*at >= n) return 0;
    int a = webm_number(p + *at, n - *at, 1, id), b = a ? webm_number(p + *at + a, n - *at - a, 0, size) : 0;
    if (!b || *size > n - *at - a - b) return DM_WEBM_BAD;
    *body = p + *at + a + b; *at += a + b + *size;
    return 1;
}
// The element at `at` in the file: where its content starts. 1 = found, 0 = end of the file
static inline int webm_element(dm_webm *w, int64_t at, uint64_t *id, uint64_t *size, int64_t *body) {
    uint8_t b[12]; int64_t got = w->read(w->opaque, at, b, sizeof b);
    if (got < 0) return DM_WEBM_READ;
    if (!got) return 0;
    int n = webm_number(b, (size_t)got, 1, id), m = n ? webm_number(b + n, (size_t)got - n, 0, size) : 0;
    if (!m || n > 4) return DM_WEBM_BAD;
    if (*size != DM_WEBM_UNKNOWN && *size > (uint64_t)(INT64_MAX - at - n - m)) return DM_WEBM_BAD;
    *body = at + n + m;
    return 1;
}
static inline int webm_load(dm_webm *w, int64_t at, uint64_t size) {
    if (size > 64u << 20) return DM_WEBM_BAD;
    if (size > w->room) { uint8_t *p = realloc(w->packet, size); if (!p) return DM_WEBM_MEMORY; w->packet = p; w->room = size; }
    for (uint64_t done = 0; done < size;) {
        int64_t got = w->read(w->opaque, at + (int64_t)done, w->packet + done, size - done);
        if (got <= 0 || (uint64_t)got > size - done) return DM_WEBM_READ;
        done += (uint64_t)got;
    }
    w->size = size;
    return 1;
}
static inline int webm_tracks(dm_webm *w) {
    uint64_t at = 0, id, size; const uint8_t *entry; int r;
    while ((r = webm_child(w->packet, w->size, &at, &id, &entry, &size)) > 0) {
        if (id != 0xAE) continue;
        uint64_t in = 0, n, number = 0, type = 0, width = 0, height = 0; const uint8_t *v; int vp8 = 0;
        while ((r = webm_child(entry, size, &in, &id, &v, &n)) > 0) {
            if (id == 0xD7) number = webm_uint(v, n);
            else if (id == 0x83) type = webm_uint(v, n);
            else if (id == 0x86) vp8 = n == 5 && !memcmp(v, "V_VP8", 5);
            else if (id == 0xE0) {
                uint64_t deep = 0, k; const uint8_t *x;
                while ((r = webm_child(v, n, &deep, &id, &x, &k)) > 0) { if (id == 0xB0) width = webm_uint(x, k); else if (id == 0xBA) height = webm_uint(x, k); }
                if (r < 0) return r;
            }
        }
        if (r < 0) return r;
        if (type != 1) continue;
        if (!vp8 || !number || !width || !height || width > 4096 || height > 4096 || (width | height) & 1) return DM_WEBM_CODEC;
        w->track = number; w->width = (int)width; w->height = (int)height;
        return 1;
    }
    return r < 0 ? r : DM_WEBM_CODEC;
}

static inline void dm_webm_close(dm_webm *w) { free(w->packet); w->packet = NULL; }
// 1 = ready to read packets
static inline int dm_webm_open(dm_webm *w, int64_t (*read)(void *, int64_t, void *, size_t), void *opaque) {
    *w = (dm_webm){.read = read, .opaque = opaque, .scale = 1000000};
    int64_t at = 0, body; uint64_t id, size; double ticks = 0; int r;
    while ((r = webm_element(w, at, &id, &size, &body)) > 0) {
        if (id == 0x18538067) { at = body; continue; }                               // Segment: go in
        if (id == 0x1F43B675) { w->first = w->at = at; break; }                      // the first Cluster
        if (size == DM_WEBM_UNKNOWN) return DM_WEBM_BAD;
        if (id == 0x1549A966) {                                                      // Info
            if ((r = webm_load(w, body, size)) < 0) return r;
            uint64_t in = 0, n; const uint8_t *v;
            while ((r = webm_child(w->packet, w->size, &in, &id, &v, &n)) > 0) { if (id == 0x2AD7B1) w->scale = webm_uint(v, n); else if (id == 0x4489) ticks = webm_float(v, n); }
            if (r < 0) return r;
        } else if (id == 0x1654AE6B) {                                               // Tracks
            if ((r = webm_load(w, body, size)) < 0 || (r = webm_tracks(w)) < 0) return r;
        }
        at = body + (int64_t)size;
    }
    if (r < 0) return r;
    double us = ticks * (double)w->scale / 1000;
    if (!w->first || !w->track || !w->scale || !(us >= 1) || us > 86400e6) return DM_WEBM_BAD;
    w->duration_us = (int64_t)us;
    return 1;
}
// 1 = the next picture is in packet / size / pts_us, 0 = end
static inline int dm_webm_next(dm_webm *w) {
    uint64_t id, size; int64_t body; int r;
    while ((r = webm_element(w, w->at, &id, &size, &body)) > 0) {
        if (id == 0x1F43B675 || id == 0xA0) { w->at = body; continue; }              // Cluster, BlockGroup: go in
        if (size == DM_WEBM_UNKNOWN) return DM_WEBM_BAD;
        w->at = body + (int64_t)size;
        if (id != 0xE7 && id != 0xA3 && id != 0xA1) continue;                        // anything but Timecode, SimpleBlock, Block
        if ((r = webm_load(w, body, size)) < 0) return r;
        if (id == 0xE7) {
            uint64_t t = webm_uint(w->packet, size); if (t > 1ull << 40) return DM_WEBM_BAD;
            w->cluster = (int64_t)t; continue;
        }
        uint64_t track; int n = webm_number(w->packet, w->size, 0, &track);
        if (!n || w->size < (size_t)n + 4) return DM_WEBM_BAD;
        if (track != w->track) continue;
        const uint8_t *h = w->packet + n;
        if (h[2] & 6) return DM_WEBM_BAD;                                            // several pictures in one block
        int64_t ticks = w->cluster + (int16_t)(h[0] << 8 | h[1]);
        double us = (double)ticks * (double)w->scale / 1000;
        if (us < -86400e6 || us > 86400e6) return DM_WEBM_BAD;
        w->pts_us = (int64_t)us;
        w->size -= (size_t)n + 3; memmove(w->packet, h + 3, w->size);
        w->key = !(w->packet[0] & 1);                                                // VP8: bit 0 is clear in a key frame
        return 1;
    }
    return r;
}
// To the cluster that contains this time. The game only ever asks for 0, to repeat a video
static inline int dm_webm_seek(dm_webm *w, int64_t pts_us) {
    int64_t at = w->first, best = w->first, body, in; uint64_t id, size, n; int r;
    while (pts_us > 0 && (r = webm_element(w, at, &id, &size, &body)) > 0 && size != DM_WEBM_UNKNOWN) {
        if (id == 0x1F43B675) {
            if ((r = webm_element(w, body, &id, &n, &in)) <= 0) return r < 0 ? r : DM_WEBM_BAD;
            if (id == 0xE7) { if ((r = webm_load(w, in, n)) < 0) return r; if ((double)webm_uint(w->packet, n) * (double)w->scale / 1000 > (double)pts_us) break; best = at; }
        }
        at = body + (int64_t)size;
    }
    w->at = best;
    return 1;
}
