// The marks around the map in the game's interface list (dm/host/dm_companion_mark.h): what the host writes, the engine reads back from the vertices
// that the game's own code makes of it, at any interface size; and no real picture is taken for a mark.
#include "../../host/dm_companion_mark.h"
#include <stdio.h>
#include <stdlib.h>
#define CHECK(c) do { if (!(c)) { printf("line %d: %s\n", __LINE__, #c); return 1; } } while (0)

// As the game does it: x = half width - x, y = half height + y, 1, u, v, for the corners (x1,y0) (x0,y0) (x1,y1) (x0,y1)
static void vertices(const uint32_t *w, float width, float height, float v[20]) {
    float e[8]; memcpy(e, w + 1, sizeof e);
    const int xi[4] = { 2, 0, 2, 0 }, yi[4] = { 1, 1, 3, 3 };
    for (int i = 0; i < 4; i++) { float *o = v + i * 5; o[0] = width / 2 - e[xi[i]]; o[1] = height / 2 + e[yi[i]]; o[2] = 1; o[3] = e[4 + xi[i]]; o[4] = e[4 + yi[i]]; }
}
int main(void) {
    const float rects[3][4] = { { 0, 0, 1, 1 }, { .6669f, .0367f, .9994f, .37f }, { .25f, 0, .75f, 1 } };
    const float sizes[5][2] = { { 1600, 900 }, { 1920, 1080 }, { 1280, 720 }, { 1333, 750 }, { 3840, 2160 } };
    uint32_t w[DM_MARK_WORDS]; float v[20], r[4];
    for (int k = DM_MARK_MAP; k <= DM_MARK_MAP_ONLY; k++) for (int s = 0; s < 5; s++) for (int q = 0; q < 3; q++) {
        dm_mark_write(w, k, rects[q]); CHECK(w[0] == 0); CHECK(!w[18] && !w[19]);
        vertices(w, sizes[s][0], sizes[s][1], v); CHECK(dm_mark_read(v, r) == k);
        for (int i = 0; i < 4; i++) CHECK(r[i] > rects[q][i] - 1e-4f && r[i] < rects[q][i] + 1e-4f);
    }
    // Pictures inside and around the screen, plain areas, thin lines, and one far away but with a width
    srand(7);
    for (int n = 0; n < 200000; n++) {
        const float x = (float)(rand() % 8000 - 4000), y = (float)(rand() % 8000 - 4000), dx = (float)(rand() % 300), dy = (float)(rand() % 300);
        memset(w, 0, sizeof w); const float e[8] = { x, y, x + dx, y + dy, 0, 0, 1, 1 }; memcpy(w + 1, e, sizeof e);
        vertices(w, 1600, 900, v); CHECK(dm_mark_read(v, r) == DM_MARK_NONE);
    }
    const float far[8] = { 3000000, 0, 3000010, 4096, 0, 0, 1, 1 }; memcpy(w + 1, far, sizeof far); vertices(w, 1600, 900, v); CHECK(dm_mark_read(v, r) == DM_MARK_NONE);
    puts("companion marks: ok"); return 0;
}
