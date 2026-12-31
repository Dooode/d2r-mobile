// The sharpening network for the item pictures (sharpen.py): realesr-general-x4v3 of Real-ESRGAN, 33 layers of one kind, four times the size.
// A computer and a handheld must get the same bytes, so nothing here leaves the order or the rounding of a sum to the compiler: no fused multiply-add,
// no fast math. sharpen.py has the same sums in numpy, and test_sharpen.py compares the bits.
#include <stdlib.h>
#include <string.h>
#pragma STDC FP_CONTRACT OFF

enum { WIDE = 64, LAYERS = 34 };                                      // features per pixel; the first layer has 3 inputs, the last one 48 outputs
typedef float v16 __attribute__((vector_size(64), aligned(4), may_alias));     // the compiler makes four or fewer registers of it

// w: [9 neighbours][inputs][64 outputs], then the 64 offsets. in and out: rows of pixels with their features side by side. in has a border of one pixel
static void layer(const float *w, const float *in, int inputs, int width, int height, const float *slope, float *out, int outputs) {
    const long row = (long)(width + 2) * inputs; const float *offset = w + 9 * inputs * WIDE;
    for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
        v16 a[4]; memcpy(a, offset, sizeof a); v16 a0 = a[0], a1 = a[1], a2 = a[2], a3 = a[3]; const v16 *k = (const v16 *)w;
        for (int t = 0; t < 9; t++) {
            const float *p = in + (y + t / 3) * row + (long)(x + t % 3) * inputs;
            for (int i = 0; i < inputs; i++, k += 4) { const float v = p[i]; a0 += k[0] * v; a1 += k[1] * v; a2 += k[2] * v; a3 += k[3] * v; }
        }
        a[0] = a0; a[1] = a1; a[2] = a2; a[3] = a3; const float *f = (const float *)a; float *o = out + ((long)y * width + x) * outputs;
        if (slope) for (int i = 0; i < outputs; i++) o[i] = f[i] > 0 ? f[i] : f[i] * slope[i];
        else memcpy(o, f, (size_t)outputs * sizeof *o);
    }
}
static void border(const float *from, float *to, int width, int height, int inputs) {   // zeros around, as the network was trained
    const size_t row = (size_t)(width + 2) * (size_t)inputs; memset(to, 0, row * (size_t)(height + 2) * sizeof *to);
    for (int y = 0; y < height; y++) memcpy(to + (size_t)(y + 1) * row + inputs, from + (size_t)y * (size_t)width * (size_t)inputs, (size_t)width * (size_t)inputs * sizeof *to);
}

// weights: for each layer the numbers of layer(), then 64 slopes (not for the last one). rgb: width * height * 3, 0 to 1. out: 16 times as many.
// 0 = done, -1 = no memory
__attribute__((visibility("default"))) int sharpen(const float *weights, const float *rgb, int width, int height, float *out) {
    const size_t n = (size_t)width * (size_t)height, edge = (size_t)(width + 2) * (size_t)(height + 2);
    float *a = malloc(n * WIDE * sizeof *a), *b = malloc(edge * WIDE * sizeof *b); if (!a || !b) { free(a); free(b); return -1; }
    border(rgb, b, width, height, 3);
    for (int l = 0; l < LAYERS; l++) {
        const int inputs = l ? WIDE : 3, last = l == LAYERS - 1; const float *slope = weights + (9 * inputs + 1) * WIDE;
        layer(weights, b, inputs, width, height, last ? NULL : slope, a, last ? 48 : WIDE); weights = slope + WIDE;
        if (!last) border(a, b, width, height, WIDE);
    }
    for (int y = 0; y < height * 4; y++) for (int x = 0; x < width * 4; x++) for (int c = 0; c < 3; c++) {   // 48 = 4 x 4 pixels of 3 colours, on top of the picture itself
        const size_t p = (size_t)(y / 4) * (size_t)width + (size_t)(x / 4);
        out[((size_t)y * (size_t)width * 4 + (size_t)x) * 3 + (size_t)c] = a[p * 48 + (size_t)(c * 16 + y % 4 * 4 + x % 4)] + rgb[p * 3 + (size_t)c];
    }
    free(a); free(b); return 0;
}
