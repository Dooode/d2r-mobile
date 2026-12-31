// A save asked for while a film holds the game (dm_film_save.h, diag.c film_tick). A small server, connection and client with the game's rules stand in for the game.
// Each of these left the save unwritten or broken on the Retroid Pocket Duo: only the tick, no serve, and a queue read from the start for every message.
#include "dm_film_save.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

static int fails;
#define CHECK(c, ...) do { if (!(c)) { fails++; printf("  FAIL "); printf(__VA_ARGS__); printf("\n"); } } while (0)

static uint32_t deadline; static uint8_t client;
static int want, made, ticks, game_reads, taken, wrong_side, writes; static char got[64];
static uint8_t part[3][8] = { "\xb3" "Dia", "\xb3" "blo", "\xb3" " II" };
static struct { uint8_t *b; int n; } queue[8]; static int len;

static int tick(uint32_t t) { wrong_side += client != 0; if (deadline > t) return 0; ticks++; deadline += 40; if (want) { want = 0; made = 1; } return 1; }
static void serve(uint32_t t) { (void)t; wrong_side += client != 0; if (made) { made = 0; for (int i = 0; i < 3; i++) { queue[len].b = part[i]; queue[len++].n = 4; } } }
// the message after `place`, and the one at `place` is done with; at 0 the first one again
static dm_sysmsg_t next_sys(void *con, uint64_t *place) {
    (void)con; if (*place) { memmove(queue, queue + 1, sizeof queue - sizeof *queue); len--; }
    if (!len) { *place = 0; return (dm_sysmsg_t){ 0, 0, 0xabcd00 }; }   // only the low byte counts
    *place = 1; return (dm_sysmsg_t){ queue[0].b, queue[0].b + queue[0].n, 0xabcd01 };
}
static dm_sysmsg_t next_game(void *con, uint64_t *place) { (void)con; (void)place; game_reads++; return (dm_sysmsg_t){ 0, 0, 0 }; }
static void take(dm_sysmsg_t *g) {
    wrong_side += client != 1; if (++taken > 20) { printf("  FAIL the same message again and again\n"); exit(1); }
    strncat(got, (char *)g->from + 1, (size_t)(g->to - g->from) - 1); if (taken == 3) writes++;
}

int main(void) {
    void *methods[] = { (void *)next_sys, (void *)next_game }; struct { void **vt; } con = { methods };
    dm_film_step_t s = { &deadline, &client, tick, serve, (void **)&con, take };
    deadline = 4400; client = 1;
    dm_film_step(&s); CHECK(ticks == 1 && !taken, "a step without a request: %d ticks, %d messages", ticks, taken);
    want = 1; dm_film_step(&s);
    CHECK(!strcmp(got, "Diablo II"), "the save came as \"%s\"", got);
    CHECK(writes == 1 && len == 0, "written %d times, %d messages left", writes, len);
    for (int i = 0; i < 50; i++) dm_film_step(&s);
    CHECK(ticks == 52 && taken == 3, "later steps: %d ticks, %d messages", ticks, taken);
    CHECK(deadline == 4400, "the deadline moved to %u", deadline);
    CHECK(!wrong_side && client == 1, "server and client code mixed up %d times", wrong_side);
    CHECK(!game_reads, "game messages were read %d times", game_reads);
    if (fails) return 1;
    printf("t_film_save OK\n"); return 0;
}
