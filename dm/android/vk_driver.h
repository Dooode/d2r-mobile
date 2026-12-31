// A graphics driver that the player chose instead of the device's own. Without one, all of this does nothing.
// Drivers.java keeps the drivers and decides at each start whether the chosen one may be loaded; this part loads it.
// From an idea and code of D2R-Rakanishu 1.1.0 (N1v0k, MIT).
#pragma once
#include <stdint.h>
#ifdef __cplusplus
extern "C" {
#endif
// So many presented frames of the game's 3D scene, and the driver counts as working. Such a frame has at least that many draws: the logo while
// the game loads has about 107, and it alone shows more than 300 frames; the main menu has over 900 (AYN Thor)
#define DM_VK_DRIVER_FRAMES 300
#define DM_VK_DRIVER_DRAWS 300
// Before the graphics start: the driver's folder and library, the folder with the loader's hook libraries, and the folder for the notes
// `trying` (this start has touched the driver; holds the process id) and `failed` (why the driver is not used any more). `failed` = that
// reason from an earlier start: then the driver is only named in the log. NULL = none
void dm_vk_driver_choose(const char *dir, const char *library, const char *hooks, const char *notes, const char *failed);
// Points the Vulkan calls at the chosen driver, before vkCreateInstance. 1 = done, 0 = they go to the system's
int dm_vk_driver_open(void);
// After vkCreateInstance: why the driver can't be used, or NULL. The loader falls back to the device's driver without a word
const char *dm_vk_driver_problem(void);
// Points the Vulkan calls back at the system's, after vkDestroyInstance, and notes the driver as failed
void dm_vk_driver_give_up(const char *reason);
// After each presented frame. `draws` = all draws since the start
void dm_vk_driver_frame(uint64_t draws);
#ifdef __cplusplus
}
#endif
