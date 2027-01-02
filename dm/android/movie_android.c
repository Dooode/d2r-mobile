// The game's cutscenes on Android: dm_movie_decode.h with Android's own VP8 decoder, so the app needs no video library. The game does the
// sound, the subtitles, the clock and skipping; hle_movie.c hands it the pictures as NV12.
//
// Android's software decoder is asked for first. It is on every device since Android 10, gives plain memory in a known layout, and
// 1280x720 at 30 pictures a second is little work. A maker's hardware decoder is only the second choice.
#include "../host/dm_movie_decode.h"
#include "webm.h"
#include <media/NdkMediaCodec.h>
#include <media/NdkMediaFormat.h>
#include <stdio.h>

enum { I420 = 19, NV12 = 21, FLEXIBLE = 0x7f420888 };   // MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420…
#define WAIT_US 500000

struct dm_movie_decode {
    dm_webm file;
    AMediaCodec *codec;
    struct plane { int64_t at, across, down; } plane[3];   // Y, U and V in the decoder's pictures: first byte, step to the next one, step to the next row
    int damage, count;                // test switch DM_MOVIE_DAMAGE=<n>: packet n of every film reaches the decoder broken
    int known, late;                  // late: pictures in a row that didn't come in time
    uint8_t *nv12; size_t bytes;
};

void dm_movie_decode_close(dm_movie_decode *d) {
    if (!d) return;
    if (d->codec) { AMediaCodec_stop(d->codec); AMediaCodec_delete(d->codec); }
    dm_webm_close(&d->file);
    free(d->nv12);
    free(d);
}

static int start(dm_movie_decode *d) {
    static const char mime[] = "video/x-vnd.on2.vp8";
    for (int i = 0; i < 2; i++) {
        d->codec = i ? AMediaCodec_createDecoderByType(mime) : AMediaCodec_createCodecByName("c2.android.vp8.decoder");
        if (!d->codec) continue;
        AMediaFormat *f = AMediaFormat_new();
        AMediaFormat_setString(f, AMEDIAFORMAT_KEY_MIME, mime);
        AMediaFormat_setInt32(f, AMEDIAFORMAT_KEY_WIDTH, d->file.width);
        AMediaFormat_setInt32(f, AMEDIAFORMAT_KEY_HEIGHT, d->file.height);
        AMediaFormat_setInt32(f, AMEDIAFORMAT_KEY_COLOR_FORMAT, FLEXIBLE);
        media_status_t r = AMediaCodec_configure(d->codec, f, NULL, NULL, 0);
        AMediaFormat_delete(f);
        if (r == AMEDIA_OK && AMediaCodec_start(d->codec) == AMEDIA_OK) return 1;
        AMediaCodec_delete(d->codec); d->codec = NULL;
    }
    return 0;
}

dm_movie_decode *dm_movie_decode_open(dm_movie_read read, void *opaque, dm_movie_info *info, char *error, size_t bytes) {
    dm_movie_decode *d = calloc(1, sizeof *d);
    if (!d) { snprintf(error, bytes, "out of memory"); return NULL; }
    int r = dm_webm_open(&d->file, read, opaque);
    if (r < 0) { snprintf(error, bytes, "not a WebM file with one VP8 track (%d)", r); dm_movie_decode_close(d); return NULL; }
    d->bytes = (size_t)d->file.width * d->file.height * 3 / 2;
    d->nv12 = malloc(d->bytes);
    if (!d->nv12 || !start(d)) { snprintf(error, bytes, "Android has no VP8 decoder for it"); dm_movie_decode_close(d); return NULL; }
    *info = (dm_movie_info){d->file.width, d->file.height, d->file.duration_us};
    const char *e = getenv("DM_MOVIE_DAMAGE"); d->damage = e ? atoi(e) : 0;
    return d;
}

int dm_movie_decode_read(dm_movie_decode *d, const uint8_t **data, int *size, int64_t *pts) {
    int r = dm_webm_next(&d->file);
    if (r > 0 && ++d->count == d->damage) memset(d->file.packet, 0xa5, d->file.size);
    if (r > 0) { *data = d->file.packet; *size = (int)d->file.size; *pts = d->file.pts_us; }
    return r;
}

// Android says where the planes are in "image-data" (struct MediaImage2: type, planes, width, height, bits, bits in memory, then five numbers
// a plane: offset, step across, step down, and by how much it is smaller each way). Without it, the colour number has to do
static void layout(dm_movie_decode *d) {
    AMediaFormat *f = AMediaCodec_getOutputFormat(d->codec);
    d->known = 0;
    if (!f) return;
    int color = 0, stride = d->file.width, rows = d->file.height; void *image = NULL; size_t bytes = 0; int32_t m[21];
    AMediaFormat_getInt32(f, AMEDIAFORMAT_KEY_COLOR_FORMAT, &color);
    AMediaFormat_getInt32(f, AMEDIAFORMAT_KEY_STRIDE, &stride);
    AMediaFormat_getInt32(f, AMEDIAFORMAT_KEY_SLICE_HEIGHT, &rows);
    if (AMediaFormat_getBuffer(f, "image-data", &image, &bytes) && image && bytes >= sizeof m) {
        memcpy(m, image, sizeof m);
        d->known = m[0] == 1 && m[1] == 3 && m[5] == 8 && m[9] == 1 && m[10] == 1 && m[14] == 2 && m[15] == 2 && m[19] == 2 && m[20] == 2;
        for (int i = 0; i < 3; i++) d->plane[i] = (struct plane){(uint32_t)m[6 + 5 * i], m[7 + 5 * i], m[8 + 5 * i]};
    } else if (stride >= d->file.width && rows >= d->file.height && (color == I420 || color == NV12)) {
        const int64_t uv = (int64_t)stride * rows, half = (stride + 1) / 2;
        d->known = 1;
        d->plane[0] = (struct plane){0, 1, stride};
        d->plane[1] = color == NV12 ? (struct plane){uv, 2, stride} : (struct plane){uv, 1, half};
        d->plane[2] = color == NV12 ? (struct plane){uv + 1, 2, stride} : (struct plane){uv + half * ((rows + 1) / 2), 1, half};
    }
    fprintf(stderr, "[dm] cutscene pictures: colour format %d, row %d bytes, %d rows, U at %lld, V at %lld, step %lld%s\n", color, stride, rows,
            (long long)d->plane[1].at, (long long)d->plane[2].at, (long long)d->plane[1].across, d->known ? "" : ", a layout we can't read");
    AMediaFormat_delete(f);
}

// The decoder's picture, packed to NV12: all of Y, then U and V in turn
static int convert(dm_movie_decode *d, const uint8_t *p, size_t have) {
    const int w = d->file.width, h = d->file.height;
    if (!d->known) return 0;
    for (int i = 0; i < 3; i++) {
        const struct plane *l = &d->plane[i]; const int pw = i ? w / 2 : w, ph = i ? h / 2 : h;
        if (l->across < 1 || l->down < l->across * (pw - 1) + 1 || l->at + l->down * (ph - 1) + l->across * (pw - 1) >= (int64_t)have) return 0;
    }
    uint8_t *out = d->nv12; const struct plane *y0 = &d->plane[0], *u = &d->plane[1], *v = &d->plane[2];
    for (int y = 0; y < h; y++, out += w) {
        const uint8_t *in = p + y0->at + y0->down * y;
        if (y0->across == 1) memcpy(out, in, w); else for (int x = 0; x < w; x++) out[x] = in[y0->across * x];
    }
    const int packed = u->across == 2 && v->across == 2 && v->at == u->at + 1 && u->down == v->down;
    for (int y = 0; y < h / 2; y++, out += w) {
        const uint8_t *cb = p + u->at + u->down * y, *cr = p + v->at + v->down * y;
        if (packed) memcpy(out, cb, w);
        else for (int x = 0; x < w / 2; x++) { out[2 * x] = cb[u->across * x]; out[2 * x + 1] = cr[v->across * x]; }
    }
    return 1;
}

// One packet in, its picture out. VP8 never holds a picture back, so waiting for it here keeps this as simple as a library would be, and at
// the end of the file nothing is left to fetch
int dm_movie_decode_send(dm_movie_decode *d, int eos, dm_movie_frame deliver, void *opaque) {
    if (eos || !d->file.size) return 0;
    ssize_t in = AMediaCodec_dequeueInputBuffer(d->codec, WAIT_US);
    if (in < 0) return -1;
    size_t room = 0; uint8_t *to = AMediaCodec_getInputBuffer(d->codec, (size_t)in, &room);
    if (!to || room < d->file.size) return -2;
    memcpy(to, d->file.packet, d->file.size);
    int64_t pts = d->file.pts_us, wait = d->file.packet[0] >> 4 & 1 ? WAIT_US : 0;   // bit 4: this picture is shown. Others only help later ones
    if (AMediaCodec_queueInputBuffer(d->codec, (size_t)in, 0, d->file.size, (uint64_t)pts, 0) != AMEDIA_OK) return -3;
    for (;;) {
        AMediaCodecBufferInfo b; ssize_t i = AMediaCodec_dequeueOutputBuffer(d->codec, &b, wait);
        if (i == AMEDIACODEC_INFO_TRY_AGAIN_LATER) return wait && ++d->late > 3 ? -6 : 0;   // a busy device may be late once; after two seconds nothing comes any more
        if (i == AMEDIACODEC_INFO_OUTPUT_FORMAT_CHANGED) { layout(d); continue; }
        if (i == AMEDIACODEC_INFO_OUTPUT_BUFFERS_CHANGED) continue;
        if (i < 0) return -4;
        if (!d->known) layout(d);
        size_t have = 0; const uint8_t *p = AMediaCodec_getOutputBuffer(d->codec, (size_t)i, &have);
        int ok = p && b.size > 0 && convert(d, p + b.offset, (size_t)b.size);
        AMediaCodec_releaseOutputBuffer(d->codec, (size_t)i, false);
        if (!ok) return -5;
        int r = deliver(opaque, d->nv12, d->bytes, b.presentationTimeUs);
        if (r < 0) return r;
        if (b.presentationTimeUs >= pts) wait = d->late = 0;
    }
}

int dm_movie_decode_seek(dm_movie_decode *d, int64_t pts) {
    int r = dm_webm_seek(&d->file, pts);
    d->file.size = 0;
    return r < 0 ? r : AMediaCodec_flush(d->codec) == AMEDIA_OK ? 0 : -1;
}
