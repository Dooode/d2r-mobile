package com.xiaoboluo.d2r;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;

// A gate that opens while the game files are built, with light behind it. Drawn here, like the title: nothing of the game's art
final class GateView extends View {
    private static final float W = 190, H = 470, TOP = 190;   // half the width of the opening, its height, and where the arch begins (from the top)
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final Path arch = new Path(), leaf = new Path();
    private Bitmap wall; private boolean above; private float open;

    GateView(Context c) {
        super(c); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        arch.moveTo(-W, H); arch.lineTo(-W, TOP); arch.cubicTo(-W, 70, -90, 24, 0, 0); arch.cubicTo(90, 24, W, 70, W, TOP); arch.lineTo(W, H); arch.close();
    }
    void setAbove(boolean above) { if (this.above != above) { this.above = above; invalidate(); } }   // above = the text is on this screen too
    void setOpen(double f) { float v = Math.round(f * 500) / 500f; if (v != open) { open = v; invalidate(); } }
    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { wall = null; }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight(); if (w == 0 || h == 0) return;
        float k = Math.min(w / 1920f, h / 1080f);
        if (wall == null) { wall = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Drawable d = new LaunchLook(getContext(), k, false).wall(); d.setBounds(0, 0, w, h); d.draw(new Canvas(wall)); }
        c.drawBitmap(wall, 0, 0, null);
        c.translate(w / 2f, h / 2f); c.scale(k, k);
        if (above) c.translate(0, -500); else { c.scale(1.75f, 1.75f); c.translate(0, -H / 2); }
        float light = .2f + .8f * open;
        // Light on the wall and the floor in front
        glow(c, 0, H, 620, 0xffb060, .34f * light);
        // The frame: two rows of stone
        p.setStyle(Paint.Style.STROKE); p.setShader(null);
        p.setStrokeWidth(62); p.setColor(0xff0a0a0a); c.drawPath(arch, p);
        p.setStrokeWidth(54); p.setShader(new LinearGradient(0, 0, 0, H, 0xff5a5751, 0xff2b2926, Shader.TileMode.CLAMP)); c.drawPath(arch, p);
        p.setShader(null); p.setStrokeWidth(3); p.setColor(0xff7f7a70); c.drawPath(arch, p);
        p.setStyle(Paint.Style.FILL);
        c.save(); c.clipPath(arch);
        c.drawColor(0xff050403);
        glow(c, 0, H * .72f, 420, 0xffd9a0, light); glow(c, 0, H * .8f, 210, 0xfff4dc, light * .9f);
        double turn = Math.toRadians(4 + 74 * open); float reach = W * (float) Math.cos(turn), back = 46 * (float) Math.sin(turn);
        leaf(c, -1, reach, back); leaf(c, 1, reach, back);
        c.restore();
    }
    // One leaf, turned inwards: its free edge comes closer to the hinge and gets shorter
    private void leaf(Canvas c, int side, float reach, float back) {
        float hinge = side * W, free = hinge - side * reach;
        leaf.rewind(); leaf.moveTo(hinge, 0); leaf.lineTo(free, back); leaf.lineTo(free, H - back * .6f); leaf.lineTo(hinge, H); leaf.close();
        p.setShader(new LinearGradient(hinge, 0, free, 0, 0xff34302b, 0xff1b1917, Shader.TileMode.CLAMP)); c.drawPath(leaf, p); p.setShader(null);
        c.save(); c.clipPath(leaf); p.setStrokeWidth(3); p.setColor(0xff0c0b0a);
        for (int i = 1; i < 5; i++) { float x = hinge - side * reach * i / 5; c.drawLine(x, 0, x, H, p); }
        for (float y : new float[] {130, 280, 420}) {   // iron bands with nails
            float a = back * (1 - y / H * 1.6f); p.setColor(0xff45413b); p.setStrokeWidth(22); c.drawLine(hinge, y, free, y + a, p);
            p.setColor(0xff8a8477); for (int i = 0; i < 5; i++) { float t = (i + .5f) / 5; c.drawCircle(hinge - side * reach * t, y + a * t, 4.5f, p); }
        }
        c.restore();
        p.setStrokeWidth(4); p.setColor(0xffc79a5a); p.setAlpha(Math.round(90 + 150 * open)); c.drawLine(free, back, free, H - back * .6f, p); p.setAlpha(255);
    }
    private void glow(Canvas c, float x, float y, float r, int color, float strength) {
        p.setShader(new RadialGradient(x, y, r, Math.round(255 * Math.min(1, strength)) << 24 | color & 0xffffff, color & 0xffffff, Shader.TileMode.CLAMP)); p.setColor(0xff000000); c.drawCircle(x, y, r, p); p.setShader(null);
    }
}
