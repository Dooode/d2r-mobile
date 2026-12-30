package com.xiaoboluo.d2r;

import android.app.Presentation;
import android.content.Context;
import android.graphics.Color;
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

// What the second screen shows during the game: the live map, and the title outside a game. The map is drawn by the engine
// (dm/gfx/vulkan/engine/xbg_companion.h) and put into this window's surface by dm/android/companion_android.c.
// The window never takes the focus. Otherwise the game would stop hearing the controller after a touch on the second screen.
final class CompanionPresentation extends Presentation implements SurfaceHolder.Callback {
    static native void nativeSurface(Object surface, int w, int h);
    static native int nativeState();

    private static final int LOOK_MS = 200, STAY_MS = 3000;   // the map stays through a loading screen
    private FrameLayout idle; private SurfaceView map; private long seen; private int before = -1;   // before: pictures up to the start of this game
    private final Runnable look = this::look;

    CompanionPresentation(Context c, Display d) { super(c, d, R.style.CompanionTheme); }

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
        FrameLayout root = new FrameLayout(getContext()); root.setBackgroundColor(Color.BLACK);
        map = new SurfaceView(getContext()); map.getHolder().addCallback(this); root.addView(map, new FrameLayout.LayoutParams(-1, -1));
        idle = new FrameLayout(getContext()); idle.addView(new LogoView(getContext()), new FrameLayout.LayoutParams(-1, -1));
        TextView t = new TextView(getContext()); t.setText(R.string.dmCompanionIdle); t.setTextColor(0xffa9acb4); t.setTextSize(18); t.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_VERTICAL); at.topMargin = Math.round(getContext().getResources().getDisplayMetrics().heightPixels * .28f);
        idle.addView(t, at); root.addView(idle, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        WindowInsetsController c = w.getInsetsController();
        if (c != null) { c.hide(WindowInsets.Type.systemBars()); c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE); }
    }
    @Override protected void onStart() { super.onStart(); seen = 0; before = -1; look(); }
    @Override protected void onStop() { if (idle != null) idle.removeCallbacks(look); super.onStop(); }

    private void look() {
        if (idle == null) return;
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
