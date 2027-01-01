package com.xiaoboluo.d2r;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;
import java.util.Set;

// update.json: what is taken, what is refused, and the rules for suggesting a version and for the loaded APK. With a path, it reads the file that the release
// script has written (scripts/sign_release_test.sh)
public final class UpdateInfoTest {
    private static int checks;
    private static void check(boolean ok, String what) { checks++; if (!ok) throw new AssertionError(what); }
    private static final String SUM = "0123456789abcdef".repeat(4), GOOD = "{\"format\": 1, \"version\": \"2.5.0\", \"code\": 20500, \"size\": 44734939, \"sha256\": \"" + SUM + "\", \"files\": \"0ef78518 DM_OVERLAY_abc\",\n"
        + " \"news\": {\"en\": [\"Smoother fights\", \"A \\\"second\\\" line \\u00e9\"], \"ko\": [\"\uc804\ud22c\"]}}";
    private static UpdateInfo read(String s) throws IOException { return UpdateInfo.read(s); }
    private static void refused(String s, String what) { boolean no = false; try { UpdateInfo.read(s); } catch (IOException e) { no = true; } check(no, "refused: " + what); }

    public static void main(String[] a) throws IOException {
        UpdateInfo i = read(GOOD);
        check(i.version.equals("2.5.0") && i.code == 20500 && i.size == 44734939 && i.sha256.equals(SUM) && i.files.equals("0ef78518 DM_OVERLAY_abc") && i.text.equals(GOOD), "read");
        check(i.news("en").equals(List.of("Smoother fights", "A \"second\" line \u00e9")) && i.news("ko").equals(List.of("\uc804\ud22c")) && i.news("es").equals(i.news("en")), "texts, English where a language is missing");
        check(!i.important(), "not important");

        // ---- Nothing half right ----
        for (int n = 0; n < GOOD.length(); n++) refused(GOOD.substring(0, n), "the first " + n + " characters");
        refused("<!DOCTYPE html><html>Not Found</html>", "a page instead of the file"); refused(GOOD + "x", "something behind it"); refused("[" + GOOD + "]", "a list"); refused("[".repeat(5000), "deep"); refused(" ".repeat(UpdateInfo.MAX) + GOOD, "too long");
        for (String[] c : new String[][] { {"\"format\": 1", "\"format\": 2"}, {"\"format\": 1", "\"format\": \"1\""}, {"20500", "20501"}, {"20500", "-20500"}, {"20500", "20500.0"}, {"2.5.0", "2.5"}, {"2.5.0", "2.05.0"}, {"2.5.0", "2.5.0/../.."}, {"2.5.0", "latest"}, {"44734939", "0"}, {"44734939", "999999999999"}, {"44734939", "99999999999999999999"},
            {SUM, SUM.substring(1)}, {SUM, SUM.toUpperCase()}, {SUM, "../../../../" + SUM.substring(12)}, {"0ef78518 DM_OVERLAY_abc", ""}, {"0ef78518 DM_OVERLAY_abc", "a b\\nc"}, {"\"en\"", "\"fr\""}, {"[\"Smoother fights\", \"A \\\"second\\\" line \\u00e9\"]", "[]"}, {"[\"Smoother fights\"", "[7"}, {"Smoother fights", "\\u0000\\n"}, {"\"size\"", "\"code\""}, {"\"news\"", "\"old\""}, {"Smoother", "Smo\\xother"} })
            { check(GOOD.contains(c[0]), "the test itself: " + c[0]); refused(GOOD.replace(c[0], c[1]), c[1]); }
        UpdateInfo odd = read(GOOD.replace("Smoother fights", "a\\n\\tb\\u202ec" + "x".repeat(500)).replace("\"format\"", "\"later\": {\"x\": [1, 2]}, \"format\""));
        check(odd.news("en").get(0).startsWith("a bcxxx") && odd.news("en").get(0).length() == 201, "one line, no signs that turn the text, not endless; unknown names don't matter");
        check(read(GOOD.replace("\"Smoother fights\"", "\"1\",\"2\",\"3\",\"4\",\"5\",\"6\"")).news("en").size() == 5, "five lines at most");

        // ---- When to suggest it ----
        check(i.offered(20400, 0) && !i.offered(20500, 0) && !i.offered(20600, 0), "older, same and newer app");
        check(!i.offered(20400, 20500) && i.offered(20400, 20401) && i.skipped(20500) && !i.skipped(20401), "skipped: this version, until the one after");
        UpdateInfo must = read(GOOD.replace("\"news\"", "\"important\": {\"en\": \"Characters could get lost\"}, \"news\"")); check(must.important() && must.offered(20400, 20500) && !must.skipped(20500) && must.important("zh").equals("Characters could get lost"), "an important one can't be skipped");
        refused(GOOD.replace("\"news\"", "\"important\": {}, \"news\""), "important without a reason");

        // ---- The loaded APK ----
        UpdateInfo.Apk own = new UpdateInfo.Apk("a.b", "2.4.0", 20400, Set.of("k1"), Set.of());
        check(i.wrong(own, new UpdateInfo.Apk("a.b", "2.5.0", 20500, Set.of("k1"), Set.of())) == null, "the right one");
        check(i.wrong(own, null) != null && i.wrong(own, new UpdateInfo.Apk("a.c", "2.5.0", 20500, Set.of("k1"), Set.of())) != null && i.wrong(own, new UpdateInfo.Apk("a.b", "2.5.0", 20500, Set.of("k2"), Set.of())) != null && i.wrong(own, new UpdateInfo.Apk("a.b", "2.5.0", 20500, Set.of("k1", "k2"), Set.of())) != null && i.wrong(own, new UpdateInfo.Apk("a.b", "2.5.0", 20500, Set.of(), Set.of())) != null, "no app, another app, another key, one key more, none");
        check(i.wrong(own, new UpdateInfo.Apk("a.b", "2.4.0", 20400, Set.of("k1"), Set.of())) != null && i.wrong(new UpdateInfo.Apk("a.b", "2.5.0", 20500, Set.of("k1"), Set.of()), new UpdateInfo.Apk("a.b", "2.5.0", 20500, Set.of("k1"), Set.of())) != null && i.wrong(new UpdateInfo.Apk("a.b", "2.4.0", 20400, Set.of(), Set.of()), new UpdateInfo.Apk("a.b", "2.5.0", 20500, Set.of(), Set.of())) != null, "another version than promised, not newer, no key at all");

        UpdateInfo.Apk changed = new UpdateInfo.Apk("a.b", "2.5.0", 20500, Set.of("k2"), Set.of("k1", "k2"));
        check(i.wrong(own, changed) == null && i.wrong(own, new UpdateInfo.Apk("a.b", "2.5.0", 20500, Set.of("k2"), Set.of("k0", "k2"))) != null && i.wrong(new UpdateInfo.Apk("a.b", "2.4.0", 20400, Set.of("k1", "k3"), Set.of()), changed) != null && i.wrong(new UpdateInfo.Apk("a.b", "2.4.0", 20400, Set.of(), Set.of()), changed) != null, "a changed key, with and without the proof");

        // ---- What later versions may write into it: this one has to find them all ----
        for (String x : new String[] { "true", "false", "null", "-1", "0", "1.5", "-2.5e+10", "123456789012345678901234567890", "\"text\"", "{}", "[]", "[1, [2, [3, [4, [5, [6, {\"a\": null}]]]]]]", "{\"min\": {\"android\": 31, \"of\": [true, {\"b\": {\"c\": {\"d\": {}}}}]}}" })
            for (String at : new String[] { "\"version\"", "\"news\"" }) check(read(GOOD.replace(at, "\"later\": " + x + ", " + at)).code == i.code, "with a field of later versions: " + x);
        check(read(GOOD.replaceAll("\"files\": \"[^\"]*\"", "\"files\": \"4.0 r60 abc more\"")).files.equals("4.0 r60 abc more"), "another way to name the game files");
        for (String x : new String[] { "tru", "True", "01", "1.", ".5", "+1", "--1", "1e", "NaN", "-", "0x10", "1 2" }) refused(GOOD.replace("\"news\"", "\"later\": " + x + ", \"news\""), "not JSON: " + x);
        for (String f : new String[] { "code", "size" }) for (String x : new String[] { "true", "null", "1.5", "-5" }) refused(GOOD.replaceAll("\"" + f + "\": \\d+", "\"" + f + "\": " + x), f + " " + x);

        if (a.length > 0) { UpdateInfo f = read(new String(Files.readAllBytes(Paths.get(a[0])), StandardCharsets.UTF_8)); for (String l : UpdateInfo.LANGUAGES) check(l.equals("en") || f.news(l) != f.news("en"), "the release script's file: " + l); System.out.println("update.json of " + f.version + ", " + f.size + " bytes, for " + f.files); }
        System.out.println("UpdateInfoTest: " + checks + " checks");
    }
}
