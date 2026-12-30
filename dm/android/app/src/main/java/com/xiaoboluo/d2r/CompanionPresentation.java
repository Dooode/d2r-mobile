package com.xiaoboluo.d2r;

import android.animation.ValueAnimator;
import android.app.Presentation;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Paint;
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
import android.widget.TextView;

// What the second screen shows during the game: the live map with the belt, ammunition and town portal under it, and the title outside a game. The map is
// drawn by the engine (dm/gfx/vulkan/engine/xbg_companion.h) and put into this window's surface by dm/android/companion_android.c.
// A tap on the map gives it the whole screen, the next one brings the row back.
// The window never takes the focus. Otherwise the game would stop hearing the controller after a touch on the second screen.
final class CompanionPresentation extends Presentation implements SurfaceHolder.Callback {
    static native void nativeScreen(boolean there);   // for the Custom tab: its row is only there when the device has such a screen
    static native void nativeSurface(Object surface, int w, int h);
    static native int nativeState();
    static native boolean nativeRow(int[] numbers);
    static native void nativeDrink(int column);
    static native void nativePortal();

    private static final int LOOK_MS = 100, STAY_MS = 3000;   // the map stays through a loading screen
    private static boolean full;                              // kept when Android makes a new window, after Home for example
    private FrameLayout root, idle; private SurfaceView map; private CompanionRow row; private MapFrame frame; private final int[] numbers = new int[CompanionRow.NUMBERS];
    private final Resources words;   // of the activity: the context of the second display does not know the language chosen for this app in Android's settings
    private long seen; private float scale; private int before = -1;   // before: pictures up to the start of this game
    private final Runnable look = this::look;

    CompanionPresentation(Context c, Display d) { super(c, d, R.style.CompanionTheme); words = c.getResources(); }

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
        root = new FrameLayout(getContext()); root.setBackgroundColor(0xff0a0a0b); root.setMotionEventSplittingEnabled(true);
        map = new SurfaceView(getContext()); map.getHolder().addCallback(this); root.addView(map, new FrameLayout.LayoutParams(-1, -1));
        frame = new MapFrame(getContext()); frame.setOnClickListener(v -> { full = !full; place(root.getWidth(), root.getHeight(), true); }); root.addView(frame, new FrameLayout.LayoutParams(-1, -1));
        root.addOnLayoutChangeListener((v, l, t, right, bottom, ol, ot, or, ob) -> { if (right - l != or - ol || bottom - t != ob - ot) v.post(() -> place(right - l, bottom - t, false)); });
        idle = new FrameLayout(getContext()); idle.setClickable(true);   // nothing under it can be touched
        idle.addView(new LogoView(getContext()), new FrameLayout.LayoutParams(-1, -1));
        TextView t = new TextView(getContext()); t.setText(words.getString(R.string.dmCompanionIdle)); t.setTextColor(0xffa9acb4); t.setTextSize(18); t.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_VERTICAL); at.topMargin = Math.round(getContext().getResources().getDisplayMetrics().heightPixels * .28f);
        idle.addView(t, at); root.addView(idle, new FrameLayout.LayoutParams(-1, -1));
        nativeRow(numbers); android.graphics.Rect screen = w.getWindowManager().getMaximumWindowMetrics().getBounds(); place(screen.width(), screen.height(), false);   // before the first surface, so that it has the right size at once
        setContentView(root);
        WindowInsetsController c = w.getInsetsController();
        if (c != null) { c.hide(WindowInsets.Type.systemBars()); c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE); }
    }
    @Override protected void onStart() { super.onStart(); seen = 0; before = -1; look(); }
    @Override protected void onStop() { if (idle != null) idle.removeCallbacks(look); super.onStop(); }

    // Map and row for the size of this screen. The row is made again when the size changes: it draws for one scale
    private void place(int w, int h, boolean moving) {
        if (w == 0 || h == 0) return;
        float k = Math.min(w / 1240f, h / 1080f);
        if (row == null || scale != k) {
            if (row != null) root.removeView(row);
            scale = k; row = new CompanionRow(getContext(), words, k, new CompanionRow.Taps() { @Override public void drink(int column) { nativeDrink(column); } @Override public void portal() { nativePortal(); } });
            row.show(numbers); root.addView(row, root.indexOfChild(idle), new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        }
        int side = full ? 0 : Math.round(22 * k), bottom = full ? 0 : Math.round(row.below() * k);
        for (View v : new View[] { map, frame }) { FrameLayout.LayoutParams at = (FrameLayout.LayoutParams) v.getLayoutParams(); at.setMargins(side, side, side, bottom); v.setLayoutParams(at); }
        FrameLayout.LayoutParams at = (FrameLayout.LayoutParams) row.getLayoutParams(); at.topMargin = h - Math.round((row.below() - 30) * k); row.setLayoutParams(at);
        frame.set(full ? 0 : k);
        row.animate().cancel(); float away = full ? row.below() * k : 0;
        if (moving && ValueAnimator.areAnimatorsEnabled()) { row.setVisibility(View.VISIBLE); row.animate().translationY(away).alpha(full ? 0 : 1).setDuration(160).withEndAction(() -> row.setVisibility(full ? View.INVISIBLE : View.VISIBLE)); }
        else { row.setTranslationY(away); row.setAlpha(full ? 0 : 1); row.setVisibility(full ? View.INVISIBLE : View.VISIBLE); }
    }

    // The map's frame, over the surface. It also takes the tap
    private static final class MapFrame extends View {
        private final Paint p = new Paint(); private float k;
        MapFrame(Context c) { super(c); p.setStyle(Paint.Style.STROKE); setFocusable(false); }
        void set(float k) { if (this.k != k) { this.k = k; invalidate(); } }
        @Override protected void onDraw(Canvas c) {
            if (k == 0) return;
            float t = 3 * k; p.setStrokeWidth(t); p.setColor(0xff64615a); c.drawRect(t / 2, t / 2, getWidth() - t / 2, getHeight() - t / 2, p);
            p.setColor(0xff1d1d1e); c.drawRect(t * 1.5f, t * 1.5f, getWidth() - t * 1.5f, getHeight() - t * 1.5f, p);
        }
    }

    private void look() {
        if (idle == null) return;
        if (nativeRow(numbers) && row != null && row.show(numbers)) place(root.getWidth(), root.getHeight(), false);   // outside a game the last numbers stay, under the title
        long now = SystemClock.uptimeMillis(); int pictures = nativeState(); boolean shown = seen != 0 && now - seen < STAY_MS;
        if (!shown && (pictures < 0 || before < 0 || pictures < before)) before = pictures;   // not the last game's map: wait for a new picture
        if (pictures >= 0 && (shown || pictures > before)) { seen = now; shown = true; }
        idle.setVisibility(shown ? View.GONE : View.VISIBLE);
        idle.removeCallbacks(look); idle.postDelayed(look, LOOK_MS);
    }

    @Override public void surfaceCreated(SurfaceHolder h) {}
    @Override public void surfaceChanged(SurfaceHolder h, int format, int w, int ht) { nativeSurface(h.getSurface(), w, ht); }
    @Override public void surfaceDestroyed(SurfaceHolder h) { nativeSurface(null, 0, 0); }
}
