// Sound output of hle_audio.c on Android when the system takes the stream away: opening fails, the stream is lost in the background or during play.
// Whatever happens, the game's buffers must keep being released (else its audio thread stalls), and sound must come back without a restart.
// Fake sound card and the first scenarios from D2R-Rakanishu 1.1.0 (MIT), N1v0k, https://github.com/N1v0k/D2R-Rakanishu.
// Run (Mac or Linux): cc -O1 -w -I dm/android/tests/fake_aaudio -I dm/host dm/android/tests/test_audio_reopen.c -lpthread -o <outside the repository>
#include <errno.h>
#include <pthread.h>
#include <semaphore.h>
#include <signal.h>
#include <stdatomic.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/mman.h>
#include <sys/stat.h>
#include <time.h>
#include <unistd.h>
#ifdef __APPLE__
#include <TargetConditionals.h>
#include <mach/mach.h>
#include <pthread/qos.h>
#include "../../host/dm_sect.h"   // the object file is still a Mac one: keep its section names
#endif
// On a Mac: all system headers are in by now, so the host code below can be switched to its Android side
#undef __APPLE__
#undef __ANDROID__
#define __ANDROID__ 1
#define AA_RETRY_US 20000
// macOS has no unnamed POSIX semaphores
typedef struct { pthread_mutex_t m; pthread_cond_t c; int n; } test_sem;
static int t_init(test_sem *s) { pthread_mutex_init(&s->m, NULL); pthread_cond_init(&s->c, NULL); s->n = 0; return 0; }
static int t_post(test_sem *s) { pthread_mutex_lock(&s->m); s->n++; pthread_cond_signal(&s->c); pthread_mutex_unlock(&s->m); return 0; }
static int t_wait(test_sem *s) { pthread_mutex_lock(&s->m); while (!s->n) pthread_cond_wait(&s->c, &s->m); s->n--; pthread_mutex_unlock(&s->m); return 0; }
#define sem_t test_sem
#define sem_init(s, a, b) t_init(s)
#define sem_post t_post
#define sem_wait t_wait
#define sem_destroy(s) (void)(s)
#include "../../host/hle_audio.c"

uint64_t now_ns(void) { struct timespec t; clock_gettime(CLOCK_MONOTONIC, &t); return (uint64_t)t.tv_sec * 1000000000ull + (uint64_t)t.tv_nsec; }
static struct { const void *k; void *v; } om[8];
void *objmap_get(const void *k) { for (int i = 0; i < 8; i++) if (om[i].k == k) return om[i].v; return NULL; }
void objmap_put(const void *k, void *v) { for (int i = 0; i < 8; i++) if (!om[i].k) { om[i].k = k; om[i].v = v; return; } }
void *objmap_del(const void *k) { for (int i = 0; i < 8; i++) if (om[i].k == k) { om[i].k = 0; return om[i].v; } return NULL; }
void hle_signal_system_event(void *g) { (void)g; }
void hle_bind_system_event(void *g, int autoclear) { (void)g; (void)autoclear; }

struct AAudioStreamBuilderStruct { int32_t ch; AAudioStream_dataCallback cb; AAudioStream_errorCallback err; void *user; };
struct AAudioStreamStruct { int32_t ch; AAudioStream_dataCallback cb; AAudioStream_errorCallback err; void *user; aaudio_stream_state_t state; pthread_t th; _Atomic int run; };
static _Atomic int g_open_fails, g_live, g_started, g_opens;
static AAudioStream *_Atomic g_last;
aaudio_result_t AAudio_createStreamBuilder(AAudioStreamBuilder **b) { *b = calloc(1, sizeof **b); return AAUDIO_OK; }
void AAudioStreamBuilder_setDirection(AAudioStreamBuilder *b, int32_t v) { (void)b; (void)v; }
void AAudioStreamBuilder_setSampleRate(AAudioStreamBuilder *b, int32_t v) { (void)b; (void)v; }
void AAudioStreamBuilder_setChannelCount(AAudioStreamBuilder *b, int32_t v) { b->ch = v; }
void AAudioStreamBuilder_setFormat(AAudioStreamBuilder *b, int32_t v) { (void)b; (void)v; }
void AAudioStreamBuilder_setSharingMode(AAudioStreamBuilder *b, int32_t v) { (void)b; (void)v; }
void AAudioStreamBuilder_setPerformanceMode(AAudioStreamBuilder *b, int32_t v) { (void)b; (void)v; }
void AAudioStreamBuilder_setUsage(AAudioStreamBuilder *b, int32_t v) { (void)b; (void)v; }
void AAudioStreamBuilder_setContentType(AAudioStreamBuilder *b, int32_t v) { (void)b; (void)v; }
void AAudioStreamBuilder_setDataCallback(AAudioStreamBuilder *b, AAudioStream_dataCallback cb, void *user) { b->cb = cb; b->user = user; }
void AAudioStreamBuilder_setErrorCallback(AAudioStreamBuilder *b, AAudioStream_errorCallback cb, void *user) { b->err = cb; (void)user; }
aaudio_result_t AAudioStreamBuilder_openStream(AAudioStreamBuilder *b, AAudioStream **s) {
    if (g_open_fails) { if (g_open_fails > 0) g_open_fails--; *s = NULL; return AAUDIO_ERROR_UNAVAILABLE; }   // -1 = fails until told otherwise
    AAudioStream *n = calloc(1, sizeof *n); n->ch = b->ch; n->cb = b->cb; n->err = b->err; n->user = b->user; n->state = AAUDIO_STREAM_STATE_OPEN;
    g_live++; g_opens++; g_last = *s = n; return AAUDIO_OK;
}
aaudio_result_t AAudioStreamBuilder_delete(AAudioStreamBuilder *b) { free(b); return AAUDIO_OK; }
int32_t AAudioStream_getSampleRate(AAudioStream *s) { (void)s; return RATE; }
int32_t AAudioStream_getChannelCount(AAudioStream *s) { return s->ch; }
int32_t AAudioStream_getSharingMode(AAudioStream *s) { (void)s; return AAUDIO_SHARING_MODE_EXCLUSIVE; }
int32_t AAudioStream_getPerformanceMode(AAudioStream *s) { (void)s; return AAUDIO_PERFORMANCE_MODE_LOW_LATENCY; }
int32_t AAudioStream_getFramesPerBurst(AAudioStream *s) { (void)s; return 240; }
aaudio_result_t AAudioStream_setBufferSizeInFrames(AAudioStream *s, int32_t v) { (void)s; return v; }
int32_t AAudioStream_getBufferSizeInFrames(AAudioStream *s) { (void)s; return 480; }
int32_t AAudioStream_getBufferCapacityInFrames(AAudioStream *s) { (void)s; return 960; }
static void *dev_thread(void *p) {
    AAudioStream *s = p; static int16_t buf[240 * 8];
    while (s->run) { s->cb(s, s->user, buf, 240); usleep(5000); }
    return NULL;
}
aaudio_result_t AAudioStream_requestStart(AAudioStream *s) {
    if (s->state == AAUDIO_STREAM_STATE_DISCONNECTED) return AAUDIO_ERROR_INVALID_STATE;
    if (s->state == AAUDIO_STREAM_STATE_STARTED) return AAUDIO_OK;
    s->state = AAUDIO_STREAM_STATE_STARTED; s->run = 1; g_started++; pthread_create(&s->th, NULL, dev_thread, s); return AAUDIO_OK;
}
static void halt(AAudioStream *s) { if (s->run) { s->run = 0; pthread_join(s->th, NULL); g_started--; } }
aaudio_result_t AAudioStream_requestStop(AAudioStream *s) { if (s->state == AAUDIO_STREAM_STATE_STARTED) { halt(s); s->state = AAUDIO_STREAM_STATE_STOPPED; } return AAUDIO_OK; }
aaudio_result_t AAudioStream_close(AAudioStream *s) { halt(s); g_live--; if (g_last == s) g_last = NULL; free(s); return AAUDIO_OK; }
const char *AAudio_convertResultToText(aaudio_result_t r) { return r == AAUDIO_OK ? "AAUDIO_OK" : "AAUDIO_ERROR"; }
// The system takes the running stream away and reports it, as when Bluetooth disconnects
static void lose_running(void) { AAudioStream *s = g_last; halt(s); s->state = AAUDIO_STREAM_STATE_DISCONNECTED; s->err(s, s->user, AAUDIO_ERROR_DISCONNECTED); }

static char g_out[64], g_ev[64];
static gbuf g_b[8]; static int16_t g_pcm[8][240 * 2];
static int pump(int ms) {   // the game's side: takes released buffers back and queues them again. Returns how many
    int released = 0; uint64_t end = now_ns() + (uint64_t)ms * 1000000ull;
    while (now_ns() < end) { gbuf *r = h_au_Released(g_out); if (r) { released++; h_au_Append(g_out, r); } else usleep(1000); }
    return released;
}
static int fails;
static void check(int ok, const char *what) { printf("%s %s\n", ok ? "PASS" : "FAIL", what); fails += !ok; }
static int silent(void) { return g_live == 0 && pump(100) > 5; }
static int sounding(void) { uint64_t c0 = dm_audio_render_calls(); int rel = pump(100); return g_live == 1 && g_started == 1 && dm_audio_render_calls() > c0 && rel > 5; }

int main(void) {
    setvbuf(stdout, NULL, _IOLBF, 0);
    uint8_t prm[16]; h_au_InitParam(prm);

    dm_audio_suspend(1);
    g_open_fails = -1;
    if (h_au_Open(g_out, g_ev, NULL, prm)) return 1;
    for (int i = 0; i < 8; i++) { h_au_SetBuf(&g_b[i], g_pcm[i], sizeof g_pcm[i], sizeof g_pcm[i]); h_au_Append(g_out, &g_b[i]); }
    h_au_Start(g_out);
    check(silent(), "opening failed while away: silent, buffers released");
    g_open_fails = 0;
    dm_audio_suspend(0);
    check(sounding(), "coming back opens and starts a stream");

    dm_audio_suspend(1);
    check(g_started == 0 && pump(50) > 3, "away: stream stopped, buffers released");
    AAudioStream *lost = g_last; if (!lost) return puts("FAIL no stream to lose"), 1;
    lost->state = AAUDIO_STREAM_STATE_DISCONNECTED;
    int opens = g_opens;
    dm_audio_suspend(0);
    check(g_opens == opens + 1 && sounding(), "stream lost while away: coming back replaces it");

    opens = g_opens;
    lose_running(); pump(30);
    check(g_opens == opens + 1 && sounding(), "stream lost during play: replaced at once");

    g_open_fails = 3;
    lose_running(); pump(10);
    check(g_live == 0 && pump(20) > 0, "no output for the moment: silent, buffers released");
    pump(200);
    check(sounding(), "sound returns on its own, without leaving the app");

    g_open_fails = -1;
    lose_running(); pump(30);
    check(silent(), "output gone for good: silent, buffers released");
    dm_audio_suspend(1); pump(AA_TRIES * AA_RETRY_US / 1000 + 100);
    g_open_fails = 0;
    check(silent(), "away: nothing is opened in the background");
    dm_audio_suspend(0);
    check(sounding(), "the next return brings sound back");

    dm_audio_suspend(1);
    g_last->state = AAUDIO_STREAM_STATE_DISCONNECTED; g_open_fails = 4;
    dm_audio_suspend(0);
    check(g_live == 0 && pump(20) > 0, "coming back too early: silent, buffers released");
    pump(200);
    check(sounding(), "and sound returns on its own");

    h_au_Stop(g_out);
    check(g_started == 0, "stopped by the game");
    g_last->state = AAUDIO_STREAM_STATE_DISCONNECTED;
    h_au_Start(g_out);
    check(sounding(), "started again: a lost stream is replaced");

    g_open_fails = -1; lose_running(); pump(30);
    h_au_Close(g_out);   // while the retry is still going on
    usleep(3 * AA_RETRY_US);
    check(g_live == 0 && g_started == 0, "closed during a retry: nothing left behind");
    printf("test_audio_reopen: %d failed\n", fails);
    return fails != 0;
}
