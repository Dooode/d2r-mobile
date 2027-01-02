package com.xiaoboluo.d2r;

import android.animation.ValueAnimator;
import android.app.Presentation;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.hardware.display.DeviceProductInfo;
import android.hardware.display.DisplayManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.Display;
import android.view.Gravity;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import java.util.function.Consumer;

// What the second screen shows during the game: the live map with the belt, ammunition and town portal under it. Outside a game the same picture with the
// lights out: the frame and the empty slots in the dark, and the title. During a cutscene it is black. The map is drawn by the engine
// (dm/gfx/vulkan/engine/xbg_companion.h) and put into this window's surface by dm/android/companion_android.c.
// A tap on the map gives it the whole screen, without the frame, the next one brings the row back; it can also be pulled. Nothing is made again on the way: the
// surface has the size of the whole screen at all times and is only moved and scaled, and what is around the map's window is drawn over it (MapCover.java).
// The window never takes the focus. Otherwise the game would stop hearing the controller after a touch on the second screen.
final class CompanionPresentation extends Presentation implements SurfaceHolder.Callback {
    static native void nativeScreen(boolean there);   // for the Custom tab: its row is only there when the device has such a screen
    static native void nativeSurface(Object surface, int w, int h);   // w x h: size of the map's picture. Android stretches it to the surface
    static native void nativeSize(int w, int h);
    static native int nativeState();
    static native boolean nativeRow(int[] numbers);
    static native void nativeDrink(int column);
    static native void nativePortal();
    static native int nativeVibration();

    private static final int LOOK_MS = 100, STAY_MS = 3000;   // the map stays through a loading screen
    private static final float LIGHT_MS = 350, FILM_MS = 200, PRESS_MS = 220;
    private static final String AMMO = "ammunition";
    private static boolean full;                              // kept when Android makes a new window, after Home for example
    private FrameLayout root; private SurfaceView map; private CompanionRow row; private MapCover cover; private LightsOut dark; private final int[] numbers = new int[CompanionRow.NUMBERS];
    private final Resources words;   // of the activity: the context of the second display does not know the language chosen for this app in Android's settings
    private final SharedPreferences kept; private final Consumer<Integer> tick;
    private long seen; private float scale; private int before = -1;   // before: pictures up to the start of this game
    private final MapMotion motion = new MapMotion(); private MapMotion.Picture picture; private int asked;   // asked: width of the picture that was asked for last
    private boolean lit, film, waiting; private float light, black, press; private long last;                // light, black, press: 0 to 1, on their way to what the first two say
    private int side, bottom;   // the map's window with the row under it: distance from the edges
    private final Runnable look = this::look, frame = this::frame;

    // tick: a short vibration, its strength as in the Custom tab
    CompanionPresentation(Context c, Display d, Consumer<Integer> tick) { super(c, d, R.style.CompanionTheme); words = c.getResources(); this.tick = tick; kept = c.getSharedPreferences("companion", Context.MODE_PRIVATE); }

    // The device's own second screen, or null. A television or monitor on a cable shows the game itself, so it is left alone
    static Display find(DisplayManager m, Display own) {
        if (m == null || own == null) return null;
        for (Display d : m.getDisplays()) {
            DeviceProductInfo info = d.getDeviceProductInfo(); int sink = info == null ? DeviceProductInfo.CONNECTION_TO_SINK_UNKNOWN : info.getConnectionToSinkType();
            if (d.getDisplayId() != own.getDisplayId() && (d.getFlags() & Display.FLAG_PRIVATE) == 0 && d.getState() != Display.STATE_OFF
                && sink != DeviceProductInfo.CONNECTION_TO_SINK_DIRECT && sink != DeviceProductInfo.CONNECTION_TO_SINK_TRANSITIVE) return d;
        }
        return null;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Window w = getWindow(); if (w == null) return;
        w.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        w.getAttributes().layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        w.setDecorFitsSystemWindows(false);
        setCancelable(false);
        root = new FrameLayout(getContext()); root.setBackgroundColor(0xff0a0a0b); root.setMotionEventSplittingEnabled(true); root.setClipChildren(false);
        map = new SurfaceView(getContext()); map.getHolder().addCallback(this); root.addView(map, new FrameLayout.LayoutParams(-1, -1));
        cover = new MapCover(getContext(), words, new MapCover.Touch() {
            @Override public void hold(float y) { motion.hold(y, now()); press = 1; cover.invalidate(); }
            @Override public void drag(float y) { motion.drag(y, bottom, now()); arrange(); }
            @Override public void release(boolean tap) {
                if (tap) { tick(); motion.release(now()); motion.go(!full, now()); } else motion.release(now());
                full = motion.open(); if (!ValueAnimator.areAnimatorsEnabled()) motion.jump(full); start(); arrange();
            }
        });
        root.addView(cover, new FrameLayout.LayoutParams(-1, -1));
        root.addOnLayoutChangeListener((v, l, t, right, low, ol, ot, or, ob) -> { if (right - l != or - ol || low - t != ob - ot) v.post(() -> place(right - l, low - t)); });
        dark = new LightsOut(getContext(), words.getString(R.string.dmCompanionIdle)); root.addView(dark, new FrameLayout.LayoutParams(-1, -1));
        motion.jump(full); numbers[CompanionRow.KIND] = kept.getInt(AMMO, 1);   // the empty slots stand as they did for the last character
        nativeRow(numbers); android.graphics.Rect screen = w.getWindowManager().getMaximumWindowMetrics().getBounds(); place(screen.width(), screen.height());   // before the first surface, so that it has the right size at once
        setContentView(root);
        WindowInsetsController c = w.getInsetsController();
        if (c != null) { c.hide(WindowInsets.Type.systemBars()); c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE); }
    }
    @Override protected void onStart() { super.onStart(); seen = 0; before = -1; lit = film = false; light = black = 0; arrange(); look(); }
    @Override protected void onStop() { if (root != null) { root.removeCallbacks(look); root.removeCallbacks(frame); waiting = false; motion.jump(full); } super.onStop(); }
    private static long now() { return SystemClock.uptimeMillis(); }
    private void tick() { tick.accept(nativeVibration()); }

    // Everything for the size of this screen. The row is made again when the size changes: it draws for one scale
    private void place(int w, int h) {
        if (w == 0 || h == 0) return;
        float k = Math.min(w / 1240f, h / 1080f);
        if (row == null || scale != k) {
            if (row != null) root.removeView(row);
            scale = k; row = new CompanionRow(getContext(), words, k, new CompanionRow.Taps() { @Override public void drink(int column) { tick(); nativeDrink(column); } @Override public void portal() { tick(); nativePortal(); } });
            row.show(numbers); root.addView(row, root.indexOfChild(dark), new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        }
        side = Math.round(22 * k); bottom = Math.round(row.below() * k);
        picture = MapMotion.picture(w - 2 * side, h - side - bottom, w, h);
        FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(picture.fullWidth, picture.fullHeight, Gravity.TOP | Gravity.LEFT); at.leftMargin = (w - picture.fullWidth) / 2; at.topMargin = (h - picture.fullHeight) / 2; map.setLayoutParams(at);
        at = (FrameLayout.LayoutParams) row.getLayoutParams(); at.topMargin = h - Math.round((row.below() - 30) * k); row.setLayoutParams(at);
        cover.set(k, row); dark.set(k); cover.numbers(numbers); arrange();
    }

    // Puts everything where it belongs at this moment
    private void arrange() {
        if (picture == null || row == null) return;
        int w = picture.fullWidth + 2 * ((FrameLayout.LayoutParams) map.getLayoutParams()).leftMargin, h = picture.fullHeight + 2 * ((FrameLayout.LayoutParams) map.getLayoutParams()).topMargin;
        float t = (float) motion.t(), away = 1 - t;
        map.setPivotX(picture.fullWidth / 2f); map.setPivotY(picture.fullHeight / 2f);
        map.setScaleX(away * picture.width / picture.fullWidth + t); map.setScaleY(away * picture.height / picture.fullHeight + t);
        map.setTranslationY(away * (side - bottom) / 2f);   // from the middle of the screen to the middle of the window
        float s = side * away, b = bottom * away; cover.show(s, s, w - s, h - b, t, light, press); dark.show(s, s, w - s, h - b, MapCover.FRAME * scale * away, light, black);
        row.setTranslationY(t * bottom); row.setAlpha(Math.max(0, 1 - t * .6f)); row.setVisibility(t >= 1 ? View.INVISIBLE : View.VISIBLE); row.light(light);
        size();
    }
    // The picture gets as large as it is shown: large as soon as the map starts to grow, small again when it is back
    private void size() {
        boolean large = motion.t() > 0 || full; int w = large ? picture.fullWidth : picture.width;
        if (w != asked) { asked = w; nativeSize(w, large ? picture.fullHeight : picture.height); }
    }

    // One step of everything that moves. Not running when nothing moves, so the window is drawn only when something changes
    private void start() { if (!waiting) { waiting = true; last = now(); root.postOnAnimation(frame); } }
    private void frame() {
        waiting = false; long now = now(); float ms = now - last; last = now; if (!ValueAnimator.areAnimatorsEnabled()) ms = 10000;
        boolean more = motion.step(now);
        light = to(light, lit ? 1 : 0, ms / LIGHT_MS); black = to(black, film ? 1 : 0, ms / FILM_MS); if (!cover.held()) press = to(press, 0, ms / PRESS_MS);
        arrange();
        if (more || light != (lit ? 1 : 0) || black != (film ? 1 : 0) || press > 0 && !cover.held()) { waiting = true; root.postOnAnimation(frame); }
    }
    private static float to(float from, float goal, float step) { return from < goal ? Math.min(goal, from + step) : Math.max(goal, from - step); }

    private void look() {
        if (root == null) return;
        int kind = numbers[CompanionRow.KIND];
        if (nativeRow(numbers) && row != null) {   // outside a game the last numbers stay, but nobody sees them
            if (row.show(numbers)) place(root.getWidth(), root.getHeight()); else cover.numbers(numbers);
            if (numbers[CompanionRow.KIND] != kind) kept.edit().putInt(AMMO, numbers[CompanionRow.KIND]).apply();
        }
        long now = now(); int pictures = nativeState(); boolean cutscene = pictures == -2; if (cutscene) seen = 0;
        boolean shown = seen != 0 && now - seen < STAY_MS;
        if (!shown && (pictures < 0 || before < 0 || pictures < before)) before = pictures;   // not the last game's map: wait for a new picture
        if (pictures >= 0 && (shown || pictures > before)) { seen = now; shown = true; }
        if (shown != lit || cutscene != film) { lit = shown; film = cutscene; start(); }
        root.removeCallbacks(look); root.postDelayed(look, LOOK_MS);
    }

    @Override public void surfaceCreated(SurfaceHolder h) {}
    @Override public void surfaceChanged(SurfaceHolder h, int format, int w, int ht) {
        if (picture == null) return;
        boolean large = motion.t() > 0 || full; asked = large ? picture.fullWidth : picture.width; nativeSurface(h.getSurface(), asked, large ? picture.fullHeight : picture.height);
    }
    @Override public void surfaceDestroyed(SurfaceHolder h) { nativeSurface(null, 0, 0); }
}
