package com.xiaoboluo.d2r;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

// Unpacking the build's parts, its progress, and whole builds with a stand-in for run.sh: finished, failed, stopped, paused, and stopped while the
// result is moved into the app
public final class PackJobTest {
    private static int checks;
    private static void check(boolean ok, String what) { checks++; if (!ok) throw new AssertionError(what); }
    private static File base; private static int n;
    private static File fresh() { File f = new File(base, "t" + n++); f.mkdirs(); return f; }
    private static File write(File f, String s) throws IOException { f.getParentFile().mkdirs(); Files.write(f.toPath(), s.getBytes(StandardCharsets.UTF_8)); return f; }
    private static String read(File f) throws IOException { return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8); }

    private static byte[] zip(String... names) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(b)) { for (String s : names) { z.putNextEntry(new ZipEntry(s)); z.write(("content of " + s).getBytes(StandardCharsets.UTF_8)); z.closeEntry(); } }
        return b.toByteArray();
    }

    static void parts() throws IOException {
        File home = new File(fresh(), "builder"), lib = fresh(), lib2 = fresh(); byte[] one = zip("run.sh", "python/lib/a.py", "shaders/queries/q.xgs"); int[] opened = {0};
        for (File l : List.of(lib, lib2)) for (String[] p : PackParts.PROGRAMS) write(new File(l, p[1]), "program in " + l.getName());
        PackParts.Source source = () -> { opened[0]++; return new ByteArrayInputStream(one); };
        File p = PackParts.ready(home, "one", source, lib);
        check(p.equals(new File(home, "one")) && read(new File(p, "python/lib/a.py")).equals("content of python/lib/a.py") && !new File(p, "run.sh").canWrite(), "unpacked, read-only");
        check(read(new File(p, "python/python3")).equals("program in " + lib.getName()), "the programs are links into the library folder");
        PackParts.ready(home, "one", source, lib2); check(opened[0] == 1 && read(new File(p, "shaders/dmsh_run")).equals("program in " + lib2.getName()), "unpacked once; an update of the app moves the links");
        write(new File(home, "two.part/half"), "x"); PackParts.ready(home, "two", source, lib);
        check(opened[0] == 2 && !p.exists() && !new File(home, "two/half").exists() && read(new File(lib2, "libdmsh_run.so")).startsWith("program"), "another version: the old one goes, but not what its links lead to");
        for (byte[] bad : new byte[][] { zip("../out"), zip("a/../../out"), zip(), new byte[] {1, 2, 3} }) {
            boolean refused = false; try { PackParts.ready(home, "bad", () -> new ByteArrayInputStream(bad), lib); } catch (IOException e) { refused = true; }
            check(refused && !new File(home, "bad").exists() && !new File(home, "out").exists(), "damaged or hostile ZIP");
        }
        new File(lib, "libdmpython.so").delete(); boolean refused = false; try { PackParts.ready(home, "three", source, lib); } catch (IOException e) { refused = true; } check(refused, "a program is missing");
    }

    static void progress() {
        // As on the Thor, with a pause: never backwards, and the time left is about right
        String[] steps = {"program", "pictures", "overlay", "unpack", "translate", "pack", "finish"}; int[] seconds = {50, 21, 95, 1, 213, 50, 5};
        for (double slow : new double[] {1, 2.5, .3}) {
            PackProgress p = new PackProgress(); long t = 1000; double last = 0; double total = 435 * slow; long begin = t;
            check(p.fraction(t) == 0 && p.shown() == 1, "nothing yet");
            for (int i = 0; i < 7; i++) {
                p.line("@step " + steps[i], t); long from = t, to = t + (long) (seconds[i] * slow * 1000);
                for (; t < to; t += 500) {
                    if (i >= 4 && i < 6) p.line("@part " + (int) (6959 * (t - from) / (to - from)) + " 6959", t);
                    double f = p.fraction(t); check(f >= last - 1e-9 && f <= 1, "never backwards: " + steps[i] + " " + last + " " + f); last = f;
                    double left = total - (t - begin) / 1000.0, says = p.secondsLeft(t);
                    if ((t - begin) / 1000.0 > .5 * total) check(Math.abs(says - left) < .35 * total * (slow == 1 ? .2 : 1), "time left at " + steps[i] + ", speed " + slow + ": " + says + " instead of " + left);
                }
                t = to; check(p.shown() == (i == 0 ? 1 : i < 3 ? 2 : 3), "step on the screen");
            }
            check(p.fraction(t) > .98, "at the end: " + p.fraction(t));
        }
        PackProgress p = new PackProgress(); p.line("@step pictures", 0); double f = p.fraction(10_000); p.line("@paused", 10_000);
        check(p.fraction(200_000) == f && p.secondsLeft(200_000) > 0, "stands still while paused"); p.line("@running", 200_000); check(Math.abs(p.fraction(200_001) - f) < .001 && p.fraction(205_000) > f, "and goes on from there");
        // Goes on after a stop: the finished steps pass at once and don't count as speed
        PackProgress q = new PackProgress(); for (int i = 0; i < 5; i++) q.line("@step " + steps[i], 100 * i);
        q.line("@part 3500 7000", 2000); check(Math.abs(q.fraction(2000) - (167 + 106.5) / 435) < .001, "in the middle"); check(Math.abs(q.secondsLeft(2000) - 161) < 20, "time left after a stop: " + q.secondsLeft(2000));
        for (String s : new String[] { "@part x 5", "@part 5", "@step nonsense", "@", "@part 1 0", "@new" }) q.line(s, 3000); check(q.fraction(3000) <= 1 && q.shown() == 3, "lines it doesn't know");
    }

    // What run.sh would do, in a few lines
    private static final String GOOD = "mkdir -p \"$2/android/out\" \"$2/android/shaders\" \"$2/android/overlay\"\necho new > \"$2/android/out/main.patched.bin\"\necho new > \"$2/android/shaders/0.xgs\"\necho new > \"$2/android/overlay/overlay.manifest\"\n"
        + "echo new > \"$2/android/derived.tsv\"\necho \"$1 $3 $DM_APP_WORK\" > \"$2/android/pack_info.txt\"\n";
    private static PackJob job(File app, File game, String script, Runnable changed) throws IOException {
        File parts = fresh(); write(new File(parts, "run.sh"), script);
        return new PackJob(game, new File(app, "build/id"), app, () -> parts, 3, System::currentTimeMillis, changed);
    }
    private static void until(java.util.function.BooleanSupplier done, String what) throws InterruptedException { for (int i = 0; i < 500 && !done.getAsBoolean(); i++) Thread.sleep(10); check(done.getAsBoolean(), what); }

    static void builds() throws Exception {
        File app = fresh(), game = fresh(), work = new File(app, "build/id"), dm = new File(app, "dm"); write(new File(game, "ExeFS/main"), "x");
        for (String f : new String[] {"out/main.patched.bin", "out/extra", "shaders/old.xgs", "overlay/overlay.manifest", "overlay_variants/a", "derived.tsv", "pack_info.txt", "import.part/x", "boot.log"}) write(new File(dm, f), "old");
        List<Integer> states = new ArrayList<>(); PackJob[] j = {null};
        // Stopped in the middle: the app keeps its old files, and the state is remembered
        String wait = "echo hello\necho '@step overlay'\nread -r x\necho \"the app is gone\"\nexit 3\n";
        j[0] = job(app, game, wait, () -> states.add(j[0].state)); check(PackJob.left(work) == null, "nothing left over"); j[0].start();
        until(() -> j[0].progress.shown() == 2 && PackJob.left(work).percent > 10, "it runs"); j[0].stop(); until(() -> !j[0].active(), "it ends");
        check(j[0].state == PackJob.STOPPED && read(new File(dm, "pack_info.txt")).equals("old") && read(new File(work, "log.txt")).startsWith("hello"), "stopped");
        PackJob.Left left = PackJob.left(work); check(left.game.equals(game) && left.percent == 16, "remembered: " + left.percent);
        PackJob other = job(app, new File(base, "other"), wait, () -> { }); other.start(); until(() -> PackJob.left(work).game.getName().equals("other"), "another folder replaces the old note");
        other.stop(); until(() -> !other.active(), "it ends");
        // An error
        PackJob bad = job(app, game, "echo '5 s: 50 C, at most 60 C'\necho OSError: No space left on device\nexit 1\n", () -> { }); bad.run(); check(bad.state == PackJob.FAILED && bad.reason == PackJob.NO_SPACE && bad.detail.contains("No space"), "no space");
        bad = job(app, game, "echo what happened\necho 'ended after 5 s, hottest 60 C'\nexit 1\n", () -> { }); bad.run(); check(bad.state == PackJob.FAILED && bad.reason == PackJob.ERROR && bad.detail.equals("what happened"), "an error, with the last line of the log");
        bad = job(app, game, "exit 0\n", () -> { }); bad.run(); check(bad.state == PackJob.FAILED, "it says it is finished, but made nothing"); check(PackJob.left(work) == null, "nothing to continue after an error");
        bad = job(app, new File(base, "gone"), "exit 1\n", () -> { }); bad.run(); check(bad.reason == PackJob.NO_FILES, "the SD card was taken out");
        // Paused before it has begun and during it
        PackJob p = job(app, game, "while read -r x; do echo \"got $x\"; case $x in p) echo @paused ;; g) echo @running; exit 5 ;; esac; done\n".replace("read -r x", "x=$(dd bs=1 count=1 2> /dev/null); [ -n \"$x\" ]"), () -> { });
        p.hold(true); p.start(); until(() -> p.state == PackJob.COOLING, "paused"); p.hold(true); p.hold(false); until(() -> p.state == PackJob.FAILED, "went on"); check(p.detail.equals("got g"), "each letter once");
        // Finished: moved into the app
        PackJob ok = job(app, game, GOOD, () -> { }); ok.run();
        check(ok.state == PackJob.DONE && !work.exists() && PackJob.left(work) == null, "finished: " + ok.detail);
        check(read(new File(dm, "pack_info.txt")).trim().equals(game + " 3 " + work) && read(new File(dm, "shaders/0.xgs")).equals("new\n") && !new File(dm, "shaders/old.xgs").exists() && !new File(dm, "out/extra").exists(), "the new files are in the app");
        check(!new File(dm, "overlay_variants").exists() && !new File(dm, "import.part").exists() && read(new File(dm, "boot.log")).equals("old"), "leftovers are gone, other files stay");
        check(GameLock.take(app), "the lock is free again"); GameLock.release();
    }

    // Stopped at any point of the move, what is in the app never looks like a pack, and the next start finishes it without building
    static void store() throws Exception {
        String[] order = {"shaders", "overlay", "overlay_variants", "derived.tsv", "out", "pack_info.txt"};
        for (int done = 0; done <= order.length; done++) for (boolean variants : new boolean[] {true, false}) {
            File app = fresh(), dm = new File(app, "dm"), made = new File(app, "build/id/out/android"); write(new File(app, "build/id/state"), "99 /somewhere");
            for (int i = 0; i < order.length; i++) if (variants || i != 2) for (File to : List.of(dm, made)) {
                if (to == dm && i >= done && (i >= 4 || i > done)) continue;   // the old game program and pack_info.txt go first, the others one by one
                if (to == made && i < done) continue;
                write(new File(to, order[i].contains(".") ? order[i] : order[i] + (i == 4 ? "/main.patched.bin" : "/x")), to == made || i < done ? "new" : "old");
            }
            GameFolder.Pack half = GameFolder.Pack.at(dm);
            if (done < 5) check(half == null || half.missing != null && !new File(dm, "out/main.patched.bin").exists(), "not taken for a pack after " + done);
            if (done == order.length) continue;
            PackJob j = job(app, app, "echo must not build again\nexit 1\n", () -> { }); j.run(); check(j.state == PackJob.DONE, "finished after " + done + ": " + j.detail);
            for (int i = 0; i < order.length; i++) { File f = new File(dm, order[i].contains(".") ? order[i] : order[i] + (i == 4 ? "/main.patched.bin" : "/x")); check(f.exists() == (variants || i != 2) && (!f.exists() || read(f).equals("new")), order[i] + " after " + done); }
        }
    }

    public static void main(String[] a) throws Exception {
        base = Files.createTempDirectory("dm-pack-job").toFile();
        try { parts(); progress(); builds(); store(); } finally { PackParts.delete(base); }
        System.out.println("PackJobTest OK, checks=" + checks);
    }
}
