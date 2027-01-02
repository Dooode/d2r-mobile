// How long the calling thread was ready to run but had no core. Linux counts it per thread; there is nothing like it on a Mac.
// A late frame has three possible reasons on the game's main thread: it computed longer, it waited for a core, or it slept until
// someone else was done. Clock and CPU time tell the first from the other two, this figure tells those apart.
#pragma once
#include <stdint.h>
#include <stdlib.h>
#ifdef __linux__
#include <fcntl.h>
#include <sys/syscall.h>
#include <unistd.h>
#endif

// The text of /proc/thread-self/schedstat: "<ns on a core> <ns waiting for one> <times put on one>". 0 = not that.
static inline int dm_sched_parse(const char *s, uint64_t *wait_ns, uint64_t *runs) {
    uint64_t v[3];
    for (int i = 0; i < 3; i++) {
        char *e; while (*s == ' ') s++;
        if (*s < '0' || *s > '9') return 0;
        v[i] = strtoull(s, &e, 10); s = e;
    }
    *wait_ns = v[1]; *runs = v[2]; return 1;
}
// Totals since the thread started; 0 where the system doesn't tell. About a microsecond: one read of a file that stays open.
static inline int dm_sched_wait(uint64_t *wait_ns, uint64_t *runs) {
#ifdef __linux__
    static __thread int fd = -2; char b[96];
    if (fd == -2) fd = open("/proc/thread-self/schedstat", O_RDONLY | O_CLOEXEC);   // stays bound to the thread that opened it
    if (fd < 0) return 0;
    ssize_t n = pread(fd, b, sizeof b - 1, 0); if (n <= 0) return 0;
    b[n] = 0; return dm_sched_parse(b, wait_ns, runs);
#else
    (void)wait_ns; (void)runs; return 0;
#endif
}
static inline int dm_sched_core(void) {
#ifdef __linux__
    unsigned c = 0; return syscall(__NR_getcpu, &c, NULL, NULL) ? -1 : (int)c;   // sched_getcpu needs _GNU_SOURCE, which hle_nvn.c does not define
#else
    return -1;
#endif
}
