// libdm_driverload.so: opens a Vulkan loader of its own that uses the driver in `driver_dir` (which ends with '/') instead of the
// device's. A library by itself, so that nothing of it is in the process unless a driver was chosen (vk_driver.c loads it).
// From D2R-Rakanishu 1.1.0 (N1v0k, MIT).
#include <adrenotools/driver.h>
#include <dlfcn.h>

__attribute__((visibility("default"))) void *dm_driverload_open(const char *hook_dir, const char *driver_dir, const char *library) {
    return adrenotools_open_libvulkan(RTLD_NOW, ADRENOTOOLS_DRIVER_CUSTOM, NULL, hook_dir, driver_dir, library, NULL, NULL);
}
