package com.xiaoboluo.d2r;

public class MapMotionTest {
    private static int bad;
    private static void ok(boolean good, String what) { if (!good) { bad++; System.out.println("FAIL " + what); } }

    // Milliseconds until 98% of the way, with a picture every ms; also checks that it ends, and never goes past the end
    private static int time(boolean open, int every) {
        MapMotion m = new MapMotion(); m.jump(!open); m.go(open, 1000); int at = -1;
        for (int t = every; t <= 1500; t += every) {
            boolean more = m.step(1000 + t); double way = open ? m.t() : 1 - m.t(); ok(way >= 0 && way <= 1, "stays between 0 and 1");
            if (at < 0 && way >= .98) at = t;
            if (!more) { ok(m.t() == (open ? 1 : 0), "ends exactly"); ok(t < 800, "ends soon, not after " + t); return at; }
        }
        ok(false, "ends at all"); return at;
    }

    public static void main(String[] a) {
        for (int every : new int[] { 8, 16, 33, 100 }) {
            int open = time(true, every), close = time(false, every);
            ok(open > 250 && open <= 400 + (every > 33 ? every : 0), "opens in " + open + " ms with a picture every " + every); ok(close > 200 && close < open + every && close <= 350 + (every > 33 ? every : 0), "closes in " + close + " ms with a picture every " + every);
        }
        // Turned round in the middle: goes on from there, and slows down first
        MapMotion m = new MapMotion(); m.go(true, 0); long now = 0; for (int i = 0; i < 8; i++) m.step(now += 16);
        double was = m.t(); ok(was > .2 && was < .9, "in the middle at " + was); m.go(false, now); double most = 0;
        while (m.step(now += 16)) { most = Math.max(most, Math.abs(m.t() - was)); was = m.t(); }
        ok(most < .13, "no jump when turned round: " + most); ok(m.t() == 0 && !m.open(), "closed again");
        // A finger: the edge stays under it, whatever the start
        m.jump(false); m.hold(500, 0); m.drag(600, 400, 50); ok(Math.abs(m.t() - .25) < 1e-9, "a quarter of the way"); m.drag(2000, 400, 100); ok(m.t() == 1, "not past the end");
        // Let go: the nearer end, or where a quick finger was going
        m.jump(false); m.hold(0, 0); for (int i = 1; i <= 20; i++) m.drag(i * 8, 400, i * 50); m.release(1200); ok(!m.open(), "40% and at rest: back");
        m.jump(false); m.hold(0, 0); for (int i = 1; i <= 4; i++) m.drag(i * 30, 400, i * 16); m.release(66); ok(m.open(), "30% and quick: goes on");
        m.jump(true); m.hold(1000, 0); for (int i = 1; i <= 4; i++) m.drag(1000 - i * 30, 400, i * 16); m.release(66); ok(!m.open(), "and back up");
        double before = m.t(); m.step(66 + 16); ok(m.t() < before && before - m.t() < .2, "takes over the finger's speed");
        m.jump(true); m.release(0); ok(m.open() && !m.moving(), "a release without a finger does nothing");

        // The picture: AYN Thor. With the row it is just the window, as before
        MapMotion.Picture p = MapMotion.picture(1196, 770, 1240, 1080);
        ok(p.width == 1196 && p.height == 770, "Thor, with the row: " + p.width + "x" + p.height); ok(p.fullHeight == 1080 && p.fullWidth >= 1676 && p.fullWidth <= 1680, "Thor, whole screen: " + p.fullWidth + "x" + p.fullHeight);
        for (int[] s : new int[][] { { 1196, 770, 1240, 1080 }, { 1876, 770, 1920, 1080 }, { 1196, 746, 1240, 1080 }, { 598, 385, 620, 540 }, { 1050, 1300, 1080, 1920 }, { 1255, 811, 1280, 1111 } }) {
            p = MapMotion.picture(s[0], s[1], s[2], s[3]); String n = s[2] + "x" + s[3];
            ok(p.width >= s[0] && p.height >= s[1] && p.fullWidth >= s[2] && p.fullHeight >= s[3], n + ": covers both");
            ok((p.width - s[0]) % 2 == 0 && (p.height - s[1]) % 2 == 0 && (p.fullWidth - s[2]) % 2 == 0 && (p.fullHeight - s[3]) % 2 == 0, n + ": the middle is a whole pixel");
            ok(Math.abs(p.width / (double) p.height / (p.fullWidth / (double) p.fullHeight) - 1) < .005, n + ": the same shape");
        }
        System.out.println(bad == 0 ? "map motion: ok" : bad + " failed"); System.exit(bad == 0 ? 0 : 1);
    }
}
