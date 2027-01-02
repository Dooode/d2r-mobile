// Second screen companion: what the row under the map shows (belt, ammunition, town portal), worked out from the items the player carries.
// Plain C without the game, so host/tests/t_companion_row.c can test it. dm_companion.c reads the items and publishes the result.
#pragma once
#include <stdint.h>
#include <string.h>

// What an item is to this row
enum { DM_ROW_OTHER, DM_ROW_WEAPON, DM_ROW_TOME, DM_ROW_SCROLL,         // WEAPON: worn and not for shooting or throwing. The next two are for Town Portal
       DM_ROW_BOW, DM_ROW_CROSSBOW, DM_ROW_QUIVER, DM_ROW_BOLTCASE,
       DM_ROW_JAVELIN, DM_ROW_KNIFE, DM_ROW_AXE, DM_ROW_THROWN };       // throwing weapons; THROWN = any other, a gas potion for example
// Which picture and name the ammunition gets. The numbers are also in CompanionRow.java
enum { DM_AMMO_NONE, DM_AMMO_ARROWS, DM_AMMO_BOLTS, DM_AMMO_JAVELINS, DM_AMMO_KNIVES, DM_AMMO_AXES, DM_AMMO_THROWN };
enum { DM_IN_BAG, DM_IN_BELT, DM_WORN, DM_ELSEWHERE };                  // the bag is the backpack: the stash and the cube don't count

typedef struct {
    uint32_t code;       // the game's item code, 4 letters, first one in the low byte
    uint8_t what, where;
    uint8_t loc;         // worn: 4 and 5 = the hands of the weapon set in use, 11 and 12 = those of the other set
    int cell;            // belt: row * 4 + column, row 0 is the one that is drunk
    int n;               // how many are in it (tome, quiver, throwing weapon)
} dm_row_item;

typedef struct {
    uint32_t belt[4];    // code of the potion in front of each column, 0 = nothing there
    int belt_n[4];       // how many are in the column
    int ammo, ammo_n;    // DM_AMMO_*, number left
    int tome, portals;   // 1 = has a tome; charges and single scrolls together
    int life, mana;      // the column to point at because life or mana is low: 1 to 4, 0 = none
    int dead, level, exp;   // exp: the way to the next level in thousandths
} dm_row;

typedef struct {
    dm_row shown;
    int lost;            // readings in a row without a ranged weapon
    int unarmed;         // weapon sets without any weapon when a ranged weapon was last seen
} dm_row_memory;

static inline int dm_row_thrown(int what) { return what >= DM_ROW_JAVELIN ? DM_AMMO_JAVELINS + what - DM_ROW_JAVELIN : DM_AMMO_NONE; }

// Ammunition of the set in use (hand = 4) or the other one (hand = 11)
static inline int dm_row_hands(const dm_row_item *it, int count, int hand, int *n) {
    int kind = DM_AMMO_NONE, left = 0;
    for (int i = 0; i < count; i++) {
        if (it[i].where != DM_WORN || (it[i].loc != hand && it[i].loc != hand + 1)) continue;
        const int w = it[i].what, t = dm_row_thrown(w);
        if (w == DM_ROW_BOW || w == DM_ROW_CROSSBOW) kind = w == DM_ROW_BOW ? DM_AMMO_ARROWS : DM_AMMO_BOLTS;
        else if (t && kind == DM_AMMO_NONE) { kind = t; left = it[i].n; }
        else if (t && it[i].n < left) { kind = t; left = it[i].n; }   // one in each hand: they take turns, so the smaller number is the one that runs out
    }
    if (kind == DM_AMMO_ARROWS || kind == DM_AMMO_BOLTS)   // the game takes the next quiver from the bag by itself, so all of them count
        for (int i = 0; i < count; i++)
            if (it[i].what == (kind == DM_AMMO_ARROWS ? DM_ROW_QUIVER : DM_ROW_BOLTCASE) && (it[i].where == DM_WORN || it[i].where == DM_IN_BAG)) left += it[i].n;
    *n = left; return kind;
}

static inline int dm_row_unarmed(const dm_row_item *it, int count) {   // how many of the two sets hold no weapon: 0, 1 or 2
    int armed = 0;
    for (int i = 0; i < count; i++) {
        const int w = it[i].what;
        if (it[i].where == DM_WORN && (w == DM_ROW_WEAPON || w == DM_ROW_BOW || w == DM_ROW_CROSSBOW || dm_row_thrown(w))) armed |= it[i].loc == 4 || it[i].loc == 5 ? 1 : it[i].loc == 11 || it[i].loc == 12 ? 2 : 0;
    }
    return 2 - (armed & 1) - (armed >> 1);
}

static inline dm_row dm_row_read(const dm_row_item *it, int count) {
    dm_row r; memset(&r, 0, sizeof r);
    int front[4] = { 99, 99, 99, 99 };
    for (int i = 0; i < count; i++) {
        if (it[i].where == DM_IN_BELT && it[i].cell >= 0 && it[i].cell < 16) {
            const int c = it[i].cell & 3; r.belt_n[c]++;
            if (it[i].cell < front[c]) { front[c] = it[i].cell; r.belt[c] = it[i].code; }
        }
        // The same places as dm_bag_scroll_use (dm_actions.c), which does the using: tomes in the bag, scrolls in the bag or the belt
        if (it[i].what == DM_ROW_TOME && it[i].where == DM_IN_BAG) { r.tome = 1; r.portals += it[i].n; }
        if (it[i].what == DM_ROW_SCROLL && (it[i].where == DM_IN_BAG || it[i].where == DM_IN_BELT)) r.portals++;
    }
    r.ammo = dm_row_hands(it, count, 4, &r.ammo_n);
    if (r.ammo == DM_AMMO_NONE) r.ammo = dm_row_hands(it, count, 11, &r.ammo_n);
    return r;
}

// Low life or mana: which column helps. It is only a hint, the player drinks. It comes below one share and goes above a higher one, or it would flicker
// while life is around it. Only what is in front of a column counts. Life: a healing potion, or a rejuvenation potion if there is none
enum { DM_LIFE_LOW = 35, DM_LIFE_FINE = 45, DM_MANA_LOW = 20, DM_MANA_FINE = 30 };   // percent
static inline int dm_row_potion(const dm_row *r, char a, char b) {
    for (int i = 0; i < 4; i++) if ((r->belt[i] & 0xffff) == ((uint32_t)a | (uint32_t)b << 8)) return i + 1;
    return 0;
}
static inline int dm_row_low(int now, int most, int low, int fine, int was) { return most > 0 && now > 0 && (int64_t)now * 100 < (int64_t)most * (was ? fine : low); }
typedef struct { int valid, dead, hp, hp_max, mp, mp_max, level, exp; } dm_row_body;   // of the character, from dm_hud.h
static inline void dm_row_add_body(dm_row *r, const dm_row_body *b, int *life_low, int *mana_low) {
    const int there = b->valid && !b->dead;
    *life_low = there && dm_row_low(b->hp, b->hp_max, DM_LIFE_LOW, DM_LIFE_FINE, *life_low);
    *mana_low = there && dm_row_low(b->mp > 0 ? b->mp : 1, b->mp_max, DM_MANA_LOW, DM_MANA_FINE, *mana_low);   // no mana at all is low too
    r->life = *life_low ? dm_row_potion(r, 'h', 'p') : 0; if (*life_low && !r->life) r->life = dm_row_potion(r, 'r', 'v');
    r->mana = *mana_low ? dm_row_potion(r, 'm', 'p') : 0;
    r->dead = b->valid && b->dead; r->level = b->valid ? b->level : 0; r->exp = b->valid ? b->exp : 0;
}

// Without a ranged weapon the row has another layout, with every potion in another place. So it must not change for a moment: the player could be about
// to touch one. Twenty readings (two seconds) without a ranged weapon have to come in a row. And when the last throwing weapon is thrown, the game leaves
// the hand empty: the slot stays, with a 0, until the character holds another weapon there.
enum { DM_ROW_LOST = 20 };
static inline void dm_row_step(dm_row_memory *m, const dm_row_item *it, int count) {
    dm_row r = dm_row_read(it, count); const dm_row *old = &m->shown; const int unarmed = dm_row_unarmed(it, count);
    if (r.ammo != DM_AMMO_NONE) { m->lost = 0; m->unarmed = unarmed; }
    else if (old->ammo >= DM_AMMO_JAVELINS && old->ammo_n <= 1 && unarmed > m->unarmed) { r.ammo = old->ammo; r.ammo_n = 0; m->lost = 0; }
    else if (old->ammo != DM_AMMO_NONE && ++m->lost < DM_ROW_LOST) { r.ammo = old->ammo; r.ammo_n = old->ammo_n; }
    else m->lost = 0;
    m->shown = r;
}
