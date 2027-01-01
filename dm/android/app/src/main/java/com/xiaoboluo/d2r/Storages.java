package com.xiaoboluo.d2r;

import android.content.Context;
import android.os.Environment;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

// Internal storage and SD cards, the folder the player chose, and the search over all of them (GameFolder). The launch screens and the game run in
// two processes, so the choice is a file: files/game-folder holds the path
final class Storages {
    private Storages() {}

    // The built files this app version works with: the product code and the code of the touch pictures' sources
    static final String WANTED = BuildConfig.DM_PRODUCT + " " + BuildConfig.DM_OVERLAY;

    static final boolean BUILDS = !BuildConfig.DM_BUILDER.isEmpty();   // this app can build the import pack itself (PackJob)

    // Android's folder window calls internal storage "primary" and a card by its id. Internal storage comes first
    static Map<String, File> all(Context c) {
        Map<String, File> out = new LinkedHashMap<>();
        out.put("primary", Environment.getExternalStorageDirectory());
        StorageManager m = c.getSystemService(StorageManager.class);
        if (m != null) for (StorageVolume v : m.getStorageVolumes()) {
            File dir = v.getDirectory();
            if (!v.isPrimary() && v.getUuid() != null && dir != null) out.put(v.getUuid(), dir);
        }
        return out;
    }

    private static File file(Context c) { return new File(c.getFilesDir(), "game-folder"); }
    static File chosen(Context c) {
        try { String s = new String(Files.readAllBytes(file(c).toPath()), StandardCharsets.UTF_8).trim(); return s.startsWith("/") ? new File(s) : null; } catch (IOException e) { return null; }
    }
    static void choose(Context c, File folder) throws IOException {
        File part = new File(file(c).getPath() + ".part");
        Files.write(part.toPath(), folder.getPath().getBytes(StandardCharsets.UTF_8));
        if (!part.renameTo(file(c))) throw new IOException("game-folder");
    }

    static Drivers drivers(Context c) { return new Drivers(new File(c.getFilesDir(), "drivers"), android.os.Build.VERSION.SDK_INT); }
    // Drivers can be added on Qualcomm's chips only. A test build shows them everywhere, for the emulator
    static boolean takesDrivers() { return BuildConfig.DEBUG || android.os.Build.SOC_MANUFACTURER.matches("(?i)QTI|Qualcomm.*") || new File("/dev/kgsl-3d0").exists(); }
    // Did Android close this process of ours to free memory? Then a driver isn't to blame (Drivers.failure)
    static boolean closedForMemory(Context c, int pid) {
        android.app.ActivityManager m = c.getSystemService(android.app.ActivityManager.class);
        java.util.List<android.app.ApplicationExitInfo> last = m.getHistoricalProcessExitReasons(c.getPackageName(), pid, 1);
        if (last.isEmpty()) return false;
        int reason = last.get(0).getReason();
        return reason == android.app.ApplicationExitInfo.REASON_LOW_MEMORY || !android.app.ActivityManager.isLowMemoryKillReportSupported()
            && reason == android.app.ApplicationExitInfo.REASON_SIGNALED && last.get(0).getStatus() == android.system.OsConstants.SIGKILL;
    }

    static GameFolder find(Context c) { return GameFolder.find(new ArrayList<>(all(c).values()), chosen(c), imported(c), WANTED, BUILDS); }

    static java.util.List<GameFolder> several(Context c) { return GameFolder.several(new ArrayList<>(all(c).values()), chosen(c), imported(c), WANTED); }

    // The built files in the app. Same rule as jni_android.c: internal storage when the game program is there, else the app's external folder
    static GameFolder.Pack imported(Context c) {
        File ext = c.getExternalFilesDir(null), in = new File(c.getFilesDir(), "dm");
        return GameFolder.Pack.at(new File(in, "out/main.patched.bin").canRead() || ext == null ? in : new File(ext, "dm"));
    }

    // Where the app puts saves, and looks for them: the game folder, or the usual place while there is none
    static File home(GameFolder f) { return f != null ? f.folder : new File(Environment.getExternalStorageDirectory(), GameFolder.PLACES[0]); }

    // As a player would write it: "Download/Diablo 2 Mobile"
    static String shortPath(Context c, File f) {
        for (File s : all(c).values()) if (GameFolder.inside(f, s)) return f.getPath().equals(s.getPath()) ? f.getName() : f.getPath().substring(s.getPath().length() + 1);
        return f.getPath();
    }
    static boolean onCard(File f) { return !GameFolder.inside(f, Environment.getExternalStorageDirectory()); }
}
