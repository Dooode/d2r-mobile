package com.xiaoboluo.d2r;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;
import android.view.View;

// What lies over the second screen's map: the stone around its window, the frame, the grip on its lower edge, the level, the experience bar if the player wants it, and on the whole-screen
// map the numbers of the row that is gone then. The whole-screen map has no frame: a screen with rounded corners, as on the Thor, would cut it off. It also
// takes the touches for the map. Sizes are for a screen 1080 high; k scales them
final class MapCover extends View {
    interface Touch { void hold(float y); void drag(float y); void release(boolean tap); }   // y: of the finger, in the window

    private static final float SLOP = 14;   // a finger that moves less than this only taps
    static final float FRAME = 8;           // how far the frame reaches into the map's window
    private static final float SIDE = 40;   // on the whole screen nothing comes nearer to the sides than this, so that rounded corners cut nothing off
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final Path shape = new Path(), sign = new Path(); private final Typeface font; private final Resources words; private final Touch touch;
    private Drawable stone; private CompanionRow row; private float k, left, top, right, bottom, t, light, press, from; private boolean held, moved; private int level = -1, exp; private String name = ""; private LinearGradient gold;

    MapCover(Context c, Resources words, Touch touch) { super(c); this.words = words; this.touch = touch; font = Typeface.create(c.getResources().getFont(R.font.launch), Typeface.BOLD); p.setTypeface(font); p.setFontFeatureSettings("lnum"); setFocusable(false); }

    void set(float k, CompanionRow row) { this.row = row; if (this.k != k) { this.k = k; stone = new LaunchLook(getContext(), k, true).plate(); } invalidate(); }
    void numbers(int[] n) {
        if (t > 0) invalidate();
        if (level != n[CompanionRow.LEVEL]) { level = n[CompanionRow.LEVEL]; name = level > 0 ? words.getString(R.string.dmCompanionLevel, level) : ""; invalidate(); }
        if (exp != n[CompanionRow.EXP]) { exp = n[CompanionRow.EXP]; invalidate(); }
    }
    // The map's window, how far it has grown, and how bright everything is
    void show(float left, float top, float right, float bottom, float t, float light, float press) {
        if (this.left == left && this.top == top && this.right == right && this.bottom == bottom && this.t == t && this.light == light && this.press == press) return;
        if (this.bottom != bottom || this.left != left) gold = null;
        this.left = left; this.top = top; this.right = right; this.bottom = bottom; this.t = t; this.light = light; this.press = press; invalidate();
    }
    boolean held() { return held; }

    // Tap or pull, on the map and on the grip. The slots don't take part: they act on touch, so a swipe that began there would drink a potion
    @Override public boolean onTouchEvent(MotionEvent e) {
        float y = e.getY(0);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (e.getX() < left || e.getX() > right || y < top || y > bottom + 29 * k) return false;
                held = true; moved = false; from = y; touch.hold(y); return true;
            case MotionEvent.ACTION_MOVE:
                if (!held) return true;
                if (!moved && Math.abs(y - from) >= SLOP * k) { moved = true; touch.hold(from + Math.signum(y - from) * SLOP * k); }   // from there on, so that the map doesn't jump by those few pixels
                if (moved) touch.drag(y);
                return true;
            case MotionEvent.ACTION_POINTER_UP: if (e.getActionIndex() != 0) return true;   // otherwise the finger that pulled is gone
            case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                if (held) { held = false; boolean tap = !moved && e.getActionMasked() == MotionEvent.ACTION_UP; touch.release(tap); if (tap) super.performClick(); }
                return true;
            default: return true;
        }
    }
    @Override public boolean performClick() { super.performClick(); touch.hold(0); touch.release(true); return true; }   // from a screen reader, for example

    @Override protected void onDraw(Canvas c) {
        if (stone == null) return;
        c.save(); c.clipOutRect(left, top, right, bottom); stone.setBounds(0, 0, getWidth(), getHeight()); stone.draw(c); c.restore();
        // The frame. It lights up under a finger, before anything moves. While the map grows it slides out over the edge of the screen
        ring(c, -2, 2, 0xff000000); ring(c, 0, 4, mix(0xff6a604b, 0xffffe2a0)); ring(c, 4, 3, 0xff0c0b0a); ring(c, 7, 1, mix(0xff37322a, 0xff8d7440));
        if (light <= 0) return;
        int seen = Math.round(255 * light);
        if (level > 0) {
            float in = FRAME + (SIDE - FRAME) * t, x0 = left + in * k, x1 = right - in * k, y = bottom - 8 * k, high = 6 * k;
            if (level < 99 && exp >= 0) {
                p.setStyle(Paint.Style.FILL); p.setColor(0xff14110c); p.setAlpha(seen * 3 / 4); c.drawRect(x0, y - high, x1, y, p);
                if (gold == null) gold = new LinearGradient(0, y - high, 0, y, 0xffe0b45c, 0xff7d5418, Shader.TileMode.CLAMP);
                p.setColor(0xff000000); p.setAlpha(seen); p.setShader(gold); c.drawRect(x0, y - high, x0 + (x1 - x0) * Math.min(1000, exp) / 1000, y, p); p.setShader(null);
            }
            p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.RIGHT); p.setTextSize(32 * k); p.setShadowLayer(4 * k, 0, 2 * k, 0xff000000); p.setColor(0xffc7b377); p.setAlpha(seen); c.drawText(name, right - (24 + (SIDE - 24) * t) * k, y - high - 14 * k, p); p.clearShadowLayer();
        }
        // The grip says that this edge moves, and which way
        c.save(); c.translate((left + right) / 2, bottom - 30 * k * t); c.scale(k, k);
        shape.rewind(); shape.moveTo(-56, 0); shape.lineTo(-36, -14); shape.lineTo(36, -14); shape.lineTo(56, 0); shape.lineTo(36, 14); shape.lineTo(-36, 14); shape.close();
        p.setStyle(Paint.Style.FILL); p.setColor(0xff17130e); p.setAlpha(seen); c.drawPath(shape, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); p.setColor(mix(0xff8a6c3a, 0xffffe2a0)); p.setAlpha(seen); c.drawPath(shape, p);
        float bend = 6 * (1 - 2 * t); sign.rewind(); sign.moveTo(-16, -bend); sign.lineTo(0, bend); sign.lineTo(16, -bend);
        p.setStrokeWidth(5); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); p.setColor(0xffe0bd74); p.setAlpha(seen); c.drawPath(sign, p); p.setStrokeCap(Paint.Cap.BUTT); p.setStrokeJoin(Paint.Join.MITER);
        c.restore(); p.setStyle(Paint.Style.FILL);
        float small = Math.max(0, Math.min(1, (t - .55f) * 2.3f)) * light;
        if (small > 0 && row != null) { c.save(); c.translate(SIDE * k, getHeight() - 62 * k + 30 * k * (1 - t)); row.glance(c, small); c.restore(); }
    }
    private void ring(Canvas c, float in, float wide, int color) {
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(wide * k); p.setColor(color); float d = (in + wide / 2 - FRAME * t) * k; c.drawRect(left + d, top + d, right - d, bottom - d, p);
    }
    private int mix(int a, int b) {
        int out = 0xff; for (int s = 16; s >= 0; s -= 8) { int x = a >> s & 255, y = b >> s & 255; out = out << 8 | Math.round(x + (y - x) * press); } return out;
    }
}
