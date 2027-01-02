package com.xiaoboluo.d2r;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

/** 只在临时目录里造假存档，不碰玩家目录。 | Builds fake saves in a temporary directory only; never touches a player's directory. */
public final class SaveTransferTest {
    private static int checks;
    private static final String VAULT = "ModernSharedStashSoftCoreV2.swvault";
    // By the name on disk: on a Mac, exists() is also true for a name that differs only in case
    private static boolean has(File dir, String name) { String[] names = dir.list(); return names != null && java.util.Arrays.asList(names).contains(name); }
    private static void check(boolean value, String label) { ++checks; if (!value) throw new AssertionError(label); }
    // Saves, stashes and Chronicle files get the header the import checks for; read() takes it off again
    private static int head(String name) { return name.endsWith(".d2s") ? 16 : name.endsWith(".d2i") ? 68 : name.endsWith(".swvault") ? 14 : 0; }
    private static byte[] file(String name, String text) {
        byte[] body = text.getBytes(StandardCharsets.UTF_8); int h = head(name);
        java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(h + body.length).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        if (h == 16) b.putInt(0xaa55aa55).putInt(0x69).putInt(h + body.length);
        if (h == 68) b.putInt(0xaa55aa55).putInt(2).putInt(0x69).putInt(5000).putInt(h + body.length);
        if (h == 14) b.put("SWVT".getBytes(StandardCharsets.US_ASCII)).putShort((short) 1).putShort((short) 1).putInt(0).putShort((short) body.length);
        b.position(h); b.put(body); return b.array();
    }
    private static String body(String name, byte[] data) { int h = head(name); return new String(data, h, data.length - h, StandardCharsets.UTF_8); }
    private static void raw(File f, byte[] data) throws IOException { f.getParentFile().mkdirs(); Files.write(f.toPath(), data); }
    private static void write(File f, String text) throws IOException { raw(f, file(f.getName(), text)); }
    private static String read(File f) throws IOException { return body(f.getName(), Files.readAllBytes(f.toPath())); }
    private static byte[] cut(byte[] d, int n) { return java.util.Arrays.copyOf(d, d.length - n); }
    private static int inbox(File save) { String[] l = new File(save, "_cloudinbox").list(); return l == null ? 0 : l.length; }
    private static final String STASH = "ModernSharedStashSoftCoreV2/ModernSharedStashSoftCoreV2.d2i";
    // Every file below dir with its contents. The time in the name of an inbox entry and in its pack is left out
    private static java.util.TreeMap<String, String> tree(File dir) throws IOException { java.util.TreeMap<String, String> m = new java.util.TreeMap<>(); tree(dir, "", m); return m; }
    private static void tree(File f, String rel, java.util.TreeMap<String, String> m) throws IOException {
        if (f.isDirectory()) { for (File c : f.listFiles()) tree(c, rel + "/" + c.getName().replaceAll("^[0-9]+-import$", "N-import"), m); return; }
        byte[] d = Files.readAllBytes(f.toPath()); int from = f.getName().equals("mine.pack") ? 20 : 0;
        m.put(rel, f.getName().equals("mine.pack") ? "pack of " + (d.length - from) : new String(d, StandardCharsets.ISO_8859_1));
    }
    private static void character(File dir, String name, String body) throws IOException {
        write(new File(dir, name + "/" + name + ".d2s"), body);
        write(new File(dir, name + "/" + name + ".key"), "key " + name);
    }
    private static void stash(File dir, String body) throws IOException { write(new File(dir, "ModernSharedStashSoftCoreV2/ModernSharedStashSoftCoreV2.d2i"), body); }
    private static File fresh(File base, String name) {
        File d = new File(base, name); new File(d, "D2R Mobile").mkdirs(); new File(d, "files").mkdirs(); return d;
    }

    private static void copyDir(File from, File to) throws IOException {
        if (!from.isDirectory()) { to.getParentFile().mkdirs(); Files.copy(from.toPath(), to.toPath()); return; }
        to.mkdirs(); for (File c : from.listFiles()) copyDir(c, new File(to, c.getName()));
    }

    // A backup of another phone brought in twice: the second time adds nothing, whatever the player did with the stash in between
    static void twice(File base) throws IOException {
        File d = fresh(base, "twice"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save"), in = new File(game, "save-import");
        stash(in, "other stash"); write(new File(in, VAULT), "other vault");
        check(SaveTransfer.run(game, save, "20261230-120000").get(0).merge == SaveTransfer.MERGE_NONE && read(new File(save, STASH)).equals("other stash"), "twice: the first time copies the stash");
        stash(save, "items taken out"); write(new File(save, VAULT), "less");
        stash(in, "other stash"); write(new File(in, VAULT), "other vault");
        List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261230-130000");
        check(r.size() == 1 && r.get(0).merge == SaveTransfer.MERGE_ALREADY && inbox(save) == 0, "twice: the second time doesn't add its gold and items again");
        check(read(new File(save, STASH)).equals("items taken out") && read(new File(save, VAULT)).equals("less"), "twice: stash and Chronicle stay as the player left them");
        stash(in, "newer stash"); write(new File(in, VAULT), "other vault");
        r = SaveTransfer.run(game, save, "20261230-140000");
        check(r.get(0).merge == SaveTransfer.MERGE_QUEUED && inbox(save) == 1, "twice: a newer backup is merged");
        byte[] pack = Files.readAllBytes(new File(new File(save, "_cloudinbox").listFiles()[0], "mine.pack").toPath());
        check(java.nio.ByteBuffer.wrap(pack).order(java.nio.ByteOrder.LITTLE_ENDIAN).getInt(20) == 1, "twice: without the Chronicle it already brought");
        stash(in, "newer stash");
        check(SaveTransfer.run(game, save, "20261230-150000").get(0).merge == SaveTransfer.MERGE_ALREADY && inbox(save) == 1, "twice: once each");
    }
    // Brought in by an app version that kept no record: a stash that is still the same has nothing to add
    static void sameStash(File base) throws IOException {
        File d = fresh(base, "same-stash"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save");
        stash(save, "one stash"); stash(new File(game, "save-import"), "one stash");
        List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261230-120000");
        check(r.size() == 1 && r.get(0).merge == SaveTransfer.MERGE_ALREADY && inbox(save) == 0, "same stash: nothing to merge");
    }
    // What a backup already contains travels with it: phone A took in a PC backup, phone B takes in A's backup, then the PC backup
    static void inherited(File base) throws IOException {
        File a = fresh(base, "inherit-a"), gameA = new File(a, "D2R Mobile"), saveA = new File(a, "files/save");
        File b = fresh(base, "inherit-b"), gameB = new File(b, "D2R Mobile"), saveB = new File(b, "files/save");
        stash(new File(gameA, "save-import"), "pc stash"); character(new File(gameA, "save-import"), "Ann", "a");
        SaveTransfer.run(gameA, saveA, "20261230-120000");
        stash(saveA, "pc stash and more"); write(new File(gameA, "export"), "");
        SaveTransfer.run(gameA, saveA, "20261230-130000");
        copyDir(new File(gameA, "save-export/20261230-130000"), new File(gameB, "save-import"));
        SaveTransfer.run(gameB, saveB, "20261230-140000");
        check(read(new File(saveB, STASH)).equals("pc stash and more"), "inherited: B has A's stash");
        stash(new File(gameB, "save-import"), "pc stash");
        check(SaveTransfer.run(gameB, saveB, "20261230-150000").get(0).merge == SaveTransfer.MERGE_ALREADY && inbox(saveB) == 0, "inherited: the PC stash inside it isn't added again");
    }
    // One damaged file of each kind: nothing is imported, the message names it, the folder stays so that the player can take the file out
    static void damaged(File base) throws IOException {
        byte[] d2s = file("x.d2s", "character"), d2i = file("x.d2i", "stash"), vault = file("x.swvault", "vault"), text = "not a save".getBytes(StandardCharsets.UTF_8);
        Object[][] cases = { { "Bob/Bob.d2s", cut(d2s, 3) }, { "Bob/Bob.d2s", text }, { "Bob/Bob.d2s", new byte[0] }, { STASH, cut(d2i, 3) }, { STASH, text }, { STASH, new byte[0] },
            { VAULT, cut(vault, 3) }, { VAULT, text } };
        for (int phone = 0; phone < 2; phone++) for (int i = 0; i < cases.length; i++) {
            File d = fresh(base, "damaged-" + phone + "-" + i), game = new File(d, "D2R Mobile"), save = new File(d, "files/save"), in = new File(game, "save-import");
            character(save, "yyc", "v"); if (phone == 1) { stash(save, "phone stash"); write(new File(save, VAULT), "phone vault"); }
            java.util.Map<String, String> before = tree(new File(d, "files"));
            character(in, "Ann", "a"); raw(new File(in, (String) cases[i][0]), (byte[]) cases[i][1]);
            List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261230-120000");
            String what = "damaged " + cases[i][0] + " " + i + (phone == 1 ? " with a stash on the phone" : "");
            check(r.size() == 1 && r.get(0).kind == SaveTransfer.FAILED && r.get(0).path.contains((String) cases[i][0]), what + ": failed, file named");
            check(tree(new File(d, "files")).equals(before) && in.isDirectory(), what + ": nothing changed");
        }
        // A character the phone already has isn't imported, so its file doesn't matter
        File d = fresh(base, "damaged-skipped"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save");
        character(save, "Bob", "phone"); raw(new File(game, "save-import/Bob/Bob.d2s"), text); character(new File(game, "save-import"), "Ann", "a");
        List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261230-120000");
        check(r.get(0).kind == SaveTransfer.IMPORTED && "Ann".equals(r.get(0).path) && read(new File(save, "Bob/Bob.d2s")).equals("phone"), "damaged but not needed: the rest is imported");
    }
    // "zanna" is the phone's Zanna: the game doesn't tell them apart either
    static void otherCase(File base) throws IOException {
        File d = fresh(base, "other-case"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save");
        character(save, "Zanna", "phone"); character(new File(game, "save-import"), "zanna", "backup");
        List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261230-120000");
        check(r.size() == 1 && r.get(0).path == null && "zanna".equals(r.get(0).skipped), "other case: skipped");
        check(save.list().length == 1 && read(new File(save, "Zanna/Zanna.d2s")).equals("phone"), "other case: still one character, the phone's");
    }
    // A Mac puts a "._" file beside every file on an SD card. They are neither saves nor damaged saves
    static void macFiles(File base) throws IOException {
        byte[] junk = { 0, 5, 22, 7, 0, 2, 0, 0 };
        for (int phone = 0; phone < 2; phone++) for (int flat = 0; flat < 2; flat++) {
            File d = fresh(base, "mac-" + phone + flat), game = new File(d, "D2R Mobile"), save = new File(d, "files/save"), in = new File(game, "save-import");
            if (phone == 1) stash(save, "phone stash");
            String[] files = flat == 1 ? new String[] { "Zanna.d2s", "Zanna.key", "ModernSharedStashSoftCoreV2.d2i", "Settings.json" }
                : new String[] { "Zanna/Zanna.d2s", "Zanna/Zanna.key", STASH, VAULT, "Settings/Settings.json" };
            for (String f : files) { File x = new File(in, f); write(x, "mac"); raw(new File(x.getParentFile(), "._" + x.getName()), junk); }
            raw(new File(in, "._Zanna"), junk); raw(new File(in, ".Trashes/x"), junk);
            List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261230-120000");
            String what = "Mac files " + (flat == 1 ? "flat" : "folders") + (phone == 1 ? ", stash on the phone" : "");
            check(r.size() == 1 && r.get(0).kind == SaveTransfer.IMPORTED && r.get(0).path.contains("Zanna") && read(new File(save, "Zanna/Zanna.d2s")).equals("mac"), what + ": imported");
            check(!r.get(0).path.contains("._") && tree(save).keySet().stream().noneMatch(n -> n.contains("/.")), what + ": no Mac file among the saves");
            if (phone == 1) check(!new String(Files.readAllBytes(new File(new File(save, "_cloudinbox").listFiles()[0], "mine.pack").toPath()), StandardCharsets.ISO_8859_1).contains("._"), what + ": none in the pack");
        }
    }
    // The app is ended after every single step of an import. The next start finishes it, and the result is the one of an import without a break
    static void ended(File base) throws IOException {
        for (int phone = 0; phone < 2; phone++) {
            java.util.Map<String, String> want = null; int steps = 0, silent = 0;
            for (int n = 0; ; n++) {   // n = 0: no break; otherwise ended at step n
                File d = fresh(base, "ended-" + phone + "-" + n), files = new File(d, "files"), game = new File(d, "D2R Mobile"), save = new File(files, "save"), in = new File(game, "save-import");
                write(new File(save, "sw_elysium.txt"), "Old\nBob\n"); if (phone == 1) { stash(save, "phone stash"); write(new File(save, VAULT), "phone vault"); }
                character(in, "Ann", "a"); character(in, "Bob", "b"); stash(in, "other stash"); write(new File(in, VAULT), "other vault");
                write(new File(in, "Settings/Settings.json"), "{}"); write(new File(in, "sw_elysium.txt"), "Ann\n");
                java.util.Map<String, String> before = tree(save);
                SaveTransfer.endAfterForTest = n; boolean ended = false; List<SaveTransfer.Result> r = null;
                try { r = SaveTransfer.run(game, save, "20261230-120000"); } catch (SaveTransfer.EndedForTest e) { ended = true; }
                SaveTransfer.endAfterForTest = 0;
                if (n > 0 && !ended) { steps = n - 1; break; }
                String what = "ended at step " + n + (phone == 1 ? " with a stash on the phone" : "");
                if (ended) {
                    java.util.Map<String, String> half = tree(save);
                    for (String k : before.keySet()) if (!k.equals("/sw_elysium.txt")) check(before.get(k).equals(half.get(k)), what + ": the phone's own files are untouched");
                    r = SaveTransfer.run(game, save, "20261230-130000");
                }
                boolean finished = ended && r.isEmpty();   // ended after the last move: nothing left to do or to report
                String names = phone == 1 ? "Ann, Bob, Settings" : "Ann, Bob, ModernSharedStashSoftCoreV2, " + VAULT + ", Settings";
                check(finished || r.size() == 1 && r.get(0).kind == SaveTransfer.IMPORTED && names.equals(r.get(0).path), what + ": reported as imported"); silent += finished ? 1 : 0;
                java.util.Map<String, String> got = tree(files);
                if (want == null) want = got;
                check(got.equals(want), what + ": same result as without a break\n" + got.keySet() + "\n" + want.keySet());
                check(!in.exists() && (finished || r.get(0).merge == (phone == 1 ? SaveTransfer.MERGE_QUEUED : SaveTransfer.MERGE_NONE)), what + ": folder renamed, merge reported");
                stash(in, "other stash"); write(new File(in, VAULT), "other vault"); int entries = inbox(save);
                check(SaveTransfer.run(game, save, "20261230-140000").get(0).merge == SaveTransfer.MERGE_ALREADY && inbox(save) == entries, what + ": the same backup again adds nothing");
            }
            check(silent <= 3, "ended: only the last steps report nothing (" + silent + ")");
            check(steps >= 8, "ended: every step was tried (" + steps + ")");
            System.out.println("SaveTransferTest: ended after each of " + steps + " steps" + (phone == 1 ? ", stash on the phone" : ""));
        }
    }
    // Ended halfway, and then finishing fails too: what is in place stays and is named, its stash is remembered, and the next start brings in the rest
    static void endedThenFails(File base) throws IOException {
        File d = fresh(base, "ended-fails"), files = new File(d, "files"), game = new File(d, "D2R Mobile"), save = new File(files, "save"), in = new File(game, "save-import");
        stash(save, "phone stash"); character(in, "Ann", "a"); character(in, "Bob", "b"); stash(in, "other stash"); write(new File(in, "sw_elysium.txt"), "Ann\n");
        SaveTransfer.endAfterForTest = 3;
        try { SaveTransfer.run(game, save, "20261230-120000"); check(false, "ended, then fails: not ended"); } catch (SaveTransfer.EndedForTest e) { }
        SaveTransfer.endAfterForTest = 0;
        check(new File(save, "Ann").isDirectory() && !new File(save, "Bob").exists(), "ended, then fails: ended between the two characters");
        write(new File(save, "_cloudinbox"), "not a folder");
        List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261230-130000");
        check(r.size() == 1 && r.get(0).kind == SaveTransfer.IMPORT_PARTIAL && "Ann".equals(r.get(0).skipped), "ended, then fails: Ann is named");
        check(read(new File(save, "Ann/Ann.d2s")).equals("a") && !new File(save, "Bob").exists() && read(new File(save, "sw_elysium.txt")).equals("Ann\n"), "ended, then fails: Ann is whole, Bob taken back");
        check(!new File(files, SaveTransfer.JOURNAL).exists() && !new File(files, "save.import.part").exists() && in.isDirectory(), "ended, then fails: nothing left behind");
        new File(save, "_cloudinbox").delete();
        r = SaveTransfer.run(game, save, "20261230-140000");
        check(r.size() == 1 && "Bob".equals(r.get(0).path) && "Ann".equals(r.get(0).skipped) && r.get(0).merge == SaveTransfer.MERGE_QUEUED && inbox(save) == 1, "ended, then fails: the next start brings in the rest");
    }
    private static final String DAY = "2026-12-30 14-05-0";
    private static void zip(File f, Object... namesAndData) throws IOException {
        f.getParentFile().mkdirs();
        try (java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(new java.io.FileOutputStream(f))) {
            for (int i = 0; i < namesAndData.length; i += 2) { String n = (String) namesAndData[i];
                z.putNextEntry(new java.util.zip.ZipEntry(n)); z.write(namesAndData[i + 1] instanceof byte[] b ? b : file(n, (String) namesAndData[i + 1])); z.closeEntry(); }
        }
    }
    private static void times(File f, long t) { if (f.isDirectory()) for (File c : f.listFiles()) times(c, t); else f.setLastModified(t); }
    static void zips(File base) throws IOException {
        // There and back
        File a = fresh(base, "zip-a"), gameA = new File(a, "D2R Mobile"), saveA = new File(a, "files/save"), b = fresh(base, "zip-b"), gameB = new File(b, "D2R Mobile"), saveB = new File(b, "files/save");
        check(SaveTransfer.exportZip(gameA, saveA, DAY + 1).get(0).kind == SaveTransfer.EXPORT_EMPTY && !new File(gameA, "Saves export").exists(), "zip: nothing to export");
        character(saveA, "Ann", "a"); character(saveA, "\u00c4nne", "umlaut"); stash(saveA, "stash A"); write(new File(saveA, VAULT), "vault A"); write(new File(saveA, "Settings/Settings.json"), "{}"); write(new File(saveA, "sw_elysium.txt"), "Ann\n");
        java.util.Map<String, String> all = tree(saveA);
        raw(new File(gameA, "Saves export/D2R saves 2026-12-29 10-00-00.zip.part"), new byte[9]);
        List<SaveTransfer.Result> r = SaveTransfer.exportZip(gameA, saveA, DAY + 1);
        check(r.size() == 1 && r.get(0).kind == SaveTransfer.EXPORTED && r.get(0).path.equals("Saves export/D2R saves " + DAY + "1.zip"), "zip: exported");
        check(SaveTransfer.exportZip(gameA, saveA, DAY + 1).get(0).path.endsWith("1-2.zip") && new File(gameA, "Saves export").list().length == 2 && tree(saveA).equals(all), "zip: a second one gets its own name, the half one is gone, the saves are untouched");
        File in = new File(gameB, "Saves import"), backup = new File(gameA, "Saves export/D2R saves " + DAY + "1.zip");
        check(SaveTransfer.importFolder(gameB, saveB, DAY + 2).isEmpty(), "zip: no folder, nothing to do");
        in.mkdirs(); check(SaveTransfer.importFolder(gameB, saveB, DAY + 2).isEmpty() && in.isDirectory(), "zip: an empty folder stays");
        copyDir(backup, new File(in, "backup.ZIP"));
        r = SaveTransfer.importFolder(gameB, saveB, DAY + 2);
        check(r.size() == 1 && r.get(0).kind == SaveTransfer.IMPORTED && tree(saveB).equals(all), "zip: everything arrives, nothing else");
        check(in.isDirectory() && in.list().length == 0 && new File(gameB, "Saves import done/" + DAY + "2/backup.ZIP").isFile() && !new File(b, "files/" + SaveTransfer.UNPACKED).exists(), "zip: moved to done, folder stays, nothing left behind");
        // The same phone's own backup, and the same backup again
        copyDir(backup, new File(gameA, "Saves import/x.zip"));
        r = SaveTransfer.importFolder(gameA, saveA, DAY + 3);
        check(r.get(0).path == null && r.get(0).merge == SaveTransfer.MERGE_SAME_PHONE && tree(saveA).equals(all), "zip: own backup changes nothing");
        copyDir(backup, new File(in, "again.zip"));
        check(SaveTransfer.importFolder(gameB, saveB, DAY + 3).get(0).merge == SaveTransfer.MERGE_ALREADY && tree(saveB).equals(all), "zip: the same backup again changes nothing");

        // Three daily backups of one phone, oldest first by name: the newest brings the stash, once
        File c = fresh(base, "zip-days"), gameC = new File(c, "D2R Mobile"), saveC = new File(c, "files/save"), d = fresh(base, "zip-days-to"), gameD = new File(d, "D2R Mobile"), saveD = new File(d, "files/save");
        for (int day = 1; day <= 3; day++) {
            character(saveC, "Ann", "day " + day); stash(saveC, "gold of day " + day); times(saveC, 1_700_000_000_000L + day * 86_400_000L);
            check(SaveTransfer.exportZip(gameC, saveC, "day" + day).get(0).kind == SaveTransfer.EXPORTED, "zip days: exported");
        }
        for (File f : new File(gameC, "Saves export").listFiles()) copyDir(f, new File(gameD, "Saves import/" + f.getName()));
        r = SaveTransfer.importFolder(gameD, saveD, DAY + 4);
        check(r.size() == 3 && read(new File(saveD, "Ann/Ann.d2s")).equals("day 3") && read(new File(saveD, STASH)).equals("gold of day 3") && inbox(saveD) == 0, "zip days: only the newest day comes in");
        copyDir(new File(gameC, "Saves export/D2R saves day2.zip"), new File(gameD, "Saves import/later.zip"));
        check(SaveTransfer.importFolder(gameD, saveD, DAY + 5).get(0).merge == SaveTransfer.MERGE_ALREADY && inbox(saveD) == 0, "zip days: an older day later doesn't add its gold either");

        // ZIPs made by others: PC saves, one folder inside, a Mac's extra files, backslashes
        Object[][] good = { { "Ann.d2s", "z", "Ann.key", "k", "ModernSharedStashSoftCoreV2.d2i", "s" }, { "My backup/Ann/Ann.d2s", "z", "My backup/" + STASH, "s" },
            { "Ann/Ann.d2s", "z", "__MACOSX/Ann/._Ann.d2s", new byte[4], "Ann/.DS_Store", new byte[4], "Ann/._Ann.d2s", new byte[4] }, { "Ann\\Ann.d2s", file("Ann.d2s", "z") } };
        for (int i = 0; i < good.length; i++) {
            File e = fresh(base, "zip-good-" + i), game = new File(e, "D2R Mobile"), save = new File(e, "files/save"); zip(new File(game, "Saves import/x.zip"), good[i]);
            r = SaveTransfer.importFolder(game, save, DAY + 6);
            check(r.size() == 1 && r.get(0).kind == SaveTransfer.IMPORTED && read(new File(save, "Ann/Ann.d2s")).equals("z") && tree(save).keySet().stream().noneMatch(n -> n.contains("/.")), "zip made elsewhere " + i + (r.isEmpty() ? "" : " " + r.get(0).path));
        }
        // ZIPs that can't be used stay where they are, name themselves in the result, and leave no trace. A good one beside them still comes in
        byte[] whole = Files.readAllBytes(backup.toPath()), flipped = whole.clone(); flipped[30 + (whole[26] & 255) + (whole[28] & 255) + 1] ^= 0x55;   // in the first file's data. Further on may be its checksum record, which ZipFile ignores
        File e = fresh(base, "zip-bad"), game = new File(e, "D2R Mobile"), save = new File(e, "files/save"), bad = new File(game, "Saves import"); character(save, "Zed", "z");
        raw(new File(bad, "cut.zip"), cut(whole, 40)); raw(new File(bad, "text.zip"), "no".getBytes()); raw(new File(bad, "empty.zip"), new byte[0]); raw(new File(bad, "flipped.zip"), flipped);
        zip(new File(bad, "out.zip"), "../../evil.txt", "x", "Eve/Eve.d2s", "x"); zip(new File(bad, "root.zip"), "/evil.txt", "x", "Eve/Eve.d2s", "x"); zip(new File(bad, "other.zip"), "holiday.jpg", "x");
        zip(new File(bad, "damaged.zip"), "Eve/Eve.d2s", new byte[30]); zip(new File(bad, "good.zip"), "Ann/Ann.d2s", "a");
        r = SaveTransfer.importFolder(game, save, DAY + 7);
        java.util.Set<String> named = new java.util.TreeSet<>(); int imported = 0;
        for (SaveTransfer.Result x : r) if (x.kind == SaveTransfer.IMPORTED) imported++; else named.add(x.path.replaceAll("\\.zip.*", ""));
        check(imported == 1 && named.toString().equals("[cut, damaged, empty, flipped, other, out, root, text]"), "zip bad: each one named " + named);
        check(bad.list().length == 8 && save.list().length == 2 && has(save, "Ann") && new File(e, "files").list().length == 1 && !new File(base, "evil.txt").exists() && !new File(e, "evil.txt").exists() && !new File(game, "evil.txt").exists(), "zip bad: they stay, only Ann came in");

        // Loose saves beside a ZIP that can't be used: the saves move to done, the ZIP and the folder stay
        File l = fresh(base, "zip-loose"), gameL = new File(l, "D2R Mobile"), saveL = new File(l, "files/save"), inL = new File(gameL, "Saves import");
        write(new File(inL, "Bob.d2s"), "b"); write(new File(inL, "Bob.key"), "k"); raw(new File(inL, "text.zip"), "no".getBytes()); write(new File(inL, "readme.txt"), "x");
        r = SaveTransfer.importFolder(gameL, saveL, DAY + 8);
        check(r.size() == 2 && "Bob".equals(r.get(1).path) && read(new File(saveL, "Bob/Bob.d2s")).equals("b") && java.util.Arrays.equals(inL.list(), new String[] { "text.zip" }) && new File(gameL, "Saves import done/" + DAY + "8/Bob/Bob.d2s").isFile(), "zip loose: Bob in and moved, the ZIP stays");
        write(new File(inL, "readme.txt"), "x");
        r = SaveTransfer.importFolder(gameL, saveL, DAY + 9);
        check(r.size() == 2 && r.get(1).kind == SaveTransfer.IMPORT_REJECTED && new File(inL, "readme.txt").isFile(), "zip loose: no saves in it, nothing moved");

        // Ended after every step, from a ZIP
        java.util.Map<String, String> want = null; int n = 0;
        for (; ; n++) {
            File x = fresh(base, "zip-ended-" + n), gameX = new File(x, "D2R Mobile"), saveX = new File(x, "files/save"); stash(saveX, "phone stash");
            copyDir(backup, new File(gameX, "Saves import/x.zip"));
            SaveTransfer.endAfterForTest = n; boolean ended = false;
            try { SaveTransfer.importFolder(gameX, saveX, "one"); } catch (SaveTransfer.EndedForTest y) { ended = true; }
            SaveTransfer.endAfterForTest = 0;
            if (n > 0 && !ended) break;
            if (ended) SaveTransfer.importFolder(gameX, saveX, "two");
            java.util.Map<String, String> got = tree(new File(x, "files")); if (want == null) want = got;
            check(got.equals(want) && inbox(saveX) == 1 && new File(gameX, "Saves import").list().length == 0, "zip ended at step " + n + ": same result as without a break\n" + got.keySet() + "\n" + want.keySet());
        }
        check(n >= 9, "zip ended: every step was tried (" + n + ")");
    }
    // A record of an import that is long done must never move anything again: the player has been playing since
    static void oldJournal(File base) throws IOException {
        File d = fresh(base, "old-journal"), files = new File(d, "files"), game = new File(d, "D2R Mobile"), save = new File(files, "save");
        character(new File(game, "save-import"), "Ann", "a"); character(new File(game, "save-import"), "Bob", "b");
        SaveTransfer.endAfterForTest = 5;
        try { SaveTransfer.run(game, save, "20261230-120000"); check(false, "old journal: not ended"); } catch (SaveTransfer.EndedForTest e) { }
        SaveTransfer.endAfterForTest = 0;
        File journal = new File(files, SaveTransfer.JOURNAL), kept = new File(d, "kept"); copyDir(journal, kept);
        SaveTransfer.run(game, save, "20261230-130000");
        check(!journal.exists() && !new File(files, "save.import.part").exists(), "old journal: finished and gone");
        character(save, "Ann", "played on"); for (File f : new File(save, "Bob").listFiles()) f.delete(); new File(save, "Bob").delete();
        java.util.Map<String, String> before = tree(save);
        copyDir(kept, journal);
        check(SaveTransfer.run(game, save, "20261230-140000").isEmpty() && tree(save).equals(before) && !journal.exists(), "old journal: dropped without a change");
        copyDir(kept, journal); new File(files, "save.import.part").mkdirs();
        SaveTransfer.run(game, save, "20261230-150000");
        check(read(new File(save, "Ann/Ann.d2s")).equals("played on") && !new File(save, "Bob").exists() && !journal.exists(), "old journal with an empty folder beside it: nothing moves either");
    }

    // The game's extras are off for a new player, also for one who brings saves along, and stay as they are for everybody else (dm_custom.c first_start)
    static void newPlayer(File base) throws IOException {
        for (int zip = 0; zip < 2; zip++) for (int player = 0; player < 3; player++) {   // 0 new, 1 has a character, 2 has settings
            File d = fresh(base, "new-player-" + zip + player), game = new File(d, "D2R Mobile"), save = new File(d, "files/save"), settings = new File(d, "files/sw_custom.txt");
            if (player == 1) character(save, "Old", "v1");
            if (player == 2) write(settings, "cam=1\n");
            if (zip == 0) check(SaveTransfer.run(game, save, "20261230-120000").isEmpty() && settings.exists() == (player == 2), "new player: nothing to import, nothing written");
            character(new File(game, zip == 1 ? "Saves import" : "save-import"), "Hero", "v2");
            List<SaveTransfer.Result> r = zip == 1 ? SaveTransfer.importFolder(game, save, "2026-12-30 12-00-00") : SaveTransfer.run(game, save, "20261230-120001");
            check(r.size() == 1 && r.get(0).kind == SaveTransfer.IMPORTED && read(new File(save, "Hero/Hero.d2s")).equals("v2"), "new player: imported");
            check(player == 1 ? !settings.exists() : read(settings).equals(player == 0 ? "classic=1\n" : "cam=1\n"), "new player: the extras of player " + player);
        }
    }
    public static void main(String[] args) throws IOException {
        File base = Files.createTempDirectory("dm-save-transfer").toFile();
        newPlayer(base); twice(base); sameStash(base); inherited(base); damaged(base); otherCase(base); macFiles(base); ended(base); endedThenFails(base); oldJournal(base); zips(base);
        // 没有记号：什么都不做 | No marker: nothing happens
        { File d = fresh(base, "none"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save"); character(save, "yyc", "v1");
          check(SaveTransfer.run(game, save, "20261101-120000").isEmpty(), "no markers, no results");
          check(!new File(game, "save-export").exists() && read(new File(save, "yyc/yyc.d2s")).equals("v1"), "nothing written"); }
        // 导出：整份拷到 save-export/<时间>/，记号删掉，原存档不动；同一时刻再导出一次换名 -2
        // Export: a full copy to save-export/<time>/, the marker deleted, the saves untouched; exporting again at the same moment gets -2
        { File d = fresh(base, "export"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save");
          character(save, "yyc", "v1"); stash(save, "stash"); write(new File(save, "Settings/Settings.json"), "{}");
          write(new File(game, "export"), "");
          List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261101-120000");
          check(r.size() == 1 && r.get(0).kind == SaveTransfer.EXPORTED && r.get(0).path.equals("save-export/20261101-120000"), "export result");
          File out = new File(game, "save-export/20261101-120000");
          check(read(new File(out, "yyc/yyc.d2s")).equals("v1") && read(new File(out, "ModernSharedStashSoftCoreV2/ModernSharedStashSoftCoreV2.d2i")).equals("stash")
                && read(new File(out, "Settings/Settings.json")).equals("{}"), "export copies everything");
          check(!new File(game, "export").exists() && !new File(out.getPath() + ".part").exists(), "marker and part gone");
          check(read(new File(save, "yyc/yyc.d2s")).equals("v1"), "saves untouched by export");
          new File(game, "export").mkdirs();
          r = SaveTransfer.run(game, save, "20261101-120000");
          check(r.size() == 1 && r.get(0).path.equals("save-export/20261101-120000-2") && new File(game, "save-export/20261101-120000-2/yyc/yyc.d2s").isFile(), "a folder marker works, the name gets -2"); }
        // 没有存档时导出：只删记号 | Export without saves: only the marker is deleted
        { File d = fresh(base, "empty"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save"); save.mkdirs(); new File(save, "yyc").mkdirs();
          write(new File(game, "export"), "");
          List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261101-120000");
          check(r.size() == 1 && r.get(0).kind == SaveTransfer.EXPORT_EMPTY && !new File(game, "export").exists() && !new File(game, "save-export").exists(), "empty export"); }
        // 导入只加不换：新角色加进来；同名角色、已有的共享仓库与设置一样不动；说明文件、不认识的文件夹不导
        // Import adds and never replaces: a new character is added; a same-name character, the existing shared stash and settings stay as they are;
        // a notes file and an unknown folder are not imported
        { File d = fresh(base, "import"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save");
          character(save, "yyc", "old"); stash(save, "phone stash"); write(new File(save, "Settings/Settings.json"), "phone");
          File in = new File(game, "save-import"); character(in, "Bob", "new"); character(in, "yyc", "other phone"); stash(in, "other stash");
          write(new File(in, "Settings/Settings.json"), "other"); write(new File(in, "readme.txt"), "x"); write(new File(in, "junk/notes.txt"), "x");
          List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261101-120000");
          check(r.size() == 1 && r.get(0).kind == SaveTransfer.IMPORTED && "Bob".equals(r.get(0).path), "only Bob imported");
          String sk = r.get(0).skipped;
          check(sk != null && sk.contains("yyc") && !sk.contains("ModernSharedStashSoftCoreV2") && sk.contains("Settings") && !sk.contains("junk"), "skipped list (the stash is merged, not skipped)");
          // 已有的共享仓库：备份那份进并回收件箱 _cloudinbox/<毫秒>-import/mine.pack，手机上的不动 | An existing shared stash: the backup's copy goes to the merge inbox, the phone's is untouched
          check(r.get(0).merge == SaveTransfer.MERGE_QUEUED, "stash merge queued");
          File[] entries = new File(save, "_cloudinbox").listFiles();
          check(entries != null && entries.length == 1 && entries[0].getName().endsWith("-import") && new File(entries[0], "import.sha256").isFile(), "one inbox entry");
          byte[] pk = Files.readAllBytes(new File(entries[0], "mine.pack").toPath());
          java.nio.ByteBuffer bb = java.nio.ByteBuffer.wrap(pk).order(java.nio.ByteOrder.LITTLE_ENDIAN);
          check(new String(pk, 0, 5, StandardCharsets.US_ASCII).equals("SWPK1") && pk[5] == '\n' && pk[6] == 0 && pk[7] == 0, "pack magic");
          bb.position(8); long stamp = bb.getLong(); int flags = bb.getInt(), nf = bb.getInt();
          check(stamp > 0 && flags == 0 && nf == 1, "pack header");
          int pl = bb.getShort() & 0xffff; byte[] pth = new byte[pl]; bb.get(pth); long mt = bb.getLong(); int sz = bb.getInt(); byte[] body = new byte[sz]; bb.get(body);
          check(new String(pth, StandardCharsets.UTF_8).equals("ModernSharedStashSoftCoreV2/ModernSharedStashSoftCoreV2.d2i") && mt > 0
                && body(STASH, body).equals("other stash") && !bb.hasRemaining(), "pack file entry");
          check(read(new File(save, "Bob/Bob.d2s")).equals("new") && read(new File(save, "Bob/Bob.key")).equals("key Bob"), "Bob added");
          check(read(new File(save, "yyc/yyc.d2s")).equals("old") && read(new File(save, "ModernSharedStashSoftCoreV2/ModernSharedStashSoftCoreV2.d2i")).equals("phone stash")
                && read(new File(save, "Settings/Settings.json")).equals("phone"), "nothing on the phone replaced");
          check(!new File(save, "readme.txt").exists() && !new File(save, "junk").exists() && !new File(d, "files/save.import.part").exists(), "no extras, part gone");
          check(!new File(game, "save-export").exists(), "no backup needed: nothing replaced");
          check(!in.exists() && new File(game, "save-import.done-20261101-120000/Bob/Bob.d2s").isFile(), "save-import renamed done");
          // 同一份再导一次：不再进收件箱（金币不会加两遍） | The same stash imported again: not queued again (gold is not added twice)
          stash(in, "other stash"); character(in, "Cid", "c");
          List<SaveTransfer.Result> r2 = SaveTransfer.run(game, save, "20261101-130000");
          check(r2.size() == 1 && r2.get(0).merge == SaveTransfer.MERGE_ALREADY && "Cid".equals(r2.get(0).path) && new File(save, "_cloudinbox").listFiles().length == 1, "same stash not merged twice");
        }
        // 刚装好、还没有存档：导出那一层（save-import/<时间>/…）整份进来，共享仓库与设置也导
        // A fresh install with no saves: an export's own level (save-import/<time>/...) comes in whole, shared stash and settings too
        { File d = fresh(base, "nested"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save");
          File in = new File(game, "save-import/20261031-090000"); character(in, "Bob", "nested"); character(in, "Ann", "a"); stash(in, "s"); write(new File(in, "Settings/Settings.json"), "x");
          List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261101-120000");
          check(r.size() == 1 && r.get(0).kind == SaveTransfer.IMPORTED && r.get(0).skipped == null && r.get(0).path.contains("Bob") && r.get(0).path.contains("Ann"), "fresh import result");
          check(read(new File(save, "Bob/Bob.d2s")).equals("nested") && read(new File(save, "ModernSharedStashSoftCoreV2/ModernSharedStashSoftCoreV2.d2i")).equals("s")
                && new File(save, "Settings/Settings.json").isFile(), "everything in on a fresh install"); }
        // 全都已有：什么都不加，照样改名 .done | Everything already there: nothing added, still renamed .done
        { File d = fresh(base, "same"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save"); character(save, "yyc", "phone");
          character(new File(game, "save-import"), "yyc", "import");
          List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261101-120000");
          check(r.size() == 1 && r.get(0).kind == SaveTransfer.IMPORTED && r.get(0).path == null && "yyc".equals(r.get(0).skipped) && read(new File(save, "yyc/yyc.d2s")).equals("phone"), "all skipped"); }
        // 认不出存档：一个字节不动，改名 .rejected-<时间> | Saves not recognised: nothing is touched, renamed .rejected-<time>
        { File d = fresh(base, "reject"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save"); character(save, "yyc", "keep");
          write(new File(game, "save-import/readme.txt"), "x"); write(new File(game, "save-import/Bob/notes.txt"), "x");
          List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261101-120000");
          check(r.size() == 1 && r.get(0).kind == SaveTransfer.IMPORT_REJECTED && r.get(0).path.equals("save-import.rejected-20261101-120000"), "rejected result");
          check(read(new File(save, "yyc/yyc.d2s")).equals("keep") && !new File(save, "Bob").exists() && new File(game, "save-import.rejected-20261101-120000/readme.txt").isFile(), "nothing touched"); }
        // 两个记号都在：先导出现有存档，再导入 | Both markers: export the current saves first, then import
        { File d = fresh(base, "both"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save"); character(save, "yyc", "old");
          write(new File(game, "export"), ""); character(new File(game, "save-import"), "Bob", "new");
          List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261101-120000");
          check(r.size() == 2 && r.get(0).kind == SaveTransfer.EXPORTED && r.get(1).kind == SaveTransfer.IMPORTED, "export then import");
          check(read(new File(game, "save-export/20261101-120000/yyc/yyc.d2s")).equals("old") && !new File(game, "save-export/20261101-120000/Bob").exists()
                && read(new File(save, "Bob/Bob.d2s")).equals("new") && read(new File(save, "yyc/yyc.d2s")).equals("old"), "both done"); }
        // 这台手机自己的备份导回来：共享仓库不并；同一份拿到别的手机上照常并；导入不写标识文件
        // A backup of this same phone imported back: the shared stash is not merged; the same backup on another phone is merged as usual; importing writes no id file
        { File d = fresh(base, "same"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save"); character(save, "yyc", "v"); stash(save, "phone stash");
          write(new File(game, "export"), "");
          check(SaveTransfer.run(game, save, "20261101-120000").get(0).kind == SaveTransfer.EXPORTED, "same-phone export");
          File exp = new File(game, "save-export/20261101-120000"), id = new File(d, "files/save-transfer-id");
          check(id.isFile() && read(new File(exp, SaveTransfer.SOURCE_FILE)).trim().equals(read(id).trim()) && read(id).trim().length() == 36, "export carries this install's id");
          String first = read(id);
          copyDir(exp, new File(game, "save-import/20261101-120000"));
          List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261101-130000");
          check(r.size() == 1 && r.get(0).kind == SaveTransfer.IMPORTED && r.get(0).merge == SaveTransfer.MERGE_SAME_PHONE && !new File(save, "_cloudinbox").exists(), "same phone: stash not merged");
          check(read(new File(save, "ModernSharedStashSoftCoreV2/ModernSharedStashSoftCoreV2.d2i")).equals("phone stash") && !new File(save, SaveTransfer.SOURCE_FILE).exists() && read(id).equals(first), "stash, saves and id untouched");
          File d2 = fresh(base, "other"), game2 = new File(d2, "D2R Mobile"), save2 = new File(d2, "files/save"); character(save2, "zed", "z"); stash(save2, "other stash");
          copyDir(exp, new File(game2, "save-import"));
          r = SaveTransfer.run(game2, save2, "20261101-140000");
          File[] inbox = new File(save2, "_cloudinbox").listFiles();
          check(r.size() == 1 && r.get(0).merge == SaveTransfer.MERGE_QUEUED && inbox != null && inbox.length == 1, "another phone: stash merged");
          check(!new File(d2, "files/save-transfer-id").exists() && read(new File(save2, "yyc/yyc.d2s")).equals("v"), "importing writes no id; the character is added"); }
        // 只有游戏设置的 save-import：算存档，手机上没有设置就导进来，有了就报「已在手机上」，不当成认不出改名 rejected
        // A save-import holding only the game settings: counts as saves; imported when the phone has no settings, reported as already on the phone otherwise, not renamed to rejected
        { File d = fresh(base, "settings-new"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save"); character(save, "yyc", "v");
          write(new File(game, "save-import/Settings/Settings.json"), "{\"lang\":1}");
          List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261104-120000");
          check(r.size() == 1 && r.get(0).kind == SaveTransfer.IMPORTED && "Settings".equals(r.get(0).path) && read(new File(save, "Settings/Settings.json")).equals("{\"lang\":1}"), "settings-only import onto a phone without settings");
          check(new File(game, "save-import.done-20261104-120000").isDirectory() && !new File(game, "save-import.rejected-20261104-120000").exists(), "settings-only import renamed done"); }
        { File d = fresh(base, "settings-have"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save"); write(new File(save, "Settings/Settings.json"), "phone");
          write(new File(game, "save-import/Settings/Settings.json"), "backup");
          List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261104-120000");
          check(r.size() == 1 && r.get(0).kind == SaveTransfer.IMPORTED && r.get(0).path == null && "Settings".equals(r.get(0).skipped) && read(new File(save, "Settings/Settings.json")).equals("phone"), "settings-only import onto a phone with settings: skipped, not rejected"); }
        // 中途失败：先导的 Ann 拷好了，Bob 有个文件读不出 → Ann 撤回，存档回到导入之前，save-import 留着下次再导
        // Failing halfway: Ann (first by name) is copied, one of Bob's files cannot be read -> Ann is taken back, the saves are as before, save-import stays for next time
        { File d = fresh(base, "halfway"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save"); character(save, "yyc", "v");
          File in = new File(game, "save-import"); character(in, "Ann", "a"); character(in, "Bob", "b");
          File bad = new File(in, "Bob/Bob.key");
          if (bad.setReadable(false, false) && !bad.canRead()) {
              List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261104-120000");
              check(r.size() == 1 && r.get(0).kind == SaveTransfer.FAILED, "halfway failure reported as failed");
              check(!new File(save, "Ann").exists() && !new File(save, "Bob").exists() && read(new File(save, "yyc/yyc.d2s")).equals("v"), "halfway failure: the already-added character is taken back");
              check(in.isDirectory() && !new File(d, "files/save.import.part").exists(), "halfway failure: save-import kept, part gone");
              bad.setReadable(true, false);
          } else System.out.println("SaveTransferTest: running as root, the halfway-failure case is skipped"); }
        // 编年史仓库侧文件 <共享仓库名>.swvault（存档根的单个文件，#241）：导出带上；刚装好的手机导入时拷进来
        // The Chronicle stash side file <shared stash name>.swvault (a single file at the saves root, #241): the export carries it; importing onto a fresh phone copies it in
        { File d = fresh(base, "vault-fresh"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save");
          character(save, "Bob", "b"); stash(save, "s"); write(new File(save, VAULT), "vault items");
          write(new File(game, "export"), "");
          check(SaveTransfer.run(game, save, "20261107-120000").get(0).kind == SaveTransfer.EXPORTED, "vault: export");
          File exp = new File(game, "save-export/20261107-120000");
          check(read(new File(exp, VAULT)).equals("vault items"), "vault: the export carries the Chronicle stash side file");
          File d2 = fresh(base, "vault-fresh-2"), game2 = new File(d2, "D2R Mobile"), save2 = new File(d2, "files/save");
          copyDir(exp, new File(game2, "save-import/20261107-120000"));
          List<SaveTransfer.Result> r = SaveTransfer.run(game2, save2, "20261107-130000");
          check(r.size() == 1 && r.get(0).kind == SaveTransfer.IMPORTED && r.get(0).merge == SaveTransfer.MERGE_NONE && r.get(0).path.contains(VAULT), "vault: fresh import result lists the vault");
          check(read(new File(save2, VAULT)).equals("vault items") && read(new File(save2, "ModernSharedStashSoftCoreV2/ModernSharedStashSoftCoreV2.d2i")).equals("s")
                && read(new File(save2, "Bob/Bob.d2s")).equals("b"), "vault: fresh import copies the vault next to the stash");
          check(!new File(d2, "files/save.import.part").exists(), "vault: part gone"); }
        // 只有侧文件的 save-import（从旧导出里只拿编年史那份补回来）：认得出、拷进来，不碰共享仓库、不进收件箱
        // A save-import holding only the side file (restoring just the Chronicle from an older export): recognised and copied in, the shared stash untouched, nothing queued
        { File d = fresh(base, "vault-only"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save");
          character(save, "yyc", "v"); stash(save, "phone stash");
          write(new File(game, "save-import/" + VAULT), "vault items");
          List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261107-120000");
          check(r.size() == 1 && r.get(0).kind == SaveTransfer.IMPORTED && VAULT.equals(r.get(0).path) && r.get(0).merge == SaveTransfer.MERGE_NONE, "vault-only import accepted");
          check(read(new File(save, VAULT)).equals("vault items") && read(new File(save, "ModernSharedStashSoftCoreV2/ModernSharedStashSoftCoreV2.d2i")).equals("phone stash")
                && !new File(save, "_cloudinbox").exists(), "vault-only import: vault in, stash untouched, nothing queued");
          check(new File(game, "save-import.done-20261107-120000").isDirectory(), "vault-only import renamed done"); }
        // 手机上已有侧文件：内容一样什么都不做；不一样就进并回收件箱（包里路径 = 文件名），手机上那份不动
        // The phone already has a side file: the same contents do nothing; different ones go to the merge inbox (path in the pack = the file name), the phone's copy untouched
        { File d = fresh(base, "vault-have"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save");
          stash(save, "phone stash"); write(new File(save, VAULT), "phone vault");
          write(new File(game, "save-import/" + VAULT), "phone vault");
          List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261107-120000");
          check(r.size() == 1 && r.get(0).kind == SaveTransfer.IMPORTED && r.get(0).path == null && r.get(0).merge == SaveTransfer.MERGE_NONE && !new File(save, "_cloudinbox").exists(), "same vault: nothing to do");
          write(new File(game, "save-import/" + VAULT), "other vault");
          r = SaveTransfer.run(game, save, "20261107-130000");
          check(r.size() == 1 && r.get(0).kind == SaveTransfer.IMPORTED && r.get(0).merge == SaveTransfer.MERGE_QUEUED, "different vault: merge queued");
          check(read(new File(save, VAULT)).equals("phone vault"), "different vault: the phone's vault untouched");
          File[] entries = new File(save, "_cloudinbox").listFiles();
          check(entries != null && entries.length == 1, "different vault: one inbox entry");
          java.nio.ByteBuffer bb = java.nio.ByteBuffer.wrap(Files.readAllBytes(new File(entries[0], "mine.pack").toPath())).order(java.nio.ByteOrder.LITTLE_ENDIAN);
          bb.position(20); int nf = bb.getInt(); int pl = bb.getShort() & 0xffff; byte[] pth = new byte[pl]; bb.get(pth); bb.getLong(); byte[] body = new byte[bb.getInt()]; bb.get(body);
          check(nf == 1 && new String(pth, StandardCharsets.UTF_8).equals(VAULT) && body(VAULT, body).equals("other vault") && !bb.hasRemaining(), "different vault: pack holds the backup's vault at the root");
          write(new File(game, "save-import/" + VAULT), "other vault");
          r = SaveTransfer.run(game, save, "20261107-140000");
          check(r.get(0).merge == SaveTransfer.MERGE_ALREADY && new File(save, "_cloudinbox").listFiles().length == 1, "different vault: not queued twice"); }
        // 共享仓库和侧文件都不同：同一个条目里两份都有（按路径排序，侧文件在前）；没有侧文件时的摘要与原先一样（旧条目照样认作已并过）
        // Both the shared stash and the side file differ: one entry holds both (sorted by path, the side file first); without a side file the digest is the same as before (old entries are still recognised as merged)
        { File d = fresh(base, "vault-both"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save");
          stash(save, "phone stash"); write(new File(save, VAULT), "phone vault");
          File in = new File(game, "save-import"); stash(in, "other stash"); write(new File(in, VAULT), "other vault");
          List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261107-120000");
          check(r.size() == 1 && r.get(0).merge == SaveTransfer.MERGE_QUEUED, "stash + vault: merge queued");
          File[] entries = new File(save, "_cloudinbox").listFiles();
          java.nio.ByteBuffer bb = java.nio.ByteBuffer.wrap(Files.readAllBytes(new File(entries[0], "mine.pack").toPath())).order(java.nio.ByteOrder.LITTLE_ENDIAN);
          bb.position(20); int nf = bb.getInt(); String[] paths = new String[nf];
          for (int i = 0; i < nf; i++) { byte[] pth = new byte[bb.getShort() & 0xffff]; bb.get(pth); paths[i] = new String(pth, StandardCharsets.UTF_8); bb.getLong(); int len = bb.getInt(); bb.position(bb.position() + len); }
          check(nf == 2 && paths[0].equals(VAULT) && paths[1].equals("ModernSharedStashSoftCoreV2/ModernSharedStashSoftCoreV2.d2i"), "stash + vault: one pack, both files"); }
        // 同一台手机导回来：侧文件不同也不并（同共享仓库）；手机上没有的照样拷进来
        // Imported back on the same phone: a different side file is not merged (as for the stash); one the phone lacks is still copied in
        { File d = fresh(base, "vault-same-phone"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save");
          stash(save, "phone stash"); write(new File(save, VAULT), "before"); write(new File(game, "export"), "");
          SaveTransfer.run(game, save, "20261107-120000");
          File exp = new File(game, "save-export/20261107-120000");
          write(new File(save, VAULT), "after");
          copyDir(exp, new File(game, "save-import"));
          List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261107-130000");
          check(r.size() == 1 && r.get(0).merge == SaveTransfer.MERGE_SAME_PHONE && read(new File(save, VAULT)).equals("after") && !new File(save, "_cloudinbox").exists(), "same phone: a different vault is not merged");
          new File(save, VAULT).delete(); copyDir(exp, new File(game, "save-import"));
          r = SaveTransfer.run(game, save, "20261107-140000");
          check(r.size() == 1 && read(new File(save, VAULT)).equals("before"), "same phone: a missing vault is copied in"); }
        // 名字不是共享仓库的 .swvault、侧文件之外的散文件：不导（散着的共享仓库 .d2i 是电脑版的样子，现在会整理进文件夹导入，见下面 pc-flat）
        // A .swvault not named after a shared stash, and loose files other than the side file: not imported (a loose shared stash .d2i is the PC
        // layout and is now arranged into its folder and imported, see pc-flat below)
        { File d = fresh(base, "vault-other"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save"); character(save, "yyc", "v");
          File in = new File(game, "save-import"); character(in, "Bob", "b"); write(new File(in, "notes.swvault"), "x"); write(new File(in, "notes.txt"), "x");
          List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261107-120000");
          check(r.size() == 1 && "Bob".equals(r.get(0).path) && !new File(save, "notes.swvault").exists() && !new File(save, "notes.txt").exists(), "other loose files not imported"); }
        // 中途失败：先拷进来的侧文件也撤回
        // Failing halfway: a side file already copied in is taken back too
        { File d = fresh(base, "vault-halfway"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save"); character(save, "yyc", "v");
          File in = new File(game, "save-import"); write(new File(in, VAULT), "vault items"); character(in, "Zed", "z");
          File bad = new File(in, "Zed/Zed.key");
          if (bad.setReadable(false, false) && !bad.canRead()) {
              List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261107-120000");
              check(r.size() == 1 && r.get(0).kind == SaveTransfer.FAILED && !new File(save, VAULT).exists() && !new File(save, "Zed").exists(), "halfway failure: the copied vault is taken back");
              bad.setReadable(true, false);
          } else System.out.println("SaveTransferTest: running as root, the vault halfway-failure case is skipped"); }
        // 极乐世界名单：只对这一次导进来的角色照备份设。Ann（备份名单里有）加上；Bob（没有）从手机名单去掉（手机上删掉的同名旧角色留下的）；
        // yyc 手机上已有、没导，名单不动；手机上的 Old 照旧；备份名单的 \r\n 与空行照读
        // The Elysium list: set from the backup only for the characters this import adds. Ann (in the backup's list) is added; Bob (not in it) is
        // removed from the phone's list (left there by a deleted character of the same name); yyc is already on the phone and not imported, so its
        // entry stays as it is; the phone's Old stays; the backup's \r\n and empty lines are read fine
        { File d = fresh(base, "elysium"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save");
          character(save, "yyc", "phone"); write(new File(save, "sw_elysium.txt"), "Old\nBob\n");
          File in = new File(game, "save-import"); character(in, "Ann", "a"); character(in, "Bob", "b"); character(in, "yyc", "other");
          write(new File(in, "sw_elysium.txt"), "Ann\r\n\r\nyyc\r\n");
          List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261113-120000");
          check(r.size() == 1 && r.get(0).kind == SaveTransfer.IMPORTED && "Ann, Bob".equals(r.get(0).path) && "yyc".equals(r.get(0).skipped), "elysium: Ann and Bob imported, yyc skipped");
          check(read(new File(save, "sw_elysium.txt")).equals("Old\nAnn\n"), "elysium: Ann added, Bob's old entry removed, Old kept, yyc not added");
          check(!new File(save, "sw_elysium.txt.tmp").exists(), "elysium: no temporary file left"); }
        // 手机上没有名单：导进来的极乐世界角色新建一份；备份没有名单、手机上也没有：不多出文件；只剩被去掉的名字：文件删掉
        // No list on the phone: one is created for an imported Elysium character; no list in the backup or on the phone: no file appears; only
        // removed names left: the file is deleted
        { File d = fresh(base, "elysium-new"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save"); character(save, "yyc", "v");
          File in = new File(game, "save-import"); character(in, "Ann", "a"); write(new File(in, "sw_elysium.txt"), "Ann\n");
          SaveTransfer.run(game, save, "20261113-120000");
          check(read(new File(save, "sw_elysium.txt")).equals("Ann\n"), "elysium: list created for the imported character"); }
        { File d = fresh(base, "elysium-none"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save"); character(save, "yyc", "v");
          File in = new File(game, "save-import"); character(in, "Ann", "a");
          SaveTransfer.run(game, save, "20261113-120000");
          check(new File(save, "Ann/Ann.d2s").isFile() && !new File(save, "sw_elysium.txt").exists(), "elysium: no list anywhere, none created"); }
        { File d = fresh(base, "elysium-empty"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save"); write(new File(save, "sw_elysium.txt"), "Bob\n");
          File in = new File(game, "save-import"); character(in, "Bob", "b");
          SaveTransfer.run(game, save, "20261113-120000");
          check(new File(save, "Bob/Bob.d2s").isFile() && !new File(save, "sw_elysium.txt").exists(), "elysium: list left empty is deleted"); }
        // 导出再导回（同一台手机删掉角色后恢复）：名单跟着回来
        // Export and import back (a character deleted on this phone and restored): the list comes back with it
        { File d = fresh(base, "elysium-roundtrip"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save");
          character(save, "Ann", "a"); write(new File(save, "sw_elysium.txt"), "Ann\n"); write(new File(game, "export"), "");
          SaveTransfer.run(game, save, "20261113-120000");
          File exp = new File(game, "save-export/20261113-120000");
          check(read(new File(exp, "sw_elysium.txt")).equals("Ann\n"), "elysium: the export carries the list");
          for (File f : new File(save, "Ann").listFiles()) f.delete();
          new File(save, "Ann").delete(); new File(save, "sw_elysium.txt").delete();
          copyDir(exp, new File(game, "save-import"));
          List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261113-130000");
          check(r.size() == 1 && "Ann".equals(r.get(0).path) && read(new File(save, "sw_elysium.txt")).equals("Ann\n"), "elysium: restored character is Elysium again"); }
        // 名单改过之后导入失败（并回收件箱写不进去）：角色撤回，名单还原成原来的样子
        // The import fails after the list was changed (the merge inbox cannot be written): the character is taken back and the list is restored
        { File d = fresh(base, "elysium-fail"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save");
          stash(save, "phone stash"); write(new File(save, "sw_elysium.txt"), "Old\n"); write(new File(save, "_cloudinbox"), "not a folder");
          File in = new File(game, "save-import"); character(in, "Ann", "a"); stash(in, "other stash"); write(new File(in, "sw_elysium.txt"), "Ann\n");
          List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261113-120000");
          check(r.size() == 1 && r.get(0).kind == SaveTransfer.FAILED, "elysium: failure after the list change reported as failed");
          check(!new File(save, "Ann").exists() && read(new File(save, "sw_elysium.txt")).equals("Old\n") && in.isDirectory(), "elysium: character taken back, list restored, save-import kept"); }
        { File d = fresh(base, "elysium-fail-new"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save");
          stash(save, "phone stash"); write(new File(save, "_cloudinbox"), "not a folder");
          File in = new File(game, "save-import"); character(in, "Ann", "a"); stash(in, "other stash"); write(new File(in, "sw_elysium.txt"), "Ann\n");
          List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261113-120000");
          check(r.size() == 1 && r.get(0).kind == SaveTransfer.FAILED && !new File(save, "sw_elysium.txt").exists(), "elysium: a list created by the failed import is removed again"); }
        // 文件夹改名被拒（#281：三星 Android 17 的 Download 里）：导出照样到位、不留 .part；save-import 照样变成 .done / .rejected（拷过去、原处删掉）；
        // 拷也拷不进去时报错，错误里带改名被拒的原因，目标不留半份、原处不动
        // Folder renames refused (#281: in Download on a Samsung with Android 17): the export still ends up in place with no .part left; save-import still
        // becomes .done / .rejected (copied over, the original deleted); when the copy fails too, the error names why the rename was refused, no half
        // target is left and the original is untouched
        SaveTransfer.refuseRenameForTest = true;
        try {
            { File d = fresh(base, "refused-export"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save");
              character(save, "yyc", "v1"); stash(save, "stash"); write(new File(game, "export"), "");
              List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261202-170612");
              File out = new File(game, "save-export/20261202-170612");
              check(r.size() == 1 && r.get(0).kind == SaveTransfer.EXPORTED && r.get(0).path.equals("save-export/20261202-170612"), "refused rename: export still reported as exported");
              check(read(new File(out, "yyc/yyc.d2s")).equals("v1") && read(new File(out, "ModernSharedStashSoftCoreV2/ModernSharedStashSoftCoreV2.d2i")).equals("stash"), "refused rename: export copied into place");
              check(!new File(out.getPath() + ".part").exists() && !new File(game, "export").exists() && read(new File(save, "yyc/yyc.d2s")).equals("v1"), "refused rename: no part left, marker gone, saves untouched"); }
            { File d = fresh(base, "refused-import"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save"); character(save, "yyc", "v");
              File in = new File(game, "save-import"); character(in, "Ann", "a");
              List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261202-170612");
              check(r.size() == 1 && r.get(0).kind == SaveTransfer.IMPORTED && "Ann".equals(r.get(0).path) && read(new File(save, "Ann/Ann.d2s")).equals("a"), "refused rename: import still adds");
              check(!in.exists() && read(new File(game, "save-import.done-20261202-170612/Ann/Ann.d2s")).equals("a"), "refused rename: save-import still becomes .done"); }
            { File d = fresh(base, "refused-reject"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save"); character(save, "yyc", "keep");
              write(new File(game, "save-import/readme.txt"), "x");
              List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261202-170612");
              check(r.size() == 1 && r.get(0).kind == SaveTransfer.IMPORT_REJECTED && r.get(0).path.equals("save-import.rejected-20261202-170612"), "refused rename: rejected result");
              check(!new File(game, "save-import").exists() && new File(game, "save-import.rejected-20261202-170612/readme.txt").isFile(), "refused rename: save-import still becomes .rejected"); }
            { File d = fresh(base, "refused-copy"), from = new File(d, "from"), ro = new File(d, "ro"); write(new File(from, "a/b.txt"), "b"); ro.mkdirs();
              if (ro.setWritable(false, false) && !ro.canWrite()) {
                  File to = new File(ro, "to"); String msg = "";
                  try { SaveTransfer.moveDir(from, to); } catch (IOException e) { msg = String.valueOf(e.getMessage()); }
                  check(msg.contains("refused (test)") && msg.contains("copy:"), "refused rename and failed copy: the error names both (" + msg + ")");
                  check(!to.exists() && read(new File(from, "a/b.txt")).equals("b"), "refused rename and failed copy: no half target, original untouched");
                  ro.setWritable(true, false);
              } else System.out.println("SaveTransferTest: running as root, the refused-copy case is skipped"); }
        } finally { SaveTransfer.refuseRenameForTest = false; }
        // 文件夹名与存档名只差大小写（#281：zanna/ 里放着 Zanna.d2s）：按 .d2s 的写法放进来；名字只差大小写的其它文件也改成这个写法
        // Folder and save names that differ only in case (#281: Zanna.d2s inside zanna/): placed under the .d2s spelling; other files whose
        // names differ only in case take that spelling too
        { File d = fresh(base, "case"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save"); character(save, "yyc", "v");
          File in = new File(game, "save-import");
          write(new File(in, "zanna/Zanna.d2s"), "zanna save"); write(new File(in, "zanna/Zanna.key"), "zanna key"); write(new File(in, "zanna/zanna.ma0"), "zanna map");
          List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261203-190000");
          check(r.size() == 1 && r.get(0).kind == SaveTransfer.IMPORTED && "Zanna".equals(r.get(0).path), "case: imported under the .d2s spelling");
          check(read(new File(save, "Zanna/Zanna.d2s")).equals("zanna save") && read(new File(save, "Zanna/Zanna.key")).equals("zanna key"), "case: folder named after the .d2s");
          check(read(new File(save, "Zanna/Zanna.ma0")).equals("zanna map") && has(new File(save, "Zanna"), "Zanna.ma0"), "case: other files take the same spelling");
          check(has(save, "Zanna") && !has(save, "zanna"), "case: no lowercase folder");
          write(new File(in, "ZANNA/Zanna.d2s"), "again");
          r = SaveTransfer.run(game, save, "20261203-190001");
          check(r.size() == 1 && r.get(0).kind == SaveTransfer.IMPORTED && r.get(0).path == null && "Zanna".equals(r.get(0).skipped) && read(new File(save, "Zanna/Zanna.d2s")).equals("zanna save"), "case: a second import of the same character is skipped by its .d2s name"); }
        // 电脑版平铺的存档（#281）：刚装好的手机上，角色、共享仓库、设置与过滤规则都按 App 的样子进来；不认识的散文件不动
        // A flat PC save folder (#281): on a fresh phone the character, the shared stash, the settings and the filter rules all come in the App's
        // way; unknown loose files are left alone
        { File d = fresh(base, "pc-flat"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save");
          File in = new File(game, "save-import");
          write(new File(in, "Zanna.d2s"), "pc save"); write(new File(in, "Zanna.key"), "pc key"); write(new File(in, "ModernSharedStashSoftCoreV2.d2i"), "pc stash");
          write(new File(in, "Settings.json"), "{}"); write(new File(in, "lootfilter.json"), "{}"); write(new File(in, "Starter - Amz.fltr"), "f"); write(new File(in, "AchievementTracker.json"), "a");
          List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261203-200000");
          check(r.size() == 1 && r.get(0).kind == SaveTransfer.IMPORTED && r.get(0).path != null && r.get(0).path.contains("Zanna") && r.get(0).path.contains("ModernSharedStashSoftCoreV2"), "pc flat: imported");
          check(read(new File(save, "Zanna/Zanna.d2s")).equals("pc save") && read(new File(save, "Zanna/Zanna.key")).equals("pc key"), "pc flat: character folder");
          check(read(new File(save, "ModernSharedStashSoftCoreV2/ModernSharedStashSoftCoreV2.d2i")).equals("pc stash"), "pc flat: shared stash folder");
          check(new File(save, "Settings/Settings.json").isFile() && new File(save, "Settings/lootfilter.json").isFile() && new File(save, "Settings/Starter - Amz.fltr").isFile(), "pc flat: settings and filter rules");
          check(!new File(save, "AchievementTracker.json").exists(), "pc flat: unknown loose files not imported"); }
        // 整个电脑存档文件夹拷进来（save-import/Diablo II Resurrected/…）、手机上已有共享仓库：角色加进来，仓库进并回收件箱
        // The whole PC save folder copied in (save-import/Diablo II Resurrected/...) onto a phone with a shared stash: the character is added and the
        // stash goes to the merge inbox
        { File d = fresh(base, "pc-folder"), game = new File(d, "D2R Mobile"), save = new File(d, "files/save"); stash(save, "phone stash");
          File in = new File(game, "save-import/Diablo II Resurrected");
          write(new File(in, "Zanna.d2s"), "pc save"); write(new File(in, "Zanna.key"), "pc key"); write(new File(in, "ModernSharedStashSoftCoreV2.d2i"), "pc stash");
          List<SaveTransfer.Result> r = SaveTransfer.run(game, save, "20261203-200001");
          File[] inbox = new File(save, "_cloudinbox").listFiles();
          check(r.size() == 1 && r.get(0).kind == SaveTransfer.IMPORTED && "Zanna".equals(r.get(0).path) && r.get(0).merge == SaveTransfer.MERGE_QUEUED && inbox != null && inbox.length == 1, "pc folder: character added, stash queued for merging");
          check(read(new File(save, "ModernSharedStashSoftCoreV2/ModernSharedStashSoftCoreV2.d2i")).equals("phone stash"), "pc folder: the phone's stash file itself unchanged"); }
        System.out.println("SaveTransferTest OK, checks=" + checks);
    }
}
