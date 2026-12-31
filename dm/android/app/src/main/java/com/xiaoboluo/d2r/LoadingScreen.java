package com.xiaoboluo.d2r;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Presentation;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.util.Log;
import android.view.Display;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;

// What the player sees from Play until the game's own menu: a gate that opens (GateView), and in words what is going on. It lies over the game, which starts
// under it. Also when something goes wrong: what it is, what helps, and buttons for touch and controller. On a device with two screens the gate is on the
// upper one and the words are on the lower one. Plan: docs/fork/plans/second-screen-round-2.md, section 1
final class LoadingScreen {
    interface Game { int front(); }   // 0 = no picture yet, 1 = black ones, 2 = its menu is there

    private static final int COPY = 0, START = 1, ERROR = 2, LEAVING = 3, TICK_MS = 100, LEAVE_MS = 750;
    private static final long ANYWAY_MS = 60000;   // after its first picture. Whatever the game waits for then, the player has to see it
    private static final String USUAL = "usual";
    static final String ART = "overlay/gateart";   // in an import pack (stage_touch_assets.py)

    final FrameLayout view; private final Activity a; private final GateView gate; private final FrameLayout over; private final Game game; private final Runnable gone; private final SharedPreferences kept;
    private Lower lower; private Display there; private boolean visible;
    private int state = -1, selected; private long since, black; private boolean paused, slow, further; private final long usual;   // further: the gate goes on from where copying left it
    private volatile long done, total; private String title = "", text = ""; private String[] buttons = {}; private Runnable[] actions = {}; private boolean stick;
    private TextView percent, rest, note, tip; private View bar; private TextView[] keys = {}; private LinearLayout words; private View line;   // line: note and rest, away while both are empty
    private final Runnable tick = this::tick; private ValueAnimator light;   // light: the end is playing

    // gone: called when the game is to be seen and nothing of this is left. fade: over a running game. At the start Android fades the whole window
    LoadingScreen(Activity a, Game game, boolean fade, Runnable gone) {
        this.a = a; this.game = game; this.gone = gone; kept = a.getSharedPreferences("loading", Context.MODE_PRIVATE); usual = kept.getLong(USUAL, 0);
        view = new FrameLayout(a); view.setClickable(true); view.setFocusable(false); view.setSoundEffectsEnabled(false); view.setBackgroundColor(0xff000000);   // clickable: the game under it gets no touch. Not focusable: Android would take the first press on the D-pad for itself
        gate = new GateView(a); gate.setMoving(true); over = new FrameLayout(a); over.setClipChildren(false); view.addView(gate, new FrameLayout.LayoutParams(-1, -1)); view.addView(over, new FrameLayout.LayoutParams(-1, -1));
        over.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> { if (r - l != or - ol || b - t != ob - ot) v.post(this::paint); });
        if (fade && ValueAnimator.areAnimatorsEnabled()) { gate.setAlpha(0); gate.animate().alpha(1).setDuration(300); over.setAlpha(0); over.animate().alpha(1).setDuration(300); }
        start();
    }

    // The game's own gate, when an import pack has it: in the folder that is copied now, or in the app. Without one the gate is drawn
    void pictures(GameFolder folder) { gate.setPictures(folder == null || folder.pack == null ? null : new File(folder.pack.dir, ART), new File(a.getFilesDir(), "dm/" + ART)); }

    // ---- What is going on ----
    void start() { if (state == START || state == LEAVING) return; further = state == COPY; set(START, a.getString(R.string.dmLoadStart), ""); black = 0; paused = slow = false; }
    void copy() { done = total = 0; set(COPY, a.getString(R.string.dmLoadCopy), a.getString(R.string.dmLoadCopyNote)); }
    void copied(long done, long total) { this.total = total; this.done = done; }   // from any thread
    void error(String title, String text, String[] buttons, Runnable... actions) { this.buttons = buttons; this.actions = actions; selected = 0; set(ERROR, title, text); }
    boolean failed() { return state == ERROR; }
    private void set(int state, String title, String text) {
        this.state = state; this.title = title; this.text = text; since = SystemClock.uptimeMillis(); gate.setFlood(0); if (state == ERROR) gate.setOpen(0);
        if (light != null) { light.removeAllListeners(); light.cancel(); light = null; view.setAlpha(1); over.setAlpha(1); if (lower != null) lower.host.setAlpha(1); screens(there, visible); }   // the game failed while this was leaving
        paint(); view.removeCallbacks(tick); view.post(tick);   // not at once: an error may follow, and a game that ran before still counts as started
    }
    private void tick() {
        view.removeCallbacks(tick); if (state == ERROR || state == LEAVING) return;
        long now = SystemClock.uptimeMillis(), ms = now - since;
        if (state == START) {
            int front = game.front(); if (front > 0 && black == 0) black = now;
            if (front == 2 || black != 0 && now - black > ANYWAY_MS) { if (front == 2 && !paused) kept.edit().putLong(USUAL, LoadRules.usual(usual, ms)).apply(); leave(); return; }
            double open = LoadRules.gate(ms, usual > 0 ? usual : LoadRules.USUAL_MS); gate.setOpen(further ? .8 + .16 * open : open); if (!slow && LoadRules.slow(ms, usual)) { slow = true; text = a.getString(R.string.dmLoadLong); }
        } else gate.setOpen(total <= 0 ? 0 : .8 * done / total);
        update(ms); view.postDelayed(tick, TICK_MS);
    }
    // The light comes through the gate, fills the screen, and gives way to the game
    private void leave() {
        state = LEAVING; if (!ValueAnimator.areAnimatorsEnabled()) { end(); return; }
        gate.setOpen(1); ValueAnimator v = light = ValueAnimator.ofFloat(0, 1); v.setDuration(LEAVE_MS);
        v.addUpdateListener(x -> { float f = (float) x.getAnimatedValue(); gate.setFlood(.95f * Math.min(1, f / .5f) * Math.min(1, f / .5f)); float w = Math.max(0, 1 - f / .3f); over.setAlpha(w); if (lower != null) lower.host.setAlpha(w); view.setAlpha(f < .55f ? 1 : (1 - f) / .45f); });
        v.addListener(new android.animation.AnimatorListenerAdapter() { @Override public void onAnimationEnd(android.animation.Animator x) { end(); } }); v.start();
    }
    private void end() { light = null; ViewGroup in = (ViewGroup) view.getParent(); if (in != null) in.removeView(view); gate.setMoving(false); gone.run(); close(); }

    // ---- The lower screen. It never takes the focus: controller keys go on arriving at the main window ----
    private final class Lower extends Presentation {
        final FrameLayout host;
        Lower(Display d) {
            super(a, d, R.style.LaunchTheme); host = new FrameLayout(getContext()); host.setClipChildren(false);
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            setContentView(host); setCancelable(false);
            host.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> { if (r - l != or - ol || b - t != ob - ot) v.post(LoadingScreen.this::paint); });
        }
        @Override protected void onStart() {
            super.onStart(); Window w = getWindow(); WindowInsetsController c = w == null ? null : w.getInsetsController();
            if (c != null) { c.hide(WindowInsets.Type.systemBars()); c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE); }
        }
    }
    // d: the lower screen of a handheld, or null. visible: the app is to be seen
    void screens(Display d, boolean visible) {
        if (!visible) paused = true;
        this.there = d; this.visible = visible; Display want = visible && state != LEAVING ? d : null;
        if (lower != null && (want == null || !lower.isShowing() || lower.getDisplay().getDisplayId() != want.getDisplayId())) close();
        if (lower == null && want != null) try { Lower l = new Lower(want); l.show(); lower = l; } catch (WindowManager.InvalidDisplayException | WindowManager.BadTokenException e) { Log.w("dm", "loading: lower screen refused: " + e); }
        paint();
    }
    void close() { if (lower != null) { Lower l = lower; lower = null; l.dismiss(); } }

    // ---- The words ----
    private void paint() {
        percent = rest = note = tip = null; bar = line = null; keys = new TextView[0]; over.removeAllViews(); boolean two = lower != null; gate.setWords(!two); if (two) lower.host.removeAllViews();
        FrameLayout host = two ? lower.host : over; int w = host.getWidth(), h = host.getHeight(); if (w == 0 || h == 0 || state == LEAVING) return;
        LaunchLook l = new LaunchLook(two ? lower.getContext() : a, Math.min(h / 1080f, w / (two ? 1240f : 1920f)), two); boolean bad = state == ERROR;
        words = new LinearLayout(a); words.setOrientation(LinearLayout.VERTICAL); words.setClipChildren(false); words.setClipToPadding(false);
        TextView head = l.title(title, two ? 50 : 42); if (bad) head.setTextColor(LaunchLook.WARN);
        note = l.text(text, two ? 34 : 29, LaunchLook.LABEL, false); percent = l.text("", two ? 42 : 40, LaunchLook.LABEL, true); rest = l.text("", two ? 34 : 29, LaunchLook.LABEL, false); tip = l.text("", two ? 32 : 26, LaunchLook.NOTE, false);
        if (state == COPY) { bar = new View(a); bar.setBackground(l.blood()); }
        if (two) {
            host.setBackground(l.plate()); add(l, head, 0, -2, 0); if (bar != null) { add(l, bar, 0, 30, 34); add(l, row(percent, rest), 0, -2, 16); }
            add(l, note, 0, -2, bar != null ? 46 : 30); if (bad) add(l, keys(l), 0, -2, 56);
            host.addView(words, at(l, 1060, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, bad ? 270 : 330)); if (!bad) host.addView(tip, at(l, 1060, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, 90));
        } else {
            note.setGravity(Gravity.START); add(l, bar == null ? left(head) : row(head, percent), 0, -2, 0); if (bar != null) add(l, bar, 0, 22, 12);
            if (bad) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(l.px(1240), -2); p.topMargin = l.px(10); words.addView(note, p); LinearLayout k = keys(l); k.setGravity(Gravity.START); add(l, k, 0, -2, 34); }
            else { add(l, line = row(note, rest), 0, -2, 12); add(l, left(tip), 0, -2, 8); }
            host.addView(words, at(l, 1744, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, bad ? 70 : 46));
        }
        update(SystemClock.uptimeMillis() - since); mark();
    }
    private void update(long ms) {
        if (tip == null) return;
        if (state == COPY) {
            int part = LoadRules.percent(done, total), left = LoadRules.left(done, total, ms), tens = LoadRules.tens(left); bar.getBackground().setLevel(total <= 0 ? 0 : (int) (done * 10000 / total)); say(percent, part + "%");
            say(rest, left < 0 ? "" : tens == 0 ? a.getString(R.string.dmLoadSoon) : tens > 90 ? a.getString(R.string.dmLaunchMinutes, LoadRules.minutes(left)) : a.getString(R.string.dmLoadSeconds, tens));
        }
        if (state == START) say(note, text);
        if (line != null) line.setVisibility(state == START && text.isEmpty() ? View.GONE : View.VISIBLE);
        int[] tips = lower != null ? new int[] { R.string.dmLoadTipMap, R.string.dmLoadTipExtras, R.string.dmLoadTipDrink, R.string.dmLoadTipSave } : new int[] { R.string.dmLoadTipExtras, R.string.dmLoadTipSave };
        say(tip, state == ERROR ? "" : a.getString(tips[LoadRules.tip(ms, tips.length)]));
    }
    private static void say(TextView t, String s) { if (!s.contentEquals(t.getText())) t.setText(s); }
    private void add(LaunchLook l, View v, float w, float h, float above) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w > 0 ? l.px(w) : -1, h > 0 ? l.px(h) : -2); p.topMargin = l.px(above); words.addView(v, p); }
    private static FrameLayout.LayoutParams at(LaunchLook l, float w, int h, int gravity, float top, float edge) { FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(l.px(w), h, gravity); if ((gravity & Gravity.BOTTOM) == Gravity.BOTTOM) p.bottomMargin = l.px(edge); else p.topMargin = l.px(edge); return p; }
    private static TextView left(TextView t) { t.setGravity(Gravity.START); return t; }
    private LinearLayout row(TextView one, TextView two) {   // the first gets the room, the second ends at the right
        LinearLayout r = new LinearLayout(a); r.setGravity(Gravity.TOP); one.setGravity(Gravity.START); two.setGravity(Gravity.END); r.addView(one, new LinearLayout.LayoutParams(0, -2, 1)); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2); p.leftMargin = 40; r.addView(two, p); return r;
    }
    private LinearLayout keys(LaunchLook l) {
        LinearLayout r = new LinearLayout(a); r.setGravity(Gravity.CENTER_HORIZONTAL); r.setClipChildren(false); keys = new TextView[buttons.length];
        for (int i = 0; i < buttons.length; i++) { int n = i; LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(l.px(390), l.px(88)); if (i > 0) p.leftMargin = l.px(30); r.addView(keys[i] = l.button(buttons[i], 32, () -> press(n)), p); }
        return r;
    }
    private void mark() { for (int i = 0; i < keys.length; i++) keys[i].setSelected(i == selected); }

    // ---- Controller, for the buttons ----
    private void press(int n) { if (state == ERROR && n < actions.length) actions[n].run(); }
    private void move(int step) { int to = selected + step; if (to >= 0 && to < keys.length) { selected = to; mark(); } }
    boolean key(KeyEvent e) {
        if (state != ERROR) return false;
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0;
        switch (e.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_LEFT: if (down) move(-1); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: if (down) move(1); return true;
            case KeyEvent.KEYCODE_BUTTON_A: case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: if (down) press(selected); return true;
            case KeyEvent.KEYCODE_BUTTON_B: if (down) press(keys.length - 1); return true;   // the last button leads back
            default: return false;
        }
    }
    boolean motion(MotionEvent e) {
        if (state != ERROR || !e.isFromSource(InputDevice.SOURCE_JOYSTICK) || e.getAction() != MotionEvent.ACTION_MOVE) return false;
        float x = e.getAxisValue(MotionEvent.AXIS_HAT_X) + e.getAxisValue(MotionEvent.AXIS_X); boolean far = Math.abs(x) > .5f;
        if (far && !stick) move(x < 0 ? -1 : 1); stick = far; return true;
    }
}
