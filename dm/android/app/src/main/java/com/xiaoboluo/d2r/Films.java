package com.xiaoboluo.d2r;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.function.IntConsumer;

// The story films in the game's archives: are they there, and leaving them out to save space (docs/fork/plans/cutscenes-off.md).
// An archive without its films is written again with gaps in their place. A gap takes no space, and it reads as zeros. The archive keeps its size, and
// everything else in it stays where it was, so neither the game nor the pack build has to know. A film that is gone ends at once (hle_movie.c).
// It is one way: to get the films back, the player copies the archives again.
// Plain Java without Android classes: dm/android/tests/FilmsTest.java
final class Films {
    static final int DONE = 0, FAILED = 1, NO_SPACE = 2, NO_GAPS = 3;   // how leaveOut() ended. NO_GAPS: the card's format always stores the zeros

    static final class Film {
        final String archive, key; final long at, size;   // key: how the MD5 of the film's header begins, which is also its address in the game's index
        Film(String archive, long at, long size, String key) { this.archive = archive; this.at = at; this.size = size; this.key = key; }
    }
    // The same places in 1.0.34 and 1.0.35. Not in this list: the two logos, and the pictures behind the title and the credits. They are small or no films.
    // The last two archives have Chinese and Japanese versions. Only a player who copied all archives has them
    static final Film[] ALL = {
        new Film("00-00000002.data", 297514551L, 94752070, "ad8a0dd9818a77832b"),    // the end of act 5
        new Film("00-00000002.data", 399866090L, 141430195, "353fe6aa5963cc6c4a"),   // the end of act 4
        new Film("00-00000002.data", 541296285L, 146962981, "604a9d4f626764ac27"),   // act 2
        new Film("00-00000002.data", 688259266L, 158849037, "cd2408011687506962"),   // act 4
        new Film("00-00000002.data", 847108949L, 184118716, "2ece4e0bf128f0fcad"),   // act 5
        new Film("00-00000003.data", 0, 196251089, "3d00d8130fb39719f4"),            // act 3
        new Film("00-00000003.data", 196251089L, 320820168, "dd877c637967d9aa28"),   // the opening
        new Film("12-00000001.data", 219402875L, 320820796, "0ce098585006f62831"),
        new Film("14-00000001.data", 218926301L, 184141890, "d985228f8adaa7a36c"),
        new Film("14-00000001.data", 403068191L, 320822988, "767961dd655ab034dd")};
    private static final String PART = ".without-films";   // the new archive while it is written
    private static final int BLOCK = 1 << 20, RESERVE = 50_000_000;

    interface Disk { long used(File f) throws IOException; }   // the space a file really takes

    final long there, gone;   // bytes. Both 0: no films were found
    private Films(long there, long gone) { this.there = there; this.gone = gone; }

    static Films look(File data) { return look(data, ALL); }
    static Films look(File data, Film[] all) {
        long there = 0, gone = 0;
        for (Film f : all) { int s = state(data, f); if (s > 0) there += f.size; else if (s == 0) gone += f.size; }
        return new Films(there, gone);
    }
    // 1 = there, 0 = left out, -1 = something else, or no such archive
    private static int state(File data, Film f) {
        File a = new File(data, f.archive);
        if (a.length() < f.at + f.size || new File(a.getPath() + ".holes").exists()) return -1;   // with a table of left out ranges, everything is in another place
        try (RandomAccessFile r = new RandomAccessFile(a, "r")) { r.seek(f.at); int m = r.readInt(); return m == 0x424c5445 ? 1 : m == 0 ? 0 : -1; } catch (IOException e) { return -1; }   // "BLTE"
    }

    // What is left when the app ended in the middle
    static void tidy(File data) { if (data != null) for (Film f : ALL) new File(data, f.archive + PART).delete(); }

    static int leaveOut(File data, Disk disk, IntConsumer percent) throws IOException { return leaveOut(data, ALL, disk, percent); }
    static int leaveOut(File data, Film[] all, Disk disk, IntConsumer percent) throws IOException {
        tidy(data);
        if (!gaps(data, disk)) return NO_GAPS;
        long todo = 0, done = 0;
        for (int i = 0, n; i < all.length; i += n) { n = same(all, i); if (any(data, all, i, n)) todo += kept(data, all, i, n); }
        for (int i = 0, n; i < all.length; i += n) {
            n = same(all, i); if (!any(data, all, i, n)) continue;
            for (int k = i; k < i + n; k++) if (state(data, all[k]) > 0 && !known(data, all[k])) throw new IOException("not the expected film in " + all[k].archive + " at " + all[k].at);
            long keep = kept(data, all, i, n);
            if (data.getUsableSpace() < keep + RESERVE) return NO_SPACE;   // for a moment, both are there
            File a = new File(data, all[i].archive), part = new File(a.getPath() + PART);
            try {
                try (RandomAccessFile in = new RandomAccessFile(a, "r"); RandomAccessFile out = new RandomAccessFile(part, "rw")) {
                    long size = in.length(), pos = 0; out.setLength(size);
                    for (int k = i; k <= i + n; k++) {
                        if (k < i + n && state(data, all[k]) < 0) continue;
                        long to = k < i + n ? all[k].at : size;
                        done = copy(in.getChannel(), out.getChannel(), pos, to, done, todo, percent);
                        if (k < i + n) pos = to + all[k].size;
                    }
                    out.getFD().sync();
                    if (in.length() != size || out.length() != size) throw new IOException(all[i].archive + " changed");
                }
                Files.move(part.toPath(), a.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } finally { part.delete(); }
        }
        return DONE;
    }
    private static int same(Film[] all, int i) { int n = 1; while (i + n < all.length && all[i + n].archive.equals(all[i].archive)) n++; return n; }
    private static boolean any(File data, Film[] all, int i, int n) { for (int k = i; k < i + n; k++) if (state(data, all[k]) > 0) return true; return false; }
    private static long kept(File data, Film[] all, int i, int n) { long s = new File(data, all[i].archive).length(); for (int k = i; k < i + n; k++) if (state(data, all[k]) >= 0) s -= all[k].size; return s; }

    // Is it really this film? Its header has a sum of every block, so the MD5 of the header is good for the whole
    private static boolean known(File data, Film f) throws IOException {
        try (RandomAccessFile r = new RandomAccessFile(new File(data, f.archive), "r")) {
            r.seek(f.at + 4); int n = r.readInt(); if (n < 12 || n > 1 << 20) return false;
            byte[] b = new byte[n]; r.seek(f.at); r.readFully(b); long size = n;
            for (int i = 12; i + 24 <= n; i += 24) size += ByteBuffer.wrap(b, i, 4).getInt();
            StringBuilder key = new StringBuilder(); for (byte x : MessageDigest.getInstance("MD5").digest(b)) key.append(String.format("%02x", x));
            return size == f.size && key.toString().startsWith(f.key);
        } catch (NoSuchAlgorithmException e) { throw new IOException(e); }
    }
    private static long copy(FileChannel in, FileChannel out, long from, long to, long done, long all, IntConsumer percent) throws IOException {
        ByteBuffer b = ByteBuffer.allocateDirect(BLOCK);
        while (from < to) {
            b.clear().limit((int) Math.min(BLOCK - from % BLOCK, to - from));
            if (in.read(b, from) <= 0) throw new IOException("the archive ends early");
            b.flip(); while (b.hasRemaining()) { int n = out.write(b, from); from += n; done += n; }
            percent.accept((int) (100 * done / Math.max(1, all)));
        }
        return done;
    }
    // SD cards with FAT or exFAT have no gaps: there the archive would take as much space as before
    private static boolean gaps(File data, Disk disk) throws IOException {
        File f = new File(data, "gap-test" + PART);
        try {
            try (RandomAccessFile r = new RandomAccessFile(f, "rw")) { r.seek(16 << 20); r.write(1); r.getFD().sync(); }
            return disk.used(f) < 1 << 20;
        } finally { f.delete(); }
    }
}
