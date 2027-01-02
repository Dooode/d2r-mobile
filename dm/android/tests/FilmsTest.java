package com.xiaoboluo.d2r;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.stream.Stream;

// Leaving the films out of small made-up archives: what is kept, the space, and everything that can be wrong. With a folder as argument (a copy of a real
// data folder), it leaves the films out of that one
public final class FilmsTest {
    private static int checks;
    private static void check(boolean ok, String what) { checks++; if (!ok) throw new AssertionError(what); }
    private static final Random random = new Random(1);
    private static File base; private static int n;
    private static File fresh() { File f = new File(base, "t" + n++); f.mkdirs(); return f; }
    private static byte[] noise(int n) { byte[] b = new byte[n]; random.nextBytes(b); return b; }
    private static void put(byte[] to, int at, byte[] b) { System.arraycopy(b, 0, to, at, b.length); }
    private static long used(File f) throws IOException {
        String os = System.getProperty("os.name"); Process p = new ProcessBuilder("stat", os.startsWith("Mac") ? "-f" : "-c", "%b", f.getPath()).start();
        return 512 * Long.parseLong(new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim());
    }

    // A film as the game stores it: header with one sum for each block, then the blocks
    private static byte[] film(int blocks, int size) throws Exception {
        ByteArrayOutputStream head = new ByteArrayOutputStream(), body = new ByteArrayOutputStream(); DataOutputStream h = new DataOutputStream(head);
        h.writeBytes("BLTE"); h.writeInt(12 + 24 * blocks); h.writeInt(0x0f000000 | blocks);
        for (int i = 0; i < blocks; i++) { byte[] b = noise(size); h.writeInt(size); h.writeInt(size - 1); h.write(MessageDigest.getInstance("MD5").digest(b)); body.write(b); }
        head.write(body.toByteArray()); return head.toByteArray();
    }
    private static String key(byte[] film, int blocks) throws Exception {
        StringBuilder s = new StringBuilder(); for (byte b : MessageDigest.getInstance("MD5").digest(Arrays.copyOf(film, 12 + 24 * blocks))) s.append(String.format("%02x", b)); return s.substring(0, 18);
    }

    private static final int M = 1 << 20;
    private static byte[] one, two; private static Films.Film[] films;
    // Two archives, films in the middle, side by side, at the beginning and at the end, not on even addresses
    private static File data() throws Exception {
        one = noise(9 * M + 123); two = noise(40 * M + 77); byte[] a = film(40, 65537), b = film(20, 65537), c = film(16, 65537), d = film(400, 65537); int at = 2 * M + 4321;
        put(one, at, a); put(one, at + a.length, b); put(two, 0, c); put(two, two.length - d.length, d);
        films = new Films.Film[] { new Films.Film("a.data", at, a.length, key(a, 40)), new Films.Film("a.data", at + a.length, b.length, key(b, 20)), new Films.Film("b.data", 0, c.length, key(c, 16)),
            new Films.Film("b.data", two.length - d.length, d.length, key(d, 400)), new Films.Film("not-copied.data", 5, 5, "00") };
        File f = fresh(); Files.write(new File(f, "a.data").toPath(), one); Files.write(new File(f, "b.data").toPath(), two); return f;
    }
    private static byte[] without(byte[] whole, String archive) { byte[] b = whole.clone(); for (Films.Film f : films) if (f.archive.equals(archive)) Arrays.fill(b, (int) f.at, (int) (f.at + f.size), (byte) 0); return b; }
    private static boolean is(File f, byte[] b) throws IOException { return Arrays.equals(Files.readAllBytes(f.toPath()), b); }

    static void leaves() throws Exception {
        File d = data(), a = new File(d, "a.data"), b = new File(d, "b.data"); long all = 0; for (int i = 0; i < 4; i++) all += films[i].size;
        Films f = Films.look(d, films); check(f.there == all && f.gone == 0, "all there"); long before = used(a) + used(b); int[] last = {0};
        check(Films.leaveOut(d, films, FilmsTest::used, p -> { check(p >= last[0] && p <= 100, "percent " + p); last[0] = p; }) == Films.DONE && last[0] == 100, "done");
        check(is(a, without(one, "a.data")) && is(b, without(two, "b.data")), "everything else is as before, and in the same place");
        check(before - used(a) - used(b) > .9 * films[3].size, "space: " + (before - used(a) - used(b)) + " of " + all);   // a Mac stores gaps below 16 MB
        f = Films.look(d, films); check(f.there == 0 && f.gone == all && d.list().length == 2, "all gone, nothing else in the folder");
        long made = a.lastModified(); a.setLastModified(made - 100_000); made = a.lastModified();
        check(Films.leaveOut(d, films, FilmsTest::used, p -> { throw new AssertionError("nothing to do"); }) == Films.DONE && a.lastModified() == made, "a second time: nothing is written");
        Files.write(a.toPath(), one); f = Films.look(d, films); check(f.there == films[0].size + films[1].size && f.gone == all - f.there, "one archive copied again");
        check(Films.leaveOut(d, films, FilmsTest::used, p -> { }) == Films.DONE && Films.look(d, films).gone == all && is(b, without(two, "b.data")), "and left out again");
        // The end of the last archive was all film: it must keep its length
        check(b.length() == two.length, "length");
    }

    static void refuses() throws Exception {
        File d = data(), a = new File(d, "a.data"); byte[] other = one.clone(); other[(int) films[1].at + 20] ^= 1; Files.write(a.toPath(), other);
        boolean threw = false; try { Films.leaveOut(d, films, FilmsTest::used, p -> { }); } catch (IOException e) { threw = true; }
        check(threw && is(a, other) && d.list().length == 2, "another film than expected: nothing is changed");
        d = data(); a = new File(d, "a.data"); check(Films.leaveOut(d, films, f -> 17 << 20, p -> { }) == Films.NO_GAPS && is(a, one) && d.list().length == 2, "a card that stores the zeros");
        Files.write(a.toPath(), Arrays.copyOf(one, 3 * M)); Films f = Films.look(d, films); check(f.there == films[2].size + films[3].size, "half an archive");
        Files.write(a.toPath(), one); Files.write(new File(d, "a.data.holes").toPath(), "size 1\n".getBytes()); check(Films.look(d, films).there == f.there, "an archive with a table of left out ranges");
        check(Films.look(fresh(), films).there == 0 && Films.look(fresh()).gone == 0, "an empty folder");
        // It breaks off in the middle of the second archive
        File e = data(); threw = false; try { Films.leaveOut(e, films, FilmsTest::used, p -> { if (p > 85) throw new IllegalStateException(); }); } catch (IllegalStateException x) { threw = true; }
        check(threw && is(new File(e, "a.data"), without(one, "a.data")) && is(new File(e, "b.data"), two) && e.list().length == 2, "stopped: each archive is the old one or the new one");
        File p = new File(e, "00-00000003.data.without-films"); Files.write(p.toPath(), one); Films.tidy(e); check(!p.exists() && e.list().length == 2, "the rest of a killed app goes away"); Films.tidy(null);
    }

    static void list() {
        Set<String> keys = new HashSet<>(), done = new HashSet<>(); String last = ""; long end = 0;
        for (Films.Film f : Films.ALL) {
            if (!f.archive.equals(last)) { check(done.add(f.archive), "films of one archive are together"); last = f.archive; end = 0; }
            check(f.at >= end && f.size > 0 && f.key.length() == 18 && keys.add(f.key), "in order: " + f.archive + " " + f.at); end = f.at + f.size;
            for (int v = 0; v < GameFolder.SIZES.length; v++) for (int i = 0; i < 18; i++) if (GameFolder.ARCHIVES[i].equals(f.archive)) check(end <= GameFolder.SIZES[v][i], "inside the archive");
        }
    }

    private static void real(File data) throws IOException {
        Films f = Films.look(data); long space = data.getUsableSpace(), t = System.nanoTime(); System.out.println("there " + f.there + ", left out " + f.gone);
        int r = Films.leaveOut(data, FilmsTest::used, p -> { }); f = Films.look(data);
        System.out.println("result " + r + " after " + (System.nanoTime() - t) / 1_000_000 + " ms, there " + f.there + ", left out " + f.gone + ", space " + (data.getUsableSpace() - space));
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 1) { real(new File(args[0])); return; }
        base = Files.createTempDirectory("films").toFile();
        try { list(); leaves(); refuses(); }
        finally { try (Stream<java.nio.file.Path> s = Files.walk(base.toPath())) { s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); } }
        System.out.println("Films: " + checks + " checks passed");
    }
}
