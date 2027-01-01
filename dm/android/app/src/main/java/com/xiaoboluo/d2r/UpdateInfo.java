package com.xiaoboluo.d2r;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// What a release says about itself: update.json, which scripts/sign_release.sh writes beside the APK. And the rules: when to suggest it, and which APK is right.
// The file comes from the network, so nothing in it is taken without a check. Its texts are only shown; no address and no file name comes from it, apart from
// the version number. Plain Java without Android classes: dm/android/tests/UpdateInfoTest.java
final class UpdateInfo {
    static final int MAX = 256 << 10; static final long MAX_APK = 1L << 30; private static final int LINES = 5, LONGEST = 200;
    static final String[] LANGUAGES = {"en", "zh", "es", "pt", "ko"};

    final String version, sha256, files, text; final int code; final long size;   // files: the built game files it works with, as in Storages.WANTED. text: all of update.json
    private final Map<String, List<String>> news = new LinkedHashMap<>(); private final Map<String, String> important = new LinkedHashMap<>();

    private UpdateInfo(String text) throws IOException {
        this.text = text; if (text.length() > MAX) throw new IOException("update.json is too long");
        Map<?, ?> all = map(new Json(text).all());
        if (number(all, "format") != 1) throw new IOException("update.json: another format");
        version = string(all, "version"); Matcher m = Pattern.compile("([1-9]\\d?)\\.(0|[1-9]\\d?)\\.(0|[1-9]\\d?)").matcher(version);
        code = (int) number(all, "code"); size = number(all, "size"); sha256 = string(all, "sha256"); files = string(all, "files");
        if (!m.matches() || code != Integer.parseInt(m.group(1)) * 10000 + Integer.parseInt(m.group(2)) * 100 + Integer.parseInt(m.group(3))) throw new IOException("update.json: version " + version + ", code " + code);
        if (size < 1 || size > MAX_APK || !sha256.matches("[0-9a-f]{64}") || !files.matches("[\\x20-\\x7e]{1,300}")) throw new IOException("update.json: size, SHA-256 or files");
        for (Map.Entry<?, ?> e : map(all.get("news")).entrySet()) {
            List<String> lines = new ArrayList<>(); if (!(e.getValue() instanceof List)) throw new IOException("update.json: news");
            for (Object o : (List<?>) e.getValue()) if (lines.size() < LINES) lines.add(shown(o));
            if (!lines.isEmpty()) news.put(String.valueOf(e.getKey()), lines);
        }
        if (!news.containsKey("en")) throw new IOException("update.json: no news in English");
        if (all.containsKey("important")) { for (Map.Entry<?, ?> e : map(all.get("important")).entrySet()) important.put(String.valueOf(e.getKey()), shown(e.getValue())); if (!important.containsKey("en")) throw new IOException("update.json: important, but not why"); }
    }
    static UpdateInfo read(String text) throws IOException { return new UpdateInfo(text); }

    List<String> news(String language) { return news.getOrDefault(language, news.get("en")); }
    boolean important() { return !important.isEmpty(); }
    String important(String language) { return important.getOrDefault(language, important.get("en")); }

    // ---- Rules ----
    boolean newer(int own) { return code > own; }
    boolean skipped(int skip) { return code <= skip && !important(); }
    // The line on the start screen. skip = the newest version the player doesn't want, 0 = none
    boolean offered(int own, int skip) { return newer(own) && !skipped(skip); }

    // An APK as Android reads it. keys: SHA-256 of the signing certificates
    static final class Apk {
        final String id, version; final long code; final Set<String> keys, past;   // past: the earlier keys it can prove, when its key has been changed
        Apk(String id, String version, long code, Set<String> keys, Set<String> past) { this.id = id; this.version = version; this.code = code; this.keys = keys; this.past = past; }
    }
    // What is wrong with the loaded APK, null = nothing. Android checks the ID and the key too, but only after the app was closed
    String wrong(Apk own, Apk loaded) {
        if (loaded == null) return "not an app";
        if (!loaded.id.equals(own.id)) return "it is " + loaded.id;
        if (loaded.code != code || !version.equals(loaded.version)) return "it is version " + loaded.version + " (" + loaded.code + ")";
        if (loaded.code <= own.code) return "it is not newer";
        if (own.keys.isEmpty() || !own.keys.equals(loaded.keys) && !(own.keys.size() == 1 && loaded.past.containsAll(own.keys))) return "it has another key";   // Android checks the proof
        return null;
    }

    // ---- Reading ----
    private static Map<?, ?> map(Object o) throws IOException { if (o instanceof Map) return (Map<?, ?>) o; throw new IOException("update.json: a list of names is missing"); }
    private static String string(Map<?, ?> m, String name) throws IOException { if (m.get(name) instanceof String) return (String) m.get(name); throw new IOException("update.json: " + name); }
    private static long number(Map<?, ?> m, String name) throws IOException { if (m.get(name) instanceof Long) return (Long) m.get(name); throw new IOException("update.json: " + name); }
    // One line of text without control characters or signs that turn the direction of writing
    private static String shown(Object o) throws IOException {
        if (!(o instanceof String)) throw new IOException("update.json: a text is missing");
        String s = ((String) o).replaceAll("\\s+", " ").replaceAll("\\p{C}", "").trim(); if (s.isEmpty()) throw new IOException("update.json: an empty text");
        return s.codePointCount(0, s.length()) <= LONGEST ? s : s.substring(0, s.offsetByCodePoints(0, LONGEST)).trim() + "…";
    }

    // Android has a reader of its own, but the tests run without Android. It takes everything JSON has, also what update.json doesn't use today: this version has to
    // find its way to every later one, so what it doesn't know must not stop it. Whole numbers are Long, other numbers stay text that nobody asks for
    private static final class Other { final String text; private Other(String text) { this.text = text; } static Other of(String text) { return new Other(text); } }   // true, false, null, 1.5
    private static final class Json {
        private final String s; private int at;
        Json(String s) { this.s = s; }
        Object all() throws IOException { Object o = value(0); space(); if (at != s.length()) throw bad(); return o; }
        private IOException bad() { return new IOException("update.json is broken at " + at); }
        private void space() { while (at < s.length() && " \t\r\n".indexOf(s.charAt(at)) >= 0) at++; }
        private char next() throws IOException { space(); if (at >= s.length()) throw bad(); return s.charAt(at); }
        private boolean is(char c) throws IOException { if (next() != c) return false; at++; return true; }
        private Object value(int depth) throws IOException {
            char c = next(); if (depth > 30) throw bad();
            if (c == '"') return text();
            if (c == '{') {
                at++; Map<String, Object> m = new LinkedHashMap<>(); if (is('}')) return m;
                do { if (next() != '"') throw bad(); String name = text(); if (!is(':') || m.containsKey(name)) throw bad(); m.put(name, value(depth + 1)); } while (is(','));
                if (!is('}')) throw bad();
                return m;
            }
            if (c == '[') {
                at++; List<Object> l = new ArrayList<>(); if (is(']')) return l;
                do l.add(value(depth + 1)); while (is(','));
                if (!is(']')) throw bad();
                return l;
            }
            int from = at; while (at < s.length() && "+-.".indexOf(s.charAt(at)) >= 0 || at < s.length() && Character.isLetterOrDigit(s.charAt(at))) at++;
            String t = s.substring(from, at); if (t.matches("true|false|null")) return Other.of(t);
            if (!t.matches("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][-+]?[0-9]+)?")) throw bad();
            return t.matches("-?[0-9]{1,18}") ? (Object) Long.parseLong(t) : Other.of(t);
        }
        private String text() throws IOException {
            StringBuilder b = new StringBuilder(); at++;
            for (; at < s.length(); at++) {
                char c = s.charAt(at);
                if (c == '"') { at++; return b.toString(); }
                if (c < ' ') throw bad();
                if (c != '\\') { b.append(c); continue; }
                if (++at >= s.length()) throw bad();
                int i = "\"\\/bfnrt".indexOf(c = s.charAt(at));
                if (i >= 0) b.append("\"\\/\b\f\n\r\t".charAt(i));
                else if (c == 'u' && at + 4 < s.length() && s.substring(at + 1, at + 5).matches("[0-9a-fA-F]{4}")) { b.append((char) Integer.parseInt(s.substring(at + 1, at + 5), 16)); at += 4; }
                else throw bad();
            }
            throw bad();
        }
    }
}
