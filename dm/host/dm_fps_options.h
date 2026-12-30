// The values of the Custom page's "Framerate Cap": row index <-> frames per second. From upstream pull request 349.
#pragma once
#include <ctype.h>
#include <stdlib.h>
enum { FPS_30, FPS_40, FPS_60, FPS_120, FPS_N };
static inline int dm_fps_from_index(int i) { return i == FPS_30 ? 30 : i == FPS_40 ? 40 : i == FPS_120 ? 120 : 60; }
static inline int dm_fps_index_parse(const char *s) {   // -1 = not one of the values
    char *e; long fps = strtol(s, &e, 10); if (e == s) return -1;
    while (isspace((unsigned char)*e)) e++;
    return *e ? -1 : fps == 30 ? FPS_30 : fps == 40 ? FPS_40 : fps == 60 ? FPS_60 : fps == 120 ? FPS_120 : -1; }
