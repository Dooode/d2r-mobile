package com.xiaoboluo.d2r;

import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Builds the pages of the launch screens from the state in LaunchActivity: Start, Game Files, the check of a folder, Customize, and the dialog.
// A page is made new on every change. It also tells which controls a controller can reach, in rows and columns (MenuFocus)
final class LaunchPages {
    static final int PLAY = 1, FIX = 2, CUSTOM = 3, BACK = 4, GUIDE = 5, CHOOSE = 6, USE = 7, OTHER = 8, EXPORT = 9, IMPORT = 10, FILES = 11, PICK = 12, PICKS = 6, DIALOG = 20;   // PICK to PICK + PICKS - 1: one for each folder

    private final LaunchActivity a; private final LaunchLook l; private final boolean two; private final float width;   // width of the stage; its height is 1080
    private final FrameLayout stage;
    private final Map<Integer, View> views = new LinkedHashMap<>(); private final List<int[]> cells = new ArrayList<>();
    private View legend; int start = -1;   // start = the control a new page begins on

    LaunchPages(LaunchActivity a, FrameLayout host, LaunchLook l, boolean two, float width) {
        this.a = a; this.l = l; this.two = two; this.width = width;
        stage = new FrameLayout(a); stage.setClipChildren(false); stage.setClipToPadding(false); host.setClipChildren(false);
        host.removeAllViews();
        host.setBackground(two || a.page != LaunchActivity.START ? l.plate() : null);
        host.addView(stage, new FrameLayout.LayoutParams(l.px(width), l.px(1080), Gravity.CENTER));
        switch (a.page) { case LaunchActivity.FILES: files(); break; case LaunchActivity.CHECK: check(); break; case LaunchActivity.CUSTOM: custom(); break; case LaunchActivity.PICK: pick(); break; default: start(); }
        legend();
        if (a.dialog != null) dialog(a.dialog);
    }

    int[][] cells() { return cells.toArray(new int[0][]); }
    void press(int id) { View v = views.get(id); if (v != null && v.isEnabled()) v.performClick(); }
    void mark(int id, boolean pad) { for (Map.Entry<Integer, View> v : views.entrySet()) v.getValue().setSelected(pad && v.getKey() == id); legend.setVisibility(pad ? View.VISIBLE : View.INVISIBLE); }

    // ---- Building blocks ----
    private String s(int id, Object... args) { return args.length == 0 ? a.getString(id) : a.getString(id, args); }
    private void put(ViewGroup to, View v, float x, float y, float w, float h) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(w < 0 ? -2 : l.px(w), h < 0 ? -2 : l.px(h)); p.leftMargin = l.px(x); p.topMargin = l.px(y); to.addView(v, p);
    }
    private View control(int id, int row, int col, View v) { views.put(id, v); if (v.isEnabled() && a.dialog == null || id >= DIALOG) cells.add(new int[] { id, row, col, MenuFocus.ACTION }); return v; }
    private TextView button(int id, int row, int col, String text, float size, boolean on, Runnable act) { TextView b = l.button(text, size, act); LaunchLook.enable(b, on); control(id, row, col, b); return b; }
    private LinearLayout column(int gravity) { LinearLayout c = new LinearLayout(a); c.setOrientation(LinearLayout.VERTICAL); c.setGravity(gravity); c.setClipChildren(false); c.setClipToPadding(false); return c; }
    private void add(LinearLayout to, View v, float w, float h, float top) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w == 0 ? -1 : w < 0 ? -2 : l.px(w), h < 0 ? -2 : l.px(h)); p.topMargin = l.px(top); to.addView(v, p); }
    private TextView left(TextView t) { t.setGravity(Gravity.START | Gravity.CENTER_VERTICAL); return t; }
    private TextView sign(TextView t, int sign, float gap) { Drawable d = l.sign(sign); t.setCompoundDrawablesWithIntrinsicBounds(d, null, null, null); t.setCompoundDrawablePadding(l.px(gap)); return t; }
    private TextView strong(String text, boolean warn) { return l.text(text, l.strong, warn ? LaunchLook.WARN : LaunchLook.LABEL, true); }
    private TextView note(String text) { return l.text(text, l.note, LaunchLook.NOTE, false); }

    // Buttons side by side at the bottom of a page
    private void foot(TextView... buttons) {
        float gap = 26, w = Math.min(!two && buttons.length > 2 ? 380 : 462, (width - 80 - (buttons.length - 1) * gap) / buttons.length), x = (width - buttons.length * w - (buttons.length - 1) * gap) / 2;
        for (TextView b : buttons) { put(stage, b, x, 1080 - (two ? 92 : 40) - 84, w, 84); x += w + gap; }
    }
    private void title(int id) { put(stage, l.fit(l.title(s(id), 44), 44, 24), 60, 34, width - 120, 60); }

    private void legend() {
        LinearLayout row = new LinearLayout(a); row.setGravity(Gravity.CENTER_VERTICAL);
        int[][] parts = a.page == LaunchActivity.START && a.dialog == null ? new int[][] { { LaunchLook.BUTTON_A, R.string.dmLaunchSelect }, { LaunchLook.BUTTON_START, R.string.dmLaunchPlay } }
            : new int[][] { { LaunchLook.BUTTON_A, R.string.dmLaunchSelect }, { LaunchLook.BUTTON_B, R.string.dmLaunchBack } };
        for (int[] p : parts) if (p[0] != LaunchLook.BUTTON_START || a.playable()) {
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(-2, -2); at.leftMargin = l.px(24); row.addView(sign(note(s(p[1])), p[0], 8), at);
        }
        row.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END); p.rightMargin = l.px(34); p.bottomMargin = l.px(two ? 24 : 30);
        ((ViewGroup) stage.getParent()).addView(legend = row, p);
    }

    // ---- Start ----
    private void start() {
        boolean can = a.playable(); int at = a.situation;
        TextView head = null, note = null, fix = null;
        if (at == GameFolder.READY) { head = sign(strong(s(R.string.dmLaunchReady), false), LaunchLook.TICK, 8); note = note(a.place()); }
        else if (at >= 0) {
            boolean mixed = at == GameFolder.BROKEN && GameFolder.mixed(a.game, GameFolder.use(a.game, a.app, Storages.WANTED)) && a.game.bad == 0;
            int[] t = at == GameFolder.FIRST ? new int[] { R.string.dmLaunchFirst, R.string.dmLaunchFirstNote, R.string.dmLaunchGet }
                : at == GameFolder.NO_ACCESS ? new int[] { R.string.dmLaunchAccess, R.string.dmLaunchAccessNote, R.string.dmLaunchAllow }
                : at == GameFolder.MISSING ? new int[] { R.string.dmLaunchMissing, a.wasOnCard ? R.string.dmLaunchMissingCard : R.string.dmLaunchMissingDevice, R.string.dmLaunchGet }
                : at == GameFolder.OLD ? new int[] { R.string.dmLaunchOld, R.string.dmLaunchOldNote, R.string.dmLaunchDetails }
                : at == GameFolder.SEVERAL ? new int[] { R.string.dmLaunchSeveral, R.string.dmLaunchSeveralNote, R.string.dmLaunchSeveralGo }
                : mixed ? new int[] { R.string.dmLaunchMixed, R.string.dmLaunchMixedNote, R.string.dmLaunchDetails }
                : new int[] { R.string.dmLaunchBroken, R.string.dmLaunchBrokenNote, R.string.dmLaunchDetails };
            head = strong(s(t[0]), at != GameFolder.FIRST && at != GameFolder.SEVERAL); note = note(s(t[1]));
            fix = button(FIX, 0, 0, s(t[2]), l.button, true, at == GameFolder.NO_ACCESS ? () -> a.askAccess(false) : at == GameFolder.FIRST || at == GameFolder.MISSING ? () -> a.open(LaunchActivity.FILES) : at == GameFolder.SEVERAL ? () -> a.open(LaunchActivity.PICK) : () -> a.check(a.game));
        }
        TextView play = button(PLAY, 1, 0, s(R.string.dmLaunchPlay), two ? 33 : 38, can, a::play), custom = button(CUSTOM, two ? 2 : 1, 1, s(R.string.dmLaunchCustomize), two ? 33 : 38, true, () -> a.open(LaunchActivity.CUSTOM));
        start = can ? PLAY : fix != null ? FIX : CUSTOM;
        if (two) {
            View tablet = new View(a); tablet.setBackground(l.frame(false)); put(stage, tablet, width / 2 - 310, 130, 620, 816);
            LinearLayout in = column(Gravity.CENTER);
            if (head != null) { add(in, head, -1, -1, 0); add(in, note, 500, -1, 14); }
            if (fix != null) add(in, fix, 400, 76, 24);
            add(in, play, 462, 84, 46); add(in, custom, 462, 84, 20);
            put(stage, in, width / 2 - 250, 188, 500, 700);
            return;
        }
        if (fix == null) {
            if (head != null) { LinearLayout in = column(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM); add(in, head, -1, -1, 0); add(in, note, 0, -1, 6); put(stage, in, 260, 1080 - 206 - 160, 1400, 160); }
        } else {
            FrameLayout box = new FrameLayout(a); box.setBackground(l.frame(true)); box.setClipChildren(false);
            LinearLayout in = column(Gravity.CENTER_VERTICAL); in.addView(left(head)); add(in, left(note), 0, -1, 6);
            put(box, in, 48, 20, 640, 136); put(box, fix, 1070 - 48 - 320, 50, 320, 76);
            put(stage, box, 960 - 535, 1080 - 206 - 176, 1070, 176);
        }
        put(stage, play, 960 - 28 - 440, 1080 - 58 - 104, 440, 104); put(stage, custom, 960 + 28, 1080 - 58 - 104, 440, 104);
        View rule = new View(a); rule.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, new int[] { 0x00b28a45, 0xffb28a45, 0x00b28a45 })); put(stage, rule, 958.5f, 1080 - 58 - 106, 3, 108);
    }

    // ---- Game Files: only what works today. Building on the device gets the second tablet ----
    private void files() {
        title(R.string.dmLaunchFiles);
        float w = 760, h = two ? 760 : 790; FrameLayout card = new FrameLayout(a); card.setBackground(l.frame(true)); card.setClipChildren(false);
        put(card, l.fit(l.title(s(R.string.dmLaunchBuilt), 33), 33, 20), 60, 30, w - 120, 50);
        LinearLayout in = column(Gravity.CENTER_HORIZONTAL);
        add(in, l.text(s(R.string.dmLaunchBuiltHead), l.card, LaunchLook.LABEL, true), 0, -1, 0); add(in, note(s(R.string.dmLaunchBuiltText)), 0, -1, 12);
        LinearLayout tree = column(Gravity.START); tree.setBackgroundColor(0x6b000000); tree.setPadding(l.px(24), l.px(16), l.px(24), l.px(18));
        add(tree, left(l.text("Diablo 2 Mobile", l.note, LaunchLook.LABEL, true)), 0, -1, 0);
        add(tree, sign(note("android    " + s(R.string.dmLaunchTreeBuilt)), LaunchLook.FOLDER, 10), -1, -1, 8); add(tree, sign(note("data    " + s(R.string.dmLaunchTreeData)), LaunchLook.FOLDER, 10), -1, -1, 4);
        add(in, tree, 0, -1, 22); add(in, note(s(R.string.dmLaunchBuiltPlace)), 0, -1, 22);
        put(card, in, 74, 100, w - 148, h - 100 - 150);
        put(card, button(CHOOSE, 0, 0, s(R.string.dmLaunchChoose), 33, true, a::choose), (w - 462) / 2, h - 130, 462, 84);
        put(stage, card, (width - w) / 2, 112, w, h);
        foot(button(BACK, 1, 0, s(R.string.dmLaunchBack), 33, true, a::back), button(GUIDE, 1, 1, s(R.string.dmLaunchGuide), 33, true, a::guide));
        start = CHOOSE;
    }

    // ---- What is in a folder, and what is wrong with it ----
    private static final class Line { final int label; final String text; final boolean ok; Line(int label, String text, boolean ok) { this.label = label; this.text = text; this.ok = ok; } }
    private void check() {
        GameFolder f = a.shown; GameFolder.Pack use = GameFolder.use(f, a.app, Storages.WANTED); int at = GameFolder.situation(f, a.app, Storages.WANTED);
        boolean built = f.kind == GameFolder.BUILT, source = f.kind == GameFolder.SOURCE, good = built && at == GameFolder.READY;
        List<Line> lines = new ArrayList<>();
        if (built) {
            boolean in = use != null && use == a.app;
            lines.add(new Line(R.string.dmLaunchRowPack, in ? s(R.string.dmLaunchPackIn) : f.pack == null ? s(R.string.dmLaunchPackNone) : f.pack.missing != null ? s(R.string.dmLaunchPackBad, f.pack.missing) : s(R.string.dmLaunchPackOk), in || f.pack != null && f.pack.missing == null));
        } else if (source) lines.add(new Line(R.string.dmLaunchRowProgram, s(f.program ? R.string.dmLaunchProgramOk : R.string.dmLaunchProgramBad), f.program));
        if (built || source) {
            lines.add(new Line(R.string.dmLaunchRowData, f.data == null ? s(R.string.dmLaunchDataNone) : f.bad > 0 ? s(R.string.dmLaunchDataBad, f.bad, GameFolder.ARCHIVES.length) : s(f.config ? R.string.dmLaunchDataOk : R.string.dmLaunchDataConfig), f.data != null && f.bad == 0 && f.config));
            GameFolder.Pack p = use != null ? use : f.pack; boolean mixed = built && GameFolder.mixed(f, p);
            if (f.data != null && (f.version != null || f.bad == 0)) lines.add(new Line(R.string.dmLaunchRowVersion, f.version == null ? s(R.string.dmLaunchVersionBad) : mixed ? s(R.string.dmLaunchVersionMixed, p.version, f.version) : s(R.string.dmLaunchVersionOk, f.version), f.version != null && !mixed));
            if (built && (use != null || f.pack != null && f.pack.missing == null)) lines.add(new Line(R.string.dmLaunchRowApp, s(use != null ? R.string.dmLaunchAppOk : R.string.dmLaunchAppBad), use != null));
        } else { lines.add(new Line(R.string.dmLaunchBuilt, s(R.string.dmLaunchNoBuilt), false)); lines.add(new Line(R.string.dmLaunchSource, s(R.string.dmLaunchNoSource), false)); }

        title(built ? R.string.dmLaunchBuilt : source ? R.string.dmLaunchSource : R.string.dmLaunchNothing);
        float w = l.panel, row = l.row + 8, h = 24 + 58 + lines.size() * row + 30; FrameLayout panel = new FrameLayout(a); panel.setBackground(l.frame(false));
        String card = s(Storages.onCard(f.folder) ? R.string.dmLaunchCard : R.string.dmLaunchInternal);
        TextView path = left(note(card + "  ›  " + Storages.shortPath(a, f.folder))); path.setMaxLines(1); path.setEllipsize(android.text.TextUtils.TruncateAt.START); put(panel, path, 50, 26, w - 100, 52);
        float y = 24 + 58;
        for (Line n : lines) {
            LinearLayout in = column(Gravity.CENTER_VERTICAL);
            add(in, left(l.text(s(n.label), l.label, LaunchLook.LABEL, true)), 0, -1, 0);
            TextView d = left(l.text(n.text, l.desc, n.ok ? LaunchLook.NOTE : LaunchLook.WARN, false)); add(in, l.fit(d, l.desc, 17), 0, l.desc * 1.4f, 2);
            put(panel, in, 50, y, w - 100 - 70, row);
            View mark = new View(a); mark.setBackground(l.sign(n.ok ? LaunchLook.TICK : LaunchLook.BANG)); put(panel, mark, w - 50 - 44, y + (row - 44) / 2, 44, 44); y += row;
        }
        put(stage, panel, (width - w) / 2, 112, w, h);
        LinearLayout verdict = column(Gravity.CENTER_HORIZONTAL);
        int[] t = good ? new int[] { R.string.dmLaunchGood, use != a.app ? R.string.dmLaunchGoodCopy : 0 } : source ? new int[] { R.string.dmLaunchBadSource, R.string.dmLaunchBadSourceNote }
            : !built ? new int[] { R.string.dmLaunchBadNothing, 0 } : at == GameFolder.OLD ? new int[] { R.string.dmLaunchBadOld, R.string.dmLaunchBadOldNote } : new int[] { R.string.dmLaunchBadPack, 0 };
        add(verdict, strong(s(t[0]), !good), 0, -1, 0); if (t[1] != 0) add(verdict, note(s(t[1])), 0, -1, 8);
        put(stage, verdict, (width - 1140) / 2, 112 + h + 26, 1140, -1);
        TextView other = button(OTHER, 0, good ? 1 : 0, s(R.string.dmLaunchOther), 33, true, a::choose), back = button(BACK, 0, 2, s(R.string.dmLaunchBack), 33, true, a::back);
        if (good) foot(button(USE, 0, 0, s(R.string.dmLaunchUse), 33, true, a::use), other, back);
        else foot(other, button(GUIDE, 0, 1, s(R.string.dmLaunchGuide), 33, true, a::guide), back);
        start = good ? USE : OTHER;
    }

    // ---- Customize ----
    private void custom() {
        title(R.string.dmLaunchCustomize);
        float w = l.panel; FrameLayout panel = new FrameLayout(a); panel.setBackground(l.frame(false)); panel.setClipChildren(false);
        boolean on = a.situation != GameFolder.FIRST && !a.busy; String wait = s(R.string.dmLaunchBusy);
        float y = 26;
        y = section(panel, R.string.dmLaunchSaves, y, w);
        y = row(panel, EXPORT, 0, R.string.dmLaunchExport, a.exported != null ? a.exported : s(R.string.dmLaunchExportText), false, a.busy ? wait : s(R.string.dmLaunchExportGo), on, () -> a.saves(true), y, w);
        y = row(panel, IMPORT, 1, R.string.dmLaunchImport, a.waiting > 0 ? s(R.string.dmLaunchImportReady, a.waiting) : s(R.string.dmLaunchImportText), false, a.busy ? wait : s(R.string.dmLaunchImportGo), on, a::askImport, y, w);
        y = section(panel, R.string.dmLaunchFiles, y + 10, w);
        boolean ready = a.situation == GameFolder.READY; int head = ready ? R.string.dmLaunchReady : a.situation == GameFolder.FIRST ? R.string.dmLaunchFirst : a.situation == GameFolder.NO_ACCESS ? R.string.dmLaunchAccess
            : a.situation == GameFolder.MISSING ? R.string.dmLaunchMissing : a.situation == GameFolder.OLD ? R.string.dmLaunchOld : a.situation == GameFolder.SEVERAL ? R.string.dmLaunchSeveral : R.string.dmLaunchBroken;
        y = row(panel, FILES, 2, R.string.dmLaunchFiles, ready ? a.place() : s(head), !ready, s(R.string.dmLaunchDetails), !a.busy, () -> { if (a.situation == GameFolder.SEVERAL) a.open(LaunchActivity.PICK); else if (a.game != null) a.check(a.game); else a.open(LaunchActivity.FILES); }, y, w);
        put(stage, panel, (width - w) / 2, 112, w, y + 30);
        foot(button(BACK, 3, 0, s(R.string.dmLaunchBack), 33, true, a::back));
        start = on ? EXPORT : FILES;
    }
    // Several folders are ready: which one?
    private void pick() {
        title(R.string.dmLaunchChoose);
        float w = l.panel, y = 26; FrameLayout panel = new FrameLayout(a); panel.setBackground(l.frame(false)); panel.setClipChildren(false); int n = Math.min(PICKS, a.several.size());
        for (int i = 0; i < n; i++) { GameFolder f = a.several.get(i); y = row(panel, PICK + i, i, Storages.shortPath(a, f.folder), a.place(f), false, s(R.string.dmLaunchSeveralUse), true, () -> a.use(f), y, w); }
        put(stage, panel, (width - w) / 2, 112, w, y + 26);
        foot(button(BACK, n, 0, s(R.string.dmLaunchBack), 33, true, a::back));
        start = n > 0 ? PICK : BACK;
    }

    private float section(FrameLayout panel, int name, float y, float w) {
        TextView t = left(l.text(s(name), 28, LaunchLook.TITLE, true)); put(panel, t, 50, y + 12, w - 100, 42);
        View line = new View(a); line.setBackgroundColor(0xff6f5a35); put(panel, line, 50, y + 58, w - 100, 2);
        return y + 66;
    }
    // The whole row can be tapped
    private float row(FrameLayout panel, int id, int at, int name, String text, boolean warn, String act, boolean on, Runnable run, float y, float w) { return row(panel, id, at, s(name), text, warn, act, on, run, y, w); }
    private float row(FrameLayout panel, int id, int at, String name, String text, boolean warn, String act, boolean on, Runnable run, float y, float w) {
        float h = l.row + 14; LinearLayout in = column(Gravity.CENTER_VERTICAL);
        add(in, left(l.text(name, l.label, on ? LaunchLook.LABEL : 0xff787570, true)), 0, -1, 0);
        add(in, l.fit(left(l.text(text, l.desc, !on ? 0xff787570 : warn ? LaunchLook.WARN : LaunchLook.NOTE, false)), l.desc, 17), 0, l.desc * 1.4f, 2);
        put(panel, in, 50, y, w - 100 - 330, h);
        TextView b = button(id, at, 0, act, l.button, on, run); b.setContentDescription(act + ": " + name); put(panel, b, w - 50 - 300, y + (h - 76) / 2, 300, 76);
        if (on) in.setOnClickListener(v -> run.run());
        in.setFocusable(false); in.setSoundEffectsEnabled(false);
        return y + h;
    }

    // ---- A question or a message over the page ----
    private void dialog(LaunchActivity.Ask d) {
        FrameLayout shade = new FrameLayout(a); shade.setBackgroundColor(0xbd000000); shade.setClickable(true); shade.setSoundEffectsEnabled(false); shade.setClipChildren(false);
        LinearLayout box = column(Gravity.CENTER_HORIZONTAL); box.setBackground(l.frame(true)); box.setPadding(l.px(66), l.px(52), l.px(66), l.px(50));
        add(box, l.title(d.title, 36), 0, -1, 0); add(box, l.text(d.text, l.note, LaunchLook.LABEL, false), 0, -1, 16);
        LinearLayout row = new LinearLayout(a); row.setGravity(Gravity.CENTER); row.setClipChildren(false);
        for (int i = 0; i < d.buttons.length; i++) {
            Runnable act = d.actions[i];
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(l.px(340), l.px(76)); p.leftMargin = i == 0 ? 0 : l.px(24); row.addView(button(DIALOG + i, 0, i, d.buttons[i], l.button, true, () -> a.close(act)), p);
        }
        add(box, row, 0, -1, 32); box.setClipToPadding(false);
        shade.addView(box, new FrameLayout.LayoutParams(l.px(960), -2, Gravity.CENTER));
        // Over the whole screen, not only the stage
        ((ViewGroup) stage.getParent()).addView(shade, new FrameLayout.LayoutParams(-1, -1));
        start = DIALOG;
        legend.bringToFront();
    }
}
