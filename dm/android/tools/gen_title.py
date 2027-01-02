#!/usr/bin/env python3
"""Draw the title of the launch screens, "DIABLO 2 / MOBILE", as an Android vector picture.

  gen_title.py            write app/src/main/res/drawable/launch_title.xml
  gen_title.py --check    fail when that file isn't what this script makes

The letters are drawn here, point by point: thorns, a cross in the O and an M with a roof, as on Diablo II's own site. They come from no font file:
the site's font is Blizzard's and may not be in this repository. One unit is a hundredth of a capital's height, y goes down.
"""
import math
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parents[1] / "app/src/main/res/drawable/launch_title.xml"
STEM, BAR = 16, 14          # width of upright and level strokes
WHITE, GREY = "#FFFFFF", "#9B9B9B"


# A shape is a list of ("M"|"L"|"Q"|"C", points). Every shape is filled; hole() cuts one out
def shape(text):
    out, words = [], text.split()
    while words:
        n = {"M": 1, "L": 1, "Q": 2, "C": 3}[words[0]]
        out.append((words[0], [tuple(map(float, w.split(","))) for w in words[1:1 + n]])); del words[:1 + n]
    return out


def points(s, steps=16):
    out = []
    for op, p in s:
        if op in "ML": out.append(p[0]); continue
        a = [out[-1], *p]
        for i in range(1, steps + 1):
            t, q = i / steps, a
            while len(q) > 1: q = [(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t) for (x0, y0), (x1, y1) in zip(q, q[1:])]
            out.append(q[0])
    return out


def turn(s, hole=False):
    """Shapes run one way round and holes the other, so that overlapping shapes stay filled"""
    p = points(s); area = sum(x0 * y1 - x1 * y0 for (x0, y0), (x1, y1) in zip(p, p[1:] + p[:1]))
    if (area < 0) == hole: return s
    flat = [q for _, ps in s for q in ps]; flat.reverse(); out = [("M", [flat.pop(0)])]
    for op, ps in reversed(s[1:]): out.append((op, flat[:len(ps)])); del flat[:len(ps)]
    return out


def move(s, f): return [(op, [f(*q) for q in ps]) for op, ps in s]
class Hole(list): pass


def hole(s): return Hole(s)
def box(x0, y0, x1, y1): return shape(f"M {x0},{y0} L {x1},{y0} L {x1},{y1} L {x0},{y1}")


def thorn(x, y, angle, length=11, foot=14, bend=1):
    """A thorn with hollow sides. 0 points right, 90 down. bend = how far the stroke it stands on curves outward"""
    c, s = math.cos(math.radians(angle)), math.sin(math.radians(angle))
    return move(shape(f"M -3,{-foot} L 0,{-foot} Q {bend},-3.2 {length},-1 L {length},1 Q {bend},3.2 0,{foot} L -3,{foot}"), lambda u, v: (x + u * c - v * s, y + u * s + v * c))


def serif(x0, x1, y, up, left=8, right=8):
    """The flat end of an upright stroke between x0 and x1. up = its upper end"""
    d = 1 if up else -1
    return shape(f"M {x0 - left},{y} L {x1 + right},{y} L {x1 + right},{y + 1.8 * d} Q {x1},{y + 3 * d} {x1},{y + 13 * d} L {x0},{y + 13 * d} Q {x0},{y + 3 * d} {x0 - left},{y + 1.8 * d}")


def tip(x, y0, y1, up=8, down=8):
    """The right end of a level stroke between y0 and y1, at x"""
    return shape(f"M {x - 13},{y0} Q {x - 2.5},{y0} {x - 1.6},{y0 - up} L {x + .4},{y0 - up} L {x + .4},{y1 + down} L {x - 1.6},{y1 + down} Q {x - 2.5},{y1} {x - 13},{y1}")


def spur(x, y): return shape(f"M {x},{y - 4} L {x + STEM},{y - 4} L {x + STEM - 3},{y} L {x},{y + 12}")


def A():
    slope, top, wide, foot = .375, -10, 17.5, 89; lean = math.atan(slope); c, s = math.cos(lean), math.sin(lean); w = wide * c / 2; out = []
    for side in (-1, 1):
        edge = lambda y, side=side: 50 + side * slope * (y - top)
        out.append(shape(f"M 50,{top} L {edge(foot)},{foot} L {edge(foot) - side * wide},{foot} L 50,{top + wide / slope}"))
        # The foot stands at a right angle to the leg
        x = edge(foot) - side * wide / 2; put = lambda u, v, x=x, side=side: (x + side * (u * c + v * s), foot - u * s + v * c)
        out += [move(box(-w, -8, w, 4), put), move(serif(-w, w, 14, False, 8, 11), put)]
        out.append(shape(f"M {edge(52) - side * 6},56 L {edge(56)},56 Q {edge(65)},65.5 {edge(68) + side * 11},67 L {edge(68) + side * 11},69 Q {edge(68)},71 {edge(80)},82 L {edge(80) - side * 8},82"))
    return out + [box(28, 62, 72, 74)], 100


def B():
    return [box(0, 0, STEM, 100), serif(0, STEM, 0, True, right=0), serif(0, STEM, 100, False, right=0), thorn(0, 47, 180),
            shape("M 8,0 L 34,0 C 51,0 61,9 61,23 C 61,35 54,43 44,46 C 59,48 69,58 69,72 C 69,89 57,100 38,100 L 8,100"),
            hole(shape(f"M {STEM},12.5 L 31,12.5 C 41,12.5 45.5,17 45.5,25 C 45.5,34 40,39.5 30,39.5 L {STEM},39.5")),
            hole(shape(f"M {STEM},52 L 33,52 C 46,52 52.5,58.5 52.5,70 C 52.5,81 46,87.5 34,87.5 L {STEM},87.5"))], 69


def D():
    return [box(0, 0, STEM, 100), serif(0, STEM, 0, True, right=0), serif(0, STEM, 100, False, right=0), thorn(0, 50, 180),
            shape("M 8,0 L 36,0 C 67,0 87,20 87,50 C 87,80 67,100 36,100 L 8,100"),
            hole(shape(f"M {STEM},{BAR} L 35,{BAR} C 57,{BAR} 70.5,28 70.5,50 C 70.5,72 57,{100 - BAR} 35,{100 - BAR} L {STEM},{100 - BAR}")), thorn(85.4, 50, 0, 13, 14, 2)], 87


def E():
    return [box(0, 0, STEM, 100), box(8, 0, 48, BAR), box(8, 41, 48, 41 + BAR), box(8, 100 - BAR, 48, 100), tip(58, 0, BAR), tip(58, 41, 41 + BAR, 7, 7), tip(58, 100 - BAR, 100), spur(0, 100), thorn(0, 48, 180)], 58


def I(): return [box(0, 0, STEM, 100), serif(0, STEM, 0, True), serif(0, STEM, 100, False), thorn(0, 50, 180), thorn(STEM, 50, 0)], STEM


def L(): return [box(0, 0, STEM, 100), serif(0, STEM, 0, True), box(8, 100 - BAR, 50, 100), tip(60, 100 - BAR, 100), spur(0, 100), thorn(0, 50, 180)], 60


def M():
    x = (0, 45, 90); out = [box(0, 0, 90 + STEM, BAR + 1), thorn(45 + STEM / 2, 0, 270, 12, 15), thorn(0, 50, 180), thorn(90 + STEM, 50, 0), serif(0, STEM, 0, True, right=0), serif(90, 90 + STEM, 0, True, left=0)]
    for s in x: out += [box(s, 0, s + STEM, 100), serif(s, s + STEM, 100, False)]
    return out, 90 + STEM


def ring(r):
    k = r * .5523
    return shape(f"M {50 + r},50 C {50 + r},{50 + k} {50 + k},{50 + r} 50,{50 + r} C {50 - k},{50 + r} {50 - r},{50 + k} {50 - r},50 C {50 - r},{50 - k} {50 - k},{50 - r} 50,{50 - r} C {50 + k},{50 - r} {50 + r},{50 - k} {50 + r},50")


def O(): return [ring(51), hole(ring(36)), box(44.5, 8, 55.5, 92), box(8, 44.5, 92, 55.5)] + [thorn(50 + 48.6 * x, 50 + 48.6 * y, a, 15, 15, 3.4) for x, y, a in ((1, 0, 0), (0, 1, 90), (-1, 0, 180), (0, -1, 270))], 100


def two():
    # A beak at the upper left, over the shoulder, down to the foot. Thorns where the slanting stroke begins and ends, as the site's S has them
    return [shape("M 0,30 C 0,11 13,-1 32,-1 C 52,-1 66,11 66,29 C 66,43 58,53 47,64 L 23,89 L 0,96 L 33,61 C 43,50 49.5,42 49.5,30 C 49.5,19 43,12.5 32,12.5 C 24,12.5 18,17 17,24 C 16.6,27 18,29 21,29.5 C 14,35 7,33 0,30"),
            shape(f"M 0,{101 - BAR} L 58,{101 - BAR} L 58,100 L 13,100 L 0,112"), tip(68, 101 - BAR, 100, 10, 8)], 68


# Space between two letters: the open side of an L or a slanting A needs less
GAP = {"DI": 43, "IA": 23, "AB": 27, "BL": 35, "LO": 29, "O2": 74, "MO": 38, "OB": 38, "BI": 40, "IL": 42, "LE": 36}


def line(text, size, y, space=0):
    x, out = 0, []
    for i, ch in enumerate(text):
        parts, width = globals()["two" if ch == "2" else ch]()
        out += [move(turn(p, isinstance(p, Hole)), lambda u, v, x=x: (x + u, v)) for p in parts]
        x += width + (GAP[text[i:i + 2]] + space if i + 1 < len(text) else 0)
    k = size / 100
    return [move(p, lambda u, v: ((u - x / 2) * k, y + v * k)) for p in out]


W, H = 1000, 270
LINES = ((WHITE, line("DIABLO2", 118, 30)), (GREY, line("MOBILE", 46, 204, 44)))


def xml():
    num = lambda v: f"{v:.1f}".rstrip("0").rstrip(".").replace("-0", "0") if abs(v) < .05 else f"{v:.1f}".rstrip("0").rstrip(".")
    data = lambda parts: "".join("".join(op + " ".join(f"{num(x + W / 2)},{num(y)}" for x, y in ps) for op, ps in p) + "Z" for p in parts)
    paths = "\n".join(f'    <path android:fillColor="{color}" android:pathData="{data(parts)}" />' for color, parts in LINES)
    return f'''<?xml version="1.0" encoding="utf-8"?>
<!-- The title of the launch screens. Made by dm/android/tools/gen_title.py: change it there -->
<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="{W}dp" android:height="{H}dp" android:viewportWidth="{W}" android:viewportHeight="{H}">
{paths}
</vector>
'''


if __name__ == "__main__":
    if sys.argv[1:] == ["--check"]: sys.exit(0 if OUT.is_file() and OUT.read_text(encoding="utf-8") == xml() else "launch_title.xml is not what gen_title.py makes: run it")
    OUT.parent.mkdir(parents=True, exist_ok=True); OUT.write_text(xml(), encoding="utf-8")
