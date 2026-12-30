package com.xiaoboluo.d2r;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;
import java.util.Random;

// The title on dark stone, white and grey as on Diablo II's own site, with ash in the air. The letters are drawn for this app (tools/gen_title.py), and
// nothing here is the game's art. Title and stone are painted once, only the ash moves.
// It stands still when animations are off in Android's settings
final class LogoView extends View {
    private static final int FLAKES = 60;
    private final float[] x = new float[FLAKES], y = new float[FLAKES], speed = new float[FLAKES], size = new float[FLAKES], swing = new float[FLAKES];
    private final Random random = new Random(3); private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Bitmap still; private boolean above, moving; private long last;

    LogoView(Context c) {
        super(c);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        for (int i = 0; i < FLAKES; i++) { x[i] = random.nextFloat() * 1920; y[i] = random.nextFloat() * 1080; speed[i] = 12 + random.nextFloat() * 40; size[i] = 1 + random.nextFloat() * 2.2f; swing[i] = random.nextFloat() * 6.3f; }
    }

    // above = the buttons are on this screen too, so the title moves up and gets smaller
    void setAbove(boolean above) { if (this.above != above) { this.above = above; still = null; invalidate(); } }
    void setMoving(boolean moving) { if (this.moving != moving) { this.moving = moving; last = 0; invalidate(); } }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { still = null; }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight(); if (w == 0 || h == 0) return;
        float k = Math.max(w / 1920f, h / 1080f);
        if (still == null) { still = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); title(new Canvas(still), w, h, Math.min(w / 1920f, h / 1080f)); }
        c.drawBitmap(still, 0, 0, null);
        long now = SystemClock.uptimeMillis(); float dt = last == 0 ? 0 : Math.min(.1f, (now - last) / 1000f); last = now;
        c.save(); c.translate(w / 2f, h / 2f); c.scale(k, k); c.translate(-960, -540);
        for (int i = 0; i < FLAKES; i++) {
            y[i] -= speed[i] * dt; swing[i] += 1.8f * dt;
            if (y[i] < 0) { y[i] = 1090; x[i] = random.nextFloat() * 1920; }
            paint.setColor(Math.round((40 + size[i] * 24) * Math.min(1, y[i] / 760)) << 24 | 0xc9ccd4);
            c.drawCircle(x[i] + (float) Math.sin(swing[i]) * 12, y[i], size[i], paint);
        }
        c.restore();
        if (moving && isShown() && ValueAnimator.areAnimatorsEnabled()) postInvalidateDelayed(33);
    }
    @Override protected void onVisibilityChanged(View v, int visibility) { super.onVisibilityChanged(v, visibility); last = 0; if (visibility == VISIBLE) invalidate(); }

    private void title(Canvas c, int w, int h, float k) {
        Drawable stone = new LaunchLook(getContext(), k, false).wall(); stone.setBounds(0, 0, w, h); stone.draw(c);
        c.translate(w / 2f, h / 2f); c.scale(k, k);
        glow(c, 620, -60, 900, 620, 0x3d5b6788, 1); glow(c, -300, 60, 1100, 480, 0x24606468, 1);
        if (above) { c.translate(0, -164); c.scale(.8f, .8f); }
        // A bitmap in the size of the screen, so that shadow and light can be made from the letters' outline
        float scale = k * (above ? .8f : 1); int tw = Math.round(1160 * scale), th = Math.round(1160 * .27f * scale); if (tw < 1 || th < 1) return;
        Bitmap letters = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888); Drawable d = getContext().getDrawable(R.drawable.launch_title); d.setBounds(0, 0, tw, th); d.draw(new Canvas(letters));
        c.scale(1 / scale, 1 / scale); float x = -tw / 2f, y = -190 * scale;
        light(c, letters, x, y + 7 * scale, 12 * scale, 0xff000000); light(c, letters, x, y, 46 * scale, 0x4dc4d0e6);
        c.drawBitmap(letters, x, y, null);
    }
    private static void light(Canvas c, Bitmap letters, float x, float y, float size, int color) {
        Paint p = new Paint(); p.setMaskFilter(new BlurMaskFilter(Math.max(1, size), BlurMaskFilter.Blur.NORMAL)); int[] at = new int[2];
        Bitmap soft = letters.extractAlpha(p, at); p.setMaskFilter(null); p.setColor(color); c.drawBitmap(soft, x + at[0], y + at[1], p);
    }
    private static void glow(Canvas c, float x, float y, float rx, float ry, int color, float end) {
        RadialGradient g = new RadialGradient(0, 0, 1, color, color & 0xffffff, Shader.TileMode.CLAMP); Matrix m = new Matrix(); m.setScale(rx * end, ry * end); m.postTranslate(x, y); g.setLocalMatrix(m);
        Paint p = new Paint(); p.setShader(g); c.drawPaint(p);
    }
}
