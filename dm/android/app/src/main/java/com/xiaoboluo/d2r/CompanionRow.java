package com.xiaoboluo.d2r;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

// The row under the second screen's map: ammunition, the four belt slots, town portal. The numbers come from dm/host/dm_companion_row.h.
// The slots keep their place whatever is in them, so a thumb finds them without looking. Only a character without any ranged weapon has another layout:
// no ammunition slot, everything else larger. The portal stays at the right edge in both.
// Sizes are for a screen 1080 high; k scales them.
final class CompanionRow extends ViewGroup {
    interface Taps { void drink(int column); void portal(); }

    static final int NUMBERS = 13;   // NUMBERS: what nativeRow() fills in, see dm/android/companion_android.c
    private static final int WIDTH = 1196, LOW = 20, LABEL = 0xfffff6e3, NAME = 0xffc7b377, WARNING = 0xffffa800;
    private static final String[] AMMO = { "", "aqv", "cqv", "jav", "tkf", "tax", "opl" };   // one of the game's items for each kind
    private static final int[] AMMO_NAME = { 0, R.string.dmCompanionArrows, R.string.dmCompanionBolts, R.string.dmCompanionJavelins, R.string.dmCompanionKnives, R.string.dmCompanionAxes, R.string.dmCompanionPotions },
        AMMO_NONE = { 0, R.string.dmCompanionNoArrows, R.string.dmCompanionNoBolts, R.string.dmCompanionNoJavelins, R.string.dmCompanionNoKnives, R.string.dmCompanionNoAxes, R.string.dmCompanionNoPotions };

    private final Slot ammo, portal; private final Slot[] belt = new Slot[4]; private final float k; private final Typeface font; private final File pictures; private final Map<String, Bitmap> read = new HashMap<>();
    private final Resources words; private int[] shown; private boolean large;

    CompanionRow(Context c, Resources words, float k, Taps taps) {   // words: resources in the language of the app
        super(c); this.words = words; this.k = k; pictures = new File(c.getFilesDir(), "dm/overlay/itemart"); font = Typeface.create(c.getResources().getFont(R.font.launch), Typeface.BOLD);
        addView(ammo = new Slot(c, null));
        for (int i = 0; i < 4; i++) { int column = i; addView(belt[i] = new Slot(c, () -> taps.drink(column))); }
        addView(portal = new Slot(c, taps::portal));
        setMotionEventSplittingEnabled(true); show(new int[NUMBERS]);
    }

    // Distance from the lower edge of the map to the lower edge of the screen
    float below() { return large ? 312 : 288; }

    // True: the layout changed
    boolean show(int[] n) {
        if (Arrays.equals(shown, n)) return false;
        boolean was = large, first = shown == null; shown = n.clone(); large = n[8] == 0;
        for (int i = 0; i < 4; i++) belt[i].set(n[i] == 0 ? null : code(n[i]), n[i] == 0 ? -1 : n[4 + i], null, n[i] != 0, LABEL);
        int kind = Math.min(n[8], AMMO.length - 1), left = n[9]; ammo.setVisibility(kind == 0 ? GONE : VISIBLE);
        if (kind != 0) { String name = words.getString(left == 0 ? AMMO_NONE[kind] : AMMO_NAME[kind]); ammo.set(AMMO[kind], left, name, left != 0, left < LOW ? WARNING : LABEL); }
        boolean free = n[12] != 0, can = free || n[11] > 0;
        portal.set(!free && n[10] == 0 && n[11] > 0 ? "tsc" : "tbk", free ? -1 : n[11], words.getString(can ? R.string.dmCompanionPortal : R.string.dmCompanionNoScrolls), can, can ? LABEL : WARNING);
        if (was != large) requestLayout();
        return first || was != large;
    }
    // The game's own pictures, one for each of its item codes, from the import pack (dm/android/tools/gen_item_pics.py). null when there is none
    private Bitmap picture(String code) {
        if (!read.containsKey(code)) read.put(code, BitmapFactory.decodeFile(new File(pictures, code + ".png").getPath()));
        return read.get(code);
    }
    private static String code(int v) { return new String(new char[] { (char) (v & 255), (char) (v >> 8 & 255), (char) (v >> 16 & 255) }); }

    @Override protected void onMeasure(int w, int h) {
        float u = large ? 234 : 195; int slot = Math.round((u - 11) * k), name = Math.round((u + 24) * k), high = Math.round(u * .944f * k), all = high + Math.round(42 * k);
        for (Slot s : belt) s.measure(MeasureSpec.makeMeasureSpec(slot, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(high, MeasureSpec.EXACTLY));
        for (Slot s : new Slot[] { ammo, portal }) s.measure(MeasureSpec.makeMeasureSpec(name, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(all, MeasureSpec.EXACTLY));
        for (int i = 0; i < getChildCount(); i++) ((Slot) getChildAt(i)).box(slot, high);
        setMeasuredDimension(Math.round(WIDTH * k) + name - slot, all);   // half a name's overhang on each side
    }
    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = r - l, slot = belt[0].getMeasuredWidth(), gap = Math.round(6 * k), side = portal.getMeasuredWidth();   // side: the name may be wider than its slot
        int x = large ? (side - slot) / 2 : (w - 4 * slot - 3 * gap) / 2;
        for (Slot s : belt) { s.layout(x, 0, x + slot, s.getMeasuredHeight()); x += slot + gap; }
        ammo.layout(0, 0, side, portal.getMeasuredHeight()); portal.layout(w - side, 0, w, portal.getMeasuredHeight());
    }

    // One slot: frame, picture, number, and a name below if it has one
    private final class Slot extends View {
        private static final int EDGE = 7;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); private final RectF r = new RectF(); private final Runnable tap;
        private Bitmap art; private String name; private int count = -1, color; private boolean usable, down; private int boxW, boxH; private Shader inside;

        Slot(Context c, Runnable tap) { super(c); this.tap = tap; setFocusable(false); p.setTypeface(font); p.setFontFeatureSettings("lnum"); }   // digits as high as capitals

        void box(int w, int h) { if (w != boxW || h != boxH) { boxW = w; boxH = h; inside = new RadialGradient(w / 2f, h / 2f, Math.max(w, h) * .6f, 0xff1c1b1a, 0xff0a0909, Shader.TileMode.CLAMP); } }
        void set(String picture, int count, String name, boolean usable, int color) {
            art = picture == null ? null : picture(picture); this.count = count; this.name = name; this.usable = usable; this.color = color;
            setContentDescription(name); if (!usable) down = false; invalidate();
        }

        // On touch, not on release: in a fight a finger slips, and the potion should come at once
        @Override public boolean onTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) { if (usable && tap != null) { down = true; invalidate(); performClick(); } return true; }
            if ((a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) && down) { down = false; invalidate(); }
            return true;
        }
        @Override public boolean performClick() { super.performClick(); if (usable && tap != null) tap.run(); return true; }

        @Override protected void onDraw(Canvas c) {
            float x = (getWidth() - boxW) / 2f, edge = EDGE * k; c.save(); c.translate(x, 0);
            p.setShader(null); p.setColor(Color.BLACK); c.drawRect(-2 * k, -2 * k, boxW + 2 * k, boxH + 2 * k, p);
            p.setColor(0xff8f713e); c.drawRect(0, 0, boxW, edge, p); p.setColor(0xff7b6033); c.drawRect(0, 0, edge, boxH, p);
            p.setColor(0xff6a5029); c.drawRect(boxW - edge, edge, boxW, boxH, p); p.setColor(0xff5b4422); c.drawRect(edge, boxH - edge, boxW, boxH, p);
            p.setColor(Color.BLACK); c.drawRect(edge, edge, boxW - edge, boxH - edge, p);
            p.setShader(inside); c.drawRect(edge + 2 * k, edge + 2 * k, boxW - edge - 2 * k, boxH - edge - 2 * k, p); p.setShader(null);
            if (art != null) {
                float size = down ? .92f : 1, w = boxW * .37f * size, h = boxH * .42f * size; r.set(boxW / 2f - w, boxH / 2f - h, boxW / 2f + w, boxH / 2f + h);   // a quiver is tall and thin
                Matrix m = new Matrix(); m.setRectToRect(new RectF(0, 0, art.getWidth(), art.getHeight()), r, Matrix.ScaleToFit.CENTER);
                if (usable) c.drawBitmap(art, m, p);
                else { android.graphics.ColorMatrix grey = new android.graphics.ColorMatrix(); grey.setSaturation(0); android.graphics.ColorMatrix dark = new android.graphics.ColorMatrix(); dark.setScale(.45f, .45f, .45f, 1); grey.postConcat(dark);
                    p.setColorFilter(new android.graphics.ColorMatrixColorFilter(grey)); c.drawBitmap(art, m, p); p.setColorFilter(null); }
            }
            if (down) { p.setColor(0x2effe296); c.drawRect(edge + 3 * k, edge + 3 * k, boxW - edge - 3 * k, boxH - edge - 3 * k, p); }
            p.setShadowLayer(4 * k, 0, 2 * k, Color.BLACK);
            if (count >= 0) { p.setTextAlign(Paint.Align.RIGHT); p.setTextSize(44 * k); p.setColor(color); c.drawText(Integer.toString(count), boxW - 17 * k, boxH - 19 * k, p); }
            if (name != null) {
                p.setTextAlign(Paint.Align.CENTER); p.setTextSize(31 * k); float wide = p.measureText(name), room = getWidth() - 2 * k; if (wide > room) p.setTextSize(31 * k * room / wide);
                p.setColor(color == WARNING ? WARNING : NAME); c.drawText(name, boxW / 2f, boxH + 34 * k, p);
            }
            p.clearShadowLayer(); c.restore();
        }
    }
}
