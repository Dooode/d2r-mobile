package com.xiaoboluo.d2r;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;
import java.util.Random;

// The glowing title with sparks above it. Drawn, because the app has no art of the game. Title and glow are painted once, only the sparks move.
// They stand still when animations are off in Android's settings
final class LogoView extends View {
    private static final int SPARKS = 90;
    private final float[] x = new float[SPARKS], y = new float[SPARKS], speed = new float[SPARKS], size = new float[SPARKS], swing = new float[SPARKS];
    private final Random random = new Random(3); private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Bitmap still; private boolean above, moving; private long last;

    LogoView(Context c) {
        super(c);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        for (int i = 0; i < SPARKS; i++) { x[i] = random.nextFloat() * 1920; y[i] = random.nextFloat() * 1080; speed[i] = 30 + random.nextFloat() * 96; size[i] = 1.2f + random.nextFloat() * 3.2f; swing[i] = random.nextFloat() * 6.3f; }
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
        for (int i = 0; i < SPARKS; i++) {
            y[i] -= speed[i] * dt; swing[i] += 1.8f * dt;
            if (y[i] < 0) { y[i] = 1090; x[i] = random.nextFloat() * 1920; }
            paint.setColor(Math.round(204 * Math.min(1, y[i] / 760)) << 24 | 0xff0028 | Math.min(255, 110 + Math.round(size[i] * 20)) << 8);
            c.drawCircle(x[i] + (float) Math.sin(swing[i]) * 12, y[i], size[i], paint);
        }
        c.restore();
        if (moving && isShown() && ValueAnimator.areAnimatorsEnabled()) postInvalidateDelayed(33);
    }
    @Override protected void onVisibilityChanged(View v, int visibility) { super.onVisibilityChanged(v, visibility); last = 0; if (visibility == VISIBLE) invalidate(); }

    private void title(Canvas c, int w, int h, float k) {
        c.drawColor(0xff000000);
        c.translate(w / 2f, h / 2f); c.scale(k, k);
        glow(c, 0, 130, 760, 300, 0x66be3205, .75f); glow(c, 0, 670, 1500, 620, 0x808c1804, .7f);
        if (above) { c.translate(0, -164); c.scale(.8f, .8f); }
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD)); p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(170); p.setLetterSpacing(.05f); p.setColor(0xa6ff5a0a); p.setMaskFilter(new BlurMaskFilter(34, BlurMaskFilter.Blur.NORMAL)); c.drawText("DIABLO 2", 0, -20, p); c.drawText("DIABLO 2", 0, -20, p);
        p.setMaskFilter(null); p.setColor(0xff000000); p.setShader(new LinearGradient(0, -150, 0, -10, new int[] { 0xffffe9a0, 0xffff9b1f, 0xffb3300a, 0xff4a0f05 }, new float[] { .06f, .4f, .78f, 1 }, Shader.TileMode.CLAMP)); c.drawText("DIABLO 2", 0, -20, p);
        p.setShader(null); p.setColor(0xffbeb296); p.setTextSize(54); p.setLetterSpacing(.8f); c.drawText("MOBILE", 22, 66, p);
    }
    private static void glow(Canvas c, float x, float y, float rx, float ry, int color, float end) {
        RadialGradient g = new RadialGradient(0, 0, 1, color, color & 0xffffff, Shader.TileMode.CLAMP); Matrix m = new Matrix(); m.setScale(rx * end, ry * end); m.postTranslate(x, y); g.setLocalMatrix(m);
        Paint p = new Paint(); p.setShader(g); c.drawPaint(p);
    }
}
