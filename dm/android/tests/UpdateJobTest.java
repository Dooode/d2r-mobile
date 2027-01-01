package com.xiaoboluo.d2r;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.File;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

// Whole updates with a server on this computer that behaves like GitHub: the download, with redirects, breaks, stops and wrong files, and what is left each time
public final class UpdateJobTest {
    private static int checks;
    private static void check(boolean ok, String what) { checks++; if (!ok) throw new AssertionError(what); }

    // ---- The server: what it does next, and what it was asked ----
    private static HttpServer server; private static String base; private static final byte[] APK = new byte[3 << 20]; private static final List<String> asked = new ArrayList<>();
    private static volatile String list = ""; private static volatile int breakAt = -1, code = 0; private static volatile boolean noRange, otherRange, longer, hang; private static volatile String sendTo; private static volatile byte[] file = APK;
    private static void serve(HttpExchange x) throws IOException {
        String path = x.getRequestURI().getPath(), range = x.getRequestHeaders().getFirst("Range"); synchronized (asked) { asked.add(path + (range == null ? "" : " " + range) + " " + x.getRequestHeaders().getFirst("User-Agent")); }
        if (sendTo != null || !path.startsWith("/r/files/")) { x.getResponseHeaders().set("Location", sendTo != null ? sendTo : "/r/files" + path.substring(2)); x.sendResponseHeaders(302, -1); x.close(); return; }
        if (code != 0) { x.sendResponseHeaders(code, -1); x.close(); return; }
        byte[] b = path.endsWith(UpdateLoad.LIST) ? list.getBytes(StandardCharsets.UTF_8) : file; int from = range == null || noRange ? 0 : Integer.parseInt(range.substring(6, range.length() - 1)), end = b.length;
        if (from > 0) x.getResponseHeaders().set("Content-Range", "bytes " + (otherRange ? 0 : from) + "-" + (end - 1) + "/" + end);
        x.sendResponseHeaders(from > 0 ? 206 : 200, 0);   // without the length, as a proxy may do: the app has to notice the end itself
        try { for (int i = from; i < end; i += 50_000) { if (breakAt >= 0 && i >= breakAt) { if (hang) { x.getResponseBody().flush(); Thread.sleep(1_500); hang = false; breakAt = -1; } else break; } x.getResponseBody().write(b, i, Math.min(50_000, end - i)); } if (longer) x.getResponseBody().write(new byte[70_000]); } catch (IOException | InterruptedException e) { /* the app has hung up */ }
        x.close();
    }
    private static void normal() { breakAt = -1; code = 0; noRange = otherRange = longer = hang = false; sendTo = null; file = APK; synchronized (asked) { asked.clear(); } }

    private static String json(String version, int number, byte[] apk) throws IOException {
        File f = File.createTempFile("apk", null); Files.write(f.toPath(), apk); String sum = UpdateJob.sha256(f); f.delete();
        return "{\"format\":1,\"version\":\"" + version + "\",\"code\":" + number + ",\"size\":" + apk.length + ",\"sha256\":\"" + sum + "\",\"files\":\"a b\",\"news\":{\"en\":[\"x\"]}}";
    }

    // ---- The app's side ----
    private static final class App implements UpdateJob.Steps {
        final List<String> did = new ArrayList<>(); String wrong; boolean copyFails, installFails; byte[] installed;
        @Override public void copy() throws IOException { did.add("copy"); if (copyFails) throw new IOException("no"); }
        @Override public String wrong(File apk) { did.add("wrong"); return wrong; }
        @Override public void install(File apk) throws IOException { did.add("install"); if (installFails) throw new IOException("no"); installed = Files.readAllBytes(apk.toPath()); }
    }
    private static UpdateJob job(UpdateInfo i, File dir, App app) { return new UpdateJob(i, dir, new UpdateLoad(base), app, () -> { }); }
    private static long part(File dir) { long n = -1; for (File f : dir.listFiles()) if (f.getName().endsWith(".part")) n = f.length(); return n; }

    public static void main(String[] a) throws Exception {
        new Random(1).nextBytes(APK); server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0); server.createContext("/", UpdateJobTest::serve); server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool(r -> { Thread t = new Thread(r); t.setDaemon(true); return t; })); server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort() + "/r/"; File dir = Files.createTempDirectory("update").toFile(); UpdateInfo i = UpdateInfo.read(json("2.5.0", 20500, APK));
        try { addresses(); newest(); whole(i, dir); breaks(i, dir); wrong(i, dir); rest(i, dir); } finally { server.stop(0); }
        System.out.println("UpdateJobTest: " + checks + " checks");
    }

    static void addresses() throws IOException {
        String real = "https://github.com/Dooode/d2r-mobile/releases/";
        check(UpdateLoad.allowed(new URL(real + "latest/download/update.json"), real, false), "the first address");
        for (String s : new String[] { "https://github.com/evil/d2r-mobile/releases/x", "https://release-assets.githubusercontent.com/x", "https://github.com.evil.org/x", "https://evil.org/x" }) check(!UpdateLoad.allowed(new URL(s), real, false), "not the first address: " + s);
        for (String s : new String[] { real + "download/v2.5.0/x", "https://release-assets.githubusercontent.com/x?sig=1", "https://objects.githubusercontent.com:443/x", "https://github-production-release-asset-2e65be.s3.amazonaws.com/x?sig=1" }) check(UpdateLoad.allowed(new URL(s), real, true), "sent there by GitHub: " + s);
        for (String s : new String[] { "http://github.com/x", "https://github.com:8443/x", "https://github.com@evil.org/x", "https://user:pw@github.com/x", "file:///data/x", "ftp://github.com/x", "https:/x", base + "x" }) check(!UpdateLoad.allowed(new URL(s), real, true), "not " + s);
        check(UpdateLoad.allowed(new URL(base + "x"), base, false) && !UpdateLoad.allowed(new URL("http://127.0.0.1:1/x"), base, true) && !UpdateLoad.allowed(new URL("https://github.com/x"), base, true), "a test server, and only that one");
    }
    static void newest() throws IOException {
        normal(); list = json("2.5.0", 20500, APK); check(UpdateInfo.read(new UpdateLoad(base).newest()).code == 20500, "update.json over two addresses");
        synchronized (asked) { check(asked.equals(List.of("/r/latest/download/update.json D2RMobile", "/r/files/latest/download/update.json D2RMobile")), "asked only for that, and without the device's name: " + asked); }
        for (Runnable r : new Runnable[] { () -> code = 404, () -> code = 500, () -> sendTo = "https://evil.org/update.json", () -> sendTo = base + "round", () -> sendTo = "http://127.0.0.1:1/", () -> list = "x".repeat(UpdateInfo.MAX + 1) }) { normal(); r.run(); boolean no = false; try { new UpdateLoad(base).newest(); } catch (IOException e) { no = true; } check(no, "no answer that counts"); }
        list = "";
    }

    static void whole(UpdateInfo i, File dir) throws IOException {
        normal(); App app = new App(); List<String> seen = new ArrayList<>(); double[] last = { -1 }; UpdateJob[] j = { null };
        j[0] = new UpdateJob(i, dir, new UpdateLoad(base), app, () -> { String s = String.valueOf(j[0].state); if (seen.isEmpty() || !seen.get(seen.size() - 1).equals(s)) seen.add(s); check(!j[0].active() || j[0].fraction() >= last[0] && j[0].fraction() <= 1, "never backwards"); last[0] = j[0].fraction(); });
        check(j[0].active() && j[0].stoppable() && j[0].fraction() == 0, "before"); j[0].run();
        check(seen.equals(List.of("1", "2", "3")) && app.did.equals(List.of("copy", "wrong", "install")) && java.util.Arrays.equals(app.installed, APK) && !j[0].stoppable() && j[0].active() && j[0].fraction() == 1, "copy, load, check, install: " + seen + app.did);
        check(UpdateJob.installed(dir, 20500) != null && UpdateJob.installed(dir, 20400) == null, "the new version knows that it comes from here, the old one is not fooled");
        j[0].stop(); check(j[0].state == UpdateJob.INSTALLING, "too late to stop"); j[0].refused(false, "3 blocked");
        check(j[0].state == UpdateJob.FAILED && j[0].reason == UpdateJob.ANDROID && UpdateJob.installed(dir, 20500) == null && part(dir) == APK.length, "Android said no: nothing was installed, the file is still there");
        synchronized (asked) { asked.clear(); } App again = new App(); UpdateJob k = job(i, dir, again); k.run(); synchronized (asked) { check(asked.isEmpty() && again.did.contains("install"), "the second try loads nothing"); }
        k.refused(true, "6 storage"); check(k.reason == UpdateJob.SPACE, "no space, says Android");
        UpdateJob.tidy(dir, 20400, null); check(part(dir) == APK.length, "a loaded update stays"); UpdateJob.tidy(dir, 20500, null); check(part(dir) == -1, "after it, it goes");
    }

    static void breaks(UpdateInfo i, File dir) throws Exception {
        normal(); breakAt = 1_000_000; UpdateJob j = job(i, dir, new App()); j.run(); check(j.state == UpdateJob.FAILED && j.reason == UpdateJob.NET && part(dir) == 1_000_000 && j.loaded == 1_000_000, "broken off: the part is kept, " + j.detail);
        normal(); App app = new App(); j = job(i, dir, app); check(j.loaded == 1_000_000, "the next try knows it"); j.run(); check(java.util.Arrays.equals(app.installed, APK), "and goes on there"); synchronized (asked) { check(asked.get(asked.size() - 1).startsWith("/r/files/download/v2.5.0/D2RMobile-android.apk bytes=1000000-"), "" + asked); } UpdateJob.tidy(dir, 99999, null);
        normal(); breakAt = 1_000_000; job(i, dir, new App()).run(); normal(); noRange = true; app = new App(); job(i, dir, app).run(); check(java.util.Arrays.equals(app.installed, APK), "a server that begins again"); UpdateJob.tidy(dir, 99999, null);
        normal(); breakAt = 1_000_000; job(i, dir, new App()).run(); normal(); otherRange = true; j = job(i, dir, new App()); j.run(); check(j.reason == UpdateJob.NET && part(dir) == 1_000_000, "a server that sends another part");
        for (int c : new int[] {404, 403, 503}) { normal(); code = c; j = job(i, dir, new App()); j.run(); check(j.state == UpdateJob.FAILED && j.reason == UpdateJob.NET && part(dir) == 1_000_000, "HTTP " + c); }
        normal(); code = 416; j = job(i, dir, new App()); j.run(); check(j.reason == UpdateJob.FILE && part(dir) == -1, "the file on the server is shorter: from the start next time");

        // Stopped while the server says nothing. On Android that ends the waiting at once (tried in the emulator); Java on a computer notices it with the next bytes
        normal(); breakAt = 1_500_000; hang = true; CountDownLatch end = new CountDownLatch(1), there = new CountDownLatch(1); UpdateJob[] h = { null }; h[0] = new UpdateJob(i, dir, new UpdateLoad(base), new App(), () -> { if (h[0].loaded >= 1_500_000) there.countDown(); if (!h[0].active()) end.countDown(); });
        h[0].start(); check(there.await(10, TimeUnit.SECONDS), "loads"); h[0].stop(); check(end.await(5, TimeUnit.SECONDS) && h[0].state == UpdateJob.STOPPED && part(dir) == 1_500_000, "stopped, state " + h[0].state + ", " + part(dir));
        normal(); app = new App(); job(i, dir, app).run(); check(java.util.Arrays.equals(app.installed, APK), "and goes on later"); UpdateJob.tidy(dir, 99999, null);
        // The player is asked whether to stop: nothing is installed before the answer
        for (boolean go : new boolean[] { true, false }) {
            App q = new App(); CountDownLatch checked = new CountDownLatch(1); UpdateJob[] w = { null }; w[0] = new UpdateJob(i, dir, new UpdateLoad(base), q, () -> { if (w[0].state == UpdateJob.CHECKING) checked.countDown(); }); w[0].hold(true); Thread t = new Thread(w[0]::run); t.start();
            check(checked.await(10, TimeUnit.SECONDS), "loaded"); t.join(300); check(t.isAlive() && w[0].state == UpdateJob.CHECKING && w[0].stoppable() && !q.did.contains("install"), "waits for the answer");
            if (go) w[0].hold(false); else w[0].stop(); t.join(5000); check(!t.isAlive() && q.did.contains("install") == go && w[0].state == (go ? UpdateJob.INSTALLING : UpdateJob.STOPPED), "answered: " + go);
        }
        UpdateJob.tidy(dir, 99999, null);
        UpdateJob s = job(i, dir, new App()); s.stop(); s.run(); check(s.state == UpdateJob.STOPPED && part(dir) == -1, "stopped before it began");
    }

    static void wrong(UpdateInfo i, File dir) throws IOException {
        normal(); file = APK.clone(); file[2_000_000] ^= 1; App app = new App(); UpdateJob j = job(i, dir, app); j.run(); check(j.reason == UpdateJob.FILE && !app.did.contains("install") && !app.did.contains("wrong") && part(dir) == -1, "one wrong bit: deleted, and Android never sees it");
        normal(); longer = true; app = new App(); j = job(i, dir, app); j.run(); check(j.reason == UpdateJob.FILE && !app.did.contains("install") && part(dir) == -1, "longer than promised");
        normal(); app = new App(); app.wrong = "it has another key"; j = job(i, dir, app); j.run(); check(j.reason == UpdateJob.FILE && !app.did.contains("install") && part(dir) == -1 && j.detail.equals("it has another key"), "another key");
        normal(); sendTo = "https://evil.org/x.apk"; j = job(i, dir, new App()); j.run(); check(j.reason == UpdateJob.NET && part(dir) <= 0, "sent away from GitHub: " + j.detail);
    }

    static void rest(UpdateInfo i, File dir) throws IOException {
        normal(); App app = new App(); app.copyFails = true; UpdateJob j = job(i, dir, app); j.run(); synchronized (asked) { check(j.reason == UpdateJob.COPY && asked.isEmpty(), "no copy of the characters, no update"); }
        normal(); app = new App(); app.copyFails = true; j = job(i, dir, app); j.noCopy = true; j.run(); check(j.state == UpdateJob.INSTALLING && !app.did.contains("copy") && java.util.Arrays.equals(app.installed, APK), "unless the player wants it without one: " + app.did);
        normal(); app = new App(); app.installFails = true; j = job(i, dir, app); j.run(); check(j.reason == UpdateJob.ANDROID && UpdateJob.installed(dir, 20500) == null, "the installer doesn't take it");
        UpdateInfo next = UpdateInfo.read(json("2.6.0", 20600, APK)); job(next, dir, new App()).run(); int parts = 0; for (File f : dir.listFiles()) if (f.getName().endsWith(".part")) parts++; check(parts == 1, "only the newest download is kept");
        UpdateInfo huge = UpdateInfo.read(json("2.6.0", 20600, APK).replace("\"size\":" + APK.length, "\"size\":" + UpdateInfo.MAX_APK)); check(UpdateJob.needed(huge, 0) == 4 * UpdateInfo.MAX_APK + (20 << 20) && UpdateJob.needed(huge, 1000) == UpdateJob.needed(huge, 0) - 1000, "space");
    }
}
