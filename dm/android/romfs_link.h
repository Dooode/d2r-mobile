// The game reads its archives through links in files/romfs/data that point to the player's folder. Made again at every start (jni_android.c).
// Links of an earlier start go first: after the player changes the folder, archives only the old one has would stay and mix two game versions.
// Files whose names start with "._" are skipped: a Mac puts one beside every file on an SD card. Test: tests/test_romfs_link.c
#pragma once
#include <dirent.h>
#include <stdio.h>
#include <string.h>
#include <sys/stat.h>
#include <unistd.h>

static int romfs_link_ends(const char *s, const char *end) { size_t l = strlen(s), n = strlen(end); return l > n && !strcmp(s + l - n, end); }

// src = the folder with the archives, dst = files/romfs/data (exists). Returns the number of links, -1 when src can't be read (errno is set)
static int romfs_link(const char *src, const char *dst) {
    DIR *d = opendir(src); if (!d) return -1;
    char from[1200], to[1200]; struct dirent *e; struct stat st; int n = 0;
    DIR *old = opendir(dst);
    if (old) {
        while ((e = readdir(old))) { snprintf(to, sizeof to, "%s/%s", dst, e->d_name); if (!lstat(to, &st) && S_ISLNK(st.st_mode)) unlink(to); }
        closedir(old);
    }
    while ((e = readdir(d))) {
        const char *nm = e->d_name;
        if (!strncmp(nm, "._", 2) || !(romfs_link_ends(nm, ".data") || romfs_link_ends(nm, ".data.holes") || !strcmp(nm, ".build.config") || !strcmp(nm, "build.config"))) continue;
        snprintf(from, sizeof from, "%s/%s", src, nm);
        snprintf(to, sizeof to, "%s/%s", dst, strcmp(nm, "build.config") ? nm : ".build.config");   // often saved without the leading dot on a computer
        unlink(to); if (!symlink(from, to)) n++;
    }
    closedir(d);
    return n;
}
