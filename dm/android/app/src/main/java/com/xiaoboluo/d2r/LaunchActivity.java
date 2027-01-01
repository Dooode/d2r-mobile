package com.xiaoboluo.d2r;

import android.app.Activity;
import android.app.Presentation;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.hardware.display.DeviceProductInfo;
import android.hardware.display.DisplayManager;
import android.hardware.input.InputManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
import android.provider.DocumentsContract;
import android.provider.Settings;
import android.system.ErrnoException;
import android.system.Os;
import android.util.Log;
import android.view.Display;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// What the app opens with: Play, the state of the game files, and Customize (docs/fork/plans/launch-screens.md). By touch or controller.
// On a handheld with two screens the logo is on the upper one and all controls are on the lower one.
// It runs in a process of its own (android:process=":launch"), which ends when the game has started: its pictures leave the memory, and nothing of
// the game is loaded before Play. It stays below the game in the same task, so the home screen icon returns to the running game.
public final class LaunchActivity extends Activity implements DisplayManager.DisplayListener, InputManager.InputDeviceListener {
    private static final String TAG = "dm-launch", GUIDE = "https://github.com/Dooode/d2r-mobile#get-started";
    static final int START = 0, FILES = 1, CHECK = 2, CUSTOM = 3, PICK = 4, BUILD = 5, DRIVERS = 6, NEWS = 7, ALLOW = 8, UPDATE = 9, UPDATES = 10;
    private static final int FOLDER_WINDOW = 1, ZIP_WINDOW = 2, MESSAGES = 3;

    // What the pages show (LaunchPages)
    int page = START, situation = -1;     // situation: GameFolder.READY and so on, -1 = still looking
    GameFolder game, shown;               // the folder to play from, and the one on the check page
    List<GameFolder> several = List.of(); // more than one = the player has to choose
    GameFolder.Pack app;                  // the built files already in the app
    boolean wasOnCard, busy; int waiting; // waiting = saves to import
    int percent;                          // of a build that was stopped
    int filming = -1;                     // percent, while the films are left out. busy is on then too
    String exported; Ask dialog;
    final boolean takesDrivers = Storages.takesDrivers();
    List<Drivers.Driver> added = List.of(); String driver; boolean driverFailed;   // graphics drivers of the player, the chosen one's folder name (null = the device's own), and whether it is out of use
    UpdateInfo news; boolean after, told; private int shownUpdate; private static boolean askedMessages;   // what the page What's New is about, and whether that version is installed already. told = the line on the start screen was there

    static final class Ask { final String title, text; final String[] buttons; final Runnable[] actions; Ask(String title, String text, String[] buttons, Runnable... actions) { this.title = title; this.text = text; this.buttons = buttons; this.actions = actions; } }

    private static final ExecutorService WORK = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final MenuFocus focus = new MenuFocus(); private PadNav nav = new PadNav(this::onPad); private boolean pad;
    private final Runnable repeat = this::repeat;
    private FrameLayout controls; private LogoView logo; private GateView gate; private int built = -1; private LaunchPages pages; private Lower lower;
    private DisplayManager displays; private boolean playing, resumed, chooseNext, fresh = true; private int runningChecks;
    private final StorageManager.StorageVolumeCallback cards = new StorageManager.StorageVolumeCallback() { @Override public void onStateChanged(StorageVolume v) { refresh(); } };

    // As the icon on the home screen: it returns to the launch screens that are there. Without the two words Android would put a second one on top of them
    static Intent icon(android.content.Context c) { return new Intent(c, LaunchActivity.class).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED); }
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (b != null) { page = b.getInt("page"); chooseNext = b.getBoolean("choose"); String s = b.getString("shown"); if (s != null) shown = GameFolder.look(new File(s)); if (page == CHECK && shown == null) page = START; restore(b); }
        Updates.read(this); UpdateService.seen(this);
        getWindow().getAttributes().layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        FrameLayout root = new FrameLayout(this); logo = new LogoView(this); gate = new GateView(this); controls = new FrameLayout(this);
        root.addView(logo, new FrameLayout.LayoutParams(-1, -1)); root.addView(gate, new FrameLayout.LayoutParams(-1, -1)); root.addView(controls, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        controls.addOnLayoutChangeListener((v, l, t, r, bt, ol, ot, or, ob) -> { if (r - l != or - ol || bt - t != ob - ot) main.post(this::paint); });
        for (int id : InputDevice.getDeviceIds()) { InputDevice d = InputDevice.getDevice(id); pad |= d != null && d.supportsSource(InputDevice.SOURCE_GAMEPAD); }
        displays = getSystemService(DisplayManager.class); displays.registerDisplayListener(this, main);
        getSystemService(InputManager.class).registerInputDeviceListener(this, main);
        getSystemService(StorageManager.class).registerStorageVolumeCallback(getMainExecutor(), cards);
        // Android 16 no longer sends the back gesture as a key
        if (android.os.Build.VERSION.SDK_INT >= 33) getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::back);
        immersive(getWindow());
        findLower();
    }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("page", playing ? START : page); b.putBoolean("choose", chooseNext); if (shown != null) b.putString("shown", shown.folder.getPath()); if (news != null) b.putString("news", news.text); b.putBoolean("after", after); }

    @Override protected void onResume() { super.onResume(); resumed = true; logo.setMoving(true); runningChecks = 0; running(); refresh(); updating(); if (UpdateService.asked) main.postDelayed(noAnswer, 10_000); }   // Android's question was in front of this: an answer ends this page much sooner
    @Override protected void onPause() { super.onPause(); resumed = false; logo.setMoving(false); stopRepeat(); main.removeCallbacks(noAnswer); }
    private final Runnable onBuild = this::building, onUpdate = this::updating, onLook = () -> { if (Updates.state == Updates.NEW) refresh(); else if (page == UPDATES && dialog == null) paint(); }, noAnswer = () -> UpdateService.noAnswer(this);
    @Override protected void onStart() { super.onStart(); main.removeCallbacks(END); playing = false; PackService.watcher = onBuild; if (PackService.active()) page = BUILD; else if (page == BUILD && PackService.job == null) page = START;
        Updates.watcher = onLook; UpdateService.watcher = onUpdate; if (UpdateService.active()) page = UPDATE; else if (page == UPDATE && UpdateService.job == null) page = START; findLower(); building(); }
    @Override protected void onStop() {
        super.onStop(); if (PackService.watcher == onBuild) PackService.watcher = null; if (Updates.watcher == onLook) Updates.watcher = null; if (UpdateService.watcher == onUpdate) UpdateService.watcher = null; main.removeCallbacks(tick);   // not those of another one of these screens
        if (lower != null) { lower.dismiss(); lower = null; }
        if (playing) main.postDelayed(END, 1500);   // after Android has saved the state of this screen, so that it can come back
    }
    @Override protected void onDestroy() {
        super.onDestroy();
        displays.unregisterDisplayListener(this); getSystemService(InputManager.class).unregisterInputDeviceListener(this); getSystemService(StorageManager.class).unregisterStorageVolumeCallback(cards);
        if (lower != null) lower.dismiss();
        if (UpdateService.job != null) UpdateService.job.hold(false);
    }
    @Override public void onWindowFocusChanged(boolean has) { super.onWindowFocusChanged(has); if (has) immersive(getWindow()); else stopRepeat(); }

    private static final Runnable END = () -> { if (!PackService.active() && !UpdateService.active() && android.app.Application.getProcessName().endsWith(":launch")) android.os.Process.killProcess(android.os.Process.myPid()); };

    // The game runs already, for example when a home screen widget opened this: go there. It may also just be ending, so look a few times first
    private void running() {
        if (busy || !resumed || playing || PackService.active() || UpdateService.active()) return;   // a build and an update take the lock too, at their end
        if (GameLock.take(getFilesDir())) { GameLock.release(); Updates.atStart(this); return; }
        if (GameLock.otherEnds(getFilesDir()) || ++runningChecks < 5) main.postDelayed(this::running, 250); else openGame();
    }

    private static void immersive(Window w) {
        WindowInsetsController c = w.getInsetsController();
        if (c != null) { c.hide(WindowInsets.Type.systemBars()); c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE); }
    }

    // ---- The lower screen of a handheld ----
    // It never takes the focus: controller keys always arrive at the main window, also after a touch on the lower screen
    private final class Lower extends Presentation {
        final FrameLayout host;
        Lower(Display d) {
            super(LaunchActivity.this, d, R.style.LaunchTheme);
            host = new FrameLayout(getContext());
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN);
            setContentView(host); setCancelable(false);
            host.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> { if (r - l != or - ol || b - t != ob - ot) main.post(LaunchActivity.this::paint); });
        }
        @Override protected void onStart() { super.onStart(); immersive(getWindow()); }
        @Override public boolean dispatchTouchEvent(MotionEvent e) { touched(e); return super.dispatchTouchEvent(e); }
        @Override public void onDisplayRemoved() { super.onDisplayRemoved(); lower = null; main.post(LaunchActivity.this::paint); }
    }

    // A TV on HDMI is a second display too, and the controls must not move there. Android calls a lower screen by different names and types, so its shape
    // decides first: a handheld's lower screen is nearly square, a TV never is. Android draws only on displays with FLAG_PRESENTATION.
    // AYN devices also have a display without a panel, "HiddenDisplay", and one that copies the main screen's name (seen in Azahar's code)
    private Display lowerDisplay() { return lowerDisplay(displays); }
    static Display lowerDisplay(DisplayManager displays) {
        if (displays == null) return null;
        Display found = null; int best = 0; String own = displays.getDisplay(Display.DEFAULT_DISPLAY).getName();
        for (Display d : displays.getDisplays()) {
            if (d.getDisplayId() == Display.DEFAULT_DISPLAY) continue;
            String name = String.valueOf(d.getName()); DeviceProductInfo info = d.getDeviceProductInfo(); int type = type(d), flags = d.getFlags();
            float w = d.getMode().getPhysicalWidth(), h = d.getMode().getPhysicalHeight(); boolean square = Math.max(w, h) < 1.2f * Math.min(w, h);
            boolean plug = name.toUpperCase(Locale.ROOT).contains("HDMI") || type != INTERNAL || info != null && info.getConnectionToSinkType() > DeviceProductInfo.CONNECTION_TO_SINK_BUILT_IN;
            int fit = (flags & Display.FLAG_PRESENTATION) == 0 || (flags & Display.FLAG_PRIVATE) != 0 || d.getState() == Display.STATE_OFF || name.equals("HiddenDisplay") ? 0 : square ? name.equals(own) ? 2 : 3 : plug ? 0 : 1;
            Log.i(TAG, "display " + d.getDisplayId() + " \"" + name + "\" type " + type + " flags " + Integer.toHexString(flags) + " state " + d.getState() + " product " + info + " " + d.getMode() + " dpi " + dpi(d) + ": fit " + fit);
            if (fit > best) { best = fit; found = d; }
        }
        return found;
    }
    private static final int INTERNAL = 1;
    @SuppressWarnings("deprecation") private static float dpi(Display d) { android.util.DisplayMetrics m = new android.util.DisplayMetrics(); d.getRealMetrics(m); return m.xdpi; }
    // Not in the public interface, so it may be missing: 0 = unknown
    private static int type(Display d) { try { return (int) Display.class.getMethod("getType").invoke(d); } catch (ReflectiveOperationException | RuntimeException e) { return 0; } }
    private void findLower() {
        Display d = lowerDisplay();
        if (lower != null && d != null && lower.getDisplay().getDisplayId() == d.getDisplayId()) return;
        if (lower != null) { lower.dismiss(); lower = null; }
        if (d != null && !isFinishing()) try { lower = new Lower(d); lower.show(); } catch (WindowManager.InvalidDisplayException | WindowManager.BadTokenException e) { Log.w(TAG, "lower screen refused: " + e); lower = null; }
        paint();
    }
    @Override public void onDisplayAdded(int id) { findLower(); }
    @Override public void onDisplayRemoved(int id) { findLower(); }
    @Override public void onDisplayChanged(int id) { if (id != Display.DEFAULT_DISPLAY && resumed && (lower == null ? lowerDisplay() != null : lowerDisplay() == null)) findLower(); }

    // ---- Pages ----
    private void paint() {
        boolean two = lower != null; FrameLayout host = two ? lower.host : controls; float w = host.getWidth(), h = host.getHeight();
        logo.setAbove(!two); logo.setVisibility(page == START || page == UPDATE || two && page != BUILD ? View.VISIBLE : View.INVISIBLE);
        if (page == BUILD) gate.setPictures(new File(getFilesDir(), "dm/" + LoadingScreen.ART));
        gate.setAbove(!two); gate.setVisibility(page == BUILD ? View.VISIBLE : View.INVISIBLE);
        shownUpdate = Updates.state; if (PackService.active() || UpdateService.active()) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (two) { controls.removeAllViews(); controls.setBackground(null); }
        if (w == 0 || h == 0) return;
        float k = Math.min(h / 1080, w / (two ? 1240 : 1920)), width = two ? Math.min(1920, w / k) : 1920;
        pages = new LaunchPages(this, host, new LaunchLook(two ? lower.getContext() : this, k, two), two, width);
        boolean shown = focus.shown(); focus.setCells(pages.cells());
        if (fresh) { focus.start(pages.start); fresh = situation < 0; }
        if (pad) focus.show(); else if (shown) focus.hide();
        mark();
    }
    private void mark() { if (pages != null) pages.mark(focus.focused(), pad); }

    void open(int page) { this.page = page; fresh = true; paint(); refresh(); }
    void check(GameFolder f) { if (f == null) { open(FILES); return; } shown = f; open(CHECK); }
    boolean playable() { return situation == GameFolder.READY && !busy && !PackService.active() && !UpdateService.active(); }
    String place() { return place(game); }
    String place(GameFolder f) { return getString(Storages.onCard(f.data) ? R.string.dmLaunchReadyCard : R.string.dmLaunchReadyDevice, f.version); }

    void back() {
        if (dialog != null) { close(null); return; }
        if (page == BUILD) { if (PackService.active()) askStop(); else open(START); return; }
        if (page == UPDATE) { UpdateJob j = UpdateService.job; if (!UpdateService.active()) { UpdateService.job = null; open(START); } else if (j.stoppable()) askStopUpdate(); return; }   // while Android installs, nothing can be stopped
        if (page == DRIVERS || page == UPDATES) { open(CUSTOM); return; }
        if (page == ALLOW) { open(news != null ? NEWS : UPDATES); return; }
        if (page == START) moveTaskToBack(true); else open(page == CHECK && situation != GameFolder.READY && game == null ? FILES : START);
    }
    private void ask(Ask d) { dialog = d; fresh = true; paint(); }
    private void tell(int title, String text) { ask(new Ask(getString(title), text, new String[] { getString(R.string.dmLaunchOk) }, (Runnable) null)); }
    void close(Runnable then) { dialog = null; fresh = true; paint(); if (then != null) then.run(); if (UpdateService.job != null) UpdateService.job.hold(false); }

    // Looks for the game files again: at every return to this screen, and when a card goes in or out. Off the main thread, cards can be slow
    private void refresh() {
        final int at = page;
        WORK.execute(() -> {
            boolean access = Environment.isExternalStorageManager(); GameFolder.Pack in = Storages.imported(this); GameFolder f = access ? Storages.find(this) : null;
            int s = !access ? in == null ? GameFolder.FIRST : GameFolder.NO_ACCESS : GameFolder.situation(f, in, Storages.WANTED);
            List<GameFolder> ready = s == GameFolder.READY ? Storages.several(this) : List.of(); if (ready.size() > 1) s = GameFolder.SEVERAL;
            PackJob.Left left = s == GameFolder.BUILD ? PackJob.left(PackService.work(this)) : null; if (left != null && left.game.equals(f.folder)) s = GameFolder.PAUSED; else left = null;
            if (s == GameFolder.READY && !PackService.active()) try { PackParts.delete(PackService.work(this)); } catch (IOException e) { Log.w(TAG, "old build: " + e); }   // stopped, and no longer needed
            final int found = s, done = left == null ? 0 : left.percent;
            GameFolder again = shown == null ? null : GameFolder.look(shown.folder);
            if (access) { if (f != null) Films.tidy(f.data); if (again != null) Films.tidy(again.data); }
            if (access && at == CUSTOM && f != null) new File(f.folder, SaveTransfer.ZIP_IMPORT_DIR).mkdirs();
            int n = access ? SaveTransfer.waiting(Storages.home(f)) : 0; boolean card = f == null && lastOnCard(); DriverState d = driverState(); UpdateInfo u = Updates.info; int keep = u == null ? Updates.STAY : Updates.files(this, u, in);
            main.post(() -> {
                boolean first = situation < 0, changed = first || found != situation || done != percent || ready.size() != several.size() || n != waiting || card != wasOnCard || page == CHECK || f != null && game != null && !f.folder.equals(game.folder); changed |= show(d) || keep != Updates.files || Updates.state == Updates.NEW && shownUpdate != Updates.state || page == ALLOW || page == UPDATES; Updates.files = keep;
                if (page == ALLOW && dialog == null) fresh = true;   // back from Android's page: go on with the next switch
                if (page == BUILD && found == GameFolder.READY && situation != found) fresh = true;   // now Play works: select it
                situation = found; percent = done; several = ready; if (page == PICK && found != GameFolder.SEVERAL) { page = START; fresh = true; } game = f; app = in; waiting = n; wasOnCard = card; if (again != null && shown != null && again.folder.equals(shown.folder)) shown = again;
                if (first) Log.i(TAG, "situation " + found + (f == null ? "" : ", " + f.folder + ", version " + f.version + ", archives not right " + f.bad) + ", " + (SystemClock.uptimeMillis() - android.os.Process.getStartUptimeMillis()) + " ms after the start");
                if (first && page == START) fresh = true;
                if (changed && dialog == null) paint();
                if (chooseNext && resumed) { chooseNext = false; if (access) { if (f != null) check(f); else choose(); } }
            });
        });
    }
    // ---- Building the import pack on this device (PackService) ----
    private final Runnable tick = this::building;
    // Called on every change while this screen is visible, and once a second, because some steps have nothing to report
    private void building() {
        main.removeCallbacks(tick); PackJob j = PackService.job; if (j == null || page != BUILD) return;
        gate.setOpen(j.state == PackJob.DONE ? 1 : j.progress.fraction(j.now()));
        int now = j.state * 10 + j.progress.shown();
        if (now != built) {
            boolean ended = built >= 0 && !j.active() && built / 10 != j.state; built = now;
            if (j.state == PackJob.STOPPED) { PackService.job = null; dialog = null; open(START); return; }
            if (ended) { dialog = null; fresh = true; refresh(); }
            paint();
        } else if (pages != null) pages.progress(j);
        if (j.active()) main.postDelayed(tick, 1000);
    }
    void build(GameFolder f) {
        if (PackService.active() || busy) return;
        if (getFilesDir().getUsableSpace() < PackJob.NEEDED && !f.folder.equals(paused())) { check(f); return; }   // the page says how much is missing
        try { Storages.choose(this, f.folder); } catch (IOException e) { Log.e(TAG, "choice not saved: " + e); }
        PackService.begin(this, f.folder); built = -1; page = BUILD; fresh = true; building();
    }
    private File paused() { PackJob.Left l = PackJob.left(PackService.work(this)); return l == null ? null : l.game; }
    void again() { PackJob j = PackService.job; GameFolder f = GameFolder.look(j.game); if (f.buildable()) build(f); else { PackService.job = null; check(f); } }
    void askStop() {
        ask(new Ask(getString(R.string.dmLaunchStopAsk), getString(R.string.dmLaunchStopText), new String[] { getString(R.string.dmLaunchKeep), getString(R.string.dmLaunchStop) }, null, () -> { if (PackService.job != null) PackService.job.stop(); }));
    }
    PackJob job() { return PackService.job; }

    // Where the archives were at the last start: the game's links still point there
    private boolean lastOnCard() { try { return Storages.onCard(new File(Os.readlink(new File(getFilesDir(), "romfs/data/" + GameFolder.ARCHIVES[0]).getPath()))); } catch (ErrnoException e) { return false; } }

    void play() {
        if (!playable() || playing) return;
        if (GameLock.otherEnds(getFilesDir())) { main.postDelayed(() -> { if (resumed) play(); }, 100); return; }   // started now, it would end together with the old process
        openGame();
    }
    private void openGame() { playing = true; startActivity(new Intent(this, DmActivity.class)); overridePendingTransition(R.anim.launch_in, R.anim.launch_hold); }
    void guide() { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(GUIDE))); } catch (ActivityNotFoundException e) { tell(R.string.dmLaunchGuide, GUIDE); } }

    // ---- Choosing a folder ----
    void askAccess(boolean chooseAfter) {
        ask(new Ask(getString(R.string.dmLaunchAllowTitle), getString(R.string.dmLaunchAllowText), new String[] { getString(R.string.dmLaunchContinue), getString(R.string.dmLaunchCancel) }, () -> {
            chooseNext = chooseAfter;
            try { startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + getPackageName()))); }
            catch (ActivityNotFoundException e) { startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)); }
        }, null));
    }
    void choose() {
        if (!Environment.isExternalStorageManager()) { askAccess(true); return; }
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).putExtra(DocumentsContract.EXTRA_INITIAL_URI, DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Download"));
        try { startActivityForResult(i, FOLDER_WINDOW); } catch (ActivityNotFoundException e) { tell(R.string.dmLaunchFolderNo, getString(R.string.dmLaunchWindowNo)); }
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (request == ZIP_WINDOW) { if (result == RESULT_OK && data != null && data.getData() != null) addDriver(data.getData()); return; }
        Uri tree = request == FOLDER_WINDOW && result == RESULT_OK && data != null ? data.getData() : null;
        if (tree == null) return;
        String from = String.valueOf(tree.getAuthority());
        File f = from.equals("com.android.externalstorage.documents") || from.equals("com.android.providers.downloads.documents") ? GameFolder.fromWindow(DocumentsContract.getTreeDocumentId(tree), Storages.all(this)) : null;
        Log.i(TAG, "chosen " + tree + " = " + f);
        if (f == null) { tell(R.string.dmLaunchFolderNo, getString(R.string.dmLaunchFolderNoText)); return; }
        WORK.execute(() -> { GameFolder g = GameFolder.look(f); main.post(() -> check(g)); });
    }
    void use(GameFolder f) { shown = f; use(); }
    void use() {
        try { Storages.choose(this, shown.folder); } catch (IOException e) { Log.e(TAG, "choice not saved: " + e); }
        game = shown; situation = GameFolder.situation(game, app, Storages.WANTED); open(START);
    }

    // ---- Leaving out the films (Films) ----
    void askFilms(GameFolder f) {
        if (!Environment.isExternalStorageManager()) { askAccess(false); return; }
        ask(new Ask(getString(R.string.dmLaunchFilmsAsk), getString(R.string.dmLaunchFilmsAskText, LaunchPages.gb(f.films.there)), new String[] { getString(R.string.dmLaunchCancel), getString(R.string.dmLaunchFilmsGo) }, null, () -> leaveFilmsOut(f)));
    }
    private static long used(File f) throws IOException { try { return Os.stat(f.getPath()).st_blocks * 512; } catch (ErrnoException e) { throw new IOException(e); } }
    private void leaveFilmsOut(GameFolder f) {
        if (busy || PackService.active() || f.films == null) return;
        busy = true; filming = 0; paint(); File files = getFilesDir();
        WORK.execute(() -> {
            int r = Films.FAILED; boolean free = GameLock.take(files); long t = SystemClock.uptimeMillis();
            if (free) try { r = Films.leaveOut(f.data, LaunchActivity::used, p -> { if (p != filming) main.post(() -> { if (busy && p != filming) { filming = p; if ((page == CHECK || page == CUSTOM) && dialog == null) paint(); } }); }); }
            catch (IOException | RuntimeException e) { Log.e(TAG, "films: " + e); }
            finally { GameLock.release(); }
            GameFolder now = GameFolder.look(f.folder); final int end = r;
            Log.i(TAG, "films: result " + r + " after " + (SystemClock.uptimeMillis() - t) + " ms, there " + (now.films == null ? -1 : now.films.there) + ", left out " + (now.films == null ? -1 : now.films.gone));
            main.post(() -> {
                busy = false; filming = -1; if (shown != null && shown.folder.equals(now.folder)) shown = now; if (game != null && game.folder.equals(now.folder)) game = now;
                if (!free) tell(R.string.dmLaunchRunning, getString(R.string.dmLaunchFilmsRunning));
                else if (end != Films.DONE) tell(R.string.dmLaunchFilmsNot, end == Films.NO_GAPS ? getString(R.string.dmLaunchFilmsCard) : end == Films.NO_SPACE ? getString(R.string.dmLaunchFilmsSpace) : getString(R.string.dmLaunchFailError));
                else paint();
                refresh();
            });
        });
    }

    // ---- Graphics drivers (Drivers) ----
    private static final class DriverState { List<Drivers.Driver> added = List.of(); String chosen; boolean failed; }
    // Off the main thread. Also judges the last start: while the game doesn't run, a note that it left behind means that it crashed with this driver
    private DriverState driverState() {
        DriverState s = new DriverState(); if (!takesDrivers) return s;
        Drivers d = Storages.drivers(this);
        try {
            s.added = d.all(); Drivers.Driver c = d.chosen(); if (c == null) return s;
            s.chosen = c.id();
            if (!UpdateService.active() && GameLock.take(getFilesDir())) try { s.failed = d.failure(pid -> Storages.closedForMemory(this, pid)) != null; } finally { GameLock.release(); }
            else s.failed = d.failed();
        } catch (IOException e) { Log.w(TAG, "graphics drivers: " + e); }
        return s;
    }
    private boolean show(DriverState s) {
        boolean same = s.failed == driverFailed && java.util.Objects.equals(s.chosen, driver) && s.added.size() == added.size();
        added = s.added; driver = s.chosen; driverFailed = s.failed; return !same;
    }
    private interface DriverWork { void run(Drivers d) throws IOException; }
    private void drivers(DriverWork work) {
        if (busy) return;
        busy = true; paint();
        WORK.execute(() -> {
            int why = 0;
            try { work.run(Storages.drivers(this)); }
            catch (Drivers.Refused e) { Log.w(TAG, "graphics driver refused: " + e.getMessage()); why = e.getMessage().startsWith("elf-") || e.getMessage().equals("meta-minapi") ? R.string.dmDriverNotFit : R.string.dmDriverNotZip; }
            catch (IOException | RuntimeException e) { Log.e(TAG, "graphics driver: " + e); why = R.string.dmLaunchFailError; }
            DriverState s = driverState(); final int problem = why;
            Log.i(TAG, "graphics drivers: " + s.added.size() + " added, " + (s.chosen == null ? "the device's own" : s.chosen) + (s.failed ? ", failed" : ""));
            main.post(() -> { busy = false; show(s); fresh = true; if (problem != 0) tell(problem == R.string.dmLaunchFailError ? R.string.dmDriver : R.string.dmDriverNot, getString(problem)); else paint(); });
        });
    }
    // null = the device's own. The one that failed gets another chance this way
    void useDriver(String id) { drivers(d -> d.choose(id)); }
    void removeDriver(Drivers.Driver r) {
        ask(new Ask(getString(R.string.dmDriverRemoveAsk), getString(R.string.dmDriverRemoveText, r.name), new String[] { getString(R.string.dmLaunchCancel), getString(R.string.dmDriverRemove) }, null, () -> drivers(d -> d.remove(r.id()))));
    }
    void addDriver() {
        if (added.size() >= Drivers.MOST) { tell(R.string.dmDriverNot, getString(R.string.dmDriverFull, Drivers.MOST)); return; }
        // File managers call a ZIP by different types
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES, new String[] { "application/zip", "application/x-zip-compressed", "application/octet-stream" })
            .putExtra(DocumentsContract.EXTRA_INITIAL_URI, DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Download"));
        try { startActivityForResult(i, ZIP_WINDOW); } catch (ActivityNotFoundException e) { tell(R.string.dmDriverNot, getString(R.string.dmDriverWindow)); }
    }
    // Copied first: what was checked must be what is unpacked
    private void addDriver(Uri from) {
        drivers(d -> {
            File zip = new File(d.dir, "picked.zip"); d.dir.mkdirs();
            try {
                try (java.io.InputStream in = getContentResolver().openInputStream(from); java.io.OutputStream out = new java.io.FileOutputStream(zip)) {
                    if (in == null) throw new IOException("no stream");
                    byte[] b = new byte[64 << 10]; long all = 0;
                    for (int n; all <= Drivers.MAX_ZIP && (n = in.read(b)) > 0; all += n) out.write(b, 0, n);   // one step too far is enough for the check to refuse it
                }
                d.choose(d.add(zip, Os.sysconf(android.system.OsConstants._SC_PAGESIZE)));
            } finally { zip.delete(); }
        });
    }

    // ---- A new version of the app (Updates, UpdateJob) ----
    private void restore(Bundle b) {
        String s = b.getString("news"); after = b.getBoolean("after");
        if (s != null) try { news = UpdateInfo.read(s); if (!after && Updates.info == null) { Updates.info = news; Updates.state = Updates.NEW; } } catch (IOException e) { Log.w(TAG, "news: " + e); }
        if (news == null && (page == NEWS || page == ALLOW)) page = START;
    }
    void news(UpdateInfo i) { news = i; after = i == Updates.done; open(NEWS); }
    void skip() { Updates.skip(this); open(START); }
    void look() { Updates.look(); paint(); }
    void every(boolean on) { Updates.every(this, on); paint(); }
    // Also after Try Again. The first time, the player has to switch on that this app may install its updates
    void update() { update(false); }
    private void update(boolean noCopy) {
        if (busy || PackService.active()) return;
        if (Updates.info == null) { open(START); return; }
        if (!Updates.mayInstall(this)) { open(ALLOW); return; }
        // Without the second switch, a message says when the update is done. Android asks once whether the app may show any
        if (!askedMessages && android.os.Build.VERSION.SDK_INT >= 33 && !Updates.mayReopen(this) && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) { askedMessages = true; requestPermissions(new String[] { android.Manifest.permission.POST_NOTIFICATIONS }, MESSAGES); return; }
        UpdateService.begin(this, Updates.info, noCopy); built = -1; page = UPDATE; fresh = true; updating();
    }
    @Override public void onRequestPermissionsResult(int request, String[] names, int[] results) { if (request == MESSAGES) update(); }
    void updateAgain() {
        UpdateJob j = UpdateService.job;
        if (j != null && j.reason == UpdateJob.ANDROID) open(ALLOW);
        else if (j != null && j.reason == UpdateJob.COPY) ask(new Ask(getString(R.string.dmUpdateCopyAsk), getString(R.string.dmUpdateCopyText), new String[] { getString(R.string.dmLaunchAgain), getString(R.string.dmUpdateCopyNot) }, () -> update(false), () -> update(true)));   // or a fault in the copy would stop every update that repairs it
        else update();
    }
    // Android's own pages with the two switches. For the second one it is a list of all apps
    void allow(boolean reopen) {
        String name = reopen ? Settings.ACTION_MANAGE_OVERLAY_PERMISSION : Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES;
        for (Intent i : new Intent[] { new Intent(name, Uri.parse("package:" + getPackageName())), new Intent(name) }) try { startActivity(i); return; } catch (ActivityNotFoundException | SecurityException e) { Log.w(TAG, name + ": " + e); }
    }
    // Called on every change of an update while this screen is visible
    private void updating() {
        UpdateJob j = UpdateService.job; if (j == null) return;
        Intent ask = UpdateService.question; if (ask != null && resumed) { UpdateService.question = null; UpdateService.asked = true; try { startActivity(ask); } catch (ActivityNotFoundException | SecurityException e) { UpdateService.refused(false, e.toString()); } }
        if (page != UPDATE) return;
        if (j.state == UpdateJob.STOPPED) { UpdateService.job = null; dialog = null; open(START); return; }
        if (j.state != built) { built = j.state; if (!j.stoppable()) { dialog = null; fresh = true; } paint(); } else if (pages != null) pages.progress(j);
    }
    void askStopUpdate() {
        UpdateService.job.hold(true);
        ask(new Ask(getString(R.string.dmUpdateStopAsk), getString(R.string.dmUpdateStopText), new String[] { getString(R.string.dmUpdateKeep), getString(R.string.dmLaunchStop) }, null, () -> { if (UpdateService.job != null) UpdateService.job.stop(); }));
    }

    // ---- Saves ----
    void askImport() {
        if (!Environment.isExternalStorageManager()) { askAccess(false); return; }
        File in = new File(Storages.home(game), SaveTransfer.ZIP_IMPORT_DIR); in.mkdirs();
        if (SaveTransfer.waiting(Storages.home(game)) == 0) { tell(R.string.dmLaunchImportEmpty, getString(R.string.dmLaunchImportEmptyText, Storages.shortPath(this, in))); return; }
        ask(new Ask(getString(R.string.dmLaunchImportAsk), getString(R.string.dmLaunchImportAskText), new String[] { getString(R.string.dmLaunchImportGo), getString(R.string.dmLaunchCancel) }, () -> saves(false), null));
    }
    void saves(boolean export) {
        if (busy) return;
        if (!Environment.isExternalStorageManager()) { askAccess(false); return; }
        busy = true; paint();
        File home = Storages.home(game), files = getFilesDir(), save = new File(files, "save"); String stamp = new SimpleDateFormat("yyyy-MM-dd HH-mm-ss", Locale.US).format(new Date());
        WORK.execute(() -> {
            List<SaveTransfer.Result> r = null;
            if (GameLock.take(files)) {
                try { r = export ? SaveTransfer.exportZip(home, save, stamp) : SaveTransfer.importFolder(home, save, stamp); }
                catch (RuntimeException e) { r = List.of(new SaveTransfer.Result(SaveTransfer.FAILED, e.toString())); }
                finally { GameLock.release(); }
            }
            List<SaveTransfer.Result> done = r;
            main.post(() -> { busy = false; if (done == null) tell(R.string.dmLaunchRunning, getString(R.string.dmLaunchRunningText)); else result(done, export); refresh(); });
        });
    }
    private void result(List<SaveTransfer.Result> list, boolean export) {
        Set<String> added = new LinkedHashSet<>(), kept = new LinkedHashSet<>(), not = new LinkedHashSet<>(); String saved = null; boolean none = false; int merge = 0;
        for (SaveTransfer.Result r : list) {
            Log.i(TAG, "saves: " + r.kind + " " + r.path + " " + r.skipped + " " + r.merge);
            switch (r.kind) {
                case SaveTransfer.EXPORTED: saved = r.path; break;
                case SaveTransfer.EXPORT_EMPTY: none = true; break;
                case SaveTransfer.IMPORTED: names(r.path, added); names(r.skipped, kept); merge |= 1 << r.merge; break;
                case SaveTransfer.IMPORT_REJECTED: not.add(getString(R.string.dmLaunchNoSaves, r.path)); break;
                case SaveTransfer.IMPORT_PARTIAL: names(r.skipped, added); not.add(r.path); break;
                default: not.add(r.path); break;
            }
        }
        if (!added.isEmpty()) { com.xiaoboluo.d2r.widget.HeroWidgetProvider.requestUpdate(this); exported = null; }
        if (export) exported = saved != null ? getString(R.string.dmLaunchExportDone, saved) : none ? getString(R.string.dmLaunchExportNone) : exported;
        kept.removeAll(added);
        StringBuilder text = new StringBuilder();
        if (!added.isEmpty()) line(text, getString(R.string.dmLaunchAdded, String.join(", ", added)));
        if (!kept.isEmpty()) line(text, getString(R.string.dmLaunchKept, String.join(", ", kept)));
        if ((merge & 1 << SaveTransfer.MERGE_QUEUED) != 0) line(text, getString(R.string.dmLaunchStashMerge));
        else if ((merge & 1 << SaveTransfer.MERGE_ALREADY) != 0) line(text, getString(R.string.dmLaunchStashTwice));
        else if ((merge & 1 << SaveTransfer.MERGE_SAME_PHONE) != 0) line(text, getString(R.string.dmLaunchStashOwn));
        if (!not.isEmpty()) line(text, export ? String.join("\n", not) : getString(R.string.dmLaunchImportNot, String.join(", ", not)));
        boolean something = !added.isEmpty() || (merge & 1 << SaveTransfer.MERGE_QUEUED) != 0;
        if (export && not.isEmpty() && text.length() == 0) { paint(); return; }   // the row says where the ZIP is
        tell(export && !not.isEmpty() ? R.string.dmLaunchExportFail : something ? R.string.dmLaunchImportDone : R.string.dmLaunchImportNone, text.toString());
    }
    private static void line(StringBuilder b, String s) { if (b.length() > 0) b.append('\n'); b.append(s); }
    // Folder names to words: the shared stash and the settings are no characters
    private void names(String list, Set<String> to) {
        if (list != null) for (String n : list.split(", ")) to.add(n.startsWith("ModernSharedStash") || n.startsWith("SharedStash") ? getString(R.string.dmLaunchStash) : n.equals("Settings") ? getString(R.string.dmLaunchSettings) : n);
    }

    // ---- Controller and touch ----
    private static int command(int key) {
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_UP: return PadNav.UP;
            case KeyEvent.KEYCODE_DPAD_DOWN: return PadNav.DOWN;
            case KeyEvent.KEYCODE_DPAD_LEFT: return PadNav.LEFT;
            case KeyEvent.KEYCODE_DPAD_RIGHT: return PadNav.RIGHT;
            case KeyEvent.KEYCODE_BUTTON_A: case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_SPACE: return PadNav.A;
            case KeyEvent.KEYCODE_BUTTON_B: case KeyEvent.KEYCODE_ESCAPE: return PadNav.B;
            case KeyEvent.KEYCODE_BUTTON_START: return PadNav.MENU;
            default: return PadNav.NONE;
        }
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.KEYCODE_BACK) { if (e.getAction() == KeyEvent.ACTION_UP && !e.isCanceled()) back(); return true; }
        int cmd = command(e.getKeyCode());
        if (cmd == PadNav.NONE) return super.dispatchKeyEvent(e);
        if (e.getRepeatCount() == 0) { nav.key(e.getDeviceId(), cmd, e.getAction() == KeyEvent.ACTION_DOWN, SystemClock.uptimeMillis()); repeat(); }
        return true;
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e) {
        if (!e.isFromSource(InputDevice.SOURCE_JOYSTICK) || e.getAction() != MotionEvent.ACTION_MOVE) return super.dispatchGenericMotionEvent(e);
        nav.motion(e.getDeviceId(), e.getAxisValue(MotionEvent.AXIS_X), e.getAxisValue(MotionEvent.AXIS_Y), e.getAxisValue(MotionEvent.AXIS_HAT_X), e.getAxisValue(MotionEvent.AXIS_HAT_Y), 0, 0, SystemClock.uptimeMillis());
        repeat(); return true;
    }
    private void repeat() { main.removeCallbacks(repeat); long next = nav.poll(SystemClock.uptimeMillis()); if (next >= 0) main.postAtTime(repeat, next); }
    private void stopRepeat() { main.removeCallbacks(repeat); nav = new PadNav(this::onPad); }

    private void onPad(int cmd) {
        if (cmd == PadNav.B) { if (dialog != null || page != START) back(); return; }   // B alone doesn't leave the app
        if (cmd == PadNav.MENU) { if (dialog == null && page == START) play(); return; }
        if (pages == null || cmd > PadNav.A) return;
        boolean was = pad; pad = true; if (was) focus.show();
        if (focus.handle(cmd) == MenuFocus.R_ACTIVATE) pages.press(focus.focused());
        mark();
    }
    private void touched(MotionEvent e) { if (e.getActionMasked() == MotionEvent.ACTION_DOWN && pad) { pad = false; focus.hide(); mark(); } }
    @Override public boolean dispatchTouchEvent(MotionEvent e) { touched(e); return super.dispatchTouchEvent(e); }
    @Override public void onInputDeviceAdded(int id) { }
    @Override public void onInputDeviceChanged(int id) { }
    @Override public void onInputDeviceRemoved(int id) { nav.gone(id, SystemClock.uptimeMillis()); }
}
