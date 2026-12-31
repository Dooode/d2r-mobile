package com.xiaoboluo.d2r;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import java.io.File;
import java.util.Random;

// A gate in a stone wall with light behind it. It opens while the app copies or builds game files and while the game starts, and at the end the light fills
// the screen. With an import pack it is the game's own gate, in ten pictures made from the player's files (dm/android/tools/gen_gate_pics.py). Before there is
// a pack, and as the small gate over a page of text, it is drawn here, like the title: nothing of the game's art is in the app (docs/fork/drafts/loading-v1.html)
final class GateView extends View {
    private static final float W = 190, H = 470;   // half the width of the opening, and its height
    private static final int FLAKES = 70;
    static final int PICTURES = 10;                // gate0.png is closed, gate9.png wide open
    private static final RectF FULL = new RectF(0, 0, 1920, 1080);
    private static final int[] STEPS = { 0xff262423, 0xff201e1d, 0xff1a1918, 0xff141312 };
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), light = new Paint(); private final Path arch = new Path(), ring = new Path(), leaf = new Path(), cloak = new Path(), folds = new Path();
    private final Matrix m = new Matrix(); private final float[] x = new float[FLAKES], y = new float[FLAKES], speed = new float[FLAKES], size = new float[FLAKES], swing = new float[FLAKES];
    private final Random random = new Random(5); private Bitmap wall; private boolean above, words, moving; private float open, goal, flood; private long last;
    private File art; private File[] places = {}; private final Bitmap[] pictures = new Bitmap[PICTURES]; private final boolean[] asked = new boolean[PICTURES]; private final Paint over = new Paint(Paint.FILTER_BITMAP_FLAG);   // art: the folder of the pictures, null = drawn

    GateView(Context c) {
        super(c); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); light.setBlendMode(BlendMode.PLUS);
        ring.moveTo(-W, H); ring.lineTo(-W, 190); ring.cubicTo(-W, 70, -90, 24, 0, 0); ring.cubicTo(90, 24, W, 70, W, 190); ring.lineTo(W, H); arch.set(ring); arch.close();
        // Someone in a cloak, from behind
        cloak.moveTo(0, 0); cloak.cubicTo(13, 1, 20, 12, 20, 25); cloak.cubicTo(21, 34, 18, 39, 21, 44); cloak.cubicTo(36, 50, 38, 66, 40, 88); cloak.cubicTo(43, 118, 41, 142, 45, 164); cloak.cubicTo(20, 173, -20, 173, -45, 164);
        cloak.cubicTo(-41, 142, -43, 118, -40, 88); cloak.cubicTo(-38, 66, -36, 50, -21, 44); cloak.cubicTo(-18, 39, -21, 34, -20, 25); cloak.cubicTo(-20, 12, -13, 1, 0, 0); cloak.close();
        for (float at : new float[] { -16, 0, 15 }) { folds.moveTo(at * .5f, 52); folds.quadTo(at, 110, at * 1.5f, 166); }
        for (int i = 0; i < FLAKES; i++) { x[i] = random.nextFloat(); y[i] = random.nextFloat(); speed[i] = .02f + random.nextFloat() * .05f; size[i] = 1.2f + random.nextFloat() * 3; swing[i] = random.nextFloat() * 6.3f; }
    }
    // Where the pictures may be. They stay the ones that are shown, as long as they can be read
    void setPictures(File... places) { this.places = places; if (art == null) choose(null); }
    private void choose(File gone) {
        art = null; drop(0, -1); invalidate();
        for (int i = 0; i < places.length; i++) {
            if (places[i] == null || !new File(places[i], "gate" + (PICTURES - 1) + ".png").isFile()) continue;
            if (places[i].equals(gone)) places[i] = null; else { art = places[i]; return; }
        }
    }
    void setAbove(boolean above) { if (this.above != above) { this.above = above; wall = null; invalidate(); } }   // above = small, in the upper half: a page of text is under it
    void setWords(boolean words) { if (this.words != words) { this.words = words; invalidate(); } }                 // words = text over the lower edge, which gets darker for it
    void setOpen(double f) { goal = (float) Math.max(0, Math.min(1, f)); if (!moving || !ValueAnimator.areAnimatorsEnabled()) { float v = Math.round(goal * 500) / 500f; if (v == open) return; open = v; } invalidate(); }
    // moving = the leaves follow smoothly and there is dust in the light. Otherwise it is only drawn when something changes
    void setMoving(boolean moving) { if (this.moving != moving) { this.moving = moving; last = 0; invalidate(); } }
    void setFlood(float f) { if (flood != f) { flood = f; invalidate(); } }   // the light comes through and fills the screen
    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { wall = null; }
    @Override protected void onVisibilityChanged(View v, int visibility) { super.onVisibilityChanged(v, visibility); last = 0; if (visibility == VISIBLE) invalidate(); }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight(); if (w == 0 || h == 0) return;
        boolean live = moving && ValueAnimator.areAnimatorsEnabled(); long now = SystemClock.uptimeMillis(); float dt = last == 0 ? 0 : Math.min(.1f, (now - last) / 1000f); last = now;
        if (live) open += (goal - open) * (1 - (float) Math.exp(-3 * dt));
        if (art != null && !above) { picture(c, w, h, live, dt); if (live && isShown()) postInvalidateDelayed(33); return; }
        float o = open, k = Math.max(w / 1920f, h / 1080f), near = above ? 1 : 1.005f + .045f * o;   // very slowly towards the light
        if (wall == null) wall = wall(w, h, Math.min(w / 1920f, h / 1080f));
        c.save(); c.translate(w / 2f, h / 2f); c.scale(near, near); c.translate(-w / 2f, -h / 2f); c.drawBitmap(wall, 0, 0, null);
        c.translate(w / 2f, h / 2f); c.scale(k, k); c.translate(-960, -540);   // from here on in the units of the draft, 1920 x 1080
        if (above) { glow(c, 960, 300, 700, 420, 0xff781e, .5f * o); c.translate(960, 58); c.scale(.96f, .96f); }
        else { glow(c, 960, 560, 900, 640, 0xff781e, .5f * o); glow(c, 960, 640, 560, 520, 0xffaa46, .42f * o); c.translate(960, 120); c.scale(1.62f, 1.62f); }
        gate(c, o); c.restore();
        c.save(); c.translate(w / 2f, h / 2f); c.scale(k, k); c.translate(-960, -540);
        if (live && !above) dust(c, 0, o, dt);
        m.setScale(1440, 864); m.postTranslate(922, 486); RadialGradient edge = new RadialGradient(0, 0, 1, new int[] { 0, 0, 0xb8000000 }, new float[] { 0, .55f, 1 }, Shader.TileMode.CLAMP); edge.setLocalMatrix(m);
        fill(c, edge, 0, 255); front(c, 979);
        c.restore();
        if (live && isShown()) postInvalidateDelayed(33);
    }
    // Darker behind the words, and the light that fills the screen at the end. x: where the light is
    private void front(Canvas c, float x) {
        if (words) fill(c, new LinearGradient(0, 850, 0, 1010, 0x00000000, 0xd6000000, Shader.TileMode.CLAMP), 850, 255);
        if (flood > 0) { m.setScale(1152, 972); m.postTranslate(x, 454); RadialGradient all = new RadialGradient(0, 0, 1, new int[] { 0xfffffbe8, 0xf0ffd678, 0xc0be5a0a }, new float[] { 0, .45f, 1 }, Shader.TileMode.CLAMP); all.setLocalMatrix(m); fill(c, all, 0, Math.round(255 * Math.min(1, flood))); }
    }

    // ---- The game's pictures: one fades into the next. Three of the ten are in memory at a time ----
    private static final float LIGHT_X = 1075, LIGHT_Y = 454;
    private void picture(Canvas c, int w, int h, boolean live, float dt) {
        float o = open, k = Math.max(w / 1920f, h / 1080f), near = 1.005f + .045f * o, at = o * (PICTURES - 1); int one = Math.min(PICTURES - 2, (int) at);
        drop(one, one + 2); for (int i = one; i < Math.min(PICTURES, one + 3); i++) read(i);
        c.drawColor(0xff000000); c.save(); c.translate(w / 2f, h / 2f); c.scale(k, k); c.translate(-960, -540);
        c.save(); c.translate(LIGHT_X, LIGHT_Y); c.scale(near, near); c.translate(-LIGHT_X, -LIGHT_Y);   // very slowly towards the light
        if (pictures[one] != null) { over.setAlpha(255); c.drawBitmap(pictures[one], null, FULL, over); }
        if (pictures[one + 1] != null) { over.setAlpha(pictures[one] == null ? 255 : Math.round(255 * (at - one))); c.drawBitmap(pictures[one + 1], null, FULL, over); }
        c.restore(); if (live) dust(c, LIGHT_X - 979, o, dt); front(c, LIGHT_X); c.restore();
    }
    private void read(int i) {
        if (asked[i]) return; asked[i] = true; File from = art;
        new Thread(() -> { Bitmap b = BitmapFactory.decodeFile(new File(from, "gate" + i + ".png").getPath()); post(() -> {
            if (!from.equals(art) || !asked[i]) return;
            if (b == null) { Log.w("dm", "gate picture " + i + " can't be read in " + from); choose(from); } else { pictures[i] = b; invalidate(); } }); }, "gate").start();
    }
    private void drop(int from, int to) { for (int i = 0; i < PICTURES; i++) if (i < from || i > to) { pictures[i] = null; asked[i] = false; } }

    private void fill(Canvas c, Shader s, float from, int alpha) { p.setStyle(Paint.Style.FILL); p.setColor(0xff000000); p.setAlpha(alpha); p.setShader(s); c.drawRect(-960, from, 2880, 1620, p); p.setShader(null); p.setAlpha(255); }

    // The part that never changes: blocks of stone
    private Bitmap wall(int w, int h, float k) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); Drawable d = new LaunchLook(getContext(), k, false).wall(); d.setBounds(0, 0, w, h); d.draw(c);
        float all = Math.max(w / 1920f, h / 1080f); c.translate(w / 2f, h / 2f); c.scale(all, all); if (above) c.scale(.62f, .62f); c.translate(-960, -540); Paint q = new Paint();
        for (int r = above ? -4 : 0; r < (above ? 18 : 14); r++) {
            float top = r * 82 - 20; q.setColor(0x6b000000); c.drawRect(-1400, top, 3400, top + 3, q); q.setColor(0x08bec8d7); c.drawRect(-1400, top + 3, 3400, top + 5, q);
            for (int i = above ? -5 : 0; i < (above ? 18 : 13); i++) {
                float left = i * 164 + (r & 1) * 82 + Math.floorMod(r * 37 + i * 53, 26) - 60; q.setColor(0x66000000); c.drawRect(left, top, left + 3, top + 82, q);
                q.setColor(Math.round(Math.floorMod(r * 7 + i * 13, 5) * .011f * 255) << 24 | 0x96a0af); c.drawRect(left + 4, top + 4, left + 160, top + 82, q);
            }
        }
        return b;
    }

    private void gate(Canvas c, float o) {
        for (int i = 3; i >= 0; i--) { p.setStyle(Paint.Style.FILL); p.setColor(STEPS[i]); float rx = 262 + i * 44, ry = 24 + i * 8, at = H + 4 + i * 13; c.drawOval(-rx, at - ry, rx, at + ry, p); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); p.setColor(0xb3000000); c.drawOval(-rx, at - ry, rx, at + ry, p); }
        // Two rows of stone around the opening
        Shader stone = new LinearGradient(0, 0, 0, H, 0xff2c2b2b, 0xff1b1a19, Shader.TileMode.CLAMP); p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(86); p.setColor(0xff0a0a0a); c.drawPath(ring, p); p.setStrokeWidth(78); p.setShader(stone); c.drawPath(ring, p); p.setShader(null);
        p.setStrokeWidth(40); p.setColor(0xff0f0e0d); c.drawPath(ring, p); p.setStrokeWidth(34); p.setShader(stone); c.drawPath(ring, p); p.setShader(null);
        p.setPathEffect(new DashPathEffect(new float[] { 3, 57 }, 0)); p.setStrokeWidth(78); p.setColor(0x8c000000); c.drawPath(ring, p); p.setPathEffect(null);
        p.setStrokeWidth(3); p.setColor(0xffbe6e | Math.round(255 * (.12f + .5f * o)) << 24); c.drawPath(ring, p); p.setStyle(Paint.Style.FILL);
        c.save(); c.clipPath(arch); c.drawColor(0xff050403);
        glow(c, 0, 330, 420, 460, 0xff9632, 1.1f * o); glow(c, 0, 330, 260, 360, 0xffe196, o); glow(c, 0, 350, 150, 300, 0xffffeb, o);
        double turn = Math.toRadians(3 + 76 * o); float reach = W * (float) Math.cos(turn), back = 46 * (float) Math.sin(turn);
        leaf(c, -1, reach, back, o); leaf(c, 1, reach, back, o); c.restore();
        // Light on the steps, first in front of the gap
        glow(c, 0, H + 24, 340 * (.3f + o), 58, 0xffaa50, .8f * o);
        float gap = W - reach; leaf.rewind(); leaf.moveTo(-gap, H); leaf.lineTo(gap, H); leaf.lineTo(gap * 1.7f, H + 84); leaf.lineTo(-gap * 1.7f, H + 84); leaf.close();
        light.setShader(new LinearGradient(0, H, 0, H + 84, 0xffffcd82, 0x00ff963c, Shader.TileMode.CLAMP)); light.setAlpha(Math.round(255 * .55f * o)); c.drawPath(leaf, light);
        glow(c, 0, 250, 300, 330, 0xffaa50, .22f * o);
        c.save(); c.translate(-52, H - 118); c.scale(.84f, .84f);
        p.setColor(0xff000000); p.setShader(new LinearGradient(-45, 0, 45, 0, new int[] { 0xff0b0908, 0xff171210, 0xff000000 | Math.round(40 + 150 * o) << 16 | Math.round(28 + 84 * o) << 8 | Math.round(20 + 30 * o) }, new float[] { 0, .6f, 1 }, Shader.TileMode.CLAMP)); c.drawPath(cloak, p); p.setShader(null);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); p.setColor(0x80000000); c.drawPath(folds, p); p.setStyle(Paint.Style.FILL); c.restore();
    }
    // One leaf, turned inwards: its free edge comes closer to the hinge and gets shorter
    private void leaf(Canvas c, int side, float reach, float back, float o) {
        float hinge = side * W, free = hinge - side * reach;
        leaf.rewind(); leaf.moveTo(hinge, 0); leaf.lineTo(free, back); leaf.lineTo(free, H - back * .6f); leaf.lineTo(hinge, H); leaf.close();
        p.setColor(0xff000000); p.setShader(new LinearGradient(hinge, 0, free, 0, 0xff2b2119, 0xff17110c, Shader.TileMode.CLAMP)); c.drawPath(leaf, p); p.setShader(null);
        c.save(); c.clipPath(leaf); p.setStrokeWidth(3); p.setColor(0xff090706);
        for (int i = 1; i < 6; i++) { float at = hinge - side * reach * i / 6; c.drawLine(at, 0, at, H, p); }
        for (float at : new float[] { 130, 280, 420 }) {   // iron bands with nails
            float a = back * (1 - at / H * 1.6f); p.setColor(0xff26241f); p.setStrokeWidth(18); c.drawLine(hinge, at, free, at + a, p);
            p.setColor(0xff57534b); for (int i = 0; i < 5; i++) { float u = (i + .5f) / 5; c.drawCircle(hinge - side * reach * u, at + a * u, 4, p); }
        }
        c.restore(); p.setStrokeWidth(3); p.setColor(0xffcd78 | Math.round(255 * (.12f + .8f * o)) << 24); c.drawLine(free, back, free, H - back * .6f, p);
    }
    // Few and slow, only where the light is
    private void dust(Canvas c, float aside, float o, float dt) {
        light.setShader(null);
        for (int i = 0; i < FLAKES; i++) {
            y[i] -= speed[i] * dt; swing[i] += dt; if (y[i] < 0) { y[i] = 1; x[i] = random.nextFloat(); }
            float at = 520 + x[i] * 840 + (float) Math.sin(swing[i]) * 18, high = 120 + y[i] * 880, near = 1 - (float) Math.hypot((at - 980) / 600, (high - 540) / 660);
            if (near > 0) { light.setColor(0xffffcd78); light.setAlpha(Math.round(255 * near * o * .8f)); c.drawCircle(at + aside, high, size[i], light); }
        }
    }
    private void glow(Canvas c, float x, float y, float rx, float ry, int color, float strength) {
        if (strength <= 0) return;
        RadialGradient g = new RadialGradient(0, 0, 1, 0xff000000 | color, color & 0xffffff, Shader.TileMode.CLAMP); m.setScale(rx, ry); m.postTranslate(x, y); g.setLocalMatrix(m);
        light.setColor(0xff000000); light.setAlpha(Math.round(255 * Math.min(1, strength))); light.setShader(g); c.drawRect(x - rx, y - ry, x + rx, y + ry, light);
    }
}
