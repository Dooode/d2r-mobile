package com.xiaoboluo.d2r;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.TextView;
import java.util.Random;

// How the launch screens look while the app has no art of the game: stone, metal frames and gold, all drawn here. Nothing is taken from the game.
// Sizes are those of the approved draft (docs/fork/drafts/launcher-v2.html), made for a height of 1080; k turns them into pixels of a real screen
final class LaunchLook {
    static final int LABEL = 0xfffff6e3, TITLE = 0xffc7b377, NOTE = 0xffada894, WARN = 0xffffa800, FOCUS = 0xffffe8a0, GOOD = 0xff96c46e;

    private static final float WIDER = 1.1f;   // Alegreya Sans is small for its size

    final Context context; final float k;
    final float note, desc, label, strong, card, button, panel, row;   // text sizes, and the width and row height of a list

    // second = the lower screen of a handheld, which is physically smaller: larger text
    LaunchLook(Context context, float k, boolean second) {
        this.context = context; this.k = k;
        note = second ? 30 : 27; desc = second ? 27 : 25; label = second ? 31 : 29; strong = second ? 37 : 34; card = second ? 34 : 29; button = second ? 31 : 28;
        panel = second ? 1200 : 1240; row = second ? 96 : 90;
    }

    int px(float v) { return Math.round(v * k); }

    TextView text(CharSequence s, float size, int color, boolean bold) {
        TextView t = new TextView(context);
        t.setText(s); t.setTextColor(color); t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * WIDER * k); t.setFontFeatureSettings("lnum");   // digits as high as capitals: "1.0.35"
        t.setTypeface(Typeface.create(context.getResources().getFont(R.font.launch), bold ? Typeface.BOLD : Typeface.NORMAL));
        t.setGravity(Gravity.CENTER); t.setIncludeFontPadding(false); t.setLineSpacing(0, 1.16f);
        t.setShadowLayer(3 * k, 0, 2 * k, 0xff000000);
        return t;
    }
    TextView title(CharSequence s, float size) { TextView t = text(s, size, TITLE, true); t.setLetterSpacing(.03f); return t; }

    // One line that gets smaller instead of being cut off: some languages need twice the space of English. The view needs a fixed size
    TextView fit(TextView t, float size, float min) {
        t.setMaxLines(1); t.setAutoSizeTextTypeUniformWithConfiguration(px(min), px(size * WIDER), 1, TypedValue.COMPLEX_UNIT_PX);
        return t;
    }

    TextView button(CharSequence s, float size, Runnable act) {
        TextView b = fit(text(s, size, LABEL, true), size, 15);
        b.setPadding(px(42), px(9), px(42), px(9));
        b.setBackground(new Button()); b.setClickable(true); b.setFocusable(false); b.setSoundEffectsEnabled(false);
        b.setOnClickListener(v -> act.run());
        return b;
    }
    static void enable(TextView b, boolean on) { b.setEnabled(on); b.setTextColor(on ? LABEL : 0xff86837b); }

    Drawable frame(boolean strong) { return new Frame(strong); }
    Drawable plate() { return new Plate(false); }
    Drawable wall() { return new Plate(true); }   // rougher, behind the title

    // ---- Stone: clouds of grey, the same on all sides so that it can be repeated ----
    private static Bitmap stone;
    private static synchronized Bitmap stone() {
        if (stone != null) return stone;
        final int n = 256; float[] sum = new float[n * n]; Random r = new Random(7);
        float weight = .42f;
        for (int cells = 8; cells <= 128; cells *= 2, weight *= .62f) {
            float[] dots = new float[cells * cells]; for (int i = 0; i < dots.length; i++) dots[i] = r.nextFloat();
            int right = r.nextInt(n), down = r.nextInt(n);   // each layer moved, or their edges meet in straight lines
            for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
                float fx = (x + right) % n * cells / (float) n, fy = (y + down) % n * cells / (float) n; int x0 = (int) fx, y0 = (int) fy, x1 = (x0 + 1) % cells, y1 = (y0 + 1) % cells;
                float u = fx - x0, v = fy - y0; u = u * u * (3 - 2 * u); v = v * v * (3 - 2 * v);
                float top = dots[y0 * cells + x0] * (1 - u) + dots[y0 * cells + x1] * u, low = dots[y1 * cells + x0] * (1 - u) + dots[y1 * cells + x1] * u;
                sum[y * n + x] += weight * (top * (1 - v) + low * v);
            }
        }
        int[] argb = new int[n * n];
        for (int i = 0; i < argb.length; i++) argb[i] = Math.round(255 * Math.max(0, Math.min(.5f, sum[i] * .95f - .33f))) << 24 | 0x80786b;
        return stone = Bitmap.createBitmap(argb, n, n, Bitmap.Config.ARGB_8888);
    }
    private Paint stone(float size) {
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG); BitmapShader s = new BitmapShader(stone(), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        Matrix m = new Matrix(); m.setScale(size * k / 256, size * k / 256); s.setLocalMatrix(m); p.setShader(s); return p;
    }

    private abstract static class Drawn extends Drawable {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); final RectF r = new RectF();
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @SuppressWarnings("deprecation") @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        void fill(Canvas c, int color) { p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(color); c.drawRect(r, p); }
        void line(Canvas c, int color, float w) { p.setShader(null); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(w); p.setColor(color); c.drawRect(r.left + w / 2, r.top + w / 2, r.right - w / 2, r.bottom - w / 2, p); p.setStyle(Paint.Style.FILL); }
    }

    // How far something is: a groove in a metal frame, filled with light. Set with setLevel, 0 to 10000
    Drawable bar() { return new Bar(false); }
    Drawable blood() { return new Bar(true); }   // the same in red
    private final class Bar extends Drawn {
        private final boolean red;
        Bar(boolean red) { this.red = red; }
        @Override protected boolean onLevelChange(int level) { invalidateSelf(); return true; }
        @Override public void draw(Canvas c) {
            Rect b = getBounds(); r.set(b); fill(c, 0xff000000); r.inset(2 * k, 2 * k); fill(c, 0xff0e0d0d); line(c, 0xff5d5647, 3 * k); r.inset((red ? 5 : 7) * k, (red ? 5 : 7) * k);
            r.right = r.left + r.width() * getLevel() / 10000; if (r.width() < 1) return;
            p.setColor(0xff000000); p.setShader(new LinearGradient(0, r.top, 0, r.bottom, red ? new int[] { 0xffd8301f, 0xff8d120d, 0xff4a0706 } : new int[] { 0xffffe8a0, 0xffd98a2b, 0xff7a3d10 }, null, Shader.TileMode.CLAMP)); c.drawRect(r, p); p.setShader(null);
        }
    }

    // The background of a whole screen
    private final class Plate extends Drawn {
        private final Paint stone = stone(600), rough = stone(150), fine = stone(64); private final boolean wall;
        Plate(boolean wall) { this.wall = wall; rough.setAlpha(150); fine.setAlpha(110); }
        @Override public void draw(Canvas c) {
            Rect b = getBounds(); r.set(b); fill(c, 0xff121212); c.drawRect(r, stone);
            if (wall) { c.drawRect(r, rough); c.drawRect(r, fine); }
            p.setShader(new LinearGradient(0, b.top, 0, b.bottom, wall ? 0x99000000 : 0x8c000000, 0xcc000000, Shader.TileMode.CLAMP)); p.setColor(0xff000000); c.drawRect(r, p);
        }
    }

    // A stone tablet in a metal frame. strong = with a line of gold, for the big tablets
    private final class Frame extends Drawn {
        private final boolean gold; private final Paint stone = stone(460);
        Frame(boolean gold) { this.gold = gold; }
        @Override public void draw(Canvas c) {
            Rect b = getBounds(); float m = 12 * k;
            r.set(b); r.inset(-2 * k, -2 * k); fill(c, 0xff000000);
            r.set(b); fill(c, 0xff3f3c37); line(c, 0xff55514a, 2 * k);
            r.inset(m, m); fill(c, 0xff121213); c.drawRect(r, stone);
            p.setColor(0xff000000); p.setShader(new RadialGradient(r.centerX(), r.centerY(), Math.max(r.width(), r.height()) * .62f, new int[] { 0, 0, 0xb0000000 }, new float[] { 0, .55f, 1 }, Shader.TileMode.CLAMP)); c.drawRect(r, p);
            line(c, 0xff000000, 3 * k); r.inset(3 * k, 3 * k); line(c, gold ? 0xff7a6335 : 0xff5d5647, 2 * k);
        }
    }

    // A stone button in a gold frame with a gem on each side. The gems and a glow show what the controller has selected
    private final class Button extends Drawn {
        private final Paint stone = stone(420), layer = new Paint(); private boolean on = true, lit, down;
        Button() { ColorMatrix grey = new ColorMatrix(), dark = new ColorMatrix(); grey.setSaturation(0); dark.setScale(.62f, .62f, .62f, 1); grey.postConcat(dark); layer.setColorFilter(new ColorMatrixColorFilter(grey)); }
        @Override public boolean isStateful() { return true; }
        @Override protected boolean onStateChange(int[] states) {
            boolean e = false, s = false, d = false;
            for (int x : states) { e |= x == android.R.attr.state_enabled; s |= x == android.R.attr.state_selected; d |= x == android.R.attr.state_pressed; }
            boolean changed = e != on || s != lit || d != down; on = e; lit = s; down = d; if (changed) invalidateSelf(); return changed;
        }
        @Override public void draw(Canvas c) {
            Rect b = getBounds(); float m = 7 * k;
            if (lit) {
                p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(0x96ffd678); p.setMaskFilter(new BlurMaskFilter(20 * k, BlurMaskFilter.Blur.NORMAL)); r.set(b); r.inset(-9 * k, -9 * k); c.drawRect(r, p); p.setMaskFilter(null);
                r.set(b); r.inset(-4 * k, -4 * k); fill(c, FOCUS);
            }
            int saved = on ? -1 : c.saveLayer(b.left - 2, b.top - 2, b.right + 2, b.bottom + 2, layer);
            r.set(b); if (!lit) r.inset(-k, -k); fill(c, 0xff000000); r.set(b); fill(c, 0xff7c5b2a);
            r.set(b.left, b.top, b.right, b.top + m); fill(c, 0xffa5803f); r.set(b.left, b.bottom - m, b.right, b.bottom); fill(c, 0xff5f451f);
            r.set(b); r.inset(m, m); fill(c, 0xff5a554c); c.drawRect(r, stone);
            p.setColor(0xff000000); p.setShader(new LinearGradient(0, r.top, 0, r.bottom, new int[] { 0x29fff0d2, 0x00fff0d2, 0x59000000 }, new float[] { 0, .42f, 1 }, Shader.TileMode.CLAMP)); c.drawRect(r, p);
            if (down) fill(c, 0x30fff0d2);
            line(c, 0xff000000, 2 * k);
            gem(c, b.left + 23 * k, b.exactCenterY()); gem(c, b.right - 23 * k, b.exactCenterY());
            if (saved >= 0) c.restoreToCount(saved);
        }
        private void gem(Canvas c, float x, float y) {
            p.setShader(null); p.setColor(0xff000000); c.drawCircle(x, y, 11.5f * k, p); p.setColor(0xff6d5025); c.drawCircle(x, y, 10.5f * k, p);
            p.setColor(0xff000000); p.setShader(new RadialGradient(x - 2 * k, y - 3 * k, 9 * k, lit ? 0xffd8f4ff : 0xff4c6d86, lit ? 0xff2a9fe0 : 0xff10202c, Shader.TileMode.CLAMP)); c.drawCircle(x, y, 7.5f * k, p);
        }
    }

    // What Android's page with a switch looks like, without words except the name of the app: the first one shows this app alone, the second one a list before it
    Drawable picture(boolean list) { return new Picture(list); }
    private final class Picture extends Drawn {
        private final boolean list; private final Drawable icon; private final String name;
        Picture(boolean list) { this.list = list; android.content.pm.ApplicationInfo i = context.getApplicationInfo(); icon = i.loadIcon(context.getPackageManager()); name = String.valueOf(i.loadLabel(context.getPackageManager())); }
        @Override public void draw(Canvas c) {
            Rect b = getBounds(); float w = b.width() / k; c.save(); c.translate(b.left, b.top);
            box(c, -4, -4, w + 8, b.height() / k + 8, 22, 0xff3a3a40); box(c, -2, -2, w + 4, b.height() / k + 4, 20, 0xff000000); box(c, 0, 0, w, b.height() / k, 18, 0xff1d1e23);
            p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD)); p.setTextSize(25 * k);
            if (list) {
                box(c, 36, 24, 48, 48, 12, 0xff3a3b42); box(c, 108, 42, w * .3f, 12, 6, 0x9955565e); icon(c, 36, 92, 48); p.setColor(0xfff0f0f4); p.setTextAlign(Paint.Align.LEFT); c.drawText(name, 108 * k, 125 * k, p);
                box(c, 36, 181, w * .44f, 12, 6, 0xff55565e); toggle(c, w - 110, 166); ring(c, 20, 80, w - 40, 72);
            } else {
                icon(c, w / 2 - 30, 20, 60); p.setColor(0xfff0f0f4); p.setTextAlign(Paint.Align.CENTER); c.drawText(name, w / 2 * k, 110 * k, p);
                box(c, 36, 164, w * .44f, 12, 6, 0xff55565e); toggle(c, w - 110, 149); ring(c, w - 124, 135, 102, 70);
            }
            c.restore();
        }
        private void box(Canvas c, float x, float y, float w, float h, float round, int color) { p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(color); c.drawRoundRect(x * k, y * k, (x + w) * k, (y + h) * k, round * k, round * k, p); }
        private void icon(Canvas c, float x, float y, float size) { icon.setBounds(px(x), px(y), px(x + size), px(y + size)); icon.draw(c); }
        private void toggle(Canvas c, float x, float y) { box(c, x, y, 74, 42, 21, 0xffa8c7fa); p.setColor(0xff062e6f); c.drawCircle((x + 53) * k, (y + 21) * k, 16 * k, p); }
        private void ring(Canvas c, float x, float y, float w, float h) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4 * k); p.setColor(0x80ffd678); p.setMaskFilter(new BlurMaskFilter(9 * k, BlurMaskFilter.Blur.NORMAL)); r.set((x + 2) * k, (y + 2) * k, (x + w - 2) * k, (y + h - 2) * k); c.drawRoundRect(r, 14 * k, 14 * k, p);
            p.setMaskFilter(null); p.setColor(FOCUS); c.drawRoundRect(r, 14 * k, 14 * k, p); p.setStyle(Paint.Style.FILL);
        }
    }

    // ---- Small signs, as part of a text line or beside a row ----
    static final int TICK = 0, BANG = 1, BUTTON_A = 2, BUTTON_B = 3, BUTTON_START = 4, FOLDER = 5, DOT = 6;
    Drawable sign(int what) { return new Sign(what); }
    private final class Sign extends Drawn {
        private final int what; private final int w, h;
        Sign(int what) { this.what = what; w = px(what == FOLDER ? 32 : 40); h = px(what == FOLDER ? 30 : 40); }
        @Override public int getIntrinsicWidth() { return w; }
        @Override public int getIntrinsicHeight() { return h; }
        @Override public void draw(Canvas c) {
            Rect b = getBounds(); float x = b.exactCenterX(), y = b.exactCenterY();
            p.setShader(null); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(5 * k);
            switch (what) {
                case TICK: p.setColor(GOOD); c.drawLines(new float[] { x - 12 * k, y + k, x - 3 * k, y + 10 * k, x - 4.6f * k, y + 10 * k, x + 13 * k, y - 12 * k }, p); break;
                case FOLDER: p.setStrokeWidth(2 * k); p.setColor(0xff6f5a35); c.drawLines(new float[] { x - 5 * k, b.top, x - 5 * k, y, x - 5 * k, y, x + 10 * k, y }, p); break;
                case DOT: c.save(); c.rotate(45, x, y); p.setStyle(Paint.Style.FILL); p.setColor(0xff000000); c.drawRect(x - 8.5f * k, y - 8.5f * k, x + 8.5f * k, y + 8.5f * k, p); p.setColor(0xffb98d45); c.drawRect(x - 6.5f * k, y - 6.5f * k, x + 6.5f * k, y + 6.5f * k, p); c.restore(); break;
                case BANG: p.setStyle(Paint.Style.FILL); p.setColor(WARN); letter(c, "!", x, y, 38); break;
                default:
                    p.setStrokeWidth(2 * k); p.setColor(0xff8b8473); c.drawCircle(x, y, 18 * k, p);
                    p.setStyle(Paint.Style.FILL); p.setColor(LABEL); letter(c, what == BUTTON_A ? "A" : what == BUTTON_B ? "B" : "+", x, y, 22); break;
            }
            p.setStyle(Paint.Style.FILL);
        }
        private void letter(Canvas c, String s, float x, float y, float size) { p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(size * k); c.drawText(s, x, y + size * .36f * k, p); }
    }
}
