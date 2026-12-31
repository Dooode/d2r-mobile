package com.xiaoboluo.d2r;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// Finds the player's game files and says what is wrong with them. Used by the launch screens and by DmActivity, so both always mean the same folder.
// A folder with pre-built files has android/ (the import pack of dm/tools/d2rm_android.py) and data/ (the game's archives). android/ may be gone after the
// import. A folder with Nintendo Switch files has ExeFS/ and RomFS/data/. The app can build the import pack from it (PackJob), and then plays from it.
// Without this check a half-copied archive or a pack for the other game version crashes the game at once, without a message.
// Plain Java without Android classes: dm/android/tests/GameFolderTest.java
final class GameFolder {
    static final int NOTHING = 0, SOURCE = 1, BUILT = 2;                                       // kind
    static final int READY = 0, FIRST = 1, MISSING = 2, OLD = 3, BROKEN = 4, NO_ACCESS = 5, SEVERAL = 6, BUILD = 7, PAUSED = 8;    // situation. NO_ACCESS and PAUSED, a build that was stopped, are decided by the caller

    // Searched on every storage in this order, internal storage first. The first one is where the app creates its folders
    static final String[] PLACES = {"Download/Diablo 2 Mobile", "Diablo 2 Mobile", "Download/S2X/D2R Mobile", "S2X/D2R Mobile"};
    // Where the data folder alone used to be
    static final String OLD_DATA = "Download/data";
    private static final String PACK = "android", DATA = "data";

    // The archives every version needs, and their sizes in 1.0.34 and 1.0.35: the same tables as dm/host/romfs_validate.c, compared by the test
    static final String[] ARCHIVES = {
        "00-00000001.data", "00-00000002.data", "00-00000003.data", "00-00000004.data", "00-00000005.data", "00-00000006.data",
        "01-00000001.data", "01-00000002.data", "02-00000001.data", "02-00000002.data", "03-00000001.data", "03-00000002.data",
        "04-00000001.data", "04-00000002.data", "05-00000001.data", "05-00000002.data", "17-00000001.data", "17-00000002.data"};
    static final String[] VERSIONS = {"1.0.34", "1.0.35"}, BUILDS = {"94012", "95035"};
    // How ExeFS/main begins its build ID in each version: the same as in dm/tools/port_addr.py, compared by the test
    static final String[] PROGRAMS = {"db0507f36b84200ac05f75d76ed5026f", "721f42ea94fe5f6f1af00ba3836032a8"};
    static final long[][] SIZES = {
        {1073741824, 1073741821, 1026342790, 3664822, 391990840, 3794407, 344377972, 37189352, 368762692, 23206186, 251620752, 55071917,
            118831405, 8915855, 478931036, 92048235, 204495617, 4496514},
        {1073741824, 1073741821, 1026342790, 3664822, 392518366, 3794559, 344377972, 37205060, 368762692, 23213783, 251620752, 55071907,
            118831405, 8915612, 478931036, 92085048, 204495617, 4496514}};

    // The built files: in the player's folder, or already copied into the app (files/dm)
    static final class Pack {
        // The six modules: the same list as dm_boot in jni_android.c, which stops without one of them
        static final String[] NEEDED = {"pack_info.txt", "derived.tsv", "out/main.patched.bin", "out/main.fixups.tsv", "out/main.gates.tsv",
            "out/sdk.patched.bin", "out/sdk.fixups.tsv", "out/sdk.gates.tsv", "shaders", "overlay/overlay.manifest"};
        final File dir; final String text, product, made, version, missing;   // made: the app version they are for, as in Storages.WANTED. version: of the game, null when unknown. missing: the first file that isn't there

        private Pack(File dir) {
            this.dir = dir;
            text = read(new File(dir, "pack_info.txt")); product = line(text, "PRODUCT="); made = product + " " + contract(new File(dir, "overlay/overlay.manifest"));
            String build = line(read(new File(dir, "overlay/data/.build.config")), "build-name = "), v = null, m = null;
            for (int i = 0; i < BUILDS.length; i++) if (BUILDS[i].equals(build)) v = VERSIONS[i];
            for (String n : NEEDED) if (m == null && !new File(dir, n).exists()) m = n;
            version = v; missing = m;
        }
        // null when there is no such folder, or nothing of a pack in it
        static Pack at(File dir) { return new File(dir, "pack_info.txt").exists() || new File(dir, "out").exists() || new File(dir, "shaders").exists() ? new Pack(dir) : null; }

        boolean fits(String wanted) { return missing == null && wanted.equals(made); }

        // The first line of overlay.manifest: "DM_OVERLAY_V1 " and a code of the sources the touch pictures were made from (overlay_contract.py).
        // The app starts only with its own code, also when the product code is the same
        private static String contract(File manifest) {
            try (java.io.BufferedReader r = Files.newBufferedReader(manifest.toPath(), StandardCharsets.US_ASCII)) { String s = r.readLine(); return s != null && s.startsWith("DM_OVERLAY_V1 ") ? s.substring(14).trim() : ""; }
            catch (IOException e) { return ""; }
        }
    }

    final File folder, data;      // data = the folder with the archives, null when there is none
    final Pack pack;              // null when the folder has no built files
    final int kind;
    final boolean program;        // Nintendo Switch files: ExeFS is complete
    final String programVersion;  // and the game version it is from, null when this app doesn't know it
    final boolean manifest;       // Nintendo Switch files: build_manifest.psv is there, which only the build reads
    final int bad;                // archives that are missing or have the wrong size
    final boolean config;         // .build.config is there: computers hide it, so it is easily left out. romfs_link.h takes it without the dot too
    final String version;         // of the archives, null when they are of no version this app knows
    final Films films;            // null while the archives aren't complete

    private GameFolder(File folder, File data, Pack pack, int kind, boolean program) {
        this.folder = folder; this.data = data; this.pack = pack; this.kind = kind; this.program = program;
        programVersion = program ? programVersion(new File(folder, "ExeFS/main")) : null; manifest = kind == SOURCE && data != null && new File(data, "build_manifest.psv").isFile();
        config = data != null && (new File(data, ".build.config").isFile() || new File(data, "build.config").isFile());
        int best = -1, set = 0, there = 0;
        if (data != null) for (int v = 0; v < SIZES.length; v++) {
            int ok = 0; there = 0;
            for (int i = 0; i < ARCHIVES.length; i++) { File f = new File(data, ARCHIVES[i]); if (f.isFile()) there++; if (complete(f, SIZES[v][i])) ok++; }
            if (ok > best || ok == best && VERSIONS[v].equals(programVersion)) { best = ok; set = v; }   // half a copy can fit both
        }
        // All there, but most have other sizes: whole archives of another version, not a bad copy
        boolean other = there == ARCHIVES.length && best < ARCHIVES.length / 2;
        bad = other ? 0 : ARCHIVES.length - Math.max(0, best);
        version = other || best <= 0 ? null : VERSIONS[set];
        films = data != null && bad == 0 && version != null ? Films.look(data) : null;
    }

    private static String programVersion(File main) {
        byte[] b = new byte[80];
        try (java.io.DataInputStream in = new java.io.DataInputStream(new java.io.FileInputStream(main))) { in.readFully(b); } catch (IOException e) { return null; }
        StringBuilder id = new StringBuilder(); for (int i = 64; i < 80; i++) id.append(String.format("%02x", b[i]));
        for (int i = 0; i < PROGRAMS.length; i++) if (PROGRAMS[i].contentEquals(id)) return VERSIONS[i];
        return null;
    }

    // An archive may come with a table of zero ranges that were left out (hle_fs.c)
    private static boolean complete(File f, long size) {
        if (!f.isFile()) return false;
        File holes = new File(f.getPath() + ".holes");
        if (holes.isFile()) {
            String[] n = String.valueOf(read(holes)).trim().split("\\s+");
            try {
                if (n.length < 2 || !n[0].equals("size") || Long.parseLong(n[1]) != size) return false;
                for (int i = 3; i < n.length; i += 2) size -= Long.parseLong(n[i]);
            } catch (NumberFormatException e) { return false; }
        }
        return f.length() == size;
    }

    // What the folder contains. Accepts android, data, ExeFS or RomFS themselves too: choosing one level too deep is an easy mistake
    static GameFolder look(File f) {
        File up = f.getParentFile();
        String n = f.getName();
        boolean dump = n.equals("ExeFS") || n.equals("RomFS");   // RomFS has a data folder too, but alone it can't be played
        GameFolder here = lookAt(f), above = up != null && (dump || n.equals(PACK) || n.equals(DATA)) ? lookAt(up) : null;
        return above != null && (dump ? above.kind == SOURCE : here.kind == NOTHING && above.kind != NOTHING) ? above : here;
    }
    private static GameFolder lookAt(File f) {
        Pack pack = Pack.at(new File(f, PACK));
        File data = new File(f, DATA), dump = new File(f, "RomFS/data");
        boolean main = new File(f, "ExeFS/main").isFile(), sdk = new File(f, "ExeFS/sdk").isFile();
        if (pack == null && (main || sdk || new File(dump, ARCHIVES[0]).isFile())) return new GameFolder(f, dump.isDirectory() ? dump : null, null, SOURCE, main && sdk);
        boolean archives = hasArchives(data);
        return new GameFolder(f, archives ? data : null, pack, pack != null || archives ? BUILT : NOTHING, false);
    }
    private static boolean hasArchives(File data) { for (String a : ARCHIVES) if (new File(data, a).isFile()) return true; return false; }

    // The folder to play from, null when there is none. The best one wins: ready, then one to build from, then made for an older app, then incomplete.
    // Among equals the player's own choice comes first, then the search order. builds = this app can build; else Nintendo Switch files only count once
    // the files built from them are in the app
    static GameFolder find(List<File> storages, File chosen, Pack imported, String wanted, boolean builds) {
        List<GameFolder> all = new ArrayList<>();
        if (chosen != null) all.add(look(chosen));
        for (File s : storages) for (String p : PLACES) all.add(lookAt(new File(s, p)));
        for (File s : storages) {
            File old = new File(s, OLD_DATA);
            if (!hasArchives(old)) continue;
            File home = new File(s, PLACES[0]); Pack pack = null;
            for (String p : PLACES) { File f = new File(s, p); if (pack == null && f.isDirectory()) { pack = Pack.at(new File(f, PACK)); home = pack != null || !home.isDirectory() ? f : home; } }
            all.add(new GameFolder(home, old, pack, BUILT, false));
        }
        GameFolder best = null; int bestRank = 9;
        for (GameFolder f : all) {
            if (f.kind == NOTHING) continue;
            int s = situation(f, imported, wanted), rank = s == READY ? 0 : s == BUILD ? 1 : s == OLD ? 2 : f.data != null && f.pack != null ? 3 : 4;
            if (f.kind == SOURCE && s != READY && !builds) continue;
            if (rank < bestRank) { best = f; bestRank = rank; }
        }
        return best;
    }

    // Folders that are all ready to play, in the search order: with more than one the player is asked, once. A choice that is ready needs no question
    static List<GameFolder> several(List<File> storages, File chosen, Pack imported, String wanted) {
        List<GameFolder> out = new ArrayList<>();
        if (chosen != null) { GameFolder c = look(chosen); if (situation(c, imported, wanted) == READY) return List.of(c); }
        for (File s : storages) for (String p : PLACES) { GameFolder f = lookAt(new File(s, p)); if (situation(f, imported, wanted) == READY) out.add(f); }
        return out;
    }

    // The built files Play would use: those in the folder when they are newer to the app, else those already in it. null = none that fit this app
    static Pack use(GameFolder f, Pack imported, String wanted) {
        boolean have = imported != null && (imported.fits(wanted) || pushed(imported));
        if (f != null && f.pack != null && f.pack.fits(wanted) && !(have && f.pack.text.equals(imported.text))) return f.pack;
        return have ? imported : null;
    }
    // Put into the app directly during development: such files have no pack_info.txt and are not checked
    private static boolean pushed(Pack p) { return p.text == null && new File(p.dir, "out/main.patched.bin").exists(); }

    static int situation(GameFolder f, Pack imported, String wanted) {
        if (f == null || f.kind == NOTHING) return imported == null ? FIRST : MISSING;
        Pack use = use(f, imported, wanted);
        if (f.kind == SOURCE && (use == null || mixed(f, use))) return f.buildable() ? BUILD : BROKEN;
        if (use == null) {
            Pack p = f.pack != null ? f.pack : imported;
            return p != null && p.missing == null ? OLD : BROKEN;
        }
        if (f.data == null || f.bad > 0 || !f.config || f.version == null || mixed(f, use)) return BROKEN;
        return READY;
    }
    // Nintendo Switch files that are complete, of one version, and of one this app knows
    boolean buildable() { return kind == SOURCE && data != null && bad == 0 && config && manifest && version != null && version.equals(programVersion); }
    static boolean mixed(GameFolder f, Pack p) { return p != null && p.version != null && f.version != null && !p.version.equals(f.version); }

    // The folder Android's own folder window returned: "primary:Download/Diablo 2 Mobile", "1234-ABCD:Diablo 2 Mobile" or "raw:/storage/...".
    // storages = the window's name of each storage and where it is. null = not a folder this app can read
    static File fromWindow(String id, Map<String, File> storages) {
        int colon = id == null ? -1 : id.indexOf(':');
        if (colon < 0 || ("/" + id.substring(colon + 1) + "/").contains("/../")) return null;
        String storage = id.substring(0, colon), path = id.substring(colon + 1);
        if (storage.equals("raw")) { for (File s : storages.values()) if (inside(new File(path), s)) return new File(path); return null; }
        File s = storages.get(storage);
        return s == null ? null : path.isEmpty() ? s : new File(s, path);
    }
    static boolean inside(File f, File storage) { return (f.getPath() + "/").startsWith(storage.getPath() + "/"); }

    private static String read(File f) { try { return f.isFile() ? new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8) : null; } catch (IOException e) { return null; } }
    private static String line(String text, String start) {
        if (text != null) for (String l : text.split("\n")) if (l.startsWith(start)) return l.substring(start.length()).trim();
        return null;
    }
}
