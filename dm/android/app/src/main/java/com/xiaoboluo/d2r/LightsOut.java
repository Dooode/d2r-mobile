package com.xiaoboluo.d2r;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.View;

// The darkness over the second screen outside a game (docs/fork/plans/second-screen-round-2.md, section 4): the map's frame and the slots can just be seen,
// and where the map will be stands the title, like old metal. Entering a game lights everything up in its place. During a cutscene the screen is black.
// Drawn once and then left alone, so it costs nothing while it waits. Sizes are for a screen 1080 high; k scales them
final class LightsOut extends View {
    private static final float WIDE = 760;   // of the title
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG); private final String line;
    private Bitmap title; private StaticLayout words; private Shader warm; private float k, left, top, right, bottom, edge, light = -1, black;

    LightsOut(Context c, String line) { super(c); this.line = line; setClickable(true); text.setTypeface(c.getResources().getFont(R.font.launch)); text.setColor(0xff796e5a); }   // clickable: nothing under it can be touched

    void set(float k) {
        if (this.k == k) return;
        this.k = k; int w = Math.round(WIDE * k), h = Math.round(WIDE * .27f * k); if (w < 1 || h < 1) return;
        title = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(title); Drawable d = getContext().getDrawable(R.drawable.launch_title); d.setBounds(0, 0, w, h); d.draw(c);
        // The letters keep their shape and get other colours: the upper line from light to dark, the lower one plain
        Paint metal = new Paint(); metal.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN)); metal.setShader(new LinearGradient(0, 0, 0, h, new int[] { 0xff7a6c57, 0xff40352a, 0xff6f5f49, 0xff6f5f49 }, new float[] { .1f, .6f, .62f, 1 }, Shader.TileMode.CLAMP)); c.drawRect(0, 0, w, h, metal);
        text.setTextSize(34 * k); words = StaticLayout.Builder.obtain(line, 0, line.length(), text, Math.round(620 * k)).setAlignment(Layout.Alignment.ALIGN_CENTER).setBreakStrategy(Layout.BREAK_STRATEGY_BALANCED).build();
        warm = new RadialGradient(0, 0, 1, 0x33784216, 0x00784216, Shader.TileMode.CLAMP); invalidate();
    }
    // edge: how wide the map's frame is at the moment. light: 0 = dark, 1 = nothing of this is left. black: the same over everything
    void show(float left, float top, float right, float bottom, float edge, float light, float black) {
        if (this.left == left && this.top == top && this.right == right && this.bottom == bottom && this.edge == edge && this.light == light && this.black == black) return;
        this.left = left; this.top = top; this.right = right; this.bottom = bottom; this.edge = edge; this.light = light; this.black = black;
        setVisibility(light >= 1 && black <= 0 ? GONE : VISIBLE); invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        if (black >= 1) { c.drawColor(Color.BLACK); return; }
        float off = 1 - Math.max(0, light); int all = Math.round(255 * off);
        if (off > 0 && title != null) {
            c.drawColor(Math.round(178 * off) << 24);   // frame and slots: three tenths of their light
            p.setShader(null); p.setColor(0xff030202); p.setAlpha(all); c.drawRect(left + edge, top + edge, right - edge, bottom - edge, p);
            float x = (left + right) / 2, y = (top + bottom) / 2; Matrix m = new Matrix(); m.setScale((right - left) * .58f, (bottom - top) * .6f); m.postTranslate(x, y); warm.setLocalMatrix(m);
            p.setColor(0xff000000); p.setAlpha(all); p.setShader(warm); c.drawRect(left + edge, top + edge, right - edge, bottom - edge, p); p.setShader(null);
            p.setAlpha(Math.round(.8f * all)); c.drawBitmap(title, x - title.getWidth() / 2f, y - 145 * k, p);
            text.setAlpha(all); c.save(); c.translate(x - words.getWidth() / 2f, y + 113 * k); words.draw(c); c.restore();
        }
        if (black > 0) c.drawColor(Math.round(255 * black) << 24);
    }
}
