package com.xiaoboluo.d2r;

import android.animation.ValueAnimator;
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
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

// The row under the second screen's map: ammunition, the four belt slots, town portal. The numbers come from dm/host/dm_companion_row.h.
// The slots keep their place whatever is in them, so a thumb finds them without looking. Only a character without any ranged weapon has another layout:
// no ammunition slot, everything else larger. The portal stays at the right edge in both.
// Sizes are for a screen 1080 high; k scales them.
final class CompanionRow extends ViewGroup {
    interface Taps { void drink(int column); void portal(); }

    static final int NUMBERS = 18, KIND = 8, LEVEL = 16, EXP = 17;   // what nativeRow() fills in, see dm/android/companion_android.c. KIND: of ammunition, 0 = no ranged weapon
    private static final int LIFE = 13, MANA = 14, DEAD = 15;        // the column that helps against low life or mana, 1 to 4
    private static final int WIDTH = 1196, LOW = 20, LABEL = 0xfffff6e3, NAME = 0xffc7b377, WARNING = 0xffffa800, DIM = 0xff6b6456, RED = 0xffff3c28, BLUE = 0xff4a8cff;
    private static final float COUNT = 72, WORDS = 36;               // text sizes
    // How large a picture gets in a slot of 184: never more than MOST times the game's own, so a minor potion stays smaller than a super one, and a quiver or tome never higher than TALL.
    // TIMES: how much larger the files are than the game's own pictures, from dm/android/tools/sharpen/sharpen.py
    private static final float TIMES = 4, MOST = 2.5f, TALL = 128;
    private static final String[] AMMO = { "", "aqv", "cqv", "jav", "tkf", "tax", "opl" };   // one of the game's items for each kind
    private static final int[] AMMO_NAME = { 0, R.string.dmCompanionArrows, R.string.dmCompanionBolts, R.string.dmCompanionJavelins, R.string.dmCompanionKnives, R.string.dmCompanionAxes, R.string.dmCompanionPotions },
        AMMO_NONE = { 0, R.string.dmCompanionNoArrows, R.string.dmCompanionNoBolts, R.string.dmCompanionNoJavelins, R.string.dmCompanionNoKnives, R.string.dmCompanionNoAxes, R.string.dmCompanionNoPotions };

    private final Slot ammo, portal; private final Slot[] belt = new Slot[4]; private final float k; private final Typeface font; private final File pictures; private final Map<String, Bitmap> read = new HashMap<>();
    private final Resources words; private int[] shown; private boolean large; private float light = 1;

    CompanionRow(Context c, Resources words, float k, Taps taps) {   // words: resources in the language of the app
        super(c); this.words = words; this.k = k; pictures = new File(c.getFilesDir(), "dm/overlay/itemart"); font = Typeface.create(c.getResources().getFont(R.font.launch), Typeface.BOLD);
        addView(ammo = new Slot(c, 3, null));
        for (int i = 0; i < 4; i++) { int column = i; addView(belt[i] = new Slot(c, 1, () -> taps.drink(column))); }
        addView(portal = new Slot(c, 2, taps::portal));
        setMotionEventSplittingEnabled(true); setClipChildren(false); show(new int[NUMBERS]);
    }

    // Distance from the lower edge of the map to the lower edge of the screen
    float below() { return large ? 312 : 288; }

    // True: the layout changed
    boolean show(int[] n) {
        n = n.clone(); n[LEVEL] = n[EXP] = 0;   // not in this row, and they change all the time
        if (Arrays.equals(shown, n)) return false;
        boolean was = large, first = shown == null, alive = n[DEAD] == 0; shown = n; large = n[KIND] == 0;
        for (int i = 0; i < 4; i++) belt[i].set(n[i] == 0 ? null : code(n[i]), n[i] == 0 ? -1 : n[4 + i], null, n[i] != 0 && alive, alive ? LABEL : DIM, i + 1 == n[LIFE] ? RED : i + 1 == n[MANA] ? BLUE : 0);
        int kind = Math.min(n[KIND], AMMO.length - 1), left = n[9]; ammo.setVisibility(kind == 0 ? GONE : VISIBLE);
        if (kind != 0) { String name = words.getString(left == 0 ? AMMO_NONE[kind] : AMMO_NAME[kind]); ammo.set(AMMO[kind], left, name, left != 0 && alive, !alive ? DIM : left < LOW ? WARNING : LABEL, 0); }
        boolean free = n[12] != 0, can = free || n[11] > 0;
        portal.set(!free && n[10] == 0 && n[11] > 0 ? "tsc" : "tbk", free ? -1 : n[11], words.getString(can ? R.string.dmCompanionPortal : R.string.dmCompanionNoScrolls), can && alive, !alive ? DIM : can ? LABEL : WARNING, 0);
        if (was != large) requestLayout();
        return first || was != large;
    }
    // Outside a game only the empty slots are left, and the darkness over them (LightsOut.java)
    void light(float v) { if (light != v) { light = v; for (int i = 0; i < getChildCount(); i++) getChildAt(i).invalidate(); } }

    // The numbers once more, small, for the whole-screen map: to look at, not to tap. Drawn upwards from the place the canvas is at
    private final Paint small = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); private final RectF spot = new RectF();
    void glance(Canvas c, float strength) {
        List<Slot> list = new ArrayList<>(); if (ammo.getVisibility() == VISIBLE) list.add(ammo); for (Slot s : belt) if (s.art != null) list.add(s); if (portal.count >= 0) list.add(portal);
        if (list.isEmpty()) return;
        int all = Math.round(255 * strength); float high = 82 * k, x = 16 * k; small.setTypeface(font); small.setFontFeatureSettings("lnum"); small.setTextSize(44 * k); small.setTextAlign(Paint.Align.LEFT);
        for (Slot s : list) x += 72 * k + small.measureText(Integer.toString(s.count));
        small.setStyle(Paint.Style.FILL); small.setColor(0xff060505); small.setAlpha(all * 3 / 4); c.drawRect(0, -high, x, 0, small);
        small.setStyle(Paint.Style.STROKE); small.setStrokeWidth(2 * k); small.setColor(0xff4b4230); small.setAlpha(all); c.drawRect(0, -high, x, 0, small); small.setStyle(Paint.Style.FILL);
        x = 16 * k;
        for (Slot s : list) {
            String n = Integer.toString(s.count); float wide = 72 * k + small.measureText(n);
            if (s.glow != 0) {   // needed now, as in the row
                small.setColor(s.glow); small.setAlpha(all * 2 / 5); c.drawRect(x - 9 * k, -high + 6 * k, x + wide - 11 * k, -6 * k, small);
                small.setStyle(Paint.Style.STROKE); small.setStrokeWidth(4 * k); small.setAlpha(all); c.drawRect(x - 9 * k, -high + 6 * k, x + wide - 11 * k, -6 * k, small); small.setStyle(Paint.Style.FILL);
            }
            if (s.art != null) { Matrix m = new Matrix(); spot.set(x, -high + 12 * k, x + 44 * k, -12 * k); m.setRectToRect(new RectF(0, 0, s.art.getWidth(), s.art.getHeight()), spot, Matrix.ScaleToFit.CENTER); small.setColor(0xff000000); small.setAlpha(all); c.drawBitmap(s.art, m, small); }
            small.setColor(s.color); small.setAlpha(all); c.drawText(n, x + 50 * k, -high / 2 + 16 * k, small); x += wide;
        }
    }
    // The game's own pictures, one for each of its item codes, from the import pack (dm/android/tools/gen_item_pics.py). null when there is none
    private Bitmap picture(String code) {
        if (!read.containsKey(code)) read.put(code, BitmapFactory.decodeFile(new File(pictures, code + ".png").getPath()));
        return read.get(code);
    }
    private static String code(int v) { return new String(new char[] { (char) (v & 255), (char) (v >> 8 & 255), (char) (v >> 16 & 255) }); }

    @Override protected void onMeasure(int w, int h) {
        float u = large ? 234 : 195; int slot = Math.round((u - 11) * k), name = Math.round((u + 24) * k), high = Math.round(u * .944f * k), all = high + Math.round(50 * k);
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

    // One slot: frame, picture, number, and a name below if it has one. glow: the light around the potion that is needed now
    private final class Slot extends View {
        private static final int EDGE = 7, FLASH_MS = 420, NEXT_MS = 240, GLOW_MS = 1300;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); private final RectF r = new RectF(); private final Runnable tap; private final int digits;   // digits: the number's room. Fixed, so the picture stands still while the number changes
        private String code; private Bitmap art; private String name; private int count = -1, color, glow; private boolean usable, down; private int boxW, boxH; private float number; private Shader inside, flash, warn; private int warnColor;
        private long tapped = -10000, moved = -10000;   // when it was touched, and when the next potion came up

        Slot(Context c, int digits, Runnable tap) { super(c); this.digits = digits; this.tap = tap; setFocusable(false); p.setTypeface(font); p.setFontFeatureSettings("lnum"); }   // digits as high as capitals

        void box(int w, int h) {
            if (w == boxW && h == boxH) return;
            boxW = w; boxH = h; warn = null; p.setTextSize(COUNT * k); number = w - 15 * k - digits * p.measureText("0");   // its left edge
            inside = new RadialGradient(w / 2f, h / 2f, Math.max(w, h) * .6f, 0xff1c1b1a, 0xff0a0909, Shader.TileMode.CLAMP); flash = new RadialGradient(w / 2f, h / 2f, w * .5f, 0xa0ffe296, 0x00ffe296, Shader.TileMode.CLAMP);
        }
        void set(String code, int count, String name, boolean usable, int color, int glow) {
            if (Objects.equals(this.code, code) && this.count == count && Objects.equals(this.name, name) && this.usable == usable && this.color == color && this.glow == glow) return;
            if (count < this.count && count > 0) moved = SystemClock.uptimeMillis();
            this.code = code; art = code == null ? null : picture(code); this.count = count; this.name = name; this.usable = usable; this.color = color; this.glow = glow;
            setContentDescription(name); if (!usable) down = false; invalidate();
        }

        // On touch, not on release: in a fight a finger slips, and the potion should come at once
        @Override public boolean onTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) { if (usable && tap != null) { down = true; tapped = SystemClock.uptimeMillis(); invalidate(); performClick(); } return true; }
            if ((a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) && down) { down = false; invalidate(); }
            return true;
        }
        @Override public boolean performClick() { super.performClick(); if (usable && tap != null) tap.run(); return true; }

        @Override protected void onDraw(Canvas c) {
            boolean still = !ValueAnimator.areAnimatorsEnabled(); long now = SystemClock.uptimeMillis(); int seen = Math.round(255 * light);
            float x = (getWidth() - boxW) / 2f, edge = EDGE * k; c.save(); c.translate(x, 0);
            p.setShader(null); p.setColor(Color.BLACK); c.drawRect(-2 * k, -2 * k, boxW + 2 * k, boxH + 2 * k, p);
            p.setColor(0xff8f713e); c.drawRect(0, 0, boxW, edge, p); p.setColor(0xff7b6033); c.drawRect(0, 0, edge, boxH, p);
            p.setColor(0xff6a5029); c.drawRect(boxW - edge, edge, boxW, boxH, p); p.setColor(0xff5b4422); c.drawRect(edge, boxH - edge, boxW, boxH, p);
            p.setColor(Color.BLACK); c.drawRect(edge, edge, boxW - edge, boxH - edge, p);
            p.setShader(inside); c.drawRect(edge + 2 * k, edge + 2 * k, boxW - edge - 2 * k, boxH - edge - 2 * k, p); p.setShader(null);
            if (seen == 0) { c.restore(); return; }
            float beat = still ? 1 : .7f + .3f * (float) Math.cos(now % GLOW_MS * 2 * Math.PI / GLOW_MS);
            if (glow != 0) {   // the frame in that colour, and light from it into the slot
                if (warn == null || warnColor != glow) { warnColor = glow; warn = new RadialGradient(boxW / 2f, boxH / 2f, boxW * .62f, new int[] { glow & 0xffffff, glow & 0xffffff | 0x20000000, glow & 0xffffff | 0xb0000000 }, new float[] { .35f, .62f, 1 }, Shader.TileMode.CLAMP); }
                p.setColor(Color.BLACK); p.setAlpha(Math.round(seen * beat)); p.setShader(warn); c.drawRect(edge, edge, boxW - edge, boxH - edge, p); p.setShader(null);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(edge); p.setColor(glow); p.setAlpha(Math.round(seen * beat)); c.drawRect(edge / 2, edge / 2, boxW - edge / 2, boxH - edge / 2, p); p.setStyle(Paint.Style.FILL);
            }
            float came = still ? 1 : Math.min(1, (now - moved) / (float) NEXT_MS), ease = 1 - (1 - came) * (1 - came) * (1 - came);
            if (art != null) {
                float slot = boxW / 184f, half = Math.min(Math.min(boxW * .74f / art.getWidth(), TALL * slot / art.getHeight()), MOST / TIMES * slot) / 2, w = half * art.getWidth(), h = half * art.getHeight();
                float x0 = boxW / 2f; if (count >= 0) x0 -= Math.max(0, Math.min(x0 + w - number, x0 - w - edge - 10 * k));   // to the left, out of the number's way, as far as the frame allows
                float size = (down ? .92f : 1) * (.86f + .14f * ease), y = boxH / 2f + 40 * k * (1 - ease); w *= size; h *= size; r.set(x0 - w, y - h, x0 + w, y + h);
                Matrix m = new Matrix(); m.setRectToRect(new RectF(0, 0, art.getWidth(), art.getHeight()), r, Matrix.ScaleToFit.CENTER);
                p.setColor(Color.BLACK); p.setAlpha(Math.round(seen * (.2f + .8f * ease)));
                c.save(); c.clipRect(edge, edge, boxW - edge, boxH - edge);
                if (usable) c.drawBitmap(art, m, p);
                else { android.graphics.ColorMatrix grey = new android.graphics.ColorMatrix(); grey.setSaturation(0); android.graphics.ColorMatrix dim = new android.graphics.ColorMatrix(); dim.setScale(.45f, .45f, .45f, 1); grey.postConcat(dim);
                    p.setColorFilter(new android.graphics.ColorMatrixColorFilter(grey)); c.drawBitmap(art, m, p); p.setColorFilter(null); }
                c.restore();
            }
            float lit = still ? 1 : (now - tapped) / (float) FLASH_MS;
            if (down) { p.setColor(0x2effe296); c.drawRect(edge + 3 * k, edge + 3 * k, boxW - edge - 3 * k, boxH - edge - 3 * k, p); }
            if (lit < 1) { p.setColor(Color.BLACK); p.setAlpha(Math.round(255 * (1 - lit))); p.setShader(flash); c.drawRect(edge, edge, boxW - edge, boxH - edge, p); p.setShader(null); }
            p.setShadowLayer(4 * k, 0, 2 * k, Color.BLACK);
            if (count >= 0) { p.setTextAlign(Paint.Align.RIGHT); p.setTextSize(COUNT * k * (1.35f - .35f * ease)); p.setColor(color); p.setAlpha(seen); c.drawText(Integer.toString(count), boxW - 15 * k, boxH - 19 * k, p); }
            if (name != null) {
                p.setTextAlign(Paint.Align.CENTER); p.setTextSize(WORDS * k); float wide = p.measureText(name), room = getWidth() - 2 * k; if (wide > room) p.setTextSize(WORDS * k * room / wide);
                p.setColor(color == LABEL ? NAME : color); p.setAlpha(seen); c.drawText(name, boxW / 2f, boxH + 40 * k, p);
            }
            p.clearShadowLayer(); c.restore();
            if (!still && (lit < 1 || came < 1)) postInvalidateOnAnimation(); else if (!still && glow != 0) postInvalidateDelayed(40);
        }
    }
}
