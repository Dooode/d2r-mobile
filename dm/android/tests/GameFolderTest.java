package com.xiaoboluo.d2r;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Every situation of the launch screens, the search order, and what Android's folder window returns. Run from the repository root
public final class GameFolderTest {
    private static int checks;
    private static void check(boolean ok, String what) { checks++; if (!ok) throw new AssertionError(what); }
    private static final String CODE = "ab12", P = "3.3.94012-r46 " + CODE, OLD = "3.3.94012-r45 " + CODE;

    private static void write(File f, String s) throws IOException { f.getParentFile().mkdirs(); Files.write(f.toPath(), s.getBytes(StandardCharsets.UTF_8)); }
    private static File size(File f, long n) throws IOException { f.getParentFile().mkdirs(); try (RandomAccessFile r = new RandomAccessFile(f, "rw")) { r.setLength(n); } return f; }   // takes no space on the disk
    private static File data(File d, int version) throws IOException { for (int i = 0; i < 18; i++) size(new File(d, GameFolder.ARCHIVES[i]), GameFolder.SIZES[version][i]); write(new File(d, ".build.config"), "x"); return d; }
    private static File pack(File d, String product, int version, String made) throws IOException {
        for (String n : GameFolder.Pack.NEEDED) if (!n.equals("pack_info.txt")) write(new File(d, n.equals("shaders") ? "shaders/0.xgs" : n), "x");
        if (version >= 0) write(new File(d, "overlay/data/.build.config"), "# x\nbuild-name = " + GameFolder.BUILDS[version] + "\nbuild-uid = osi\n");
        write(new File(d, "overlay/overlay.manifest"), "DM_OVERLAY_V1 " + product.split(" ")[1] + "\n00 ctrl_touch\n");
        write(new File(d, "pack_info.txt"), "PRODUCT=" + product.split(" ")[0] + "\nTARGET=android\nMADE=" + made + "\n");
        return d;
    }
    private static void delete(File f) { File[] l = f.listFiles(); if (l != null) for (File c : l) delete(c); f.delete(); }

    private static File base; private static int n;
    private static File fresh() { File f = new File(base, "t" + n++); f.mkdirs(); return f; }
    private static int at(GameFolder f, GameFolder.Pack imported) { return GameFolder.situation(f, imported, P); }

    static void tables() throws IOException {
        String c = new String(Files.readAllBytes(new File("dm/host/romfs_validate.c").toPath()), StandardCharsets.UTF_8);
        List<String> names = new ArrayList<>(), sizes = new ArrayList<>(), mine = new ArrayList<>();
        Matcher m = Pattern.compile("\"(\\d\\d-\\d{8}\\.data)\"").matcher(c.substring(c.indexOf("*need[]"), c.indexOf("};", c.indexOf("*need[]")))); while (m.find()) names.add(m.group(1));
        m = Pattern.compile("\\d{5,}").matcher(c.substring(c.indexOf("sizes[][18] = {"), c.indexOf("}};", c.indexOf("sizes[][18]")))); while (m.find()) sizes.add(m.group());
        for (long[] v : GameFolder.SIZES) for (long s : v) mine.add(String.valueOf(s));
        check(names.equals(List.of(GameFolder.ARCHIVES)) && names.size() == 18, "same archives as romfs_validate.c");
        check(sizes.equals(mine), "same sizes as romfs_validate.c, as many versions");
        String jni = new String(Files.readAllBytes(new File("dm/android/jni_android.c").toPath()), StandardCharsets.UTF_8); int at = jni.indexOf("modules[] = {"); List<String> modules = new ArrayList<>();
        java.util.regex.Matcher q = java.util.regex.Pattern.compile("\"([^\"]+)\"").matcher(jni.substring(at, jni.indexOf("}", at))); while (q.find()) modules.add("out/" + q.group(1));
        List<String> out = new ArrayList<>(); for (String n : GameFolder.Pack.NEEDED) if (n.startsWith("out/")) out.add(n);
        check(modules.size() == 6 && out.equals(modules), "same program files as jni_android.c");
    }

    static void situations() throws IOException {
        File app = fresh(), dm = new File(app, "dm");
        check(at(null, null) == GameFolder.FIRST && GameFolder.Pack.at(dm) == null, "nothing anywhere: first start");
        File g = fresh(); pack(new File(g, "android"), P, 1, "a");
        check(at(GameFolder.look(g), null) == GameFolder.BROKEN, "no data folder");
        data(new File(g, "data"), 1);
        GameFolder f = GameFolder.look(g);
        check(f.kind == GameFolder.BUILT && f.version.equals("1.0.35") && f.bad == 0 && f.pack.version.equals("1.0.35") && at(f, null) == GameFolder.READY, "complete: ready");
        check(GameFolder.use(f, null, P) == f.pack, "its built files are used");
        // Copied into the app, then android deleted
        GameFolder.Pack in = GameFolder.Pack.at(pack(dm, P, 1, "a"));
        check(GameFolder.use(f, in, P) == in, "the same ones are in the app already: nothing to copy");
        check(GameFolder.use(f, GameFolder.Pack.at(pack(fresh(), P, 1, "earlier")), P) == f.pack, "others are in the app: copied again");
        delete(new File(g, "android")); f = GameFolder.look(g);
        check(f.pack == null && at(f, in) == GameFolder.READY && at(f, null) == GameFolder.BROKEN, "android deleted after the import: still ready; never imported: not");
        check(at(null, in) == GameFolder.MISSING, "folder gone: missing");
        // Made for another version of the app
        GameFolder.Pack old = GameFolder.Pack.at(pack(fresh(), OLD, 1, "a"));
        check(at(f, old) == GameFolder.OLD, "app updated, the files in it are old");
        pack(new File(g, "android"), OLD, 1, "b"); f = GameFolder.look(g);
        check(at(f, null) == GameFolder.OLD && at(f, old) == GameFolder.OLD, "old files in the folder");
        check(at(f, in) == GameFolder.READY && GameFolder.use(f, in, P) == in, "old files in the folder don't matter when good ones are in the app");
        // Half copied
        for (String n : new String[] { "pack_info.txt", "shaders", "out/sdk.patched.bin", "overlay/overlay.manifest", "derived.tsv" }) {
            File h = fresh(); data(new File(h, "data"), 1); pack(new File(h, "android"), P, 1, "a"); delete(new File(h, "android/" + n));
            GameFolder half = GameFolder.look(h);
            check(at(half, null) == GameFolder.BROKEN && half.pack.missing.equals(n), "half copied: " + n + " is named");
            check(at(half, in) == GameFolder.READY && GameFolder.use(half, in, P) == in, "half copied, good ones in the app: " + n);
        }
        // The other game version
        File q = fresh(); data(new File(q, "data"), 1); pack(new File(q, "android"), P, 1, "a"); File hidden = new File(q, "data/.build.config");
        check(at(GameFolder.look(q), null) == GameFolder.READY && GameFolder.look(q).config, "with .build.config");
        hidden.renameTo(new File(q, "data/build.config")); check(at(GameFolder.look(q), null) == GameFolder.READY, "saved without the dot: the app links it with the dot");
        delete(new File(q, "data/build.config")); check(at(GameFolder.look(q), null) == GameFolder.BROKEN && GameFolder.look(q).bad == 0, "the hidden .build.config was left out");
        File t = fresh(); data(new File(t, "data"), 1); pack(new File(t, "android"), "3.3.94012-r46 cd34", 1, "a");
        check(at(GameFolder.look(t), null) == GameFolder.OLD, "same product code, but touch pictures of another app version");
        write(new File(t, "android/overlay/overlay.manifest"), ""); check(at(GameFolder.look(t), null) == GameFolder.OLD, "an empty manifest");
        File x = fresh(); data(new File(x, "data"), 0); pack(new File(x, "android"), P, 1, "a"); f = GameFolder.look(x);
        check(f.version.equals("1.0.34") && f.bad == 0 && at(f, null) == GameFolder.BROKEN && GameFolder.mixed(f, f.pack), "built for 1.0.35, archives of 1.0.34");
        File y = fresh(); data(new File(y, "data"), 0); pack(new File(y, "android"), P, -1, "a");
        check(at(GameFolder.look(y), null) == GameFolder.READY, "a pack that doesn't say its game version isn't refused");
        // Put in directly by a developer
        File dev = fresh(); write(new File(dev, "out/main.patched.bin"), "x"); GameFolder.Pack pushed = GameFolder.Pack.at(dev);
        delete(new File(x, "android"));
        check(at(GameFolder.look(x), pushed) == GameFolder.READY && at(null, pushed) == GameFolder.MISSING, "developer's files are not checked");
    }

    static void archives() throws IOException {
        File g = fresh(), d = data(new File(g, "data"), 1); GameFolder.Pack in = GameFolder.Pack.at(pack(fresh(), P, 1, "a"));
        size(new File(d, "00-00000002.data"), 5_000_000); GameFolder f = GameFolder.look(g);
        check(f.bad == 1 && f.version.equals("1.0.35") && at(f, in) == GameFolder.BROKEN, "one archive half copied");
        new File(d, "00-00000002.data").delete(); new File(d, "17-00000001.data").delete();
        check(GameFolder.look(g).bad == 2, "two are missing");
        data(d, 1); size(new File(d, "01-00000002.data"), GameFolder.SIZES[0][7]);
        check(GameFolder.look(g).bad == 1, "one archive of the other version");
        for (int i = 0; i < 18; i++) size(new File(d, GameFolder.ARCHIVES[i]), 1000 + i);
        f = GameFolder.look(g); check(f.bad == 0 && f.version == null && at(f, in) == GameFolder.BROKEN, "whole archives of a version nobody knows");
        // Zero ranges left out
        data(d, 1); File a = new File(d, "00-00000001.data"); size(a, 1073741824 - 300); write(new File(d, "00-00000001.data.holes"), "size 1073741824\n100 200\n5000 100\n");
        check(GameFolder.look(g).bad == 0, "with a table of left out ranges");
        write(new File(d, "00-00000001.data.holes"), "size 1073741824\n100 200\n"); check(GameFolder.look(g).bad == 1, "table and size don't match");
        write(new File(d, "00-00000001.data.holes"), "nonsense"); check(GameFolder.look(g).bad == 1, "damaged table");
        // What a Mac leaves on an SD card
        File m = fresh(); for (String n : GameFolder.ARCHIVES) write(new File(m, "data/._" + n), "x");
        check(GameFolder.look(m).kind == GameFolder.NOTHING, "only a Mac's extra files: nothing");
    }

    private static void program(File exe, int version) throws IOException {
        byte[] b = new byte[200]; String id = GameFolder.PROGRAMS[version]; for (int i = 0; i < 16; i++) b[64 + i] = (byte) Integer.parseInt(id.substring(2 * i, 2 * i + 2), 16);
        write(new File(exe, "sdk"), "x"); Files.write(new File(exe, "main").toPath(), b);
    }
    private static File source(File d, int version) throws IOException { program(new File(d, "ExeFS"), version); data(new File(d, "RomFS/data"), version); write(new File(d, "RomFS/data/build_manifest.psv"), "x"); return d; }

    // Nintendo Switch files: the app builds from them, and then plays from them
    static void building() throws IOException {
        String ports = new String(Files.readAllBytes(new File("dm/tools/port_addr.py").toPath()), StandardCharsets.UTF_8);
        for (String id : GameFolder.PROGRAMS) check(ports.contains("'" + id + "'"), "the build knows this program too: " + id);
        File s = source(fresh(), 1); GameFolder f = GameFolder.look(s); GameFolder.Pack in = GameFolder.Pack.at(pack(fresh(), P, 1, "a")), old = GameFolder.Pack.at(pack(fresh(), OLD, 1, "a")), other = GameFolder.Pack.at(pack(fresh(), P, 0, "a"));
        check(f.buildable() && f.programVersion.equals("1.0.35") && at(f, null) == GameFolder.BUILD, "complete: can be built");
        check(at(f, in) == GameFolder.READY && GameFolder.use(f, in, P) == in, "built: ready, with the archives in RomFS");
        check(at(f, old) == GameFolder.BUILD && at(f, other) == GameFolder.BUILD, "app updated, or built from the other version: build again");
        for (String n : new String[] { "ExeFS/main", "ExeFS/sdk", "RomFS/data/build_manifest.psv", "RomFS/data/.build.config", "RomFS/data/00-00000004.data" }) {
            File h = source(fresh(), 1); delete(new File(h, n)); f = GameFolder.look(h);
            check(!f.buildable() && at(f, null) == GameFolder.BROKEN, "can't be built without " + n);
            check((at(f, in) == GameFolder.READY) == (n.startsWith("ExeFS") || n.endsWith("psv")), "but played, once it is built, unless the game needs it: " + n);
        }
        File m = source(fresh(), 1); program(new File(m, "ExeFS"), 0); f = GameFolder.look(m);
        check(!f.buildable() && f.programVersion.equals("1.0.34") && f.version.equals("1.0.35"), "program and archives of two versions");
        write(new File(m, "ExeFS/main"), "short"); f = GameFolder.look(m); check(f.program && f.programVersion == null && !f.buildable(), "a program this app doesn't know");
        File half = source(fresh(), 1); for (int i = 1; i < GameFolder.ARCHIVES.length; i++) delete(new File(half, "RomFS/data/" + GameFolder.ARCHIVES[i]));
        f = GameFolder.look(half); check(f.bad == 17 && f.version.equals("1.0.35"), "the first archive is the same in both versions, so the program decides");
        // The search
        File phone = fresh(), card = fresh(); List<File> all = List.of(phone, card); File g = source(new File(phone, GameFolder.PLACES[2]), 1);
        check(GameFolder.find(all, null, null, P, false) == null, "an app that can't build doesn't mention them");
        check(GameFolder.find(all, null, null, P, true).folder.equals(g) && GameFolder.find(all, null, in, P, false).folder.equals(g), "found: to build, or built");
        File b = new File(card, GameFolder.PLACES[3]); pack(new File(b, "android"), OLD, 1, "a"); data(new File(b, "data"), 1);
        check(GameFolder.find(all, null, null, P, true).folder.equals(g) && GameFolder.find(all, null, null, P, false).folder.equals(b), "building goes before files for an older app");
        pack(new File(b, "android"), P, 1, "a"); check(GameFolder.find(all, null, null, P, true).folder.equals(b), "ready goes before building");
        delete(new File(g, "ExeFS/main")); delete(b); check(at(GameFolder.find(all, null, null, P, true), null) == GameFolder.BROKEN, "incomplete ones are mentioned too");
        check(GameFolder.several(all, null, in, P).size() == 1, "one folder that is ready");
    }

    static void kinds() throws IOException {
        File s = fresh(); write(new File(s, "ExeFS/main"), "x"); write(new File(s, "ExeFS/sdk"), "x"); data(new File(s, "RomFS/data"), 0);
        GameFolder f = GameFolder.look(s);
        check(f.kind == GameFolder.SOURCE && f.program && f.bad == 0 && f.version.equals("1.0.34"), "Nintendo Switch files");
        for (String sub : new String[] { "ExeFS", "RomFS" }) check(GameFolder.look(new File(s, sub)).folder.equals(s), "one level too deep: " + sub);
        new File(s, "ExeFS/sdk").delete(); check(!GameFolder.look(s).program && GameFolder.look(s).kind == GameFolder.SOURCE, "program incomplete");
        File b = fresh(); pack(new File(b, "android"), P, 1, "a"); data(new File(b, "data"), 1);
        for (String sub : new String[] { "android", "data" }) check(GameFolder.look(new File(b, sub)).folder.equals(b), "one level too deep: " + sub);
        check(GameFolder.look(new File(b, "android/shaders")).kind == GameFolder.NOTHING, "deeper: nothing");
        File e = fresh(); write(new File(e, "photo.jpg"), "x"); check(GameFolder.look(e).kind == GameFolder.NOTHING && GameFolder.look(new File(e, "gone")).kind == GameFolder.NOTHING, "pictures, or no folder at all");
    }

    static void search() throws IOException {
        File phone = fresh(), card = fresh(); List<File> all = List.of(phone, card);
        GameFolder.Pack in = GameFolder.Pack.at(pack(fresh(), P, 1, "a"));
        check(GameFolder.find(all, null, null, P, false) == null && GameFolder.find(all, new File(phone, "gone"), in, P, false) == null, "nothing to find");
        // From the last place to the first: each one found wins over those before it
        data(new File(phone, "Download/data"), 1);
        GameFolder f = GameFolder.find(all, null, in, P, false);
        check(f.data.equals(new File(phone, "Download/data")) && f.folder.equals(new File(phone, "Download/Diablo 2 Mobile")) && at(f, in) == GameFolder.READY, "the data folder alone, as in early versions");
        new File(phone, "Download/S2X/D2R Mobile").mkdirs();
        check(GameFolder.find(all, null, in, P, false).folder.equals(new File(phone, "Download/S2X/D2R Mobile")), "with the folder that exists");
        pack(new File(phone, "Download/S2X/D2R Mobile/android"), P, 1, "b");
        f = GameFolder.find(all, null, null, P, false); check(at(f, null) == GameFolder.READY && f.data.equals(new File(phone, "Download/data")), "built files there, data in the early place");
        for (File s : List.of(card, phone)) for (int i = GameFolder.PLACES.length - 1; i >= 0; i--) {
            File g = new File(s, GameFolder.PLACES[i]); pack(new File(g, "android"), P, 1, "a"); data(new File(g, "data"), 1);
            check(GameFolder.find(all, null, null, P, false).folder.equals(g), "search order: " + GameFolder.PLACES[i] + (s == card ? " on the card" : ""));
        }
        check(GameFolder.several(all, null, null, P).size() == 8 && GameFolder.several(all, null, null, P).get(0).folder.equals(new File(phone, GameFolder.PLACES[0])), "all are ready: the player is asked, in the search order");
        check(GameFolder.several(all, new File(card, GameFolder.PLACES[1]), null, P).size() == 1, "chosen: not asked again");
        check(GameFolder.several(List.of(fresh()), null, null, P).isEmpty() && GameFolder.several(all, new File(phone, "gone"), null, P).size() == 8, "none, and a choice that is gone");
        // The player's own choice, unless it can't be played and another can
        File own = new File(card, "My Games/D2"); pack(new File(own, "android"), P, 1, "a"); data(new File(own, "data"), 1);
        check(GameFolder.find(all, own, null, P, false).folder.equals(own) && GameFolder.find(all, new File(own, "data"), null, P, false).folder.equals(own), "own choice first");
        new File(own, "data/00-00000001.data").delete();
        check(GameFolder.find(all, own, null, P, false).folder.equals(new File(phone, GameFolder.PLACES[0])), "own choice incomplete, another one ready");
        check(GameFolder.find(List.of(fresh()), own, null, P, false).folder.equals(own), "own choice incomplete, nothing else");
    }

    static void window() {
        Map<String, File> s = new LinkedHashMap<>(); s.put("primary", new File("/storage/emulated/0")); s.put("1234-ABCD", new File("/storage/1234-ABCD"));
        String[][] t = { { "primary:Download/Diablo 2 Mobile", "/storage/emulated/0/Download/Diablo 2 Mobile" }, { "1234-ABCD:Diablo 2 Mobile", "/storage/1234-ABCD/Diablo 2 Mobile" },
            { "1234-ABCD:", "/storage/1234-ABCD" }, { "raw:/storage/emulated/0/Download/x", "/storage/emulated/0/Download/x" }, { "raw:/data/data/x", null }, { "raw:/storage/emulated/01", null },
            { "9999-0000:x", null }, { "primary:a/../../b", null }, { "msd:42", null }, { "home:x", null }, { "nonsense", null }, { null, null } };
        for (String[] x : t) { File f = GameFolder.fromWindow(x[0], s); check(java.util.Objects.equals(f == null ? null : f.getPath(), x[1]), "folder window: " + x[0]); }
    }

    public static void main(String[] a) throws IOException {
        if (a.length > 0) { for (String p : a) { GameFolder f = GameFolder.look(new File(p)); System.out.println(p + ": kind " + f.kind + ", version " + f.version + ", bad " + f.bad + ", program " + f.program); } return; }   // look at real folders
        base = Files.createTempDirectory("dm-game-folder").toFile();
        try { tables(); situations(); archives(); kinds(); building(); search(); window(); } finally { delete(base); }
        System.out.println("GameFolderTest OK, checks=" + checks);
    }
}
