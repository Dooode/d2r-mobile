// The row under the second screen's map: belt, ammunition, town portal (dm_companion_row.h).
#include <stdio.h>
#include "../dm_companion_row.h"

static int bad;
#define CHECK(x) do { if (!(x)) { printf("line %d: %s\n", __LINE__, #x); bad++; } } while (0)
#define CODE(a, b, c) ((uint32_t)(a) | (uint32_t)(b) << 8 | (uint32_t)(c) << 16 | (uint32_t)' ' << 24)
#define N(a) (int)(sizeof(a) / sizeof *(a))
static dm_row_item belt(uint32_t code, int cell) { return (dm_row_item){ code, code == CODE('t','s','c') ? DM_ROW_SCROLL : DM_ROW_OTHER, DM_IN_BELT, 0, cell, 0 }; }
static dm_row_item worn(int what, int loc, int n) { return (dm_row_item){ 1, (uint8_t)what, DM_WORN, (uint8_t)loc, 0, n }; }
static dm_row_item at(int what, int where, int n) { return (dm_row_item){ 1, (uint8_t)what, (uint8_t)where, 0, 0, n }; }
enum { HP5 = CODE('h','p','5'), HP4 = CODE('h','p','4'), MP5 = CODE('m','p','5'), RVL = CODE('r','v','l'), TSC = CODE('t','s','c') };

int main(void) {
    dm_row r = dm_row_read(NULL, 0);
    CHECK(!r.belt[0] && !r.belt_n[3] && r.ammo == DM_AMMO_NONE && !r.portals && !r.tome);
    {   // four rows, items in any order; a mixed column shows the front one; an empty column stays empty
        const dm_row_item i[] = { belt(HP4, 12), belt(HP5, 0), belt(HP5, 8), belt(HP5, 4), belt(MP5, 1), belt(RVL, 7), belt(HP4, 3) };
        r = dm_row_read(i, N(i));
        CHECK(r.belt[0] == HP5 && r.belt_n[0] == 4); CHECK(r.belt[1] == MP5 && r.belt_n[1] == 1);
        CHECK(!r.belt[2] && !r.belt_n[2]); CHECK(r.belt[3] == HP4 && r.belt_n[3] == 2);
    }
    for (int rows = 1; rows <= 4; rows++) {
        dm_row_item i[16]; for (int c = 0; c < rows * 4; c++) i[c] = belt(HP5, c);
        r = dm_row_read(i, rows * 4); for (int c = 0; c < 4; c++) CHECK(r.belt_n[c] == rows && r.belt[c] == HP5);
    }
    {   // the front potion is gone and the next has not moved up yet
        const dm_row_item i[] = { belt(MP5, 6), belt(HP5, 10) }; r = dm_row_read(i, N(i)); CHECK(r.belt[2] == MP5 && r.belt_n[2] == 2); }
    {   // portal: tome, scrolls in the bag and the belt, not those in the stash
        const dm_row_item i[] = { at(DM_ROW_TOME, DM_IN_BAG, 14), at(DM_ROW_SCROLL, DM_IN_BAG, 0), belt(TSC, 2), at(DM_ROW_SCROLL, DM_ELSEWHERE, 0), at(DM_ROW_TOME, DM_ELSEWHERE, 20) };
        r = dm_row_read(i, N(i)); CHECK(r.tome && r.portals == 16); CHECK(r.belt[2] == TSC);
        r = dm_row_read(i + 1, 1); CHECK(!r.tome && r.portals == 1);
        const dm_row_item empty = at(DM_ROW_TOME, DM_IN_BAG, 0); r = dm_row_read(&empty, 1); CHECK(r.tome && !r.portals); }
    {   // bow: the quiver worn and those in the bag, not the bolts and not the stash
        const dm_row_item i[] = { worn(DM_ROW_BOW, 4, 0), worn(DM_ROW_QUIVER, 5, 120), at(DM_ROW_QUIVER, DM_IN_BAG, 200), at(DM_ROW_BOLTCASE, DM_IN_BAG, 99), at(DM_ROW_QUIVER, DM_ELSEWHERE, 500) };
        r = dm_row_read(i, N(i)); CHECK(r.ammo == DM_AMMO_ARROWS && r.ammo_n == 320);
        r = dm_row_read(i, 1); CHECK(r.ammo == DM_AMMO_ARROWS && r.ammo_n == 0); }
    {   const dm_row_item i[] = { worn(DM_ROW_BOLTCASE, 4, 18), worn(DM_ROW_CROSSBOW, 5, 0) }; r = dm_row_read(i, N(i)); CHECK(r.ammo == DM_AMMO_BOLTS && r.ammo_n == 18); }
    {   // a bow only on the other weapon set; the set in use wins when both have something
        dm_row_item i[] = { worn(DM_ROW_OTHER, 4, 0), worn(DM_ROW_OTHER, 5, 0), worn(DM_ROW_BOW, 11, 0), worn(DM_ROW_QUIVER, 12, 33) };
        r = dm_row_read(i, N(i)); CHECK(r.ammo == DM_AMMO_ARROWS && r.ammo_n == 33);
        i[0] = worn(DM_ROW_JAVELIN, 4, 60); r = dm_row_read(i, N(i)); CHECK(r.ammo == DM_AMMO_JAVELINS && r.ammo_n == 60); }
    {   const dm_row_item i[] = { worn(DM_ROW_AXE, 4, 90), worn(DM_ROW_KNIFE, 5, 70) }; r = dm_row_read(i, N(i)); CHECK(r.ammo == DM_AMMO_KNIVES && r.ammo_n == 70); }
    {   const dm_row_item i[] = { worn(DM_ROW_THROWN, 4, 5), at(DM_ROW_JAVELIN, DM_IN_BAG, 80) }; r = dm_row_read(i, N(i)); CHECK(r.ammo == DM_AMMO_THROWN && r.ammo_n == 5);
        r = dm_row_read(i + 1, 1); CHECK(r.ammo == DM_AMMO_NONE); }

    // Over time
    dm_row_memory m = { 0 }; const dm_row_item sword = worn(DM_ROW_WEAPON, 4, 0), potion = belt(HP5, 0);
    dm_row_item bow[] = { worn(DM_ROW_BOW, 4, 0), worn(DM_ROW_QUIVER, 5, 40), belt(HP5, 0) };
    dm_row_step(&m, bow, 3); CHECK(m.shown.ammo == DM_AMMO_ARROWS && m.shown.ammo_n == 40);
    { const dm_row_item i[] = { sword, potion, belt(HP5, 4) };
      for (int k = 1; k < DM_ROW_LOST; k++) { dm_row_step(&m, i, 3); CHECK(m.shown.ammo == DM_AMMO_ARROWS && m.shown.ammo_n == 40 && m.shown.belt_n[0] == 2); }   // the rest of the row goes on
      dm_row_step(&m, i, 3); CHECK(m.shown.ammo == DM_AMMO_NONE);
      dm_row_step(&m, i, 3); CHECK(m.shown.ammo == DM_AMMO_NONE); }
    dm_row_step(&m, bow, 3); CHECK(m.shown.ammo == DM_AMMO_ARROWS);   // and it comes back at once
    for (int k = 1; k < DM_ROW_LOST; k++) dm_row_step(&m, &sword, 1);
    dm_row_step(&m, bow, 3); for (int k = 1; k < DM_ROW_LOST; k++) dm_row_step(&m, &sword, 1);
    CHECK(m.shown.ammo == DM_AMMO_ARROWS);                            // the count starts again after each sight of the bow
    bow[1].n = 0; dm_row_step(&m, bow, 1); CHECK(m.shown.ammo == DM_AMMO_ARROWS && m.shown.ammo_n == 0);   // the last arrow is gone, the bow is there

    memset(&m, 0, sizeof m); dm_row_item jav = worn(DM_ROW_JAVELIN, 4, 1);
    dm_row_step(&m, &jav, 1); for (int k = 0; k < 100; k++) dm_row_step(&m, &potion, 1);
    CHECK(m.shown.ammo == DM_AMMO_JAVELINS && m.shown.ammo_n == 0);   // the last one was thrown and the hand is empty: the slot stays
    jav.n = 60; dm_row_step(&m, &jav, 1); CHECK(m.shown.ammo_n == 60);
    for (int k = 0; k < DM_ROW_LOST; k++) dm_row_step(&m, &potion, 1);
    CHECK(m.shown.ammo == DM_AMMO_NONE);                              // taken off with 60 left: the slot goes
    {   // the same with a shield, which stays in the other hand; a sword ends it
        dm_row_item i[] = { worn(DM_ROW_JAVELIN, 4, 1), worn(DM_ROW_OTHER, 5, 0) };
        memset(&m, 0, sizeof m); dm_row_step(&m, i, 2); for (int k = 0; k < 100; k++) dm_row_step(&m, i + 1, 1);
        CHECK(m.shown.ammo == DM_AMMO_JAVELINS && m.shown.ammo_n == 0);
        i[0] = sword; for (int k = 0; k < DM_ROW_LOST; k++) dm_row_step(&m, i, 2);
        CHECK(m.shown.ammo == DM_AMMO_NONE); }
    {   // one javelin left and exchanged for a sword, nothing on the other set: that is not the last throw
        jav.n = 1; memset(&m, 0, sizeof m); dm_row_step(&m, &jav, 1); for (int k = 0; k < DM_ROW_LOST; k++) dm_row_step(&m, &sword, 1);
        CHECK(m.shown.ammo == DM_AMMO_NONE); }
    {   // the last one is thrown, then the player switches to the sword on the other set and back
        const dm_row_item a[] = { jav, worn(DM_ROW_WEAPON, 11, 0) };
        memset(&m, 0, sizeof m); dm_row_step(&m, a, 2); dm_row_step(&m, a + 1, 1); CHECK(m.shown.ammo_n == 0);
        for (int k = 0; k < 100; k++) dm_row_step(&m, &sword, 1);
        CHECK(m.shown.ammo == DM_AMMO_JAVELINS && m.shown.ammo_n == 0); }

    // Low life and mana: the column that helps
    {   const dm_row_item i[] = { belt(MP5, 0), belt(RVL, 1), belt(HP5, 2), belt(HP4, 3) }; int life = 0, mana = 0;
        dm_row_body b = { 1, 0, 100, 100, 50, 50, 42, 630 };
#define BODY(h, m) (b.hp = (h), b.mp = (m), r = dm_row_read(i, 4), dm_row_add_body(&r, &b, &life, &mana))
        BODY(100, 50); CHECK(!r.life && !r.mana && !r.dead && r.level == 42 && r.exp == 630);
        BODY(35, 10); CHECK(!r.life && !r.mana);                    // exactly at the limit: not yet
        BODY(34, 9); CHECK(r.life == 3 && r.mana == 1);             // the first healing potion, not the rejuvenation potion before it
        BODY(44, 14); CHECK(r.life == 3 && r.mana == 1);            // a little better: stays, so that it doesn't flicker
        BODY(45, 15); CHECK(!r.life && !r.mana); BODY(40, 12); CHECK(!r.life && !r.mana);
        BODY(20, 0); CHECK(r.life == 3 && r.mana == 1);             // no mana at all
        r = dm_row_read(i, 2); dm_row_add_body(&r, &b, &life, &mana); CHECK(r.life == 2);   // only a rejuvenation potion left
        r = dm_row_read(i, 1); dm_row_add_body(&r, &b, &life, &mana); CHECK(!r.life && r.mana == 1);   // nothing that heals
        b.dead = 1; BODY(0, 0); CHECK(!r.life && !r.mana && r.dead);
        b.dead = 0; BODY(40, 12); CHECK(!r.life && !r.mana);        // alive again, and not low by the first limit
        b.valid = 0; BODY(1, 1); CHECK(!r.life && !r.mana && !r.dead && !r.level); }
    printf(bad ? "companion row: %d failed\n" : "companion row: ok\n", bad);
    return bad != 0;
}
