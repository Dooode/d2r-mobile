package com.xiaoboluo.d2r;

// The numbers of the loading screen: how far its gate is open, how long copying still takes, which tip. No Android class in here. Test: LoadRulesTest.java
final class LoadRules {
    static final long USUAL_MS = 8000, TIP_MS = 8000;   // USUAL_MS: until this device has a start to go by
    private static final long LONG_MS = 20000, KNOWN_MS = 3000;

    private LoadRules() {}

    // How long the game takes to start is not known, only how long it took last time. The gate opens ever slower and never quite: the rest belongs to the
    // moment when the game is there
    static double gate(long ms, long usual) { return .86 * (1 - Math.exp(-2.4 * Math.max(0, ms) / Math.max(2000, usual))); }
    static boolean slow(long ms, long usual) { return ms > Math.max(LONG_MS, 2 * usual); }
    // What to remember of this start. One that took very long was something else, a new version for example
    static long usual(long before, long ms) { return ms < 1000 || ms > 120000 ? before : before <= 0 ? ms : (before + 2 * ms) / 3; }

    // Seconds until everything is copied, from the speed so far. -1 = too early to say
    static int left(long done, long total, long ms) {
        if (ms < KNOWN_MS || done <= 0 || done * 50 < total) return -1;
        return (int) Math.ceil(ms / 1000.0 * Math.max(0, total - done) / done);
    }
    // In steps of ten seconds, so that the number doesn't jump up and down. 0 = nearly done
    static int tens(int seconds) { return seconds <= 10 ? 0 : (seconds + 9) / 10 * 10; }
    static int minutes(int seconds) { return Math.max(1, Math.round(seconds / 60f)); }

    static int tip(long ms, int count) { return (int) (Math.max(0, ms) / TIP_MS % count); }
    static int percent(long done, long total) { return total <= 0 ? 0 : (int) Math.max(0, Math.min(100, done * 100 / total)); }
}
