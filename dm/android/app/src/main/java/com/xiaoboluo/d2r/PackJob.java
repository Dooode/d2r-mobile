package com.xiaoboluo.d2r;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.function.LongSupplier;

// One build of the import pack on this device: starts run.sh, follows its progress, can pause and stop it, and puts the result into the app.
// Everything unfinished is in work/ and stays there after a stop, so that the next build goes on. The build ends with the app, see dmsh_run --app.
// Plain Java without Android classes: dm/android/tests/PackJobTest.java. PackService runs it
final class PackJob {
    static final int PREPARING = 0, RUNNING = 1, COOLING = 2, STORING = 3, DONE = 4, STOPPED = 5, FAILED = 6;   // state
    static final int ERROR = 0, NO_SPACE = 1, NO_FILES = 2;                                                    // why it failed
    static final long NEEDED = 1_500_000_000L;   // free space for a build, with some reserve. Measured: 1.15 GB, tools included

    interface Parts { File ready() throws IOException; }

    final File game, work, files; final PackProgress progress = new PackProgress();   // files = the app's own folder, with dm/ in it
    volatile int state = PREPARING, reason; volatile String detail = ""; volatile long took;
    private final Parts parts; private final int threads; private final Runnable changed; private final LongSupplier clock;
    private Process process; private boolean stop, hold; private String saved = "";

    PackJob(File game, File work, File files, Parts parts, int threads, LongSupplier clock, Runnable changed) {
        this.game = game; this.work = work; this.files = files; this.parts = parts; this.threads = threads; this.clock = clock; this.changed = changed;
    }

    boolean active() { return state < DONE; }
    long now() { return clock.getAsLong(); }

    void start() { new Thread(this::run, "dm-pack").start(); }
    void run() {
        long start = now();
        try {
            save(0);
            if (!new File(built(), "pack_info.txt").isFile()) {
                int code = build(parts.ready());
                if (stopped()) { set(STOPPED); return; }
                if (code != 0 || !new File(built(), "pack_info.txt").isFile()) { fail(detail.isEmpty() ? "exit code " + code : detail); return; }
            }
            set(STORING);
            while (!GameLock.take(files)) { if (stopped()) { set(STOPPED); return; } Thread.sleep(500); }   // the game runs
            try { store(built(), new File(files, "dm")); } finally { GameLock.release(); }
            PackParts.delete(work);
            took = now() - start; set(DONE);
        } catch (IOException e) { fail(e.getMessage() == null ? e.toString() : e.getMessage()); }
        catch (InterruptedException e) { set(STOPPED); }
    }
    private File built() { return new File(work, "out/android"); }
    private void set(int s) { state = s; changed.run(); }
    private void fail(String why) {
        detail = why; reason = !new File(game, "ExeFS/main").canRead() ? NO_FILES : why.contains("No space left") || why.contains("ENOSPC") || work.getUsableSpace() < 50_000_000 ? NO_SPACE : ERROR;
        if (stopped()) { set(STOPPED); return; }
        new File(work, "state").delete(); saved = "";   // the next build starts from nothing (Steps in d2rm_android.py), so don't offer to continue
        set(FAILED);
    }

    private int build(File bundle) throws IOException, InterruptedException {
        ProcessBuilder b = new ProcessBuilder(new File("/system/bin/sh").exists() ? "/system/bin/sh" : "/bin/sh", bundle + "/run.sh", game.getPath(), work + "/out", String.valueOf(threads));
        Map<String, String> env = b.environment(); env.put("DM_APP_WORK", work.getPath()); b.redirectErrorStream(true);
        synchronized (this) {
            if (stop) return 0;
            process = b.start();
            if (hold) send('p');
        }
        set(RUNNING);
        try (BufferedReader r = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8)); Writer log = new FileWriter(new File(work, "log.txt"))) {
            for (String s; (s = r.readLine()) != null; ) {
                if (!s.startsWith("@")) { log.write(s + "\n"); log.flush(); if (!s.trim().isEmpty() && !s.matches("[0-9]+ s: .*|ended after .*")) detail = s.trim(); continue; }
                progress.line(s, now()); save(progress.fraction(now()));
                if (s.equals("@paused")) set(COOLING); else if (s.equals("@running")) set(RUNNING); else changed.run();
            }
        } finally { end(); }
        return process.waitFor();
    }

    // The device is hot, or cool again. dmsh_run pauses by itself too, where an app may read the sensors
    synchronized void hold(boolean on) { if (on != hold) { hold = on; send(on ? 'p' : 'g'); } }
    synchronized void stop() { stop = true; end(); }
    private synchronized boolean stopped() { return stop; }
    private synchronized void send(char c) { if (process != null) try { process.getOutputStream().write(c); process.getOutputStream().flush(); } catch (IOException e) { /* it has just ended */ } }
    private synchronized void end() { if (process != null) try { process.getOutputStream().close(); } catch (IOException e) { /* it has just ended */ } }

    // ---- What is left of a build that didn't finish ----
    static final class Left { final File game; final int percent; Left(File game, int percent) { this.game = game; this.percent = percent; } }
    private void save(double fraction) throws IOException {
        String s = (int) (fraction * 100) + " " + game.getPath();
        Left was = fraction == 0 ? left(work) : null;
        if (s.equals(saved) || was != null && was.game.equals(game)) return;   // it goes on: keep the old number until there is a new one
        if (!work.isDirectory() && !work.mkdirs()) throw new IOException("mkdir " + work);
        File part = new File(work, "state.part");
        Files.write(part.toPath(), s.getBytes(StandardCharsets.UTF_8)); Files.move(part.toPath(), new File(work, "state").toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        saved = s;
    }
    static Left left(File work) {
        try {
            String s = new String(Files.readAllBytes(new File(work, "state").toPath()), StandardCharsets.UTF_8); int space = s.indexOf(' ');
            return new Left(new File(s.substring(space + 1)), Integer.parseInt(s.substring(0, space)));
        } catch (IOException | RuntimeException e) { return null; }
    }

    // ---- Into the app ----
    // Moves the result into files/dm. It can be stopped anywhere and called again. The game program goes away first and comes back next to last:
    // without it, GameFolder doesn't take what is there for a pack. The last file is pack_info.txt; as long as it is in work/, there is something to do
    static void store(File from, File to) throws IOException {
        if (new File(from, "out").isDirectory()) { PackParts.delete(new File(to, "out")); PackParts.delete(new File(to, "pack_info.txt")); }
        if (new File(from, "shaders").isDirectory()) PackParts.delete(new File(to, "overlay_variants"));   // nothing is moved yet, so these are old, and the new pack may have none
        if (!to.isDirectory() && !to.mkdirs()) throw new IOException("mkdir " + to);
        PackParts.delete(new File(to, "import.part"));   // half a copy of a pack from a computer
        for (String n : new String[] {"shaders", "overlay", "overlay_variants", "derived.tsv", "out", "pack_info.txt"}) {
            File f = new File(from, n), t = new File(to, n);
            if (!f.exists()) {   // moved before the last stop, or the one that a pack can do without
                if (!t.exists() && !n.equals("overlay_variants")) throw new IOException("missing " + n);
                continue;
            }
            PackParts.delete(t);
            if (!f.renameTo(t)) throw new IOException("rename " + n);
        }
    }
}
