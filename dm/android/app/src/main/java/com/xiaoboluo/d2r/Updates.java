package com.xiaoboluo.d2r;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Properties;
import java.util.Set;

// Is there a new version? Asked once per start of the app, beside everything else: nothing waits for the answer, and no answer is no problem. What the launch
// screens show of it is here, for as long as their process lives. Main thread only. The rules are in UpdateInfo, the update itself is UpdateJob.
// The game itself never goes online (hle_net.c), and nothing here runs while somebody plays: this process ends when the game has started
final class Updates {
    private Updates() {}
    private static final String TAG = "dm-update"; private static final Handler MAIN = new Handler(Looper.getMainLooper());
    static final int NOT = 0, LOOKING = 1, NEWEST = 2, NEW = 3, OFFLINE = 4;             // state
    static final int STAY = 0, AGAIN = 1, GONE = 2, COMPUTER = 3, NONE = 4;              // what the new version means for the built game files. NONE = there are none yet

    static int state = NOT, files = STAY; static long at;   // at = when GitHub answered
    static UpdateInfo info, done;                           // the newest version, and the one this app has just been updated to
    static boolean every = true; static int skip;           // the player's choices: look at every start, and the version not to suggest
    private static boolean read, asked; static Runnable watcher;   // the launch screens, while they are visible

    static File dir(Context c) { return new File(c.getFilesDir(), "update"); }

    // ---- The player's choices ----
    static void read(Context c) {
        if (read) return;
        read = true; Properties p = new Properties(); done = UpdateJob.installed(dir(c), BuildConfig.VERSION_CODE);
        try { p.load(new StringReader(new String(Files.readAllBytes(new File(dir(c), "settings").toPath()), StandardCharsets.UTF_8))); skip = Integer.parseInt(p.getProperty("skip", "0")); every = !"0".equals(p.getProperty("every")); } catch (IOException | RuntimeException e) { /* nothing chosen yet */ }
        if (UpdateService.active()) return;
        if (done != null) Log.i(TAG, "updated to " + done.version);
        UpdateJob.tidy(dir(c), BuildConfig.VERSION_CODE, null);   // "Updated to" is there once
    }
    private static void save(Context c) {
        Properties p = new Properties(); p.setProperty("skip", String.valueOf(skip)); p.setProperty("every", every ? "1" : "0");
        try { dir(c).mkdirs(); StringWriter w = new StringWriter(); p.store(w, null); Files.write(new File(dir(c), "settings").toPath(), w.toString().getBytes(StandardCharsets.UTF_8)); } catch (IOException e) { Log.e(TAG, "choice not saved: " + e); }
    }
    static void skip(Context c) { if (info != null) skip = info.code; save(c); }
    static void every(Context c, boolean on) { every = on; save(c); }

    // For the start screen: a new version that the player hasn't skipped
    static boolean offered() { return info != null && info.offered(BuildConfig.VERSION_CODE, skip); }

    // ---- Asking GitHub ----
    static void atStart(Context c) { read(c); if (!asked && every) look(); }
    static void look() {
        if (state == LOOKING || UpdateService.active()) return;
        asked = true; state = LOOKING; long start = System.nanoTime();
        new Thread(() -> {
            UpdateInfo i = null; String why = "";
            try { if (BuildConfig.DM_UPDATES.isEmpty()) throw new IOException("a test version without an address"); i = UpdateInfo.read(new UpdateLoad(BuildConfig.DM_UPDATES).newest()); } catch (IOException | RuntimeException e) { why = e.toString(); }
            final UpdateInfo found = i; Log.i(TAG, "newest version: " + (i == null ? "unknown, " + why : i.version + (i.important() ? ", important" : "")) + ", after " + (System.nanoTime() - start) / 1000000 + " ms");
            MAIN.post(() -> { if (found != null) { info = found; at = System.currentTimeMillis(); } state = found == null ? OFFLINE : found.newer(BuildConfig.VERSION_CODE) ? NEW : NEWEST; if (watcher != null) watcher.run(); });
        }, "dm-update-look").start();
    }

    // Do the built game files work with the new version too? If not: can they be built again here? The same search that the new version will do. Off the main thread
    static int files(Context c, UpdateInfo i, GameFolder.Pack in) {
        if (i.files.equals(Storages.WANTED)) return STAY;
        if (!Environment.isExternalStorageManager()) return in == null ? NONE : AGAIN;
        GameFolder f = GameFolder.find(new ArrayList<>(Storages.all(c).values()), Storages.chosen(c), in, i.files, Storages.BUILDS); int s = GameFolder.situation(f, in, i.files);
        return s == GameFolder.READY ? STAY : in == null && (f == null || f.kind != GameFolder.BUILT) ? NONE : s == GameFolder.BUILD ? AGAIN : f != null && f.kind == GameFolder.BUILT ? COMPUTER : GONE;
    }

    // ---- What Android allows ----
    static boolean mayInstall(Context c) { return c.getPackageManager().canRequestPackageInstalls(); }
    static boolean mayReopen(Context c) { return android.provider.Settings.canDrawOverlays(c); }

    // ---- This app, and the loaded one ----
    private static UpdateInfo.Apk apk(PackageInfo p) {
        if (p == null || p.signingInfo == null) return null;
        Signature[] all = p.signingInfo.getApkContentsSigners(); if (all == null) return null;
        return new UpdateInfo.Apk(p.packageName, p.versionName, p.getLongVersionCode(), keys(all), keys(p.signingInfo.hasMultipleSigners() ? null : p.signingInfo.getSigningCertificateHistory()));
    }
    private static Set<String> keys(Signature[] all) {
        Set<String> out = new HashSet<>(); if (all == null) return out;
        try { for (Signature s : all) { StringBuilder b = new StringBuilder(); for (byte x : MessageDigest.getInstance("SHA-256").digest(s.toByteArray())) b.append(String.format("%02x", x)); out.add(b.toString()); } } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
        return out;
    }
    static String wrong(Context c, UpdateInfo i, File loaded) {
        PackageManager m = c.getPackageManager();
        try { return i.wrong(apk(m.getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES)), apk(m.getPackageArchiveInfo(loaded.getPath(), PackageManager.GET_SIGNING_CERTIFICATES))); }
        catch (PackageManager.NameNotFoundException | RuntimeException e) { return e.toString(); }
    }
}
