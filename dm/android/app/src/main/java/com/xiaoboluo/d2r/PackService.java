package com.xiaoboluo.d2r;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;

// Keeps a build of the import pack (PackJob) alive while the player looks at something else, and lets it pause while Android calls the device hot.
// It runs in the process of the launch screens, which read the job directly. When the process ends, the build ends and can go on later
public final class PackService extends Service {
    private static final String TAG = "dm-pack", CHANNEL = "build"; private static final int NOTE = 1;
    static PackJob job;          // the last build of this process, null = none. Main thread only
    static Runnable watcher;     // the launch screens, while they are visible
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private PowerManager power; private PowerManager.WakeLock awake; private int shown = -1;
    private final PowerManager.OnThermalStatusChangedListener heat = status -> {
        Log.i(TAG, "thermal status " + status);
        if (job != null && status >= PowerManager.THERMAL_STATUS_SEVERE) job.hold(true); else if (job != null && status <= PowerManager.THERMAL_STATUS_LIGHT) job.hold(false);
    };

    static File work(Context c) { return new File(c.getFilesDir(), "build/" + BuildConfig.DM_BUILDER); }
    static boolean active() { return job != null && job.active(); }

    static void begin(Context activity, File game) {
        if (active()) return;
        Context c = activity.getApplicationContext(); File work = work(c); boolean sensors = sensors();
        PackJob.Parts parts = () -> {
            File[] others = work.getParentFile().listFiles(); if (others != null) for (File f : others) if (!f.equals(work)) PackParts.delete(f);   // from other versions of the app
            return PackParts.ready(new File(c.getFilesDir(), "builder"), BuildConfig.DM_BUILDER, () -> c.getAssets().open("builder.zip"), new File(c.getApplicationInfo().nativeLibraryDir));
        };
        // Four threads need dmsh_run to watch the temperature. Where an app may not read the sensors, only Android's own warning is left, and that comes late
        job = new PackJob(game, work, c.getFilesDir(), parts, sensors ? 4 : 2, SystemClock::elapsedRealtime, () -> MAIN.post(PackService::changed));
        Log.i(TAG, "build from " + game + ", sensors " + sensors);
        c.startForegroundService(new Intent(c, PackService.class));
    }
    // An app may be allowed to read them or not, that differs between devices
    private static boolean sensors() {
        for (int i = 0; i < 200; i++) {
            String d = "/sys/class/thermal/thermal_zone" + i, kind = line(d + "/type");
            if (kind != null && kind.startsWith("cpu")) try { if (Integer.parseInt(String.valueOf(line(d + "/temp"))) > 0) return true; } catch (NumberFormatException e) { /* the next one */ }
        }
        return false;
    }
    private static String line(String path) { try (BufferedReader r = new BufferedReader(new FileReader(path))) { return r.readLine(); } catch (IOException e) { return null; } }

    private static PackService running;
    private static void changed() {
        if (running != null) running.follow();
        if (watcher != null) watcher.run();
    }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        startForeground(NOTE, note(), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        if (running != null) return START_NOT_STICKY;
        if (!active()) { stopSelf(); return START_NOT_STICKY; }
        running = this; power = getSystemService(PowerManager.class);
        awake = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "d2r:build"); awake.acquire(3 * 60 * 60 * 1000L);
        power.addThermalStatusListener(getMainExecutor(), heat);
        job.start();
        return START_NOT_STICKY;
    }
    private void follow() {
        if (!job.active()) {
            Log.i(TAG, "ended: state " + job.state + ", " + job.took / 1000 + " s, " + job.detail);
            stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); running = null; return;
        }
        int percent = (int) (100 * job.progress.fraction(job.now()));
        if (percent != shown) { shown = percent; getSystemService(NotificationManager.class).notify(NOTE, note()); }
    }
    private Notification note() {
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CHANNEL, getString(R.string.dmLaunchBuilding), NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, LaunchActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL).setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle(getString(R.string.dmLaunchBuilding))
            .setProgress(100, Math.max(0, shown), shown < 0).setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).build();
    }
    // Android 15 and later allow this kind of service six hours a day
    @Override public void onTimeout(int id, int type) { if (job != null) job.stop(); stopSelf(); }
    @Override public void onDestroy() {
        super.onDestroy();
        if (power != null) power.removeThermalStatusListener(heat);
        if (awake != null && awake.isHeld()) awake.release();
        if (running == this) { running = null; if (job != null) job.stop(); }
    }
    @Override public IBinder onBind(Intent i) { return null; }
}
