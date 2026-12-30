// Marks in the game's interface drawing list, for the second screen companion (dm_companion.c).
// Pure functions without game or graphics dependencies: the host writes the marks, the Vulkan engine reads them back from the vertices, a host test
// checks both.
//
// The game collects its whole interface in one list of 32-bit words, and one function (1.0.34 main+0x16d71cc) turns it into draws later, on the
// render thread. Each entry starts with its kind. Kind 0, 22 words, is what the map consists of, a tinted picture:
//   word 1-4    x0, y0, x1, y1   in pixels; vertex x = half width - x, vertex y = half height + y
//   word 5-8    u0, v0, u1, v1   passed to the vertices as they are
//   word 9-12   color, alpha last
//   word 13-16  clip rectangle, all 0 = none
//   word 18-19  texture, 0 = a plain area
// The four vertices (5 floats: x, y, 1, u, v) come out as (x1,y0,u1,v0) (x0,y0,u0,v0) (x1,y1,u1,v1) (x0,y1,u0,v1).
// A mark is such an entry without texture, width or color, far outside the picture, so it is invisible even where nothing reads it. Its height carries
// the kind of mark, and u and v carry the part of the picture that the map covers.
#pragma once
#include <stdint.h>
#include <string.h>

enum { DM_MARK_WORDS = 22, DM_MARK_VERTEX_BYTES = 80 };
enum { DM_MARK_NONE = 0, DM_MARK_MAP = 1, DM_MARK_END = 2, DM_MARK_MAP_ONLY = 3 };   // MAP_ONLY: the map must not show on the main screen
#define DM_MARK_FAR 3000000.0f     // exact in a float together with half a screen and the height below
#define DM_MARK_STEP 4096.0f

static inline void dm_mark_write(uint32_t out[DM_MARK_WORDS], int kind, const float rect[4]) {
    float p[8] = { DM_MARK_FAR, DM_MARK_FAR, DM_MARK_FAR, DM_MARK_FAR + DM_MARK_STEP * (float)kind, rect[0], rect[1], rect[2], rect[3] };
    memset(out, 0, DM_MARK_WORDS * 4);
    memcpy(out + 1, p, sizeof p);
}
// v = the 4 vertices of a draw, 20 bytes each. Returns the kind of mark; rect gets the covered part (0..1: x0, y0, x1, y1)
static inline int dm_mark_read(const void *v, float rect[4]) {
    float a[5], b[5], c[5];
    memcpy(a, v, 20);
    if (!(a[0] < -DM_MARK_FAR / 2)) return DM_MARK_NONE;
    memcpy(b, (const char *)v + 20, 20); memcpy(c, (const char *)v + 40, 20);
    if (a[0] != b[0] || a[0] != c[0] || a[1] != b[1] || !(a[1] > DM_MARK_FAR / 2)) return DM_MARK_NONE;
    float k = (c[1] - a[1]) / DM_MARK_STEP;
    if (k != DM_MARK_MAP && k != DM_MARK_END && k != DM_MARK_MAP_ONLY) return DM_MARK_NONE;
    rect[0] = b[3]; rect[1] = b[4]; rect[2] = c[3]; rect[3] = c[4];
    return (int)k;
}
