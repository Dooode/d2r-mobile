// Saving while a film plays: one server step in a frame the film holds. Plain C without the game, so host/tests/t_film_save.c can test it. diag.c film_tick fills it in.
// The steps are the main loop's own, in its order. A save needs all of them: the tick makes it, serve sends it in parts, and the client puts them together and writes.
#pragma once
#include <stdint.h>

typedef struct { uint8_t *from, *to; uint64_t ok; } dm_sysmsg_t;   // the game's optional span: 24 bytes, returned through x8, only the low byte of ok counts
typedef struct {
    volatile uint32_t *deadline;      // of the next tick, main+0x2d685d8. A tick runs when it is not later than the time it is given
    volatile uint8_t *client;         // 0 while the server's code runs, 1 for the client's
    int (*tick)(uint32_t);
    void (*serve)(uint32_t);          // after each tick, the server's work for its clients
    void **con;                       // the client's end of the connection. First method: next system message. Game messages have a queue of their own, left alone here
    void (*take)(dm_sysmsg_t *);      // the client's handling of a system message
} dm_film_step_t;

static inline void dm_film_step(const dm_film_step_t *s) {
    uint32_t at = *s->deadline;
    *s->client = 0; s->tick(at); s->serve(at); *s->client = 1;
    *s->deadline = at;                // so nothing is behind or ahead when the film ends
    uint64_t place = 0;               // where the queue was read to. Set back to 0, the queue gives its first message again
    for (;;) {
        dm_sysmsg_t g = (*(dm_sysmsg_t (**)(void *, uint64_t *))*s->con)(s->con, &place);
        if (!(uint8_t)g.ok) return;
        s->take(&g);
    }
}
