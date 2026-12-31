#pragma once
#include <string.h>
// When the game has its first real picture for the player. After the start it draws black with a small logo in a corner for several seconds, while its main
// menu loads; the menu then stands in the next picture after these messages (seen on a Mac and in the logs of an AYN Thor, 2026-12-31, with and without a
// save). Used by the loading screen of the Android app. Test: host/tests/t_front.c
static inline int dm_front_message(const char *cat, const char *act, const char *arg) {
    static const char *const before[] = { "TooltipsPanel", "MainMenuPanel", "MainMenuLoadingPanel", "MainMenuLinks" };   // opened while it is still black
    if (!cat || !act || !arg || strcmp(cat, "PanelManager")) return 0;
    if (!strcmp(act, "ClosePanel") || !strcmp(act, "UnloadPanel")) return !strcmp(arg, "MainMenuLoadingPanel");
    if (strcmp(act, "OpenPanel") && strcmp(act, "OpenExclusivePanel")) return 0;
    for (unsigned i = 0; i < sizeof before / sizeof *before; i++) if (!strcmp(arg, before[i])) return 0;
    return 1;   // the menu's buttons, or anything else that wants an answer from the player
}
enum { DM_FRONT_NOTHING, DM_FRONT_BLACK, DM_FRONT_SHOWN };   // no picture yet, the black ones, the menu
int dm_front(void);   // diag.c
