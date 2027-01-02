package com.xiaoboluo.d2r;

// How the second screen's map grows to the whole screen and back: one number t, 0 = with the row under it, 1 = the whole screen, moved by a spring. A spring
// can turn round in the middle without a jump, and takes over the speed of a finger that lets go. No Android class in here. Test: MapMotionTest.java
final class MapMotion {
    private static final double OPEN = 15, CLOSE = 18, DAMPING = .94;   // opening is settled after about 0.38 s, closing after 0.32 s
    private static final double STEP = .004, FLING = .12;               // FLING: the finger's speed counts as if the map moved on for this many seconds

    private double t, goal, speed; private long last; private boolean moving, held;
    private double heldAt, heldFrom; private long heldLast;

    double t() { return t; }
    boolean open() { return goal > .5; }
    boolean moving() { return moving; }

    void jump(boolean open) { t = goal = open ? 1 : 0; speed = 0; moving = held = false; }
    void go(boolean open, long now) { goal = open ? 1 : 0; held = false; if (!moving) { last = now; moving = true; } }

    // Real time: when a picture comes late, the next one is further on, and the map doesn't take longer. In small parts, or a spring gets too much speed
    // from a long one. True: there is more to come
    boolean step(long now) {
        if (!moving) return false;
        double dt = Math.max(0, Math.min(.25, (now - last) / 1000.0)), w = goal > t ? OPEN : CLOSE; last = now;
        int parts = (int) Math.ceil(dt / STEP);
        for (int i = 0; i < parts; i++) { double h = dt / parts; speed += (w * w * (goal - t) - 2 * w * DAMPING * speed) * h; t += speed * h; }
        t = Math.max(0, Math.min(1, t));
        if (Math.abs(goal - t) < .0015 && Math.abs(speed) < .03) jump(goal > .5);
        return moving;
    }

    // A finger on the map. way: how far the map's lower edge has to go, so that it stays under the finger
    void hold(double y, long now) { held = true; heldAt = y; heldFrom = t; heldLast = now; moving = false; speed = 0; }
    void drag(double y, double way, long now) {
        if (!held || way <= 0) return;
        double to = Math.max(0, Math.min(1, heldFrom + (y - heldAt) / way)), dt = Math.max(.004, (now - heldLast) / 1000.0);
        speed += (Math.max(-8, Math.min(8, (to - t) / dt)) - speed) * .6;   // smoothed: the last bit of a finger's way is uneven
        t = to; heldLast = now;
    }
    void release(long now) {
        if (!held) return;
        if (now - heldLast > 80) speed = 0;   // the finger rested before it left
        goal = t + speed * FLING > .5 ? 1 : 0; held = false; moving = true; last = now;
    }

    // ---- The map's picture ----
    // It always covers what both sizes show, so that nothing has to be made again on the way. width x height: its size with the row under the map, and that is
    // also how it is drawn then, one to one. fullWidth x fullHeight: the same part of the map on the whole screen
    static final class Picture { int width, height, fullWidth, fullHeight; }
    static Picture picture(int windowWidth, int windowHeight, int screenWidth, int screenHeight) {
        double small = Math.max(windowWidth / 1920.0, windowHeight / 1080.0), full = Math.max(screenWidth / 1920.0, screenHeight / 1080.0);   // the engine fills the picture with the game's 16:9 interface
        double w = Math.max(windowWidth / small, screenWidth / full), h = Math.max(windowHeight / small, screenHeight / full);
        Picture p = new Picture(); p.width = up(w * small); p.height = up(h * small); p.fullWidth = up(w * full); p.fullHeight = up(h * full);
        // Even spare pixels on both sides, so that the middle of the picture is the middle of the window to the pixel
        if ((p.width - windowWidth) % 2 != 0) p.width++; if ((p.height - windowHeight) % 2 != 0) p.height++;
        if ((p.fullWidth - screenWidth) % 2 != 0) p.fullWidth++; if ((p.fullHeight - screenHeight) % 2 != 0) p.fullHeight++;
        return p;
    }
    private static int up(double v) { return (int) Math.ceil(v - 1e-6); }
}
