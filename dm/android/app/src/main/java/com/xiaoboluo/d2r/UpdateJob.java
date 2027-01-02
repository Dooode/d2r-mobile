package com.xiaoboluo.d2r;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

// One update of the app: a copy of the characters, the download, the check, and then Android's installer, which ends this process. Until then it can be stopped,
// and the version that is installed isn't touched. What is loaded stays in the folder, so the next try goes on there.
// Plain Java without Android classes: dm/android/tests/UpdateJobTest.java. UpdateService runs it
final class UpdateJob {
    static final int COPYING = 0, LOADING = 1, CHECKING = 2, INSTALLING = 3, STOPPED = 4, FAILED = 5;   // state
    static final int NET = 0, SPACE = 1, ANDROID = 2, FILE = 3, COPY = 4;                               // why it failed
    private static final String PART = ".apk.part", INSTALLED = "installing.json";

    interface Steps {
        void copy() throws IOException;                       // all characters into a ZIP
        String wrong(File apk);                               // UpdateInfo.wrong with what Android reads from the APK
        void install(File apk) throws IOException;            // hands it to Android, which answers later: refused(), or this process ends
    }

    final UpdateInfo info; volatile int state = COPYING, reason; volatile long loaded; volatile String detail = "";
    private final File dir; private final Steps steps; private final Runnable changed; private final UpdateLoad load; private volatile boolean stop; private boolean hold; boolean noCopy;   // noCopy: the player's choice, after the copy has failed. Before start()

    UpdateJob(UpdateInfo info, File dir, UpdateLoad load, Steps steps, Runnable changed) { this.info = info; this.dir = dir; this.load = load; this.steps = steps; this.changed = changed; loaded = part().length(); }

    boolean active() { return state < STOPPED; }
    boolean stoppable() { return state < INSTALLING; }
    int step() { return state == COPYING ? 0 : state == LOADING ? 1 : 2; }
    // The copy takes a moment, the download most of the time
    double fraction() { return state == COPYING ? 0 : state == LOADING || state == FAILED && reason != FILE && reason != ANDROID ? .05 + .87 * Math.min(1, (double) loaded / info.size) : state == INSTALLING ? 1 : .92; }
    // Android keeps the loaded file, its own copy, the installed app and what it takes out of it
    static long needed(UpdateInfo i, long loaded) { return 4 * i.size + (20 << 20) - Math.min(loaded, i.size); }
    long needed() { return needed(info, loaded); }

    private File part() { return new File(dir, info.code + "-" + info.sha256 + PART); }

    void start() { new Thread(this::run, "dm-update").start(); }
    void run() {
        File apk = part(); int step = COPY;
        try {
            if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("mkdir " + dir);
            tidy(dir, 0, apk);
            if (dir.getUsableSpace() < needed()) { fail(SPACE, "free " + dir.getUsableSpace()); return; }
            if (!noCopy) steps.copy(); if (stop) { set(STOPPED); return; }
            step = NET; set(LOADING); load.apk(info, apk, n -> { loaded = n; changed.run(); }); if (stop) { set(STOPPED); return; }
            step = FILE; set(CHECKING); String sum = sha256(apk), wrong = sum.equals(info.sha256) ? steps.wrong(apk) : "SHA-256 " + sum;
            if (wrong != null) { Files.deleteIfExists(apk.toPath()); loaded = 0; fail(FILE, wrong); return; }
            synchronized (this) { while (hold && !stop) wait(); if (stop) { set(STOPPED); return; } state = INSTALLING; }
            step = ANDROID; changed.run(); Files.write(new File(dir, INSTALLED).toPath(), info.text.getBytes(StandardCharsets.UTF_8));
            steps.install(apk);
        } catch (UpdateLoad.Wrong e) { loaded = 0; fail(FILE, e.getMessage()); }
        catch (InterruptedException e) { set(STOPPED); }
        catch (IOException | RuntimeException e) { String s = String.valueOf(e.getMessage()); fail(s.contains("ENOSPC") || s.contains("No space left") ? SPACE : step, e.toString()); }
    }
    private void set(int s) { state = s; changed.run(); }
    private void fail(int why, String what) { new File(dir, INSTALLED).delete(); detail = what; reason = why; set(stop ? STOPPED : FAILED); }
    // Android didn't install it
    void refused(boolean space, String what) { if (state == INSTALLING) fail(space ? SPACE : ANDROID, what); }
    synchronized void stop() { if (stoppable()) { stop = true; load.stop(); notifyAll(); } }
    // While the player is asked whether to stop: it goes on loading, but doesn't install
    synchronized void hold(boolean on) { hold = on; notifyAll(); }

    static String sha256(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            MessageDigest d = MessageDigest.getInstance("SHA-256"); byte[] b = new byte[64 << 10]; for (int n; (n = in.read(b)) > 0; ) d.update(b, 0, n);
            StringBuilder s = new StringBuilder(); for (byte x : d.digest()) s.append(String.format("%02x", x)); return s.toString();
        } catch (NoSuchAlgorithmException e) { throw new IOException(e); }
    }

    // ---- After the update ----
    // The version this app has just been updated to, null when it wasn't. own = the version that runs
    static UpdateInfo installed(File dir, int own) {
        try { UpdateInfo i = UpdateInfo.read(new String(Files.readAllBytes(new File(dir, INSTALLED).toPath()), StandardCharsets.UTF_8)); return i.code == own ? i : null; } catch (IOException e) { return null; }
    }
    // Downloads of versions that are no longer newer, and what installed() reads. keep = the one that goes on
    static void tidy(File dir, int own, File keep) {
        File[] all = dir.listFiles(); if (all == null) return;
        for (File f : all) {
            String n = f.getName(); int code = 0; if (n.endsWith(PART)) try { code = Integer.parseInt(n.substring(0, n.indexOf('-'))); } catch (RuntimeException e) { /* none of ours */ }
            if (n.equals(INSTALLED) || n.endsWith(PART) && (keep != null ? !f.equals(keep) : code <= own)) f.delete();
        }
    }
}
