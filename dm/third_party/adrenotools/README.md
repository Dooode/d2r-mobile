# libadrenotools (subset)

Source: https://github.com/bylaws/libadrenotools, commit `8fae8ce254dfc1344527e05301e43f37dea2df80`, with its submodule
linkernsbypass at commit `aa3975893d83ef1bc84c321ec60c65fbf1287887`. License: BSD 2-Clause (`LICENSE`, `lib/linkernsbypass/LICENSE`).

Taken from D2R-Rakanishu 1.1.0 (N1v0k, MIT), which cut it down. Only the files of the custom driver path are kept: `include/adrenotools/{driver,priv}.h`, `src/driver.cpp`,
`src/hook/{hook_impl.cpp,hook_impl.h,hook_impl_params.h,main_hook.c,kgsl.h}` and `lib/linkernsbypass/`. Left out: the BC enabler,
the file redirect and GSL allocation hooks, the tools and the upstream build files. `CMakeLists.txt` is Rakanishu's, and comments were removed there.

Used by the Android build only (`dm/android/CMakeLists.txt`): the static library goes into `libdm_driverload.so`, which `libdm.so` loads
only when the player has chosen a graphics driver. Without one, none of this code is loaded. The two hook libraries
`libhook_impl.so` and `libmain_hook.so` are packaged next to it.

Changes against the original, all in `lib/linkernsbypass/android_linker_ns.cpp`, constructor `resolve_linker_symbols`:

- The search for the `bl` instruction in `dlopen` stops at the end of the page. Without one, the library reports "not loaded" and
  `adrenotools_open_libvulkan` returns `nullptr`, which the caller treats as a clean failure. From Rakanishu, which stops after 64 instructions.
- The page of `dlopen` is made readable without making it writable, and the result is checked. The same for the page that the `bl` goes to.
  **Rakanishu changes the page only when it isn't readable, and that crashes on the AYN Thor:** the original's `mprotect` also took the branch
  protection (BTI) off that page, and without that the call to the PLT entry ends in SIGILL.
- The `mprotect` on the address of a local variable (a stack page, not the linker function it was meant for) is removed. From Rakanishu.
