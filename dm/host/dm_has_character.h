// Is there a character in a save directory? Used by dm_cursor.c (what the main menu shows) and dm_custom.c (is this a new player?)
#pragma once
#include <dirent.h>
#include <stdio.h>
#include <string.h>
#include <sys/stat.h>
static int dm_has_character(const char *dir, int depth) {   // 1 = a .d2s file somewhere below dir. Start with depth 0
    DIR *d = opendir(dir); if (!d) return 0; struct dirent *e; int found = 0;
    while (!found && (e = readdir(d))) { if (e->d_name[0] == '.') continue; char p[1024]; snprintf(p, sizeof p, "%s/%s", dir, e->d_name);
        size_t l = strlen(e->d_name); if (l > 4 && !strcmp(e->d_name + l - 4, ".d2s")) found = 1;
        else if (depth < 3) { struct stat st; if (!stat(p, &st) && S_ISDIR(st.st_mode)) found = dm_has_character(p, depth + 1); } }
    closedir(d); return found;
}
