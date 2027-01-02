// The message that says the game's main menu is there (dm_front.h), in the order a start really sends them
#include "../dm_front.h"
#include <assert.h>
#include <stdio.h>
int main(void) {
    static const char *const start[][3] = { { "FrontEndNavigation", "ToFrontEnd", "" }, { "PanelManager", "OpenPanel", "TooltipsPanel" }, { "PanelManager", "OpenExclusivePanel", "MainMenuPanel" },
        { "PanelManager", "OpenPanel", "MainMenuLoadingPanel" }, { "PanelManager", "OpenPanel", "MainMenuLinks" }, { "MainMenuHD", "CheckUpdateLinks", "" }, { "PanelManager", "ClosePanel", "CharacterSelectPanel" },
        { "CharacterSelect", "SelectAct", "Act1" } };
    for (unsigned i = 0; i < sizeof start / sizeof *start; i++) assert(!dm_front_message(start[i][0], start[i][1], start[i][2]));
    assert(dm_front_message("PanelManager", "ClosePanel", "MainMenuLoadingPanel"));
    assert(dm_front_message("PanelManager", "OpenPanel", "MainMenuButtonRibbon"));
    assert(dm_front_message("PanelManager", "OpenExclusivePanel", "SomeQuestion"));   // a window that waits for an answer must not stay covered
    assert(!dm_front_message(NULL, NULL, NULL));
    puts("front: ok"); return 0;
}
