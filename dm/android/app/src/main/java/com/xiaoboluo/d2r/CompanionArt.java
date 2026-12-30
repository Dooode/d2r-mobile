package com.xiaoboluo.d2r;

import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Pictures for the second screen's row, drawn for this app. The game's own come with the next import pack.
final class CompanionArt {
    private static final class Part { final Path path; final int color; final float line; Part(String d, int color, float line) { path = path(d); this.color = color; this.line = line; } }
    private static final Map<String, CompanionArt> made = new HashMap<>();
    private final List<Part> parts = new ArrayList<>(); private final RectF size = new RectF();

    private CompanionArt box(float w, float h) { size.set(0, 0, w, h); return this; }
    private CompanionArt fill(int color, String d) { parts.add(new Part(d, color, 0)); return this; }
    private CompanionArt line(int color, float width, String d) { parts.add(new Part(d, color, width)); return this; }

    // The picture for one of the game's item codes ("hp5", "tbk"), or for ammunition (CompanionRow)
    static CompanionArt of(String code) { return made.computeIfAbsent(code, CompanionArt::make); }

    private static CompanionArt make(String c) {
        CompanionArt a = new CompanionArt();
        switch (c) {
            case "tbk": return a.box(49, 60).fill(0xff1f3fae, "M8 9L38 4l5 46-29 7z").fill(0xff122566, "M8 9l5 2 5 45-4 1z").fill(0xffd9cfae, "M14 57l29-7v3l-28 7z").fill(0xffc9a04e, "M12 24l28-5 1 7-28 6z").fill(0xff7fb2ff, "M22 39l5-6 5 4-3 6z");
            case "tsc": return scroll(a, 0xff2747b8);
            case "isc": return scroll(a, 0xffa32626);
            case "arrows": return a.box(49, 100).line(0xffc98f4a, 2.5f, "M16 6l3 40M24 3v44M33 6l-3 40").fill(0xffd8d2c2, "M12 3l6-1 2 13-6 1zM21 0h7v13h-7zM31 2l6 1-2 13-6-1z").fill(0xff80603c, "M12 38h25l4 60H16z").fill(0xff5b4326, "M12 38h25l1 9H13z").line(0xffc9a04e, 2, "M14 60h25M16 84h24");
            case "bolts": return a.box(49, 88).line(0xff6d6a55, 4.5f, "M14 10l3 30M24 6v34M34 10l-2 30").fill(0xffa9adb5, "M10 13L13 2l6 9zM19 9L24 0l5 9zM29 11L35 2l4 11z").fill(0xff7a4f31, "M8 34h33v52H8z").fill(0xff55351f, "M8 34h33v9H8z").line(0xffc9a04e, 2, "M9 60h31");
            case "javelins": return a.box(60, 100).line(0xff80603c, 5, "M20 34L32 98M42 34L28 98").fill(0xffa9adb5, "M15 2l10 28-3 12-8-9zM45 2l1 31-8 9-3-12z").line(0xffe3e5e8, 1.5f, "M16 7l5 27M44 7l-4 27");
            case "knives": return a.box(60, 100).fill(0xffa9adb5, "M22 4L33 60 21 63C15 44 15 22 22 4z").line(0xffe3e5e8, 1.5f, "M22 12l6 46").fill(0xffc9a04e, "M16 62l20-4 1 5-20 5z").fill(0xff55351f, "M22 67l9-2 5 28-9 2z");
            case "axes": return a.box(64, 100).line(0xff80603c, 6, "M24 10L38 96").fill(0xffa9adb5, "M22 12C38 4 50 8 58 18 60 34 52 46 34 50L30 38l-6-14z").line(0xffe3e5e8, 2, "M57 19C59 33 51 44 35 49");
            default: return flask(a, c);
        }
    }
    private static CompanionArt scroll(CompanionArt a, int ribbon) {
        return a.box(49, 49).fill(0xffd9cfae, "M9 14L17 7l24 25-8 8z").fill(0xffa99c74, "M9 14l3-3 24 26-3 3z").fill(0xffefe8d0, "M17 7l3 0 23 23-2 2z").fill(ribbon, "M20 24l8-7 5 5-8 8z");
    }
    private static CompanionArt flask(CompanionArt a, String c) {
        int color; boolean strong = false; char kind = c.isEmpty() ? 0 : c.charAt(0), tier = c.length() > 2 ? c.charAt(2) : 0;
        if (kind == 'h') { color = 0xffc1121f; strong = tier > '3'; }
        else if (kind == 'm') { color = 0xff1d4ed8; strong = tier > '3'; }
        else if (kind == 'r') { color = 0xff8b1fb0; strong = tier == 'l'; }
        else if (c.startsWith("vps")) color = 0xffd8d5c8;         // Stamina
        else if (c.startsWith("yps")) color = 0xff5d6470;         // Antidote
        else if (c.startsWith("wms")) color = 0xffd9a521;         // Thawing
        else color = 0xff4f7d2a;                                  // gas and other thrown potions
        a.box(49, 49).fill(0x808a8f98, "M19 5h11v4l-2 2v7c8 2 12 8 12 14 0 9-7 13-15.5 13S9 41 9 32c0-6 4-12 12-14v-7l-2-2z");
        a.fill(color, strong ? "M12 25c8-3 17 3 26-1 5 12-2 19-13.5 19S7 37 12 25z" : "M11 30c7-3 20 3 27-1 1 10-5 14-13.5 14S9 39 11 30z");
        a.fill(0xff8b6239, "M18 3h13v6h-13z");
        if (strong) a.line(0xffc9a04e, 2.5f, "M12 26h25M11 35h27");
        return a.line(0x90ffffff, 2, "M14 27c1-3 3-5 5-6");
    }

    // Centered in the box, as large as fits
    void draw(Canvas c, RectF box, Paint p) {
        Matrix m = new Matrix(); m.setRectToRect(size, box, Matrix.ScaleToFit.CENTER);
        c.save(); c.concat(m);
        for (Part x : parts) {
            p.setColor(x.color); p.setStyle(x.line > 0 ? Paint.Style.STROKE : Paint.Style.FILL); p.setStrokeWidth(x.line);
            c.drawPath(x.path, p);
        }
        c.restore(); p.setStyle(Paint.Style.FILL);
    }

    // The part of SVG's path language that is used above. Android's own reader of it is not open to apps
    private static Path path(String d) {
        Path p = new Path(); int i = 0; char cmd = 0; float[] v = new float[6]; float x = 0, y = 0, cx = 0, cy = 0;
        while (i < d.length()) {
            char ch = d.charAt(i);
            if (ch == ' ' || ch == ',') { i++; continue; }
            if (Character.isLetter(ch)) { cmd = ch; i++; if (cmd == 'z' || cmd == 'Z') { p.close(); continue; } }
            int n = "MLl".indexOf(cmd) >= 0 ? 2 : "HhVv".indexOf(cmd) >= 0 ? 1 : cmd == 'S' ? 4 : 6;
            for (int k = 0; k < n; k++) {
                while (i < d.length() && (d.charAt(i) == ' ' || d.charAt(i) == ',')) i++;
                int from = i; if (i < d.length() && d.charAt(i) == '-') i++;
                for (boolean dot = false; i < d.length() && (Character.isDigit(d.charAt(i)) || !dot && d.charAt(i) == '.'); i++) dot |= d.charAt(i) == '.';
                v[k] = Float.parseFloat(d.substring(from, i));
            }
            switch (cmd) {
                case 'M': p.moveTo(x = v[0], y = v[1]); cmd = 'L'; break;
                case 'L': p.lineTo(x = v[0], y = v[1]); break;
                case 'l': p.lineTo(x += v[0], y += v[1]); break;
                case 'H': p.lineTo(x = v[0], y); break;
                case 'h': p.lineTo(x += v[0], y); break;
                case 'V': p.lineTo(x, y = v[0]); break;
                case 'v': p.lineTo(x, y += v[0]); break;
                case 'C': p.cubicTo(v[0], v[1], cx = v[2], cy = v[3], x = v[4], y = v[5]); break;
                case 'c': p.cubicTo(x + v[0], y + v[1], cx = x + v[2], cy = y + v[3], x + v[4], y + v[5]); x += v[4]; y += v[5]; break;
                case 'S': p.cubicTo(2 * x - cx, 2 * y - cy, cx = v[0], cy = v[1], x = v[2], y = v[3]); break;
                default: throw new IllegalArgumentException(d);
            }
        }
        return p;
    }
}
