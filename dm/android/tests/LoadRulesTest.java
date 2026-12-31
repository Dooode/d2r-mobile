package com.xiaoboluo.d2r;

public final class LoadRulesTest {
    private static void ok(boolean is, String what) { if (!is) throw new AssertionError(what); }
    public static void main(String[] args) {
        double before = -1;
        for (long ms = 0; ms <= 60000; ms += 100) { double g = LoadRules.gate(ms, 8000); ok(g > before || ms > 50000, "the gate never stands still or closes, " + ms); ok(g < .87, "and never opens fully by itself"); before = g; }
        ok(LoadRules.gate(0, 8000) == 0, "closed at first"); ok(LoadRules.gate(8000, 8000) > .75, "nearly open at the usual time");
        ok(!LoadRules.slow(15000, 4000) && LoadRules.slow(21000, 4000), "not slow before 20 s"); ok(!LoadRules.slow(29000, 15000) && LoadRules.slow(31000, 15000), "or twice the usual time");
        ok(LoadRules.usual(0, 9000) == 9000 && LoadRules.usual(9000, 6000) == 7000, "the last start counts most"); ok(LoadRules.usual(9000, 300000) == 9000 && LoadRules.usual(9000, 200) == 9000, "strange times are left out");
        ok(LoadRules.left(50, 100, 2000) == -1 && LoadRules.left(1, 100, 9000) == -1 && LoadRules.left(0, 100, 9000) == -1, "too early to say");
        ok(LoadRules.left(25, 100, 20000) == 60, "same speed for the rest"); ok(LoadRules.left(100, 100, 20000) == 0, "done");
        ok(LoadRules.left(3L << 30, 4L << 30, 60000) == 20, "sizes of gigabytes");
        ok(LoadRules.tens(10) == 0 && LoadRules.tens(11) == 20 && LoadRules.tens(20) == 20 && LoadRules.tens(60) == 60, "tens"); ok(LoadRules.minutes(61) == 1 && LoadRules.minutes(119) == 2, "minutes");
        ok(LoadRules.tip(0, 4) == 0 && LoadRules.tip(8000, 4) == 1 && LoadRules.tip(32000, 4) == 0, "tips in turn");
        ok(LoadRules.percent(0, 0) == 0 && LoadRules.percent(700L << 20, 700L << 20) == 100 && LoadRules.percent(1, 3) == 33, "percent");
        System.out.println("load rules: ok");
    }
}
