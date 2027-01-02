// Second screen companion, host side (dm_companion.c).
#pragma once
#include <stdint.h>
#include "dm_companion_row.h"
#ifdef __cplusplus
extern "C" {
#endif
void dm_companion_want(int on);        // any thread: the player's choice, "Second Screen" in the Custom tab
void dm_companion_screen(int there);   // any thread: the device has (1) or does not have (0) a second screen to show it on
int dm_companion_has_screen(void);
void dm_companion_enable(int on);      // any thread: the front end shows (1) or no longer shows (0) the second screen
int dm_companion_on(void);
int dm_companion_main(void);           // the player wants the map on the main screen too (map key, touch layer's map button)
void dm_companion_set_main(int on);
void dm_companion_covered(int on);     // a panel is open on the main screen, so the map leaves it for now
int dm_companion_main_now(void);       // the map is on the main screen in this frame
int dm_companion_row(dm_row *out, int *free_tp);   // any thread: belt, ammunition, portal; 0 = not in a game. *free_tp: "Free Town Portal" is on
void dm_companion_step(uint8_t *b);    // game main thread, every frame
#ifdef __cplusplus
}
#endif
