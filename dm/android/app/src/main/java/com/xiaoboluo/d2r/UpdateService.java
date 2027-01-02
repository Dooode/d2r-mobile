package com.xiaoboluo.d2r;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.content.pm.ServiceInfo;
import android.os.Environment;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

// Keeps an update of the app (UpdateJob) alive while the player looks at something else, and hands the new version to Android.
// It runs in the process of the launch screens, which read the job directly, like PackService
public final class UpdateService extends Service {
    private static final String TAG = "dm-update", CHANNEL = "update", FINISHED = "updated"; private static final int NOTE = 2, TAP = 3;
    static UpdateJob job;        // the last update of this process, null = none. Main thread only
    static Runnable watcher;     // the launch screens, while they are visible
    static Intent question;      // Android wants to ask the player. The launch screens show it, as soon as they are there
    static boolean asked;        // they have shown it, and there is no answer yet
    private static volatile int session = -1;   // the installation that runs. Another thread writes it, before Android can answer
    private static final Handler MAIN = new Handler(Looper.getMainLooper()); private static UpdateService running; private static String copied;   // the saves that were copied last

    private PowerManager.WakeLock awake; private int shown = -1;

    static boolean active() { return job != null && job.active(); }

    static void begin(Context activity, UpdateInfo info, boolean noCopy) {
        if (active() || PackService.active()) return;
        Context c = activity.getApplicationContext(); question = null; asked = false; long[] last = {0}; UpdateJob[] mine = {null};   // the launch screens may have put job away meanwhile
        job = mine[0] = new UpdateJob(info, Updates.dir(c), new UpdateLoad(BuildConfig.DM_UPDATES), new UpdateJob.Steps() {
            @Override public void copy() throws IOException { UpdateService.copy(c); }
            @Override public String wrong(File apk) { return Updates.wrong(c, info, apk); }
            @Override public void install(File apk) throws IOException { UpdateService.install(c, apk); }
        }, () -> { long now = SystemClock.uptimeMillis(); if (mine[0].state == UpdateJob.LOADING && mine[0].loaded < info.size && now - last[0] < 200) return; last[0] = now; MAIN.post(UpdateService::changed); });
        job.noCopy = noCopy;
        Log.i(TAG, "update to " + info.version + ", loaded already " + job.loaded + " of " + info.size);
        c.startForegroundService(new Intent(c, UpdateService.class));
    }

    // Into the player's folder, where Customize puts an export too. Without access to it, into the app's own folder on the same storage
    private static void copy(Context c) throws IOException {
        File save = new File(c.getFilesDir(), "save"), home = Environment.isExternalStorageManager() ? Storages.home(Storages.find(c)) : c.getExternalFilesDir(null); String now = state(save);
        if (now.equals(copied)) return;   // a second try
        if (!GameLock.take(c.getFilesDir())) throw new IOException("the game runs");
        List<SaveTransfer.Result> r; try { r = SaveTransfer.exportZip(home, save, new SimpleDateFormat("yyyy-MM-dd HH-mm-ss", Locale.US).format(new Date())); } finally { GameLock.release(); }
        for (SaveTransfer.Result x : r) { Log.i(TAG, "copy of the characters: " + x.kind + " " + x.path); if (x.kind == SaveTransfer.FAILED) throw new IOException(x.path); }
        if (r.stream().noneMatch(x -> x.kind == SaveTransfer.EXPORTED || x.kind == SaveTransfer.EXPORT_EMPTY)) throw new IOException("no copy was made");   // an import that stopped in the middle comes first
        copied = state(save);
    }
    private static String state(File f) { File[] in = f.listFiles(); if (in == null) return f.lastModified() + " " + f.length(); java.util.Arrays.sort(in); StringBuilder b = new StringBuilder(); for (File x : in) b.append(x.getName()).append(' ').append(state(x)).append('\n'); return b.toString(); }

    // Android installs it without a question when the player has allowed it once, and ends this process. The answer comes to Answer, if there is one
    private static void install(Context c, File apk) throws IOException {
        if (!GameLock.take(c.getFilesDir())) throw new IOException("the game runs");   // and it can't start from now on
        try {
            PackageInstaller all = c.getPackageManager().getPackageInstaller(); for (PackageInstaller.SessionInfo s : all.getMySessions()) try { all.abandonSession(s.getSessionId()); } catch (SecurityException e) { Log.w(TAG, "old session: " + e); }
            PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            p.setAppPackageName(c.getPackageName()); p.setSize(apk.length()); p.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
            session = all.createSession(p);
            try (PackageInstaller.Session s = all.openSession(session)) {
                try (InputStream in = new FileInputStream(apk); OutputStream out = s.openWrite("app", 0, apk.length())) { byte[] b = new byte[64 << 10]; for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n); s.fsync(out); }
                if (!Updates.mayReopen(c)) SystemClock.sleep(3000);   // the page says now that the player has to open the app again: time to read it
                s.commit(PendingIntent.getBroadcast(c, 1, new Intent(c, Answer.class), PendingIntent.FLAG_MUTABLE | PendingIntent.FLAG_UPDATE_CURRENT).getIntentSender());   // Android writes its answer into it
            }
        } catch (IOException | RuntimeException e) { GameLock.release(); throw e; }
    }
    // What Android says about the installation. Nobody else can send this: the receiver isn't exported
    public static final class Answer extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            int s = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE); String why = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE); Log.i(TAG, "Android's answer: " + s + " " + why);
            if (job == null || s == PackageInstaller.STATUS_SUCCESS || i.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1) != session) return;   // an earlier installation, which install() has given up
            if (s == PackageInstaller.STATUS_PENDING_USER_ACTION) { question = i.getParcelableExtra(Intent.EXTRA_INTENT); changed(); return; }
            refused(s == PackageInstaller.STATUS_FAILURE_STORAGE, s + " " + why);
        }
    }
    static void refused(boolean space, String why) { if (job.state == UpdateJob.INSTALLING) GameLock.release(); question = null; asked = false; session = -1; job.refused(space, why); }
    // Android's question is gone and nobody has answered it: the player has swiped it away. Android says nothing then, and this page would stay forever
    static void noAnswer(Context c) {
        if (job == null || job.state != UpdateJob.INSTALLING || !asked) return;
        int old = session; refused(false, "no answer to Android's question");
        try { c.getPackageManager().getPackageInstaller().abandonSession(old); } catch (SecurityException e) { Log.w(TAG, "session: " + e); }
    }

    // Android has replaced the app: with an update from here, or with one that the player installed by hand. Only after the first one it opens by itself. Android
    // lets it do that only with the permission to display over other apps; without it there is a message to tap
    public static final class Replaced extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            if (!Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) return;
            UpdateInfo done = UpdateJob.installed(Updates.dir(c), BuildConfig.VERSION_CODE); Log.i(TAG, "replaced, now " + BuildConfig.VERSION_NAME + (done == null ? ", not from here" : ", opens by itself " + Updates.mayReopen(c)));
            if (done == null) return;
            Intent open = LaunchActivity.icon(c);
            if (Updates.mayReopen(c)) { c.startActivity(open); return; }
            NotificationManager m = c.getSystemService(NotificationManager.class); m.createNotificationChannel(new NotificationChannel(FINISHED, c.getString(R.string.dmUpdates), NotificationManager.IMPORTANCE_HIGH));
            m.notify(TAP, new Notification.Builder(c, FINISHED).setSmallIcon(android.R.drawable.stat_sys_download_done).setContentTitle(c.getString(R.string.dmUpdateFinished)).setContentText(c.getString(R.string.dmUpdateTap))
                .setContentIntent(PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_IMMUTABLE)).setAutoCancel(true).build());
        }
    }
    static void seen(Context c) { c.getSystemService(NotificationManager.class).cancel(TAP); }

    private static void changed() {
        if (running != null) running.follow();
        if (watcher != null) watcher.run();
    }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        startForeground(NOTE, note(), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        if (running != null) return START_NOT_STICKY;
        if (!active()) { stopSelf(); return START_NOT_STICKY; }
        running = this; awake = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "d2r:update"); awake.acquire(60 * 60 * 1000L);
        job.start();
        return START_NOT_STICKY;
    }
    private void follow() {
        UpdateJob job = UpdateService.job;
        if (job == null || !job.active()) {
            Log.i(TAG, job == null ? "ended" : "ended: state " + job.state + ", reason " + job.reason + ", loaded " + job.loaded + ", " + job.detail);
            stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); running = null; return;
        }
        int percent = (int) (100 * job.fraction());
        if (percent != shown) { shown = percent; getSystemService(NotificationManager.class).notify(NOTE, note()); }
    }
    private Notification note() {
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CHANNEL, getString(R.string.dmUpdateLoad), NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this, 0, LaunchActivity.icon(this), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL).setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle(getString(R.string.dmUpdating, job == null ? "" : job.info.version))
            .setProgress(100, Math.max(0, shown), shown < 0).setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).build();
    }
    @Override public void onTimeout(int id, int type) { if (job != null) job.stop(); stopSelf(); }
    @Override public void onDestroy() {
        super.onDestroy();
        if (awake != null && awake.isHeld()) awake.release();
        if (running == this) { running = null; if (job != null) job.stop(); }
    }
    @Override public IBinder onBind(Intent i) { return null; }
}
