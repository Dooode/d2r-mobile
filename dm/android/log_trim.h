// boot.log is appended to at every start and would grow forever. Trim it at a start once it is above DM_LOG_MAX: keep the last DM_LOG_KEEP bytes,
// from the beginning of a line. One file, not a rotated pair, because the shell's ShareLog looks for the previous run in the same file.
#pragma once
#include <stdio.h>
#include <string.h>
#include <sys/stat.h>
#include <unistd.h>

#ifndef DM_LOG_MAX
#define DM_LOG_MAX (24 << 20)
#define DM_LOG_KEEP (12 << 20)
#endif

// 1 = trimmed, 0 = small enough or no log, -1 = failed (the log is left as it was)
static int dm_log_trim(const char *path) {
    struct stat st; char part[1300], buf[1 << 14]; size_t n;
    if (stat(path, &st) || !S_ISREG(st.st_mode) || st.st_size <= DM_LOG_MAX) return 0;
    if (snprintf(part, sizeof part, "%s.part", path) >= (int)sizeof part) return -1;
    FILE *in = fopen(path, "rb"), *out = in ? fopen(part, "wb") : NULL;
    int ok = out && !fseeko(in, st.st_size - DM_LOG_KEEP, SEEK_SET);
    for (int c; ok && (c = fgetc(in)) != EOF && c != '\n';) {}
    while (ok && (n = fread(buf, 1, sizeof buf, in)) > 0) ok = fwrite(buf, 1, n, out) == n;
    if (in) { ok = ok && !ferror(in); fclose(in); }
    if (out) ok = !fclose(out) && ok;
    if (ok && !rename(part, path)) return 1;
    unlink(part);
    return -1;
}
